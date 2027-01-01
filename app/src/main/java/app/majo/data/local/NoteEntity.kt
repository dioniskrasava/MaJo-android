package app.majo.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Сущность заметки (таблица `notes`).
 *
 * Структура повторяет доменную модель [app.majo.domain.model.note.Note];
 * миграция 5 → 6 создаёт таблицу целиком, существующие таблицы не трогаются.
 */
@Entity(
    tableName = "notes",
    indices = [
        Index(value = ["listId"]),
        Index(value = ["parentId"])
    ]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val listId: Long,
    val isTask: Boolean = false,
    val text: String = "",
    val description: String = "",
    val parentId: Long? = null,
    val isDone: Boolean = false,
    val deadline: Long? = null,
    val plannedMinutes: Long? = null,
    val actualMinutes: Long? = null,
    val activityId: Long? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = 0
)
