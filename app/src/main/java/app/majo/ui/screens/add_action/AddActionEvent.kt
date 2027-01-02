package app.majo.ui.screens.add_action

import app.majo.domain.model.action.ActionCategory
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.UnitType

/**
 * Определяет все возможные **события (Intents)**, которые могут быть отправлены
 * от пользовательского интерфейса (формы) к ViewModel экрана создания активности.
 *
 * Поскольку это sealed interface, он гарантирует, что мы можем чётко
 * обработать все возможные взаимодействия пользователя с формой.
 */
sealed interface AddActionEvent {

    /**
     * Событие, инициируемое при изменении названия активности в поле ввода.
     * @property name Новое строковое значение названия.
     */
    data class OnNameChange(val name: String) : AddActionEvent

    /**
     * Событие, инициируемое при выборе нового типа активности.
     * @property type Новый тип [ActionType].
     */
    data class OnTypeChange(val type: ActionType) : AddActionEvent

    /**
     * Событие, инициируемое при выборе новой единицы измерения.
     * @property unit Новая единица измерения [UnitType].
     */
    data class OnUnitChange(val unit: UnitType) : AddActionEvent

    /**
     * Событие, инициируемое при выборе новой категории активности.
     * @property category Новая категория [ActionCategory].
     */
    data class OnCategoryChange(val category: ActionCategory) : AddActionEvent

    /**
     * Событие, инициируемое при выборе природы активности: полезная, нейтральная
     * или вредная. От природы зависит знак очков (у вредной он отрицательный)
     * и то, как запись вводится на экране записи.
     * @property nature Новая природа активности [ActionNature].
     */
    data class OnNatureChange(val nature: ActionNature) : AddActionEvent

    /**
     * Событие: пользователь включил или выключил метку «ежедневная» (шаг 8).
     *
     * «Ежедневная» — это не расписание, а флаг (решение К6): такая активность
     * попадает в блок «Обязательное на сегодня» каждый день. Для вредной природы
     * метка не предлагается: «обязательным» может быть только полезное дело.
     * @property isDaily Новое значение метки.
     */
    data class OnDailyChange(val isDaily: Boolean) : AddActionEvent

    /**
     * Событие: пользователь изменил минимальное значение для «выполнено».
     *
     * Хранится строкой, как и очки: пустая строка означает «порога нет» —
     * тогда выполнением считается любая ненулевая запись.
     * @property value Новое строковое значение минимума.
     */
    data class OnDailyMinValueChange(val value: String) : AddActionEvent

    /**
     * Событие, инициируемое при изменении значения очков за единицу.
     * Хранится как строка для упрощения обработки ввода (валидация на число).
     * @property points Новое строковое значение очков.
     */
    data class OnPointsChange(val points: String) : AddActionEvent

    /**
     * Событие: Пользователь нажал на кнопку "Сохранить".
     *
     * Это событие запускает логику валидации формы и, в случае успеха, сохранение
     * новой активности через репозиторий.
     */
    object OnSaveClick : AddActionEvent

    /**
     * Событие: Сигнал о том, что процесс сохранения завершился успешно и был обработан UI.
     *
     * Это событие-заглушка используется для "одноразовых событий" (One-time events)
     * в ViewModel, например, для закрытия экрана после успешного сохранения
     * и очистки флага успешности.
     */
    object OnSavedHandled : AddActionEvent

    data class OnColorChange(val color: String) : AddActionEvent

    /**
     * Событие: пользователь выбрал иконку активности.
     * @property icon Имя иконки из каталога `ActionIcons` ("" — сбросить на иконку по типу).
     */
    data class OnIconChange(val icon: String) : AddActionEvent

    /**
     * Событие: Пользователь нажал «Удалить».
     *
     * Удаление возможно только для активности без записей. Если история есть,
     * ViewModel не удаляет ничего, а выставляет `pendingDeleteBlocked = true` —
     * UI покажет диалог «удалить нельзя, отправить в архив?».
     */
    object OnDeleteClick : AddActionEvent

    /**
     * Событие: Пользователь подтвердил отправку в архив (со страницы формы
     * или из диалога после запрета удаления).
     *
     * Закрывает текущий период жизни: активность уходит из матрицы и обычного
     * выбора записи, но её история остаётся. После архивации экран закрывается.
     */
    object OnArchiveClick : AddActionEvent

    /**
     * Событие: Пользователь нажал «Вернуть из архива».
     *
     * Открывает новый период жизни. Экран остаётся открытым — человек может
     * сразу поправить активность после возврата.
     */
    object OnUnarchiveClick : AddActionEvent

    /**
     * Событие: Пользователь закрыл диалог «удалить нельзя» без архивации.
     */
    object OnDeleteBlockedDismissed : AddActionEvent
}