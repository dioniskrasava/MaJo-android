package app.majo.domain.model.record

import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.UnitType
import kotlinx.serialization.Serializable

/**
 * Модель записи о выполнении активности.
 *
 * Это ключевая **доменная модель** для трекинга. Она представляет собой один
 * зафиксированный факт выполнения, связанный с конкретным [app.majo.domain.model.action.Action]
 * через поле [activityId].
 *
 * Примеры:
 * - "Пробежал 3 км"
 * - "Медитировал 20 минут"
 * - "Сделал 50 отжиманий"
 *
 * totalPoints — кешированное значение,
 * чтобы быстро показывать статистику.
 *
 * @property id Уникальный идентификатор данной записи о выполнении (Primary Key).
 * @property activityId Идентификатор связанной активности [app.majo.domain.model.action.Action].
 * Это внешний ключ, указывающий, к какой активности относится запись.
 * @property value Фактическое значение выполнения (например, 3.0, 20.0).
 * @property timestamp Временная метка (в миллисекундах), когда запись была создана или завершена.
 * @property totalPoints Общее количество очков, полученных за это выполнение.
 * Кешированное (предварительно рассчитанное) значение.
 * @property actionName Снимок названия активности на момент записи. Нужен, чтобы
 * переименование активности не переписывало историю, а удалённая активность
 * оставалась читаемой в журнале.
 * @property actionUnit Снимок единицы измерения на момент записи.
 * @property nature Снимок природы активности на момент записи.
 * @property pointsPerUnit Снимок очков за единицу на момент записи.
 * @property noteId id задачи, из которой создана запись (экран «Заметки»).
 *   null — запись создана как обычная, без задачи. Привязка нужна, чтобы
 *   заметка и запись не разъезжались по времени (ответ №23).
 */
@Serializable
data class ActionRecord(
    val id: Long,
    val activityId: Long,
    val value: Double,
    val timestamp: Long,
    val totalPoints: Double,
    val actionName: String = "",
    val actionUnit: UnitType = UnitType.NONE,
    val nature: ActionNature = ActionNature.NEUTRAL,
    val pointsPerUnit: Double = 0.0,
    val noteId: Long? = null
)
