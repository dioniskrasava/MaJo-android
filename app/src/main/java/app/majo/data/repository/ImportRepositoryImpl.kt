package app.majo.data.repository

import androidx.room.withTransaction
import app.majo.data.local.dao.ActionDao
import app.majo.data.local.dao.ActionPeriodDao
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
    private val noteListDao: NoteListDao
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

            actionDao.insertAll(data.actions.map { it.toEntity() })
            periodDao.insertAll(data.periods.map { it.toEntity() })
            recordDao.insertAll(data.records.map { it.toEntity() })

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
}
