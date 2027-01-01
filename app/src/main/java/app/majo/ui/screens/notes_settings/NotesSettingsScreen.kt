package app.majo.ui.screens.notes_settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.ui.common.NumberInput
import app.majo.ui.common.SimpleTopAppBar

/**
 * Настройки подприложения «Заметки» (этап 7).
 *
 * Пока один параметр — максимальное число закреплённых заметок (ответ №8).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesSettingsScreen(
    viewModel: NotesSettingsViewModel,
    onNavigateBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    // Одноразовое событие «сохранено» → назад.
    if (state.isSaved) {
        onSaved()
        viewModel.onEvent(NotesSettingsEvent.SavedHandled)
    }

    Scaffold(
        topBar = {
            SimpleTopAppBar(
                title = stringResource(R.string.notes_settings_title),
                onNavigateBack = onNavigateBack
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            NumberInput(
                value = state.maxPinsText,
                onValueChange = { viewModel.onEvent(NotesSettingsEvent.TextChanged(it)) },
                label = stringResource(R.string.notes_settings_max_pins),
                keyboardType = KeyboardType.Number
            )

            if (state.error) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.notes_settings_pins_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { viewModel.onEvent(NotesSettingsEvent.SaveClick) },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }
}
