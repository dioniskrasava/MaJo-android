package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.majo.data.local.ActionPeriodEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) для таблицы периодов жизни активности.
 *
 * Периоды описывают архив: [closeOpenPeriod] закрывает текущий период (уход в архив),
 * [insert] открывает новый (возврат из архива). Активность считается активной,
 * если у неё есть период с `to IS NULL`.
 */
@Dao
interface ActionPeriodDao {

    /**
     * Все периоды конкретной активности, от старых к новым.
     */
    @Query("SELECT * FROM action_periods WHERE activityId = :activityId ORDER BY `from` ASC")
    fun getPeriods(activityId: Long): Flow<List<ActionPeriodEntity>>

    /**
     * Текущий (открытый) период активности или null, если активность в архиве.
     */
    @Query("SELECT * FROM action_periods WHERE activityId = :activityId AND `to` IS NULL LIMIT 1")
    suspend fun getOpenPeriod(activityId: Long): ActionPeriodEntity?

    @Query("SELECT * FROM action_periods WHERE activityId = :activityId ORDER BY `from` ASC")
    suspend fun getPeriodsSync(activityId: Long): List<ActionPeriodEntity>

    @Query("SELECT * FROM action_periods")
    suspend fun getAllSync(): List<ActionPeriodEntity>

    @Insert
    suspend fun insert(period: ActionPeriodEntity): Long

    /**
     * Закрывает открытый период активности: ставит [to]. Если открытого периода нет,
     * UPDATE просто не затронет строк.
     */
    @Query("UPDATE action_periods SET `to` = :to WHERE activityId = :activityId AND `to` IS NULL")
    suspend fun closeOpenPeriod(activityId: Long, to: Long)

    @Query("DELETE FROM action_periods WHERE activityId = :activityId")
    suspend fun deleteForActivity(activityId: Long)

    /** Удаляет все периоды — для импорта «замена всего» (решение №27). */
    @Query("DELETE FROM action_periods")
    suspend fun deleteAll()

    /** Вставляет периоды с их id — для импорта. */
    @Insert
    suspend fun insertAll(periods: List<ActionPeriodEntity>)
}
