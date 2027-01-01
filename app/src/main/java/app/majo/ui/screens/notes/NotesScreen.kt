package app.majo.ui.screens.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList
import app.majo.domain.repository.NoteRepository

/**
 * Экран «Заметки» — вкладка нижнего бара.
 *
 * Списки — вкладки сверху (долгое нажатие — переименовать/удалить),
 * ниже заметки выбранного списка. FAB раскрывается в три действия:
 * заметка, задача, новый список.
 *
 * @param onCreateNote Открыть форму создания: список и тип приходят из FAB.
 * @param onOpenNote Открыть форму редактирования по тапу на заметку.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onCreateNote: (listId: Long, isTask: Boolean) -> Unit,
    onOpenNote: (noteId: Long) -> Unit
) {
    val lists by viewModel.lists.collectAsState()
    val selectedListId by viewModel.selectedListId.collectAsState()
    val notes by viewModel.notes.collectAsState()
    val completionTask by viewModel.completionTask.collectAsState()

    // Состояние FAB-меню и диалогов управления списками (этап 3).
    var dialOpen by remember { mutableStateOf(false) }
    var showCreateList by remember { mutableStateOf(false) }
    var manageTarget by remember { mutableStateOf<NoteList?>(null) }
    var renameTarget by remember { mutableStateOf<NoteList?>(null) }
    var deleteStep1 by remember { mutableStateOf<NoteList?>(null) }
    var deleteStep2 by remember { mutableStateOf<NoteList?>(null) }
    var listInputText by remember { mutableStateOf("") }
    var noteMenuTarget by remember { mutableStateOf<Note?>(null) }
    var deleteNoteTarget by remember { mutableStateOf<Note?>(null) }

    // Цель для новой заметки: в разделе «Архив» создаём во «Входящем».
    val createInto = if (selectedListId == NotesViewModel.ARCHIVE_VIEW) {
        NoteRepository.INBOX_LIST_ID
    } else {
        selectedListId
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.notes_title)) })
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                // Раскрытые пункты: заметка / задача / новый список.
                AnimatedVisibility(visible = dialOpen) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        NoteDialItem(
                            label = stringResource(R.string.notes_fab_note),
                            icon = Icons.Filled.StickyNote2
                        ) {
                            dialOpen = false
                            viewModel.selectList(createInto)
                            onCreateNote(createInto, false)
                        }
                        NoteDialItem(
                            label = stringResource(R.string.notes_fab_task),
                            icon = Icons.Filled.CheckCircle
                        ) {
                            dialOpen = false
                            viewModel.selectList(createInto)
                            onCreateNote(createInto, true)
                        }
                        NoteDialItem(
                            label = stringResource(R.string.notes_fab_list),
                            icon = Icons.Filled.List
                        ) {
                            dialOpen = false
                            listInputText = ""
                            showCreateList = true
                        }
                    }
                }
                FloatingActionButton(
                    onClick = { dialOpen = !dialOpen },
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.size(62.dp)
                ) {
                    Icon(
                        imageVector = if (dialOpen) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = stringResource(R.string.create)
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Вкладки-списки; создание/переименование/удаление — по FAB
            // и долгому нажатию.
            if (lists.isNotEmpty()) {
                ScrollableTabRow(
                    selectedTabIndex = if (selectedListId == NotesViewModel.ARCHIVE_VIEW) {
                        lists.size
                    } else {
                        lists.indexOfFirst { it.id == selectedListId }.coerceAtLeast(0)
                    }
                ) {
                    lists.forEach { list ->
                        Tab(
                            selected = list.id == selectedListId,
                            onClick = { viewModel.selectList(list.id) },
                            text = {
                                Text(
                                    // Системный «Входящий» — строка из ресурсов,
                                    // чтобы не хранить язык в базе.
                                    text = if (list.isSystem) {
                                        stringResource(R.string.notes_inbox)
                                    } else {
                                        list.name
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    // Тап — выбор вкладки, долгое нажатие —
                                    // управление списком. combinedClickable
                                    // делит короткое/долгое нажатие штатно
                                    // (сырой detectTapGestures поглощал тапы
                                    // и вкладка «моргала»).
                                    modifier = Modifier.combinedClickable(
                                        onClick = { viewModel.selectList(list.id) },
                                        onLongClick = {
                                            if (!list.isSystem) manageTarget = list
                                        }
                                    )
                                )
                            }
                        )
                    }
                    // Раздел «Архив» — в конце ряда вкладок.
                    Tab(
                        selected = selectedListId == NotesViewModel.ARCHIVE_VIEW,
                        onClick = { viewModel.selectList(NotesViewModel.ARCHIVE_VIEW) },
                        text = { Text(stringResource(R.string.notes_archive)) }
                    )
                }
            }

            if (notes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.notes_empty))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        NoteRow(
                            note = note,
                            onClick = { onOpenNote(note.id) },
                            onLongClick = { noteMenuTarget = note },
                            onCheck = { viewModel.onTaskCheck(note) }
                        )
                    }
                }
            }
        }
    }

    // Новый список.
    if (showCreateList) {
        AlertDialog(
            onDismissRequest = { showCreateList = false },
            title = { Text(stringResource(R.string.list_create_title)) },
            text = {
                OutlinedTextField(
                    value = listInputText,
                    onValueChange = { listInputText = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createList(listInputText)
                    showCreateList = false
                }) { Text(stringResource(R.string.create)) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateList = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Управление списком по долгому нажатию на вкладку.
    manageTarget?.let { list ->
        AlertDialog(
            onDismissRequest = { manageTarget = null },
            title = {
                Text(if (list.isSystem) stringResource(R.string.notes_inbox) else list.name)
            },
            text = { Text(stringResource(R.string.list_notes_count, list.noteCount)) },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        listInputText = list.name
                        renameTarget = list
                        manageTarget = null
                    }) { Text(stringResource(R.string.list_rename)) }
                    TextButton(onClick = {
                        // Пустой список — одно подтверждение, непустой — два.
                        if (list.noteCount == 0) deleteStep2 = list else deleteStep1 = list
                        manageTarget = null
                    }) { Text(stringResource(R.string.delete)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { manageTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Переименование списка.
    renameTarget?.let { list ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.list_rename)) },
            text = {
                OutlinedTextField(
                    value = listInputText,
                    onValueChange = { listInputText = it },
                    label = { Text(stringResource(R.string.name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameList(list.id, listInputText)
                    renameTarget = null
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Шаг 1 двойного подтверждения: непустой список.
    deleteStep1?.let { list ->
        AlertDialog(
            onDismissRequest = { deleteStep1 = null },
            title = { Text(list.name) },
            text = { Text(stringResource(R.string.list_delete_nonempty, list.noteCount)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteStep2 = list
                    deleteStep1 = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteStep1 = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Шаг 2: точное подтверждение (и единственное для пустого списка).
    deleteStep2?.let { list ->
        AlertDialog(
            onDismissRequest = { deleteStep2 = null },
            title = { Text(stringResource(R.string.list_delete_double)) },
            text = { Text(list.name) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteList(list.id)
                    deleteStep2 = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteStep2 = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Меню заметки по долгому нажатию: архив/возврат + удаление.
    noteMenuTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { noteMenuTarget = null },
            title = {
                Text(note.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        if (note.isArchived) {
                            viewModel.unarchiveNote(note.id)
                        } else {
                            viewModel.archiveNote(note.id)
                        }
                        noteMenuTarget = null
                    }) {
                        Text(
                            stringResource(
                                if (note.isArchived) R.string.notes_unarchive
                                else R.string.notes_archive_action
                            )
                        )
                    }
                    TextButton(onClick = {
                        deleteNoteTarget = note
                        noteMenuTarget = null
                    }) { Text(stringResource(R.string.delete)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { noteMenuTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Удаление заметки — через подтверждение, без корзины (ответ №14).
    deleteNoteTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { deleteNoteTarget = null },
            title = { Text(stringResource(R.string.notes_delete_title)) },
            text = { Text(note.text, maxLines = 3, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteNote(note.id)
                    deleteNoteTarget = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteNoteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Подтверждение выполнения задачи (этап 5): минуты → запись в трекере
    // или факт в заметке, если задача не привязана к активности.
    completionTask?.let { task ->
        var minutesText by remember(task.id) {
            mutableStateOf(task.plannedMinutes?.toString() ?: "")
        }
        AlertDialog(
            onDismissRequest = { viewModel.cancelCompletion() },
            title = { Text(stringResource(R.string.task_complete_title)) },
            text = {
                Column {
                    Text(
                        text = task.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { input ->
                            minutesText = input.filter { it.isDigit() }
                        },
                        label = { Text(stringResource(R.string.task_complete_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmCompletion(minutesText) }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelCompletion() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

/** Карточка заметки: тап — редактирование, долгое нажатие — меню, у задачи — галочка. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun NoteRow(
    note: Note,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCheck: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Галочка есть только у задач. Снятие галочки пока не поддержано:
            // непонятно, что делать с уже созданной записью трекера (открытый вопрос).
            if (note.isTask) {
                Checkbox(
                    checked = note.isDone,
                    onCheckedChange = { checked -> if (checked) onCheck() }
                )
            }
            Text(
                text = note.text,
                modifier = Modifier
                    .weight(1f)
                    .padding(
                        start = if (note.isTask) 4.dp else 8.dp,
                        end = 8.dp,
                        top = 8.dp,
                        bottom = 8.dp
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (note.isDone) {
                    TextDecoration.LineThrough
                } else {
                    TextDecoration.None
                }
            )
        }
    }
}

/** Пункт раскрытого FAB: подпись + маленькая круглая кнопка. */
@Composable
private fun NoteDialItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Spacer(Modifier.width(8.dp))
        FloatingActionButton(
            onClick = onClick,
            containerColor = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
