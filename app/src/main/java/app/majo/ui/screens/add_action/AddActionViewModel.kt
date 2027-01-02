package app.majo.ui.screens.add_action

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.DeleteResult
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.RecordRepository
import app.majo.domain.model.ActionTypeUnitMapper
import app.majo.domain.model.action.UnitType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel экрана создания и редактирования активности.
 *
 * ViewModel выполняет роль **процессора намерений (Intent Processor)** и **менеджера состояния (State Manager)**:
 * 1. Реагирует на события UI ([AddActionEvent]) и обновляет состояние [state].
 * 2. Выполняет валидацию, конвертацию типов и бизнес-логику (сохранение/обновление/удаление)
 * через [ActionRepository].
 *
 * Архив (шаг 5): удаление разрешено только для активности без записей. Иначе
 * экран предлагает «В архив» — это закрывает период жизни и сохраняет историю
 * (решение №7 от 2026-12-01). Количество записей нужно форме, чтобы честно
 * сказать пользователю, что именно сохранится.
 *
 * @property repository Контракт репозитория, используемый для CRUD-операций и архива.
 * @property recordRepository Нужен только для подсчёта записей перед удалением.
 */
class AddActionViewModel(
    private val repository: ActionRepository,
    private val recordRepository: RecordRepository
) : ViewModel() {

    /**
     * MutableStateFlow — единственный источник истины для UI.
     * Содержит текущее состояние формы ([AddActionState]).
     * Приватный сеттер гарантирует, что состояние можно изменить только
     * внутри ViewModel.
     */
    var state = MutableStateFlow(AddActionState())
        private set

    init {
        // Категории редактируемые (решение №33): список приходит из базы,
        // форма не знает о нём ничего, кроме имён.
        viewModelScope.launch {
            repository.getCategories().collect { categories ->
                val names = categories.map { it.name }
                state.update { s ->
                    val known = s.category in names
                    s.copy(
                        categories = names,
                        category = when {
                            known -> s.category
                            // Новая форма: берём первую существующую категорию.
                            // Форма редактирования имя сохраняет: молча менять
                            // категорию загруженной активности нельзя.
                            !s.isEditMode && names.isNotEmpty() -> names.first()
                            else -> s.category
                        }
                    )
                }
            }
        }
    }

    /**
     * Обработка событий, поступающих от UI ([AddActionEvent]).
     *
     * Это центральный диспетчер, который направляет события:
     * - Простые изменения полей -> прямое обновление состояния.
     * - Сложные действия (Сохранить, Удалить, В архив) -> вызов приватной логики.
     */
    fun onEvent(event: AddActionEvent) {
        when (event) {
            is AddActionEvent.OnNameChange ->
                state.update { it.copy(name = event.name, error = null) } // Сбрасываем ошибку при вводе

            is AddActionEvent.OnTypeChange -> { // <-- ИЗМЕНЕНИЕ ЗДЕСЬ
                val newType = event.type
                // 1. Получаем корректный список единиц для нового типа
                val newAvailableUnits = ActionTypeUnitMapper.getValidUnitsForActionType(newType)

                // 2. Определяем новую выбранную единицу
                val currentUnit = state.value.unit
                val newUnit = when {
                    // Если текущая единица (currentUnit) все еще валидна, оставляем ее
                    newAvailableUnits.contains(currentUnit) -> currentUnit
                    // Если единицы вообще доступны, выбираем первую из нового списка
                    newAvailableUnits.isNotEmpty() -> newAvailableUnits.first()
                    // Если единицы не нужны (например, для BINARY), ставим NONE или любую заглушку
                    else -> UnitType.NONE
                }

                // 3. Обновляем состояние
                state.update {
                    it.copy(
                        type = newType,
                        // Обновляем список доступных единиц
                        availableUnits = newAvailableUnits,
                        // Обновляем выбранную единицу на корректную
                        unit = newUnit
                    )
                }
            }

            is AddActionEvent.OnUnitChange ->
                state.update { it.copy(unit = event.unit) }

            is AddActionEvent.OnCategoryChange ->
                state.update { it.copy(category = event.category) }

            is AddActionEvent.OnNatureChange ->
                state.update {
                    // Вредная привычка не может быть «обязанностью на сегодня» (шаг 8):
                    // метка бессмысленна, поэтому при смене природы на вредную она
                    // снимается, а поле минимума скрывается. Иначе активность молча
                    // осталась бы помеченной и пропала бы из блока без объяснений.
                    if (event.nature == ActionNature.HARMFUL) {
                        it.copy(
                            nature = event.nature,
                            isDaily = false,
                            isDailyOffered = false
                        )
                    } else {
                        it.copy(nature = event.nature, isDailyOffered = true)
                    }
                }

            is AddActionEvent.OnDailyChange ->
                state.update { it.copy(isDaily = event.isDaily) }

            is AddActionEvent.OnDailyMinValueChange ->
                state.update { it.copy(dailyMinValue = event.value) }

            is AddActionEvent.OnPointsChange ->
                state.update { it.copy(pointsPerUnit = event.points, error = null) } // Сбрасываем ошибку

            is AddActionEvent.OnColorChange ->
                state.update { it.copy(color = event.color) }

            is AddActionEvent.OnIconChange ->
                state.update { it.copy(icon = event.icon) }

            AddActionEvent.OnSaveClick ->
                save() // Запускает валидацию и сохранение/обновление

            AddActionEvent.OnSavedHandled ->
                // Очистка флага после того, как UI использовал его для навигации
                state.update { it.copy(isSaved = false) }

            AddActionEvent.OnDeleteClick -> delete()

            AddActionEvent.OnArchiveClick -> archive()

            AddActionEvent.OnUnarchiveClick -> unarchive()

            AddActionEvent.OnDeleteBlockedDismissed ->
                state.update { it.copy(pendingDeleteBlocked = false) }
        }
    }

    /**
     * Основная функция сохранения, которая переключается между
     * созданием новой активности и обновлением существующей.
     */
    private fun save() {
        val s = state.value

        // 1. Проверка режима: Если EditMode, вызываем update()
        if (s.isEditMode) {
            update()
            return
        }

        // 2. Валидация для режима создания
        val points = s.pointsPerUnit.toDoubleOrNull()
        if (points == null || points < 0 || s.name.trim().isBlank()) {
            state.update { it.copy(error = "Необходимо указать название и верное значение очков") }
            return
        }

        // Минимум разбирается один раз для обеих веток: пустое поле — это «порога нет»,
        // а мусор в поле — ошибка, а не тихий ноль (иначе «частично» никогда не наступит).
        val dailyMin = if (s.isDaily) parseDailyMinValue(s.dailyMinValue) else null
        if (s.isDaily && dailyMin == INVALID_MIN_VALUE) {
            state.update { it.copy(error = "Минимум должен быть положительным числом") }
            return
        }

        // 3. Сохранение (Insert)
        viewModelScope.launch {
            state.update { it.copy(isSaving = true) }

            val newActivity = Action(
                // id = 0, так как Room (или репозиторий) сгенерирует ID
                id = 0,
                name = s.name.trim(),
                type = s.type,
                unit = s.unit,
                pointsPerUnit = points,
                category = s.category,
                nature = s.nature,
                color = s.color,
                icon = s.icon,
                isDaily = s.isDaily,
                // У «Да/Нет» минимум не нужен: «Да» — это факт, величина не сравнивается.
                dailyMinValue = if (s.type == ActionType.BINARY) null else dailyMin?.takeIf { it > 0.0 }
            )

            // Репозиторий сам откроет первый период жизни: без него активность
            // считалась бы архивной и не попала бы в матрицу/выбор записи.
            repository.insert(newActivity)

            // Устанавливаем isSaved = true для навигации UI
            state.update {
                it.copy(
                    isSaving = false,
                    isSaved = true
                )
            }
        }
    }

    /**
     * Загружает существующую активность по ID для режима редактирования.
     * Вызывается из Composable с помощью LaunchedEffect.
     *
     * Заодно подтягивает статус архива и число записей: от них зависит,
     * можно ли удалить активность и какую кнопку показать.
     *
     * @param id ID активности для загрузки.
     */
    fun loadAction(id: Long) {
        viewModelScope.launch {
            val action = repository.getActionById(id)
            val recordsCount = recordRepository.countForActivity(id)
            action?.let {
                // 1. Сначала рассчитываем корректный список единиц для загруженного типа
                val availableUnitsForLoadedAction = ActionTypeUnitMapper.getValidUnitsForActionType(it.type) // <-- ИЗМЕНЕНИЕ

                state.update { s ->
                    s.copy(
                        name = it.name,
                        type = it.type,
                        unit = it.unit,
                        // Конвертируем обратно в String для поля ввода
                        pointsPerUnit = it.pointsPerUnit.toString(),
                        category = it.category,
                        nature = it.nature,
                        // Метка «ежедневная» предлагается только для не-вредного:
                        // у вредной привычки «быть обязанным» противоречит смыслу.
                        isDaily = it.isDaily,
                        isDailyOffered = it.nature != ActionNature.HARMFUL,
                        dailyMinValue = it.dailyMinValue?.let { min -> formatMinValue(min) } ?: "",

                        // ОБНОВЛЯЕМ availableUnits здесь
                        availableUnits = availableUnitsForLoadedAction, // <-- ИЗМЕНЕНИЕ

                        // Настраиваем режим редактирования
                        isEditMode = true,
                        editId = id,
                        color = it.color,
                        icon = it.icon,
                        isArchived = !it.isActive,
                        recordsCount = recordsCount
                    )
                }
            }
        }
    }

    /**
     * Логика обновления существующей активности.
     * Вызывается из save(), если isEditMode == true.
     */
    private fun update() {
        val s = state.value

        val points = s.pointsPerUnit.toDoubleOrNull()
        if (points == null || points < 0 || s.name.trim().isBlank() || s.editId == null) {
            state.update { it.copy(error = "Ошибка валидации или отсутствует ID редактирования") }
            return
        }

        val dailyMin = if (s.isDaily) parseDailyMinValue(s.dailyMinValue) else null
        if (s.isDaily && dailyMin == INVALID_MIN_VALUE) {
            state.update { it.copy(error = "Минимум должен быть положительным числом") }
            return
        }

        viewModelScope.launch {
            state.update { it.copy(isSaving = true) }

            // Берём существующую активность и меняем только поля формы:
            // ticker, createdAt, isActive и sortOrder формой не редактируются,
            // поэтому собирать Action «с нуля» нельзя — иначе они молча сбросятся
            // (см. docs/PITFALLS_AND_TECH_DEBT.md).
            val existing = repository.getActionById(s.editId)
            if (existing == null) {
                state.update {
                    it.copy(isSaving = false, error = "Активность не найдена")
                }
                return@launch
            }

            val updated = existing.copy(
                name = s.name.trim(),
                type = s.type,
                unit = s.unit,
                pointsPerUnit = points,
                category = s.category,
                nature = s.nature,
                color = s.color,
                icon = s.icon,
                // «Ежедневная» + минимум редактируются формой (шаг 8), но у вредной
                // и у «Да/Нет» они не имеют смысла: метка снимается, минимум обнуляется.
                isDaily = s.isDaily && s.nature != ActionNature.HARMFUL,
                dailyMinValue = when {
                    !s.isDaily || s.nature == ActionNature.HARMFUL -> null
                    s.type == ActionType.BINARY -> null
                    else -> dailyMin?.takeIf { it > 0.0 }
                }
            )

            repository.update(updated)

            state.update {
                it.copy(
                    isSaving = false,
                    isSaved = true // Триггер навигации
                )
            }
        }
    }

    /**
     * Удаление активности.
     *
     * Удалить можно только активность **без записей**. Если история есть,
     * репозиторий вернёт [DeleteResult.Blocked], а форма покажет диалог
     * «удалить нельзя, отправить в архив?»: удаление разорвало бы журнал,
     * и это осознанное продуктовое ограничение, а не техническое.
     */
    private fun delete() {
        val id = state.value.editId ?: return

        viewModelScope.launch {
            when (val result = repository.delete(id)) {
                DeleteResult.Deleted -> {
                    // Устанавливаем isSaved = true, чтобы вызвать onSaved() в Composable
                    state.update { it.copy(isSaved = true) }
                }

                is DeleteResult.Blocked -> {
                    state.update {
                        it.copy(
                            pendingDeleteBlocked = true,
                            recordsCount = result.reason.recordsCount
                        )
                    }
                }
            }
        }
    }

    /**
     * Отправка в архив: закрывает текущий период жизни и закрывает экран.
     *
     * Вызывается и с кнопки «В архив», и из диалога «удалить нельзя».
     */
    private fun archive() {
        val id = state.value.editId ?: return

        viewModelScope.launch {
            repository.archive(id)
            state.update {
                it.copy(
                    isArchived = true,
                    pendingDeleteBlocked = false,
                    isSaved = true
                )
            }
        }
    }

    /**
     * Возврат из архива: открывает новый период жизни, экран не закрывает.
     *
     * Человек может вернуть активность и сразу поправить её настройки.
     */
    private fun unarchive() {
        val id = state.value.editId ?: return

        viewModelScope.launch {
            repository.unarchive(id)
            state.update { it.copy(isArchived = false) }
        }
    }

    companion object {

        /**
         * Служебное значение: в поле минимума введено что-то, что не является
         * положительным числом. Отличается от `null` («порога нет»), чтобы ошибка
         * ввода не превращалась молча в «любая запись = выполнено».
         */
        private const val INVALID_MIN_VALUE = -1.0

        /**
         * Разбирает поле минимума.
         *
         * @return `null`, если поле пустое (порога нет); [INVALID_MIN_VALUE],
         *   если введено не положительное число; иначе само значение.
         */
        private fun parseDailyMinValue(raw: String): Double? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null

            val value = trimmed.toDoubleOrNull() ?: return INVALID_MIN_VALUE
            return if (value > 0.0) value else INVALID_MIN_VALUE
        }

        /** Как показать минимум в поле ввода: `30.0` превращается в «30», а `2.5` остаётся. */
        private fun formatMinValue(value: Double): String =
            if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
    }
}
