package com.midey.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun `acepta coma y punto como decimal`() {
        assertEquals(1250L, Money.parseCents("12.50"))
        assertEquals(1250L, Money.parseCents("12,5"))
        assertEquals(50L, Money.parseCents(".5"))
        assertEquals(1200L, Money.parseCents(" 12 "))
        assertEquals(5L, Money.parseCents("0.05"))
    }

    @Test
    fun `acepta separador de miles`() {
        assertEquals(125050L, Money.parseCents("1,250.50"))
        assertEquals(125050L, Money.parseCents("1.250,50"))
        assertEquals(1_500_000L, Money.parseCents("15.000"))
    }

    @Test
    fun `rechaza lo que no es un monto`() {
        listOf("", "abc", "-5", "1.2.3", "0.500", "12.", "1,25,000", "9".repeat(40)).forEach {
            assertNull(it, Money.parseCents(it))
        }
    }

    @Test
    fun `muestra montos completos y cortos`() {
        assertEquals("S/ 1,250.50", Money.format(125050, "S/"))
        assertEquals("12.50", Money.compact(-1250))
        assertEquals("20", Money.compact(2000))
        assertEquals("151", Money.compact(15060))
        assertEquals("15k", Money.compact(1_500_000))
    }

    @Test
    fun `editar un monto no lo cambia`() {
        listOf(1L, 1250L, 125050L, 1_500_000L).forEach {
            assertEquals(it, Money.parseCents(Money.toInput(it)))
        }
    }
}
