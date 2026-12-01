package app.majo.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.majo.R
import app.majo.domain.model.action.NatureFilter
import app.majo.ui.util.toLocalizedString

/**
 * Один общий сегмент-фильтр по природе активности: «Все / Полезное / Нейтральное / Вредное».
 *
 * Компонент только показывает выбор и сообщает о нём наверх. Где хранится выбор
 * и как фильтруются данные — забота экрана: фильтр один на всё приложение
 * ([app.majo.data.local.datastore.SettingsDataStore], ключ `NATURE_FILTER`),
 * поэтому экраны не держат собственную копию состояния.
 *
 * Почему `FilterChip`, а не `SegmentedButton`: подписи длинные и русские
 * («Нейтральное»), а в ряд из четырёх сегментов на узком экране текст обрезается.
 * Здесь ряд прокручивается по горизонтали, так что ничего не теряется.
 *
 * @param selected Текущее значение общего фильтра.
 * @param onSelect Колбэк выбора; экран отправляет `SettingsEvent.NatureFilterChanged`.
 */
@Composable
fun NatureFilterRow(
    selected: NatureFilter,
    onSelect: (NatureFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NatureFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.toLocalizedString()) }
            )
        }
    }
}

/**
 * Текст пустого состояния для **списка активностей** при включённом фильтре (К7).
 *
 * Смысл: при фильтре «Вредное» и отсутствии вредных активностей экран должен
 * объяснять, что их нет, а не выглядеть сломанным/пустым.
 */
@Composable
fun NatureFilter.emptyActivitiesText(): String = when (this) {
    NatureFilter.ALL -> stringResource(R.string.empty_activities)
    NatureFilter.USEFUL -> stringResource(R.string.empty_useful_activities)
    NatureFilter.NEUTRAL -> stringResource(R.string.empty_neutral_activities)
    NatureFilter.HARMFUL -> stringResource(R.string.empty_harmful_activities)
}

/**
 * Текст пустого состояния для **логов** (все даты) при включённом фильтре.
 */
@Composable
fun NatureFilter.emptyRecordsText(): String = when (this) {
    NatureFilter.ALL -> stringResource(R.string.no_records)
    NatureFilter.USEFUL -> stringResource(R.string.empty_useful_records)
    NatureFilter.NEUTRAL -> stringResource(R.string.empty_neutral_records)
    NatureFilter.HARMFUL -> stringResource(R.string.empty_harmful_records)
}

/**
 * Текст пустого состояния для **журнала** (один день) при включённом фильтре.
 *
 * Отдельно от [emptyRecordsText], потому что «нет записей за этот день» и
 * «нет записей вообще» — разные сообщения; подменять одно другим значит врать.
 */
@Composable
fun NatureFilter.emptyRecordsForDayText(): String = when (this) {
    NatureFilter.ALL -> stringResource(R.string.no_records_for_day)
    NatureFilter.USEFUL -> stringResource(R.string.empty_useful_records_for_day)
    NatureFilter.NEUTRAL -> stringResource(R.string.empty_neutral_records_for_day)
    NatureFilter.HARMFUL -> stringResource(R.string.empty_harmful_records_for_day)
}
