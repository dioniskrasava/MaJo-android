package app.majo.data.local.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Объект-синглтон, отвечающий за создание и предоставление единственного
 * экземпляра базы данных [AppDatabase] для всего приложения.
 *
 * Использование синглтона гарантирует, что база данных инициализируется
 * только один раз, что критически важно, так как создание базы данных
 * является ресурсоемкой операцией.
 */
object AppDatabaseInstance {

    /**
     * Поле для хранения единственного экземпляра [AppDatabase].
     *
     * Аннотация @Volatile гарантирует, что изменения, внесенные в INSTANCE
     * одним потоком, будут немедленно видны всем остальным потокам.
     */
    @Volatile
    private var INSTANCE: AppDatabase? = null


    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE actions ADD COLUMN color TEXT NOT NULL DEFAULT 'Purple'")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE actions ADD COLUMN ticker TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * Миграция 4 → 5: природа активности, ручная сортировка, ежедневность,
     * снимок полей в записях и таблица периодов жизни.
     *
     * Важные решения:
     * - **Старые `totalPoints` не пересчитываются** — история не переписывается.
     *   Новые правила очков применяются к новым и редактируемым записям.
     * - Снимок (`actionName`, `actionUnit`, `nature`, `pointsPerUnit`) заполняется
     *   из текущих значений активности через `left join`-подзапросы. У «осиротевших»
     *   записей (активность удалена, записи остались) подзапрос даёт NULL, поэтому
     *   используется `COALESCE(..., '')` / `COALESCE(..., 'NONE')`: запись остаётся
     *   читаемой, а имя UI подставит из ресурса `deleted_activity`.
     * - Активности с `isActive = 1` получают **открытый** период (`to IS NULL`),
     *   с `isActive = 0` — **закрытый** на момент миграции. Так архивированные
     *   активности не «оживут» после перехода на периоды.
     */
    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(database: SupportSQLiteDatabase) {
            // Сам SQL — в Migration4To5.statements: его же прогоняет JVM-тест миграции.
            Migration4To5.statements.forEach(database::execSQL)
        }
    }

    /**
     * Миграция 5 → 6: экран «Заметки» — таблицы списков и заметок.
     *
     * Новые таблицы, существующие не трогаются. Сразу создаётся системный
     * список «Входящий» (id = 1) — в него попадают заметки по умолчанию.
     */
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `note_lists` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, " +
                    "`isSystem` INTEGER NOT NULL)"
            )
            database.execSQL(
                "CREATE TABLE IF NOT EXISTS `notes` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`listId` INTEGER NOT NULL, " +
                    "`isTask` INTEGER NOT NULL, " +
                    "`text` TEXT NOT NULL, " +
                    "`description` TEXT NOT NULL, " +
                    "`parentId` INTEGER, " +
                    "`isDone` INTEGER NOT NULL, " +
                    "`deadline` INTEGER, " +
                    "`plannedMinutes` INTEGER, " +
                    "`actualMinutes` INTEGER, " +
                    "`activityId` INTEGER, " +
                    "`isPinned` INTEGER NOT NULL, " +
                    "`isArchived` INTEGER NOT NULL, " +
                    "`createdAt` INTEGER NOT NULL)"
            )
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_listId` ON `notes` (`listId`)")
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_parentId` ON `notes` (`parentId`)")
            database.execSQL(
                "INSERT INTO `note_lists` (`id`, `name`, `isSystem`) VALUES (1, 'Входящий', 1)"
            )
        }
    }

    /**
     * Миграция 6 → 7: привязка записи к задаче (`records.noteId`).
     *
     * Nullable-колонка без DEFAULT: старые строки получают NULL — запись
     * считается «обычной», созданной не из задачи.
     */
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE records ADD COLUMN noteId INTEGER")
        }
    }

    /**
     * Миграция 7 → 8: иконка активности (`actions.icon`).
     *
     * Старые строки получают `''` — «иконка не выбиралась», UI продолжает
     * показывать иконку по типу активности, как до миграции.
     */
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(database: SupportSQLiteDatabase) {
            database.execSQL("ALTER TABLE actions ADD COLUMN icon TEXT NOT NULL DEFAULT ''")
        }
    }

    /**
     * Миграция 8 → 9: таблица категорий (решение №33, шаг 10 плана).
     *
     * Создаёт `categories`, заливает стартовый набор (5 текущих + «Духовность»,
     * Fitness → Спорт) и переводит `actions.category` на имена из таблицы.
     * Сам SQL — в [Migration8To9.statements]: его же прогоняет JVM-тест.
     */
    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(database: SupportSQLiteDatabase) {
            Migration8To9.statements.forEach(database::execSQL)
        }
    }

    /**
     * Предоставляет синглтон-экземпляр [AppDatabase].
     *
     * Если INSTANCE уже существует, он возвращается. В противном случае
     * база данных инициализируется внутри синхронизированного блока,
     * чтобы предотвратить создание нескольких экземпляров разными потоками
     * (Double-Checked Locking).
     *
     * @param context Контекст приложения, используемый для построения базы данных.
     * @return Единственный экземпляр [AppDatabase].
     */
    fun getDatabase(context: Context): AppDatabase {
        return INSTANCE ?: synchronized(this) {
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "majo_database"
            )
                .addMigrations(
                    MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,
                    MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                    MIGRATION_8_9
                )
                .build().also { db ->
                    INSTANCE = db
                }
        }
    }
}
