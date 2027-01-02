package app.majo.ui.screens.add_action

import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.UnitType
import app.majo.domain.model.ActionTypeUnitMapper
import app.majo.domain.model.action.ActionColors

/**
 * Состояние экрана создания и редактирования активности.
 *
 * Этот класс содержит все изменяемые данные, необходимые для корректного
 * отображения формы, ее валидации и обработки навигации.
 *
 * @property name Текущее значение поля ввода "Название".
 * @property type Текущий выбранный тип активности [ActionType].
 * @property unit Текущая выбранная единица измерения [UnitType].
 * @property pointsPerUnit Значение очков за единицу, хранится как [String]
 * для упрощения обработки ввода пользователя и валидации (преобразование в Double).
 * @property category Текущая выбранная категория: имя строки из таблицы `categories`
 * (пусто — категория ещё не выбрана, см. `AddActionViewModel.init`).
 * @property categories Названия всех категорий для выпадающего списка.
 * @property nature Текущая выбранная природа активности [ActionNature]: полезная,
 * нейтральная или вредная. У вредной очки уходят в минус автоматически.
 * @property isDaily Метка «ежедневная»: активность попадает в блок «Обязательное на сегодня»
 * в журнале (шаг 8). Для вредной природы метка не предлагается — см. [isDailyOffered].
 * @property dailyMinValue Минимум для «выполнено», хранится как [String], чтобы пустая строка
 * означала «порога нет». У `BINARY` минимум не нужен (решение №35).
 * @property isDailyOffered Можно ли сейчас предлагать метку «ежедневная»: вредная природа
 * делает её бессмысленной («покурить» — не обязанность).
 * @property isSaving Флаг, указывающий, выполняется ли в данный момент асинхронная операция сохранения.
 * Используется для блокировки кнопки "Сохранить".
 * @property isSaved Флаг-сигнал об успешном сохранении. Используется для одноразовой навигации.
 * @property error Сообщение об ошибке (например, ошибка валидации). Если null, ошибки нет.
 * @property isEditMode Флаг, указывающий, находится ли экран в режиме редактирования (true)
 * или создания новой активности (false).
 * @property editId ID активности, если экран находится в режиме редактирования.
 * @property isArchived Активность сейчас в архиве (загружено из `Action.isActive = false`).
 * От этого зависит, какая кнопка показывается: «В архив» или «Вернуть из архива».
 * @property recordsCount Сколько записей у активности. Непустую активность нельзя
 * удалить — только отправить в архив (решение №7), поэтому число показывается
 * в диалоге подтверждения.
 * @property pendingDeleteBlocked Флаг: пользователь нажал «Удалить», но у активности
 * есть записи. UI показывает диалог «удалить нельзя, отправить в архив?».
 */
data class AddActionState(
    val name: String = "",
    val type: ActionType = ActionType.COUNT,
    val unit: UnitType = UnitType.REPETITION,
    val pointsPerUnit: String = "1",
    val category: String = "",
    val categories: List<String> = emptyList(),
    val nature: ActionNature = ActionNature.NEUTRAL,
    // Метка «ежедневная» + минимум для «выполнено» (шаг 8).
    // Минимум хранится строкой: пустое поле значит «порога нет».
    val isDaily: Boolean = false,
    val dailyMinValue: String = "",
    val isDailyOffered: Boolean = true,
    // НОВОЕ ПОЛЕ: Список доступных UnitType
    val availableUnits: List<UnitType> = ActionTypeUnitMapper.getValidUnitsForActionType(ActionType.COUNT), // <-- Инициализация
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
    val isEditMode: Boolean = false,
    val editId: Long? = null,
    val color: String = ActionColors.availableColors.first(),   // выбранный цвет
    val availableColors: List<String> = ActionColors.availableColors,   // список всех цветов
    // Выбранная иконка: имя из ActionIcons; "" — не выбрана (показывается иконка по типу).
    val icon: String = "",
    val isArchived: Boolean = false,
    val recordsCount: Int = 0,
    val pendingDeleteBlocked: Boolean = false
)
