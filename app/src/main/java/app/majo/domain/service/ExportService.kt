package app.majo.domain.service

import app.majo.domain.model.ExportData
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionPeriod
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.model.record.ActionRecord
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

object ExportService {
    // ignoreUnknownKeys: файл от более новой версии приложения не должен валить импорт.
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun exportToJson(
        actions: List<Action>,
        records: List<ActionRecord>,
        periods: List<ActionPeriod> = emptyList(),
        noteLists: List<NoteList> = emptyList(),
        notes: List<Note> = emptyList()
    ): String {
        return json.encodeToString(ExportData(actions, records, periods, noteLists, notes))
    }

    /**
     * Обратная операция экспорта: разбирает JSON в [ExportData].
     *
     * Бросает исключение при неверном формате — вызывающий код его ловит
     * и показывает ошибку, данные при этом не трогаются.
     */
    fun importFromJson(text: String): ExportData {
        return json.decodeFromString(text)
    }
}
