package app.majo.data.local.mappers

import app.majo.data.local.RecordEntity
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.UnitType
import app.majo.domain.model.record.ActionRecord

/**
 * Преобразует сущность записи в доменную модель.
 *
 * Снимок полей (`actionName`, `actionUnit`, `nature`, `pointsPerUnit`) читается как есть:
 * именно он показывает, «как было на момент записи».
 */
fun RecordEntity.toDomain(): ActionRecord = ActionRecord(
    id = id,
    activityId = activityId,
    value = value,
    timestamp = timestamp,
    totalPoints = totalPoints,
    actionName = actionName,
    actionUnit = UnitType.valueOf(actionUnit),
    nature = ActionNature.valueOf(nature),
    pointsPerUnit = pointsPerUnit,
    noteId = noteId
)

/**
 * Преобразует доменную модель записи в сущность.
 */
fun ActionRecord.toEntity(): RecordEntity = RecordEntity(
    id = id,
    activityId = activityId,
    value = value,
    timestamp = timestamp,
    totalPoints = totalPoints,
    actionName = actionName,
    actionUnit = actionUnit.name,
    nature = nature.name,
    pointsPerUnit = pointsPerUnit,
    noteId = noteId
)
