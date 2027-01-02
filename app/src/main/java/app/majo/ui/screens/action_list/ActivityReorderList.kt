package app.majo.ui.screens.action_list

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.majo.R
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.Category
import app.majo.domain.model.action.mergeVisibleOrder
import app.majo.ui.components.ActionCard
import kotlinx.coroutines.launch

/**
 * Список активностей с ручной сортировкой (шаг 7).
 *
 * Перетаскивание работает двумя способами: долгое нажатие на карточку и жест
 * за ручку справа. Пока карточка едет, список не листается обычным скроллом
 * (`userScrollEnabled = false`): иначе жест «тяну вниз» одновременно прокручивал
 * бы список. Вместо этого у краёв включается автоскролл — без него до дальних
 * карточек длинного списка не дотянуться.
 *
 * Место вставки подсвечивается полоской над карточкой: без неё непонятно,
 * куда именно встанет элемент, пока соседи стоят на месте.
 *
 * @param actions Видимые активности в текущем порядке.
 * @param fullOrder Полный порядок всех активностей (включая скрытые фильтром).
 * @param onMove Вызывается с **полным** новым порядком: скрытые экран не видит,
 *   поэтому слияние делает [mergeVisibleOrder] здесь, а не в ViewModel.
 * @param categories Все категории — для цвета чипа на карточке (решение №33).
 * @param reorderEnabled Включено ли перетаскивание. На вкладке «Архив» и при
 *   фильтре природы оно выключено: ручка не показывается, долгое нажатие
 *   не перехватывается, и карточка ведёт себя как обычный элемент списка.
 */
@Composable
fun ActivityReorderList(
    actions: List<Action>,
    fullOrder: List<Long>,
    useColors: Boolean,
    cardAlpha: Float,
    onClick: (Long) -> Unit,
    onMove: (List<Long>) -> Unit,
    categories: List<Category> = emptyList(),
    modifier: Modifier = Modifier,
    reorderEnabled: Boolean = true,
    listState: LazyListState = rememberLazyListState()
) {
    val reorderState = remember(listState) { ActionReorderState(listState) }
    val scope = rememberCoroutineScope()
    val insertColor = MaterialTheme.colorScheme.primary

    fun finishDrag() {
        val draggedId = reorderState.draggedId ?: return
        val newVisible = reorderState.end(actions.map { it.id }) ?: return
        onMove(mergeVisibleOrder(fullOrder, newVisible))
        // Карточку могли утащить за пределы экрана — возвращаем её в кадр.
        val targetIndex = newVisible.indexOf(draggedId)
        if (targetIndex >= 0) {
            scope.launch { listState.animateScrollToItem(targetIndex) }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 16.dp),
            // Во время перетаскивания список листает только автоскролл.
            userScrollEnabled = !reorderState.isDragging
        ) {
            itemsIndexed(
                items = actions,
                key = { _, action -> action.id }
            ) { index, action ->
                val isDragged = reorderState.draggedId == action.id
                // Полоска-место вставки: над карточкой, на которую смотрит палец.
                val showInsertionMarker = reorderState.isDragging &&
                    !isDragged &&
                    reorderState.hoveredIndex == index

                Box {
                    ActionCard(
                        action = action,
                        useColors = useColors,
                        cardAlpha = cardAlpha,
                        onClick = { if (!reorderState.isDragging) onClick(action.id) },
                        categories = categories,
                        showDragHandle = reorderEnabled,
                        isDragging = isDragged,
                        modifier = Modifier
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer(
                                translationY = if (isDragged) reorderState.translationY else 0f
                            )
                            .alpha(if (isDragged) 0.92f else 1f)
                            // Полоска места вставки рисуется поверх карточки, а не
                            // вставляется в поток: иначе она сдвигала бы соседей
                            // и место вставки «прыгало» бы под пальцем.
                            .then(
                                if (showInsertionMarker) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        drawRect(
                                            color = insertColor,
                                            topLeft = Offset(12.dp.toPx(), 0f),
                                            size = Size(size.width - 24.dp.toPx(), 3.dp.toPx())
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            // Долгое нажатие на карточку. Жест висит именно на карточке,
                            // а не на списке: иначе он перехватывал бы обычный скролл.
                            .pointerInput(action.id, reorderEnabled) {
                                if (!reorderEnabled) return@pointerInput
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset -> reorderState.start(action.id, offset.y) },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val scrollBy = reorderState.drag(dragAmount.y)
                                        if (scrollBy != 0f) {
                                            scope.launch { listState.dispatchRawDelta(scrollBy) }
                                        }
                                    },
                                    onDragEnd = { finishDrag() },
                                    onDragCancel = { reorderState.cancel() }
                                )
                            },
                        dragHandleModifier = Modifier.pointerInput(action.id, reorderEnabled) {
                            if (!reorderEnabled) return@pointerInput
                            // Ручка: без долгого нажатия, точку захвата берём по центру.
                            detectDragGestures(
                                onDragStart = { reorderState.startFromCenter(action.id) },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val scrollBy = reorderState.drag(dragAmount.y)
                                    if (scrollBy != 0f) {
                                        scope.launch { listState.dispatchRawDelta(scrollBy) }
                                    }
                                },
                                onDragEnd = { finishDrag() },
                                onDragCancel = { reorderState.cancel() }
                            )
                        }
                    )
                }
            }
        }

        if (reorderState.isDragging) {
            Text(
                text = stringResource(R.string.reorder_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
    }
}
