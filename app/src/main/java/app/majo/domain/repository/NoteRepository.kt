package app.majo.domain.repository

import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import kotlinx.coroutines.flow.Flow

/** Репозиторий экрана «Заметки»: списки заметок и сами заметки. */
interface NoteRepository {

    companion object {
        /** Системный «Входящий» — создаёт миграция 5 → 6, удалению не подлежит. */
        const val INBOX_LIST_ID = 1L
    }

    /** Все списки в порядке создания (первый — системный «Входящий»). */
    fun getLists(): Flow<List<NoteList>>

    /** Заметки списка: не в архиве, закреплённые сверху, новые ниже. */
    fun getNotesForList(listId: Long): Flow<List<Note>>

    /** Все заметки реактивно — для пометок записей в журнале. */
    fun getAllNotes(): Flow<List<Note>>

    /** Архивные заметки всех списков. */
    fun getArchivedNotes(): Flow<List<Note>>

    suspend fun getListById(id: Long): NoteList?

    suspend fun insertList(list: NoteList): Long

    suspend fun updateList(list: NoteList)

    suspend fun getNoteById(id: Long): Note?

    suspend fun insert(note: Note): Long

    suspend fun update(note: Note)

    /** Отправить заметку в архив или вернуть из него. */
    suspend fun setArchived(id: Long, archived: Boolean)

    /** Удалить заметку навсегда (UI спрашивает подтверждение, корзины нет). */
    suspend fun deleteNote(id: Long)

    /** Все списки синхронно — для экспорта. */
    suspend fun getAllListsSync(): List<NoteList>

    /** Все заметки синхронно — для экспорта. */
    suspend fun getAllNotesSync(): List<Note>

    /**
     * Удаляет список: его заметки сначала переносятся во «Входящий»
     * (история не теряется), затем удаляется сам список.
     */
    suspend fun deleteList(id: Long)
}
