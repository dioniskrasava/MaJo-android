package app.majo.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Сущность базы данных (Entity) для таблицы 'actions'.
 *
 * Класс [ActionEntity] представляет собой схему (структуру) одной строки
 * в таблице 'actions' локальной базы данных Room.
 *
 * @property id Уникальный первичный ключ (Primary Key) записи. Генерируется автоматически.
 * @property name Название активности.
 * @property type Тип активности, хранится как строка (Enum.name).
 * @property unit Единица измерения для активности, хранится как строка (Enum.name).
 * @property pointsPerUnit Количество очков, начисляемых за одну единицу измерения.
 * @property category Название категории активности — имя строки из таблицы `categories`.
 * @property isActive Флаг, указывающий на доступность активности для использования.
 * @property createdAt Временная метка (timestamp) создания записи в миллисекундах.
 * @property nature Природа активности, хранится как строка (Enum.name): USEFUL, NEUTRAL, HARMFUL.
 * @property sortOrder Порядок в ручной сортировке; меньше — выше.
 * @property isDaily Признак ежедневной активности.
 * @property dailyMinValue Минимальное значение для ежедневной активности; null — не задан.
 */

@Entity(tableName = "actions")
data class ActionEntity(

    /**
     * Первичный ключ (Primary Key) таблицы.
     * [autoGenerate = true] позволяет Room автоматически присваивать уникальные,
     * последовательно возрастающие ID при вставке новых записей.
     * По умолчанию [id] установлен в 0, что является сигналом для Room о необходимости генерации.
     */
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,          // ID генерируется Room автоматически

    val name: String,          // Название активности
    val type: String,          // Тип (в домене у тебя ActionType)
    val unit: String,          // Единица измерения (UnitType)
    val pointsPerUnit: Double, // Очков за единицу
    val category: String,      // Имя категории из таблицы `categories` (решение №33)
    val isActive: Boolean,     // Активна ли в списке
    val createdAt: Long,        // Когда была создана
    val color: String = "Purple", // Цвет
    val ticker: String = "",
    // Природа активности строкой, как и остальные enum'ы (см. маппер).
    // DEFAULT 'NEUTRAL' обязателен: старые строки получают значение при миграции 4 → 5.
    @ColumnInfo(defaultValue = "NEUTRAL")
    val nature: String = "NEUTRAL",
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val isDaily: Boolean = false,
    // Nullable: у обычных активностей минимума нет.
    val dailyMinValue: Double? = null,
    // Имя выбранной иконки; '' — не выбиралась, показывается иконка по типу.
    @ColumnInfo(defaultValue = "")
    val icon: String = ""
)