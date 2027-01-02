package app.majo.ui.screens.categories

import android.content.res.Configuration
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.ActionColors
import app.majo.ui.common.SimpleTopAppBar
import app.majo.ui.screens.add_action.ColorPicker
import app.majo.ui.theme.getColorByName

/**
 * Экран управления категориями (решение №33, шаг 10).
 *
 * Список: цветной кружок, название, карандаш (переименовать/покрасить) и корзина
 * (удалить). Удаление непустой категории запрещено решением №36 — репозиторий
 * возвращает `false`, и здесь показывается диалог с объяснением.
 *
 * @param viewModel ViewModel экрана.
 * @param onNavigateBack Назад к предыдущему экрану.
 */
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val configuration = LocalConfiguration.current
    val isLight = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_NO

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(R.string.categories_title),
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(onClick = { viewModel.onAddClick() }) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.add_category)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (state.categories.isEmpty()) {
            Text(
                text = stringResource(R.string.categories_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(16.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(state.categories, key = { it.id }) { category ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .background(getColorByName(category.color, isLight), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.onEditClick(category) }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = stringResource(R.string.edit_category)
                            )
                        }
                        IconButton(onClick = { viewModel.onDeleteClick(category) }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    // Диалог добавления/редактирования.
    if (state.showEditor) {
        AlertDialog(
            onDismissRequest = { viewModel.onEditorDismiss() },
            title = {
                Text(
                    stringResource(
                        if (state.editingId == null) R.string.add_category
                        else R.string.edit_category
                    )
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = state.nameField,
                        onValueChange = { viewModel.onNameChange(it) },
                        label = { Text(stringResource(R.string.name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.select_color),
                        style = MaterialTheme.typography.titleSmall
                    )
                    ColorPicker(
                        colors = ActionColors.availableColors,
                        selectedColor = state.colorField,
                        onColorSelected = { viewModel.onColorChange(it) }
                    )
                    state.error?.let { message ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.onSaveClick() }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onEditorDismiss() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // «Удалить нельзя»: у категории есть активности (решение №36).
    if (state.deleteBlocked) {
        AlertDialog(
            onDismissRequest = { viewModel.onDeleteBlockedDismiss() },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.category_in_use)) },
            confirmButton = {
                TextButton(onClick = { viewModel.onDeleteBlockedDismiss() }) {
                    Text(stringResource(R.string.ok))
                }
            }
        )
    }
}
