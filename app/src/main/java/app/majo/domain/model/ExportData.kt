package app.majo.domain.model

import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.model.record.ActionRecord
import kotlinx.serialization.Serializable

/**
 * Полный снимок данных приложения для экспорта/импорта.
 *
 * @property actions Активности.
 * @property records Записи (важно: каждая запись несёт снимок полей активности на момент записи).
 * @property periods Периоды жизни активностей. Без них экспорт потерял бы историю архива.
 */
@Serializable
data class ExportData(
    val actions: List<Action>,
    val records: List<ActionRecord>,
    val periods: List<ActionPeriod> = emptyList()
)
