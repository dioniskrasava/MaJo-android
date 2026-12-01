package app.majo.domain.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Правила разбора поля «Сколько» для кнопки «Случилось».
 *
 * Тест важен тем, что правило используется в двух местах (экран записи и диалог
 * матрицы), а раньше там была почти одинаковая логика «в каждой руке по копии».
 */
class HappenedValueTest {

    @Test
    fun `пустое поле означает одно событие`() {
        assertEquals(1.0, HappenedValue.parse("")!!, 0.0)
        assertEquals(1.0, HappenedValue.parse("   ")!!, 0.0)
    }

    @Test
    fun `положительное число сохраняется как есть`() {
        assertEquals(1.0, HappenedValue.parse("1")!!, 0.0)
        assertEquals(2.5, HappenedValue.parse("2.5")!!, 0.0)
        assertEquals(12.0, HappenedValue.parse(" 12 ")!!, 0.0)
    }

    @Test
    fun `ноль и отрицательное значение не сохраняются`() {
        assertNull(HappenedValue.parse("0"))
        assertNull(HappenedValue.parse("0.0"))
        assertNull(HappenedValue.parse("-1"))
        assertNull(HappenedValue.parse("-2.5"))
    }

    @Test
    fun `нечисловой ввод не сохраняется`() {
        assertNull(HappenedValue.parse("-"))
        assertNull(HappenedValue.parse("."))
        assertNull(HappenedValue.parse("abc"))
        assertNull(HappenedValue.parse("1,5")) // запятая не десятичный разделитель
    }
}
