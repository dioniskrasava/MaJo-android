package app.majo.domain.model.action

/**
 * Категория активности (решение №33): строка таблицы `categories`, а не enum.
 *
 * Название и цвет выбирает пользователь, поэтому это данные. Имя категории —
 * ключ связи с активностью (`Action.category`): оно же хранится в `actions.category`.
 *
 * @property id Идентификатор в таблице `categories`.
 * @property name Название, которое видит пользователь; уникально.
 * @property color Имя цвета из палитры [ActionColors] (например, "Green").
 */
data class Category(
    val id: Long,
    val name: String,
    val color: String
)
