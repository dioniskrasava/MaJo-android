package app.majo.data.local.mappers

import app.majo.data.local.ActionEntity
import app.majo.data.local.ActionPeriodEntity
import app.majo.data.local.ActionWithStatus
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionCategory
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.UnitType

/**
 * Файл содержит функции-расширения (Mappers) для преобразования
 * между сущностями базы данных и доменными моделями.
 *
 * Mappers обеспечивают изоляцию слоя данных от слоя бизнес-логики (Domain Layer),
 * гарантируя, что изменения в схеме базы данных не повлияют на основную логику приложения.
 */

/**
 * Преобразует сущность базы данных [ActionEntity] в доменную модель [Action].
 *
 * Enum-поля читаются через `valueOf`, поэтому в базе не должно быть неизвестных
 * строк — за это отвечают дефолты колонок и миграции.
 *
 * @return Соответствующая доменная модель [Action], готовая к использованию в бизнес-логике.
 */
fun ActionEntity.toDomain(): Action = Action(
    id = id,
    name = name,
    // Преобразование строкового значения обратно в Enum-объект
    type = ActionType.valueOf(type),
    unit = UnitType.valueOf(unit),
    pointsPerUnit = pointsPerUnit,
    category = ActionCategory.valueOf(category),
    isActive = isActive,
    createdAt = createdAt,
    color = color,
    ticker = ticker,
    nature = ActionNature.valueOf(nature),
    sortOrder = sortOrder,
    isDaily = isDaily,
    dailyMinValue = dailyMinValue,
    icon = icon
)

/**
 * Преобразует активность вместе с живым статусом архива в доменную модель.
 *
 * `isActive` берётся из [ActionWithStatus.activeNow], а не из колонки
 * `actions.isActive`: источник истины — открытый период жизни (решение №20).
 * Колонка может отставать от периодов, если база правилась вручную.
 *
 * @return Доменная модель, где `isActive = false` означает «в архиве».
 */
fun ActionWithStatus.toDomain(): Action =
    action.toDomain().copy(isActive = activeNow)

/**
 * Преобразует доменную модель [Action] в сущность базы данных [ActionEntity].
 *
 * @return Соответствующая сущность базы данных [ActionEntity], готовая к записи.
 */
fun Action.toEntity(): ActionEntity = ActionEntity(
    id = id,
    name = name,
    // Храним Enum как строку (через .name) для сохранения в Room (TEXT)
    type = type.name,
    unit = unit.name,
    pointsPerUnit = pointsPerUnit,
    category = category.name,
    isActive = isActive,
    createdAt = createdAt,
    color = color,
    ticker = ticker,
    nature = nature.name,
    sortOrder = sortOrder,
    isDaily = isDaily,
    dailyMinValue = dailyMinValue,
    icon = icon
)

/**
 * Преобразует сущность периода [ActionPeriodEntity] в доменную модель [ActionPeriod].
 */
fun ActionPeriodEntity.toDomain(): ActionPeriod = ActionPeriod(
    id = id,
    activityId = activityId,
    from = from,
    to = to
)

/**
 * Преобразует доменную модель [ActionPeriod] в сущность [ActionPeriodEntity].
 */
fun ActionPeriod.toEntity(): ActionPeriodEntity = ActionPeriodEntity(
    id = id,
    activityId = activityId,
    from = from,
    to = to
)
