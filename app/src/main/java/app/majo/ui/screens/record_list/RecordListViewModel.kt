// Файл: /home/ivan/AndroidStudioProjects/MaJo-android/app/src/main/java/app/majo/ui/screens/recordlist/RecordListViewModel.kt

package app.majo.ui.screens.record_list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.Action
import app.majo.domain.model.record.ActionRecord
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.NoteRepository
import app.majo.domain.repository.RecordRepository
import app.majo.ui.util.atStartOfDay
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class RecordListViewModel @Inject constructor(
    private val actionRepository: ActionRepository,
    private val recordRepository: RecordRepository,
    private val noteRepository: NoteRepository
) : ViewModel() {

    // Текущий день, который мы отображаем (в миллисекундах начала дня)
    private val _currentDayStartMs = MutableStateFlow(System.currentTimeMillis().atStartOfDay())
    val currentDayStartMs: StateFlow<Long> = _currentDayStartMs

    // Flow, который загружает записи в зависимости от выбранного дня
    private val recordsFlow: Flow<List<ActionRecord>> = _currentDayStartMs
        .flatMapLatest { dayStart ->
            val dayEnd = dayStart + TimeUnit.DAYS.toMillis(1) - 1 // Конец дня
            recordRepository.getRecordsForPeriod(dayStart, dayEnd)
        }

    // Все активности (для сопоставления ID и имени)
    private val activitiesFlow = actionRepository.getActions()

    /**
     * Только ежедневные активности для блока «Обязательное на сегодня» (шаг 8).
     *
     * Фильтрация здесь грубая (`isDaily`), окончательное правило — [isRequiredToday]
     * в домене: вредные и архивные в блок не попадают. Так список активности
     * не пересчитывается лишний раз, а правило остаётся одно.
     */
    val dailyActions: StateFlow<List<Action>> = activitiesFlow
        .map { list -> list.filter { it.isDaily } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    /**
     * Названия заметок (id → текст): для пометки в журнале, что запись
     * создана из задачи на экране «Заметки».
     */
    val noteNames: StateFlow<Map<Long, String>> = noteRepository.getAllNotes()
        .map { notes -> notes.associate { it.id to it.text } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    /**
     * Записи выбранного дня **как список**.
     *
     * Нужны блоку обязательного: он складывает значения записей по активности,
     * а `recordsWithActivities` — карта, где ключом служит сама запись (совпадение
     * всех полей схлопывает строки, см. PITFALLS). Считать по карте — значит
     * терять «вторую медитацию по 20 минут».
     */
    val dayRecords: StateFlow<List<ActionRecord>> = recordsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Объединенный Flow для UI: записи + их соответствующие имена активностей
    val recordsWithActivities: StateFlow<Map<ActionRecord, Action?>> =
        combine(recordsFlow, activitiesFlow) { records, activities ->
            records.associateWith { record ->
                activities.find { it.id == record.activityId }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyMap()
        )

    /**
     * Переключает отображаемый день на предыдущий (например, со Сегодня на Вчера).
     */
    fun goToPreviousDay() {
        _currentDayStartMs.value -= TimeUnit.DAYS.toMillis(1)
    }

    /**
     * Переключает отображаемый день на следующий (например, со Вчера на Сегодня).
     */
    fun goToNextDay() {
        if (_currentDayStartMs.value < System.currentTimeMillis().atStartOfDay()) {
            _currentDayStartMs.value += TimeUnit.DAYS.toMillis(1)
        }
    }

    fun setDay(dayStart: Long) {
        _currentDayStartMs.value = dayStart
    }
}
