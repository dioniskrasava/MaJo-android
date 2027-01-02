package app.majo.data.local.database

/**
 * SQL миграции 8 → 9: таблица категорий (решение №33, шаг 10 плана).
 *
 * Что делает:
 * 1. Создаёт таблицу `categories` и уникальный индекс по имени.
 * 2. Заливает стартовый набор: текущие пять категорий + «Духовность» (№12),
 *    `FITNESS` переименован в «Спорт» (план, шаг 10).
 * 3. Переводит `actions.category` с имён enum на имена из новой таблицы;
 *    неизвестные и пустые значения уходят в «Другое» — читать базу надо
 *    без `valueOf`, иначе старые строки уронили бы маппер.
 *
 * SQL вынесен в [statements], чтобы его же прогонял JVM-тест миграции
 * (см. `Migration8To9Test`) — тот же приём, что у [Migration4To5].
 */
object Migration8To9 {
    val statements: List<String> = listOf(
        "CREATE TABLE IF NOT EXISTS `categories` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`name` TEXT NOT NULL, " +
            "`color` TEXT NOT NULL)",
        "CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)",

        // Стартовый набор. Цвета — имена палитры `ActionColors`.
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (1, 'Спорт', 'Green')",
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (2, 'Продуктивность', 'Blue')",
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (3, 'Здоровье', 'DeepOrange')",
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (4, 'Образование', 'Purple')",
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (5, 'Другое', 'BlueGrey')",
        "INSERT INTO `categories` (`id`, `name`, `color`) VALUES (6, 'Духовность', 'Teal')",

        // Имена enum → имена таблицы. Значения enum в старой базе — только эти пять,
        // но ELSE страхует и от ручных правок, и от пустой строки.
        "UPDATE `actions` SET `category` = CASE `category` " +
            "WHEN 'FITNESS' THEN 'Спорт' " +
            "WHEN 'PRODUCTIVITY' THEN 'Продуктивность' " +
            "WHEN 'HEALTH' THEN 'Здоровье' " +
            "WHEN 'EDUCATION' THEN 'Образование' " +
            "ELSE 'Другое' END"
    )
}
