# Экраны MaJo-android

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02 + шаг 10 (редактируемые категории) в рабочем дереве, дата сверки 2027-01-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, коммит `b640556`): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Дополнено 2026-12-01 (шаг 4, коммит `9a684b5`): общий фильтр природы в журнале, логах, матрице и списке активностей.
> Дополнено 2026-12-02 (шаг 5, коммит `0c6a652`): архив на периодах — вкладка «Активные / Архив», кнопки «В архив»/«Вернуть», пометка архивных в истории, «Показать архивные» в выборе записи.
> Дополнено 2026-12-02 (шаг 6, коммит `2ead39f`): клик по непустой ячейке матрицы открывает диалог «Записи за день» со списком всех записей и добавлением; `MatrixState.recordInfo` → `cells` (`MatrixCell`).
> Дополнено 2026-12-02 (шаг 7, коммит `a124394`): ручная сортировка активностей — долгое нажатие/ручка, порядок задаёт и матрицу.
> Пакеты — внутри `MaJo-android/app/src/main/java/app/majo/ui/`.
> Маршруты и способы создания ViewModel — в [ARCHITECTURE.md](ARCHITECTURE.md#4-навигация).

---

## 0. Общая карта

```
MainScreen (Scaffold: BottomAppBar + FAB)
├── records      → RecordListScreen        «Журнал» (главный, вкладка)
│     ├── ⋮ Логи        → LogsScreen
│     ├── ⋮ Матрица     → MatrixScreen → MatrixSettingsScreen → TickerSettingsScreen
│     ├── ⋮ Типы активностей → ActionListScreen (см. «Активности»)
│     ├── ⋮ Категории   → CategoriesScreen (шаг 10)
│     ├── запись        → AddRecordScreen (add_record / edit_record)
│     └── FAB +         → AddRecordScreen
├── notes        → NotesScreen             «Заметки» (вкладка, заглушка)
├── activities   → ActionListScreen        «Активности» (из настроек)
│     ├── карточка      → AddActivityScreen (editActivity/{id})
│     └── +             → AddActivityScreen (addActivity)
├── statistics   → StatisticsScreen        «Статистика» (вкладка)
└── settings     → SettingsScreen          «Настройки» (вкладка)
      ├── Активности    → ActionListScreen (см. выше)
      └── Справка      → HelpTopicsScreen → HelpDetailScreen
```

| Экран | Файлы | ViewModel | Состояние |
|---|---|---|---|
| Журнал | `screens/record_list/RecordListScreen.kt`, `RecordListViewModel.kt` | `RecordListViewModel` (`@HiltViewModel`) | `StateFlow<Map<ActionRecord, Action?>>`, `StateFlow<Long>`, `StateFlow<List<Action>>` (`dailyActions`), `StateFlow<List<ActionRecord>>` (`dayRecords`) — шаг 8 |
| Заметки | `screens/notes/NotesScreen.kt` | — | нет, заглушка |
| Активности | `screens/action_list/*` | `ActionListViewModel` | `ActionListState(actions, isLoading, error)` |
| Категории | `screens/categories/*` | `CategoriesViewModel` | `CategoriesState` |
| Активность (форма) | `screens/add_action/*` | `AddActionViewModel` | `AddActionState` |
| Запись (форма) | `screens/add_record/*` | `AddRecordViewModel` | набор `StateFlow`: activities, selectedAction, recordValue, calculatedPoints, timestamp, isEditMode… |
| Логи | `screens/logs/*` | `LogsViewModel` | `StateFlow<List<LogListItem>>` |
| Матрица | `screens/matrix/*` | `MatrixViewModel` | `MatrixState` |
| Настройки матрицы | `screens/matrix_setting/MatrixSettingsScreen.kt` | `SettingsViewModel` (общий) | `SettingsState` |
| Тикеры | `screens/ticker_setting/*` | `TickerSettingsViewModel` | `StateFlow<List<Action>>` + `StateFlow<Map<Long,String>>` |
| Настройки | `screens/settings/*` | `SettingsViewModel` (общий, создан в Activity) | `SettingsState` + `SettingsEvent` |
| Статистика | `screens/statistics/*` | `StatisticsViewModel` (`@HiltViewModel`) | `StatisticsState` |
| Справка | `screens/help_topics/*` | — | список тем зашит в код |

---

## 1. Журнал (`records`)

**Файлы:** `screens/record_list/RecordListScreen.kt` (347 строк), `RecordListViewModel.kt`.

**Что делает:** показывает записи за выбранный день, сумму за день, позволяет листать дни назад/вперёд (в будущее — нельзя) и открывать запись на редактирование.

**UI-блоки:**

- `TopAppBar` «Журнал» с меню «⋮» → «Логи», «Матрица», «Типы активностей», «Категории»;
- `DateControlBar` — `<` дата/«Сегодня» `>`; следующий день заблокирован, если это сегодня;
- `DaySummaryCard` — сумма `totalPoints` за день (формат `%.1f`) + слово «очков»;
- `NatureFilterRow` — общий фильтр природы (шаг 4), тот же выбор на всех экранах;
- `DailyRequiredCard` — блок **«Обязательное на сегодня»** (шаг 8): ежедневные полезные/нейтральные
  активности со состоянием «не выполнено / частично / выполнено» (три состояния, решение №35),
  счётчик «N из M», клик по пункту → запись этой активности за выбранный день. Пункты идут
  строкой с горизонтальной прокруткой; блок **не** фильтруется фильтром природы;
- `LazyColumn` карточек `RecordItem`: иконка типа активности (или корзина, если активность удалена), название, время `HH:mm`, `+очки`, `значение единица`; у архивной активности рядом с именем — пометка «в архиве» (шаг 5), без иконки корзины: восстановление возможно, это не удаление;
- пустое состояние: «Нет записей за этот день»; при включённом фильтре — «Вредных записей за этот день нет» и т. п.

**Фильтр природы:** `DaySummaryCard` **не** фильтруется (решение №24) — сумма считается
по `recordsMap` до фильтрации. Список фильтруется по снимку `record.nature`.
`DailyRequiredCard` тоже не фильтруется: обязательства не зависят от смотрения.

**Обязательное на сегодня (шаг 8):** правило — `domain/model/action/DailyProgress.kt`
(`dailyProgress(dailyActions, dayRecords)`), экран только раскладывает результат.
Минимум сравнивается с **суммой записей дня**; у `BINARY` минимума нет («Да» = выполнено);
вредные и архивные активности в блок не попадают; активности без записей видны с нулём.

**Логика VM:**

- `_currentDayStartMs` → `flatMapLatest` → `recordRepository.getRecordsForPeriod(dayStart, dayStart+1день-1)`;
- `combine(recordsFlow, actionRepository.getActions())` → `Map<ActionRecord, Action?>` (заметьте: ключ — data-класс, дубли исключаются по равенству всех полей);
- `dailyActions` — активности с `isDaily = true` (окончательное правило — `isRequiredToday`);
- `dayRecords` — записи дня **списком**: блок обязательного складывает значения по активности,
  а карта схлопнула бы одинаковые записи (известный баг `Map<ActionRecord, Action?>`);
- `goToPreviousDay()` / `goToNextDay()` (не дальше сегодня) / `setDay()`.

**Синхронизация дня:** `RecordListScreen` в `LaunchedEffect(Unit)` подтягивает день из `SharedRecordsViewModel`, а при листании пишет обратно. Так выбранный день «переживает» переход в матрицу/логи.

**Особенности:**

- дата форматируется `SimpleDateFormat("d MMMM yyyy", Locale("ru"))` — русский всегда;
- «сегодня» определяется как `diff in 0 until 86400000` от начала дня (не учитывает DST/переводы часов);
- FAB создаёт запись на **текущий выбранный день** (`add_record?selectedDate=$currentDayStart`).

**Задел на будущее:** в `DEVLEARNLOG.md` перечислены пожелания — сортировки, редактирование, «Дашборд».

---

## 2. Активности (`activities`, открывается из настроек)

**Файлы:** `screens/action_list/ActionListScreen.kt`, `ActionListViewModel.kt`, `ActionListState.kt`, `ActionListEvent.kt`, `ActionListViewModelFactory.kt`, `ActivityReorderList.kt`, `ActionReorderState.kt`; карточка — `ui/components/ActionCard.kt`; правила порядка — `domain/model/action/ActionOrder.kt`.

**Что делает:** список всех активностей в **ручном порядке** (`sortOrder`, затем `createdAt DESC`), кнопка «добавить тип» в `TopAppBar`, переход на редактирование по клику, перетаскивание карточек (шаг 7). Вкладкой нижнего бара экран больше не является: он открывается пунктом «Активности» в секции настроек «Данные приложения», кнопка «назад» в `TopAppBar` возвращает в настройки.

**UI:** `NatureFilterRow` сверху (общий фильтр, шаг 4), под ним два `FilterChip` **«Активные / Архив»** (шаг 5), затем `LazyColumn` из `ActionCard` — иконка по типу, название (+ пометка «в архиве» у архивной), `тип • единица`, «Очков за единицу: N», чип категории, ручка перетаскивания `DragIndicator` справа. Цвет фона — из `getColorByName(action.color)` с альфой `cardAlpha`, если включён `useActionColors`. Пустой список при фильтре объясняется текстом («Вредных привычек нет»).

**Логика VM:** `init → loadActivities()` подписывается на `repository.getActions().collectLatest` и складывает в `ActionListState`.

**Особенности:**

- `ActionListEvent` (OnActionClick/OnAddClick) и `onEvent()` — мёртвый код: экран навигацию делает колбэками напрямую;
- `recordRepository` передаётся в конструктор, но не используется;
- вкладка архива — `rememberSaveable` в экране, а не настройка: это разовый взгляд, а не выбор на всё приложение;
- пустой архив показывается текстом «В архиве пусто», а не пустым экраном;
- группировки по категориям нет; сортировка только ручная (шаг 7), других режимов нет.

**Ручная сортировка (шаг 7):**

- Два способа начать жест: долгое нажатие на карточку (`detectDragGesturesAfterLongPress`) и сразу
  за ручку справа (`detectDragGestures`). Во время перетаскивания `userScrollEnabled = false`,
  список листает автоскролл у краёв (`ActionReorderState.drag` возвращает шаг, экран отдаёт его
  в `listState.dispatchRawDelta`).
- Перетаскиваемую карточку поднимает `graphicsLayer(translationY)` + `elevation`; место вставки
  рисуется полоской `primary` через `drawWithContent` **поверх** карточки, поэтому соседи не дёргаются.
- Порядок записывается **один раз**, в конце жеста: `ActivityReorderList` вливает порядок видимых
  в полный через `mergeVisibleOrder`, `ActionListViewModel.onOrderChange` → `ActionRepository.reorder`
  (перенумерация с нуля в одной транзакции).
- Перетаскивание **выключено** на вкладке «Архив» и при фильтре природы: `reorderEnabled = false`,
  ручка не показывается, долгое нажатие не перехватывается.
- Новая активность получает `MAX(sortOrder) + 1` и встаёт в конец списка.
- Тот же порядок используют матрица, выбор активности в записи, журнал и логи — они читают те же
  `getActiveActions()` / `getActions()`.

---

## 3. Активность: создание/редактирование (`addActivity`, `editActivity/{id}`)

**Файлы:** `screens/add_action/AddActionScreen.kt`, `AddActionViewModel.kt`, `AddActionState.kt`, `AddActionEvent.kt`, `AddActionViewModelFactory.kt`.

**Что делает:** форма из полей «Название», «Тип», «Единица», «Очков за единицу», «Категория», «Природа», палитра цветов; кнопки «Сохранить» и, в edit-режиме, управление жизнью активности: «Удалить», «В архив» (у живой), «Вернуть из архива» + пояснение у архивной (шаг 5).

**Валидация** (`AddActionViewModel.save/update`): `pointsPerUnit` парсится в `Double`, должен быть `>= 0`; `name.trim()` не пустой; в edit-режиме ещё `editId != null`. Текст ошибки — русский хардкод («Необходимо указать название и верное значение очков»).

**Связка тип↔единица:** `ActionTypeUnitMapper.getValidUnitsForActionType(type)`; при смене типа, если текущая единица больше не валидна, выбирается первая доступная, для BINARY — `NONE`. Список единиц в `AddActionState.availableUnits` пересчитывается.

**Одноразовое событие сохранения:** `state.isSaved = true` → в Composable сразу `onSaved()` и `OnSavedHandled` (сброс флага). Навигация в фазе композиции.

**Переиспользуемые компоненты (объявлены здесь, импортируются другими экранами):**

- `DropdownField<T>(label, current, items, getDisplayText, onSelect)` — `ExposedDropdownMenuBox`;
- `ColorPicker(colors, selectedColor, onColorSelected)` — `LazyRow` кружков с рамкой у выбранного.

**Особенности (важно при правках):**

- **Починено в шаге 3:** `update()` больше не собирает `Action` заново, а делает `getActionById()` + `copy(...)` — `ticker`, `createdAt`, `isActive`, `sortOrder`, `isDaily`, `dailyMinValue` сохраняются.
- «Природа» (`ActionNature`: полезная / нейтральная / вредная) — выпадающий список в форме; по умолчанию `NEUTRAL`. От неё зависят знак очков и вид экрана записи («Случилось» вместо «Да/Нет»).
- `loadAction()` по-прежнему не подтягивает `ticker` в состояние (его нет в `AddActionState`) — тикер сохраняется, но не редактируется отсюда.
- **Удаление (шаг 5):** `AddActionViewModel.delete()` вызывает `repository.delete(id)`. Если у активности есть записи, возвращается `DeleteResult.Blocked(count)` и показывается диалог «Удалить нельзя / …записи: N…» с кнопкой «В архив». У пустой активности удаление проходит без диалога. У архивной подтверждения архива в диалоге нет — предлагать его уже нечего.
- «Вернуть из архива» экран не закрывает: после возврата можно сразу поправить настройки. «В архив» закрывает экран (`isSaved`).
- Статус архива и число записей подтягивает `loadAction()` (`Action.isActive`, `countForActivity`).
- Поле «Очков за единицу» — обычный `OutlinedTextField` без цифровой клавиатуры (в отличие от `NumberInput`).

---

## 4. Запись: создание/редактирование (`add_record`, `edit_record/{recordId}`)

**Файлы:** `screens/add_record/AddRecordScreen.kt`, `AddRecordViewModel.kt`, `AddRecordViewModelFactory.kt`.

**Что делает:** выбор активности, ввод значения (или «Да/Нет» для BINARY), дата и время, предпросмотр очков, сохранение/обновление/удаление.

**Аргументы маршрута:** `selectedDate` (день из матрицы/журнала), `activityId` (предвыбор активности); `-1` = не задан. `LaunchedEffect` вызывает `vm.updateTimestamp(selectedDate)` и `vm.selectActionById(activityId)`.

**Логика времени:**

- `updateTimestamp(ms)`: если день = сегодня → текущие часы/минуты, иначе 00:00; секунды/мс обнуляются;
- `updateTime(hour, minute)` — после `TimePickerDialog`;
- `DatePickerDialog` (`rememberDatePickerState`) меняет дату.

**Ввод:**

- `ActivityDropdown` (шаг 5): архивные активности **скрыты по умолчанию**; внутри меню — пункт **«Показать архивные»** с чекбоксом (решение П3). Выбранная архивная показывается с пометкой «в архиве». При включении переключателя без выбранной активности выбирается первая из показанных. По умолчанию ViewModel подставляет первую **живую** активность;
- вредная активность (`nature == HARMFUL`), режим создания → кнопка **«Случилось»** (сразу сохраняет и возвращает назад, `markHappened`); для не-`BINARY` типов — ещё поле «Сколько» (пусто = одно событие `1.0`), для `BINARY` — только кнопка. «Да/Нет» у вредного нет;
- вредная активность в режиме редактирования → обычный числовой ввод (чтобы можно было поправить уже записанное значение, а не превратить его в «1 событие»);
- полезная/нейтральная не-BINARY → `NumberInput` с regex `^-?\d*\.?\d*$`;
- полезная/нейтральная BINARY → две кнопки «Да» (`1.0`) / «Нет» (`-1.0`) + «Стандартный ввод» (`enableNumberInput`).

**Сохранение:** `saveRecord(onSuccess)` собирает `ActionRecord` с `totalPoints = PointsCalculator.calculatePoints(action, value)` и снимком полей активности; `update` при edit-mode, иначе `insert` с `id = 0`.

**Редактирование:** `loadRecord(id)` ставит `isEditMode`, `editId`, `timestamp`, значение и активность (если активность удалена — только значение).

**Особенности:**

- при BINARY в edit-режиме значение `1.0`/`-1.0` открывается в бинарном виде, иное — в числовом;
- кнопка сохранения `enabled = selectedAction != null && recordValue.isNotBlank()`, т.е. нельзя сохранить «0» (пустая строка после очистки) — а вот `"-"` пройдёт проверку, но не распарсится и сохранение молча не сработает;
- **починено в шаге 3:** `showNumberInput` читается на верхнем уровне Composable, `collectAsState()` внутри `if` больше нет;
- `TimePickerDialog` создаётся на каждой рекомпозиции (объект не запомнен);
- `timePickerDialog.show()` навешан на `clickable` у `enabled = false` поля;
- подписи «Да/Нет/Стандартный ввод/Случилось/Сколько» локализованы (шаг 3); «ОК» в `DatePickerDialog` и комментарий-подпись «Выбрать дату» остались хардкодом.

---

## 5. Логи (`logs`)

**Файлы:** `screens/logs/LogsScreen.kt`, `LogsViewModel.kt`, `LogsViewModelFactory.kt`.

**Что делает:** плоский список **всех** записей, сгруппированный по дням (заголовок «d MMMM» на русском), новые сверху.

**Модель списка:** `sealed class LogListItem { Header(dateText); Item(record, action?) }` — VM отдаёт уже «сплющенный» список.

**UI:** `NatureFilterRow` сверху (общий фильтр, шаг 4), затем `LazyColumn` с заголовками и `LogsItem` (похож на `RecordItem` из журнала, но без выбора дня). Клик ведёт на `edit_record/{id}`. У архивной активности — та же пометка «в архиве» (шаг 5).

**Фильтр природы:** `filterLogList(flatLogList, filter)` в `LogsViewModel.kt` — чистая функция,
покрыта тестом `LogsFilterTest`. Заголовок дня выводится, только если под ним есть
подходящая запись; иначе после «Вредное» на экране остались бы даты без содержимого.
Пустое состояние — своим текстом (`empty_*_records`).

**Особенности:**

- дублирует разметку карточки записи (журнал/логи — кандидаты на общий компонент, это отмечено в `DEVLEARNLOG.md`);
- группировка по `atStartOfDay()` в поясе устройства;
- форматтер `"d MMMM"` с `Locale("ru")` создаётся на каждый вызов `formatDateHeader` (внутри `flatMap`);
- удаления всех записей нет (задача из лога от 27.06.2026).

---

## 6. Матрица (`matrix`)

**Файлы:** `screens/matrix/MatrixScreen.kt`, `MatrixCells.kt` (`MatrixCell` + `groupRecordsByDay`), `MatrixDayRecordsDialog.kt`, `MatrixViewModel.kt`, `MatrixViewModelFactory.kt`.

**Что делает:** сетка «активности × дни» за период. Строка — активность (имя или тикер), столбец — день. Ячейка: серая — нет записи, зелёная — есть, красная — отрицательные очки.

**Периоды** (`MatrixPeriodType` из `SettingsState`): `MONTH` (1..последний день месяца), `WEEK_CALENDAR` (пн–вс), `WEEK_ROLLING` (последние 7 дней). Переключение `prevPeriod`/`nextPeriod`/`setCurrentPeriod`, тип приходит из настроек через `LaunchedEffect(periodType) → viewModel.updatePeriodType`.

**Логика VM:**

- `cellsFlow = combine(_currentStartDate, _periodType) → flatMapLatest { getRecordsForPeriod } → groupRecordsByDay(records)`;
- `groupRecordsByDay()` — чистая функция в `MatrixCells.kt`: `groupBy(activityId to dayStart)` → `MatrixCell(records по времени, сумма очков)`;
- `state = combine(actionsFlow, _currentStartDate, _periodType, cellsFlow) → MatrixState(cells = …)`;
- `generateDays()` — список начал дней.

**UI/UX:**

- левая колонка шириной по самой длинной подписи активности (`TextMeasurer`);
- горизонтальная и вертикальная прокрутка реализованы **двумя отдельными `rememberScrollState`** в разных `Row` (заголовок дней и строки), поэтому колонки и строки не синхронизированы;
- кнопки `<` / `>` — текстовые, «Сегодня» — `today_short`;
- по **непустой** ячейке (шаг 6, решение №26) открывается `MatrixDayRecordsDialog`: дата, плюрализованный счётчик записей, итог за день и список записей (время • значение с единицей • очки). Клик по строке → `edit_record/{id}` конкретной записи; кнопка «Добавить запись» → `add_record?selectedDate=…&activityId=…`; «Закрыть» — просто закрыть. Если записей за день несколько, в самой ячейке рисуется их количество;
- для BINARY и **вредных** активностей по **пустой** ячейке открывается `BinaryRecordDialog`. У вредной в диалоге только «Случилось» (+ «Сколько» для не-`BINARY`), у остальных — Да/Нет; создаёт запись через `onAddBinaryRecord` из `MainScreen` (`PointsCalculator` + снимок полей). По пустой ячейке остальных типов — сразу экран записи;
- `MatrixScreen` получает два колбэка вместо одного `onSquareClick(Long?, Long, Long)`: `onAddRecordClick(activityId, dayStart)` и `onRecordClick(recordId)`. «null вместо id» больше нет — семантика явная.

**Архив (шаг 5):** `MatrixViewModel` подписан на `actionRepository.getActiveActions()`, поэтому архивных строк
в матрице нет вовсе (решение №22); `visibleActions` дополнительно фильтрует по природе. Диалог ищет активность
безопасно — `!!` убран: если активность успели отправить в архив, диалог просто не откроется.

**Фильтр природы:** строки отбираются по `action.nature` (`visibleActions`), но
`MatrixState.actions` остаётся **полным** — по нему диалог находит активность по id.
Ширина левой колонки считается по видимым строкам. Если после фильтра не видно ни одной
строки, вместо пустой сетки показывается текст (`empty_*_activities`).
`MatrixScreen` получает общий `settingsViewModel` из `MainScreen`.

**Особенности:**

- ~~при нескольких записях за день ячейка открывает только первую~~ — **исправлено (шаг 6)**: открывается диалог со списком (баг B8);
- ~~`state.actions.find { it.id == pendingBinaryActionId }!!` — потенциальный NPE~~ — **исправлено (шаг 5, окончательно — шаг 6)**: активность ищется безопасно, значения диалога читаются в локальные `val`;
- вертикальная прокрутка была удалена осознанно (коммит `f1b8c03`), сейчас только горизонтальная;
- подписи диалога («Да/Нет/Отмена/Стандартный ввод/Случилось/Сколько») локализованы (шаг 3); `<`/`>` и заголовок периода остались как были.

---

## 7. Настройки матрицы (`matrixSettings`)

**Файл:** `screens/matrix_setting/MatrixSettingsScreen.kt`, использует общий `SettingsViewModel`.

**Что делает:** переключатель «Использовать тикеры вместо полных названий», `DropdownField` типа периода («Месяц», «Неделя (календарная)», «Неделя (последние 7 дней)»), слайдер «Размер ячеек» 30..60 dp (`SettingsSliderItemInt`), кнопка «Настроить тикеры» (дублируется дважды).

**Особенности:** все строки — хардкод русского; заголовок `SimpleTopAppBar("Настройки матрицы", ...)`; колбэки идут в `SettingsEvent`.

---

## 8. Настройка тикеров (`tickerSettings`)

**Файлы:** `screens/ticker_setting/TickerSettingsScreen.kt`, `TickerSettingsViewModel.kt`, `TickerSettingsViewModelFactory.kt`.

**Что делает:** список активностей, у каждой поле «Тикер» (150 dp), кнопка «Сохранить» → пакетное обновление через `actionRepository.update` для изменённых.

**Особенности:** поля не валидируются (можно ввести длинную строку, матрица растянет колонку); подписи — хардкод; при отмене/назад изменения не сохраняются (это ок, но промежуточная карта живёт только в VM).

---

## 9. Настройки (`settings`)

**Файлы:** `screens/settings/SettingsScreen.kt` (290 строк), `SettingsViewModel.kt`, `SettingsState.kt`, `SettingsViewModelFactory.kt`.

**Секции:**

1. **Данные приложения** (сверху) — «Активности» → `navController.navigate(Screen.Activities.route)`; раньше этот экран был вкладкой нижнего бара.
2. **Язык** — `DropdownField` `ru`/`en`; смена → `SettingsEvent.LanguageChanged` → DataStore → `context.findActivity().recreate()`.
3. **Внешний вид** — акцентный цвет (4 варианта), тёмная тема, «использовать пользовательские цвета активностей», слайдер прозрачности карточек 10–100 %.
4. **Данные** — «Экспортировать данные в JSON» (SAF `CreateDocument`, файл `majo_export.json`).
5. **О приложении** — «Справка».

**Вспомогательные компоненты** (в этом же файле, кандидаты на вынос): `SettingsSection`, `SettingsSwitchItem`, `SettingsSliderItem`, `SettingsButtonItem`.

**Особенности:**

- `SettingsViewModel` создан в `MainActivity` и передан пропсом; экран настроек получает его же;
- `LaunchedEffect` для языка содержит `snapshotFlow { state.currentLanguageCode }.collect { ... }` — сравнение с «начальным» значением берётся из того же `state`, поэтому эффект пересоздаётся и может вызвать лишний `recreate()`;
- `SettingsViewModel.mapLanguageToCode()` не используется;
- тексты «Тема приложения : », «Выбранный цвет» и др. не используются/устарели.

---

## 10. Статистика (`statistics`) — вкладка

**Файлы:** `screens/statistics/StatisticsScreen.kt`, `StatisticsViewModel.kt`, `StatisticsState.kt`.

**Что показывает:**

- всего очков за всё время;
- за текущий месяц (с 1-го числа);
- за последние 7 дней (`now - 6 дней`);
- всего записей;
- топ-5 активностей по сумме очков;
- очки по категориям (сортировка по убыванию).

**Логика VM:** `combine(getAllRecords(), getActions())` → `StatisticsState`, `stateIn(WhileSubscribed(5000))`, пока грузится — `isLoading = true`.

**Особенности:**

- «неделя» — скользящие 7 дней, а не календарная;
- графиков нет (в README и бэклоге — в планах);
- `getColorByName` импортирован, но не используется; `StatsCard` принимает `color`, но всегда дефолт;
- «назад» на вкладке вызывает `popBackStack` (вкладка не в стеке — эффект зависит от контекста).

---

## 11. Справка (`help_topics`, `help_detail/{topicId}`)

**Файлы:** `screens/help_topics/HelpTopicsScreen.kt`, `HelpDetailScreen.kt`.

**Что делает:** статический список 4 тем (`what_is_activity`, `what_is_record`, `about_points`, `about_app`) → экран статьи с заголовком и текстом из `R.string.help_content_*`. Картинки (`help_activity`, `help_record`, `help_points`) закомментированы (`null`).

**Особенности:** контент — заглушки («Активность — это вид действия, которое вы отслеживаете…»), в `values-en` тексты русские; темы зашиты в двух местах (список и `when` в деталях) — при добавлении темы править оба.

---

## 12. Категории (`categories`) — шаг 10

**Файлы:** `screens/categories/CategoriesScreen.kt`, `CategoriesViewModel.kt`, `CategoriesState.kt`
(фабрика VM — `CategoriesViewModelFactory` в том же файле).

**Что делает:** управление категориями активностей (решение №33). Открывается из меню «⋮»
на Трекере → «Категории». Маршрут `categories`.

**UI-блоки:**

- `SimpleTopAppBar` «Категории»: назад + кнопка `+` (добавить);
- список строк: цветной кружок (`getColorByName(categories.color)`), название,
  ✎ (переименовать/покрасить), 🗑 (удалить, красным);
- пустой список: «Категорий пока нет — добавьте кнопкой «+» сверху»;
- диалог add/edit: поле «Название» + общий `ColorPicker` (палитра `ActionColors`
  c добавленным `BlueGrey`); ошибки пишет VM («Название не может быть пустым или занято»);
- диалог «Удалить нельзя»: у категории есть активности — репозиторий вернул `false` (№36).

**Логика VM:** подписка на `ActionRepository.getCategories()`; `addCategory`,
`updateCategory` (переименование переносит активности одной транзакцией),
`deleteCategory` (только если активностей нет). Цвета живут в `categories.color`
(имя палитры); чип на карточке (`CategoryChip`) берёт его из списка категорий.

---

## 13. Сводная таблица «экран → файлы»

| Экран | Screen | ViewModel | State | Factory | Маршрут |
|---|---|---|---|---|---|
| Журнал | `record_list/RecordListScreen.kt` | `RecordListViewModel.kt` | — (StateFlow внутри VM) | — (Hilt) | `records` |
| Активности | `action_list/ActionListScreen.kt` | `ActionListViewModel.kt` | `ActionListState.kt` | `ActionListViewModelFactory.kt` | `activities` |
| Форма активности | `add_action/AddActionScreen.kt` | `AddActionViewModel.kt` | `AddActionState.kt`, `AddActionEvent.kt` | `AddActionViewModelFactory.kt` | `addActivity`, `editActivity/{id}` |
| Форма записи | `add_record/AddRecordScreen.kt` | `AddRecordViewModel.kt` | StateFlow внутри VM | `AddRecordViewModelFactory.kt` | `add_record?...`, `edit_record/{recordId}` |
| Логи | `logs/LogsScreen.kt` | `LogsViewModel.kt` | `LogListItem` внутри VM | `LogsViewModelFactory.kt` | `logs` |
| Матрица | `matrix/MatrixScreen.kt` (+ `MatrixCells.kt`, `MatrixDayRecordsDialog.kt`) | `MatrixViewModel.kt` | `MatrixState` в VM | `MatrixViewModelFactory.kt` | `matrix` |
| Настройки матрицы | `matrix_setting/MatrixSettingsScreen.kt` | `SettingsViewModel` | `SettingsState` | из Activity | `matrixSettings` |
| Тикеры | `ticker_setting/TickerSettingsScreen.kt` | `TickerSettingsViewModel.kt` | StateFlow в VM | `TickerSettingsViewModelFactory.kt` | `tickerSettings` |
| Настройки | `settings/SettingsScreen.kt` | `SettingsViewModel.kt` | `SettingsState.kt` | `SettingsViewModelFactory.kt` | `settings` |
| Статистика | `statistics/StatisticsScreen.kt` | `StatisticsViewModel.kt` | `StatisticsState.kt` | — (Hilt) | `statistics` |
| Справка (список) | `help_topics/HelpTopicsScreen.kt` | — | — | — | `help_topics` |
| Справка (статья) | `help_topics/HelpDetailScreen.kt` | — | — | — | `help_detail/{topicId}` |
| Категории | `categories/CategoriesScreen.kt` | `CategoriesViewModel.kt` | `CategoriesState.kt` | `CategoriesViewModelFactory.kt` (в файле VM) | `categories` |
