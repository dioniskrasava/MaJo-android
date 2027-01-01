package app.majo.domain.model

import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.model.record.ActionRecord
import kotlinx.serialization.Serializable

/**
 * Полный снимок данных приложения для экспорта/импорта.
 *
 * @property actions Активности.
 * @property records Записи (важно: каждая запись несёт снимок полей активности на момент записи).
 * @property periods Периоды жизни активностей. Без них экспорт потерял бы историю архива.
 * @property noteLists Списки заметок, @property notes заметки и задачи.
 *   Дефолты пустые — файлы старых версий импортируются как раньше.
 */
@Serializable
data class ExportData(
    val actions: List<Action>,
    val records: List<ActionRecord>,
    val periods: List<ActionPeriod> = emptyList(),
    val noteLists: List<NoteList> = emptyList(),
    val notes: List<Note> = emptyList()
)
