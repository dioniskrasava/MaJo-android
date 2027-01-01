package app.majo.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey


/**Сущность записи активности
 *
 * Помимо собственно значения хранит **снимок** полей активности на момент записи
 * ([actionName], [actionUnit], [nature], [pointsPerUnit]). Это нужно, чтобы
 * переименование активности или смена её очков не переписывали историю, а запись
 * удалённой активности оставалась читаемой.
 *
 * @property id Уникальный первичный ключ (Primary Key) записи. Генерируется автоматически.
 * @property activityId id активности
 * @property value значение (количество)
 * @property timestamp Временная метка
 * @property totalPoints количество очков
 * @property actionName Снимок названия активности на момент записи.
 * @property actionUnit Снимок единицы измерения (Enum.name) на момент записи.
 * @property nature Снимок природы активности (Enum.name) на момент записи.
 * @property pointsPerUnit Снимок очков за единицу на момент записи.
 * */
@Entity(
    tableName = "records",
    indices = [
        // Записи почти всегда выбираются по дню (timestamp) или по активности.
        Index(value = ["timestamp"]),
        Index(value = ["activityId"])
    ]
)
data class RecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val activityId: Long,
    val value: Double,
    val timestamp: Long,
    val totalPoints: Double,
    // DEFAULT обязателен для миграции 4 → 5: старые строки должны получить значение.
    @ColumnInfo(defaultValue = "")
    val actionName: String = "",
    @ColumnInfo(defaultValue = "NONE")
    val actionUnit: String = "NONE",
    @ColumnInfo(defaultValue = "NEUTRAL")
    val nature: String = "NEUTRAL",
    @ColumnInfo(defaultValue = "0")
    val pointsPerUnit: Double = 0.0,
    // Привязка к задаче с экрана «Заметки» (миграция 6 → 7); NULL у обычных записей.
    val noteId: Long? = null
)
