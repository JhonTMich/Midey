package com.midey.app.domain

import com.midey.app.data.Entry

/** El efectivo y los pagos con tarjeta se cuadran por separado al cerrar el turno. */
enum class PayMethod(val label: String) { Cash("efectivo"), Card("tarjeta") }

/** Lo que faltó (negativo) o sobró (positivo) en una de las dos cajas de un turno. */
data class Difference(val method: PayMethod, val cents: Long) {
    val isShortage: Boolean get() = cents < 0
    val label: String get() = (if (isShortage) "Faltante" else "Excedente") + " en ${method.label}"
}

/** Solo las cajas que no cuadraron. Un turno puede tener faltante en una y excedente en la otra. */
val Entry.differences: List<Difference>
    get() = listOf(Difference(PayMethod.Cash, cashCents), Difference(PayMethod.Card, cardCents)).filter { it.cents != 0L }

/** Una suma de faltantes o de excedentes, repartida por caja. */
data class CashTotal(val cashCents: Long, val cardCents: Long) {
    val cents: Long get() = cashCents + cardCents
}

internal fun Iterable<Difference>.shortage() = total { maxOf(-it, 0L) }
internal fun Iterable<Difference>.surplus() = total { maxOf(it, 0L) }

private fun Iterable<Difference>.total(amount: (Long) -> Long): CashTotal {
    fun of(method: PayMethod) = sumOf { if (it.method == method) amount(it.cents) else 0L }
    return CashTotal(of(PayMethod.Cash), of(PayMethod.Card))
}
