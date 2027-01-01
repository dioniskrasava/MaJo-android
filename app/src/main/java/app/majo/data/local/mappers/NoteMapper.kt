package app.majo.data.local.mappers

import app.majo.data.local.NoteEntity
import app.majo.data.local.NoteListEntity
import app.majo.data.local.NoteListWithCount
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList

/** Сущность заметки → доменная модель. */
fun NoteEntity.toDomain(): Note = Note(
    id = id,
    listId = listId,
    isTask = isTask,
    text = text,
    description = description,
    parentId = parentId,
    isDone = isDone,
    deadline = deadline,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    activityId = activityId,
    isPinned = isPinned,
    isArchived = isArchived,
    createdAt = createdAt
)

/** Доменная модель заметки → сущность. */
fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    listId = listId,
    isTask = isTask,
    text = text,
    description = description,
    parentId = parentId,
    isDone = isDone,
    deadline = deadline,
    plannedMinutes = plannedMinutes,
    actualMinutes = actualMinutes,
    activityId = activityId,
    isPinned = isPinned,
    isArchived = isArchived,
    createdAt = createdAt
)

/** Сущность списка → доменная модель. */
fun NoteListEntity.toDomain(): NoteList = NoteList(
    id = id,
    name = name,
    isSystem = isSystem
)

/** Доменная модель списка → сущность. */
fun NoteList.toEntity(): NoteListEntity = NoteListEntity(
    id = id,
    name = name,
    isSystem = isSystem
)

/** Проекция «список + число заметок» → доменная модель. */
fun NoteListWithCount.toDomain(): NoteList = NoteList(
    id = list.id,
    name = list.name,
    isSystem = list.isSystem,
    noteCount = noteCount
)
