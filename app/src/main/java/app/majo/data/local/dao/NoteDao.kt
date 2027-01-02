package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.majo.data.local.NoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    /** Заметки списка: архив скрыт, закреплённые сверху, новые ниже. */
    @Query(
        "SELECT * FROM notes WHERE listId = :listId AND isArchived = 0 " +
            "ORDER BY isPinned DESC, createdAt DESC"
    )
    fun getByList(listId: Long): Flow<List<NoteEntity>>

    /** Архивные заметки всех списков — раздел «Архив». */
    @Query("SELECT * FROM notes WHERE isArchived = 1 ORDER BY createdAt DESC")
    fun getArchived(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteEntity?

    /** Все заметки реактивно — для пометок в журнале (id → текст). */
    @Query("SELECT * FROM notes")
    fun getAll(): Flow<List<NoteEntity>>

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    /** Переносит все заметки из одного списка в другой (при удалении списка). */
    @Query("UPDATE notes SET listId = :toListId WHERE listId = :fromListId")
    suspend fun moveToList(fromListId: Long, toListId: Long)

    @Query("UPDATE notes SET isArchived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    /** Удалить все заметки — для импорта «замена всего» (решение №27). */
    @Query("DELETE FROM notes")
    suspend fun deleteAll()

    /** Вставляет заметки с их id — для импорта. */
    @Insert
    suspend fun insertAll(notes: List<NoteEntity>)

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSync(): List<NoteEntity>
}
