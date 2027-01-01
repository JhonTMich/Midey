package com.midey.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MideyDao {
    @Query("SELECT * FROM shifts ORDER BY startMinute, name")
    abstract fun shifts(): Flow<List<Shift>>

    @Query(
        """
        SELECT e.*, s.name AS shiftName, s.colorIndex AS shiftColor
        FROM entries e LEFT JOIN shifts s ON s.id = e.shiftId
        WHERE e.deleted = 0 AND e.epochDay BETWEEN :from AND :to
        ORDER BY e.epochDay, e.startMinute
        """,
    )
    abstract fun entries(from: Long, to: Long): Flow<List<EntryWithShift>>

    @Query("SELECT MIN(epochDay) FROM entries WHERE deleted = 0")
    abstract fun firstLoggedDay(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM entries WHERE epochDay = :day AND deleted = 0")
    abstract suspend fun countOn(day: Long): Int

    @Transaction
    open suspend fun saveShift(shift: Shift) {
        val current = shiftById(shift.id)
        val stamped = shift.copy(
            cloudId = current?.cloudId ?: shift.cloudId,
            updatedAt = stamp(current?.updatedAt),
            synced = false,
        )
        if (current == null) insertShift(stamped) else updateShift(stamped)
    }

    @Transaction
    open suspend fun setShiftArchived(id: Long, archived: Boolean) {
        shiftById(id)?.let { saveShift(it.copy(archived = archived)) }
    }

    /** Un día trabajado deja de ser día no trabajado. */
    @Transaction
    open suspend fun saveWorked(entry: Entry) {
        require(entry.worked)
        entryByCloudId(dayOffId(entry.epochDay))?.takeIf { !it.deleted }?.let { deleteEntry(it.id) }
        saveEntry(entry)
    }

    /** Marca el día como no trabajado solo si está vacío. Devuelve el id creado, o null. */
    @Transaction
    open suspend fun markDayOff(day: Long): Long? {
        if (countOn(day) > 0) return null
        // Un solo registro por día en todos los teléfonos: si ya existió, se reutiliza.
        val cloudId = dayOffId(day)
        return saveEntry(
            Entry(id = entryByCloudId(cloudId)?.id ?: 0, epochDay = day, shiftId = null, cloudId = cloudId),
        )
    }

    @Transaction
    open suspend fun deleteEntry(id: Long) {
        entryById(id)?.let { saveEntry(it.copy(deleted = true)) }
    }

    private suspend fun saveEntry(entry: Entry): Long {
        val current = entryById(entry.id)
        val stamped = entry.copy(
            cloudId = current?.cloudId ?: entry.cloudId,
            updatedAt = stamp(current?.updatedAt),
            synced = false,
        )
        if (current == null) return insertEntry(stamped)
        updateEntry(stamped)
        return current.id
    }

    // --- Copia en la nube ---

    @Query("SELECT (SELECT COUNT(*) FROM shifts WHERE synced = 0) + (SELECT COUNT(*) FROM entries WHERE synced = 0)")
    abstract fun pendingCount(): Flow<Int>

    @Query("SELECT * FROM shifts WHERE synced = 0 LIMIT :limit")
    abstract suspend fun pendingShifts(limit: Int): List<Shift>

    @Query(
        """
        SELECT e.*, s.cloudId AS shiftCloudId
        FROM entries e LEFT JOIN shifts s ON s.id = e.shiftId
        WHERE e.synced = 0 ORDER BY e.epochDay LIMIT :limit
        """,
    )
    abstract suspend fun pendingEntries(limit: Int): List<CloudEntry>

    /** Solo si no cambió mientras se subía. */
    @Transaction
    open suspend fun markSynced(shifts: List<Shift>, entries: List<Entry>) {
        shifts.forEach { markShiftSynced(it.id, it.updatedAt) }
        entries.forEach { markEntrySynced(it.id, it.updatedAt) }
    }

    /** Incorpora lo que llega de la nube, salvo donde este teléfono tiene un cambio más reciente. */
    @Transaction
    open suspend fun applyCloud(shifts: List<Shift>, entries: List<CloudEntry>) {
        shifts.forEach { remote ->
            val local = shiftByCloudId(remote.cloudId)
            val merged = remote.copy(id = local?.id ?: 0, synced = true)
            if (local == null) insertShift(merged) else if (remote.updatedAt >= local.updatedAt) updateShift(merged)
        }
        entries.forEach { (remote, shiftCloudId) ->
            // Un turno siempre se sube antes que sus registros.
            val shiftId = shiftCloudId?.let { (shiftByCloudId(it) ?: return@forEach).id }
            val local = entryByCloudId(remote.cloudId)
            val merged = remote.copy(id = local?.id ?: 0, shiftId = shiftId, synced = true)
            if (local == null) insertEntry(merged) else if (remote.updatedAt >= local.updatedAt) updateEntry(merged)
        }
        dropDaysOffAlsoWorked()
    }

    /** Deja el teléfono como recién instalado. */
    @Transaction
    open suspend fun reset() {
        deleteAllEntries()
        deleteAllShifts()
        DefaultShifts.forEach { insertShift(it) }
    }

    @Insert
    protected abstract suspend fun insertShift(shift: Shift): Long

    @Update
    protected abstract suspend fun updateShift(shift: Shift)

    @Insert
    protected abstract suspend fun insertEntry(entry: Entry): Long

    @Update
    protected abstract suspend fun updateEntry(entry: Entry)

    @Query("SELECT * FROM shifts WHERE id = :id")
    protected abstract suspend fun shiftById(id: Long): Shift?

    @Query("SELECT * FROM shifts WHERE cloudId = :cloudId")
    protected abstract suspend fun shiftByCloudId(cloudId: String): Shift?

    @Query("SELECT * FROM entries WHERE id = :id")
    protected abstract suspend fun entryById(id: Long): Entry?

    @Query("SELECT * FROM entries WHERE cloudId = :cloudId")
    protected abstract suspend fun entryByCloudId(cloudId: String): Entry?

    @Query("UPDATE shifts SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    protected abstract suspend fun markShiftSynced(id: Long, updatedAt: Long)

    @Query("UPDATE entries SET synced = 1 WHERE id = :id AND updatedAt = :updatedAt")
    protected abstract suspend fun markEntrySynced(id: Long, updatedAt: Long)

    /** Un teléfono pudo marcar "no trabajé" y otro un turno el mismo día: vale el turno. */
    @Query(
        """
        UPDATE entries SET deleted = 1, synced = 0, updatedAt = updatedAt + 1
        WHERE deleted = 0 AND shiftId IS NULL
        AND epochDay IN (SELECT epochDay FROM entries WHERE deleted = 0 AND shiftId IS NOT NULL)
        """,
    )
    protected abstract suspend fun dropDaysOffAlsoWorked()

    @Query("DELETE FROM entries")
    protected abstract suspend fun deleteAllEntries()

    @Query("DELETE FROM shifts")
    protected abstract suspend fun deleteAllShifts()

    /** Siempre posterior a la versión anterior, aunque el reloj del teléfono se haya atrasado. */
    private fun stamp(previous: Long?): Long = maxOf(System.currentTimeMillis(), (previous ?: 0) + 1)

    private fun dayOffId(day: Long) = "libre-$day"
}

/**
 * Los dos turnos más comunes ya creados, para poder registrar desde el primer minuto.
 *
 * Su `cloudId` es fijo y su fecha es 0: al recuperar una cuenta en otro teléfono no se duplican y gana lo guardado.
 */
private val DefaultShifts = listOf(
    Shift(name = "Diurno", startMinute = 420, endMinute = 1140, colorIndex = 0, cloudId = "diurno"),
    Shift(name = "Nocturno", startMinute = 1140, endMinute = 420, colorIndex = 1, cloudId = "nocturno"),
)

@Database(entities = [Shift::class, Entry::class], version = 3)
abstract class MideyDatabase : RoomDatabase() {
    abstract fun dao(): MideyDao

    companion object {
        fun create(context: Context): MideyDatabase =
            Room.databaseBuilder(context, MideyDatabase::class.java, "midey.db")
                .addCallback(SeedShifts)
                .addMigrations(AddCloudColumns, AddCardColumn)
                .build()
    }

    object SeedShifts : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) = DefaultShifts.forEach {
            db.execSQL(
                "INSERT INTO shifts (name, startMinute, endMinute, colorIndex, cloudId) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any>(it.name, it.startMinute, it.endMinute, it.colorIndex, it.cloudId),
            )
        }
    }

    /** Hasta la versión 2 había una sola diferencia por turno: se conserva como efectivo. */
    object AddCardColumn : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) =
            db.execSQL("ALTER TABLE entries ADD COLUMN cardCents INTEGER NOT NULL DEFAULT 0")
    }

    /** Prepara los registros que ya había para poder subirlos. */
    object AddCloudColumns : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            for (table in listOf("shifts", "entries")) {
                db.execSQL("ALTER TABLE $table ADD COLUMN cloudId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE $table ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE $table ADD COLUMN synced INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE $table SET cloudId = lower(hex(randomblob(16))), updatedAt = 1")
            }
            db.execSQL("ALTER TABLE entries ADD COLUMN deleted INTEGER NOT NULL DEFAULT 0")
            // La versión 1 creaba siempre estos dos turnos primero.
            db.execSQL("UPDATE shifts SET cloudId = 'diurno' WHERE id = 1")
            db.execSQL("UPDATE shifts SET cloudId = 'nocturno' WHERE id = 2")
            db.execSQL(
                "UPDATE entries SET cloudId = 'libre-' || epochDay " +
                    "WHERE id IN (SELECT MIN(id) FROM entries WHERE shiftId IS NULL GROUP BY epochDay)",
            )
            for (table in listOf("shifts", "entries")) {
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_${table}_cloudId ON $table (cloudId)")
            }
        }
    }
}
