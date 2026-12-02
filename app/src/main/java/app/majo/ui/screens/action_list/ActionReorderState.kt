package app.majo.ui.screens.action_list

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/**
 * Состояние перетаскивания карточки в списке активностей (шаг 7).
 *
 * Держит только «визуальную» часть жеста: какая карточка едет, на сколько она
 * смещена и над каким местом списка сейчас палец. Порядок здесь не меняется —
 * когда палец отпущен, [end] возвращает **новый порядок видимых** активностей,
 * а экран вливает его в общий список через `mergeVisibleOrder` и отправляет
 * в ViewModel.
 *
 * Почему не двигаем элементы во время жеста: данные приходят из Room, и локальная
 * перестановка тут же перезаписывалась бы потоком из базы. Одна запись в конце
 * жеста — одна транзакция и предсказуемый порядок.
 *
 * @param listState Состояние `LazyColumn` — из него берутся экранные координаты
 *   элементов и границы видимой области (для автоскролла).
 */
@Stable
class ActionReorderState(
    private val listState: LazyListState
) {
    /** id перетаскиваемой активности или null, если перетаскивания нет. */
    var draggedId: Long? by mutableStateOf(null)
        private set

    /** Смещение карточки по вертикали относительно её обычного места. */
    var translationY: Float by mutableFloatStateOf(0f)
        private set

    /** Индекс в видимом списке, над которым сейчас палец: подсветка места вставки. */
    var hoveredIndex: Int by mutableIntStateOf(-1)
        private set

    /** Позиция пальца в координатах окна списка. */
    private var fingerY = 0f

    /** За сколько точек от верхнего края карточки её взяли: карточка едет под пальцем. */
    private var grabOffset = 0f

    /** Индекс карточки в видимом списке в момент старта. */
    private var startIndex = -1

    val isDragging: Boolean get() = draggedId != null

    /**
     * Начало жеста долгим нажатием на карточку.
     *
     * @param id Активность, которую взяли.
     * @param localY Координата пальца внутри карточки (её даёт `onDragStart`).
     */
    fun start(id: Long, localY: Float) {
        val info = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == id } ?: return
        begin(id, info.index, info.offset + localY, localY.coerceIn(0f, info.size.toFloat()))
    }

    /**
     * Начало жеста за «ручку» перетаскивания: без долгого нажатия.
     *
     * Ручка маленькая и лежит в середине карточки, поэтому точку захвата
     * берём её центр: палец уже там, и карточка не прыгает.
     */
    fun startFromCenter(id: Long) {
        val info = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.key == id } ?: return
        val center = info.size / 2f
        begin(id, info.index, info.offset + center, center)
    }

    private fun begin(id: Long, index: Int, finger: Float, grab: Float) {
        draggedId = id
        startIndex = index
        hoveredIndex = index
        fingerY = finger
        grabOffset = grab
        translationY = 0f
    }

    /**
     * Палец сдвинулся.
     *
     * @return Шаг автоскролла в точках (0 — прокрутка не нужна). Прокрутить список
     *   должен вызывающий: `LazyListState.dispatchRawDelta` — suspend-функция.
     */
    fun drag(deltaY: Float): Float {
        if (draggedId == null) return 0f
        fingerY += deltaY
        updatePosition()
        return autoScrollStep()
    }

    /** Жест прерван (например, системным свайпом) — просто сбрасываем состояние. */
    fun cancel() {
        draggedId = null
        translationY = 0f
        hoveredIndex = -1
        startIndex = -1
    }

    /**
     * Конец жеста.
     *
     * @param visibleIds Текущий порядок видимых активностей.
     * @return Новый порядок видимых или null, если карточка осталась на месте.
     */
    fun end(visibleIds: List<Long>): List<Long>? {
        val from = startIndex
        val to = hoveredIndex
        val id = draggedId
        cancel()
        if (id == null || from < 0 || to < 0 || from == to) return null
        if (from !in visibleIds.indices) return null
        val moved = visibleIds.toMutableList().apply {
            val item = removeAt(from)
            add(to.coerceIn(0, size), item)
        }
        return moved.takeIf { it != visibleIds && it.contains(id) }
    }

    /** Пересчитывает смещение карточки и место вставки по текущей вёрстке списка. */
    private fun updatePosition() {
        val id = draggedId ?: return
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }
        if (info != null) {
            // Карточка должна стоять так, чтобы точка захвата была под пальцем.
            translationY = fingerY - grabOffset - info.offset
        }
        hoveredIndex = nearestIndexToFinger()
    }

    /**
     * Ближайшая по центру карточка под пальцем. Сама перетаскиваемая карточка
     * из кандидатов исключена: иначе цель всегда была бы «собой».
     */
    private fun nearestIndexToFinger(): Int {
        val items = listState.layoutInfo.visibleItemsInfo
        if (items.isEmpty()) return hoveredIndex
        val nearest = items
            .filter { it.key != draggedId }
            .minByOrNull { abs(it.offset + it.size / 2f - fingerY) }
        return nearest?.index ?: hoveredIndex
    }

    /** Держим палец у верхней/нижней границы — список едет сам. */
    private fun autoScrollStep(): Float {
        val info = listState.layoutInfo
        val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
        if (viewport <= 0f) return 0f
        val threshold = viewport * 0.12f
        val step = viewport * 0.02f
        return when {
            fingerY < info.viewportStartOffset + threshold -> -step
            fingerY > info.viewportEndOffset - threshold -> step
            else -> 0f
        }
    }
}
