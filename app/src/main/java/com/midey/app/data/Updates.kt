package com.midey.app.data

import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.core.content.pm.PackageInfoCompat
import com.midey.app.BuildConfig
import com.midey.app.domain.isNewerVersion
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class Update(
    val version: String,
    val url: String,
    /** Huella SHA-256 que publica GitHub, o null si no la da. */
    val sha256: String? = null,
)

sealed interface Download {
    /** Parte descargada, de 0 a 1, o null si no se sabe el tamaño. */
    data class Running(val progress: Float?) : Download
    data object Failed : Download

    /** Lista para abrir el instalador. */
    data class Ready(val apk: File) : Download
}

data class UpdateState(
    /** Versión más nueva que la instalada, o null. */
    val available: Update? = null,
    val checking: Boolean = false,
    /** Resultado de la última búsqueda: null si aún no hubo. */
    val succeeded: Boolean? = null,
    /** Versión que el usuario dejó para después: no se vuelve a avisar al abrir. */
    val postponed: String? = null,
    val download: Download? = null,
)

/**
 * Busca versiones nuevas en las publicaciones de GitHub y las descarga cuando el usuario acepta.
 *
 * Instalarlas lo confirma Android, que además rechaza un APK que no esté firmado con la misma clave.
 */
class Updates(private val context: Context, private val scope: CoroutineScope) {
    private val prefs = context.getSharedPreferences("actualizaciones", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(UpdateState(postponed = prefs.getString(POSTPONED, null)))
    val state: StateFlow<UpdateState> = _state.asStateFlow()
    private var lastCheck: Long? = null
    private var downloading: Job? = null
    private val folder = File(context.cacheDir, "actualizacion")

    /** Al abrir la app, como mucho una vez cada pocas horas. */
    suspend fun checkIfDue() {
        val last = lastCheck
        if (last == null || SystemClock.elapsedRealtime() - last > INTERVAL_MILLIS) check()
    }

    suspend fun check() {
        if (_state.value.checking) return
        _state.update { it.copy(checking = true) }
        try {
            val latest = withContext(Dispatchers.IO) { latest() }
            lastCheck = SystemClock.elapsedRealtime()
            _state.update {
                it.copy(
                    available = latest?.takeIf { new -> isNewerVersion(new.version, BuildConfig.VERSION_NAME) },
                    succeeded = true,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _state.update { it.copy(succeeded = false) }
        } finally {
            _state.update { it.copy(checking = false) }
        }
    }

    fun postpone(version: String) {
        prefs.edit { putString(POSTPONED, version) }
        _state.update { it.copy(postponed = version) }
    }

    /** Sigue aunque se gire el teléfono o se cambie de app. */
    fun download(update: Update) {
        if (downloading?.isActive == true) return
        _state.update { it.copy(download = Download.Running(0f)) }
        downloading = scope.launch {
            val result = try {
                Download.Ready(withContext(Dispatchers.IO) { fetch(update) })
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Download.Failed
            }
            ensureActive()
            _state.update { it.copy(download = result) }
        }
    }

    /** Cancela la descarga, o la da por atendida cuando ya terminó. */
    fun closeDownload() {
        downloading?.cancel()
        _state.update { it.copy(download = null) }
    }

    private suspend fun fetch(update: Update): File {
        val apk = File(folder, "midey-${update.version}.apk")
        if (apk.exists() && isValid(apk, update)) return apk
        folder.deleteRecursively()
        check(folder.mkdirs())
        val partial = File(folder, "descarga")
        val connection = URL(update.url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("User-Agent", "Midey")
            val size = connection.contentLengthLong
            connection.inputStream.use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done += read
                        val progress = if (size > 0) done.toFloat() / size else null
                        _state.update { if (it.download is Download.Running) it.copy(download = Download.Running(progress)) else it }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
        check(isValid(partial, update) && partial.renameTo(apk))
        return apk
    }

    /** Completa, de esta misma app y más nueva que la instalada. */
    private fun isValid(apk: File, update: Update): Boolean {
        if (update.sha256 != null && !update.sha256.equals(sha256(apk), ignoreCase = true)) return false
        val info = context.packageManager.getPackageArchiveInfo(apk.path, 0) ?: return false
        return info.packageName == context.packageName && PackageInfoCompat.getLongVersionCode(info) > BuildConfig.VERSION_CODE
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun latest(): Update? {
        val connection = URL("https://api.github.com/repos/$REPOSITORY/releases/latest").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("User-Agent", "Midey")
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = release.getJSONArray("assets")
            val apk = (0 until assets.length()).map(assets::getJSONObject).firstOrNull {
                val url = it.getString("browser_download_url")
                url.startsWith("https://github.com/$REPOSITORY/") && url.endsWith(".apk")
            } ?: return null
            return Update(
                version = release.getString("tag_name").removePrefix("v"),
                url = apk.getString("browser_download_url"),
                sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val REPOSITORY = "JhonTMich/Midey"
        const val POSTPONED = "postponed"
        const val TIMEOUT_MILLIS = 10_000
        const val INTERVAL_MILLIS = 6 * 60 * 60_000L
    }
}
