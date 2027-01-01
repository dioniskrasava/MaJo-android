package app.majo.ui.screens.note_edit

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.Action
import app.majo.domain.model.note.NoteList
import app.majo.ui.common.NumberInput
import app.majo.ui.common.SimpleTopAppBar
import app.majo.ui.screens.add_action.DropdownField
import app.majo.ui.util.localDateToUtcMillis
import app.majo.ui.util.utcDateToLocalStartOfDay
import java.text.DateFormat
import java.util.Date

/**
 * Экран создания/редактирования заметки или задачи (этап 3).
 *
 * Поля: текст (название), описание, список, срок, планируемое время (только
 * для задачи), привязка к активности. Сохранение — кнопкой внизу, как на
 * экране активности (ответ №13).
 *
 * @param noteId id заметки или null — режим создания.
 * @param defaultListId список, из которого открыли создание.
 * @param defaultIsTask тип при создании; при редактировании берётся из заметки.
 * @param parentId родительская задача для подзадачи; null — заметка верхнего уровня.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditScreen(
    viewModel: NoteEditViewModel,
    onNavigateBack: () -> Unit,
    noteId: Long?,
    defaultListId: Long,
    defaultIsTask: Boolean,
    parentId: Long?,
    onSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(noteId, defaultListId, defaultIsTask, parentId) {
        viewModel.load(noteId, defaultListId, defaultIsTask, parentId)
    }

    // Одноразовое событие «сохранено» → назад (как на экране активности).
    if (state.isSaved) {
        onSaved()
        viewModel.onEvent(NoteEditEvent.SavedHandled)
    }

    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormat = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(
                    when {
                        state.isEditMode && state.isTask -> R.string.task_edit_title
                        state.isEditMode -> R.string.note_edit_title
                        state.isTask -> R.string.task_add_title
                        else -> R.string.note_add_title
                    }
                ),
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            // Текст заметки / название задачи
            OutlinedTextField(
                value = state.text,
                onValueChange = { viewModel.onEvent(NoteEditEvent.TextChanged(it)) },
                label = {
                    Text(
                        stringResource(
                            if (state.isTask) R.string.name else R.string.notes_text_label
                        )
                    )
                },
                isError = state.textError,
                supportingText = if (state.textError) {
                    { Text(stringResource(R.string.note_text_required)) }
                } else {
                    null
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            // Описание — опциональный длинный текст (ответ №4)
            OutlinedTextField(
                value = state.description,
                onValueChange = { viewModel.onEvent(NoteEditEvent.DescriptionChanged(it)) },
                label = { Text(stringResource(R.string.note_description)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            // Список (пункты перекидываются между списками — ответ №5)
            DropdownField(
                label = stringResource(R.string.note_list),
                current = state.lists.find { it.id == state.listId },
                items = state.lists,
                getDisplayText = { list: NoteList? ->
                    when {
                        list == null -> ""
                        list.isSystem -> stringResource(R.string.notes_inbox)
                        else -> list.name
                    }
                },
                onSelect = { list -> list?.let { viewModel.onEvent(NoteEditEvent.ListChanged(it.id)) } }
            )

            Spacer(Modifier.height(12.dp))

            // Срок: и у задачи, и у заметки (ответ №4: «есть простая заметка со сроком»)
            OutlinedTextField(
                value = state.deadline?.let { dateFormat.format(Date(it)) }
                    ?: stringResource(R.string.note_no_deadline),
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.note_deadline)) },
                trailingIcon = {
                    Row {
                        if (state.deadline != null) {
                            IconButton(
                                onClick = { viewModel.onEvent(NoteEditEvent.DeadlineChanged(null)) }
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.note_deadline_clear)
                                )
                            }
                        }
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                Icons.Filled.DateRange,
                                contentDescription = stringResource(R.string.note_deadline)
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Планируемое время — только у задачи (для записи в трекере, этап 5)
            if (state.isTask) {
                Spacer(Modifier.height(12.dp))
                NumberInput(
                    value = state.plannedMinutes,
                    onValueChange = { viewModel.onEvent(NoteEditEvent.PlannedChanged(it)) },
                    label = stringResource(R.string.note_planned),
                    keyboardType = KeyboardType.Number
                )
            }

            Spacer(Modifier.height(12.dp))

            // Привязка к активности: у заметки — тег, у задачи — источник записи
            // в трекере (этап 5). Необязательно в обоих случаях.
            DropdownField(
                label = stringResource(R.string.note_activity),
                current = state.activities.find { it.id == state.activityId },
                items = listOf<Action?>(null) + state.activities,
                getDisplayText = { action ->
                    action?.name ?: stringResource(R.string.note_no_activity)
                },
                onSelect = { action ->
                    viewModel.onEvent(NoteEditEvent.ActivityChanged(action?.id))
                }
            )

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { viewModel.onEvent(NoteEditEvent.SaveClick) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }

    // Выбор срока: DatePicker отдаёт UTC-полночь, храним локальное начало дня.
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.deadline?.let { localDateToUtcMillis(it) }
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let {
                        viewModel.onEvent(
                            NoteEditEvent.DeadlineChanged(utcDateToLocalStartOfDay(it))
                        )
                    }
                    showDatePicker = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
