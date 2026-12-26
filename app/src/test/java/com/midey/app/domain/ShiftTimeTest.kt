package com.midey.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ShiftTimeTest {
    private val day = ShiftTime(7 * 60, 19 * 60)
    private val night = ShiftTime(19 * 60, 7 * 60)
    private val monday: LocalDate = LocalDate.of(2026, 12, 21)
    private val tuesday: LocalDate = monday.plusDays(1)

    @Test
    fun `el turno nocturno dura doce horas y termina al dia siguiente`() {
        assertTrue(night.crossesMidnight)
        assertEquals(12 * 60, night.durationMinutes)
        assertEquals(tuesday.atTime(7, 0), night.endOn(monday))
    }

    @Test
    fun `el turno diurno termina el mismo dia`() {
        assertFalse(day.crossesMidnight)
        assertEquals(12 * 60, day.durationMinutes)
        assertEquals(monday.atTime(19, 0), day.endOn(monday))
    }

    @Test
    fun `misma hora de inicio y fin son veinticuatro horas`() {
        assertEquals(24 * 60, ShiftTime(1140, 1140).durationMinutes)
    }

    @Test
    fun `al cerrar el nocturno el martes se sugiere el lunes`() {
        assertEquals(monday, suggest(tuesday.atTime(7, 15)))
        assertEquals(monday, suggest(tuesday.atTime(2, 0)))
    }

    @Test
    fun `si el lunes ya esta registrado se sugiere el martes`() {
        assertEquals(tuesday, suggest(tuesday.atTime(7, 15), logged = true))
    }

    @Test
    fun `pasado el margen se sugiere hoy`() {
        assertEquals(tuesday, suggest(tuesday.atTime(13, 1)))
    }

    @Test
    fun `sin turnos nocturnos se sugiere hoy`() {
        assertEquals(tuesday, suggestedDay(tuesday.atTime(2, 0), listOf(day), false))
    }

    private fun suggest(now: LocalDateTime, logged: Boolean = false) =
        suggestedDay(now, listOf(day, night), logged)
}
