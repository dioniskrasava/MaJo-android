package app.majo.domain.model.note

import kotlinx.serialization.Serializable

/**
 * Заметка — короткая запись на экране «Заметки».
 *
 * Два вида: простая мысль ([isTask] = false) и задача ([isTask] = true)
 * с отметкой об исполнении. Задача может иметь родителя ([parentId]),
 * дедлайн и планируемое время; привязка к активности трекера опциональна.
 *
 * @property text Текст заметки или название задачи.
 * @property description Необязательное описание (длинный текст).
 * @property parentId Родительская задача (подзадачи внутри одного списка).
 * @property plannedMinutes Планируемое время задачи в минутах.
 * @property actualMinutes Фактическое время в минутах — только когда заметка
 *   не привязана к активности; при привязке факт живёт в записи трекера.
 * @property activityId Необязательная привязка к активности (тег либо задача,
 *   из которой создаётся запись в трекере).
 * @property isPinned Закреплена сверху списка.
 * @property isArchived В архиве (отработано, но нужно для истории).
 */
@Serializable
data class Note(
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
