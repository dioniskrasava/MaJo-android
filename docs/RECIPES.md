# Рецепты: как сделать типовые изменения

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Пути — относительно `MaJo-android/app/src/main/java/app/majo/`, если не указано иное.
> Рецепты описывают текущий (не идеальный) проект: где-то они сохраняют существующие паттерны, где — указывают, что паттерн лучше поменять.

---

## 0. Перед любыми правками

```bash
git status --short          # в рабочем дереве уже могут быть правки .idea/*
export JAVA_HOME=~/android-studio/jbr
```

- Проект — git-репозиторий, ветка `master` (origin `github.com/dioniskrasava/MaJo-android`). Не коммитить чужие изменения `.idea/*`.
- Сборка не запускается без `JAVA_HOME` (см. [BUILD_AND_ENVIRONMENT.md](BUILD_AND_ENVIRONMENT.md)).
- После изменений: `./gradlew :app:testDebugUnitTest` как минимум; в идеале `assembleDebug`.

---

## 1. Добавить новый экран

**Вариант А — с Hilt (рекомендуется для новых экранов).**

1. Пакет `ui/screens/<name>/`.
2. `XxxViewModel.kt`:
   ```kotlin
   @HiltViewModel
   class XxxViewModel @Inject constructor(
       private val actionRepository: ActionRepository,
       private val recordRepository: RecordRepository
   ) : ViewModel() { … }
   ```
3. `XxxState.kt` (data class состояния) — по образцу `ActionListState`.
4. `XxxScreen.kt` — `Scaffold` + `SimpleTopAppBar(title, onNavigateBack)`; состояние через `collectAsState()`.
5. Маршрут в `ui/MainScreen.kt`:
   ```kotlin
   composable("xxx") {
       val vm: XxxViewModel = hiltViewModel()
       XxxScreen(viewModel = vm, onNavigateBack = { navController.popBackStack() })
   }
   ```
6. Если экран — вкладка нижнего бара: добавить `data object Xxx : Screen("xxx", R.string.xxx_title, Icons.Filled.X)` в `ui/util/Screen.kt` **и** в `navItems` в `MainScreen`. Иначе — просто литерал строки.
7. Строки: `values/`, `values-ru/`, `values-en/`.
8. Точка входа: `navController.navigate("xxx")` из нужного места.

**Вариант Б — как в проекте (ручная фабрика).** Если нужно сохранить стиль соседних экранов:

1. `XxxViewModelFactory(private val actionRepository: ActionRepository) : ViewModelProvider.Factory` с `if (modelClass.isAssignableFrom(XxxViewModel::class.java)) XxxViewModel(actionRepository) as T else throw IllegalArgumentException(...)`.
2. В `MainScreen`: `viewModel(factory = XxxViewModelFactory(actionRepository))`.

**Чего не забыть:**

- не создавать VM внутри `NavHost` без фабрики/`hiltViewModel` — упадёт на конструкторе с параметрами;
- если экрану нужен общий `SettingsViewModel` — принять его пропсом (он уже создан в `MainActivity`);
- не добавлять `Screen.AddRecord`-подобные объекты, которые нигде не используются.

---

## 2. Добавить поле в активность или запись

Пример: добавить `note: String` в активность.

1. `domain/model/action/Action.kt` — `val note: String = ""` (дефолт обязателен, чтобы не ломать существующие вызовы `Action(...)`, которых много).
2. `data/local/ActionEntity.kt` — `val note: String = ""`.
3. `data/local/mappers/ActionMapper.kt` — в обе стороны.
4. `data/local/database/AppDatabase.kt` — `version = 5`.
5. `data/local/database/AppDatabaseInstance.kt` — добавить:
   ```kotlin
   val MIGRATION_4_5 = object : Migration(4, 5) {
       override fun migrate(database: SupportSQLiteDatabase) {
           database.execSQL("ALTER TABLE actions ADD COLUMN note TEXT NOT NULL DEFAULT ''")
       }
   }
   ```
   и зарегистрировать: `.addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)`.
6. `AddActionState` + `AddActionEvent` + `AddActionViewModel` (чтение/запись/сохранение) + `AddActionScreen` (поле).
7. `update()` уже собран через `getActionById()` + `copy(...)` (исправлено в шаге 3, см. [PITFALLS 1.1](PITFALLS_AND_TECH_DEBT.md#11-редактирование-активности-теряет-тикер-createdat-и-isactive)). Новое поле подхватится **автоматически**; но если оно редактируется формой — добавь его в `AddActionState`/`AddActionEvent` и допиши в `copy(...)`:
   ```kotlin
   val existing = repository.getActionById(s.editId) ?: return@launch
   repository.update(existing.copy(name = …, type = …, unit = …, pointsPerUnit = points, category = …, nature = s.nature, color = …))
   ```
8. Проверить `ExportData`/`ExportService` — сериализация подхватит поле автоматически.
9. Прогнать `assembleDebug` и, если есть возможность, открыть приложение поверх старой БД.

Для `RecordEntity` — та же последовательность + миграция на таблице `records`.

---

## 3. Добавить настройку

Пример: «показывать очки над ячейками матрицы».

1. `PreferencesKeys` в `data/local/datastore/SettingsDataStore.kt`:
   ```kotlin
   val SHOW_POINTS_IN_MATRIX = booleanPreferencesKey("show_points_in_matrix")
   ```
2. `SettingsState` — `val showPointsInMatrix: Boolean = false`.
3. `settingsFlow` в `SettingsDataStore` — добавить чтение с дефолтом.
4. Сеттер:
   ```kotlin
   suspend fun setShowPointsInMatrix(show: Boolean) { context.dataStore.edit { it[PreferencesKeys.SHOW_POINTS_IN_MATRIX] = show } }
   ```
5. `SettingsEvent` (в `ui/screens/settings/SettingsViewModel.kt`) — `data class ShowPointsInMatrixToggled(val show: Boolean) : SettingsEvent()` + ветка в `onEvent`.
6. UI: `SettingsSwitchItem` в `SettingsScreen` или в `MatrixSettingsScreen` (если настройка про матрицу — логичнее там).
7. Потребитель: `MatrixScreen` уже получает `useTickers`/`cellSize`/`periodType` пропсами из `MainScreen`, которые берутся из `settingsState`. Добавить аналогичный пропс.

**Осторожно:** `SettingsState` лежит в `ui/screens/settings`, но используется в `data`. Если настройка нужна в Domain — сначала вынести модель в `domain/model` (это отдельный рефакторинг).

---

## 4. Добавить/изменить строку локализации

1. Найти имя в `app/src/main/res/values/strings.xml`.
2. Добавить **во все три** файла: `values/`, `values-ru/`, `values-en/` (иначе будет «прочерк» или русский в английской локали).
3. Если строка нужна для enum — добавить Composable-функцию в `ui/util/LocalizedEnumStrings.kt`:
   ```kotlin
   @Composable fun MyEnum.toLocalizedString(): String = when (this) { … stringResource(R.string.…) }
   ```
4. Использовать `stringResource(R.string.x)` (с аргументами — `stringResource(R.string.value_hint, unit)`).
5. Не хардкодить текст в Compose (сейчас так сделано в матрице/настройках матрицы/тикерах — при правках этих экранов лучше выносить).

Проверка «не забыл ли перевод»:

```bash
cd app/src/main/res
comm -3 <(grep -o 'name="[^"]*"' values/strings.xml | sort) <(grep -o 'name="[^"]*"' values-en/strings.xml | sort)
```

---

## 5. Работа с очками и BINARY

> **Решение 2026-12-01 (вечер) — правила изменились**, см. [CONCEPT.md §8.3.2](CONCEPT.md#832-что-изменилось-в-правилах-очков). Новое правило:
> - полезное/нейтральное: `v × pointsPerUnit`;
> - вредное: минус даёт природа, `pointsPerUnit` вводится положительным;
> - `BINARY` «Нет»: **0 очков** (не `−pointsPerUnit`);
> - редактирование записи пересчитывается по **снимку** коэффициента в самой записи.
> Всё это должно жить в одном месте — `PointsCalculator`, который сейчас не используется.

Текущее поведение (см. [DATA_AND_STORAGE §5](DATA_AND_STORAGE.md#5-правила-расчёта-очков)):

- `value` для BINARY: `1.0` — «Да», `-1.0` — «Нет»;
- очки = `value * pointsPerUnit` в `AddRecordViewModel.calculatePoints()` и в `MainScreen.onAddBinaryRecord`;
- `PointsCalculator` **не используется** (и считает BINARY иначе).

Если нужно поменять правило:

1. Определиться с единственным источником: `PointsCalculator` (правильный путь) или VM.
2. Заменить вызовы в `AddRecordViewModel` и `MainScreen.onAddBinaryRecord` на `PointsCalculator.calculatePoints(action, value)`.
3. Переписать `PointsCalculatorTest`: покрыть «Да»/«Нет»/0/отрицательные/дробные для всех четырёх типов.
4. Решить, пересчитывать ли `totalPoints` у существующих записей (сейчас это кэш; при смене семантики старые данные станут несогласованными).
5. Помнить, что матрица считает сумму `totalPoints`, а статистика — сумму по всем записям; отрицательные значения уменьшают итоги.

---

## 6. Удалить активность вместе с записями

> **Решение 2026-12-01 (вечер):** каскадного удаления не будет. Активность с записями жёстко не удаляется — только архив через таблицу периодов (см. §6a). Каскад допустим только как осознанное «удалить всё навсегда» с двойным подтверждением, и не в первой версии.

---

## 6a. Архив активности через периоды жизни (решение 2026-12-01, вечер) — ✅ реализовано (шаг 5)

**Как это устроено в коде сейчас:**

- статус активности для UI — `ActionWithStatus.activeNow` (`EXISTS(… action_periods.to IS NULL)`);
  `Action.isActive` при чтении заполняется из него, колонка `actions.isActive` — только зеркало;
- `ActionRepository.insert` открывает первый период в транзакции с вставкой;
- `archive(id)` / `unarchive(id)` — закрыть открытый период «сейчас» / открыть новый (второй открытый не создаётся);
- `delete(id)` возвращает `DeleteResult` и не удаляет активность с записями;
- матрица и тикеры читают `getActiveActions()`; журнал/логи/статистика — `getActions()`;
- правила для UI — `domain/model/action/ActionArchive.kt` + `ActionArchiveTest`.

Ниже — исходная постановка, оставлена как объяснение «почему так».

Решено вести **несколько периодов** «ушла/вернулась», а не одну дату архивации ([CONCEPT.md §8.3, п. 20](CONCEPT.md#83-второй-раунд-вопросов-2026-12-01-вечер)).

1. Новая таблица, например:
   ```kotlin
   @Entity(tableName = "action_periods")
   data class ActionPeriodEntity(
       @PrimaryKey(autoGenerate = true) val id: Long = 0,
       val activityId: Long,
       val from: Long,
       val to: Long?   // null = активность живёт сейчас
   )
   ```
2. «Убрать в архив» = закрыть открытый период (`to = now`). «Вернуть» = открыть новый период (`from = now, to = null`).
3. «Активность сейчас активна» = существует период с `to IS NULL`. Это же условие фильтрует выбор активности при вводе записи.
4. Архивные активности **скрыть из матрицы** (`MatrixViewModel` фильтрует по открытому периоду), но показывать в журнале/логах/статистике с пометкой.
5. Записи для архивной активности добавлять разрешено (решение п. 21) — ограничивать по периоду **не нужно**, это осознанно.
6. «Дни без» считать только внутри периодов жизни активности, иначе архив превратит счётчик в бесконечность (уточнение п. 37).
7. Жёсткое удаление из `ActionDao.delete` вызывать только если у активности нет записей; иначе показывать «удалить нельзя — отправьте в архив». **Реализовано (шаг 5):** `ActionRepository.delete` возвращает `DeleteResult` и сам не пропускает непустую активность; `archive`/`unarchive` — в том же репозитории, статус для UI — по открытому периоду (`ActionWithStatus.activeNow`).

---

## 7. Удалить все записи (задача из DEVLEARNLOG от 27.06.2026)

> **Решение 2026-12-01 (вечер):** кнопка будет **скрытой и только в debug-сборке** ([CONCEPT.md §8.3, п. 34](CONCEPT.md#83-второй-раунд-вопросов-2026-12-01-вечер)), а не обычный пункт настроек. Два подтверждения при этом всё равно нужны.

1. `RecordDao`: `@Query("DELETE FROM records") suspend fun deleteAllRecords()`.
2. `RecordRepository` + `RecordRepositoryImpl`: `suspend fun deleteAllRecords()`.
3. `LogsViewModel` (или настройки — «Управление данными»): функция с подтверждением.
4. UI: кнопка в «Логах»/настройках + `AlertDialog` с явным предупреждением; в идеале — двойное подтверждение (как просит автор в логе).
5. После удаления Flow из Room сам обновит журнал/матрицу/статистику.

---

## 8. Изменить структуру базы (миграция)

> **Решение 2026-12-01 (вечер):** миграции **остаются**, отказ от них отменён ([CONCEPT.md §8.3, п. 28](CONCEPT.md#83-второй-раунд-вопросов-2026-12-01-вечер)). `fallbackToDestructiveMigration()` не внедрять. Путь «пересоздать базу» оставлен ниже как исторический — он больше не выбран.

### Основной путь — классическая миграция

1. `AppDatabase` — `version = N+1`.
2. В `AppDatabaseInstance` — объект `Migration(N, N+1)` с `execSQL`.
3. Зарегистрировать в `addMigrations(...)`.
4. Если меняется структура существующей таблицы — SQLite не умеет `ALTER COLUMN`; Room-путь: создать `_new`-таблицу, скопировать, удалить старую, переименовать.
5. Добавить `DEFAULT` для новых NOT NULL колонок, чтобы старые строки прошли миграцию.
6. Если добавляется колонка, которая должна быть заполнена текущими данными (например, копия названия активности в записи), после `ALTER TABLE` выполнить `UPDATE records SET actionName = (SELECT name FROM actions WHERE id = records.activityId)`.
7. Тест миграции: без `room.schemaLocation` автотестов нет — можно вручную проверить на копии БД (`adb shell run-as app.majo` или через `Room.inMemoryDatabaseBuilder` + `MigrationTestHelper` после включения schema export).

---

## 9. Работа с датами

- «Начало дня» — `Long.atStartOfDay()` (`ui/util/DateUtils.kt`), `Calendar` в поясе устройства.
- Диапазон дня: `start..start + TimeUnit.DAYS.toMillis(1) - 1` (используется в `RecordListViewModel` и матрице).
- Периоды матрицы — `MatrixViewModel.getStartOfCurrentPeriod/addPeriod/getEndOfPeriod`:
  - `MONTH`: 1-е число 00:00 → последний день 23:59:59.999;
  - `WEEK_CALENDAR`: понедельник (локаль `Calendar.MONDAY`) → +7 дней;
  - `WEEK_ROLLING`: сегодня − 6 дней → +7 дней.
- **Риски:** арифметика в миллисекундах не учитывает DST и смену пояса; `DatePicker` отдаёт UTC-millis; `SimpleDateFormat` с `Locale("ru")` игнорирует язык приложения.
- Если добавляешь новую периодичность — не дублируй `Calendar`-код, вынеси в `domain` или `ui/util`.

---

## 10. Добавить зависимость

1. `gradle/libs.versions.toml`: `[versions] x = "1.2.3"`, `[libraries] name = { group = "...", name = "...", version.ref = "x" }`.
2. `app/build.gradle.kts`: `implementation(libs.name)` (или `kapt(libs.name)` для процессоров).
3. Если библиотека конфликтует с javapoet/Room/Hilt — учесть существующие форсы в `configurations.all`/`configurations.kapt` и корневом `buildscript`.
4. Прогнать `./gradlew :app:dependencies --configuration debugRuntimeClasspath` для проверки резолва.

Перед добавлением новой библиотеки — проверить, нет ли уже подходящей: в проекте **уже подключены и не используются** firebase-perf, media3-effect, sceneform rendering (см. PITFALLS §3.2).

---

## 11. Навигация: типовые задачи

| Задача | Как |
|---|---|
| Открыть экран с параметром | `navController.navigate("edit_record/$id")`; маршрут объявить с `navArgument("recordId"){ type = NavType.LongType }` |
| Опциональный параметр | query-стиль `"add_record?selectedDate={selectedDate}&activityId={activityId}"` с `defaultValue` |
| Вернуться назад | `navController.popBackStack()` |
| Переключить вкладку без роста стека | `navigate(route) { popUpTo(startDestination){saveState=true}; launchSingleTop=true; restoreState=true }` |
| Открыть экран из VM | **не делать**; вернуть событие/флаг в состояние и обработать в `LaunchedEffect` (сейчас `isSaved` обрабатывается прямо в композиции) |

---

## 12. Добавить ViewModel через Hilt (миграция с фабрики)

1. `@HiltViewModel class XxxViewModel @Inject constructor(...) : ViewModel()`.
2. Удалить `XxxViewModelFactory.kt`.
3. В `MainScreen` заменить `viewModel(factory = …)` на `hiltViewModel()`.
4. Убедиться, что все зависимости VM есть в Hilt-графе (`RepositoryModule`, `DatabaseModule`, `DataStoreModule`).
5. `hilt-navigation-compose` уже подключён (`libs.hilt.navigation.compose`).

---

## 13. Чек-лист ревью перед коммитом

- [ ] Изменения в `domain` не тянут Android/Room.
- [ ] Если менялась схема — поднята версия и есть миграция, зарегистрированная в `AppDatabaseInstance`.
- [ ] Если добавлено поле в модель — обновлены Entity, оба маппера; для редактируемого формой поля — `AddActionState`/`AddActionEvent` + `copy(...)` в `update()` (сам `update()` теперь через `copy`, поэтому новые поля не теряются).
- [ ] Новые строки есть в `values/`, `values-ru/`, `values-en/`.
- [ ] Нет нового хардкода русского в Compose.
- [ ] Нет `collectAsState()` внутри условий/циклов.
- [ ] `LaunchedEffect`/навигация — не в теле композиции без эффекта.
- [ ] `./gradlew :app:testDebugUnitTest` проходит (или явно отмечено, почему не запускалось).
- [ ] `git status` не содержит случайных `.idea/*`, `local.properties`, `build/`.
- [ ] Коммит-сообщение в стиле репозитория: `feat(scope): …`, `refactor: …`, `docs: …` (см. `git log`).
