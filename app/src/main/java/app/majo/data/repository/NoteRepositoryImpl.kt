package app.majo.data.repository

import app.majo.data.local.dao.NoteDao
import app.majo.data.local.dao.NoteListDao
import app.majo.data.local.mappers.toDomain
import app.majo.data.local.mappers.toEntity
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.repository.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class NoteRepositoryImpl @Inject constructor(
    private val noteDao: NoteDao,
    private val noteListDao: NoteListDao
) : NoteRepository {

    override fun getLists(): Flow<List<NoteList>> =
        noteListDao.getAllWithCount().map { list -> list.map { it.toDomain() } }

    override fun getNotesForList(listId: Long): Flow<List<Note>> =
        noteDao.getByList(listId).map { list -> list.map { it.toDomain() } }

    override fun getAllNotes(): Flow<List<Note>> =
        noteDao.getAll().map { list -> list.map { it.toDomain() } }

    override fun getArchivedNotes(): Flow<List<Note>> =
        noteDao.getArchived().map { list -> list.map { it.toDomain() } }

    override suspend fun getListById(id: Long): NoteList? =
        noteListDao.getById(id)?.toDomain()

    override suspend fun insertList(list: NoteList): Long =
        noteListDao.insert(list.toEntity())

    override suspend fun updateList(list: NoteList) =
        noteListDao.update(list.toEntity())

    override suspend fun getNoteById(id: Long): Note? =
        noteDao.getById(id)?.toDomain()

    override suspend fun insert(note: Note): Long =
        noteDao.insert(note.toEntity())

    override suspend fun update(note: Note) =
        noteDao.update(note.toEntity())

    override suspend fun setArchived(id: Long, archived: Boolean) =
        noteDao.setArchived(id, archived)

    override suspend fun deleteNote(id: Long) =
        noteDao.delete(id)

    override suspend fun getAllListsSync(): List<NoteList> =
        noteListDao.getAllListsSync().map { it.toDomain() }

    override suspend fun getAllNotesSync(): List<Note> =
        noteDao.getAllNotesSync().map { it.toDomain() }

    override suspend fun deleteList(id: Long) {
        // Системный «Входящий» не удаляется — страховка на случай, если
        // UI-проверка будет обойдена.
        if (id == NoteRepository.INBOX_LIST_ID) return
        noteDao.moveToList(fromListId = id, toListId = NoteRepository.INBOX_LIST_ID)
        noteListDao.delete(id)
    }
}
