package app.majo.ui.screens.matrix

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import app.majo.R
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.UnitType
import app.majo.domain.model.record.ActionRecord
import app.majo.ui.util.toLocalizedString
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Диалог «Записи за день» — то, что открывается по клику на непустую ячейку матрицы.
 *
 * Решение №26: клик по ячейке показывает **список** записей активности за день
 * плюс кнопку «добавить». Раньше ячейка вела на редактирование **одной** записи
 * (`state.recordInfo` хранил id первой), и остальные записи дня были недоступны —
 * баг B8. Записи приходят уже отсортированными по времени ([MatrixCell]).
 *
 * Диалог не удаляет записи: удаление живёт на экране записи и подтверждается там.
 * Здесь две операции — открыть конкретную запись и добавить новую за этот день.
 *
 * @param action Активность, чья ячейка нажата (для заголовка и подписи «добавить»).
 * @param dayStart Начало дня в поясе устройства.
 * @param records Все записи этой активности за день; список может быть пустым.
 * @param onDismiss Закрыть диалог.
 * @param onRecordClick Открыть запись на редактирование.
 * @param onAddRecord Перейти на экран добавления записи за этот день.
 */
@Composable
fun MatrixDayRecordsDialog(
    action: Action,
    dayStart: Long,
    records: List<ActionRecord>,
    onDismiss: () -> Unit,
    onRecordClick: (Long) -> Unit,
    onAddRecord: () -> Unit
) {
    val dateFormatter = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    // Итог считаем по снимкам очков — так же, как сумма дня в журнале.
    val totalPoints = records.sumOf { it.totalPoints }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = action.name,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.matrix_day_records_title, dateFormatter.format(Date(dayStart))),
                    style = MaterialTheme.typography.titleMedium
                )
                if (records.isEmpty()) {
                    // В диалог пустая ячейка обычно не попадает, но показывать
                    // пустоту без объяснения — хуже, чем сказать, что записей нет.
                    Text(
                        text = stringResource(R.string.no_records_for_day),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    // Русская плюрализация: «1 запись / 2 записи / 5 записей».
                    Text(
                        text = pluralStringResource(R.plurals.matrix_day_records_count, records.size, records.size),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.matrix_day_records_total, formatPoints(totalPoints)),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (totalPoints < 0) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                    )
                    // Список ограничен по высоте: за день может быть много записей,
                    // а диалог не должен занимать весь экран.
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(records, key = { it.id }) { record ->
                            DayRecordRow(
                                record = record,
                                timeText = timeFormatter.format(Date(record.timestamp)),
                                onClick = { onRecordClick(record.id) }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onAddRecord,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.add_record_title))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

/**
 * Строка записи в диалоге: время, значение, очки.
 *
 * Вся строка кликабельна и ведёт на экран редактирования этой записи — так
 * пользователь попадает ровно в ту запись, которую выбрал, а не в первую за день.
 */
@Composable
private fun DayRecordRow(
    record: ActionRecord,
    timeText: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = formatValue(record),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = formatPoints(record.totalPoints),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (record.totalPoints < 0) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Значение записи вместе с локализованной единицей.
 *
 * Для [UnitType.NONE] подписи единицы нет, поэтому показываем только число:
 * «1 км» читается, а «1 Нет» — нет.
 */
@Composable
private fun formatValue(record: ActionRecord): String {
    val number = formatNumber(record.value)
    return if (record.actionUnit == UnitType.NONE) {
        number
    } else {
        "$number ${record.actionUnit.toLocalizedString()}"
    }
}

private fun formatPoints(points: Double): String = if (points > 0) {
    "+${formatNumber(points)}"
} else {
    formatNumber(points)
}

private fun formatNumber(value: Double): String {
    // Целое показываем без хвоста «.0», дробное — с одним знаком: 3, 2.5, -1.
    return if (value == value.toLong().toDouble()) {
        value.toLong().toString()
    } else {
        String.format(Locale.getDefault(), "%.1f", value)
    }
}
