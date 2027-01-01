package app.majo.ui.screens.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.data.local.datastore.SettingsDataStore
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.model.record.ActionRecord
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.NoteRepository
import app.majo.domain.repository.RecordRepository
import app.majo.domain.service.PointsCalculator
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
    private val noteRepository: NoteRepository,
    private val actionRepository: ActionRepository,
    private val recordRepository: RecordRepository,
    private val dataStore: SettingsDataStore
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

    // --- Закреп (этап 7) ---

    /** Максимум закреплённых заметок в списке (настройка подприложения). */
    private val _maxPins = MutableStateFlow(DEFAULT_MAX_PINS)
    val maxPins: StateFlow<Int> = _maxPins

    /** Перечитать лимит — вызывается при открытии меню заметки. */
    fun refreshMaxPins() {
        viewModelScope.launch {
            _maxPins.value = dataStore.getNotesMaxPins()
        }
    }

    /** Закрепить: не больше лимита закрепов в списке (лимит держит и VM). */
    fun pinNote(note: Note) {
        viewModelScope.launch {
            val pinned = notes.value.count { it.isPinned }
            if (pinned < _maxPins.value) {
                noteRepository.update(note.copy(isPinned = true))
            }
        }
    }

    fun unpinNote(note: Note) {
        viewModelScope.launch {
            noteRepository.update(note.copy(isPinned = false))
        }
    }

    // --- Выполнение задачи (этап 5) ---

    /** Задача, для которой открыт диалог подтверждения времени. */
    private val _completionTask = MutableStateFlow<Note?>(null)
    val completionTask: StateFlow<Note?> = _completionTask

    /** Галочка на задаче: открыть диалог подтверждения (только невыполненной). */
    fun onTaskCheck(note: Note) {
        if (!note.isTask || note.isDone) return
        _completionTask.value = note
    }

    fun cancelCompletion() {
        _completionTask.value = null
    }

    /**
     * Подтвердить выполнение задачи.
     *
     * - Привязана к активности: создаётся запись в трекере — факт живёт там,
     *   поле заметки не трогаем (второй источник правды не заводим), значение =
     *   подтверждённые минуты, очки и снимок полей — по общим правилам.
     * - Не привязана: факт сохраняется в самой заметке (`actualMinutes`).
     * - Задача помечается выполненной в обоих случаях.
     */
    fun confirmCompletion(minutesText: String) {
        val note = _completionTask.value ?: return
        val minutes = minutesText.toLongOrNull() ?: 0L
        viewModelScope.launch {
            if (note.activityId != null) {
                if (minutes > 0) {
                    val action = actionRepository.getActionById(note.activityId)
                    if (action != null) {
                        val value = minutes.toDouble()
                        recordRepository.insert(
                            ActionRecord(
                                id = 0,
                                activityId = action.id,
                                value = value,
                                timestamp = System.currentTimeMillis(),
                                totalPoints = PointsCalculator.calculatePoints(action, value),
                                actionName = action.name,
                                actionUnit = action.unit,
                                nature = action.nature,
                                pointsPerUnit = action.pointsPerUnit,
                                noteId = note.id
                            )
                        )
                    }
                }
                noteRepository.update(note.copy(isDone = true))
            } else {
                noteRepository.update(
                    note.copy(
                        isDone = true,
                        actualMinutes = if (minutes > 0) minutes else null
                    )
                )
            }
            _completionTask.value = null
        }
    }

    companion object {
        /**
         * Значение выбранного «списка», означающее раздел «Архив»:
         * показываются архивные заметки всех списков.
         */
        const val ARCHIVE_VIEW = -1L

        /** Дефолт лимита закрепов — до чтения настройки из DataStore. */
        const val DEFAULT_MAX_PINS = 3
    }
}
