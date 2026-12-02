package app.majo.ui.screens.matrix

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.Action
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.RecordRepository
import app.majo.ui.screens.settings.MatrixPeriodType
import app.majo.ui.util.atStartOfDay
import kotlinx.coroutines.flow.*
import java.util.Calendar
import java.util.concurrent.TimeUnit

// Обновляем data class MatrixState, добавляем startDate и periodType (опционально)
/**
 * Состояние матрицы.
 *
 * [actions] — список **живых** активностей (без архивных, решение №22), но **до**
 * фильтра природы: экран сам отбирает видимые строки, а этот список нужен,
 * чтобы найти активность для диалога быстрой записи (`state.actions.find { … }`).
 * Архивных здесь нет вовсе — их строкам в матрице не место.
 *
 * [cells] — содержимое ячеек: **все** записи активности за день ([MatrixCell]).
 * Раньше здесь лежала пара «id первой записи + сумма очков», и клик по ячейке
 * открывал только одну запись (баг B8); теперь экран показывает список записей дня.
 */
data class MatrixState(
    val startDate: Long = 0L,
    val actions: List<Action> = emptyList(),
    val days: List<Long> = emptyList(),
    val cells: Map<Pair<Long, Long>, MatrixCell> = emptyMap(),
    val isLoading: Boolean = false,
    val periodType: MatrixPeriodType = MatrixPeriodType.MONTH
)

class MatrixViewModel(
    private val actionRepository: ActionRepository,
    private val recordRepository: RecordRepository
) : ViewModel() {

    private val _periodType = MutableStateFlow(MatrixPeriodType.MONTH)
    private val _currentStartDate = MutableStateFlow(getStartOfCurrentPeriod(MatrixPeriodType.MONTH))

    // Только живые активности: архивные скрыты из матрицы целиком (решение №22).
    private val actionsFlow = actionRepository.getActiveActions()

    // Ячейки периода: все записи активности за день, а не только первая (шаг 6).
    private val cellsFlow = combine(_currentStartDate, _periodType) { start, type ->
        val end = getEndOfPeriod(start, type)
        start to end
    }.flatMapLatest { (start, end) ->
        recordRepository.getRecordsForPeriod(start, end).map { records ->
            groupRecordsByDay(records)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val state: StateFlow<MatrixState> = combine(
        actionsFlow,
        _currentStartDate,
        _periodType,
        cellsFlow
    ) { actions, start, type, cells ->
        val days = generateDays(start, type)
        MatrixState(
            startDate = start,
            actions = actions,
            days = days,
            cells = cells,
            periodType = type
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MatrixState(isLoading = true)
    )

    // Публичный метод для обновления типа периода извне (вызывается из UI при изменении настроек)
    fun updatePeriodType(type: MatrixPeriodType) {
        _periodType.value = type
        // При смене типа переходим на текущий период этого типа
        _currentStartDate.value = getStartOfCurrentPeriod(type)
    }

    fun nextPeriod() {
        _currentStartDate.value = addPeriod(1)
    }

    fun prevPeriod() {
        _currentStartDate.value = addPeriod(-1)
    }

    fun setCurrentPeriod() {
        _currentStartDate.value = getStartOfCurrentPeriod(_periodType.value)
    }

    // Вспомогательные функции
    private fun getStartOfCurrentPeriod(type: MatrixPeriodType): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return when (type) {
            MatrixPeriodType.MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            MatrixPeriodType.WEEK_CALENDAR -> {
                cal.firstDayOfWeek = Calendar.MONDAY
                cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            MatrixPeriodType.WEEK_ROLLING -> {
                cal.add(Calendar.DAY_OF_MONTH, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
        }
    }

    private fun addPeriod(amount: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = _currentStartDate.value }
        when (_periodType.value) {
            MatrixPeriodType.MONTH -> cal.add(Calendar.MONTH, amount)
            MatrixPeriodType.WEEK_CALENDAR, MatrixPeriodType.WEEK_ROLLING -> cal.add(Calendar.DAY_OF_MONTH, amount * 7)
        }
        return cal.timeInMillis
    }

    private fun getEndOfPeriod(start: Long, type: MatrixPeriodType): Long {
        return when (type) {
            MatrixPeriodType.MONTH -> {
                val cal = Calendar.getInstance().apply { timeInMillis = start }
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                cal.timeInMillis
            }
            MatrixPeriodType.WEEK_CALENDAR, MatrixPeriodType.WEEK_ROLLING -> {
                start + TimeUnit.DAYS.toMillis(7) - 1
            }
        }
    }

    private fun generateDays(start: Long, type: MatrixPeriodType): List<Long> {
        return when (type) {
            MatrixPeriodType.MONTH -> {
                val cal = Calendar.getInstance().apply { timeInMillis = start }
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                (1..maxDay).map { day ->
                    cal.set(Calendar.DAY_OF_MONTH, day)
                    cal.timeInMillis.atStartOfDay()
                }
            }
            MatrixPeriodType.WEEK_CALENDAR, MatrixPeriodType.WEEK_ROLLING -> {
                (0..6).map { offset ->
                    val cal = Calendar.getInstance().apply { timeInMillis = start }
                    cal.add(Calendar.DAY_OF_MONTH, offset)
                    cal.timeInMillis.atStartOfDay()
                }
            }
        }
    }
}

