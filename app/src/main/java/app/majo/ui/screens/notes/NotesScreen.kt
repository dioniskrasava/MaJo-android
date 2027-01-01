package app.majo.ui.screens.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.note.Note
import app.majo.domain.model.note.NoteList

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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onCreateNote: (listId: Long, isTask: Boolean) -> Unit,
    onOpenNote: (noteId: Long) -> Unit
) {
    val lists by viewModel.lists.collectAsState()
    val selectedListId by viewModel.selectedListId.collectAsState()
    val notes by viewModel.notes.collectAsState()

    // Состояние FAB-меню и диалогов управления списками (этап 3).
    var dialOpen by remember { mutableStateOf(false) }
    var showCreateList by remember { mutableStateOf(false) }
    var manageTarget by remember { mutableStateOf<NoteList?>(null) }
    var renameTarget by remember { mutableStateOf<NoteList?>(null) }
    var deleteStep1 by remember { mutableStateOf<NoteList?>(null) }
    var deleteStep2 by remember { mutableStateOf<NoteList?>(null) }
    var listInputText by remember { mutableStateOf("") }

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
                            onCreateNote(selectedListId, false)
                        }
                        NoteDialItem(
                            label = stringResource(R.string.notes_fab_task),
                            icon = Icons.Filled.CheckCircle
                        ) {
                            dialOpen = false
                            onCreateNote(selectedListId, true)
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
                    selectedTabIndex = lists.indexOfFirst { it.id == selectedListId }
                        .coerceAtLeast(0)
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
                                    // Долгое нажатие — управление списком;
                                    // системный «Входящий» не управляется.
                                    modifier = Modifier.pointerInput(list.id) {
                                        detectTapGestures(onLongPress = {
                                            if (!list.isSystem) manageTarget = list
                                        })
                                    }
                                )
                            }
                        )
                    }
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
                            onClick = { onOpenNote(note.id) }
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
}

/** Карточка заметки в одну строку (по ответу №5). */
@Composable
private fun NoteRow(note: Note, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = note.text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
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
