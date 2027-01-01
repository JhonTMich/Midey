package com.midey.app.data

import android.content.Context
import androidx.core.content.edit
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.memoryCacheSettings
import com.midey.app.BuildConfig
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

data class CloudState(
    /** Nombre de quien inició sesión, o null. */
    val user: String?,
    /** Cambios de este teléfono que la nube aún no tiene. */
    val pending: Int,
    val connected: Boolean,
    /** El usuario prefirió seguir sin cuenta. */
    val skipped: Boolean,
)

/**
 * La cuenta y su copia en la nube.
 *
 * La app siempre lee y escribe en la base de datos del teléfono. Aquí se sube lo que cambia y se incorpora lo que
 * cambió en otro teléfono; sin internet, los cambios esperan en el teléfono.
 */
class CloudAccount(context: Context, private val dao: MideyDao, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("cuenta", Context.MODE_PRIVATE)

    /** Aparte, porque la copia de seguridad de Android no debe incluirlo: tras restaurar se vuelve a recibir todo. */
    private val cursor = context.getSharedPreferences("sincronizado", Context.MODE_PRIVATE)
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    /** Evita que una sincronización en curso escriba mientras se cambia de cuenta. */
    private val mutex = Mutex()

    /** De qué cuenta son los datos de este teléfono. */
    private val owner = MutableStateFlow(prefs.getString(OWNER, null))
    private val skipped = MutableStateFlow(prefs.getBoolean(SKIPPED, false))
    private val connected = MutableStateFlow(false)
    private val user: StateFlow<FirebaseUser?>

    val state: StateFlow<CloudState>

    init {
        // La copia local ya es la base de datos de la app.
        firestore.firestoreSettings = firestoreSettings { setLocalCacheSettings(memoryCacheSettings {}) }
        if (BuildConfig.FIREBASE_EMULATOR.isNotEmpty()) {
            auth.useEmulator(BuildConfig.FIREBASE_EMULATOR, 9099)
            firestore.useEmulator(BuildConfig.FIREBASE_EMULATOR, 8080)
        }
        user = callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
            auth.addAuthStateListener(listener)
            awaitClose { auth.removeAuthStateListener(listener) }
        }.stateIn(scope, SharingStarted.Eagerly, auth.currentUser)
        state = combine(user, owner, dao.pendingCount(), connected, skipped) { user, owner, pending, connected, skipped ->
            CloudState(nameOf(user, owner), pending, connected, skipped)
        }.stateIn(scope, SharingStarted.Eagerly, CloudState(nameOf(user.value, owner.value), 0, false, skipped.value))
        scope.launch {
            combine(user, owner) { user, owner -> user?.uid?.takeIf { it == owner } }
                .distinctUntilChanged()
                .collectLatest { uid -> if (uid != null) keepSynced(uid) }
        }
    }

    /** Devuelve el motivo si no se pudo entrar. */
    suspend fun signIn(name: String, password: String): String? = attempt {
        val uid = auth.signInWithEmailAndPassword(emailFor(name), password).await().user!!.uid
        mutex.withLock {
            if (owner.value != null && owner.value != uid) {
                if (dao.pendingCount().first() > 0) {
                    auth.signOut()
                    return@attempt "Este teléfono tiene cambios sin subir de otra cuenta. Entra primero con ella."
                }
                dao.reset()
            }
            if (owner.value != uid) {
                cursor.edit(commit = true) { clear() }
                prefs.edit(commit = true) { putString(OWNER, uid) }
                owner.value = uid
            }
        }
        null
    }

    /** Cierra la sesión y quita los datos del teléfono. Devuelve el motivo si no se pudo. */
    suspend fun signOut(): String? = attempt {
        mutex.withLock {
            if (dao.pendingCount().first() > 0) return@attempt "Faltan cambios por subir. Conéctate a internet e inténtalo de nuevo."
            auth.signOut()
            cursor.edit(commit = true) { clear() }
            prefs.edit(commit = true) { remove(OWNER).remove(SKIPPED) }
            owner.value = null
            skipped.value = false
            dao.reset()
        }
        null
    }

    suspend fun changePassword(current: String, new: String): String? = attempt("La contraseña actual no es correcta.") {
        val user = auth.currentUser ?: return@attempt "Inicia sesión de nuevo."
        user.reauthenticate(EmailAuthProvider.getCredential(user.email!!, current)).await()
        user.updatePassword(new).await()
        null
    }

    fun setSkipped(skip: Boolean) {
        prefs.edit { putBoolean(SKIPPED, skip) }
        skipped.value = skip
    }

    /** Se ejecuta fuera de la pantalla: girar el teléfono no deja la operación a medias. */
    private suspend fun attempt(
        rejected: String = "Usuario o contraseña incorrectos.",
        block: suspend () -> String?,
    ): String? = scope.async {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            when (e) {
                is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException -> rejected
                is FirebaseNetworkException -> "Sin conexión. Revisa el internet e inténtalo de nuevo."
                is FirebaseTooManyRequestsException -> "Demasiados intentos. Espera unos minutos."
                else -> "No se pudo completar. Inténtalo de nuevo."
            }
        }
    }.await()

    private suspend fun keepSynced(uid: String) {
        try {
            while (true) {
                try {
                    sync(uid)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    connected.value = false
                    delay(RETRY_MILLIS)
                }
            }
        } finally {
            connected.value = false
        }
    }

    private suspend fun sync(uid: String): Unit = coroutineScope {
        val rows = firestore.collection("usuarios").document(uid).collection("datos")
        // Primero se recibe: así un teléfono recién instalado no pisa lo que ya estaba guardado.
        val upToDate = MutableStateFlow(false)
        launch {
            changes(rows).collect { snapshot ->
                receive(uid, snapshot)
                connected.value = !snapshot.metadata.isFromCache
                if (!snapshot.metadata.isFromCache) upToDate.value = true
            }
        }
        upToDate.first { it }
        dao.pendingCount().conflate().collect { if (it > 0) while (send(rows)) Unit }
    }

    private fun changes(rows: CollectionReference): Flow<QuerySnapshot> = callbackFlow {
        // Se repasan los últimos minutos: dos teléfonos pueden subir casi a la vez.
        val since = Timestamp(Date((cursor.getLong(CURSOR, 0) - OVERLAP_MILLIS).coerceAtLeast(0)))
        val listener = rows.whereGreaterThan(UPLOADED, since).orderBy(UPLOADED)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (snapshot != null) trySend(snapshot) else close(error)
            }
        awaitClose { listener.remove() }
    }

    private suspend fun receive(uid: String, snapshot: QuerySnapshot) {
        val rows = snapshot.documentChanges.map { it.document }.filterNot { it.metadata.hasPendingWrites() }
        if (rows.isEmpty()) return
        val (shifts, entries) = rows.partition { it.getString("tipo") == SHIFT }
        mutex.withLock {
            if (owner.value != uid) return
            dao.applyCloud(shifts.map(::toShift), entries.map(::toEntry))
            val latest = rows.maxOf { it.getTimestamp(UPLOADED)?.toDate()?.time ?: 0 }
            cursor.edit { putLong(CURSOR, maxOf(latest, cursor.getLong(CURSOR, 0))) }
        }
    }

    /** Sube un lote y devuelve si había algo. */
    private suspend fun send(rows: CollectionReference): Boolean {
        val shifts = dao.pendingShifts(BATCH)
        val entries = dao.pendingEntries(BATCH - shifts.size)
        if (shifts.isEmpty() && entries.isEmpty()) return false
        val batch = firestore.batch()
        shifts.forEach { batch.set(rows.document("$SHIFT-${it.cloudId}"), it.toCloud()) }
        entries.forEach { batch.set(rows.document("$ENTRY-${it.entry.cloudId}"), it.toCloud()) }
        batch.commit().await()
        dao.markSynced(shifts, entries.map { it.entry })
        return true
    }

    private fun Shift.toCloud() = mapOf(
        "tipo" to SHIFT, "nombre" to name, "inicio" to startMinute, "fin" to endMinute, "color" to colorIndex,
        "archivado" to archived, "actualizado" to updatedAt, UPLOADED to FieldValue.serverTimestamp(),
    )

    private fun CloudEntry.toCloud() = mapOf(
        "tipo" to ENTRY, "dia" to entry.epochDay, "turno" to shiftCloudId, "inicio" to entry.startMinute,
        "fin" to entry.endMinute, "caja" to entry.cashCents, "tarjeta" to entry.cardCents, "extra" to entry.isExtra, "feriado" to entry.isHoliday,
        "borrado" to entry.deleted, "actualizado" to entry.updatedAt, UPLOADED to FieldValue.serverTimestamp(),
    )

    private fun toShift(row: DocumentSnapshot) = Shift(
        name = row.getString("nombre").orEmpty(),
        startMinute = row.int("inicio"),
        endMinute = row.int("fin"),
        colorIndex = row.int("color"),
        archived = row.getBoolean("archivado") == true,
        cloudId = row.id.substringAfter('-'),
        updatedAt = row.getLong("actualizado") ?: 0,
    )

    private fun toEntry(row: DocumentSnapshot) = CloudEntry(
        Entry(
            epochDay = row.getLong("dia") ?: 0,
            shiftId = null,
            startMinute = row.int("inicio"),
            endMinute = row.int("fin"),
            cashCents = row.getLong("caja") ?: 0,
            // Las versiones anteriores a la 0.2.2 no la envían.
            cardCents = row.getLong("tarjeta") ?: 0,
            isExtra = row.getBoolean("extra") == true,
            isHoliday = row.getBoolean("feriado") == true,
            cloudId = row.id.substringAfter('-'),
            updatedAt = row.getLong("actualizado") ?: 0,
            deleted = row.getBoolean("borrado") == true,
        ),
        shiftCloudId = row.getString("turno"),
    )

    private fun DocumentSnapshot.int(field: String) = getLong(field)?.toInt() ?: 0

    /** Firebase identifica por correo. Un usuario sin arroba usa el dominio del propio proyecto, que no recibe correo. */
    private fun emailFor(name: String): String = name.trim().lowercase().let { if ('@' in it) it else it + domain }

    private fun nameOf(user: FirebaseUser?, owner: String?): String? =
        user?.takeIf { it.uid == owner }?.email?.removeSuffix(domain)

    private val domain get() = "@${auth.app.options.projectId}.firebaseapp.com"

    private companion object {
        const val OWNER = "owner"

        /**
         * Se cambia al añadir un campo a la nube: así se vuelve a recibir todo, incluido lo que otro teléfono ya
         * actualizado subió mientras este aún no sabía leerlo.
         */
        const val CURSOR = "cursor-tarjeta"
        const val SKIPPED = "skipped"
        const val SHIFT = "turno"
        const val ENTRY = "registro"

        /** Hora del servidor en que se subió la fila: sirve para pedir solo lo nuevo. */
        const val UPLOADED = "subido"
        const val BATCH = 400
        const val RETRY_MILLIS = 30_000L
        const val OVERLAP_MILLIS = 5 * 60_000L
    }
}
