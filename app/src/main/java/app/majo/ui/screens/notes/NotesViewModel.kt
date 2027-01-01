package app.majo.ui.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel экрана «Заметки» (этап 1–2): списки-вкладки и заметки
 * выбранного списка. Создание/редактирование — этап 3.
 */
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val noteRepository: NoteRepository
) : ViewModel() {

    /** Списки заметок — вкладки на экране. */
    val lists: StateFlow<List<NoteList>> = noteRepository.getLists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Выбранный список. По умолчанию — системный «Входящий» (миграция 5 → 6). */
    private val _selectedListId = MutableStateFlow(NoteRepository.INBOX_LIST_ID)
    val selectedListId: StateFlow<Long> = _selectedListId

    /** Заметки выбранного списка или все архивные — в разделе «Архив». */
    val notes: StateFlow<List<Note>> = _selectedListId
        .flatMapLatest { id ->
            if (id == ARCHIVE_VIEW) noteRepository.getArchivedNotes()
            else noteRepository.getNotesForList(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectList(id: Long) {
        _selectedListId.value = id
    }

    /** Создать список (пустое имя игнорируется). */
    fun createList(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            noteRepository.insertList(NoteList(name = trimmed))
        }
    }

    fun renameList(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val existing = noteRepository.getListById(id) ?: return@launch
            noteRepository.updateList(existing.copy(name = trimmed))
        }
    }

    /** Удалить список: заметки уходят во «Входящий» (см. NoteRepository). */
    fun deleteList(id: Long) {
        viewModelScope.launch {
            noteRepository.deleteList(id)
        }
    }

    fun archiveNote(id: Long) {
        viewModelScope.launch { noteRepository.setArchived(id, true) }
    }

    fun unarchiveNote(id: Long) {
        viewModelScope.launch { noteRepository.setArchived(id, false) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { noteRepository.deleteNote(id) }
    }

    companion object {
        /**
         * Значение выбранного «списка», означающее раздел «Архив»:
         * показываются архивные заметки всех списков.
         */
        const val ARCHIVE_VIEW = -1L
    }
}
