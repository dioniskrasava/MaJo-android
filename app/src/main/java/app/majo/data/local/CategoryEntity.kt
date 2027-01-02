package app.majo.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Категория активности — строка таблицы `categories` (решение №33).
 *
 * Категории больше не enum: название выбирает пользователь, поэтому имя —
 * это данные, а не код. То же имя хранится в `actions.category` (без FK,
 * как и остальные связи в этой схеме): переименование обновляет обе стороны
 * одной транзакцией, иначе связь разорвалась бы.
 *
 * @property id Первичный ключ, генерируется автоматически.
 * @property name Название категории; уникально — дубликаты запрещены.
 * @property color Имя цвета из палитры (`ActionColors`), как у цвета активности.
 */
@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val color: String
)
