package app.majo.ui.screens.categories

import app.majo.domain.model.action.Category

/**
 * Состояние экрана управления категориями (решение №33, шаг 10).
 *
 * @property categories Список категорий из базы, в порядке создания.
 * @property showEditor Открыт ли диалог добавления/редактирования.
 * @property editingId id редактируемой категории; `null` — режим добавления.
 * @property nameField Текст поля «Название» в диалоге.
 * @property colorField Имя выбранного цвета из палитры в диалоге.
 * @property error Ошибка внутри диалога (пустое имя или дубликат); `null` — нет.
 * @property deleteBlocked Показать диалог «удалить нельзя»: категория не пустая
 *   (удаление только пустых — решение №36).
 */
data class CategoriesState(
    val categories: List<Category> = emptyList(),
    val showEditor: Boolean = false,
    val editingId: Long? = null,
    val nameField: String = "",
    val colorField: String = "Purple",
    val error: String? = null,
    val deleteBlocked: Boolean = false
)
