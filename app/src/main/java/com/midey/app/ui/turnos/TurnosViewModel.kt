package com.midey.app.ui.turnos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.midey.app.data.MideyDao
import com.midey.app.data.Shift
import com.midey.app.domain.ShiftTime
import com.midey.app.ui.registro.UndoMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShiftDraft(
    val id: Long = 0,
    val name: String = "",
    val startMinute: Int = 7 * 60,
    val endMinute: Int = 19 * 60,
    val colorIndex: Int = 0,
    val nameError: String? = null,
) {
    val time get() = ShiftTime(startMinute, endMinute)
}

const val MAX_SHIFT_NAME = 24

class TurnosViewModel(private val dao: MideyDao) : ViewModel() {
    val shifts: StateFlow<List<Shift>?> = dao.shifts().map { all -> all.filterNot { it.archived } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _draft = MutableStateFlow<ShiftDraft?>(null)
    val draft: StateFlow<ShiftDraft?> = _draft.asStateFlow()

    private val _messages = Channel<UndoMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun create(colorCount: Int) {
        val used = shifts.value.orEmpty().map { it.colorIndex }
        _draft.value = ShiftDraft(colorIndex = (0 until colorCount).firstOrNull { it !in used } ?: 0)
    }

    fun edit(shift: Shift) {
        _draft.value = ShiftDraft(shift.id, shift.name, shift.startMinute, shift.endMinute, shift.colorIndex)
    }

    fun updateDraft(change: (ShiftDraft) -> ShiftDraft) = _draft.update { it?.let(change) }

    fun closeDraft() {
        _draft.value = null
    }

    fun save() {
        val draft = _draft.value ?: return
        val name = draft.name.trim()
        val error = when {
            name.isEmpty() -> "Ponle un nombre, por ejemplo Tarde."
            shifts.value.orEmpty().any { it.id != draft.id && it.name.equals(name, ignoreCase = true) } ->
                "Ya tienes un turno con ese nombre."
            else -> null
        }
        if (error != null) {
            _draft.value = draft.copy(nameError = error)
            return
        }
        _draft.value = null
        viewModelScope.launch {
            dao.saveShift(Shift(draft.id, name, draft.startMinute, draft.endMinute, draft.colorIndex))
        }
    }

    /** Se archiva: los días ya registrados con este turno se conservan. */
    fun delete(id: Long) {
        val name = shifts.value?.find { it.id == id }?.name ?: return
        _draft.value = null
        viewModelScope.launch {
            dao.setShiftArchived(id, true)
            _messages.send(UndoMessage("Turno $name eliminado") { dao.setShiftArchived(id, false) })
        }
    }
}
