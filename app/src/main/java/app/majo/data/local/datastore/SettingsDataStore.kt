package app.majo.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.majo.domain.model.action.NatureFilter
import app.majo.ui.screens.settings.MatrixPeriodType
import app.majo.ui.screens.settings.SettingsState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

// 1. Создаем DataStore. Используем делегат by preferencesDataStore.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "majo_settings")

// 2. Определяем ключи для наших настроек.
object PreferencesKeys {
    val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
    val LANGUAGE_CODE = stringPreferencesKey("language_code")
    val ACCENT_COLOR = stringPreferencesKey("accent_color")
    val USE_ACTION_COLORS = booleanPreferencesKey("use_action_colors")
    val CARD_ALPHA = floatPreferencesKey("card_alpha")
    val USE_TICKERS_IN_MATRIX = booleanPreferencesKey("use_tickers_in_matrix")
    val MATRIX_CELL_SIZE = intPreferencesKey("matrix_cell_size")
    val MATRIX_PERIOD_TYPE = stringPreferencesKey("matrix_period_type")
    val AUTO_FILLED_TICKERS_DONE = booleanPreferencesKey("auto_filled_tickers_done")

    /**
     * Общий фильтр списков по природе активности (шаг 4).
     * Хранится строкой — имя значения [NatureFilter], чтобы новые значения
     * можно было добавить без миграции настроек.
     */
    val NATURE_FILTER = stringPreferencesKey("nature_filter")

    /** Максимум закреплённых заметок на экране «Заметки» (настройка подприложения). */
    val NOTES_MAX_PINS = intPreferencesKey("notes_max_pins")
}

class SettingsDataStore(private val context: Context) {

    // 3. Чтение настроек: возвращаем Flow<SettingsState>
    val settingsFlow = context.dataStore.data
        .map { preferences ->
            SettingsState(
                isDarkMode = preferences[PreferencesKeys.IS_DARK_MODE] ?: false,
                currentLanguageCode = preferences[PreferencesKeys.LANGUAGE_CODE] ?: "ru",
                currentAccentColor = preferences[PreferencesKeys.ACCENT_COLOR] ?: "Purple",
                useActionColors = preferences[PreferencesKeys.USE_ACTION_COLORS] ?: true,   // по умолчанию true
                cardAlpha = preferences[PreferencesKeys.CARD_ALPHA] ?: 0.4f,
                useTickersInMatrix = preferences[PreferencesKeys.USE_TICKERS_IN_MATRIX] ?: false,
                matrixCellSize = preferences[PreferencesKeys.MATRIX_CELL_SIZE] ?: 40,
                matrixPeriodType = MatrixPeriodType.valueOf(
                    preferences[PreferencesKeys.MATRIX_PERIOD_TYPE] ?: MatrixPeriodType.MONTH.name
                ),
                // Неизвестное значение (старая версия, испорченный файл) = «Все»:
                // фильтр не должен прятать данные или ронять экран.
                natureFilter = NatureFilter.fromStoredValue(
                    preferences[PreferencesKeys.NATURE_FILTER]
                )
            )
        }

    // 4. Запись темной темы
    suspend fun setDarkMode(isDark: Boolean) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.IS_DARK_MODE] = isDark
        }
    }

    // 5. Запись языка
    suspend fun setLanguageCode(code: String) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.LANGUAGE_CODE] = code
        }
    }

    // 6. Запись акцентного цвета
    suspend fun setAccentColor(color: String) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.ACCENT_COLOR] = color
        }
    }

    //
    suspend fun getLanguageCode(): String = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.LANGUAGE_CODE] ?: "ru"
    }.first()

    suspend fun setUseActionColors(use: Boolean) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.USE_ACTION_COLORS] = use
        }
    }

    // установить карт прозрачность
    suspend fun setCardAlpha(alpha: Float) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.CARD_ALPHA] = alpha
        }
    }

    // установить использование тикеров в матрице
    suspend fun setUseTickersInMatrix(use: Boolean) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.USE_TICKERS_IN_MATRIX] = use
        }
    }


    suspend fun setMatrixCellSize(size: Int) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.MATRIX_CELL_SIZE] = size
        }
    }

    suspend fun setMatrixPeriodType(type: MatrixPeriodType) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.MATRIX_PERIOD_TYPE] = type.name
        }
    }

    /**
     * Сохраняет общий фильтр природы. Один на всё приложение (решение №23),
     * поэтому вызывается из тех экранов, где пользователь переключил сегмент.
     */
    suspend fun setNatureFilter(filter: NatureFilter) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.NATURE_FILTER] = filter.name
        }
    }

    // получить автоматически заполненные тикеры (done = сделано)
    suspend fun getAutoFilledTickersDone(): Boolean = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.AUTO_FILLED_TICKERS_DONE] ?: false
    }.first()

    // установить автоматически заполненные тикеры (done = сделано)
    suspend fun setAutoFilledTickersDone(done: Boolean) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.AUTO_FILLED_TICKERS_DONE] = done
        }
    }

    /** Максимум закреплённых заметок; по умолчанию 3 (ответ №8). */
    suspend fun getNotesMaxPins(): Int = context.dataStore.data.map { preferences ->
        preferences[PreferencesKeys.NOTES_MAX_PINS] ?: 3
    }.first()

    suspend fun setNotesMaxPins(count: Int) {
        context.dataStore.edit { settings ->
            settings[PreferencesKeys.NOTES_MAX_PINS] = count
        }
    }
}
