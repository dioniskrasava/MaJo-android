package app.majo.ui.screens.matrix

import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.UnitType
import app.majo.domain.model.record.ActionRecord
import app.majo.ui.util.atStartOfDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * Группировка записей в ячейки матрицы (шаг 6).
 *
 * Главное, что проверяется: в ячейке остаются **все** записи дня, а не первая.
 * Раньше матрица хранила `Pair(id первой записи, сумма)`, и клик по ячейке
 * открывал одну запись — остальные были недоступны (баг B8).
 */
class MatrixCellTest {

    /**
     * Начало дня в поясе устройства.
     *
     * Считается через `Calendar`, как и `atStartOfDay()` в приложении: жёсткие
     * смещения (`day + 3600_000`) сломались бы при переходе на летнее время.
     */
    private fun dayStart(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance()
        cal.set(year, month - 1, day, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    private fun atHour(day: Long, hour: Int): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = day
        cal.add(Calendar.HOUR_OF_DAY, hour)
        return cal.timeInMillis
    }

    private fun record(
        id: Long,
        activityId: Long = 1L,
        timestamp: Long,
        points: Double = 1.0,
        value: Double = 1.0
    ) = ActionRecord(
        id = id,
        activityId = activityId,
        value = value,
        timestamp = timestamp,
        totalPoints = points,
        actionName = "Бег",
        actionUnit = UnitType.KM,
        nature = ActionNature.USEFUL,
        pointsPerUnit = 1.0
    )

    @Test
    fun `две записи одной активности за день попадают в одну ячейку`() {
        val day = dayStart(2026, 3, 10)
        val cell = groupRecordsByDay(
            listOf(
                record(1, timestamp = atHour(day, 9), points = 2.0),
                record(2, timestamp = atHour(day, 19), points = 3.5)
            )
        )[1L to day]

        assertEquals(listOf(1L, 2L), cell?.records?.map { it.id })
        assertEquals(5.5, cell?.totalPoints ?: 0.0, 0.0001)
        assertTrue(cell!!.hasMany)
        assertEquals(1L, cell.firstRecordId)
    }

    @Test
    fun `записи внутри ячейки идут по времени, а не по порядку входа`() {
        val day = dayStart(2026, 3, 10)
        val cell = groupRecordsByDay(
            // Room отдаёт по убыванию времени; порядок в ячейке должен быть обратным.
            listOf(
                record(7, timestamp = atHour(day, 21)),
                record(3, timestamp = atHour(day, 8)),
                record(5, timestamp = atHour(day, 13))
            )
        )[1L to day]

        assertEquals(listOf(3L, 5L, 7L), cell?.records?.map { it.id })
    }

    @Test
    fun `разные дни и разные активности не сливаются`() {
        val day1 = dayStart(2026, 3, 10)
        val day2 = dayStart(2026, 3, 11)
        val cells = groupRecordsByDay(
            listOf(
                record(1, activityId = 1, timestamp = atHour(day1, 1)),
                record(2, activityId = 2, timestamp = atHour(day1, 1)),
                record(3, activityId = 1, timestamp = atHour(day2, 1))
            )
        )

        assertEquals(3, cells.size)
        assertEquals(listOf(1L), cells[1L to day1]?.records?.map { it.id })
        assertEquals(listOf(2L), cells[2L to day1]?.records?.map { it.id })
        assertEquals(listOf(3L), cells[1L to day2]?.records?.map { it.id })
        assertFalse(cells[1L to day1]!!.hasMany)
    }

    @Test
    fun `живой день без записей не создаёт ячейку`() {
        // Ячейка появляется только из записей: «пустую» матрица рисует серой сама.
        assertTrue(groupRecordsByDay(emptyList()).isEmpty())
        assertNull(groupRecordsByDay(emptyList())[1L to 0L])
    }

    @Test
    fun `вредная запись даёт отрицательную сумму, и ячейка остаётся непустой`() {
        val day = dayStart(2026, 3, 10)
        val cell = groupRecordsByDay(
            listOf(
                record(1, timestamp = atHour(day, 10), points = -5.0),
                record(2, timestamp = atHour(day, 12), points = -5.0)
            )
        )[1L to day]

        assertEquals(-10.0, cell?.totalPoints ?: 0.0, 0.0001)
        assertFalse(cell!!.isEmpty)
        assertTrue(cell.hasMany)
        // Отсортированная по времени запись совпадает с началом дня.
        assertEquals(day, cell.records.first().timestamp.atStartOfDay())
    }
}
