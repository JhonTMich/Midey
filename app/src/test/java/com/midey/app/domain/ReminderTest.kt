package com.midey.app.domain

import com.midey.app.data.Entry
import com.midey.app.data.Shift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReminderTest {
    private val monday = LocalDate.of(2026, 12, 7)
    private val day = Shift(1, "Diurno", 7 * 60, 19 * 60, 0)
    private val night = Shift(2, "Nocturno", 19 * 60, 7 * 60, 1)
    private val shifts = listOf(day, night)
    private val evening = monday.atTime(19, 0)
    private val morning = monday.plusDays(1).atTime(7, 0)

    private fun entry(shift: Shift?, cash: Long = 0) =
        Entry(epochDay = monday.toEpochDay(), shiftId = shift?.id, cashCents = cash)

    @Test
    fun `busca el proximo fin de turno, tambien el de un turno de ayer`() {
        assertEquals(morning, nextShiftEnd(evening, shifts))
        assertEquals(evening, nextShiftEnd(evening.minusMinutes(1), shifts))
        assertEquals(morning, nextShiftEnd(morning.minusHours(5), listOf(night)))
        assertNull(nextShiftEnd(evening, emptyList()))
    }

    @Test
    fun `pregunta por la caja del turno anotado que termina`() {
        assertEquals(Reminder(monday, day), reminderAt(evening, shifts, listOf(entry(day))))
        assertEquals(Reminder(monday, night), reminderAt(morning, shifts, listOf(entry(night))))
    }

    @Test
    fun `no avisa si la caja ya esta anotada o si no se trabajo ese turno`() {
        assertNull(reminderAt(evening, shifts, listOf(entry(day, -500))))
        assertNull(reminderAt(evening, shifts, listOf(entry(night))))
        assertNull(reminderAt(morning, shifts, listOf(entry(null))))
    }

    @Test
    fun `un dia vacio solo avisa al terminar el ultimo turno`() {
        assertNull(reminderAt(evening, shifts, emptyList()))
        assertEquals(Reminder(monday, null), reminderAt(morning, shifts, emptyList()))
        assertEquals(Reminder(monday, null), reminderAt(evening, listOf(day), emptyList()))
    }
}
