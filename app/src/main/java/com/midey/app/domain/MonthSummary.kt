package com.midey.app.domain

import com.midey.app.data.EntryWithShift
import java.time.LocalDate
import java.time.YearMonth

data class ShiftCount(val shiftId: Long, val name: String, val colorIndex: Int, val count: Int)

/** Caja de un día. Faltante y excedente van aparte porque no se compensan. */
data class DayCash(val date: LocalDate, val shortageCents: Long, val surplusCents: Long)

/** Solo los días con alguna diferencia, en orden. */
fun cashByDay(entries: List<EntryWithShift>): List<DayCash> = entries
    .filter { it.entry.cashCents != 0L }
    .groupBy { it.entry.date }
    .map { (date, list) -> DayCash(date, list.shortage(), list.surplus()) }
    .sortedBy { it.date }

/**
 * Faltante del mes anterior hasta la misma altura que [month], para que un mes a medias no se compare con
 * uno completo. Null si entonces no había registros.
 */
fun previousShortage(month: YearMonth, previous: List<EntryWithShift>, today: LocalDate): Long? {
    val lastDay = if (month == YearMonth.from(today)) today.dayOfMonth else 31
    val comparable = previous.filter { it.entry.date.dayOfMonth <= lastDay }
    return if (comparable.isEmpty()) null else comparable.shortage()
}

private fun List<EntryWithShift>.shortage() = sumOf { maxOf(-it.entry.cashCents, 0L) }
private fun List<EntryWithShift>.surplus() = sumOf { maxOf(it.entry.cashCents, 0L) }

data class MonthSummary(
    val shortageCents: Long,
    val surplusCents: Long,
    val workedDays: Int,
    val daysOff: Int,
    val workedShifts: Int,
    val extraShifts: Int,
    val holidayDays: Int,
    val workedMinutes: Int,
    val byShift: List<ShiftCount>,
    val pendingDays: List<LocalDate>,
) {
    companion object {
        /**
         * Faltante y excedente se suman por separado: lo que sobra no descuenta lo que falta.
         *
         * @param firstLoggedDay primer día registrado en la app. Los días anteriores no se reclaman
         * como pendientes, porque son de antes de empezar a usarla.
         */
        fun of(
            month: YearMonth,
            entries: List<EntryWithShift>,
            today: LocalDate,
            firstLoggedDay: LocalDate?,
        ): MonthSummary {
            val worked = entries.filter { it.entry.worked }
            val logged = entries.mapTo(HashSet()) { it.entry.date }
            val pending = if (firstLoggedDay == null) emptyList() else {
                (1..month.lengthOfMonth()).map(month::atDay)
                    .filter { it < today && it >= firstLoggedDay && it !in logged }
            }
            return MonthSummary(
                shortageCents = worked.shortage(),
                surplusCents = worked.surplus(),
                workedDays = worked.distinctBy { it.entry.epochDay }.size,
                daysOff = entries.filterNot { it.entry.worked }.distinctBy { it.entry.epochDay }.size,
                workedShifts = worked.size,
                extraShifts = worked.count { it.entry.isExtra },
                holidayDays = worked.filter { it.entry.isHoliday }.distinctBy { it.entry.epochDay }.size,
                workedMinutes = worked.sumOf { it.entry.time.durationMinutes },
                byShift = worked.groupBy { it.entry.shiftId ?: 0L }
                    .map { (id, list) -> ShiftCount(id, list.first().name, list.first().colorIndex, list.size) }
                    .sortedByDescending { it.count },
                pendingDays = pending,
            )
        }
    }
}
