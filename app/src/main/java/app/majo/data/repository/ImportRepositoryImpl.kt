package app.majo.data.repository

import androidx.room.withTransaction
import app.majo.data.local.dao.ActionDao
import app.majo.data.local.dao.ActionPeriodDao
import app.majo.data.local.dao.RecordDao
import app.majo.data.local.database.AppDatabase
import app.majo.data.local.mappers.toEntity
import app.majo.domain.model.ExportData
import app.majo.domain.repository.ImportRepository
import javax.inject.Inject

/**
 * Реализация импорта поверх Room.
 *
 * Всё внутри одной [AppDatabase.withTransaction]: читатели увидят либо старые,
 * либо новые данные, но не полусмесь. id из файла сохраняются, а AUTOINCREMENT
 * в таблицах поднимет sequence выше импортированного максимума — новые записи
 * после импорта не пересекутся со старыми id.
 *
 * @property database Нужна для транзакции между тремя DAO.
 */
class ImportRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val actionDao: ActionDao,
    private val recordDao: RecordDao,
    private val periodDao: ActionPeriodDao
) : ImportRepository {

    override suspend fun replaceAll(data: ExportData) {
        database.withTransaction {
            // Порядок: сначала удаляем, потом вставляем. FK в схеме нет,
            // но логически периоды и записи ссылаются на активности.
            recordDao.deleteAll()
            periodDao.deleteAll()
            actionDao.deleteAll()

            actionDao.insertAll(data.actions.map { it.toEntity() })
            periodDao.insertAll(data.periods.map { it.toEntity() })
            recordDao.insertAll(data.records.map { it.toEntity() })
        }
    }
}
