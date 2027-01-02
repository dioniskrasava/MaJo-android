package app.majo.data.repository

import androidx.room.withTransaction
import app.majo.data.local.CategoryEntity
import app.majo.data.local.dao.ActionDao
import app.majo.data.local.dao.ActionPeriodDao
import app.majo.data.local.dao.CategoryDao
import app.majo.data.local.dao.NoteDao
import app.majo.data.local.dao.NoteListDao
import app.majo.data.local.dao.RecordDao
import app.majo.data.local.database.AppDatabase
import app.majo.data.local.NoteListEntity
import app.majo.data.local.mappers.toEntity
import app.majo.domain.model.ExportData
import app.majo.domain.repository.ImportRepository
import app.majo.domain.repository.NoteRepository
import javax.inject.Inject

/**
 * Реализация импорта поверх Room.
 *
 * Всё внутри одной [AppDatabase.withTransaction]: читатели увидят либо старые,
 * либо новые данные, но не полусмесь. id из файла сохраняются, а AUTOINCREMENT
 * в таблицах поднимет sequence выше импортированного максимума — новые записи
 * после импорта не пересекутся со старыми id.
 *
 * @property database Нужна для транзакции между DAO.
 */
class ImportRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val actionDao: ActionDao,
    private val recordDao: RecordDao,
    private val periodDao: ActionPeriodDao,
    private val noteDao: NoteDao,
    private val noteListDao: NoteListDao,
    private val categoryDao: CategoryDao
) : ImportRepository {

    override suspend fun replaceAll(data: ExportData) {
        database.withTransaction {
            // Порядок: сначала удаляем, потом вставляем. FK в схеме нет,
            // но логически периоды и записи ссылаются на активности,
            // а заметки — на списки.
            recordDao.deleteAll()
            periodDao.deleteAll()
            actionDao.deleteAll()
            noteDao.deleteAll()
            noteListDao.deleteAll()

            // Файлы, созданные до редактируемых категорий, содержат имена enum;
            // в новой базе их нет — переводим на имена таблицы `categories`.
            // Пустое имя (файл совсем старой версии без поля) тоже уходит в «Другое».
            val importedActions = data.actions.map { action ->
                action.copy(category = legacyCategoryNames[action.category] ?: action.category)
            }
            actionDao.insertAll(importedActions.map { it.toEntity() })
            periodDao.insertAll(data.periods.map { it.toEntity() })
            recordDao.insertAll(data.records.map { it.toEntity() })

            // Категории из файла, которых нет в базе, досоздаём: иначе карточка
            // показала бы осиротевшее имя. Цвет в старых файлах не сохранялся —
            // берём фиолетовый, перекрасить можно на экране «Категории».
            importedActions.map { it.category }.distinct().forEach { name ->
                if (name.isNotBlank() && categoryDao.countByName(name) == 0) {
                    categoryDao.insert(CategoryEntity(name = name, color = "Purple"))
                }
            }

            noteListDao.insertAll(data.noteLists.map { it.toEntity() })
            // Файл старой версии без списков: создаём системный «Входящий»,
            // иначе после импорта не будет ни вкладок, ни места для заметок.
            if (data.noteLists.none { it.id == NoteRepository.INBOX_LIST_ID }) {
                noteListDao.insert(
                    NoteListEntity(
                        id = NoteRepository.INBOX_LIST_ID,
                        name = "Входящий",
                        isSystem = true
                    )
                )
            }
            noteDao.insertAll(data.notes.map { it.toEntity() })
        }
    }

    private companion object {
        /**
         * Имена категорий из файлов, созданных до шага 10: тогда в `Action.category`
         * лежало имя enum. В новой базе категории — строки таблицы, поэтому старые
         * имена переводятся на новые. Ключи — ровно то, что писал старый экспорт.
         */
        val legacyCategoryNames = mapOf(
            "" to "Другое",
            "FITNESS" to "Спорт",
            "PRODUCTIVITY" to "Продуктивность",
            "HEALTH" to "Здоровье",
            "EDUCATION" to "Образование",
            "OTHER" to "Другое"
        )
    }
}
