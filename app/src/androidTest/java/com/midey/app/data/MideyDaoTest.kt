package com.midey.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MideyDaoTest {
    private lateinit var db: MideyDatabase
    private val dao get() = db.dao()

    @Before
    fun open() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext, MideyDatabase::class.java,
        ).addCallback(MideyDatabase.DefaultShifts).build()
    }

    @After
    fun close() = db.close()

    @Test
    fun traeDiurnoYNocturnoPorDefecto() = runTest {
        assertEquals(listOf("Diurno", "Nocturno"), dao.shifts().first().map { it.name })
    }

    @Test
    fun trabajarReemplazaElDiaNoTrabajado() = runTest {
        assertNotNull(dao.markDayOff(10))
        dao.saveWorked(entry(10))
        assertEquals(listOf(true), dao.entries(10, 10).first().map { it.entry.worked })
        assertNull(dao.markDayOff(10))
    }

    @Test
    fun cambiarOArchivarUnTurnoConservaElHistorial() = runTest {
        val shift = dao.shifts().first().first()
        dao.saveWorked(entry(10).copy(shiftId = shift.id))
        dao.saveShift(shift.copy(name = "Mañana", startMinute = 480))
        dao.setShiftArchived(shift.id, true)
        val saved = dao.entries(10, 10).first().single()
        assertEquals("Mañana", saved.name)
        assertEquals(420, saved.entry.startMinute)
    }

    private fun entry(day: Long) = Entry(epochDay = day, shiftId = 1, startMinute = 420, endMinute = 1140)
}
