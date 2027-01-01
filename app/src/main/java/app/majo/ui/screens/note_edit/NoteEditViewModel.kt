package app.majo.ui.screens.note_edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.Action
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Состояние формы заметки/задачи. */
data class NoteEditState(
    val noteId: Long = -1L,
    val isEditMode: Boolean = false,
    val isTask: Boolean = false,
    val text: String = "",
    val description: String = "",
    val listId: Long = NoteRepository.INBOX_LIST_ID,
    val parentId: Long? = null,
    val deadline: Long? = null,
    val plannedMinutes: String = "",
    val activityId: Long? = null,
    val lists: List<NoteList> = emptyList(),
    val activities: List<Action> = emptyList(),
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val textError: Boolean = false
)

/** Намерения пользователя на экране формы. */
sealed interface NoteEditEvent {
    data class TextChanged(val value: String) : NoteEditEvent
    data class DescriptionChanged(val value: String) : NoteEditEvent
    data class ListChanged(val listId: Long) : NoteEditEvent
    data class DeadlineChanged(val deadline: Long?) : NoteEditEvent
    data class PlannedChanged(val value: String) : NoteEditEvent
    data class ActivityChanged(val activityId: Long?) : NoteEditEvent
    data object SaveClick : NoteEditEvent
    data object SavedHandled : NoteEditEvent
}

/**
 * ViewModel формы создания/редактирования заметки (этап 3).
 *
 * Тип (заметка/задача) задаётся при создании и при редактировании не меняется.
 * Списки и активности трекера читаются реактивно — форма всегда актуальна.
 */
@HiltViewModel
class NoteEditViewModel @Inject constructor(
    private val noteRepository: NoteRepository,
    private val actionRepository: ActionRepository
) : ViewModel() {

    private val _state = MutableStateFlow(NoteEditState())
    val state: StateFlow<NoteEditState> = _state

    init {
        viewModelScope.launch {
            noteRepository.getLists().collect { lists ->
                _state.update { it.copy(lists = lists) }
            }
        }
        viewModelScope.launch {
            actionRepository.getActiveActions().collect { actions ->
                _state.update { it.copy(activities = actions) }
            }
        }
    }

    /** Один раз при открытии экрана: заполнить форму из заметки или дефолтами. */
    fun load(noteId: Long?, defaultListId: Long, isTask: Boolean, parentId: Long?) {
        if (noteId == null) {
            _state.update {
                it.copy(listId = defaultListId, isTask = isTask, parentId = parentId)
            }
            return
        }
        viewModelScope.launch {
            val note = noteRepository.getNoteById(noteId) ?: return@launch
            _state.update {
                it.copy(
                    noteId = note.id,
                    isEditMode = true,
                    isTask = note.isTask,
                    text = note.text,
                    description = note.description,
                    listId = note.listId,
                    parentId = note.parentId,
                    deadline = note.deadline,
                    plannedMinutes = note.plannedMinutes?.toString() ?: "",
                    activityId = note.activityId
                )
            }
        }
    }

    fun onEvent(event: NoteEditEvent) {
        when (event) {
            is NoteEditEvent.TextChanged ->
                _state.update { it.copy(text = event.value, textError = false) }
            is NoteEditEvent.DescriptionChanged ->
                _state.update { it.copy(description = event.value) }
            is NoteEditEvent.ListChanged ->
                _state.update { it.copy(listId = event.listId) }
            is NoteEditEvent.DeadlineChanged ->
                _state.update { it.copy(deadline = event.deadline) }
            is NoteEditEvent.PlannedChanged ->
                _state.update { it.copy(plannedMinutes = event.value) }
            is NoteEditEvent.ActivityChanged ->
                _state.update { it.copy(activityId = event.activityId) }
            NoteEditEvent.SaveClick -> save()
            NoteEditEvent.SavedHandled -> _state.update { it.copy(isSaved = false) }
        }
    }

    private fun save() {
        val s = _state.value
        if (s.text.isBlank()) {
            _state.update { it.copy(textError = true) }
            return
        }
        _state.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            val planned = s.plannedMinutes.toLongOrNull()
            if (s.isEditMode) {
                val existing = noteRepository.getNoteById(s.noteId)
                if (existing != null) {
                    noteRepository.update(
                        existing.copy(
                            text = s.text.trim(),
                            description = s.description.trim(),
                            listId = s.listId,
                            deadline = s.deadline,
                            plannedMinutes = if (s.isTask) planned else null,
                            activityId = s.activityId
                        )
                    )
                }
            } else {
                noteRepository.insert(
                    Note(
                        listId = s.listId,
                        parentId = s.parentId,
                        isTask = s.isTask,
                        text = s.text.trim(),
                        description = s.description.trim(),
                        deadline = s.deadline,
                        plannedMinutes = if (s.isTask) planned else null,
                        activityId = s.activityId,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
            _state.update { it.copy(isSaving = false, isSaved = true) }
        }
    }
}
