package app.majo.domain.model.action

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Порядок ручной сортировки (шаг 7).
 *
 * Проверяется главное свойство: перетаскивание видимых карточек не сдвигает
 * скрытые (отфильтрованные) активности. Если бы это правило нарушалось,
 * порядок «дрожал» бы при смене фильтра или вкладки архива.
 */
class ActionOrderTest {

    @Test
    fun `полный список переставляется целиком`() {
        assertEquals(
            listOf(3L, 2L, 1L),
            mergeVisibleOrder(allIds = listOf(1L, 2L, 3L), newVisibleOrder = listOf(3L, 2L, 1L))
        )
    }

    @Test
    fun `скрытые остаются на своих местах`() {
        // Видимы 1, 3, 5; пользователь поменял 1 и 5 местами.
        assertEquals(
            listOf(5L, 2L, 3L, 4L, 1L),
            mergeVisibleOrder(
                allIds = listOf(1L, 2L, 3L, 4L, 5L),
                newVisibleOrder = listOf(5L, 3L, 1L)
            )
        )
    }

    @Test
    fun `неизвестные id игнорируются`() {
        assertEquals(
            listOf(2L, 1L, 3L),
            mergeVisibleOrder(
                allIds = listOf(1L, 2L, 3L),
                newVisibleOrder = listOf(2L, 99L, 1L)
            )
        )
    }

    @Test
    fun `повторы в новом порядке не ломают список`() {
        assertEquals(
            listOf(2L, 1L, 3L),
            mergeVisibleOrder(
                allIds = listOf(1L, 2L, 3L),
                newVisibleOrder = listOf(2L, 2L, 1L)
            )
        )
    }

    @Test
    fun `тот же порядок остаётся тем же`() {
        val order = listOf(1L, 2L, 3L)
        assertEquals(order, mergeVisibleOrder(order, newVisibleOrder = order))
    }

    @Test
    fun `пустой новый порядок ничего не меняет`() {
        val order = listOf(1L, 2L, 3L)
        assertEquals(order, mergeVisibleOrder(order, newVisibleOrder = emptyList()))
    }
}
