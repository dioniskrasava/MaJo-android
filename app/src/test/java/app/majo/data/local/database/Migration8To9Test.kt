package app.majo.data.local.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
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
 * Тест миграции 8 → 9 на JVM с настоящей SQLite (bundled-драйвер), без эмулятора.
 *
 * Тот же приём, что у [Migration4To5Test]: база строится по экспортированной
 * схеме версии 8, прогоняется ровно тот SQL, что исполняет
 * [AppDatabaseInstance.MIGRATION_8_9], и результат сверяется со схемой версии 9.
 *
 * Что проверяется:
 * - появляется таблица `categories` c уникальным индексом имени;
 * - стартовый набор: 6 категорий с нужными именами и цветами;
 * - `actions.category` переводится с имён enum на имена таблицы,
 *   неизвестное значение уходит в «Другое»;
 * - активности и их данные не потеряны.
 */
class Migration8To9Test {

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
        val dbFile = Files.createTempFile("migration-8-9", ".db")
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

    private fun SQLiteConnection.queryText(sql: String): String =
        prepare(sql).use { st ->
            st.step()
            st.getText(0)
        }

    /** Создаёт базу версии [version] ровно по экспортированной схеме: таблицы и индексы. */
    private fun SQLiteConnection.createSchema(version: Int) {
        entitiesOf(version).values.forEach { entity ->
            execSQL(
                entity.getValue("createSql").jsonPrimitive.content
                    .replace("\${TABLE_NAME}", entity.getValue("tableName").jsonPrimitive.content)
            )
            (entity["indices"] as? JsonArray)?.forEach { index ->
                execSQL(
                    index.jsonObject.getValue("createSql").jsonPrimitive.content
                        .replace("\${TABLE_NAME}", entity.getValue("tableName").jsonPrimitive.content)
                )
            }
        }
    }

    @Test
    fun migration8To9_createsCategoriesAndRenamesLegacyNames() = withDatabase { db ->
        // --- база версии 8 ровно по экспортированной схеме ---
        db.createSchema(8)

        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (1, 'Бег', 'DISTANCE', 'KM', 10.0, 'FITNESS', 1, 1000, 'Purple', 'БЕГ')"
        )
        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (2, 'Курение', 'COUNT', 'REPETITION', 5.0, 'HEALTH', 0, 2000, 'Red', 'КУР')"
        )
        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (3, 'Чтение', 'TIME', 'MINUTE', 1.0, 'OTHER', 1, 3000, 'Blue', 'ЧТ')"
        )
        // Значение вне enum — проверка ветки ELSE миграции.
        db.execSQL(
            "INSERT INTO actions (id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker) " +
                "VALUES (4, 'Ручная правка', 'COUNT', 'REPETITION', 1.0, 'MYSTERY', 1, 4000, 'Teal', 'РП')"
        )

        // --- ровно тот SQL, что исполняет миграция в приложении ---
        Migration8To9.statements.forEach(db::execSQL)

        // Стартовый набор: 6 категорий.
        assertEquals(6, db.queryInt("SELECT COUNT(*) FROM categories"))
        db.prepare("SELECT name, color FROM categories WHERE id = 1").use { st ->
            st.step()
            assertEquals("Спорт", st.getText(0))
            assertEquals("Green", st.getText(1))
        }
        db.prepare("SELECT name, color FROM categories WHERE id = 5").use { st ->
            st.step()
            assertEquals("Другое", st.getText(0))
            assertEquals("BlueGrey", st.getText(1))
        }
        db.prepare("SELECT name, color FROM categories WHERE id = 6").use { st ->
            st.step()
            assertEquals("Духовность", st.getText(0))
            assertEquals("Teal", st.getText(1))
        }

        // Имена enum переведены на имена таблицы; неизвестное → «Другое».
        assertEquals("Спорт", db.queryText("SELECT category FROM actions WHERE id = 1"))
        assertEquals("Здоровье", db.queryText("SELECT category FROM actions WHERE id = 2"))
        assertEquals("Другое", db.queryText("SELECT category FROM actions WHERE id = 3"))
        assertEquals("Другое", db.queryText("SELECT category FROM actions WHERE id = 4"))

        // Данные активностей не тронуты.
        assertEquals(4, db.queryInt("SELECT COUNT(*) FROM actions"))
        assertEquals("Бег", db.queryText("SELECT name FROM actions WHERE id = 1"))

        // --- структура совпадает с экспортированной схемой v9 ---
        assertSchemaMatches(db, 9)
    }

    /**
     * Сверяет фактическую БД с экспортированной схемой: набор таблиц,
     * колонки (имя/тип/not null) и индексы. Тот же приём, что в
     * [Migration4To5Test]: миграция, создавшая не ту структуру, падает здесь,
     * а не в рантайме у пользователя.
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

            val expectedIndices = (entity["indices"] as? JsonArray)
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
