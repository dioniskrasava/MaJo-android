package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.majo.data.local.NoteListEntity
import app.majo.data.local.NoteListWithCount
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteListDao {

    /** Списки с числом заметок в каждом (для подтверждения удаления). */
    @Query(
        "SELECT note_lists.id AS id, note_lists.name AS name, " +
            "note_lists.isSystem AS isSystem, " +
            "(SELECT COUNT(*) FROM notes WHERE notes.listId = note_lists.id) AS noteCount " +
            "FROM note_lists ORDER BY id ASC"
    )
    fun getAllWithCount(): Flow<List<NoteListWithCount>>

    @Query("SELECT * FROM note_lists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NoteListEntity?

    @Insert
    suspend fun insert(list: NoteListEntity): Long

    @Update
    suspend fun update(list: NoteListEntity)

    @Query("DELETE FROM note_lists WHERE id = :id")
    suspend fun delete(id: Long)

    /** Удалить все списки — для импорта «замена всего» (решение №27). */
    @Query("DELETE FROM note_lists")
    suspend fun deleteAll()

    /** Вставляет списки с их id — для импорта. */
    @Insert
    suspend fun insertAll(lists: List<NoteListEntity>)

    @Query("SELECT * FROM note_lists ORDER BY id ASC")
    suspend fun getAllListsSync(): List<NoteListEntity>
}
