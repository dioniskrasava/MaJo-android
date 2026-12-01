package app.majo.data.local

import androidx.room.Embedded

/**
 * Активность вместе с её **живым** статусом архива.
 *
 * Зачем отдельный класс: архив определяется таблицей `action_periods`
 * (есть открытый период — активность живёт, нет — она в архиве), а не колонкой
 * `actions.isActive`. Колонка осталась как зеркало для совместимости со схемой
 * и миграцией, но источником истины служат периоды (решение №20 от 2026-12-01).
 *
 * Поэтому любые чтения активностей возвращают [ActionWithStatus]: запрос сам
 * считает `activeNow` через открытый период, а маппер кладёт это значение
 * в `Action.isActive`. Иначе после архивации и перезапуска UI показывал бы
 * устаревший флаг.
 *
 * @property action Строка таблицы `actions` как есть.
 * @property activeNow true, если у активности есть период с `to IS NULL`.
 */
data class ActionWithStatus(
    @Embedded val action: ActionEntity,
    val activeNow: Boolean
)
