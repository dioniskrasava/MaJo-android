package app.majo.ui.screens.add_record

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.majo.domain.model.action.Action
import app.majo.ui.common.NumberInput
import app.majo.ui.common.SimpleTopAppBar
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import app.majo.R
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.isArchivedMarkerNeeded
import app.majo.domain.model.action.isSelectableForRecord
import app.majo.domain.model.action.ActionType


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecordScreen(
    viewModel: AddRecordViewModel,
    onNavigateBack: () -> Unit
) {
    val activities by viewModel.activities.collectAsState()
    val selectedAction by viewModel.selectedAction.collectAsState()
    val recordValue by viewModel.recordValue.collectAsState()
    val calculatedPoints by viewModel.calculatedPoints.collectAsState()

    val timestamp by viewModel.timestamp.collectAsState()
    val isEditMode by viewModel.isEditMode.collectAsState()
    val showNumberInput by viewModel.showNumberInput.collectAsState()
    val showArchived by viewModel.showArchived.collectAsState()

    var showDatePicker by remember { mutableStateOf(false) }

    // Форматтер для отображения даты
    val dateFormater = remember { SimpleDateFormat("dd MMMM yyyy", Locale("ru")) }

    // ----------------------*----- добавляем тайм-пикер
    val context = LocalContext.current

    // Форматировщик для отображения выбранного времени
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    // Подготовка данных для диалога
    val calendar = Calendar.getInstance().apply { timeInMillis = timestamp }
    val timePickerDialog = TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            viewModel.updateTime(hourOfDay, minute)
        },
        calendar.get(Calendar.HOUR_OF_DAY),
        calendar.get(Calendar.MINUTE),
        true // 24-часовой формат
    )

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = if (isEditMode) stringResource(R.string.edit_record_title) else stringResource(R.string.add_record_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // 1. Выбор Активности.
            // Архивные по умолчанию скрыты, но их можно показать переключателем
            // в самом меню: запись за прошлую дату в архивную активность разрешена
            // (решение №21), просто она не должна попадаться под руку каждый раз.
            ActivityDropdown(
                activities = activities,
                selectedAction = selectedAction,
                showArchived = showArchived,
                onShowArchivedChange = viewModel::setShowArchived,
                onSelectAction = viewModel::selectAction
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 2. Поле ввода Значения, «Случилось» у вредного или бинарный ввод.
            // collectAsState для showNumberInput прочитан выше, на верхнем уровне:
            // внутри условий Compose запрещает менять число/порядок подписок.
            //
            // «Случилось» — это быстрый ввод новой записи. В режиме редактирования
            // показываем обычное поле: там пользователь меняет уже записанное значение,
            // и подмена его на «1 событие» потеряла бы данные.
            if (selectedAction?.nature == ActionNature.HARMFUL && !isEditMode) {
                // Вредная привычка: кнопки «Да/Нет» нет, есть «Случилось» (решение №18).
                // Для не-BINARY типов («количество» и т. п.) — ещё поле «Сколько»;
                // пустое поле означает одно событие (значение 1.0).
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (selectedAction?.type != ActionType.BINARY) {
                        NumberInput(
                            value = recordValue,
                            // Количество вредных событий не бывает отрицательным:
                            // знак ставит калькулятор по природе, а не пользователь.
                            onValueChange = { newValue ->
                                if (!newValue.startsWith("-")) viewModel.updateRecordValue(newValue)
                            },
                            label = stringResource(R.string.how_many),
                            keyboardType = KeyboardType.Number
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = stringResource(R.string.select_value),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Button(
                        onClick = { viewModel.markHappened(onSuccess = onNavigateBack) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.happened), color = Color.White)
                    }
                }
            } else if (selectedAction?.type == ActionType.BINARY &&
                selectedAction?.nature != ActionNature.HARMFUL &&
                !showNumberInput
            ) {
                // Бинарный выбор
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.select_value),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = { viewModel.setBinaryValue(1.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.yes), color = Color.White)
                        }
                        Button(
                            onClick = { viewModel.setBinaryValue(-1.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.no), color = Color.White)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { viewModel.enableNumberInput() }
                    ) {
                        Text(stringResource(R.string.standard_input))
                    }
                }
            } else {
                // Обычный ввод числа
                NumberInput(
                    value = recordValue,
                    onValueChange = viewModel::updateRecordValue,
                    label = stringResource(R.string.value_hint, selectedAction?.unit?.name?.lowercase() ?: ""),
                    keyboardType = KeyboardType.Number
                )
            }

            Spacer(modifier = Modifier.height(16.dp))


            // Выбор даты
            OutlinedTextField(
                value = dateFormater.format(Date(timestamp)),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.record_date)) },
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(Icons.Default.DateRange, contentDescription = "Выбрать дату")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Поле отображения и выбора времени
            OutlinedTextField(
                value = timeFormatter.format(Date(timestamp)),
                onValueChange = { },
                label = { Text(stringResource(R.string.record_time)) },
                readOnly = true, // Запрещаем ввод с клавиатуры
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { timePickerDialog.show() }, // Открываем диалог по клику
                enabled = false, // Чтобы поле выглядело кликабельным, но не фокусировалось
                colors = OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledBorderColor = MaterialTheme.colorScheme.outline,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Отображение Рассчитанных очков
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.points_for_record),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = String.format("%.2f", calculatedPoints),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 4. Кнопка Сохранить/Обновить
            Button(
                onClick = {
                    viewModel.saveRecord(onSuccess = onNavigateBack)
                },
                enabled = selectedAction != null && recordValue.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isEditMode) stringResource(R.string.update_record) else stringResource(R.string.save_record))
            }

            // Кнопка удаления (только в режиме редактирования)
            if (isEditMode) {
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        viewModel.deleteRecord(onSuccess = onNavigateBack)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.delete_record))
                }
            }
        }
    }




    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { viewModel.updateTimestamp(it) }
                    showDatePicker = false
                }) { Text("ОК") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

/**
 * Выпадающий список активностей для новой записи.
 *
 * Архивные активности скрыты по умолчанию: они не в матрице и в обычном выборе
 * не нужны. Но записать что-то задним числом в архивную активность можно
 * (решение №21), поэтому в самом меню есть переключатель «Показать архивные» —
 * без него такая запись была бы недоступна из UI.
 *
 * Выбранная архивная активность в поле показывается с пометкой «в архиве»:
 * иначе непонятно, почему её нет в списке.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActivityDropdown(
    activities: List<Action>,
    selectedAction: Action?,
    showArchived: Boolean,
    onShowArchivedChange: (Boolean) -> Unit,
    onSelectAction: (Action) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val visibleActivities = remember(activities, showArchived) {
        activities.filter { it.isSelectableForRecord(showArchived) }
    }

    val fieldText = when {
        selectedAction == null -> stringResource(R.string.select_activity)
        selectedAction.isArchivedMarkerNeeded() ->
            "${selectedAction.name} (${stringResource(R.string.archived_badge)})"
        else -> selectedAction.name
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            readOnly = true,
            value = fieldText,
            onValueChange = { },
            label = { Text(stringResource(R.string.activity)) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            modifier = Modifier.menuAnchor().fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            // Переключатель живёт внутри меню, поэтому меню не закрывается:
            // пользователь сначала включает архивные, потом выбирает нужную.
            DropdownMenuItem(
                text = { Text(stringResource(R.string.show_archived)) },
                leadingIcon = {
                    Checkbox(checked = showArchived, onCheckedChange = null)
                },
                onClick = { onShowArchivedChange(!showArchived) },
                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
            )
            HorizontalDivider()
            if (visibleActivities.isEmpty()) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.no_selectable_activities)) },
                    onClick = {},
                    enabled = false,
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
            visibleActivities.forEach { action ->
                DropdownMenuItem(
                    text = {
                        Text(
                            if (action.isArchivedMarkerNeeded()) {
                                "${action.name} (${stringResource(R.string.archived_badge)})"
                            } else {
                                action.name
                            }
                        )
                    },
                    onClick = {
                        onSelectAction(action)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )
            }
        }
    }
}
