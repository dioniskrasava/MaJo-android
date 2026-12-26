# Архитектура MaJo-android

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Все пути — относительно `MaJo-android/app/src/main/java/app/majo/`, если не указано иное.
> Точные названия файлов и их роли — в [FILE_MAP.md](FILE_MAP.md).

---

## 1. Краткая модель в одном абзаце

Одномодульное Android-приложение (`:app`, пакет `app.majo`) на Kotlin + Jetpack Compose, Single Activity. Формально это Clean MVVM: `ui → domain ← data`, доменные модели отделены от Room-сущностей мапперами, репозитории скрыты за интерфейсами. Фактически **слой use case отсутствует** — ViewModel работают с репозиториями напрямую; часть состояния UI (`SettingsState`, `MatrixPeriodType`) протекла в слой данных; DI смешанный (Hilt-модули + ручные фабрики ViewModel). Навигация — единственный `NavHost` в `MainScreen` с «сырыми» строковыми маршрутами.

## 2. Слои и реальные зависим   ости

```
┌──────────────────────────────────────────────────────────────┐
│ UI (Compose)                                                 │
│   MainActivity → MaJoTheme → MainScreen (Scaffold+NavHost)   │
│   Экраны: RecordList, ActionList, AddAction, AddRecord,      │
│            Logs, Matrix, MatrixSettings, TickerSettings,     │
│            Settings, Statistics, Help*                       │
└───────────────┬──────────────────────────────┬───────────────┘
                │ collectAsState() / onEvent   │ hiltViewModel()
                ▼                              ▼
┌──────────────────────────────────────────────────────────────┐
│ ViewModel                                                    │
│   2 шт. @HiltViewModel: RecordList, Statistics               │
│   остальные — обычные ViewModel + *ViewModelFactory          │
└───────────────┬──────────────────────────────────────────────┘
                │ интерфейсы (Flow/suspend)
                ▼
┌──────────────────────────────────────────────────────────────┐
│ domain                                                       │
│   model/  Action, ActionRecord, enum'ы, ActionTypeUnitMapper │
│   repository/  ActionRepository, RecordRepository,           │
│                ActionPeriodRepository (интерфейсы)           │
│   service/  PointsCalculator, HappenedValue, ExportService   │
└───────────────▲──────────────────────────────────────────────┘
                │ реализация контрактов
┌───────────────┴──────────────────────────────────────────────┐
│ data                                                         │
│   repository/*Impl → DAO → Room (majo_database)              │
│   local/datastore/SettingsDataStore → Preferences DataStore  │
└──────────────────────────────────────────────────────────────┘
```

Ключевые правила, которые реально соблюдаются:

- **Домен не знает про Android/Room**: проверено grep'ом — в `domain/**` нет ни одного импорта `androidx.*` или `android.*`.
- **Entity не покидает data**: наружу отдаются только `Action`/`ActionRecord` через `toDomain()`. Статус архива при этом вычисляется запросом по `action_periods` (`ActionWithStatus.activeNow`), а не берётся из колонки `actions.isActive`.
- **Enum'ы в БД — строки** (`type.name`, `category.name`), обратно — `valueOf` в мапперах.

Что нарушено:

| Нарушение | Где | Следствие |
|---|---|---|
| `data → ui` | `data/local/datastore/SettingsDataStore.kt` импортирует `ui/screens/settings/SettingsState` и `MatrixPeriodType` | DataStore нельзя переиспользовать без UI-модели; смена формы настроек ломает data |
| Нет use case | все ViewModel | расчёт очков, агрегация статистики, «что считать текущим днём» размазаны по VM и UI |
| Дублирование логики | ~~`AddRecordViewModel.calculatePoints()` vs `PointsCalculator`~~ | исправлено: единый `PointsCalculator` |
| UI-логика в data-классе | `SettingsState` содержит `availableAccentColors` | состояние UI смешано с персистентными значениями |

## 3. Dependency Injection

### 3.1. Hilt-граф

Три модуля, все в `SingletonComponent`:

| Модуль | Что даёт | Область |
|---|---|---|
| `di/DatabaseModule.kt` | `AppDatabase` (через `AppDatabaseInstance.getDatabase`), `ActionDao`, `RecordDao` | `@Singleton` для БД |
| `di/DataStoreModule.kt` | `SettingsDataStore(context)` | `@Singleton` |
| `di/RepositoryModule.kt` | `@Binds` `*RepositoryImpl → *Repository` | `@Singleton` |

Точки входа Hilt:

- `MaJoApplication` — `@HiltAndroidApp`;
- `MainActivity` — `@AndroidEntryPoint`, поля `@Inject lateinit var actionRepository / recordRepository / settingsDataStore`;
- `RecordListViewModel`, `StatisticsViewModel` — `@HiltViewModel`, получают репозитории в конструкторе.

### 3.2. Ручные фабрики (вторая половина DI)

| ViewModel | Как создаётся | Фабрика |
|---|---|---|
| `RecordListViewModel` | `hiltViewModel()` в `MainScreen` | — |
| `StatisticsViewModel` | `hiltViewModel()` в `MainScreen` | — |
| `ActionListViewModel` | `viewModel(factory = ...)` | `ActionListViewModelFactory(actionRepo, recordRepo)` |
| `AddActionViewModel` | `viewModel(factory = ...)` | `AddActionViewModelFactory(actionRepo)` |
| `AddRecordViewModel` | `viewModel(factory = ...)` | `AddRecordViewModelFactory(actionRepo, recordRepo)` |
| `LogsViewModel` | `viewModel(factory = ...)` | `LogsViewModelFactory` |
| `MatrixViewModel` | `viewModel(factory = ...)` внутри `MatrixScreen` | `MatrixViewModelFactory` |
| `TickerSettingsViewModel` | `viewModel(factory = ...)` | `TickerSettingsViewModelFactory` |
| `SettingsViewModel` | создаётся вручную в `MainActivity.onCreate` | `SettingsViewModelFactory(dataStore, actionRepo, recordRepo)` |
| `SharedRecordsViewModel` | `viewModel()` без фабрики | — |

Следствия:

- фабрики живут рядом с экранами и дублируют друг друга почти дословно (`if (modelClass.isAssignableFrom(...))` + cast);
- `SettingsViewModel` — фактически синглтон уровня Activity: он передаётся пропсом почти во все экраны (`MainScreen`, `RecordListScreen`, `ActionListScreen`, `LogsScreen`, `StatisticsScreen`, `MatrixSettingsScreen`), потому что от него зависит тема;
- чтобы добавить Hilt-VM, нужно только `@HiltViewModel` + `@Inject constructor` + `hiltViewModel()`; фабрика не нужна.

### 3.3. Как создаётся БД

`AppDatabaseInstance.getDatabase(context)` — `object` с `@Volatile INSTANCE` и двойной проверкой. Внутри — `Room.databaseBuilder(..., "majo_database").addMigrations(MIGRATION_2_3, MIGRATION_3_4)`. Hilt-модуль просто оборачивает этот синглтон, поэтому «два способа получить БД» не конфликтуют, но и пользы от Hilt здесь немного.

## 4. Навигация

Единственный `NavHost` — `ui/MainScreen.kt`, `startDestination = Screen.Records.route`. Нижний бар переключает 4 вкладки (`records`, `notes`, `statistics`, `settings`) с `popUpTo(startDestination){saveState=true}`, `launchSingleTop`, `restoreState`. `activities` вкладкой больше не является: экран открывается из настройки «Данные приложения» и лежит в бэкстеке над `settings`.

| Маршрут | Аргументы | Composable | ViewModel | Способ создания |
|---|---|---|---|---|
| `records` (`Screen.Records`) | — | `RecordListScreen` (+ `DailyRequiredCard`, шаг 8) | `RecordListViewModel` | `hiltViewModel()` |
| `activities` (`Screen.Activities`) | — | `ActionListScreen` (открывается из настроек) | `ActionListViewModel` | фабрика |
| `notes` (`Screen.Notes`) | — | `NotesScreen` (заглушка) | — | — |
| `addActivity` | — | `AddActivityScreen(actionId=null)` | `AddActionViewModel` | фабрика |
| `editActivity/{id}` | `id: Long` | `AddActivityScreen(actionId=id)` | `AddActionViewModel` | фабрика |
| `settings` | — | `SettingsScreen` | внешний `SettingsViewModel` | из `MainActivity` |
| `add_record?selectedDate={selectedDate}&activityId={activityId}` | оба `LongType`, default `-1` | `AddRecordScreen` | `AddRecordViewModel` | фабрика |
| `edit_record/{recordId}` | `recordId: Long` | `AddRecordScreen` | `AddRecordViewModel` | фабрика |
| `logs` (`Screen.Logs`) | — | `LogsScreen` | `LogsViewModel` | фабрика |
| `matrix` | — | `MatrixScreen` | `MatrixViewModel` | фабрика внутри экрана |
| `matrixSettings` | — | `MatrixSettingsScreen` | внешний `SettingsViewModel` | — |
| `tickerSettings` | — | `TickerSettingsScreen` | `TickerSettingsViewModel` | фабрика |
| `help_topics` | — | `HelpTopicsScreen` | — | — |
| `help_detail/{topicId}` | `topicId: String` | `HelpDetailScreen` | — | — |
| `statistics` (`Screen.Statistics`) | — | `StatisticsScreen` | `StatisticsViewModel` | `hiltViewModel()` |

Особенности:

- Часть маршрутов объявлена в `Screen` (`Records`, `Notes`, `Activities`, `Settings`, `Logs`, `Statistics`), часть — литералами строк. `Screen.AddRecord`/`Screen.AddActivity` объявлены, но не используются.
- `navItems` для нижнего бара — 4 элемента (`Records`, `Notes`, `Statistics`, `Settings`); `Activities` открывается из настроек, `Logs` и `Matrix` — только из меню «⋮» на экране «Журнал».
- Аргументы «-1L» означают «не задан»; `LaunchedEffect` в `add_record` вызывает `updateTimestamp`/`selectActionById` только при `!= -1L`.
- Переход из матрицы: клик по **непустой** ячейке → диалог «Записи за день» (`MatrixDayRecordsDialog`), из него `edit_record/{id}` конкретной записи или `add_record?selectedDate=...&activityId=...`; клик по **пустой** — для BINARY/вредного диалог «Да/Нет/Случилось/Стандартный вход», для остальных сразу `add_record?...` (шаг 6).

## 5. Потоки данных (два сквозных сценария)

### 5.1. Добавление записи (из «Журнала»)

1. FAB в `MainScreen` → `navController.navigate("add_record?selectedDate=$currentDayStart")`, где `currentDayStart` — из `SharedRecordsViewModel`.
2. `AddRecordViewModel.init` подписывается на `actionRepository.getActions()` и выбирает первую **живую** активность, если не edit-mode: архивные скрыты по умолчанию (шаг 5).
3. Composable вызывает `viewModel.updateTimestamp(selectedDate)`: если выбранный день — сегодня, берутся текущие часы/минуты, иначе 00:00.
4. Пользователь выбирает активность (`selectAction`), вводит значение (`updateRecordValue` с regex `^-?\d*\.?\d*$`), `calculatePoints()` считает `value * pointsPerUnit` локально.
5. `saveRecord()` собирает `ActionRecord(id=0, …)` и вызывает `recordRepository.insert`.
6. Room-insert → `RecordDao` Flow инвалидируется → `RecordListViewModel.recordsFlow` (через `getRecordsForPeriod`) и `StatisticsViewModel` (через `getAllRecords`) переизлучают → Compose перерисовывается. Никаких ручных «refresh» нет.

### 5.2. Матрица

1. `MatrixViewModel` объединяет `_currentStartDate`, `_periodType` → `flatMapLatest` → `recordRepository.getRecordsForPeriod(start, end)`.
2. Записи группируются чистой функцией `groupRecordsByDay` в `Map<Pair<activityId, dayStart>, MatrixCell>`. `MatrixCell` хранит **все** записи дня (по возрастанию времени) и сумму их очков — так клик по ячейке может показать список (шаг 6).
3. `combine(actions, startDate, periodType, cellsFlow)` → `MatrixState(actions, days, cells)`.
4. `generateDays()` строит список начал дней: для месяца — 1..lastDay, для недель — 7 дней от `start`.
5. Клик: непустая ячейка → `MatrixDayRecordsDialog` (→ `edit_record/{id}` или `add_record?...`); пустая BINARY/вредная → диалог быстрой записи; пустая остальных типов → `add_record?...`.

## 6. Состояние и реактивность

- Базовый паттерн: `private val _x = MutableStateFlow(...)`, `val x: StateFlow<...> = _x.asStateFlow()`; в Composable — `collectAsState()`.
- Производные потоки: `combine`, `flatMapLatest`, `stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)`.
- Одноразовые события: `isSaved: Boolean` в `AddActionState` + вызов `onSaved()` прямо в теле Composable с последующим `AddActionEvent.OnSavedHandled`. Работает, но навигация в фазе композиции — хрупкий паттерн.
- `settingsViewModel.state` собирается в `MaJoTheme` и в каждом экране отдельно; из-за этого тема и настройки видны везде, но каждый экран заново подписывается.
- «Текущий день» существует в двух местах: `SharedRecordsViewModel.currentDayStartMs` и `RecordListViewModel._currentDayStartMs`; синхронизируются вручную через `LaunchedEffect` на `RecordListScreen`.

## 7. Тема и локализация

- Тема: `MaJoTheme` читает `SettingsState` (`isDarkMode`, `currentAccentColor`) → `createColorScheme()` → `MaterialTheme`. Цвет статус-бара задаётся `SideEffect` через `window.statusBarColor` (deprecated в новых API).
- Акцентные цвета темы — только 4 (`Purple/Blue/Green/Red`), хотя палитра активностей — 12. Список акцентов зашит в `SettingsState.availableAccentColors`.
- Язык: `MainActivity.onCreate` читает `language_code` из DataStore, вызывает `applyLocale()` (мутация `resources.configuration` + `updateConfiguration`), и только потом `setContent`. Смена языка в настройках → `context.findActivity().recreate()`.
- Строки: `values/` = русский, `values-en/` = английский (частично), `values-ru/` = дубль русского. Новые строки нужно добавлять во все три файла.

## 8. Обработка ошибок

- Систематической обработки нет: `repository`-вызовы в корутинах `viewModelScope` без `try/catch`; ошибки Room/IO уронят корутину и останутся только в логе.
- Валидация формы активности — в `AddActionViewModel` (строка ошибки в `AddActionState.error`), причём текст ошибки — русский хардкод.
- Валидация записи — только regex ввода; сохранение без значения просто не срабатывает (`?: return`).
- `NavHost`: `backStackEntry.arguments?.getString("id")!!.toLong()` — при отсутствии аргумента будет NPE (маршрут всегда задаёт аргумент, но защита отсутствует).
- Записи «осиротевшие» после удаления активности отображаются как «Удаленная активность» с иконкой корзины — это осознанное поведение (`action == null`), но и признак отсутствия FK.

## 9. Соответствие README и реальности

| README говорит | Реальность |
|---|---|
| Clean MVVM, `UI → VM → UseCase → Repository` | use case нет, VM → Repository |
| Hilt «на этапе внедрения» | Hilt внедрён, но наполовину; остальные VM — фабрики |
| Koin / Hilt (планируется) | Koin отсутствует |
| Room | Да, версия 5, три таблицы (`actions`, `records`, `action_periods`) |
| Desktop Compose в будущем | Нет ни намёка на модуль/общий код; всё в `:app` с Android-зависимостями |
| Push-уведомления, облако | Нет зависимостей и кода |

## 10. Куда добавлять новый код (ориентир)

| Что | Куда |
|---|---|
| Новая сущность/поле | `domain/model`, `data/local/*Entity`, маппер, DAO, миграция, версия БД |
| Новая бизнес-операция | сначала `domain/service` или `domain/repository` (интерфейс), затем реализация |
| Новый экран | пакет `ui/screens/<name>/`, `State`/`Event`/`ViewModel`/`Factory`, маршрут в `MainScreen`, при необходимости — запись в `Screen` |
| Новая настройка | `PreferencesKeys` → `SettingsState` → `SettingsDataStore` (чтение + сеттер) → `SettingsEvent` + обработчик в `SettingsViewModel` → UI |
| Новая строка | `values/`, `values-ru/`, `values-en/` + при необходимости Composable-расширение в `LocalizedEnumStrings.kt` |

Подробные пошаговые рецепты — в [RECIPES.md](RECIPES.md).
