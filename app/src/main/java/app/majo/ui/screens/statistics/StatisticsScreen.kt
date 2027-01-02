package app.majo.ui.screens.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.ui.common.SimpleTopAppBar
import app.majo.ui.screens.settings.SettingsViewModel
import app.majo.ui.theme.getColorByName
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    settingsViewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()
    val configuration = LocalConfiguration.current
    val isLight = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_NO

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(R.string.statistics_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { paddingValues ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(paddingValues)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Карточка общих очков
                StatsCard(
                    title = stringResource(R.string.total_points_all_time),
                    value = "%.1f".format(state.totalPointsAllTime),
                    //color = MaterialTheme.colorScheme.primary
                )
                // Карточка очков за месяц и неделю
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    StatsCard(
                        title = stringResource(R.string.total_points_this_month),
                        value = "%.1f".format(state.totalPointsThisMonth),
                        modifier = Modifier.weight(1f),
                        //color = MaterialTheme.colorScheme.primary
                    )
                    StatsCard(
                        title = stringResource(R.string.total_points_this_week),
                        value = "%.1f".format(state.totalPointsThisWeek),
                        modifier = Modifier.weight(1f),

                    )
                }
                // Карточка общего количества записей
                StatsCard(
                    title = stringResource(R.string.total_records),
                    value = state.totalRecords.toString(),

                )
                // График: столбики очков по дням месяца (шаг 9, решение №31)
                PointsByDayChart(
                    pointsByDay = state.pointsByDay,
                    daysInMonth = state.daysInMonth
                )
                // Топ действий
                if (state.topActions.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.top_actions),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            state.topActions.forEach { top ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = top.action.name,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "%.1f".format(top.totalPoints),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
                // Очки по категориям
                if (state.pointsByCategory.isNotEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.points_by_category),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            state.pointsByCategory.entries.sortedByDescending { it.value }.forEach { (category, points) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        // Название категории — имя строки из `categories`,
                                        // локализации больше нет (решение №33).
                                        text = category,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    Text(
                                        text = "%.1f".format(points),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Столбики очков по дням месяца (шаг 9, решение №31).
 *
 * Рисуется обычным Canvas без библиотек: 30–31 столбик, высота — пропорция
 * от максимального дня. Отрицательные дни (минус по природе) уходят вниз
 * от нулевой линии.
 */
@Composable
fun PointsByDayChart(
    pointsByDay: Map<Int, Double>,
    daysInMonth: Int
) {
    if (daysInMonth <= 0) return
    val barColor = MaterialTheme.colorScheme.primary
    val negativeColor = MaterialTheme.colorScheme.error
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.points_by_day),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val values = (1..daysInMonth).map { pointsByDay[it] ?: 0.0 }
                val maxPositive = values.maxOrNull()?.coerceAtLeast(0.0) ?: 0.0
                val maxNegative = values.minOrNull()?.coerceAtMost(0.0) ?: 0.0
                val totalRange = (maxPositive - maxNegative).takeIf { it > 0.0 } ?: 1.0

                // Нулевая линия: доля высоты, если есть и плюс, и минус.
                val zeroY = size.height * (maxPositive / totalRange).toFloat()

                val slot = size.width / daysInMonth
                val barWidth = slot * 0.6f
                val gap = slot - barWidth

                // Нулевая линия.
                drawLine(
                    color = gridColor,
                    start = androidx.compose.ui.geometry.Offset(0f, zeroY),
                    end = androidx.compose.ui.geometry.Offset(size.width, zeroY),
                    strokeWidth = 1f
                )

                values.forEachIndexed { index, value ->
                    val barHeight = (Math.abs(value) / totalRange * size.height).toFloat()
                    if (barHeight <= 0f) return@forEachIndexed
                    val left = index * slot + gap / 2
                    val top = if (value >= 0) zeroY - barHeight else zeroY
                    drawRect(
                        color = if (value >= 0) barColor else negativeColor,
                        topLeft = androidx.compose.ui.geometry.Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(barWidth, barHeight)
                    )
                }
            }
        }
    }
}

@Composable
fun StatsCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
        //elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = color
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}