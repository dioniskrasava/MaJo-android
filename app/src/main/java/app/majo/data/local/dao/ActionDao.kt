package app.majo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.majo.data.local.ActionEntity
import app.majo.data.local.ActionWithStatus
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) для работы с сущностью [ActionEntity]
 * в локальной базе данных Room.
 *
 * Предоставляет основные методы для выполнения CRUD-операций
 * (Создание, Чтение, Обновление, Удаление) над таблицей 'actions'.
 * Room автоматически генерирует всю необходимую реализацию этого интерфейса.
 *
 * **Статус архива** здесь не колонка, а открытый период жизни: чтения
 * возвращают [ActionWithStatus], где `activeNow` посчитан по `action_periods`
 * (`to IS NULL`). Так источник истины один (решение №20 от 2026-12-01).
 */
// объект доступа к базе данных?
@Dao
interface ActionDao {

    /**
     * Возвращает поток (Flow) всех активностей с их текущим статусом архива.
     *
     * Это реактивный метод: он будет автоматически испускать новые списки,
     * как только данные в таблицах 'actions' или 'action_periods' изменятся.
     * Записи отсортированы по времени создания (`createdAt`) в порядке убывания
     * (самые новые активности будут первыми).
     *
     * @return [Flow] списка [ActionWithStatus].
     */
    @Query(
        """
        SELECT actions.*,
               EXISTS(
                   SELECT 1 FROM action_periods
                   WHERE action_periods.activityId = actions.id
                     AND action_periods.`to` IS NULL
               ) AS activeNow
        FROM actions
        ORDER BY sortOrder ASC, createdAt DESC
        """
    )
    fun getActions(): Flow<List<ActionWithStatus>>

    /**
     * Только «живые» активности (есть открытый период). Реактивно.
     *
     * Используется матрицей: архивные строки в матрицу не попадают (решение №22).
     */
    @Query(
        """
        SELECT actions.*, 1 AS activeNow
        FROM actions
        WHERE EXISTS(
            SELECT 1 FROM action_periods
            WHERE action_periods.activityId = actions.id
              AND action_periods.`to` IS NULL
        )
        ORDER BY sortOrder ASC, createdAt DESC
        """
    )
    fun getActiveActions(): Flow<List<ActionWithStatus>>

    /**
     * Получает одну конкретную запись активности по ее уникальному идентификатору.
     *
     * Является **suspend**-функцией, что указывает на выполнение в корутине
     * и блокирующую операцию ввода/вывода, которую нельзя вызывать из главного потока.
     *
     * @param id Уникальный Long-идентификатор записи.
     * @return Сущность [ActionEntity] или null, если запись не найдена.
     */
    @Query("SELECT * FROM actions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ActionEntity?

    /**
     * Вставляет новую запись активности в базу данных.
     *
     * Использует аннотацию [Insert] от Room.
     * Является suspend-функцией.
     *
     * @param action Сущность [ActionEntity] для вставки.
     * @return [Long] — Row ID новой вставленной записи.
     */
    @Insert
    suspend fun insert(action: ActionEntity): Long

    /**
     * Обновляет существующую запись активности в базе данных.
     *
     * Использует аннотацию [Update] от Room.
     * **Важно:** Room идентифицирует запись для обновления по ее первичному ключу (primary key),
     * который должен быть задан в [ActionEntity].
     * Является suspend-функцией.
     *
     * @param action Сущность [ActionEntity] с обновленными данными.
     */
    @Update
    suspend fun update(action: ActionEntity)

    /**
     * Удаляет запись активности по ее уникальному идентификатору.
     *
     * Использует прямой SQL-запрос. Является suspend-функцией.
     *
     * Разрешено только для активностей **без записей** (см. `ActionRepository.delete`).
     *
     * @param id Уникальный Long-идентификатор записи, которую нужно удалить.
     */
    @Query("DELETE FROM actions WHERE id = :id")
    suspend fun delete(id: Long)

    /**
     * Синхронная колонка `isActive` — зеркало статуса архива.
     *
     * Отдельный небольшой запрос, чтобы не тащить всю [ActionEntity] ради флага,
     * который нужно синхронизировать с периодами.
     */
    @Query("UPDATE actions SET isActive = :isActive WHERE id = :id")
    suspend fun setActiveFlag(id: Long, isActive: Boolean)

    @Query("SELECT * FROM actions ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getAllActionsSync(): List<ActionEntity>

    /**
     * Записывает номер позиции ручной сортировки.
     *
     * Вызывается репозиторием внутри транзакции, когда пользователь перетащил карточку:
     * `sortOrder` пересчитывается для всего списка сразу, иначе порядок «дрожит»
     * между двумя запросами.
     */
    @Query("UPDATE actions SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)

    /**
     * Наибольший номер ручной сортировки; `null`, если активностей нет.
     *
     * Новая активность получает `max + 1` и встаёт в конец списка, а не в начало:
     * при `sortOrder = 0` она оказалась бы выше всех, и «добавил — потерял из вида»
     * стало бы нормой.
     */
    @Query("SELECT MAX(sortOrder) FROM actions")
    suspend fun getMaxSortOrder(): Int?

    /**
     * Удаляет все активности — для импорта «замена всего» (решение №27).
     * Вызывается только внутри транзакции замены, не из обычного UI.
     */
    @Query("DELETE FROM actions")
    suspend fun deleteAll()

    /**
     * Вставляет активности с их id (импорт). Room сохраняет ненулевой id,
     * а AUTOINCREMENT поднимет sqlite_sequence выше импортированного максимума,
     * поэтому новые записи после импорта не столкнутся со старыми id.
     */
    @Insert
    suspend fun insertAll(actions: List<ActionEntity>)

}
