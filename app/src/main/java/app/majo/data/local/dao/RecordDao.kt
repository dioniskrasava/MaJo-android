package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.majo.data.local.RecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordDao {

    @Query("SELECT * FROM records WHERE activityId = :activityId ORDER BY timestamp DESC")
    fun getByActivityId(activityId: Long): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    fun getForPeriod(start: Long, end: Long): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecordEntity?

    @Insert
    suspend fun insert(record: RecordEntity): Long

    @Update
    suspend fun update(record: RecordEntity)

    @Query("DELETE FROM records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM records ORDER BY timestamp DESC")
    fun getAllRecords(): Flow<List<RecordEntity>>

    /**
     * Сколько записей у активности.
     *
     * Нужно форме активности: непустую активность нельзя удалить — только
     * отправить в архив, и пользователю надо показать, сколько записей сохранится.
     */
    @Query("SELECT COUNT(*) FROM records WHERE activityId = :activityId")
    suspend fun countForActivity(activityId: Long): Int

    @Query("SELECT * FROM records")
    suspend fun getAllRecordsSync(): List<RecordEntity>

    /** Удаляет все записи — для импорта «замена всего» (решение №27). */
    @Query("DELETE FROM records")
    suspend fun deleteAll()

    /** Вставляет записи с их id — для импорта. */
    @Insert
    suspend fun insertAll(records: List<RecordEntity>)
}