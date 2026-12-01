package app.majo.ui.screens.add_record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.isSelectableForRecord
import app.majo.domain.model.record.ActionRecord
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.RecordRepository
import app.majo.domain.service.HappenedValue
import app.majo.domain.service.PointsCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar

class AddRecordViewModel(
    private val actionRepository: ActionRepository,
    private val recordRepository: RecordRepository
) : ViewModel() {

    // 1. Список всех доступных активностей
    private val _activities = MutableStateFlow<List<Action>>(emptyList())
    val activities: StateFlow<List<Action>> = _activities.asStateFlow()

    // 2. Выбранная активность и введенное значение
    private val _selectedAction = MutableStateFlow<Action?>(null)
    val selectedAction: StateFlow<Action?> = _selectedAction.asStateFlow()

    private val _recordValue = MutableStateFlow("")
    val recordValue: StateFlow<String> = _recordValue.asStateFlow()

    // Рассчитанное количество очков (отображается на UI)
    private val _calculatedPoints = MutableStateFlow(0.0)
    val calculatedPoints: StateFlow<Double> = _calculatedPoints.asStateFlow()

    // Поле состояния для времени
    private val _timestamp = MutableStateFlow(System.currentTimeMillis())
    val timestamp: StateFlow<Long> = _timestamp

    // Режим редактирования
    private val _isEditMode = MutableStateFlow(false)
    val isEditMode: StateFlow<Boolean> = _isEditMode.asStateFlow()

    private val _editId = MutableStateFlow<Long?>(null)
    val editId: StateFlow<Long?> = _editId.asStateFlow()

    // Добавление бинарной активности (Да/Нет)
    private val _showNumberInput = MutableStateFlow(false)
    val showNumberInput: StateFlow<Boolean> = _showNumberInput.asStateFlow()

    /**
     * Показывать ли архивные активности в выпадающем списке (решение П3).
     *
     * По умолчанию false: архивные скрыты, иначе список постепенно превращается
     * в свалку. Но записать что-то задним числом в архивную активность можно
     * (решение №21) — для этого пользователь сам включает переключатель.
     * Это разовый выбор экрана, а не настройка приложения.
     */
    private val _showArchived = MutableStateFlow(false)
    val showArchived: StateFlow<Boolean> = _showArchived.asStateFlow()

    init {
        viewModelScope.launch {
            actionRepository.getActions().collect { list ->
                _activities.value = list
                // Выбираем первую активность только если нет выбранной и не в режиме редактирования
                // По умолчанию подставляем первую **живую** активность: архивная
                // не должна выбираться сама собой, иначе новая запись молча
                // отправится в закрытую активность.
                val firstSelectable = list.firstOrNull { it.isSelectableForRecord(_showArchived.value) }
                if (!_isEditMode.value && _selectedAction.value == null && firstSelectable != null) {
                    _selectedAction.value = firstSelectable
                    _showNumberInput.value = (firstSelectable.type != ActionType.BINARY)
                    calculatePoints()
                }
            }
        }
    }

    fun updateTimestamp(selectedDateMs: Long) {
        val calendar = Calendar.getInstance()
        val now = Calendar.getInstance()

        // Устанавливаем календарь на выбранную дату
        calendar.timeInMillis = selectedDateMs

        // Проверяем, совпадает ли выбранный день с сегодняшним
        val isToday = calendar.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                calendar.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)

        if (isToday) {
            // Если сегодня — ставим текущие часы и минуты
            calendar.set(Calendar.HOUR_OF_DAY, now.get(Calendar.HOUR_OF_DAY))
            calendar.set(Calendar.MINUTE, now.get(Calendar.MINUTE))
        } else {
            // Если другой день — по умолчанию 00:00
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
        }

        // Сбрасываем секунды для чистоты данных
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        _timestamp.value = calendar.timeInMillis
    }

    // Метод для ручного изменения времени пользователем
    fun updateTime(hour: Int, minute: Int) {
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = _timestamp.value
        calendar.set(Calendar.HOUR_OF_DAY, hour)
        calendar.set(Calendar.MINUTE, minute)
        _timestamp.value = calendar.timeInMillis
    }


    fun selectAction(action: Action) {
        _selectedAction.value = action
        _showNumberInput.value = (action.type != ActionType.BINARY)
        if (action.type == ActionType.BINARY) {
            _recordValue.value = ""   // очищаем значение
        } else if (action.nature == ActionNature.HARMFUL) {
            // У вредной привычки значение — это количество событий. Старое число
            // от другой активности («45 минут») здесь означало бы «45 сигарет»,
            // поэтому очищаем: пустое поле = одно событие.
            _recordValue.value = ""
        }
        calculatePoints()
    }

    fun updateRecordValue(value: String) {
        // Простая валидация: только числа
        if (value.isEmpty() || value.matches(Regex("^-?\\d*\\.?\\d*\$")))  {
            _recordValue.value = value
            calculatePoints()
        }
    }

    private fun calculatePoints() {
        val action = _selectedAction.value
        val value = _recordValue.value.toDoubleOrNull() ?: 0.0

        // Единый источник правил: природа (вредное в минус), «Нет» = 0, BINARY.
        // Формулу здесь больше не дублируем — иначе предпросмотр разойдётся с сохранением.
        val points = if (action != null) {
            PointsCalculator.calculatePoints(action, value)
        } else {
            0.0
        }
        _calculatedPoints.value = points
    }

    // Загрузка записи для редактирования
    fun loadRecord(recordId: Long) {
        viewModelScope.launch {
            val record = recordRepository.getRecordById(recordId) ?: return@launch
            _isEditMode.value = true
            _editId.value = recordId
            _timestamp.value = record.timestamp
            val action = activities.value.find { it.id == record.activityId }
            if (action != null) {
                _selectedAction.value = action
                if (action.type == ActionType.BINARY) {
                    val value = record.value
                    if (value == 1.0 || value == -1.0) {
                        _showNumberInput.value = false
                        _recordValue.value = value.toString()
                    } else {
                        _showNumberInput.value = true
                        _recordValue.value = value.toString()
                    }
                } else {
                    _showNumberInput.value = true
                    _recordValue.value = record.value.toString()
                }
            } else {
                _recordValue.value = record.value.toString()
            }
            calculatePoints()
        }
    }


    fun saveRecord(onSuccess: () -> Unit) {
        val action = _selectedAction.value ?: return // Нечего сохранять без выбранной активности
        val value = _recordValue.value.toDoubleOrNull() ?: return // Нечего сохранять без значения

        // Запись несёт снимок полей активности: переименование активности или смена
        // её очков/природы не должны переписывать историю (решение №12).
        // При редактировании снимок обновляется по текущей активности: для правил
        // это «новая» запись, а старые значения остаются в других записях.
        val record = ActionRecord(
            id = _editId.value ?: 0L,
            activityId = action.id,
            value = value,
            timestamp = _timestamp.value,
            totalPoints = _calculatedPoints.value,
            actionName = action.name,
            actionUnit = action.unit,
            nature = action.nature,
            pointsPerUnit = action.pointsPerUnit
        )

        if (_isEditMode.value) {
            val editId = _editId.value ?: return
            viewModelScope.launch {
                recordRepository.update(record.copy(id = editId))
                onSuccess()
            }
        } else {
            viewModelScope.launch {
                recordRepository.insert(record)
                onSuccess()
            }
        }
    }


    // Удаление записи (доступно только в режиме редактирования)
    fun deleteRecord(onSuccess: () -> Unit) {
        val id = _editId.value ?: return
        viewModelScope.launch {
            recordRepository.delete(id)
            onSuccess()
        }
    }


    /**
     * Включает/выключает показ архивных активностей в выпадающем списке.
     *
     * Выключение не сбрасывает уже выбранную архивную активность: человек мог
     * выбрать её намеренно, чтобы дописать историю, и молчаливая подмена
     * выбранного значения хуже, чем «странный» вид списка.
     */
    fun setShowArchived(show: Boolean) {
        _showArchived.value = show
        // Если до этого ни одна активность не была выбрана (одни архивные),
        // включаем режим «показать архивные» — и первая из них становится выбранной,
        // иначе поле выбора останется пустым при непустом списке.
        if (show && _selectedAction.value == null) {
            val first = _activities.value.firstOrNull()
            if (first != null) selectAction(first)
        }
    }

    fun selectActionById(activityId: Long) {
        viewModelScope.launch {
            // Дождёмся загрузки списка активностей
            actionRepository.getActions().first()
            val action = activities.value.find { it.id == activityId }
            action?.let { selectAction(it) }
        }
    }


    fun setBinaryValue(value: Double) {
        _recordValue.value = value.toString()
        calculatePoints()
    }

    /**
     * Фиксирует вредную привычку: «Случилось».
     *
     * Вредное событие записывается обычным положительным значением — знак минуса
     * ставит [PointsCalculator] по природе активности (решение №16). Поэтому
     * здесь не бывает «Нет»: либо событие было, либо кнопку не нажимают.
     *
     * Значение разбирает [HappenedValue]: пустое поле = одно событие,
     * неположительное или нечисловое — сохранять нечего.
     */
    fun markHappened(onSuccess: () -> Unit) {
        if (_selectedAction.value == null) return
        val value = HappenedValue.parse(_recordValue.value) ?: return

        _recordValue.value = value.toString()
        calculatePoints()
        saveRecord(onSuccess)
    }

    // Добавим метод для переключения в режим ручного ввода
    fun enableNumberInput() {
        if (selectedAction.value?.type == ActionType.BINARY) {
            _showNumberInput.value = true
            _recordValue.value = "" // очищаем, чтобы пользователь ввёл новое значение
            calculatePoints()
        }
    }





}