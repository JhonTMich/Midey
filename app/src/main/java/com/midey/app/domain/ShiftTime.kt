package com.midey.app.domain

import java.time.LocalDate
import java.time.LocalDateTime

const val MINUTES_PER_DAY = 24 * 60

/** Horario de un turno en minutos desde la medianoche. */
data class ShiftTime(val startMinute: Int, val endMinute: Int) {

    /** Si termina a la misma hora o antes de la que empezó, termina al día siguiente. */
    val crossesMidnight: Boolean get() = endMinute <= startMinute

    val durationMinutes: Int
        get() = if (crossesMidnight) endMinute + MINUTES_PER_DAY - startMinute else endMinute - startMinute

    fun endOn(startDay: LocalDate): LocalDateTime =
        startDay.atStartOfDay().plusMinutes((startMinute + durationMinutes).toLong())
}

/** Horas después de terminar un turno nocturno en las que aún se sugiere registrar el día anterior. */
private const val GRACE_HOURS = 6L

/**
 * Día que conviene mostrar al abrir la app. Un turno cuenta para el día en que empezó, así que quien
 * cierra caja de madrugada debe registrar ayer, no hoy.
 */
fun suggestedDay(now: LocalDateTime, shifts: List<ShiftTime>, yesterdayLogged: Boolean): LocalDate {
    val today = now.toLocalDate()
    if (yesterdayLogged) return today
    val yesterday = today.minusDays(1)
    val closingYesterday = shifts.any {
        it.crossesMidnight && !now.isAfter(it.endOn(yesterday).plusHours(GRACE_HOURS))
    }
    return if (closingYesterday) yesterday else today
}
