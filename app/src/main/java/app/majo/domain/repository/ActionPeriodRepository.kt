package app.majo.domain.repository

import app.majo.domain.model.action.ActionPeriod
import kotlinx.coroutines.flow.Flow

/**
 * Репозиторий периодов жизни активности.
 *
 * Периоды описывают, когда активность была активна: уход в архив закрывает период,
 * возврат открывает новый. Пока архив (шаг 5 плана) не реализован, интерфейс
 * используется экспортом данных и будущим экраном управления архивом.
 */
interface ActionPeriodRepository {

    /**
     * Все периоды конкретной активности, от старых к новым.
     */
    fun getPeriods(activityId: Long): Flow<List<ActionPeriod>>

    /**
     * Все периоды всех активностей — синхронно, для экспорта.
     */
    suspend fun getAllSync(): List<ActionPeriod>

    /**
     * Открывает новый период жизни активности (возврат из архива).
     *
     * @return ID созданного периода.
     */
    suspend fun openPeriod(activityId: Long, from: Long): Long

    /**
     * Закрывает текущий открытый период (уход в архив). Если период уже закрыт,
     * ничего не меняется.
     */
    suspend fun closeOpenPeriod(activityId: Long, to: Long)
}
