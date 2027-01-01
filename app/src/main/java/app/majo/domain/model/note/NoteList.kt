package app.majo.domain.model.note

/**
 * Список заметок — контейнер заметок, отображается вкладкой на экране.
 *
 * @property isSystem Системный список («Входящий»): создаётся миграцией 5 → 6,
 *   удалению не подлежит.
 * @property noteCount Число заметок в списке (заполняется запросом, в базе
 *   не хранится) — нужно для подтверждения удаления.
 */
data class NoteList(
    val id: Long = 0,
    val name: String,
    val isSystem: Boolean = false,
    val noteCount: Int = 0
)
