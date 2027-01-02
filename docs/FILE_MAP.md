# Карта файлов MaJo-android

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02 + шаг 10 (редактируемые категории) в рабочем дереве, дата сверки 2027-01-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Пути даны относительно `MaJo-android/`. Строк кода в `app/src/main/java`: 75 файлов, ~6 366 строк.

Документ отвечает на вопрос «где это живёт». Если нужен смысл — см. [ARCHITECTURE.md](ARCHITECTURE.md), [SCREENS.md](SCREENS.md), [DATA_AND_STORAGE.md](DATA_AND_STORAGE.md).

---

## 1. Корень репозитория

| Файл | Назначение |
|---|---|
| `build.gradle.kts` | Корневой build-скрипт: объявляет плагины `apply false`, форсит `javapoet:1.13.0` в `buildscript`. |
| `settings.gradle.kts` | `rootProject.name = "MaJo-android"`, `include(":app")`, репозитории Google/MavenCentral, `FAIL_ON_PROJECT_REPOS`. |
| `gradle/libs.versions.toml` | Единый каталог версий и зависимостей (AGP 9.2.1, Kotlin 2.2.10, Room 2.7.0, Hilt 2.56 и т.д.). |
| `gradle/wrapper/gradle-wrapper.properties` | Gradle 9.4.1, `networkTimeout=10000`. |
| `gradle.properties` | JVM args (2 ГБ), AndroidX, `kotlin.code.style=official`, набор экспериментальных `android.*` флагов (см. BUILD_AND_ENVIRONMENT). |
| `local.properties` | `sdk.dir=/home/ivan/Android/Sdk`. **Не в git**, машинно-зависимый. |
| `.gitignore` | Игнорирует `.gradle`, `local.properties`, `/build`, `.idea/caches`, `*.iml`. |
| `README.md` | Концепция продукта, манифест, целевая архитектура, roadmap, лицензия MIT. |
| `DEVLEARNLOG.md` | Дневник разработки: блоки «WHAT TO DO / WHAT IS DONE / LEARN» по датам. Здесь живут идеи, баги и учебные вопросы автора. |
| `gradlew` / `gradlew.bat` | Wrapper-скрипты. |

## 2. Модуль `:app`

| Файл | Назначение |
|---|---|
| `app/build.gradle.kts` | Конфигурация модуля: namespace/appId `app.majo`, minSdk 24, compileSdk/targetSdk 36, JVM 11, compose, kapt, Hilt, Room, все зависимости. |
| `app/proguard-rules.pro` | Пустой шаблон; `isMinifyEnabled = false`, правила фактически не применяются. |
| `app/src/main/AndroidManifest.xml` | Одна Activity `MainActivity` (launcher), `android:name=".MaJoApplication"`, `allowBackup=true`, backup-rules. Разрешений нет. |

## 3. Точка входа (`app/majo/`)

| Файл | Назначение |
|---|---|
| `MaJoApplication.kt` | `@HiltAndroidApp` — корень DI-графа. Больше ничего не делает. |
| `MainActivity.kt` | Единственная Activity. `@AndroidEntryPoint`; инжектит `ActionRepository`, `RecordRepository`, `SettingsDataStore`; читает язык из DataStore, вызывает `applyLocale`, создаёт `SettingsViewModel` (через фабрику) и `SharedRecordsViewModel`, оборачивает всё в `MaJoTheme` → `MainScreen`. Здесь же extension `Context.findActivity()` и `Context.applyLocale()` (устаревший API). |

## 4. Слой `domain` — 14 файлов

### 4.1. Модели

| Файл | Назначение |
|---|---|
| `domain/model/action/Action.kt` | Доменная модель активности: `id, name, type, unit, pointsPerUnit, category, isActive, createdAt, color, ticker, nature, sortOrder, isDaily, dailyMinValue`. `isActive` при чтении вычисляется по открытому периоду. `@Serializable`. |
| `domain/model/action/ActionArchive.kt` | Правила архива для UI: `ActionListTab` (Активные/Архив), `Action.isSelectableForRecord(showArchived)`, `Action.isArchivedMarkerNeeded()`. Покрыто `ActionArchiveTest`. |
| `domain/model/action/DailyProgress.kt` | Правила «Обязательного на сегодня» (шаг 8): `DailyStatus` (`NOT_DONE/PARTIAL/DONE`), `Action.isRequiredToday()` (ежедневная, не вредная, не архивная), `Action.dailyStatus(done)` (сумма дня против минимума; `BINARY` без порога), `dailyProgress(actions, records)` → список `DailyProgress` (у `BINARY` берётся «Да», а не сумма). Чистые функции, покрыты `DailyProgressTest` (21). |
| `domain/model/action/ActionOrder.kt` | Ручная сортировка (шаг 7): `mergeVisibleOrder(allIds, newVisibleOrder)` вливает порядок видимых карточек в общий, скрытые остаются на местах. Чистая функция, покрыта `ActionOrderTest` (6). |
| `domain/model/action/DeleteResult.kt` | Результат удаления активности: `Deleted` или `Blocked(DeleteBlockedReason(recordsCount))`. |
| `domain/model/action/ActionType.kt` | Enum `DISTANCE / TIME / COUNT / BINARY`. |
| `domain/model/action/UnitType.kt` | Enum `NONE / KM / METER / MINUTE / HOUR / REPETITION`. |
| `domain/model/action/Category.kt` | Категория активности (решение №33): `id, name, color`. Строки таблицы `categories`; имя — связь с `Action.category`. |
| `domain/model/action/ActionColors.kt` | `ActionColors.availableColors` — 12 строковых имён цветов палитры. |
| `domain/model/action/PeriodSummary.kt` | Модель агрегата за период (`startTimestamp, endTimestamp, totalPoints, pointsByActivity`). **Нигде не используется** — задел на статистику. |
| `domain/model/ActionTypeUnitMapper.kt` | `object`, маппинг `ActionType → List<UnitType>` (TIME→HOUR/MINUTE, DISTANCE→KM/METER, COUNT→REPETITION, BINARY→пусто). Валидация формы активности. |
| `domain/model/record/ActionRecord.kt` | Доменная запись: `id, activityId, value, timestamp, totalPoints` (очки кэшируются). `@Serializable`. |
| `domain/model/ExportData.kt` | `ExportData(actions, records)` — конверт для JSON-экспорта. |
| `domain/model/UserSettings.kt` | Модель настроек (`darkTheme`, `notificationsEnabled`). **Не используется**: реальные настройки живут в `ui/screens/settings/SettingsState`. |

### 4.2. Контракты репозиториев

| Файл | Назначение |
|---|---|
| `domain/repository/ActionRepository.kt` | `getActions()` (все), `getActiveActions()` (живые), `getActionById`, `insert` (открывает первый период, ставит `sortOrder = MAX + 1`), `update`, `archive(id)`, `unarchive(id)`, `delete(id): DeleteResult`, `getAllActionsSync()`, `reorder(orderedIds)` (перенумерация в транзакции, шаг 7). |
| `domain/repository/RecordRepository.kt` | `getRecordsForActivity`, `getRecordsForPeriod(start,end)`, `getRecordById`, `insert`, `update`, `delete`, `getAllRecords`, `getAllRecordsSync`. |

### 4.3. Сервисы

| Файл | Назначение |
|---|---|
| `domain/service/PointsCalculator.kt` | Единственный источник правил очков: `calculatePoints(action, value)` (вредное в минус, «Нет» = 0) и `calculatePoints(record, value)` по снимку записи. Вызывается из `AddRecordViewModel` и `MainScreen`. Покрыт 16 тестами. |
| `domain/service/HappenedValue.kt` | Разбор поля «Сколько» у кнопки «Случилось»: пусто = одно событие (`1.0`), `> 0` — как есть, иначе `null` (сохранять нечего). Общая функция для экрана записи и диалога матрицы; покрыта `HappenedValueTest`. |
| `domain/service/ExportService.kt` | `object`, сериализует `ExportData` в pretty-print JSON (`kotlinx.serialization`). Импорта нет. |

## 5. Слой `data` — 14 файлов

| Файл | Назначение |
|---|---|
| `data/local/ActionEntity.kt` | Room-сущность таблицы `actions`; enum-поля хранятся строками; `id` autoGenerate. `category` — имя строки из `categories` (шаг 10). |
| `data/local/CategoryEntity.kt` | Room-сущность таблицы `categories` (шаг 10): `id`, `name` (UNIQUE), `color`. |
| `data/local/RecordEntity.kt` | Room-сущность таблицы `records`; хранит снимок полей активности (`actionName`, `actionUnit`, `nature`, `pointsPerUnit`), индексы по `timestamp` и `activityId`. |
| `data/local/ActionPeriodEntity.kt` | Room-сущность таблицы `action_periods` (периоды жизни активности, `to IS NULL` = активна сейчас). |
| `data/local/dao/ActionPeriodDao.kt` | `getPeriods(activityId)` (Flow), `getOpenPeriod`, `getPeriodsSync`, `getAllSync`, `insert`, `closeOpenPeriod(activityId, to)`, `deleteForActivity`. |
| `data/local/dao/CategoryDao.kt` | `getAll()` (Flow), `getById`, `countByName`, `countActions(name)` (проверка №36), `insert`, `update`, `delete`, `renameActions(old, new)` (каскадное переименование). |
| `data/local/dao/ActionDao.kt` | `getActions()` → `Flow<List<ActionWithStatus>>` (все + `activeNow` по открытому периоду), `getActiveActions()`, `getById`, `insert`, `update`, `delete(id)`, `setActiveFlag`, `getAllActionsSync()`, `setSortOrder(id, sortOrder)`, `getMaxSortOrder()`. Все чтения списков — `ORDER BY sortOrder ASC, createdAt DESC`. |
| `data/local/ActionWithStatus.kt` | `ActionEntity` + `activeNow: Boolean` (`EXISTS(… to IS NULL)`); маппер кладёт его в `Action.isActive`. |
| `data/local/dao/RecordDao.kt` | `getByActivityId`, `getForPeriod(start,end)`, `getById`, `insert`, `update`, `delete(id)`, `getAllRecords`, `getAllRecordsSync`. Удаления всех записей нет. |
| `data/local/database/AppDatabase.kt` | `@Database(entities=[ActionEntity, RecordEntity, ActionPeriodEntity, NoteListEntity, NoteEntity, CategoryEntity], version = 9)`, абстрактные `actionDao()`, `recordDao()`, `actionPeriodDao()`, `noteDao()`, `noteListDao()`, `categoryDao()`. |
| `data/local/database/AppDatabaseInstance.kt` | Синглтон `object` с double-checked locking; собирает `Room.databaseBuilder("majo_database")`; здесь `MIGRATION_2_3` (колонка `color`), `MIGRATION_3_4` (колонка `ticker`), `MIGRATION_4_5` (исполняет `Migration4To5.statements`), `MIGRATION_5_6`…`MIGRATION_7_8` и `MIGRATION_8_9` (исполняет `Migration8To9.statements`). |
| `data/local/database/Migration4To5.kt` | SQL миграции 4 → 5 списком строк; вынесен, чтобы тот же SQL прогонялся JVM-тестом без эмулятора. |
| `data/local/database/Migration8To9.kt` | SQL миграции 8 → 9 (шаг 10): таблица `categories`, стартовый набор, перевод `actions.category` с имён enum; тот же приём — JVM-тест прогоняет `statements`. |
| `data/repository/ActionPeriodRepositoryImpl.kt` | Реализация `ActionPeriodRepository` через `ActionPeriodDao`. |
| `data/local/mappers/ActionMapper.kt` | `ActionEntity.toDomain()` / `Action.toEntity()`; `valueOf` для enum-полей (`type`, `unit`, `nature`), `category` — строка как есть. |
| `data/local/mappers/RecordMapper.kt` | `RecordEntity.toDomain()` / `ActionRecord.toEntity()`. |
| `data/repository/ActionRepositoryImpl.kt` | Реализация `ActionRepository` через `ActionDao` + `CategoryDao` + мапперы; `@Inject constructor(dao, …, categoryDao)`. Категории: `getCategories`, `addCategory`, `updateCategory` (каскад в транзакции), `deleteCategory` (только пустых). |
| `data/repository/RecordRepositoryImpl.kt` | Реализация `RecordRepository` через `RecordDao`. |
| `data/local/datastore/SettingsDataStore.kt` | `preferencesDataStore("majo_settings")`, `object PreferencesKeys`, класс `SettingsDataStore`: `settingsFlow: Flow<SettingsState>` + сеттеры ключей. Зависит от `ui.screens.settings.SettingsState` (нарушение направления зависимостей). |

## 6. Слой `di` — 3 файла

| Файл | Назначение |
|---|---|
| `di/DatabaseModule.kt` | `@Provides @Singleton AppDatabase` (через `AppDatabaseInstance`), `ActionDao`, `RecordDao`, `ActionPeriodDao`, `NoteDao`, `NoteListDao`, `CategoryDao`. |
| `di/DataStoreModule.kt` | `@Provides @Singleton SettingsDataStore(context)`. |
| `di/RepositoryModule.kt` | `@Binds @Singleton` для `ActionRepositoryImpl → ActionRepository`, `RecordRepositoryImpl → RecordRepository`. |

## 7. Слой `ui` — 48 файлов

### 7.1. Каркас и навигация

| Файл | Назначение |
|---|---|
| `ui/MainScreen.kt` | Application Shell: `Scaffold` + `BottomAppBar` (4 вкладки) + FAB «добавить запись»; весь `NavHost` с 14 маршрутами; здесь же колбэк `onAddBinaryRecord` и ручное создание большинства VM через фабрики. |
| `ui/util/Screen.kt` | `sealed class Screen(route, titleRes, icon)`: `Records`, `Activities`, `AddRecord`, `AddActivity`, `Settings`, `Logs`, `Statistics`, `Categories` + `withArgs()`. На практике в `navItems` используются 4, `AddRecord`/`AddActivity` объявлены но не используются. |
| `ui/util/DateUtils.kt` | `Long.atStartOfDay()` через `Calendar` — единственный общий хелпер дат. |
| `ui/util/LocalizedEnumStrings.kt` | Composable-расширения `ActionType/ActionNature/NatureFilter/UnitType.toLocalizedString()` → `stringResource`. Категории не локализуются — их имена данные из `categories` (шаг 10). |

### 7.2. Общие компоненты

| Файл | Назначение |
|---|---|
| `ui/components/ActionCard.kt` | Карточка активности (иконка по типу, название, тип•единица, очки/единицу, `CategoryChip`); `getActionIcon(type)`; превью. |
| `ui/components/DailyRequiredCard.kt` | Блок «Обязательное на сегодня» в журнале (шаг 8): заголовок + «N из M» + пункты с тремя состояниями (галочка/часы/кружок, цвет и слово), клик ведёт в запись за день. |
| `ui/components/NatureFilterRow.kt` | Общий фильтр природы (`FilterChip`-ряд, прокручивается) + Composable-расширения `NatureFilter.emptyActivitiesText()/emptyRecordsText()/emptyRecordsForDayText()` для пустых состояний. |
| `ui/common/SimpleTopAppBar.kt` | TopAppBar с кнопкой «назад» и слотом `actions`. |
| `ui/common/NumberInput.kt` | `OutlinedTextField` с regex-фильтром ввода числа. |
| `ui/shared/SharedRecordsViewModel.kt` | Хранит «текущий день» между экранами (`currentDayStartMs: StateFlow<Long>`). |

### 7.3. Тема

| Файл | Назначение |
|---|---|
| `ui/theme/Theme.kt` | `MaJoTheme(settingsViewModel)` — реактивная тема из `SettingsState`; `createColorScheme(isDark, accent)`: Purple/Blue/Green/Red × light/dark; `SideEffect` красит status bar. |
| `ui/theme/Color.kt` | Палитры: `PurpleLight/Dark`, `BlueLight/Dark`, `GreenLight/Dark`, `RedLight/Dark`, набор `*500/*200`; `getColorByName(name, isLight)` для цветов активностей; неиспользуемая `DarkColorScheme`. |
| `ui/theme/Type.kt` | `Typography` с переопределённым `bodyLarge`. |

### 7.4. Экраны (по пакетам)

| Пакет | Файлы | Назначение |
|---|---|---|
| `ui/screens/record_list/` | `RecordListScreen.kt`, `RecordListViewModel.kt` | Главный экран «Журнал»: навигация по дням, сумма за день, блок «Обязательное на сегодня» (шаг 8), фильтр природы, список записей, меню (Логи/Матрица). VM `@HiltViewModel`; отдаёт `recordsWithActivities`, `currentDayStartMs`, `dailyActions`, `dayRecords`. |
| `ui/screens/action_list/` | `ActionListScreen.kt`, `ActionListViewModel.kt`, `ActionListState.kt`, `ActionListEvent.kt`, `ActionListViewModelFactory.kt`, `ActivityReorderList.kt`, `ActionReorderState.kt` | Список активностей + кнопка «добавить» + ручная сортировка drag-and-drop (шаг 7). `ActionListEvent` объявлен, но `onEvent` из UI не вызывается. |
| `ui/screens/add_action/` | `AddActionScreen.kt`, `AddActionViewModel.kt`, `AddActionState.kt`, `AddActionEvent.kt`, `AddActionViewModelFactory.kt` | Форма создания/редактирования активности; здесь же общий `DropdownField<T>` и `ColorPicker` (их импортируют Settings и MatrixSettings). |
| `ui/screens/add_record/` | `AddRecordScreen.kt`, `AddRecordViewModel.kt`, `AddRecordViewModelFactory.kt` | Форма записи: выбор активности, число или «Да/Нет», дата, время, предпросмотр очков, сохранение/обновление/удаление. |
| `ui/screens/logs/` | `LogsScreen.kt`, `LogsViewModel.kt`, `LogsViewModelFactory.kt` | Плоский список всех записей с заголовками по дням (`LogListItem.Header/Item`). |
| `ui/screens/matrix/` | `MatrixScreen.kt`, `MatrixCells.kt`, `MatrixDayRecordsDialog.kt`, `MatrixViewModel.kt`, `MatrixViewModelFactory.kt` | Матрица «активности × дни»: период (месяц/неделя), прокрутка, цвет ячейки, диалог бинарной записи и диалог «Записи за день» (шаг 6). |
| `ui/screens/matrix_setting/` | `MatrixSettingsScreen.kt` | Настройки матрицы: тикеры, тип периода, размер ячейки (`SettingsSliderItemInt`). Строки захардкожены. |
| `ui/screens/ticker_setting/` | `TickerSettingsScreen.kt`, `TickerSettingsViewModel.kt`, `TickerSettingsViewModelFactory.kt` | Массовое редактирование тикеров активностей. |
| `ui/screens/settings/` | `SettingsScreen.kt`, `SettingsViewModel.kt`, `SettingsState.kt`, `SettingsViewModelFactory.kt` | Настройки: язык, акцент, тёмная тема, цвета активностей, прозрачность, экспорт JSON, ссылка на справку. `SettingsEvent` объявлен здесь же. |
| `ui/screens/statistics/` | `StatisticsScreen.kt`, `StatisticsViewModel.kt`, `StatisticsState.kt` | Дашборд: всего очков/месяц/7 дней, число записей, топ-5 активностей, разбивка по категориям. VM `@HiltViewModel`. |
| `ui/screens/categories/` | `CategoriesScreen.kt`, `CategoriesViewModel.kt`, `CategoriesState.kt` | Экран «Категории» (шаг 10): список, добавление, переименование/цвет, удаление только пустых. Фабрика VM — в файле VM. |
| `ui/screens/help_topics/` | `HelpTopicsScreen.kt`, `HelpDetailScreen.kt` | Список тем справки и экран статьи; картинки закомментированы (`null`). |

## 8. Ресурсы (`app/src/main/res`)

| Путь | Назначение |
|---|---|
| `values/strings.xml` | **Русский** текст (дефолтная локаль), 93 строки. |
| `values-ru/strings.xml` | Дубль русского (отличается только финальным переводом строки). |
| `values-en/strings.xml` | Английский, но строки 41, 70–95 остались русскими (см. PITFALLS). |
| `values/colors.xml` | Стандартные шаблонные цвета Compose; в коде не используются. |
| `values/themes.xml` | `Theme.MaJoandroid` на `android:Theme.Material.Light.NoActionBar` (только для манифеста). |
| `values/ic_launcher_background.xml` | Цвет фона иконки. |
| `drawable/help_*.xml`, `drawable/ic_launcher_*.xml` | Векторные справки (не подключены) и иконки лаунчера. |
| `mipmap-*/ic_launcher*.webp` | Растровые иконки лаунчера. |
| `xml/backup_rules.xml`, `xml/data_extraction_rules.xml` | Пустые шаблоны backup-правил при `allowBackup=true`. |

## 9. Тесты

| Файл | Назначение |
|---|---|
| `app/src/test/.../PointsCalculatorTest.kt` | 16 тестов: полезное/нейтральное/вредное × BINARY/числовые, «Нет» = 0, ноль очков, ноль значения, расчёт по снимку. |
| `app/src/test/.../HappenedValueTest.kt` | 4 теста: пустое поле = 1 событие, положительные числа, ноль/отрицательные и нечисловой ввод отбрасываются. |
| `app/src/test/.../Migration4To5Test.kt` | Тест миграции 4 → 5 на настоящей SQLite: данные, снимок, периоды, сверка структуры с `5.json`. |
| `app/src/test/.../Migration8To9Test.kt` | Тест миграции 8 → 9: таблица `categories`, стартовый набор, перевод имён enum, сверка структуры с `9.json`. |
| `app/src/test/.../ActionArchiveTest.kt` | Правила архива для UI: вкладки, доступность архивной для записи, пометка в истории. |
| `app/src/test/.../ExampleUnitTest.kt` | Шаблонный `2 + 2`. |
| `app/src/androidTest/.../ExampleInstrumentedTest.kt` | Шаблонная проверка packageName. |

Тестов на Room/DAO, ViewModel, мапперы, матрицу и экспорт нет.

## 10. IDE / прочее

| Путь | Комментарий |
|---|---|
| `.idea/*` | Конфигурация Android Studio; 4 файла изменены локально (не входит в наши правки). |
| `.gradle/` | Кэш Gradle проекта (игнорируется). |
| `app/build/` | Отсутствует — проект в текущем окружении не собирался. |
