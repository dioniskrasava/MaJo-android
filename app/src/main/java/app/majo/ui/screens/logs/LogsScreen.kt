package app.majo.ui.screens.logs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.Action
import app.majo.domain.model.action.isArchivedMarkerNeeded
import app.majo.domain.model.record.ActionRecord
import app.majo.ui.common.SimpleTopAppBar
import app.majo.ui.components.NatureFilterRow
import app.majo.ui.components.emptyRecordsText
import app.majo.ui.components.getActionIcon
import app.majo.ui.screens.settings.SettingsEvent
import app.majo.ui.screens.settings.SettingsViewModel
import app.majo.ui.theme.getColorByName
import app.majo.ui.util.toLocalizedString
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.material3.MaterialTheme
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(
    viewModel: LogsViewModel,
    settingsViewModel: SettingsViewModel,
    onRecordClick: (Long) -> Unit,
    onNavigateBack: () -> Unit
) {
    val flatLogList by viewModel.flatLogList.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()
    val natureFilter = settingsState.natureFilter

    // Фильтруем записи и заново собираем заголовки дней: иначе после «Вредное»
    // на экране остались бы даты без единой записи — выглядит как потеря данных.
    val visibleLogList = remember(flatLogList, natureFilter) {
        filterLogList(flatLogList, natureFilter)
    }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(R.string.logs_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            NatureFilterRow(
                selected = natureFilter,
                onSelect = { settingsViewModel.onEvent(SettingsEvent.NatureFilterChanged(it)) }
            )

            if (visibleLogList.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(natureFilter.emptyRecordsText())
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    items(visibleLogList) { item ->
                        when (item) {
                            is LogListItem.Header -> {
                                Text(
                                    text = item.dateText,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                            is LogListItem.Item -> {
                                LogsItem(
                                    record = item.record,
                                    action = item.action,
                                    useColors = settingsState.useActionColors,
                                    cardAlpha = settingsState.cardAlpha,
                                    onClick = { onRecordClick(item.record.id) }
                                    // dateFormatter убираем — он не используется в LogsItem
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LogsItem(
    record: ActionRecord,
    action: Action?,
    useColors: Boolean,
    cardAlpha: Float,
    onClick: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLight = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_NO
    val iconColor = if (useColors && action != null) {
        //getColorByName(action.color, isLight)
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }

    val backgroundColor = if (useColors && action != null) {
        getColorByName(action.color, isLight).copy(alpha = cardAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onClick() },
        colors = CardDefaults.cardColors(
            containerColor = backgroundColor
        )
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (action != null) getActionIcon(action.type) else Icons.Default.Delete,
                contentDescription = null,
                tint = if (action != null) iconColor else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = action?.name ?: stringResource(R.string.deleted_activity),
                        style = MaterialTheme.typography.titleMedium
                    )
                    // Архивная активность видна в логах с пометкой: её история
                    // не исчезает, но пользователь должен понимать, почему её
                    // больше нет в матрице и выборе записи.
                    if (action != null && action.isArchivedMarkerNeeded()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.archived_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
                Text(
                    text = timeFormatter.format(Date(record.timestamp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${String.format("%.1f", record.totalPoints)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (action != null) {
                    Text(
                        text = "${record.value} ${action.unit.toLocalizedString().lowercase()}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}