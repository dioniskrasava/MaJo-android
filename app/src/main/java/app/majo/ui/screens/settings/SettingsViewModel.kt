package app.majo.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.majo.data.local.datastore.SettingsDataStore
import app.majo.domain.model.action.NatureFilter
import app.majo.domain.repository.ActionPeriodRepository
import app.majo.domain.repository.ActionRepository
import app.majo.domain.repository.ImportRepository
import app.majo.domain.repository.NoteRepository
import app.majo.domain.repository.RecordRepository
import app.majo.domain.service.ExportService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Определяет все возможные **события (Intents)**, которые могут быть отправлены
 * от пользовательского интерфейса (View/Composable) к [SettingsViewModel].
 *
 * Это часть однонаправленного потока данных (UDF), где UI отправляет "команды",
 * а ViewModel реагирует, обновляя состояние.
 */
sealed class SettingsEvent {

    data class LanguageChanged(val languageCode: String) : SettingsEvent()

    data class DarkModeToggled(val isChecked: Boolean) : SettingsEvent()

    data class AccentColorChanged(val newColor: String) : SettingsEvent()

    data class UseActionColorsToggled(val use: Boolean) : SettingsEvent()

    data class ToggleUseTickersInMatrix(val use: Boolean) : SettingsEvent()

    data class MatrixCellSizeChanged(val size: Int) : SettingsEvent()

    data class MatrixPeriodTypeChanged(val type: MatrixPeriodType) : SettingsEvent()

    /**
     * Пользователь переключил общий фильтр природы.
     * Один фильтр на всё приложение (решение №23), поэтому событие одно,
     * а сегмент показывают несколько экранов.
     */
    data class NatureFilterChanged(val filter: NatureFilter) : SettingsEvent()
}

/** Результат импорта: успех — с путём к автобэкапу, либо текст ошибки. */
sealed class ImportResult {
    data class Success(val backupPath: String) : ImportResult()
    data class Error(val message: String) : ImportResult()
}


/**
 * ViewModel для управления пользовательскими настройками приложения.
 *
 * Основная задача — хранить и управлять глобальным состоянием настроек,
 * обрабатывая пользовательские события ([SettingsEvent]) и, в будущем,
 * взаимодействуя с репозиторием ([UserSettingsRepository]) для персистентного хранения.
 */
class SettingsViewModel(
    private val dataStore: SettingsDataStore,
    private val actionRepository: ActionRepository,
    private val recordRepository: RecordRepository,
    private val actionPeriodRepository: ActionPeriodRepository,
    private val noteRepository: NoteRepository,
    private val importRepository: ImportRepository
) : ViewModel() {

    // Внутренний, изменяемый источник состояния (MutableStateFlow)
    private val _state = MutableStateFlow(SettingsState())

    /**
     * Публичное, неизменяемое состояние экрана.
     * UI (Composable) подписывается на него, чтобы получать обновления.
     */
    val state: StateFlow<SettingsState> = _state


    init {
        // Запускаем сбор Flow из DataStore
        viewModelScope.launch {
            dataStore.settingsFlow.collect { storedSettings ->
                // Обновляем StateFlow нашей ViewModel новыми/сохраненными значениями
                _state.update { storedSettings }
            }
        }
    }


    /**
     * Обработка пользовательских действий, поступающих от UI.
     *
     * @param event Конкретное событие [SettingsEvent], инициированное пользователем.
     */
    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.LanguageChanged -> {
                viewModelScope.launch {
                    dataStore.setLanguageCode(event.languageCode)
                }
            }
            is SettingsEvent.DarkModeToggled -> {
                viewModelScope.launch {
                    // 1. Записываем в DataStore
                    dataStore.setDarkMode(event.isChecked)
                }
            }
            is SettingsEvent.AccentColorChanged -> {
                viewModelScope.launch {
                    // 1. Записываем в DataStore
                    dataStore.setAccentColor(event.newColor)
                }
            }
            is SettingsEvent.UseActionColorsToggled -> {
                viewModelScope.launch {
                    dataStore.setUseActionColors(event.use)
                }
            }
            is SettingsEvent.ToggleUseTickersInMatrix -> {
                // Если включаем опцию и авто-заполнение ещё не выполнялось
                if (event.use) {
                    viewModelScope.launch {
                        val alreadyDone = dataStore.getAutoFilledTickersDone()
                        if (!alreadyDone) {
                            autoFillTickers()
                            dataStore.setAutoFilledTickersDone(true)
                        }
                    }
                }
                // Сохраняем настройку
                viewModelScope.launch {
                    dataStore.setUseTickersInMatrix(event.use)
                }
            }



            is SettingsEvent.MatrixCellSizeChanged -> {
                viewModelScope.launch { dataStore.setMatrixCellSize(event.size) }
            }
            is SettingsEvent.MatrixPeriodTypeChanged -> {
                viewModelScope.launch { dataStore.setMatrixPeriodType(event.type) }
            }

            is SettingsEvent.NatureFilterChanged -> {
                // Один фильтр на всё приложение: запоминаем, экраны читают его из state.
                viewModelScope.launch { dataStore.setNatureFilter(event.filter) }
            }



        }
    }

    /**
     * Простая функция-помощник для перевода отображаемого имени языка в его код.
     * @param languageName Имя языка (например, "Русский").
     * @return Код языка (например, "ru").
     */
    private fun mapLanguageToCode(languageName: String): String {
        return when (languageName) {
            "Русский" -> "ru"
            "English" -> "en"
            else -> "ru"
        }
    }


    fun setCardAlpha(alpha: Float) {
        viewModelScope.launch {
            dataStore.setCardAlpha(alpha)
        }
    }

    fun exportData(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val actions = actionRepository.getAllActionsSync()
            val records = recordRepository.getAllRecordsSync()
            val periods = actionPeriodRepository.getAllSync()
            val noteLists = noteRepository.getAllListsSync()
            val notes = noteRepository.getAllNotesSync()
            val json = withContext(Dispatchers.IO) {
                ExportService.exportToJson(actions, records, periods, noteLists, notes)
            }
            withContext(Dispatchers.Main) {
                onResult(json)
            }
        }
    }

    /**
     * Импорт JSON по политике «замена всего» (решение №27).
     *
     * Порядок: сначала разбираем файл (ошибка — данные не тронуты), потом
     * автобэкап текущих данных в [backupDir], потом замена одной транзакцией.
     * Путь к бэкапу возвращается в [ImportResult.Success] — его показывают автору.
     */
    fun importData(json: String, backupDir: File, onResult: (ImportResult) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val data = ExportService.importFromJson(json)

                    val current = ExportService.exportToJson(
                        actionRepository.getAllActionsSync(),
                        recordRepository.getAllRecordsSync(),
                        actionPeriodRepository.getAllSync(),
                        noteRepository.getAllListsSync(),
                        noteRepository.getAllNotesSync()
                    )
                    backupDir.mkdirs()
                    val backupFile = File(backupDir, "majo_backup_${System.currentTimeMillis()}.json")
                    backupFile.writeText(current)

                    importRepository.replaceAll(data)
                    ImportResult.Success(backupFile.absolutePath)
                } catch (e: Exception) {
                    ImportResult.Error(e.message ?: e.javaClass.simpleName)
                }
            }
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }


    private suspend fun autoFillTickers() {
        val actions = actionRepository.getAllActionsSync()
        actions.forEach { action ->
            if (action.ticker.isBlank()) {
                val ticker = action.name.take(3).uppercase()
                if (ticker.isNotBlank()) {
                    val updated = action.copy(ticker = ticker)
                    actionRepository.update(updated)
                }
            }
        }
    }
}
