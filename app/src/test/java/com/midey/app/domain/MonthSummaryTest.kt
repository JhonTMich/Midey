package com.midey.app.domain

import com.midey.app.data.Entry
import com.midey.app.data.EntryWithShift
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MonthSummaryTest {
    private val month = YearMonth.of(2026, 12)
    private val today: LocalDate = month.atDay(6)

    private fun worked(
        day: Int, cash: Long = 0, shift: Long = 1, extra: Boolean = false, holiday: Boolean = false, card: Long = 0,
    ) =
        EntryWithShift(
            Entry(
                epochDay = month.atDay(day).toEpochDay(), shiftId = shift, startMinute = 420,
                endMinute = 1140, cashCents = cash, cardCents = card, isExtra = extra, isHoliday = holiday,
            ),
            "Turno $shift", 0,
        )

    private fun off(day: Int) = EntryWithShift(Entry(epochDay = month.atDay(day).toEpochDay(), shiftId = null), null, null)

    private fun summary(vararg entries: EntryWithShift, first: LocalDate? = month.atDay(1)) =
        MonthSummary.of(month, entries.toList(), today, first)

    @Test
    fun `el excedente no descuenta el faltante`() {
        val result = summary(worked(1, -2000), worked(2, 5000), worked(3, -1550))
        assertEquals(3550L, result.shortage.cents)
        assertEquals(5000L, result.surplus.cents)
    }

    @Test
    fun `efectivo y tarjeta no se compensan en un mismo turno`() {
        val both = worked(1, cash = -2000, card = 1500)
        val result = summary(both, worked(2, cash = -100, card = -300))
        assertEquals(CashTotal(2100, 300), result.shortage)
        assertEquals(CashTotal(0, 1500), result.surplus)
        assertEquals(listOf(DayCash(month.atDay(1), 2000, 1500)), cashByDay(listOf(both)))
        assertEquals(listOf("Faltante en efectivo", "Excedente en tarjeta"), both.entry.differences.map { it.label })
    }

    @Test
    fun `un doble turno cuenta como un solo dia`() {
        val result = summary(worked(1, holiday = true), worked(1, shift = 2, extra = true, holiday = true), off(2))
        assertEquals(1, result.workedDays)
        assertEquals(2, result.workedShifts)
        assertEquals(1, result.extraShifts)
        assertEquals(1, result.holidayDays)
        assertEquals(1, result.daysOff)
        assertEquals(24 * 60, result.workedMinutes)
    }

    @Test
    fun `solo quedan pendientes los dias pasados sin registro`() {
        assertEquals(listOf(3, 5), summary(worked(1), off(2), worked(4)).pendingDays.map { it.dayOfMonth })
    }

    @Test
    fun `los dias previos al primer registro no son pendientes`() {
        assertEquals(listOf(5), summary(worked(4), first = month.atDay(4)).pendingDays.map { it.dayOfMonth })
        assertEquals(emptyList<LocalDate>(), summary(first = null).pendingDays)
    }

    @Test
    fun `la caja por dia no compensa un doble turno`() {
        assertEquals(
            listOf(DayCash(month.atDay(2), 300, 500), DayCash(month.atDay(4), 100, 0)),
            cashByDay(listOf(worked(4, -100), worked(1), worked(2, -300), worked(2, 500, shift = 2), off(3))),
        )
    }

    @Test
    fun `el mes en curso se compara con el anterior a la misma fecha`() {
        val previous = listOf(worked(2, -1000), worked(6, -500), worked(7, -9000), worked(3, 4000))
        assertEquals(1500L, previousShortage(month, previous, today))
        assertEquals(10500L, previousShortage(month, previous, today.plusMonths(2)))
        assertEquals(null, previousShortage(month, listOf(worked(7, -9000)), today))
    }
}
