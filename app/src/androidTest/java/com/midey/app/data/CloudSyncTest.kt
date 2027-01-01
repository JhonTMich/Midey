package com.midey.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Las reglas de la copia en la nube, sin red: dos bases de datos hacen de dos teléfonos. */
@RunWith(AndroidJUnit4::class)
class CloudSyncTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var first: MideyDatabase
    private lateinit var second: MideyDatabase

    @Before
    fun open() {
        first = newPhone()
        second = newPhone()
    }

    @After
    fun close() {
        first.close()
        second.close()
    }

    @Test
    fun unTelefonoNuevoRecuperaTodoSinDuplicarTurnos() = runTest {
        val dao = first.dao()
        dao.saveShift(dao.shifts().first().first().copy(name = "Mañana"))
        dao.saveWorked(entry(10, cash = -500).copy(cardCents = 300))
        dao.markDayOff(11)
        send(first, second)

        assertEquals(listOf("Mañana", "Nocturno"), second.dao().shifts().first().map { it.name })
        assertEquals(listOf(-500L, 0L), days(second).map { it.entry.cashCents })
        assertEquals(listOf(300L, 0L), days(second).map { it.entry.cardCents })
        assertEquals("Mañana", days(second).first().name)
        assertEquals(0, second.dao().pendingCount().first())
    }

    @Test
    fun ganaElCambioMasRecienteYLoEliminadoNoVuelve() = runTest {
        first.dao().saveWorked(entry(10, cash = -500))
        send(first, second)
        val old = first.dao().pendingEntries(10)
        second.dao().saveWorked(days(second).single().entry.copy(cashCents = -900))
        second.dao().applyCloud(emptyList(), old)
        assertEquals(-900L, days(second).single().entry.cashCents)

        second.dao().deleteEntry(days(second).single().entry.id)
        send(second, first)
        assertEquals(0, days(first).size)
    }

    @Test
    fun unTurnoPrevaleceSobreElDiaNoTrabajado() = runTest {
        first.dao().saveWorked(entry(10))
        second.dao().markDayOff(10)
        send(first, second)
        assertEquals(listOf(true), days(second).map { it.entry.worked })
    }

    @Test
    fun deshacerUnDiaNoTrabajadoPermiteVolverAMarcarlo() = runTest {
        val dao = first.dao()
        dao.deleteEntry(dao.markDayOff(10)!!)
        assertEquals(0, dao.countOn(10))
        dao.markDayOff(10)
        assertEquals(1, dao.countOn(10))
    }

    @Test
    fun actualizarLaAppConservaLosRegistros() = runTest {
        context.deleteDatabase("migracion.db")
        context.openOrCreateDatabase("migracion.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE shifts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, startMinute INTEGER NOT NULL, endMinute INTEGER NOT NULL, colorIndex INTEGER NOT NULL, archived INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, epochDay INTEGER NOT NULL, shiftId INTEGER, startMinute INTEGER NOT NULL, endMinute INTEGER NOT NULL, cashCents INTEGER NOT NULL, isExtra INTEGER NOT NULL, isHoliday INTEGER NOT NULL, FOREIGN KEY(shiftId) REFERENCES shifts(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            db.execSQL("CREATE INDEX index_entries_epochDay ON entries (epochDay)")
            db.execSQL("CREATE INDEX index_entries_shiftId ON entries (shiftId)")
            db.execSQL("INSERT INTO shifts (name, startMinute, endMinute, colorIndex) VALUES ('Tarde', 800, 1200, 2), ('Nocturno', 1140, 420, 1)")
            db.execSQL("INSERT INTO entries (epochDay, shiftId, startMinute, endMinute, cashCents, isExtra, isHoliday) VALUES (10, 1, 800, 1200, -1250, 1, 0), (11, NULL, 0, 0, 0, 0, 0)")
            db.version = 1
        }
        // Al abrirla, Room comprueba que el resultado coincide con el esquema actual.
        val updated = Room.databaseBuilder(context, MideyDatabase::class.java, "migracion.db")
            .addMigrations(MideyDatabase.AddCloudColumns, MideyDatabase.AddCardColumn).build()
        assertEquals(listOf("Tarde", ""), days(updated).map { it.name })
        assertEquals(-1250L, days(updated).first().entry.cashCents)
        assertEquals(0L, days(updated).first().entry.cardCents)
        assertEquals(4, updated.dao().pendingCount().first())
        updated.close()
        context.deleteDatabase("migracion.db")
    }

    private fun newPhone() = Room.inMemoryDatabaseBuilder(context, MideyDatabase::class.java)
        .addCallback(MideyDatabase.SeedShifts).build()

    private suspend fun send(from: MideyDatabase, to: MideyDatabase) =
        to.dao().applyCloud(from.dao().pendingShifts(100), from.dao().pendingEntries(100))

    private suspend fun days(db: MideyDatabase) = db.dao().entries(0, 100).first()

    private fun entry(day: Long, cash: Long = 0) =
        Entry(epochDay = day, shiftId = 1, startMinute = 420, endMinute = 1140, cashCents = cash)
}
