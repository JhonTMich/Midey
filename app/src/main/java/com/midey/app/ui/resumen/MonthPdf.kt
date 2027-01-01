package com.midey.app.ui.resumen

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.midey.app.domain.CashTotal
import com.midey.app.domain.Money
import com.midey.app.ui.count
import com.midey.app.ui.durationLabel
import com.midey.app.ui.label
import com.midey.app.ui.registro.RegistroState
import com.midey.app.ui.shortLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN = 40f
private const val ROW = 18f

private class Column(val title: String, val x: Float, val width: Float, val right: Boolean = false)

private val Columns = listOf(
    Column("Día", MARGIN, 48f),
    Column("Turno", 92f, 104f),
    Column("Horario", 200f, 130f),
    Column("Notas", 334f, 76f),
    Column("Efectivo", 414f, 66f, right = true),
    Column("Tarjeta", 486f, 69f, right = true),
)

/** Guarda el mes en un PDF temporal y abre el menú de compartir. Devuelve false si no se pudo. */
suspend fun shareMonth(context: Context, state: RegistroState, currency: String, is24Hour: Boolean): Boolean = try {
    val uri = withContext(Dispatchers.IO) { writeMonth(context, state, currency, is24Hour) }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Compartir ${state.focus.month.label()}"))
    true
} catch (_: java.io.IOException) {
    false
} catch (_: ActivityNotFoundException) {
    false
}

private fun writeMonth(context: Context, state: RegistroState, currency: String, is24Hour: Boolean): Uri {
    val folder = File(context.cacheDir, "resumenes").apply { mkdirs() }
    val file = File(folder, "Midey ${state.focus.month}.pdf")
    val document = PdfDocument()
    try {
        MonthPdf(document, currency, is24Hour).draw(state)
        file.outputStream().use(document::writeTo)
    } finally {
        document.close()
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.archivos", file)
}

private class MonthPdf(
    private val document: PdfDocument,
    private val currency: String,
    private val is24Hour: Boolean,
) {
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = INK }
    private val bold = TextPaint(text).apply { typeface = Typeface.DEFAULT_BOLD }
    private val title = TextPaint(bold).apply { textSize = 22f }
    private val line = Paint().apply { color = LINE; strokeWidth = 0.7f }
    private lateinit var page: PdfDocument.Page
    private val canvas: Canvas get() = page.canvas
    private var number = 0
    private var y = 0f

    fun draw(state: RegistroState) {
        val summary = state.summary
        newPage()
        y = MARGIN + 20f
        canvas.drawText(state.focus.month.label(), MARGIN, y, title)
        y += 28f
        fact("Faltante", total(summary.shortage))
        fact("Excedente (no descuenta el faltante)", total(summary.surplus))
        fact("Días trabajados", "${summary.workedDays}")
        fact("Días no trabajados", "${summary.daysOff}")
        fact("Horas de turno", durationLabel(summary.workedMinutes))
        fact("Extras y feriados", "${count(summary.extraShifts, "turno extra", "turnos extra")}, ${count(summary.holidayDays, "feriado", "feriados")}")
        y += 14f
        header()
        state.byDay.toSortedMap().values.flatten().forEach { item ->
            if (y + ROW > PAGE_HEIGHT - MARGIN) {
                document.finishPage(page)
                newPage()
                y = MARGIN + ROW
                header()
            }
            val entry = item.entry
            row(
                text,
                entry.date.shortLabel(),
                if (entry.worked) item.name else "No trabajado",
                if (entry.worked) entry.time.label(is24Hour) else "",
                listOfNotNull("Extra".takeIf { entry.isExtra }, "Feriado".takeIf { entry.isHoliday }).joinToString(", "),
                signed(entry.cashCents),
                signed(entry.cardCents),
            )
        }
        document.finishPage(page)
    }

    private fun total(total: CashTotal) =
        Money.format(total.cents, currency) + if (total.cents > 0) " (${total.detail(currency)})" else ""

    /** Con signo: en la misma columna puede haber faltantes y excedentes. */
    private fun signed(cents: Long) =
        if (cents == 0L) "" else (if (cents < 0) "−" else "+") + Money.format(cents, currency)

    private fun newPage() {
        page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, ++number).create())
    }

    private fun fact(label: String, value: String) {
        canvas.drawText(label, MARGIN, y, text)
        canvas.drawText(value, 240f, y, bold)
        y += 16f
    }

    private fun header() {
        row(bold, *Columns.map { it.title }.toTypedArray())
    }

    private fun row(paint: TextPaint, vararg cells: String) {
        Columns.zip(cells).forEach { (column, cell) ->
            val shown = TextUtils.ellipsize(cell, paint, column.width, TextUtils.TruncateAt.END).toString()
            val x = if (column.right) column.x + column.width - paint.measureText(shown) else column.x
            canvas.drawText(shown, x, y, paint)
        }
        canvas.drawLine(MARGIN, y + 5.5f, PAGE_WIDTH - MARGIN, y + 5.5f, line)
        y += ROW
    }

    private companion object {
        const val INK = 0xFF17203A.toInt()
        const val LINE = 0xFFCAD1E0.toInt()
    }
}
