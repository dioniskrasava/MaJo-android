package app.majo.domain.model.action

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Правила общего фильтра природы (шаг 4).
 *
 * Тест важен тем, что фильтр применяется в четырёх местах, и ошибка «показываем
 * не то» или «спрятали всё» выглядит для пользователя как потеря данных.
 */
class NatureFilterTest {

    @Test
    fun `ALL пропускает любую природу`() {
        ActionNature.entries.forEach { nature ->
            assertTrue(NatureFilter.ALL.matches(nature))
        }
    }

    @Test
    fun `каждый конкретный фильтр пропускает только свою природу`() {
        assertEquals(true, NatureFilter.USEFUL.matches(ActionNature.USEFUL))
        assertFalse(NatureFilter.USEFUL.matches(ActionNature.NEUTRAL))
        assertFalse(NatureFilter.USEFUL.matches(ActionNature.HARMFUL))

        assertFalse(NatureFilter.NEUTRAL.matches(ActionNature.USEFUL))
        assertEquals(true, NatureFilter.NEUTRAL.matches(ActionNature.NEUTRAL))
        assertFalse(NatureFilter.NEUTRAL.matches(ActionNature.HARMFUL))

        assertFalse(NatureFilter.HARMFUL.matches(ActionNature.USEFUL))
        assertFalse(NatureFilter.HARMFUL.matches(ActionNature.NEUTRAL))
        assertEquals(true, NatureFilter.HARMFUL.matches(ActionNature.HARMFUL))
    }

    @Test
    fun `сохранённое значение читается по имени`() {
        NatureFilter.entries.forEach { filter ->
            assertEquals(filter, NatureFilter.fromStoredValue(filter.name))
        }
    }

    @Test
    fun `пустое или неизвестное значение даёт ALL`() {
        assertEquals(NatureFilter.ALL, NatureFilter.fromStoredValue(null))
        assertEquals(NatureFilter.ALL, NatureFilter.fromStoredValue(""))
        assertEquals(NatureFilter.ALL, NatureFilter.fromStoredValue("VICE"))
        assertEquals(NatureFilter.ALL, NatureFilter.fromStoredValue("useful"))
    }
}
