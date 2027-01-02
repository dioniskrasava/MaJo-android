package app.majo.data.repository

import androidx.room.withTransaction
import app.majo.data.local.CategoryEntity
import app.majo.data.local.dao.ActionDao
import app.majo.data.local.dao.ActionPeriodDao
import app.majo.data.local.dao.CategoryDao
import app.majo.data.local.dao.RecordDao
import app.majo.data.local.database.AppDatabase
import app.majo.data.local.mappers.toDomain
import app.majo.data.local.mappers.toEntity
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.model.action.Category
import app.majo.domain.model.action.DeleteBlockedReason
import app.majo.domain.model.action.DeleteResult
import app.majo.domain.repository.ActionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Конкретная реализация интерфейса [ActionRepository].
 *
 * Этот класс является **единственным источником истины (Single Source of Truth)**
 * для данных, связанных с активностями. Он изолирует бизнес-логику (ViewModel)
 * от деталей реализации базы данных (Room/DAO).
 *
 * Почему зависимостей три, а не один DAO: архив живёт в двух таблицах
 * (`actions` + `action_periods`), а правило «непустую не удалять» требует
 * посчитать записи. Все изменения статуса делаются **в одной транзакции**
 * ([AppDatabase.withTransaction]), иначе активность и её период разъедутся
 * при сбое между двумя запросами.
 *
 * @property database База нужна только для транзакций между DAO.
 * @property dao Объект доступа к данным [ActionDao].
 * @property periodDao DAO периодов жизни активности.
 * @property recordDao DAO записей — только для подсчёта перед удалением.
 * @property categoryDao DAO категорий: список, переименование с переносом
 *   активностей и проверка «пустая ли» перед удалением (решение №33/№36).
 */
class ActionRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val dao: ActionDao,
    private val periodDao: ActionPeriodDao,
    private val recordDao: RecordDao,
    private val categoryDao: CategoryDao
) : ActionRepository {

    /**
     * Получает реактивный поток всех активностей из локальной базы данных.
     *
     * Используется оператор **[Flow.map]** для преобразования реактивного потока
     * данных из формата базы данных ([ActionWithStatus]) в формат доменной модели
     * ([Action]) с живым статусом архива.
     *
     * @return [Flow] списка доменных моделей [Action].
     */
    override fun getActions(): Flow<List<Action>> =
        dao.getActions().map { list -> list.map { it.toDomain() } }

    override fun getActiveActions(): Flow<List<Action>> =
        dao.getActiveActions().map { list -> list.map { it.toDomain() } }

    /**
     * Получает одну доменную модель [Action] по ее ID.
     *
     * @param id ID активности.
     * @return [Action] или null, если активность не найдена.
     */
    override suspend fun getActionById(id: Long): Action? {
        val entity = dao.getById(id) ?: return null
        // Статус архива — по периодам: колонка isActive может отставать от них.
        val hasOpenPeriod = periodDao.getOpenPeriod(id) != null
        return entity.toDomain().copy(isActive = hasOpenPeriod)
    }

    /**
     * Вставляет новую активность и сразу открывает её первый период жизни.
     *
     * Без периода новая активность считалась бы архивной: она не попала бы
     * ни в матрицу, ни в обычный выбор записи.
     *
     * @param action Доменная модель [Action] для вставки.
     */
    override suspend fun insert(action: Action) {
        database.withTransaction {
            // Новая активность — в конец ручного порядка, а не в начало:
            // при sortOrder = 0 она оказалась бы выше всех (шаг 7).
            // Номер считается внутри транзакции, иначе две одновременные
            // вставки получили бы одинаковый.
            val nextSortOrder = (dao.getMaxSortOrder() ?: -1) + 1
            val id = dao.insert(action.copy(sortOrder = nextSortOrder).toEntity())
            periodDao.insert(
                ActionPeriod(
                    activityId = id,
                    from = action.createdAt,
                    to = null
                ).toEntity()
            )
        }
    }

    /**
     * Обновляет существующую доменную модель [Action] в базе данных.
     *
     * Необходимое преобразование [Action] в [ActionEntity] выполняется
     * с помощью маппера. Статусом архива этот метод не управляет.
     *
     * @param action Доменная модель [Action] для обновления.
     */
    override suspend fun update(action: Action) {
        // Колонку isActive здесь не трогаем: статусом архива управляют только
        // archive/unarchive, а форма сохраняет активность с тем isActive,
        // который прочитала. Иначе достаточно было бы «сохранить» архивную
        // активность, чтобы её колонка-зеркало разошлась с периодами.
        dao.update(action.toEntity())
    }

    /**
     * Уход в архив: закрывает открытый период «сейчас».
     *
     * Записи не трогаются — это и есть смысл архива вместо удаления.
     *
     * @param id ID активности.
     */
    override suspend fun archive(id: Long) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            periodDao.closeOpenPeriod(id, now)
            dao.setActiveFlag(id, false)
        }
    }

    /**
     * Возврат из архива: открывает новый период «сейчас».
     *
     * Если открытый период уже есть, второй не создаётся: пересекающиеся
     * периоды сломали бы подсчёт «дней без».
     *
     * @param id ID активности.
     */
    override suspend fun unarchive(id: Long) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            if (periodDao.getOpenPeriod(id) == null) {
                periodDao.insert(
                    ActionPeriod(
                        activityId = id,
                        from = now,
                        to = null
                    ).toEntity()
                )
            }
            dao.setActiveFlag(id, true)
        }
    }

    /**
     * Удаляет активность из базы данных по ее ID.
     *
     * Разрешено только для активности **без записей**. Иначе история потеряла бы
     * справочник: записи остались бы без названия, единицы и возможности вернуть
     * активность. В этом случае возвращается [DeleteResult.Blocked] с количеством
     * записей — экран предложит архив.
     *
     * Периоды удаляются вместе с активностью, чтобы не оставалось сирот.
     *
     * @param id ID активности для удаления.
     */
    override suspend fun delete(id: Long): DeleteResult {
        return database.withTransaction {
            val recordsCount = recordDao.countForActivity(id)
            if (recordsCount > 0) {
                DeleteResult.Blocked(DeleteBlockedReason(recordsCount = recordsCount))
            } else {
                periodDao.deleteForActivity(id)
                dao.delete(id)
                DeleteResult.Deleted
            }
        }
    }

    override suspend fun reorder(orderedIds: List<Long>) {
        database.withTransaction {
            // Список может прийти неполным (если его собрали не по всем активностям):
            // тогда недостающие дописываются в конец в прежнем порядке. Иначе
            // отсутствующие сохранили бы старые номера и перемешались бы с новыми.
            val allIds = dao.getAllActionsSync().map { it.id }
            val requested = orderedIds.filter { it in allIds }.distinct()
            val finalOrder = requested + allIds.filter { it !in requested }
            finalOrder.forEachIndexed { index, id -> dao.setSortOrder(id, index) }
        }
    }

    override suspend fun getAllActionsSync(): List<Action> {
        // Синхронный экспорт: статус архива берём по таблице периодов.
        val openPeriodActivityIds = periodDao.getAllSync()
            .filter { it.to == null }
            .map { it.activityId }
            .toSet()
        return dao.getAllActionsSync().map { entity ->
            entity.toDomain().copy(isActive = entity.id in openPeriodActivityIds)
        }
    }

    // --- Категории (решение №33, шаг 10) ---

    override fun getCategories(): Flow<List<Category>> =
        categoryDao.getAll().map { list ->
            list.map { Category(id = it.id, name = it.name, color = it.color) }
        }

    override suspend fun addCategory(name: String, color: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        if (categoryDao.countByName(trimmed) > 0) return false
        categoryDao.insert(CategoryEntity(name = trimmed, color = color))
        return true
    }

    override suspend fun updateCategory(id: Long, name: String, color: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val existing = categoryDao.getById(id) ?: return false
        val renamed = trimmed != existing.name
        if (renamed && categoryDao.countByName(trimmed) > 0) return false
        database.withTransaction {
            categoryDao.update(CategoryEntity(id = id, name = trimmed, color = color))
            // Переименование обязано перенести активности: имя — это связь.
            if (renamed) categoryDao.renameActions(existing.name, trimmed)
        }
        return true
    }

    override suspend fun deleteCategory(id: Long): Boolean = database.withTransaction {
        val existing = categoryDao.getById(id) ?: return@withTransaction false
        // Удалять можно только пустую категорию (решение №36).
        if (categoryDao.countActions(existing.name) > 0) return@withTransaction false
        categoryDao.delete(id)
        true
    }
}
