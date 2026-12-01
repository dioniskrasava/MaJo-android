package app.majo.domain.model.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Правила архива, которые видит UI (шаг 5).
 *
 * Проверяется поведение, а не устройство: какие активности попадают на вкладку,
 * можно ли архивную выбрать для записи, нужна ли пометка в истории.
 */
class ActionArchiveTest {

    private fun action(id: Long, isActive: Boolean) = Action(
        id = id,
        name = "Активность $id",
        type = ActionType.COUNT,
        unit = UnitType.REPETITION,
        pointsPerUnit = 1.0,
        isActive = isActive
    )

    private val alive = action(1, isActive = true)
    private val archived = action(2, isActive = false)

    @Test
    fun `вкладка Активные отбирает только живые`() {
        assertTrue(ActionListTab.ACTIVE.matches(alive))
        assertFalse(ActionListTab.ACTIVE.matches(archived))
    }

    @Test
    fun `вкладка Архив отбирает только архивные`() {
        assertFalse(ActionListTab.ARCHIVED.matches(alive))
        assertTrue(ActionListTab.ARCHIVED.matches(archived))
    }

    @Test
    fun `обычный выбор записи не предлагает архивную`() {
        assertTrue(alive.isSelectableForRecord(showArchived = false))
        assertFalse(archived.isSelectableForRecord(showArchived = false))
    }

    @Test
    fun `с переключателем Показать архивные архивная доступна для записи`() {
        // Решение №21: архивной можно записать за любую дату, в том числе после архивации.
        assertTrue(archived.isSelectableForRecord(showArchived = true))
        assertTrue(alive.isSelectableForRecord(showArchived = true))
    }

    @Test
    fun `пометка в истории нужна только архивной`() {
        assertFalse(alive.isArchivedMarkerNeeded())
        assertTrue(archived.isArchivedMarkerNeeded())
    }

    @Test
    fun `группы вкладок не пересекаются`() {
        val all = listOf(alive, archived)
        val active = all.filter { ActionListTab.ACTIVE.matches(it) }
        val archive = all.filter { ActionListTab.ARCHIVED.matches(it) }

        assertEquals(listOf(alive), active)
        assertEquals(listOf(archived), archive)
        assertEquals(all.size, active.size + archive.size)
    }
}
