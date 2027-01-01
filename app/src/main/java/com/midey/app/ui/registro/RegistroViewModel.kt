package com.midey.app.ui.registro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.midey.app.data.Entry
import com.midey.app.data.EntryWithShift
import com.midey.app.data.MideyDao
import com.midey.app.data.Shift
import com.midey.app.domain.Money
import com.midey.app.domain.MonthSummary
import com.midey.app.domain.previousShortage
import com.midey.app.domain.suggestedDay
import com.midey.app.ui.weekday
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Lo que el usuario está mirando. */
data class Focus(val month: YearMonth, val day: LocalDate, val today: LocalDate)

data class RegistroState(
    val focus: Focus,
    val shifts: List<Shift>,
    val byDay: Map<LocalDate, List<EntryWithShift>>,
    val summary: MonthSummary,
    /** Faltante del mes anterior a la misma altura del mes, o null si no hay con qué comparar. */
    val previousShortageCents: Long?,
) {
    val dayEntries: List<EntryWithShift> get() = byDay[focus.day].orEmpty()
}

enum class CashResult(val label: String) { Even("Cuadró"), Short("Faltante"), Over("Excedente") }

/** Cómo cerró una de las dos cajas, tal como se escribe en el formulario. */
data class BoxDraft(val result: CashResult = CashResult.Even, val amount: String = "", val error: Boolean = false) {
    /** Diferencia con su signo, o null si el monto no es válido. */
    val cents: Long? get() = if (result == CashResult.Even) 0L else {
        Money.parseCents(amount)?.takeIf { it > 0 }?.let { if (result == CashResult.Short) -it else it }
    }

    companion object {
        fun of(cents: Long) = when {
            cents < 0 -> BoxDraft(CashResult.Short, Money.toInput(cents))
            cents > 0 -> BoxDraft(CashResult.Over, Money.toInput(cents))
            else -> BoxDraft()
        }
    }
}

/** Formulario de un turno trabajado. Vive en el ViewModel para sobrevivir a los giros de pantalla. */
data class EntryDraft(
    val date: LocalDate,
    val options: List<Shift>,
    val shift: Shift,
    val original: Entry? = null,
    val cash: BoxDraft = BoxDraft(),
    val card: BoxDraft = BoxDraft(),
    val isExtra: Boolean = false,
    val isHoliday: Boolean = false,
) {
    /** El horario solo cambia si se elige otro turno. */
    val time get() = original?.takeIf { it.shiftId == shift.id }?.time ?: shift.time
}

data class UndoMessage(val text: String, val undo: suspend () -> Unit)

@OptIn(ExperimentalCoroutinesApi::class)
class RegistroViewModel(private val dao: MideyDao) : ViewModel() {
    private val focus = MutableStateFlow<Focus?>(null)

    private val _draft = MutableStateFlow<EntryDraft?>(null)
    val draft: StateFlow<EntryDraft?> = _draft.asStateFlow()

    private val _messages = Channel<UndoMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Cada vez que hay que traer esta pantalla al frente. */
    private val _openings = Channel<Unit>(Channel.CONFLATED)
    val openings = _openings.receiveAsFlow()

    val state: StateFlow<RegistroState?> = focus.filterNotNull().flatMapLatest { focus ->
        combine(
            dao.shifts(),
            dao.entries(focus.month.minusMonths(1).atDay(1).toEpochDay(), focus.month.atEndOfMonth().toEpochDay()),
            dao.firstLoggedDay().map { it?.let(LocalDate::ofEpochDay) },
        ) { shifts, loaded, firstDay ->
            val (entries, previous) = loaded.partition { YearMonth.from(it.entry.date) == focus.month }
            RegistroState(
                focus = focus,
                shifts = shifts,
                byDay = entries.groupBy { it.entry.date },
                summary = MonthSummary.of(focus.month, entries, focus.today, firstDay),
                previousShortageCents = previousShortage(focus.month, previous, focus.today),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Al abrir la app, o al volver a ella otro día, se muestra el día que toca registrar. */
    fun onResume(now: LocalDateTime = LocalDateTime.now()) {
        val today = now.toLocalDate()
        if (focus.value?.today == today) return
        viewModelScope.launch {
            val nights = dao.shifts().first().filterNot { it.archived }.map { it.time }
            val day = suggestedDay(now, nights, dao.countOn(today.minusDays(1).toEpochDay()) > 0)
            focus.value = Focus(YearMonth.from(day), day, today)
        }
    }

    fun showMonth(month: YearMonth) = focus.update { current ->
        current?.let { it.copy(month = month, day = if (month == YearMonth.from(it.today)) it.today else month.atDay(1)) }
    }

    /** Abre un día desde fuera de la pantalla, por ejemplo al tocar el recordatorio. */
    fun openDay(day: LocalDate, today: LocalDate = LocalDate.now()) {
        focus.value = Focus(YearMonth.from(day), day, today)
        _openings.trySend(Unit)
    }

    fun select(day: LocalDate) = focus.update { it?.copy(month = YearMonth.from(day), day = day) }

    fun startEntry(shift: Shift) {
        val current = state.value ?: return
        _draft.value = EntryDraft(
            date = current.focus.day,
            options = current.availableShifts(),
            shift = shift,
            // Si el día ya tiene un turno feriado, el segundo turno también lo es.
            isHoliday = current.dayEntries.any { it.entry.isHoliday },
        )
    }

    fun editEntry(entry: EntryWithShift) {
        val current = state.value ?: return
        val shift = current.shifts.find { it.id == entry.entry.shiftId } ?: return
        _draft.value = EntryDraft(
            date = entry.entry.date,
            options = (current.availableShifts() + shift).distinctBy { it.id }.sortedBy { it.startMinute },
            shift = shift,
            original = entry.entry,
            cash = BoxDraft.of(entry.entry.cashCents),
            card = BoxDraft.of(entry.entry.cardCents),
            isExtra = entry.entry.isExtra,
            isHoliday = entry.entry.isHoliday,
        )
    }

    fun updateDraft(change: (EntryDraft) -> EntryDraft) = _draft.update { it?.let(change) }

    fun closeDraft() {
        _draft.value = null
    }

    /** Guarda el turno, o señala los montos que faltan y devuelve false. El formulario lo cierra [closeDraft]. */
    fun saveDraft(): Boolean {
        val draft = _draft.value ?: return false
        val cash = draft.cash.cents
        val card = draft.card.cents
        if (cash == null || card == null) {
            _draft.value = draft.copy(
                cash = draft.cash.copy(error = cash == null),
                card = draft.card.copy(error = card == null),
            )
            return false
        }
        viewModelScope.launch {
            dao.saveWorked(
                Entry(
                    id = draft.original?.id ?: 0,
                    epochDay = draft.date.toEpochDay(),
                    shiftId = draft.shift.id,
                    startMinute = draft.time.startMinute,
                    endMinute = draft.time.endMinute,
                    cashCents = cash,
                    cardCents = card,
                    isExtra = draft.isExtra,
                    isHoliday = draft.isHoliday,
                ),
            )
        }
        return true
    }

    fun markDayOff() {
        val day = focus.value?.day ?: return
        viewModelScope.launch {
            val id = dao.markDayOff(day.toEpochDay()) ?: return@launch
            _messages.send(UndoMessage("${day.shortName()}: no trabajado") { dao.deleteEntry(id) })
        }
    }

    fun delete(entry: Entry) {
        viewModelScope.launch {
            dao.deleteEntry(entry.id)
            _messages.send(
                UndoMessage("${entry.date.shortName()}: eliminado") {
                    // Si entretanto el día se volvió a registrar, no se duplica un día no trabajado.
                    if (entry.worked) dao.saveWorked(entry) else dao.markDayOff(entry.epochDay)
                },
            )
        }
    }
}

/** Turnos vigentes que aún no se registraron en el día elegido. */
fun RegistroState.availableShifts(): List<Shift> {
    val used = dayEntries.mapNotNull { it.entry.shiftId }
    return shifts.filter { !it.archived && it.id !in used }
}

/** "Jueves 31": basta para reconocer el día en un aviso breve. */
private fun LocalDate.shortName() = "${weekday().replaceFirstChar(Char::uppercase)} $dayOfMonth"
