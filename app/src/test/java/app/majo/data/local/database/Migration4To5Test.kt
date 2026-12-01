package app.majo.data.local.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Тест миграции 4 → 5 на JVM с настоящей SQLite (bundled-драйвер), без эмулятора.
 *
 * Почему не `MigrationTestHelper`: android-вариант `room-testing` требует
 * `Instrumentation` (есть только в инструментальных тестах), а jvm-вариант
 * конфликтует с Android-вариантом `room-runtime` в одном модуле. Поэтому тест
 * делает то же по существу: строит базу версии 4 по **экспортированной схеме**,
 * прогоняет ровно те SQL, что исполняет [AppDatabaseInstance.MIGRATION_4_5],
 * и сверяет получившуюся структуру со схемой версии 5.
 *
 * Что проверяется:
 * - данные не потерялись, снимок полей заполнился из активности;
 * - «осиротевшая» запись (активность удалена) не роняет `NOT NULL`-колонки;
 * - архивированная активность получает закрытый период, активная — открытый;
 * - набор таблиц/колонок/индексов совпадает с тем, что Room ждёт в версии 5.
 */
class Migration4To5Test {

    private val json = Json { ignoreUnknownKeys = true }

    // app/schemas — экспорт kapt'а; рабочая директория тестов — модуль app.
    private fun schema(version: Int): JsonObject {
        // Files.readString/Path.of — API 26, а minSdk 24: в юнит-тестах используем совместимые вызовы.
        val path = Paths.get("schemas", "app.majo.data.local.database.AppDatabase", "$version.json")
        assertTrue("Нет экспортированной схемы $version: $path", Files.exists(path))
        return json.parseToJsonElement(String(Files.readAllBytes(path), Charsets.UTF_8)).jsonObject
    }

    private fun databaseNode(version: Int): JsonObject =
        schema(version).getValue("database").jsonObject

    private fun entitiesOf(version: Int): Map<String, JsonObject> =
        databaseNode(version).getValue("entities").jsonArray
            .map { it.jsonObject }
            .associateBy { it.getValue("tableName").jsonPrimitive.content }

    private fun withDatabase(block: (SQLiteConnection) -> Unit) {
        val dbFile = Files.createTempFile("migration-4-5", ".db")
        try {
            BundledSQLiteDriver().open(dbFile.toString()).use(block)
        } finally {
            Files.deleteIfExists(dbFile)
        }
    }

    private fun SQLiteConnection.queryInt(sql: String): Int =
        prepare(sql).use { st ->
            st.step()
            st.getInt(0)
        }

    @Test
    fun migration4To5_preservesDataAndFillsSnapshot() = withDatabase { db ->
        // --- база версии 4 ровно по экспортированной схеме ---
        entitiesOf(4).values.forEach { entity ->
            db.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", entity.getValue("tableName").jsonPrimitive.content))
        }

        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (1, 'Бег', 'DISTANCE', 'KM', 10.0, 'FITNESS', 1, 1000, 'Purple', 'БЕГ')"
        )
        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (2, 'Курение', 'COUNT', 'REPETITION', 5.0, 'HEALTH', 0, 2000, 'Red', 'КУР')"
        )
        db.execSQL(
            "INSERT INTO records (id, activityId, value, timestamp, totalPoints) " +
                "VALUES (10, 1, 3.0, 1500, 30.0)"
        )
        // Активность 999 удалена, запись осталась — именно этот случай даёт NULL в подзапросе.
        db.execSQL(
            "INSERT INTO records (id, activityId, value, timestamp, totalPoints) " +
                "VALUES (11, 999, 1.0, 1600, 7.0)"
        )

        // --- ровно тот SQL, что исполняет миграция в приложении ---
        Migration4To5.statements.forEach(db::execSQL)

        // Данные на месте.
        assertEquals(2, db.queryInt("SELECT COUNT(*) FROM actions"))
        assertEquals(2, db.queryInt("SELECT COUNT(*) FROM records"))

        // Снимок заполнился из активности.
        db.prepare("SELECT actionName, actionUnit, nature, pointsPerUnit FROM records WHERE id = 10").use { st ->
            st.step()
            assertEquals("Бег", st.getText(0))
            assertEquals("KM", st.getText(1))
            assertEquals("NEUTRAL", st.getText(2))
            assertEquals(10.0, st.getDouble(3), 0.001)
        }

        // Осиротевшая запись: снимок безопасный, но строка читаема.
        db.prepare("SELECT actionName, actionUnit, nature, pointsPerUnit FROM records WHERE id = 11").use { st ->
            st.step()
            assertEquals("", st.getText(0))
            assertEquals("NONE", st.getText(1))
            assertEquals("NEUTRAL", st.getText(2))
            assertEquals(0.0, st.getDouble(3), 0.001)
        }

        // Активная активность → открытый период; архивированная → закрытый.
        db.prepare("SELECT `to` FROM action_periods WHERE activityId = 1").use { st ->
            st.step()
            assertTrue(st.isNull(0))
        }
        db.prepare("SELECT `from`, `to` FROM action_periods WHERE activityId = 2").use { st ->
            st.step()
            assertEquals(2000L, st.getLong(0))
            assertTrue(!st.isNull(1))
        }

        // Новые колонки активности получили дефолты.
        db.prepare("SELECT nature, sortOrder, isDaily, dailyMinValue FROM actions WHERE id = 1").use { st ->
            st.step()
            assertEquals("NEUTRAL", st.getText(0))
            assertEquals(0L, st.getLong(1))
            assertEquals(0L, st.getLong(2))
            assertTrue(st.isNull(3))
        }

        // --- структура совпадает с экспортированной схемой v5 ---
        assertSchemaMatches(db, 5)
    }

    /**
     * Сверяет фактическую БД с экспортированной схемой: набор таблиц,
     * колонки (имя/тип/not null) и индексы.
     *
     * Это замена `room-testing`-валидации: если миграция создала не ту структуру,
     * тест упадает с понятным сообщением, а не в рантайме у пользователя.
     */
    private fun assertSchemaMatches(db: SQLiteConnection, version: Int) {
        val expected = entitiesOf(version)
        val actualTables = mutableSetOf<String>()
        db.prepare("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'").use { st ->
            while (st.step()) actualTables.add(st.getText(0))
        }
        assertEquals(expected.keys.sorted(), actualTables.sorted())

        expected.forEach { (table, entity) ->
            val expectedColumns = entity.getValue("fields").jsonArray.map { field ->
                val f = field.jsonObject
                Triple(
                    f.getValue("columnName").jsonPrimitive.content,
                    f.getValue("affinity").jsonPrimitive.content,
                    // У nullable-колонок Room не пишет notNull вообще.
                    f["notNull"]?.jsonPrimitive?.content?.toBoolean() ?: false
                )
            }.sortedBy { it.first }

            val actualColumns = mutableListOf<Triple<String, String, Boolean>>()
            db.prepare("PRAGMA table_info(`$table`)").use { st ->
                while (st.step()) {
                    actualColumns.add(
                        Triple(st.getText(1), st.getText(2), st.getLong(3) != 0L)
                    )
                }
            }
            assertEquals("Колонки таблицы $table", expectedColumns, actualColumns.sortedBy { it.first })

            val expectedIndices = (entity["indices"] as? kotlinx.serialization.json.JsonArray)
                ?.map { it.jsonObject.getValue("name").jsonPrimitive.content }
                .orEmpty()
                .sorted()

            val actualIndices = mutableListOf<String>()
            db.prepare("PRAGMA index_list(`$table`)").use { st ->
                while (st.step()) actualIndices.add(st.getText(1))
            }
            assertEquals("Индексы таблицы $table", expectedIndices, actualIndices.sorted())
        }
    }
}
