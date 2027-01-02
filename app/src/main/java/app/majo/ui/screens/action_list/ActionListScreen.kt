package app.majo.ui.screens.action_list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.ActionListTab
import app.majo.domain.model.action.NatureFilter
import app.majo.ui.components.NatureFilterRow
import app.majo.ui.components.emptyActivitiesText
import app.majo.ui.screens.settings.SettingsEvent
import app.majo.ui.screens.settings.SettingsViewModel


/**
 * Экран списка активностей.
 *
 * Сверху — общий фильтр природы (шаг 4): один на всё приложение, выбор хранится
 * в настройках. Ниже — переключатель «Активные / Архив» (шаг 5): архивные
 * активности скрыты из матрицы и обычного выбора записи, но не исчезли из истории,
 * поэтому в список их надо вернуть отдельной вкладкой.
 *
 * Оба переключателя только меняют **видимое**; сами данные не трогаются,
 * поэтому снять фильтр или вернуться на «Активные» достаточно, чтобы увидеть всё.
 *
 * Порядок карточек — ручной (шаг 7): долгое нажатие или жест за ручку справа
 * переставляют активности, и этот же порядок задаёт строки матрицы и выпадающий
 * список записи. Перетаскивание включено только на вкладке «Активные» без фильтра:
 * на отфильтрованном списке новый порядок пришлось бы вливать в невидимые
 * элементы, и пользователь не увидел бы, что именно он поменял.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionListScreen(
    viewModel: ActionListViewModel,
    settingsViewModel: SettingsViewModel,
    onItemClick: (Long) -> Unit,
    onNavigateToAddActivity: () -> Unit, // <-- NEW: Добавляем обработчик
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val settingsState by settingsViewModel.state.collectAsState()

    // Вкладка архива — состояние экрана, а не настройка: это разовый взгляд,
    // его не нужно помнить между запусками (в отличие от фильтра природы).
    var tab by rememberSaveable { mutableStateOf(ActionListTab.ACTIVE) }

    val natureFilter = settingsState.natureFilter
    val visibleActions = remember(state.actions, natureFilter, tab) {
        state.actions
            .filter { tab.matches(it) }
            .filter { natureFilter.matches(it.nature) }
    }
    // Переставлять можно только когда видно всё: иначе «порядок» задавали бы
    // промежутки между скрытыми карточками (см. комментарий к экрану).
    val reorderEnabled = tab == ActionListTab.ACTIVE && natureFilter == NatureFilter.ALL

    Scaffold(
        // NEW: Верхний бар с кнопкой "Добавить Активность"
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.activity_types)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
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

            // Активные / Архив. Подписи короткие, поэтому хватает двух чипов.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                FilterChip(
                    selected = tab == ActionListTab.ACTIVE,
                    onClick = { tab = ActionListTab.ACTIVE },
                    label = { Text(stringResource(R.string.archive_tab_active)) }
                )
                Spacer(Modifier.size(8.dp))
                FilterChip(
                    selected = tab == ActionListTab.ARCHIVED,
                    onClick = { tab = ActionListTab.ARCHIVED },
                    label = { Text(stringResource(R.string.archive_tab_archived)) }
                )
            }

            if (visibleActions.isEmpty()) {
                // К7: при включённом фильтре объясняем, что активностей такого вида нет,
                // а не показываем пустой экран. Пустой архив — отдельным текстом.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (tab == ActionListTab.ARCHIVED && natureFilter == NatureFilter.ALL) {
                            stringResource(R.string.empty_archived_activities)
                        } else {
                            natureFilter.emptyActivitiesText()
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // 3. Отображение списка
                val fullOrder = remember(state.actions) { state.actions.map { it.id } }
                ActivityReorderList(
                    actions = visibleActions,
                    fullOrder = fullOrder,
                    useColors = settingsState.useActionColors,
                    cardAlpha = settingsState.cardAlpha,
                    onClick = onItemClick,
                    onMove = viewModel::onOrderChange,
                    categories = state.categories,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    reorderEnabled = reorderEnabled
                )
            }
        }
    }
}
