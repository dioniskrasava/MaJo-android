package app.majo.domain.service

import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.record.ActionRecord
import kotlin.math.abs

/**
 * Объект, инкапсулирующий **бизнес-логику начисления очков**.
 *
 * Это часть Сервисного Слоя Домена. Он полностью независим от
 * слоёв данных и представления и выполняет ключевые расчёты.
 *
 * Это **единственное место**, где считаются очки: и предпросмотр на экране записи,
 * и запись в `records.totalPoints` идут сюда. Раньше формула `value * pointsPerUnit`
 * была продублирована в `AddRecordViewModel` и `MainScreen`.
 *
 * Правила (решения 2026-12-01):
 * - **Вредное** ([ActionNature.HARMFUL]) само уходит в минус: пользователь вводит
 *   обычное положительное число, знак ставит калькулятор.
 * - У `BINARY` кнопка «Нет» даёт **0 очков**, а не штраф: журнал фиксирует факт,
 *   а не ругает за пропуск (решение №4).
 * - Остальные типы считаются как `значение × очки за единицу`.
 *
 * **Старые записи не пересчитываются** (решение П2): их `totalPoints` — кэш,
 * посчитанный по правилам на момент записи. Новые правила применяются к новым
 * и редактируемым записям.
 */
object PointsCalculator {

    /**
     * Вычисляет очки за выполнение активности по **текущим** правилам активности.
     *
     * @param action Доменная модель [Action] с [Action.pointsPerUnit] и [Action.nature].
     * @param value Фактическое значение выполнения (например, 3.5 км, 20.0 минут).
     * @return Очки за выполнение; у вредного — отрицательные.
     */
    fun calculatePoints(action: Action, value: Double): Double = when {
        // Вредное уходит в минус независимо от знака введённого значения.
        // Неположительное значение — это «не случилось», очков нет (и штрафа тоже).
        action.nature == ActionNature.HARMFUL ->
            if (value <= 0.0) 0.0 else -abs(value) * action.pointsPerUnit

        // BINARY — это либо «Да» (полные очки за единицу), либо «Нет» (0 очков, не штраф).
        action.type == ActionType.BINARY ->
            if (value > 0.0) action.pointsPerUnit else 0.0

        else -> value * action.pointsPerUnit
    }

    /**
     * Считает очки записи по её **снимку** (`nature`, `pointsPerUnit`), а не по
     * текущим настройкам активности.
     *
     * Нужно там, где активности под рукой нет или она уже изменена: запись должна
     * считаться по тем правилам, что были при ней (решение №12).
     *
     * Ограничение: в снимке нет `ActionType`, поэтому «Нет» у бинарной записи
     * (`value = -1.0`) распознаётся просто как неположительное значение. Для небинарных
     * записей отрицательных значений в интерфейсе нет, так что это не мешает.
     *
     * @param record Запись со снимком полей активности.
     * @param value Новое значение; по умолчанию — значение из записи.
     * @return Очки за запись.
     */
    fun calculatePoints(record: ActionRecord, value: Double = record.value): Double = when {
        record.nature == ActionNature.HARMFUL ->
            if (value <= 0.0) 0.0 else -abs(value) * record.pointsPerUnit

        value <= 0.0 -> 0.0

        else -> value * record.pointsPerUnit
    }
}
