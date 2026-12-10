package app.majo.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.DailyProgress
import app.majo.domain.model.action.DailyStatus
import app.majo.ui.util.toLocalizedString

/**
 * Блок «Обязательное на сегодня» в журнале (шаг 8).
 *
 * Показывает **все** ежедневные полезные/нейтральные активности с их состоянием
 * за выбранный день: «не выполнено» / «частично» / «выполнено» (решение №35).
 * Именно поэтому сюда попадают и активности без записей — иначе увидеть
 * «не выполнено» было бы невозможно.
 *
 * Клик по пункту открывает запись за этот день: блок — это быстрый список дел,
 * а не справочник; человек, увидев «не выполнено», хочет сразу отметить.
 *
 * Блок не фильтруется фильтром природы (как и итог дня, решение №24): обязательства
 * не зависят от того, какой срез истории сейчас смотрят.
 *
 * @param progress Итоги по ежедневным активностям, уже в ручном порядке (шаг 7).
 * @param dayStartMs Начало дня, за который считается состояние; нужен для перехода.
 * @param onAddClick Переход к записи этой активности за выбранный день.
 */
@Composable
fun DailyRequiredCard(
    progress: List<DailyProgress>,
    onAddClick: (Long, Long) -> Unit,
    dayStartMs: Long,
    modifier: Modifier = Modifier
) {
    // Пустую карточку не показываем: заголовок без содержимого занимает место
    // и выглядит как сбой.
    if (progress.isEmpty()) return

    val doneCount = progress.count { it.status == DailyStatus.DONE }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.daily_required_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.daily_progress_summary, doneCount, progress.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Пункты в строку с горизонтальной прокруткой, а не списком в столбик:
            // вертикальный список обязательных дел съел бы половину журнала,
            // а ради «выполнено / частично» столько места не нужно.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                progress.forEach { item ->
                    DailyProgressChip(
                        item = item,
                        onClick = { onAddClick(item.action.id, dayStartMs) }
                    )
                }
            }
        }
    }
}

/**
 * Один пункт блока «Обязательное на сегодня».
 *
 * Иконка и цвет передают состояние, подпись — сколько набрано и до какого минимума.
 * Текст состояния дублирует цвет словами: полагаться только на цвет нельзя
 * (дальтонизм), а иконка без подписи не объясняет разницу «частично» и «не сделано».
 */
@Composable
private fun DailyProgressChip(
    item: DailyProgress,
    onClick: () -> Unit
) {
    val (icon, tint) = when (item.status) {
        DailyStatus.DONE -> Icons.Default.CheckCircle to DoneColor
        DailyStatus.PARTIAL -> Icons.Default.Timelapse to MaterialTheme.colorScheme.tertiary
        DailyStatus.NOT_DONE -> Icons.Default.RadioButtonUnchecked to MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        // Modifier.clickable, а не параметр onClick у Surface: кликабельный Surface
        // в Material3 помечен экспериментальным, а здесь хватает обычного ripple.
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = item.action.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = dailyProgressDetails(item),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Подпись пункта: значение/минимум и словесное состояние.
 *
 * Форматы намеренно разные:
 * - есть минимум → «20 / 30 мин» + «частично»;
 * - без минимума → «выполнено»/«не выполнено» без чисел, потому что сравнивать не с чем.
 */
@Composable
private fun dailyProgressDetails(item: DailyProgress): String {
    val min = item.action.dailyMinValue
    val status = when (item.status) {
        DailyStatus.DONE -> stringResource(R.string.daily_status_done)
        DailyStatus.PARTIAL -> stringResource(R.string.daily_status_partial)
        DailyStatus.NOT_DONE -> stringResource(R.string.daily_status_not_done)
    }

    if (min == null || min <= 0.0) return status

    val unit = item.action.unit.toLocalizedString()
    return "${formatValue(item.done)} / ${formatValue(min)} $unit · $status"
}

/** Значение без лишнего «.0»: «20», а не «20.0»; дробное остаётся дробным. */
private fun formatValue(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)

/** Цвет «выполнено»: не берём из ColorScheme, чтобы зелёный не менялся темой. */
private val DoneColor = Color(0xFF4CAF50)
