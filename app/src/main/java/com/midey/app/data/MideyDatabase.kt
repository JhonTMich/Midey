package com.midey.app.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MideyDao {
    @Query("SELECT * FROM shifts ORDER BY startMinute, name")
    abstract fun shifts(): Flow<List<Shift>>

    @Upsert
    abstract suspend fun saveShift(shift: Shift)

    @Query("UPDATE shifts SET archived = :archived WHERE id = :id")
    abstract suspend fun setShiftArchived(id: Long, archived: Boolean)

    @Query(
        """
        SELECT e.*, s.name AS shiftName, s.colorIndex AS shiftColor
        FROM entries e LEFT JOIN shifts s ON s.id = e.shiftId
        WHERE e.epochDay BETWEEN :from AND :to
        ORDER BY e.epochDay, e.startMinute
        """,
    )
    abstract fun entries(from: Long, to: Long): Flow<List<EntryWithShift>>

    @Query("SELECT MIN(epochDay) FROM entries")
    abstract fun firstLoggedDay(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM entries WHERE epochDay = :day")
    abstract suspend fun countOn(day: Long): Int

    @Insert
    abstract suspend fun insertEntry(entry: Entry): Long

    @Upsert
    abstract suspend fun upsertEntry(entry: Entry)

    @Query("DELETE FROM entries WHERE id = :id")
    abstract suspend fun deleteEntry(id: Long)

    @Query("DELETE FROM entries WHERE epochDay = :day AND shiftId IS NULL")
    abstract suspend fun clearDayOff(day: Long)

    /** Un día trabajado deja de ser día no trabajado. */
    @Transaction
    open suspend fun saveWorked(entry: Entry) {
        require(entry.worked)
        clearDayOff(entry.epochDay)
        upsertEntry(entry)
    }

    /** Marca el día como no trabajado solo si está vacío. Devuelve el id creado, o null. */
    @Transaction
    open suspend fun markDayOff(day: Long): Long? =
        if (countOn(day) > 0) null else insertEntry(Entry(epochDay = day, shiftId = null))
}

@Database(entities = [Shift::class, Entry::class], version = 1)
abstract class MideyDatabase : RoomDatabase() {
    abstract fun dao(): MideyDao

    companion object {
        fun create(context: Context): MideyDatabase =
            Room.databaseBuilder(context, MideyDatabase::class.java, "midey.db")
                .addCallback(DefaultShifts)
                .build()
    }

    /** Los dos turnos más comunes ya creados, para poder registrar desde el primer minuto. */
    object DefaultShifts : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            db.execSQL("INSERT INTO shifts (name, startMinute, endMinute, colorIndex, archived) VALUES ('Diurno', 420, 1140, 0, 0)")
            db.execSQL("INSERT INTO shifts (name, startMinute, endMinute, colorIndex, archived) VALUES ('Nocturno', 1140, 420, 1, 0)")
        }
    }
}
