package app.majo.ui.screens.add_action

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.majo.domain.model.action.ActionNature
import app.majo.domain.model.action.ActionType
import app.majo.domain.model.action.UnitType
import app.majo.ui.common.SimpleTopAppBar
import app.majo.R
import app.majo.ui.components.ActionIcons
import app.majo.ui.theme.getColorByName
import app.majo.ui.util.toLocalizedString
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ColorScheme
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Стандартная высота в dp для вертикального отступа между элементами формы.
 */
const val HEIGHT_SPACER = 12 // высота между элементами

/**
 * Экран создания и редактирования активности.
 *
 * Этот Composable является "тупым" (dumb) экраном: он не содержит логики,
 * а только отображает данные из [AddActionViewModel.state] и
 * отправляет намерения пользователя ([AddActionEvent]) обратно в ViewModel.
 *
 * @param viewModel Экземпляр ViewModel, управляющий логикой формы.
 * @param actionId ID активности для режима редактирования. Если null — режим создания.
 * @param onSaved Колбэк, вызываемый после успешного сохранения или удаления активности,
 * используется для навигации назад или закрытия экрана.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddActivityScreen(
    viewModel: AddActionViewModel,
    onNavigateBack: () -> Unit,
    actionId: Long? = null,
    onSaved: () -> Unit
) {
    // 1. Потребление состояния
    val state by viewModel.state.collectAsState()

    // 2. Эффект для загрузки данных
    // Выполняется только один раз при первом actionId.
    LaunchedEffect(actionId) {
        if (actionId != null) {
            viewModel.loadAction(actionId)
        }
    }

    // 3. Обработка одноразового события (Навигация)
    // Если ViewModel сигнализирует об успешном сохранении, вызываем внешний колбэк
    if (state.isSaved) {
        onSaved()
        // Обязательно сообщаем ViewModel, что событие обработано, чтобы оно не сработало повторно.
        viewModel.onEvent(AddActionEvent.OnSavedHandled)
    }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = if (state.isEditMode) stringResource(R.string.edit_activity_title) else stringResource(R.string.add_activity_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->

        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .padding(padding)
                // Обеспечивает прокрутку формы, если экран слишком мал
                .verticalScroll(scrollState)
                .padding(16.dp)
                .fillMaxWidth()
        ) {

            // Поле ввода Названия
            OutlinedTextField(
                value = state.name,
                onValueChange = { viewModel.onEvent(AddActionEvent.OnNameChange(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.name)) }
            )

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Тип активности
            DropdownField(
                label = stringResource(R.string.activity_type),
                current = state.type,
                items = ActionType.values().toList(),
                getDisplayText = { it.toLocalizedString() },
                onSelect = { viewModel.onEvent(AddActionEvent.OnTypeChange(it)) }
            )


            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Единица измерения
            DropdownField(
                label = stringResource(R.string.unit),
                current = state.unit,
                items = state.availableUnits,
                getDisplayText = { it.toLocalizedString() },
                onSelect = { viewModel.onEvent(AddActionEvent.OnUnitChange(it)) }
            )

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Поле ввода Очков за единицу
            OutlinedTextField(
                value = state.pointsPerUnit,
                onValueChange = { viewModel.onEvent(AddActionEvent.OnPointsChange(it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.points_per_unit_label)) }
            )

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Категория: имена из таблицы `categories`, без локализации —
            // это данные пользователя, а не строка ресурса (решение №33).
            DropdownField(
                label = stringResource(R.string.category),
                current = state.category,
                items = state.categories,
                getDisplayText = { it },
                onSelect = { viewModel.onEvent(AddActionEvent.OnCategoryChange(it)) }
            )

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Природа активности: полезная / нейтральная / вредная.
            // У вредной очки автоматически уходят в минус, а на экране записи
            // вместо «Да/Нет» появляется кнопка «Случилось».
            DropdownField(
                label = stringResource(R.string.nature),
                current = state.nature,
                items = ActionNature.values().toList(),
                getDisplayText = { it.toLocalizedString() },
                onSelect = { viewModel.onEvent(AddActionEvent.OnNatureChange(it)) }
            )

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Метка «ежедневная» (шаг 8): активность попадает в блок «Обязательное на сегодня».
            //
            // Для вредной природы не предлагается вовсе: «обязательное» значит
            // «должен сделать», а вредную привычку выполнять не надо. Настройка
            // живёт здесь, а не в отдельном разделе, потому что смысл у неё тот же —
            // «как часто и насколько серьёзно».
            if (state.isDailyOffered) {
                DailySettingsSection(
                    state = state,
                    onDailyChange = { viewModel.onEvent(AddActionEvent.OnDailyChange(it)) },
                    onDailyMinValueChange = { viewModel.onEvent(AddActionEvent.OnDailyMinValueChange(it)) }
                )
            } else {
                Text(
                    text = stringResource(R.string.daily_not_for_harmful),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Выбор цвета
            Text(stringResource(R.string.select_color), style = MaterialTheme.typography.titleSmall)
            ColorPicker(
                colors = state.availableColors,
                selectedColor = state.color,
                onColorSelected = { viewModel.onEvent(AddActionEvent.OnColorChange(it)) }
            )
            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Выбор иконки: показывается вместо иконки по типу активности.
            // Пустой выбор не предлагается — по нему показалась бы иконка по типу,
            // что для нового пользователя выглядело бы как «клик не сработал».
            Text(stringResource(R.string.select_icon), style = MaterialTheme.typography.titleSmall)
            IconPicker(
                icons = ActionIcons.available,
                selectedIcon = state.icon,
                onIconSelected = { viewModel.onEvent(AddActionEvent.OnIconChange(it)) }
            )
            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            Spacer(Modifier.height(HEIGHT_SPACER.dp))

            // Кнопка сохранения
            Button(
                onClick = { viewModel.onEvent(AddActionEvent.OnSaveClick) },
                enabled = !state.isSaving, // Отключаем кнопку во время сохранения
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(	stringResource(R.string.save))
            }

            // Отображение ошибки
            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Кнопки управления жизнью активности (только в режиме редактирования).
            //
            // «Удалить» есть всегда: ViewModel сам решит, можно ли. Если у активности
            // есть записи, вместо удаления откроется диалог «отправить в архив?» —
            // история дороже удобства (решение №7), и об этом нужно сказать честно.
            if (state.isEditMode) {
                Spacer(Modifier.height(HEIGHT_SPACER.dp))

                // Архивная активность первой показывает «Вернуть»: вернуть проще,
                // чем удалять, и именно это чаще всего нужно.
                if (state.isArchived) {
                    Text(
                        text = stringResource(R.string.archive_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.onEvent(AddActionEvent.OnUnarchiveClick) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.unarchive))
                    }
                    Spacer(Modifier.height(HEIGHT_SPACER.dp))
                }

                Button(
                    onClick = { viewModel.onEvent(AddActionEvent.OnDeleteClick) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.delete))
                }

                // Живой активности с записями удаление недоступно, но архив — да.
                if (!state.isArchived) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { viewModel.onEvent(AddActionEvent.OnArchiveClick) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.archive))
                    }
                }
            }


        }
    }

    // Диалог «удалить нельзя»: пользователь нажал «Удалить» у активности с записями.
    // Вместо молчаливого отказа предлагаем единственный безопасный путь — архив.
    if (state.pendingDeleteBlocked) {
        AlertDialog(
            onDismissRequest = { viewModel.onEvent(AddActionEvent.OnDeleteBlockedDismissed) },
            title = { Text(stringResource(R.string.delete_blocked_title)) },
            text = { Text(stringResource(R.string.delete_blocked_message, state.recordsCount)) },
            // Для уже архивной активности предлагать архив бессмысленно:
            // остаётся только объяснить, почему удалить нельзя.
            confirmButton = {
                if (!state.isArchived) {
                    TextButton(onClick = { viewModel.onEvent(AddActionEvent.OnArchiveClick) }) {
                        Text(stringResource(R.string.archive))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onEvent(AddActionEvent.OnDeleteBlockedDismissed) }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/**
 * Поля ежедневной активности: метка «ежедневная» и минимум для «выполнено» (шаг 8).
 *
 * Минимум показывается только при включённой метке и не для `BINARY`: у «Да/Нет»
 * величина не сравнивается с порогом — «Да» уже означает «выполнено» (решение №35).
 * Поле минимума — обычная строка, как очки: пустое значит «порога нет».
 *
 * @param state Текущее состояние формы (читается только нужные поля).
 * @param onDailyChange Переключение метки.
 * @param onDailyMinValueChange Изменение текста минимума.
 */
@Composable
fun DailySettingsSection(
    state: AddActionState,
    onDailyChange: (Boolean) -> Unit,
    onDailyMinValueChange: (String) -> Unit
) {
    // Вся строка кликабельна, а не только чекбокс: попасть пальцем в квадратик
    // на телефоне неудобно, а настройка бинарная.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onDailyChange(!state.isDaily) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = state.isDaily,
            onCheckedChange = { onDailyChange(it) }
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.is_daily),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.is_daily_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (state.isDaily) {
        // У «Да/Нет» минимум не нужен, поэтому поле не показываем и не объясняем
        // лишний раз: отсутствие поля здесь ожидаемо.
        if (state.type != ActionType.BINARY) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.dailyMinValue,
                onValueChange = onDailyMinValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.daily_min_value)) },
                supportingText = {
                    Text(stringResource(R.string.daily_min_value_hint, state.unit.toLocalizedString()))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
        } else {
            Text(
                text = stringResource(R.string.daily_binary_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Переиспользуемый Composable-компонент для выбора одного значения из списка
 * через выпадающее меню (Dropdown).
 *
 * Использует [ExposedDropdownMenuBox], что обеспечивает интеграцию с полем [OutlinedTextField].
 *
 * @param label Текстовая метка (Label) для поля.
 * @param current Текущее выбранное значение (строка).
 * @param items Список всех возможных строковых значений для выбора.
 * @param onSelect Колбэк, вызываемый при выборе нового элемента.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DropdownField(
    label: String,
    current: T,
    items: List<T>,
    getDisplayText: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = getDisplayText(current),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(getDisplayText(item)) },
                    onClick = {
                        expanded = false
                        onSelect(item)
                    }
                )
            }
        }
    }
}

// КАСТОМНЫЙ ВЫБОР ЦВЕТА
@Composable
fun ColorPicker(
    colors: List<String>,
    selectedColor: String,
    onColorSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val configuration = LocalConfiguration.current
    val isLight = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_NO // нужно получить текущую тему

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(colors) { colorName ->
            val color = getColorByName(colorName, isLight)
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { onColorSelected(colorName) },
                color = color,
                border = BorderStroke(
                    width = if (colorName == selectedColor) 3.dp else 1.dp,
                    color = if (colorName == selectedColor) MaterialTheme.colorScheme.primary else Color.Transparent
                )
            ) {}
        }
    }
}

// ВЫБОР ИКОНКИ
/**
 * Сетка иконок для активности.
 *
 * Сетка (а не прокручиваемый ряд, как у цвета): иконок ~22 и они без подписей —
 * так все видны сразу. Выбранная обведена рамкой, как в [ColorPicker].
 *
 * @param icons Имена иконок из каталога [ActionIcons.available].
 * @param selectedIcon Текущее выбранное имя ("" — ничего не выбрано).
 * @param onIconSelected Колбэк при выборе иконки.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconPicker(
    icons: List<String>,
    selectedIcon: String,
    onIconSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icons.forEach { iconName ->
            val vector = ActionIcons[iconName] ?: return@forEach
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { onIconSelected(iconName) },
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (iconName == selectedIcon) 3.dp else 1.dp,
                    color = if (iconName == selectedIcon) MaterialTheme.colorScheme.primary else Color.Transparent
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = vector,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}