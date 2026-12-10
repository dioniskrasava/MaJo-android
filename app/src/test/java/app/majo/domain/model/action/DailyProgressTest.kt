package app.majo.domain.model.action

import app.majo.domain.model.record.ActionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Правила «Обязательного на сегодня» (шаг 8).
 *
 * Покрывают решения 2026-12-01 и уточнения шага 8:
 * - три состояния: «не выполнено» / «частично» / «выполнено» (№35);
 * - минимум сравнивается с **суммой** записей дня, а не с одной записью;
 * - у `BINARY` минимум не нужен: есть «Да» — выполнено (№35);
 * - вредные привычки в обязательное не попадают;
 * - архивная активность не обязательна;
 * - ежедневная без записей видна с нулём (иначе «не выполнено» не показать).
 */
class DailyProgressTest {

    private val delta = 0.001

    private fun action(
        id: Long = 1,
        name: String = "Медитация",
        type: ActionType = ActionType.TIME,
        unit: UnitType = UnitType.MINUTE,
        isDaily: Boolean = true,
        dailyMinValue: Double? = 30.0,
        nature: ActionNature = ActionNature.USEFUL,
        isActive: Boolean = true
    ) = Action(
        id = id,
        name = name,
        type = type,
        unit = unit,
        pointsPerUnit = 1.0,
        category = ActionCategory.HEALTH,
        nature = nature,
        isDaily = isDaily,
        dailyMinValue = dailyMinValue,
        isActive = isActive
    )

    private fun record(
        activityId: Long = 1,
        value: Double = 10.0
    ) = ActionRecord(
        id = 0,
        activityId = activityId,
        value = value,
        timestamp = 0,
        totalPoints = 0.0
    )

    // ---------- три состояния ----------

    @Test
    fun noRecords_isNotDone() {
        assertEquals(DailyStatus.NOT_DONE, action().dailyStatus(0.0))
    }

    @Test
    fun lessThanMinimum_isPartial() {
        assertEquals(DailyStatus.PARTIAL, action(dailyMinValue = 30.0).dailyStatus(20.0))
    }

    @Test
    fun exactlyMinimum_isDone() {
        // Порог включительный: «не ниже минимума» (№25).
        assertEquals(DailyStatus.DONE, action(dailyMinValue = 30.0).dailyStatus(30.0))
    }

    @Test
    fun aboveMinimum_isDone() {
        assertEquals(DailyStatus.DONE, action(dailyMinValue = 30.0).dailyStatus(45.0))
    }

    @Test
    fun negativeValue_isNotDone() {
        // «Нет» у BINARY хранится как -1.0; отрицательных значений у остальных нет.
        assertEquals(DailyStatus.NOT_DONE, action().dailyStatus(-1.0))
    }

    // ---------- BINARY ----------

    @Test
    fun binaryDone_isDoneWithoutMinimum() {
        assertEquals(
            DailyStatus.DONE,
            action(type = ActionType.BINARY, unit = UnitType.NONE, dailyMinValue = null)
                .dailyStatus(1.0)
        )
    }

    @Test
    fun binaryNo_isNotDone() {
        assertEquals(
            DailyStatus.NOT_DONE,
            action(type = ActionType.BINARY, unit = UnitType.NONE, dailyMinValue = null)
                .dailyStatus(-1.0)
        )
    }

    @Test
    fun binary_ignoresConfiguredMinimum() {
        // У «Да/Нет» нет величины: минимум 5 не должен превращать «Да» в «частично».
        assertEquals(
            DailyStatus.DONE,
            action(type = ActionType.BINARY, unit = UnitType.NONE, dailyMinValue = 5.0)
                .dailyStatus(1.0)
        )
    }

    // ---------- минимум не задан ----------

    @Test
    fun noMinimum_anyPositiveRecordIsDone() {
        assertEquals(DailyStatus.DONE, action(dailyMinValue = null).dailyStatus(0.5))
    }

    @Test
    fun zeroMinimum_anyPositiveRecordIsDone() {
        assertEquals(DailyStatus.DONE, action(dailyMinValue = 0.0).dailyStatus(0.5))
    }

    // ---------- кто попадает в блок ----------

    @Test
    fun dailyUseful_isRequiredToday() {
        assertTrue(action().isRequiredToday())
    }

    @Test
    fun notDaily_isNotRequiredToday() {
        assertFalse(action(isDaily = false).isRequiredToday())
    }

    @Test
    fun dailyHarmful_isNotRequiredToday() {
        // «Обязательное» значит «должен сделать», а вредную привычку делать не надо.
        assertFalse(action(nature = ActionNature.HARMFUL).isRequiredToday())
    }

    @Test
    fun dailyArchived_isNotRequiredToday() {
        // С архивной активности спрашивать нечего: она выведена из жизни.
        assertFalse(action(isActive = false).isRequiredToday())
    }

    // ---------- складывание записей дня ----------

    @Test
    fun severalRecordsOfDay_areSummed() {
        val progress = dailyProgress(
            actions = listOf(action(dailyMinValue = 30.0)),
            records = listOf(record(value = 15.0), record(value = 15.0))
        )

        assertEquals(1, progress.size)
        assertEquals(30.0, progress.first().done, delta)
        assertEquals(DailyStatus.DONE, progress.first().status)
    }

    @Test
    fun recordsOfOtherActivities_doNotCount() {
        val progress = dailyProgress(
            actions = listOf(action(id = 1, dailyMinValue = 30.0)),
            records = listOf(record(activityId = 2, value = 100.0))
        )

        assertEquals(0.0, progress.first().done, delta)
        assertEquals(DailyStatus.NOT_DONE, progress.first().status)
    }

    @Test
    fun activityWithoutRecords_isPresentWithZero() {
        // Иначе «не выполнено» просто не было бы видно в блоке.
        val progress = dailyProgress(
            actions = listOf(action(id = 7)),
            records = emptyList()
        )

        assertEquals(1, progress.size)
        assertEquals(7L, progress.first().action.id)
        assertEquals(0.0, progress.first().done, delta)
        assertEquals(DailyStatus.NOT_DONE, progress.first().status)
    }

    @Test
    fun binaryRecordsOfDay_doNotCancelEachOther() {
        // «Да» (+1) и «Нет» (−1) за один день суммировались бы в 0, и блок сказал бы
        // «не выполнено», хотя факт выполнения записан. Выигрывает «Да».
        val progress = dailyProgress(
            actions = listOf(
                action(type = ActionType.BINARY, unit = UnitType.NONE, dailyMinValue = null)
            ),
            records = listOf(record(value = 1.0), record(value = -1.0))
        )

        assertEquals(1.0, progress.first().done, delta)
        assertEquals(DailyStatus.DONE, progress.first().status)
    }

    @Test
    fun binaryNoOnly_isNotDone() {
        val progress = dailyProgress(
            actions = listOf(
                action(type = ActionType.BINARY, unit = UnitType.NONE, dailyMinValue = null)
            ),
            records = listOf(record(value = -1.0))
        )

        assertEquals(DailyStatus.NOT_DONE, progress.first().status)
    }

    @Test
    fun orderFollowsActionsList() {
        // Порядок блока — ручной порядок активностей (шаг 7), а не порядок записей.
        val progress = dailyProgress(
            actions = listOf(action(id = 3, name = "В"), action(id = 1, name = "А")),
            records = listOf(record(activityId = 1), record(activityId = 3))
        )

        assertEquals(listOf("В", "А"), progress.map { it.action.name })
    }

    @Test
    fun harmfulAndOptional_areSkippedEntirely() {
        val progress = dailyProgress(
            actions = listOf(
                action(id = 1, nature = ActionNature.HARMFUL),
                action(id = 2, isDaily = false),
                action(id = 3, name = "Нужная")
            ),
            records = listOf(record(activityId = 1), record(activityId = 2), record(activityId = 3))
        )

        assertEquals(listOf(3L), progress.map { it.action.id })
    }
}
