package app.majo.ui.screens.action_list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.ui.components.ActionCard
import app.majo.ui.components.NatureFilterRow
import app.majo.ui.components.emptyActivitiesText
import app.majo.ui.screens.settings.SettingsEvent
import app.majo.ui.screens.settings.SettingsViewModel


/**
 * Экран списка активностей.
 *
 * Сверху — общий фильтр природы (шаг 4): один на всё приложение, выбор хранится
 * в настройках. Фильтрует только список; данные не меняются, поэтому снять фильтр
 * достаточно, чтобы вернуть всё.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionListScreen(
    viewModel: ActionListViewModel,
    settingsViewModel: SettingsViewModel,
    onItemClick: (Long) -> Unit,
    onNavigateToAddActivity: () -> Unit // <-- NEW: Добавляем обработчик
) {
    val state by viewModel.state.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()

    val natureFilter = settingsState.natureFilter
    val visibleActions = remember(state.actions, natureFilter) {
        state.actions.filter { natureFilter.matches(it.nature) }
    }

    Scaffold(
        // NEW: Верхний бар с кнопкой "Добавить Активность"
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.activity_types)) },
                actions = {
                    // Кнопка: Создание новой активности (Добавить тип)
                    IconButton(onClick = onNavigateToAddActivity) {
                        Icon(
                            Icons.AutoMirrored.Filled.PlaylistAdd,
                            contentDescription = stringResource(R.string.add_activity)
                        )
                    }
                }
            )
        }
    ) { innerPadding -> // 2. Получаем отступы от TopAppBar и BottomAppBar

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NatureFilterRow(
                selected = natureFilter,
                onSelect = { settingsViewModel.onEvent(SettingsEvent.NatureFilterChanged(it)) }
            )

            if (visibleActions.isEmpty()) {
                // К7: при включённом фильтре объясняем, что активностей такого вида нет,
                // а не показываем пустой экран.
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
                // 3. Отображение списка
                LazyColumn(
                    // Применяем отступы, чтобы контент не перекрывался барами
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    // Перебираем список доменных моделей Action из текущего состояния
                    items(visibleActions) { action ->
                        ActionCard(
                            action = action,
                            useColors = settingsState.useActionColors,
                            cardAlpha = settingsState.cardAlpha,
                            onClick = { onItemClick(action.id) }
                        )
                    }
                }
            }
        }
    }
}
