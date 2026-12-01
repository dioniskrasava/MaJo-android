package app.majo.domain.service

import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionCategory
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.UnitType
import app.majo.domain.model.record.ActionRecord
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Тесты правил начисления очков.
 *
 * Покрывают решения 2026-12-01:
 * - вредное само уходит в минус (знак вводит пользователь — положительный);
 * - «Нет» у полезного/нейтрального `BINARY` даёт 0, а не штраф;
 * - полезное/нейтральное считается как значение × очки за единицу;
 * - запись считается по **снимку**, а не по текущим настройкам активности.
 */
class PointsCalculatorTest {

    private val delta = 0.001

    private fun action(
        type: ActionType = ActionType.DISTANCE,
        unit: UnitType = UnitType.KM,
        pointsPerUnit: Double = 10.0,
        nature: ActionNature = ActionNature.NEUTRAL
    ) = Action(
        id = 1,
        name = "Тест",
        type = type,
        unit = unit,
        pointsPerUnit = pointsPerUnit,
        category = ActionCategory.FITNESS,
        nature = nature
    )

    private fun record(
        value: Double = 1.0,
        pointsPerUnit: Double = 10.0,
        nature: ActionNature = ActionNature.NEUTRAL
    ) = ActionRecord(
        id = 1,
        activityId = 1,
        value = value,
        timestamp = 0,
        totalPoints = 0.0,
        pointsPerUnit = pointsPerUnit,
        nature = nature
    )

    // ---------- полезное / нейтральное ----------

    @Test
    fun useful_standardType_multipliesValueByPoints() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.DISTANCE, pointsPerUnit = 10.0, nature = ActionNature.USEFUL),
            5.0
        )
        assertEquals(50.0, points, delta)
    }

    @Test
    fun neutral_standardType_multipliesValueByPoints() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.TIME, unit = UnitType.MINUTE, pointsPerUnit = 2.0),
            30.0
        )
        assertEquals(60.0, points, delta)
    }

    @Test
    fun count_withFractionalValue_isAllowed() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.COUNT, unit = UnitType.REPETITION, pointsPerUnit = 1.5),
            3.0
        )
        assertEquals(4.5, points, delta)
    }

    @Test
    fun binary_yes_givesFullUnitPoints() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.BINARY, unit = UnitType.NONE, pointsPerUnit = 7.0, nature = ActionNature.USEFUL),
            1.0
        )
        assertEquals(7.0, points, delta)
    }

    @Test
    fun binary_no_givesZeroNotPenalty() {
        // Решение №4: журнал фиксирует факт, а не ругает за пропуск.
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.BINARY, unit = UnitType.NONE, pointsPerUnit = 7.0, nature = ActionNature.USEFUL),
            -1.0
        )
        assertEquals(0.0, points, delta)
    }

    @Test
    fun zeroValue_givesZeroPoints() {
        assertEquals(
            0.0,
            PointsCalculator.calculatePoints(action(type = ActionType.COUNT, pointsPerUnit = 3.0), 0.0),
            delta
        )
    }

    @Test
    fun zeroPointsPerUnit_givesZeroPoints() {
        assertEquals(
            0.0,
            PointsCalculator.calculatePoints(action(pointsPerUnit = 0.0), 5.0),
            delta
        )
    }

    // ---------- вредное ----------

    @Test
    fun harmful_positiveInput_goesNegative() {
        // Пользователь вводит обычное положительное число, минус ставит калькулятор.
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.COUNT, unit = UnitType.REPETITION, pointsPerUnit = 5.0, nature = ActionNature.HARMFUL),
            2.0
        )
        assertEquals(-10.0, points, delta)
    }

    @Test
    fun harmful_notHappenedMarker_givesZero() {
        // -1.0 у вредного BINARY — это «Нет», то есть событие не случилось: 0 очков.
        // Знак у вредного ставит только калькулятор, поэтому отрицательный ввод
        // не превращается в «двойной минус».
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.BINARY, unit = UnitType.NONE, pointsPerUnit = 5.0, nature = ActionNature.HARMFUL),
            -1.0
        )
        assertEquals(0.0, points, delta)
    }

    @Test
    fun harmful_binaryYes_goesNegative() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.BINARY, unit = UnitType.NONE, pointsPerUnit = 3.0, nature = ActionNature.HARMFUL),
            1.0
        )
        assertEquals(-3.0, points, delta)
    }

    @Test
    fun harmful_notHappened_givesZero() {
        val points = PointsCalculator.calculatePoints(
            action(type = ActionType.COUNT, pointsPerUnit = 5.0, nature = ActionNature.HARMFUL),
            0.0
        )
        assertEquals(0.0, points, delta)
    }

    // ---------- расчёт по снимку записи ----------

    @Test
    fun recordSnapshot_usesSnapshotNotCurrentAction() {
        // Активность уже поменяли, но запись должна считаться по тому, как было.
        val points = PointsCalculator.calculatePoints(record(value = 2.0, pointsPerUnit = 4.0))
        assertEquals(8.0, points, delta)
    }

    @Test
    fun recordSnapshot_harmful_goesNegative() {
        val points = PointsCalculator.calculatePoints(
            record(value = 2.0, pointsPerUnit = 4.0, nature = ActionNature.HARMFUL)
        )
        assertEquals(-8.0, points, delta)
    }

    @Test
    fun recordSnapshot_binaryNo_givesZero() {
        val points = PointsCalculator.calculatePoints(record(value = -1.0, pointsPerUnit = 4.0))
        assertEquals(0.0, points, delta)
    }

    @Test
    fun recordSnapshot_newValue_recalculatesBySnapshot() {
        // Редактирование значения: новые очки считаются по снимку, а не по активности.
        val points = PointsCalculator.calculatePoints(record(value = 1.0, pointsPerUnit = 4.0), value = 3.0)
        assertEquals(12.0, points, delta)
    }

    @Test
    fun recordSnapshot_zeroPointsPerUnit_givesZero() {
        assertEquals(0.0, PointsCalculator.calculatePoints(record(value = 5.0, pointsPerUnit = 0.0)), delta)
    }
}
