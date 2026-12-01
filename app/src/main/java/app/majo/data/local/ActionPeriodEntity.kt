package app.majo.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Сущность периода жизни активности (таблица 'action_periods').
 *
 * Хранит отрезки времени, когда активность была активна. Уход в архив закрывает
 * период (заполняет [to]), возврат открывает новый ([to] = null). Так «дни без»
 * можно считать только внутри периодов, не превращая год в архиве в 365 пропусков.
 *
 * @property id Уникальный первичный ключ. Генерируется автоматически.
 * @property activityId Идентификатор активности (таблица 'actions').
 * @property from Начало периода в миллисекундах (включительно).
 * @property to Конец периода в миллисекундах (исключительно); null — период открыт.
 */
@Entity(
    tableName = "action_periods",
    indices = [Index(value = ["activityId"])]
)
data class ActionPeriodEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val activityId: Long,
    val from: Long,
    val to: Long? = null
)
