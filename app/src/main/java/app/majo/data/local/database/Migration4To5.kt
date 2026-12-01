package app.majo.data.local.database

/**
 * SQL миграции 4 → 5 в виде чистого списка строк.
 *
 * Вынесено из объекта `Migration`, чтобы тот же самый SQL можно было прогнать
 * в JVM-тесте на настоящей SQLite (`BundledSQLiteDriver`) без эмулятора.
 * В приложении этот список исполняет [AppDatabaseInstance.MIGRATION_4_5].
 *
 * Решения, которые здесь зашиты:
 * - **Старые `totalPoints` не пересчитываются** — история не переписывается.
 * - Снимок полей в записи заполняется из активности; у «осиротевших» записей
 *   (активность удалена, записи остались) подзапрос даёт NULL, поэтому используется
 *   `COALESCE`.
 * - Активная активность получает открытый период, архивированная — закрытый,
 *   иначе архив «оживёт» после перехода на периоды.
 */
object Migration4To5 {

    /**
     * Порядок важен: сначала колонки, потом заполнение, потом таблица периодов и индексы.
     */
    val statements: List<String> = listOf(
        // --- actions: природа, порядок, ежедневность ---
        "ALTER TABLE actions ADD COLUMN nature TEXT NOT NULL DEFAULT 'NEUTRAL'",
        "ALTER TABLE actions ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE actions ADD COLUMN isDaily INTEGER NOT NULL DEFAULT 0",
        "ALTER TABLE actions ADD COLUMN dailyMinValue REAL",

        // --- records: снимок полей активности на момент записи ---
        "ALTER TABLE records ADD COLUMN actionName TEXT NOT NULL DEFAULT ''",
        "ALTER TABLE records ADD COLUMN actionUnit TEXT NOT NULL DEFAULT 'NONE'",
        "ALTER TABLE records ADD COLUMN nature TEXT NOT NULL DEFAULT 'NEUTRAL'",
        "ALTER TABLE records ADD COLUMN pointsPerUnit REAL NOT NULL DEFAULT 0",

        "UPDATE records SET actionName = COALESCE(" +
            "(SELECT name FROM actions WHERE actions.id = records.activityId), '')",
        "UPDATE records SET actionUnit = COALESCE(" +
            "(SELECT unit FROM actions WHERE actions.id = records.activityId), 'NONE')",
        "UPDATE records SET nature = COALESCE(" +
            "(SELECT nature FROM actions WHERE actions.id = records.activityId), 'NEUTRAL')",
        "UPDATE records SET pointsPerUnit = COALESCE(" +
            "(SELECT pointsPerUnit FROM actions WHERE actions.id = records.activityId), 0)",

        // --- periods: открытые для активных, закрытые для уже архивированных ---
        "CREATE TABLE IF NOT EXISTS `action_periods` (" +
            "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
            "`activityId` INTEGER NOT NULL, " +
            "`from` INTEGER NOT NULL, " +
            "`to` INTEGER)",
        // `from`/`to` — ключевые слова SQLite, поэтому в запросах они в кавычках.
        "INSERT INTO action_periods (activityId, `from`, `to`) " +
            "SELECT id, createdAt, NULL FROM actions WHERE isActive = 1",
        "INSERT INTO action_periods (activityId, `from`, `to`) " +
            "SELECT id, createdAt, CAST(strftime('%s','now') AS INTEGER) * 1000 " +
            "FROM actions WHERE isActive = 0",

        // --- indexes: те же, что Room ожидает по аннотациям сущностей ---
        "CREATE INDEX IF NOT EXISTS `index_records_timestamp` ON `records` (`timestamp`)",
        "CREATE INDEX IF NOT EXISTS `index_records_activityId` ON `records` (`activityId`)",
        "CREATE INDEX IF NOT EXISTS `index_action_periods_activityId` " +
            "ON `action_periods` (`activityId`)"
    )
}
