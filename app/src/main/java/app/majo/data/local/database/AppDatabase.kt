package app.majo.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import app.majo.data.local.ActionEntity
import app.majo.data.local.ActionPeriodEntity
import app.majo.data.local.CategoryEntity
import app.majo.data.local.NoteEntity
import app.majo.data.local.NoteListEntity
import app.majo.data.local.RecordEntity
import app.majo.data.local.dao.ActionDao
import app.majo.data.local.dao.ActionPeriodDao
import app.majo.data.local.dao.CategoryDao
import app.majo.data.local.dao.NoteDao
import app.majo.data.local.dao.NoteListDao
import app.majo.data.local.dao.RecordDao
/**
 * Главный класс базы данных приложения, который расширяет [RoomDatabase].
 *
 * Этот класс является точкой входа для доступа к постоянным данным приложения,
 * определенным с помощью библиотеки Room.
 *
 * Аннотация @Database используется для:
 * 1. Перечисления всех сущностей ([entities]), которые будут храниться в базе данных.
 * 2. Указания версии базы данных ([version]). Это критично для миграций.
 * 3. Подключения всех Data Access Objects (DAO).
 *
 * История версий:
 * - 4 — до появления природы активности, ручной сортировки, ежедневных активностей,
 *   снимка полей в записях и периодов жизни.
 * - 5 — природа/сортировка/ежедневность у активности, снимок полей в записи,
 *   таблица `action_periods`, индексы по `records`. Миграция: [AppDatabaseInstance.MIGRATION_4_5].
 * - 6 — таблицы `notes` и `note_lists` для экрана «Заметки».
 *   Миграция: [AppDatabaseInstance.MIGRATION_5_6].
 * - 7 — `records.noteId`: привязка записи к задаче с экрана «Заметки».
 *   Миграция: [AppDatabaseInstance.MIGRATION_6_7].
 * - 8 — `actions.icon`: выбранная пользователем иконка активности.
 *   Миграция: [AppDatabaseInstance.MIGRATION_7_8].
 * - 9 — таблица `categories`: редактируемые категории (решение №33).
 *   Имена enum в `actions.category` переведены на имена из новой таблицы.
 *   Миграция: [AppDatabaseInstance.MIGRATION_8_9].
 */
@Database(
    // entities: Список всех классов-сущностей (таблиц) в базе данных.
    entities = [
        ActionEntity::class, RecordEntity::class, ActionPeriodEntity::class,
        NoteListEntity::class, NoteEntity::class, CategoryEntity::class
    ],
    // version: Версия базы данных. Должна увеличиваться при изменении схемы (например, добавлении столбца).
    version = 9
)
abstract class AppDatabase : RoomDatabase() {

    /**
     * Абстрактная функция, предоставляющая доступ к DAO для сущности Action.
     *
     * Room автоматически генерирует реализацию этого метода.
     * Через этот DAO Репозиторий получает доступ к операциям чтения/записи.
     *
     * @return Экземпляр [ActionDao].
     */
    // Подключаем DAO
    abstract fun actionDao(): ActionDao


    abstract fun recordDao(): RecordDao

    abstract fun actionPeriodDao(): ActionPeriodDao

    abstract fun noteDao(): NoteDao

    abstract fun noteListDao(): NoteListDao

    abstract fun categoryDao(): CategoryDao
}
