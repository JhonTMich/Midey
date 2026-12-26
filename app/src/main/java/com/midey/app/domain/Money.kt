package com.midey.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

/** El dinero se guarda siempre en céntimos enteros. */
object Money {
    private const val MAX_CENTS = 99_999_999_99L
    private val plain = Regex("""\d+""")
    private val decimal = Regex("""(\d*)[.,](\d{1,2})""")
    private val commaGroups = Regex("""([1-9]\d{0,2}(?:,\d{3})+)(?:\.(\d{1,2}))?""")
    private val dotGroups = Regex("""([1-9]\d{0,2}(?:\.\d{3})+)(?:,(\d{1,2}))?""")

    /**
     * Acepta coma o punto como decimal, y ambos como separador de miles: "12,50", "12.5", "1,250.50",
     * "15.000". Devuelve null si el texto no es un monto válido.
     */
    fun parseCents(text: String): Long? {
        val value = text.trim()
        val (whole, fraction) = when {
            plain.matches(value) -> value to ""
            decimal.matches(value) -> decimal.matchEntire(value)!!.destructured.let { (w, f) -> w to f }
            commaGroups.matches(value) -> commaGroups.matchEntire(value)!!.destructured.let { (w, f) -> w to f }
            dotGroups.matches(value) -> dotGroups.matchEntire(value)!!.destructured.let { (w, f) -> w to f }
            else -> return null
        }
        val digits = whole.filter(Char::isDigit).ifEmpty { "0" }
        val cents = BigDecimal("$digits.${fraction.ifEmpty { "0" }}")
            .setScale(2, RoundingMode.UNNECESSARY)
            .unscaledValue()
        return if (cents.bitLength() < 63) cents.toLong().takeIf { it <= MAX_CENTS } else null
    }

    fun format(cents: Long, symbol: String): String = "$symbol ${number("#,##0.00", cents)}"

    /** Texto para volver a editar un monto, sin separador de miles. */
    fun toInput(cents: Long): String = number("0.00", cents)

    /** Versión corta para las celdas del calendario. */
    fun compact(cents: Long): String {
        val amount = abs(cents)
        return when {
            amount >= 1_000_000 -> "${amount / 100_000}k"
            amount >= 10_000 || amount % 100 == 0L -> "${(amount + 50) / 100}"
            else -> number("0.00", amount)
        }
    }

    private fun number(pattern: String, cents: Long): String =
        DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
            .format(BigDecimal.valueOf(abs(cents), 2))
}
