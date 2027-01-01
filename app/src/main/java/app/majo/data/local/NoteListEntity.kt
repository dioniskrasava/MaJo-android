package app.majo.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Сущность списка заметок (таблица `note_lists`). */
@Entity(tableName = "note_lists")
data class NoteListEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val isSystem: Boolean = false
)
