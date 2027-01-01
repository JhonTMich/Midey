package com.midey.app.domain

import com.midey.app.data.Entry
import com.midey.app.data.Shift
import java.time.LocalDate
import java.time.LocalDateTime

/** Lo que falta anotar de un día. [shift] es null si el día entero está sin registrar. */
data class Reminder(val day: LocalDate, val shift: Shift?)

/** Próxima vez que termina alguno de los turnos, o null si no hay turnos. */
fun nextShiftEnd(now: LocalDateTime, shifts: List<Shift>): LocalDateTime? =
    (-1L..1L).flatMap { offset -> shifts.map { it.time.endOn(now.toLocalDate().plusDays(offset)) } }
        .filter { it > now }
        .minOrNull()

/**
 * Qué recordar cuando un turno termina en [end]. Si el turno ya está anotado sin diferencia de caja, se pregunta
 * por el cierre. Si el día está vacío, se espera al último turno que pudo trabajarse para avisar una sola vez.
 */
fun reminderAt(end: LocalDateTime, shifts: List<Shift>, entries: List<Entry>): Reminder? {
    for (day in listOf(end.toLocalDate().minusDays(1), end.toLocalDate())) {
        val ending = shifts.filter { it.time.endOn(day) == end }
        if (ending.isEmpty()) continue
        val logged = entries.filter { it.date == day }
        if (logged.isEmpty()) {
            if (shifts.none { it.time.endOn(day) > end }) return Reminder(day, null)
        } else {
            ending.find { shift -> logged.any { it.shiftId == shift.id && it.differences.isEmpty() } }
                ?.let { return Reminder(day, it) }
        }
    }
    return null
}
