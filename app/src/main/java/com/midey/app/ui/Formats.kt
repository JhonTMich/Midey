package com.midey.app.ui

import com.midey.app.domain.ShiftTime
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Spanish: Locale = Locale.forLanguageTag("es-PE")
private val DayFormat = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Spanish)
private val ShortDayFormat = DateTimeFormatter.ofPattern("EEE d", Spanish)
private val WeekdayFormat = DateTimeFormatter.ofPattern("EEEE", Spanish)
private val MonthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", Spanish)
private val ShortMonthFormat = DateTimeFormatter.ofPattern("LLL", Spanish)
private val MonthNameFormat = DateTimeFormatter.ofPattern("LLLL", Spanish)

fun String.capitalized(): String = replaceFirstChar { it.titlecase(Spanish) }

fun LocalDate.longLabel(): String = format(DayFormat)
fun LocalDate.shortLabel(): String = format(ShortDayFormat).replace(".", "").capitalized()
fun LocalDate.weekday(): String = format(WeekdayFormat)
fun YearMonth.label(): String = format(MonthFormat).capitalized()
fun YearMonth.shortLabel(): String = format(ShortMonthFormat).replace(".", "").capitalized()
fun YearMonth.monthName(): String = format(MonthNameFormat).lowercase(Spanish)

fun timeLabel(minute: Int, is24Hour: Boolean): String {
    val hour = minute / 60
    val minutes = "%02d".format(Locale.US, minute % 60)
    if (is24Hour) return "%02d".format(Locale.US, hour) + ":$minutes"
    return "${if (hour % 12 == 0) 12 else hour % 12}:$minutes ${if (hour < 12) "a. m." else "p. m."}"
        .replace(' ', '\u00A0')
}

fun ShiftTime.label(is24Hour: Boolean): String =
    "${timeLabel(startMinute, is24Hour)} – ${timeLabel(endMinute, is24Hour)}"

fun durationLabel(minutes: Int): String =
    if (minutes % 60 == 0) "${minutes / 60} h" else "${minutes / 60} h ${minutes % 60} min"

fun count(amount: Int, one: String, many: String): String = "$amount ${if (amount == 1) one else many}"
