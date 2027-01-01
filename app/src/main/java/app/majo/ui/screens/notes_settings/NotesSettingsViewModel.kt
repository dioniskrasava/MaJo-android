package app.majo.ui.screens.notes_settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.data.local.datastore.SettingsDataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Состояние настроек подприложения «Заметки». */
data class NotesSettingsState(
    val maxPinsText: String = "",
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: Boolean = false
)

/** Намерения пользователя на экране настроек. */
sealed interface NotesSettingsEvent {
    data class TextChanged(val value: String) : NotesSettingsEvent
    data object SaveClick : NotesSettingsEvent
    data object SavedHandled : NotesSettingsEvent
}

/**
 * Настройки подприложения «Заметки» (этап 7): пока один параметр —
 * максимальное число закреплённых заметок (ответ №8).
 */
@HiltViewModel
class NotesSettingsViewModel @Inject constructor(
    private val dataStore: SettingsDataStore
) : ViewModel() {

    private val _state = MutableStateFlow(NotesSettingsState())
    val state: StateFlow<NotesSettingsState> = _state

    init {
        viewModelScope.launch {
            _state.update { it.copy(maxPinsText = dataStore.getNotesMaxPins().toString()) }
        }
    }

    fun onEvent(event: NotesSettingsEvent) {
        when (event) {
            is NotesSettingsEvent.TextChanged -> _state.update {
                it.copy(
                    maxPinsText = event.value.filter { c -> c.isDigit() },
                    error = false
                )
            }
            NotesSettingsEvent.SaveClick -> save()
            NotesSettingsEvent.SavedHandled -> _state.update { it.copy(isSaved = false) }
        }
    }

    private fun save() {
        val value = _state.value.maxPinsText.toIntOrNull()
        if (value == null || value < 1) {
            _state.update { it.copy(error = true) }
            return
        }
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            dataStore.setNotesMaxPins(value.coerceAtMost(MAX_PINS_LIMIT))
            _state.update { it.copy(isSaving = false, isSaved = true) }
        }
    }

    private companion object {
        const val MAX_PINS_LIMIT = 50
    }
}
