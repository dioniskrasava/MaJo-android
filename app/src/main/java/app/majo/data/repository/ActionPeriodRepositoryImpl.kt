package app.majo.data.repository

import app.majo.data.local.dao.ActionPeriodDao
import app.majo.data.local.mappers.toDomain
import app.majo.data.local.mappers.toEntity
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.repository.ActionPeriodRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Реализация [ActionPeriodRepository] поверх Room.
 *
 * @property dao DAO таблицы периодов жизни.
 */
class ActionPeriodRepositoryImpl @Inject constructor(
    private val dao: ActionPeriodDao
) : ActionPeriodRepository {

    override fun getPeriods(activityId: Long): Flow<List<ActionPeriod>> =
        dao.getPeriods(activityId).map { list -> list.map { it.toDomain() } }

    override suspend fun getAllSync(): List<ActionPeriod> =
        dao.getAllSync().map { it.toDomain() }

    override suspend fun openPeriod(activityId: Long, from: Long): Long =
        dao.insert(
            ActionPeriod(
                id = 0,
                activityId = activityId,
                from = from,
                to = null
            ).toEntity()
        )

    override suspend fun closeOpenPeriod(activityId: Long, to: Long) {
        dao.closeOpenPeriod(activityId, to)
    }
}
