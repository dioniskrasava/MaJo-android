package app.majo.ui.screens.logs

import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.NatureFilter
import app.majo.domain.model.record.ActionRecord
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Фильтрация логов по природе (шаг 4).
 *
 * Главное, что проверяется: заголовок дня не остаётся на экране без записей —
 * иначе фильтр «Вредное» выглядит как «дни пропали».
 */
class LogsFilterTest {

    private fun record(id: Long, nature: ActionNature) = ActionRecord(
        id = id,
        activityId = 1,
        value = 1.0,
        timestamp = 0L,
        totalPoints = 0.0,
        nature = nature
    )

    private fun item(id: Long, nature: ActionNature) = LogListItem.Item(record(id, nature), null)

    private val header1 = LogListItem.Header("1 января")
    private val header2 = LogListItem.Header("2 января")

    @Test
    fun `ALL возвращает список без изменений`() {
        val list = listOf(header1, item(1, ActionNature.USEFUL), item(2, ActionNature.HARMFUL))
        assertEquals(list, filterLogList(list, NatureFilter.ALL))
    }

    @Test
    fun `отфильтрованные записи не оставляют пустых дней`() {
        val list = listOf(
            header1,
            item(1, ActionNature.USEFUL),
            header2,
            item(2, ActionNature.HARMFUL)
        )

        // Вредное: день 1 (только полезная запись) должен исчезнуть целиком.
        assertEquals(
            listOf(header2, item(2, ActionNature.HARMFUL)),
            filterLogList(list, NatureFilter.HARMFUL)
        )
    }

    @Test
    fun `заголовок остаётся, если под ним есть подходящая запись`() {
        val list = listOf(
            header1,
            item(1, ActionNature.USEFUL),
            item(2, ActionNature.HARMFUL)
        )
        assertEquals(
            listOf(header1, item(2, ActionNature.HARMFUL)),
            filterLogList(list, NatureFilter.HARMFUL)
        )
    }

    @Test
    fun `фильтр без совпадений даёт пустой список`() {
        val list = listOf(header1, item(1, ActionNature.USEFUL))
        assertEquals(emptyList<LogListItem>(), filterLogList(list, NatureFilter.HARMFUL))
    }

    @Test
    fun `нейтральное отбирается отдельно от полезного`() {
        val list = listOf(
            header1,
            item(1, ActionNature.USEFUL),
            item(2, ActionNature.NEUTRAL)
        )
        assertEquals(
            listOf(header1, item(2, ActionNature.NEUTRAL)),
            filterLogList(list, NatureFilter.NEUTRAL)
        )
    }
}
