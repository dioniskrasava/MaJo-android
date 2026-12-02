package app.majo.ui.screens.matrix

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import app.majo.R
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.NatureFilter
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.RecordRepository
import app.majo.domain.service.HappenedValue
import app.majo.ui.common.SimpleTopAppBar
import app.majo.ui.components.NatureFilterRow
import app.majo.ui.components.emptyActivitiesText
import app.majo.ui.screens.settings.MatrixPeriodType
import app.majo.ui.screens.settings.SettingsEvent
import app.majo.ui.screens.settings.SettingsViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatrixScreen(
    actionRepository: ActionRepository,
    recordRepository: RecordRepository,
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onAddRecordClick: (Long, Long) -> Unit,
    onRecordClick: (Long) -> Unit,
    onSettingsClick: () -> Unit,
    useTickers: Boolean,
    cellSize: Int,
    periodType: MatrixPeriodType,
    onAddBinaryRecord: (Long, Double, Long) -> Unit
) {
    val viewModel: MatrixViewModel = viewModel(
        factory = MatrixViewModelFactory(actionRepository, recordRepository)
    )

    // Обновляем тип периода при изменении настройки
    LaunchedEffect(periodType) {
        viewModel.updatePeriodType(periodType)
    }

    val state by viewModel.state.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()
    val natureFilter = settingsState.natureFilter

    // Фильтр применяем только к строкам матрицы. `state.actions` остаётся полным:
    // по нему диалог быстрой записи находит активность по id.
    val visibleActions = remember(state.actions, natureFilter) {
        state.actions.filter { natureFilter.matches(it.nature) }
    }

    val monthFormatter = remember { SimpleDateFormat("LLLL yyyy", Locale("ru")) }
    val dayFormatter = remember { SimpleDateFormat("d", Locale.getDefault()) }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    val maxTextWidth = remember(visibleActions, useTickers) {
        var max = 0
        visibleActions.forEach { action ->
            val text = if (useTickers && action.ticker.isNotBlank()) action.ticker else action.name
            val width = textMeasurer.measure(text, style).size.width
            if (width > max) max = width
        }
        max
    }
    val leftColumnWidth = with(density) { maxTextWidth.toDp() + 16.dp }


    var showBinaryDialog by remember { mutableStateOf(false) }
    var pendingBinaryActionId by remember { mutableStateOf<Long?>(null) }
    var pendingBinaryDayStart by remember { mutableStateOf<Long?>(null) }

    // Диалог «Записи за день» (шаг 6, решение №26): клик по непустой ячейке
    // показывает все записи активности за этот день, а не открывает одну первую.
    var showDayRecords by remember { mutableStateOf(false) }
    var pendingRecordsActionId by remember { mutableStateOf<Long?>(null) }
    var pendingRecordsDayStart by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(R.string.matrix_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.matrix_settings))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Панель переключения периодов (заголовок с названием месяца/недели)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = viewModel::prevPeriod) {  // используем общий prevPeriod
                    Text("<")
                }
                Text(
                    // Формируем заголовок в зависимости от типа периода
                    text = when (state.periodType) {
                        MatrixPeriodType.MONTH -> monthFormatter.format(Date(state.startDate))
                        MatrixPeriodType.WEEK_CALENDAR, MatrixPeriodType.WEEK_ROLLING -> {
                            val start = Date(state.startDate)
                            val end = Date(state.startDate + 6 * 24 * 60 * 60 * 1000L)
                            "${dayFormatter.format(start)} – ${dayFormatter.format(end)}"
                        }
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                Row {
                    IconButton(onClick = viewModel::setCurrentPeriod) {
                        Text(stringResource(R.string.today_short))
                    }
                    IconButton(onClick = viewModel::nextPeriod) {
                        Text(">")
                    }
                }
            }

            // Общий фильтр природы (шаг 4): тот же выбор, что в журнале и логах.
            NatureFilterRow(
                selected = natureFilter,
                onSelect = { settingsViewModel.onEvent(SettingsEvent.NatureFilterChanged(it)) }
            )

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (visibleActions.isEmpty()) {
                // К7: строк нет из-за фильтра — объясняем это, а не показываем пустую сетку.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = natureFilter.emptyActivitiesText(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // Всегда горизонтальный режим
                HorizontalMatrixContent(
                    state = state,
                    actions = visibleActions,
                    useTickers = useTickers,
                    leftColumnWidth = leftColumnWidth,
                    dayCellSize = cellSize.dp,
                    dayFormatter = dayFormatter,
                    onAddRecordClick = onAddRecordClick,
                    modifier = Modifier.weight(1f),
                    onBinaryAction = { actionId, dayStart ->
                        pendingBinaryActionId = actionId
                        pendingBinaryDayStart = dayStart
                        showBinaryDialog = true
                    },
                    onOpenDayRecords = { actionId, dayStart ->
                        pendingRecordsActionId = actionId
                        pendingRecordsDayStart = dayStart
                        showDayRecords = true
                    }

                )
            }


        }

        // Диалог бинарного ввода.
        // Активность ищется безопасно: пока диалог открыт, её могли отправить
        // в архив (тогда её уже нет в `state.actions`), и `!!` уронил бы экран.
        val pendingBinaryAction = state.actions.find { it.id == pendingBinaryActionId }
        val pendingBinaryDay = pendingBinaryDayStart
        if (showBinaryDialog && pendingBinaryAction != null && pendingBinaryDay != null) {
            BinaryRecordDialog(
                action = pendingBinaryAction,
                dayStart = pendingBinaryDay,
                onDismiss = { showBinaryDialog = false },
                onConfirm = { value ->
                    // Создаём запись через переданный колбэк
                    onAddBinaryRecord(pendingBinaryAction.id, value, pendingBinaryDay)
                    showBinaryDialog = false
                },
                onStandardInput = {
                    showBinaryDialog = false
                    // Переходим на экран добавления записи с выбранной датой и активностью
                    onAddRecordClick(pendingBinaryAction.id, pendingBinaryDay)
                }
            )
        }

        // Диалог «Записи за день» (шаг 6): список всех записей активности за день
        // + добавление. Клик по конкретной записи ведёт в неё, а не в первую.
        val pendingRecordsAction = state.actions.find { it.id == pendingRecordsActionId }
        val pendingRecordsDay = pendingRecordsDayStart
        if (showDayRecords && pendingRecordsAction != null && pendingRecordsDay != null) {
            val dayRecords = state.cells[pendingRecordsAction.id to pendingRecordsDay]?.records
                ?: emptyList()
            MatrixDayRecordsDialog(
                action = pendingRecordsAction,
                dayStart = pendingRecordsDay,
                records = dayRecords,
                onDismiss = { showDayRecords = false },
                onRecordClick = { recordId ->
                    showDayRecords = false
                    onRecordClick(recordId)
                },
                onAddRecord = {
                    showDayRecords = false
                    onAddRecordClick(pendingRecordsAction.id, pendingRecordsDay)
                }
            )
        }

    }

}


@Composable
fun HorizontalMatrixContent(
    state: MatrixState,
    actions: List<Action>,
    useTickers: Boolean,
    leftColumnWidth: Dp,
    dayCellSize: Dp,
    dayFormatter: SimpleDateFormat,
    onAddRecordClick: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
    onBinaryAction: (Long, Long) -> Unit,
    onOpenDayRecords: (Long, Long) -> Unit,
) {
    val horizontalScrollState = rememberScrollState()
    val verticalScrollState = rememberScrollState()

    Column(
        modifier = modifier
            .verticalScroll(verticalScrollState)
            .padding(horizontal = 8.dp)
    ) {
        // Заголовок дней
        Row(
            modifier = Modifier.horizontalScroll(horizontalScrollState)
        ) {
            Spacer(modifier = Modifier.width(leftColumnWidth))
            state.days.forEach { day ->
                Box(
                    modifier = Modifier
                        .size(dayCellSize)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dayFormatter.format(Date(day)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Строки действий
        actions.forEach { action ->
            Row(
                modifier = Modifier.horizontalScroll(horizontalScrollState)
            ) {
                Box(modifier = Modifier.width(leftColumnWidth).padding(end = 4.dp)) {
                    Text(
                        text = if (useTickers && action.ticker.isNotBlank()) action.ticker else action.name,
                        maxLines = 1,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                state.days.forEach { dayStart ->
                    val cell = state.cells[action.id to dayStart]
                    val hasRecords = cell != null && !cell.isEmpty
                    val points = cell?.totalPoints ?: 0.0

                    val color = when {
                        !hasRecords -> Color.LightGray
                        points < 0 -> Color(0xFFFF5252)
                        else -> Color(0xFF4CAF50)
                    }

                    Box(
                        modifier = Modifier
                            .size(dayCellSize)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                            .clickable {
                                // Шаг 6 (решение №26): по занятой ячейке открываем
                                // список всех записей дня, а не редактирование первой.
                                // Это закрывает B8: за день может быть несколько записей.
                                if (hasRecords) {
                                    onOpenDayRecords(action.id, dayStart)
                                    return@clickable
                                }
                                // Пустая ячейка: бинарные и вредные активности
                                // отмечаются прямо в матрице, остальные уходят
                                // на экран записи, где нужен объём (время, км).
                                if (action.type == ActionType.BINARY ||
                                    action.nature == ActionNature.HARMFUL
                                ) {
                                    onBinaryAction(action.id, dayStart)
                                } else {
                                    onAddRecordClick(action.id, dayStart)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        // Несколько записей за день: показываем их количество,
                        // иначе сумма в ячейке выглядит как одна странная запись.
                        if (cell != null && cell.hasMany) {
                            Text(
                                text = cell.records.size.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

// Бинарная запись (диалог).
//
// Для вредной активности «Да/Нет» не показываем: там есть только «Случилось»
// (решение №18), а для типа COUNT — поле «Сколько». Пустое поле = одно событие (1.0).
@Composable
fun BinaryRecordDialog(
    action: Action,
    dayStart: Long,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit,
    onStandardInput: () -> Unit
) {
    val isHarmful = action.nature == ActionNature.HARMFUL
    var happenedCount by remember(action.id) { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Заголовок
                Text(
                    text = action.name,
                    style = MaterialTheme.typography.titleLarge
                )
                // Текст
                Text(
                    text = stringResource(R.string.select_value_for_date, formatDate(dayStart)),
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (isHarmful) {
                    // Вредная привычка: «Случилось» (+ «Сколько» для COUNT).
                    if (action.type != ActionType.BINARY) {
                        OutlinedTextField(
                            value = happenedCount,
                            onValueChange = { newValue ->
                                // Только неотрицательные числа: «-2 сигареты» не бывает.
                                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                                    happenedCount = newValue
                                }
                            },
                            label = { Text(stringResource(R.string.how_many)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            // Пустое поле «Сколько» = одно событие; правило общее
                            // с экраном записи (HappenedValue).
                            val amount = HappenedValue.parse(happenedCount) ?: HappenedValue.ONE_EVENT
                            onConfirm(amount)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.happened), color = Color.White)
                    }
                } else {
                    // Первая строка: Да / Нет
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onConfirm(1.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.yes), color = Color.White)
                        }
                        Button(
                            onClick = { onConfirm(-1.0) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.no), color = Color.White)
                        }
                    }
                }

                // Вторая строка: Отмена (серая кнопка)
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.cancel))
                }
                // Третья строка: Стандартный ввод
                TextButton(
                    onClick = onStandardInput,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.standard_input))
                }
            }
        }
    }
}

private fun formatDate(timestamp: Long): String {
    val formatter = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
    return formatter.format(Date(timestamp))
}