# Данные, хранение и правила расчёта

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02 + шаг 10 в рабочем дереве, дата сверки 2027-01-02; схема v5 и миграция 4 → 5, единый расчёт очков, природа в форме активности, общий фильтр, архив на периодах (шаги 1–5), список записей дня в матрице (шаг 6), ручная сортировка (шаг 7), «Обязательное на сегодня» (шаг 8) — до шага 10 схема не менялась, `isDaily`/`dailyMinValue` теперь редактируются формой.
> Дополнено 2027-01-02 (шаг 10, рабочее дерево): схема **v9** — таблица `categories`, `Action.category` теперь строка-имя (enum `ActionCategory` удалён), миграция 8 → 9.
> Дополнено 2026-12-02 (шаг 5, коммит `0c6a652`): архив на периодах — статус читается из `action_periods`, удаление только пустой активности.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево).
> Пути — относительно `MaJo-android/app/src/main/java/app/majo/`.

Два хранилища: **Room** (`majo_database`) для активностей и записей, **Preferences DataStore** (`majo_settings`) для настроек. Облака и синхронизации нет.

---

## 1. Room: схема

### 1.1. Таблица `actions` (`ActionEntity`)

| Колонка | Kotlin-тип | SQLite-тип | Ограничения | Комментарий |
|---|---|---|---|---|
| `id` | `Long` | INTEGER | PK, `autoGenerate = true` | 0 до вставки |
| `name` | `String` | TEXT | NOT NULL | |
| `type` | `String` | TEXT | NOT NULL | `ActionType.name`: `DISTANCE/TIME/COUNT/BINARY` |
| `unit` | `String` | TEXT | NOT NULL | `UnitType.name`: `NONE/KM/METER/MINUTE/HOUR/REPETITION` |
| `pointsPerUnit` | `Double` | REAL | NOT NULL | может быть 0 (валидация `>= 0`) |
| `category` | `String` | TEXT | NOT NULL | `ActionCategory.name` |
| `isActive` | `Boolean` | INTEGER | NOT NULL | **зеркало** статуса архива; источник истины — открытый период в `action_periods`. Читается только через `ActionWithStatus.activeNow` |
| `createdAt` | `Long` | INTEGER | NOT NULL | millis; задаётся в модели по умолчанию |
| `color` | `String` | TEXT | NOT NULL, DEFAULT `'Purple'` | добавлена в v3 |
| `ticker` | `String` | TEXT | NOT NULL, DEFAULT `''` | добавлена в v4 |
| `nature` | `String` | TEXT | NOT NULL, DEFAULT `'NEUTRAL'` | `ActionNature.name`: `USEFUL/NEUTRAL/HARMFUL`; добавлена в v5 |
| `sortOrder` | `Int` | INTEGER | NOT NULL, DEFAULT `0` | ручная сортировка, меньше — выше; добавлена в v5 |
| `isDaily` | `Boolean` | INTEGER | NOT NULL, DEFAULT `0` | «ежедневная» для блока «обязательное на сегодня» (шаг 8, редактируется формой); в блок попадает только не вредная и не архивная активность; добавлена в v5 |
| `dailyMinValue` | `Double?` | REAL | NULL | минимум для «выполнено»; сравнивается с **суммой записей дня**; `null` = порога нет; для `BINARY` не используется; добавлена в v5 |

Эквивалент DDL (как его создаёт Room, ориентировочно):

```sql
CREATE TABLE IF NOT EXISTS `actions` (
  `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  `name` TEXT NOT NULL,
  `type` TEXT NOT NULL,
  `unit` TEXT NOT NULL,
  `pointsPerUnit` REAL NOT NULL,
  `category` TEXT NOT NULL,
  `isActive` INTEGER NOT NULL,
  `createdAt` INTEGER NOT NULL,
  `color` TEXT NOT NULL,
  `ticker` TEXT NOT NULL,
  `nature` TEXT NOT NULL DEFAULT 'NEUTRAL',
  `sortOrder` INTEGER NOT NULL DEFAULT 0,
  `isDaily` INTEGER NOT NULL DEFAULT 0,
  `dailyMinValue` REAL
);
```

### 1.2. Таблица `records` (`RecordEntity`)

| Колонка | Тип | Ограничения | Комментарий |
|---|---|---|---|
| `id` | `Long` | PK, autoGenerate | |
| `activityId` | `Long` | NOT NULL | логическая ссылка на `actions.id`, **без FK** |
| `value` | `Double` | NOT NULL | км/минуты/повторы; для BINARY `1.0` (Да) или `-1.0` (Нет) |
| `timestamp` | `Long` | NOT NULL | millis, обычно начало дня + время |
| `totalPoints` | `Double` | NOT NULL | **кэш** очков на момент записи; может быть отрицательным |
| `actionName` | `String` | NOT NULL, DEFAULT `''` | снимок названия активности; добавлена в v5 |
| `actionUnit` | `String` | NOT NULL, DEFAULT `'NONE'` | снимок `UnitType.name`; добавлена в v5 |
| `nature` | `String` | NOT NULL, DEFAULT `'NEUTRAL'` | снимок природы; добавлена в v5 |
| `pointsPerUnit` | `Double` | NOT NULL, DEFAULT `0` | снимок очков за единицу; добавлена в v5 |

```sql
CREATE TABLE IF NOT EXISTS `records` (
  `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  `activityId` INTEGER NOT NULL,
  `value` REAL NOT NULL,
  `timestamp` INTEGER NOT NULL,
  `totalPoints` REAL NOT NULL,
  `actionName` TEXT NOT NULL DEFAULT '',
  `actionUnit` TEXT NOT NULL DEFAULT 'NONE',
  `nature` TEXT NOT NULL DEFAULT 'NEUTRAL',
  `pointsPerUnit` REAL NOT NULL DEFAULT 0
);
```

### 1.3. Чего в схеме нет

- **Нет FOREIGN KEY** `records.activityId → actions.id` и, соответственно, каскадного удаления. Удаление активности оставляет записи; UI показывает их как «Удаленная активность».
- ~~Нет индексов.~~ **Исправлено в v5**: `index_records_timestamp`, `index_records_activityId`, `index_action_periods_activityId`.
- **Нет `@TypeConverters`** — enum'ы конвертируются вручную в мапперах.
- **Нет миграции 1→2.** Если у кого-то осталась БД версии 1, приложение упадёт с `IllegalStateException` о невозможной миграции (в `AppDatabaseInstance` зарегистрированы 2→3, 3→4 и 4→5; путь 1→2 отсутствует).
- `allowBackup=true`, но `backup_rules.xml`/`data_extraction_rules.xml` пустые: бэкапится всё содержимое (включая БД и DataStore) по дефолтным правилам.

### 1.4. Версия и миграции

`@Database(version = 5)` в `data/local/database/AppDatabase.kt`; три сущности — `ActionEntity`, `RecordEntity`, `ActionPeriodEntity`.

| Миграция | Что делает | Файл |
|---|---|---|
| `MIGRATION_2_3` | `ALTER TABLE actions ADD COLUMN color TEXT NOT NULL DEFAULT 'Purple'` | `AppDatabaseInstance.kt` |
| `MIGRATION_3_4` | `ALTER TABLE actions ADD COLUMN ticker TEXT NOT NULL DEFAULT ''` | `AppDatabaseInstance.kt` |
| `MIGRATION_4_5` | природа/сортировка/ежедневность, снимок в `records`, таблица `action_periods`, индексы | SQL — `Migration4To5.kt`, обёртка — `AppDatabaseInstance.kt` |

SQL миграции 4 → 5 вынесен в `Migration4To5.statements` (список строк), а `Migration` просто исполняет его. Это позволяет прогонять **тот же самый SQL** в JVM-тесте на настоящей SQLite: эмулятор в этой среде недоступен (`/dev/kvm` нет), а `room-testing` в Android-модуле упирается в `Instrumentation`.

Тест `app/src/test/java/app/majo/data/local/database/Migration4To5Test.kt`: строит базу v4 по экспортированной схеме `app/schemas/.../4.json`, исполняет `Migration4To5.statements`, проверяет данные, снимок, периоды и **сверяет итоговую структуру (таблицы, колонки, индексы) с `5.json`**. Проверено, что тест падает, если убрать из миграции создание индекса.

Экспорт схемы включён: `kapt.arguments["room.schemaLocation"] = "$projectDir/schemas"`; каталог `app/schemas/` коммитится.

Room вызывает каждую миграцию ровно один раз при переходе между версиями, поэтому повторное применение миграций не угрожает. `fallbackToDestructiveMigration()` **не используется** — это правильно, но при забытой миграции приложение упадёт, а не потеряет данные.

### 1.5. Планируемое изменение подхода к миграциям (решение от 2026-12-01)

> **Отменено 2026-12-01 (вечер):** решено **писать миграции**, а не пересоздавать базу ([CONCEPT.md §8.3, п. 28](CONCEPT.md#83-второй-раунд-вопросов-2026-12-01-вечер)). Раздел оставлен как история отклонённого варианта; `fallbackToDestructiveMigration()` внедрять **не нужно**.

Автор решил: пользователей у приложения нет, кроме него самого, поэтому **историю миграций можно упразднить** и при смене структуры пересоздавать базу. Подробности и оговорки — в [CONCEPT.md, К9 и К10](CONCEPT.md#81-что-эти-решения-меняют-и-какие-вопросы-порождают).

Что это означает технически (пока **не сделано**, только зафиксировано):

- `Room.databaseBuilder(...)` получит `.fallbackToDestructiveMigration()` — при несовпадении версии база стирается и создаётся заново;
- объекты `MIGRATION_*` и `addMigrations(...)` можно удалить;
- **цена:** все `actions` и `records` исчезают при первом запуске новой сборки; `totalPoints` и вся история теряются безвозвратно;
- безопасный компромисс: оставить `fallbackToDestructiveMigration()` и **перед обновлением экспортировать JSON** (импорта пока нет, поэтому вернуть данные нельзя);
- риск: `fallbackToDestructiveMigration()` молча стирает данные при любом несовпадении схемы — включая случайное изменение `version` без правки сущностей.

Если решение будет реализовано, раздел §1.4 станет историческим: он описывает текущее (на коммите `09480e8`) состояние.

### 1.6. Схема v5 (решения 2026-12-01, вечер) — **реализовано, шаг 1**

Состав ниже уже в коде и в миграции `MIGRATION_4_5` ([CONCEPT.md §8.3.1](CONCEPT.md#831-что-изменилось-в-модели-данных)).

| Таблица | Новое | Смысл |
|---|---|---|
| `actions` | `nature` (USEFUL/HARMFUL/NEUTRAL), `sortOrder` (Int), `isDaily` (Boolean), `dailyMinValue` (Double?) | природа, ручная сортировка, метка «ежедневная» + минимум для зачёта |
| `records` | `actionName`, `actionUnit`, `nature`, `pointsPerUnit` | снимок на момент записи; редактирование пересчитывается по нему |
| `action_periods` (новая) | `id`, `activityId`, `from`, `to?` | периоды «ушла/вернулась»; `to IS NULL` = живёт сейчас |
| `categories` (новая, миграция 8 → 9) | `id`, `name` (UNIQUE), `color` | редактируемые категории (п. 33): `name` — это связь с `actions.category`, переименование переносит активности одной транзакцией; удалять можно только пустые (п. 36) |

Правила миграции (как реализовано): `DEFAULT` для NOT NULL колонок; снимок в `records` заполняется из `actions` через `COALESCE`, поэтому «осиротевшие» записи (активность удалена, записи остались) получают `''`/`'NONE'`/`'NEUTRAL'`/`0` и не роняют NOT NULL; для активных активностей (`isActive = 1`) создаётся открытый период (`from = createdAt`, `to = NULL`), для уже архивированных — **закрытый** на момент миграции, иначе архив «ожил» бы. Старые `totalPoints` **не пересчитываются** (решение П2). `fallbackToDestructiveMigration()` **не** включать.

## 2. DAO

### 2.1. `ActionDao`

| Метод | Тип | SQL / поведение |
|---|---|---|
| `getActions()` | `Flow<List<ActionWithStatus>>` | `actions.* + EXISTS(открытый период) AS activeNow`, `ORDER BY sortOrder ASC, createdAt DESC` — все, живые и архивные |
| `getActiveActions()` | `Flow<List<ActionWithStatus>>` | только строки с открытым периодом (`to IS NULL`); используется матрицей и тикерами |
| `getById(id)` | `suspend ActionEntity?` | `WHERE id = :id LIMIT 1` |
| `insert(action)` | `suspend Long` | возвращает rowId |
| `update(action)` | `suspend Unit` | по PK |
| `delete(id)` | `suspend Unit` | `DELETE FROM actions WHERE id = :id`; вызывается только через репозиторий и только для активности без записей |
| `setActiveFlag(id, isActive)` | `suspend Unit` | `UPDATE actions SET isActive = …`; колонка-зеркало, меняется из `archive`/`unarchive` |
| `getAllActionsSync()` | `suspend List<ActionEntity>` | `ORDER BY sortOrder ASC, createdAt DESC`; для экспорта и перенумерации |
| `setSortOrder(id, sortOrder)` | `suspend Unit` | `UPDATE actions SET sortOrder = …`; вызывается только из `reorder`, внутри транзакции |
| `getMaxSortOrder()` | `suspend Int?` | `SELECT MAX(sortOrder)`; новая активность получает `max + 1` |

### 2.2. `RecordDao`

| Метод | Тип | SQL / поведение |
|---|---|---|
| `getByActivityId(activityId)` | `Flow<...>` | `WHERE activityId = ? ORDER BY timestamp DESC` |
| `getForPeriod(start, end)` | `Flow<...>` | `WHERE timestamp BETWEEN ? AND ? ORDER BY timestamp DESC` |
| `getById(id)` | `suspend` | `LIMIT 1` |
| `insert` / `update` / `delete(id)` | `suspend` | |
| `getAllRecords()` | `Flow<...>` | все, `ORDER BY timestamp DESC` (основа Логов и Статистики) |
| `countForActivity(activityId)` | `suspend Int` | `COUNT(*) WHERE activityId = …`; правило «непустую не удалять» |
| `getAllRecordsSync()` | `suspend` | для экспорта |

**Удаления всех записей нет** — это открытая задача из `DEVLEARNLOG.md` (блок 27.06.2026).

Замечания:

- `getForPeriod` включает обе границы (`BETWEEN`), поэтому вызовы передают `end = start + 1 день - 1 мс`.
- `Flow`-запросы Room автоматически инвалидируются при изменениях таблицы — ручных «обнови список» не требуется.
- `getActions()` отдаёт **все** активности (архив нужен журналу, логам и статистике); отбор живых — через
  `getActiveActions()`. Колонка `isActive` больше не источник истины: статус считается по открытому периоду,
  поэтому испорченное зеркало не «оживляет» архивную активность.

### 2.3. Архив в репозитории (`ActionRepositoryImpl`)

- `insert(action)` — в одной транзакции вставляет активность и открывает её первый период (`from = createdAt`).
- `archive(id)` — `closeOpenPeriod(id, now)` + `setActiveFlag(id, false)`.
- `unarchive(id)` — открывает период, если открытого ещё нет, + `setActiveFlag(id, true)`.
- `delete(id)` — в транзакции считает записи; `> 0` возвращает `DeleteResult.Blocked(count)`, иначе удаляет
  периоды и активность и возвращает `DeleteResult.Deleted`. Тип результата — `domain/model/action/DeleteResult.kt`.
- `getActionById(id)` — статус берёт из `periodDao.getOpenPeriod(id)`, а не из колонки.
- `getAllActionsSync()` — для экспорта, статус восстанавливается по списку открытых периодов.
- `reorder(orderedIds)` (шаг 7) — в одной транзакции перенумеровывает `sortOrder` с нуля в порядке
  списка; id, которых нет в базе, отбрасываются, отсутствующие дописываются в конец в прежнем
  порядке. Возвращает `Unit`; UI перечитывает порядок из Flow.

Чистые правила для UI — `domain/model/action/ActionArchive.kt` (`ActionListTab`, `isSelectableForRecord`,
`isArchivedMarkerNeeded`), покрыты тестом `ActionArchiveTest`.

### 2.4. Ручная сортировка (шаг 7)

- Источник истины — `actions.sortOrder` (меньше — выше). Второй ключ сортировки `createdAt DESC`
  нужен для старых строк, у которых `sortOrder = 0`: без него их порядок был бы произвольным.
- Все чтения списков (`getActions`, `getActiveActions`, `getAllActionsSync`) сортируют одинаково,
  поэтому матрица, выбор активности в записи, журнал и логи получают тот же порядок без правок UI (К5).
- `insert` ставит `MAX(sortOrder) + 1` **внутри** транзакции вставки: новая активность встаёт в конец,
  и две одновременные вставки не получают одинаковый номер.
- `reorder` перенумеровывает весь список с нуля — «дырок» и дублей не остаётся.
- Скрытые фильтром карточки при перетаскивании не сдвигаются: новый порядок видимых вливает
  в общий `mergeVisibleOrder` (`domain/model/action/ActionOrder.kt`), покрыто `ActionOrderTest`.

## 3. Мапперы

`data/local/mappers/ActionMapper.kt`:

```kotlin
fun ActionEntity.toDomain(): Action   // type = ActionType.valueOf(type), unit = UnitType.valueOf(unit), category = ActionCategory.valueOf(category)
fun Action.toEntity(): ActionEntity   // type = type.name, unit = unit.name, category = category.name
```

`data/local/mappers/RecordMapper.kt` — тривиальный, поле в поле.

Риски:

- `valueOf` бросит `IllegalArgumentException`, если в БД окажется неизвестное имя enum (например, после переименования `FITNESS → SPORT`, которое в бэклоге). Нужен безопасный парсинг при таких переименованиях.
- Добавление поля в `Action`/`ActionRecord` требует синхронного изменения: модели → Entity → мапперы → миграция → версия БД.

## 4. DataStore (настройки)

Файл: `data/local/datastore/SettingsDataStore.kt`. Имя хранилища — `majo_settings`, делегат `by preferencesDataStore`.

### 4.1. Ключи (`object PreferencesKeys`)

| Ключ | Тип | Дефолт при чтении | Сеттер | Что означает |
|---|---|---|---|---|
| `IS_DARK_MODE` | Boolean | `false` | `setDarkMode` | тёмная тема |
| `LANGUAGE_CODE` | String | `"ru"` | `setLanguageCode` | `ru` / `en` |
| `ACCENT_COLOR` | String | `"Purple"` | `setAccentColor` | `Purple/Blue/Green/Red` |
| `USE_ACTION_COLORS` | Boolean | `true` | `setUseActionColors` | красить карточки в цвет активности |
| `CARD_ALPHA` | Float | `0.4f` | `setCardAlpha` | прозрачность фона карточек (0.1…1.0) |
| `USE_TICKERS_IN_MATRIX` | Boolean | `false` | `setUseTickersInMatrix` | короткие имена в матрице |
| `MATRIX_CELL_SIZE` | Int | `40` | `setMatrixCellSize` | размер ячейки, dp (30…60) |
| `MATRIX_PERIOD_TYPE` | String | `MONTH` | `setMatrixPeriodType` | `MatrixPeriodType.name` |
| `AUTO_FILLED_TICKERS_DONE` | Boolean | `false` | `setAutoFilledTickersDone` | одноразовое автозаполнение тикеров |
| `NATURE_FILTER` | String | `ALL` | `setNatureFilter` | общий фильтр списков, `NatureFilter.name` (шаг 4) |

### 4.2. API

- `val settingsFlow: Flow<SettingsState>` — единственный поток чтения; маппит `Preferences` → `SettingsState` (класс из UI-слоя!).
- `suspend fun setX(...)` — точечные записи через `dataStore.edit { }`.
- `suspend fun getLanguageCode(): String` — разовое чтение (`first()`), используется только в `MainActivity`.
- `suspend fun getAutoFilledTickersDone(): Boolean` — разовое чтение флага.

### 4.4. Общий фильтр природы (шаг 4)

`NATURE_FILTER` хранит **имя** значения `NatureFilter` (`ALL/USEFUL/NEUTRAL/HARMFUL`),
а не порядковый номер: новое значение можно добавить, не ломая старые настройки.
Чтение идёт через `NatureFilter.fromStoredValue(...)`: неизвестная строка, `null` или
пустая строка дают `ALL` — фильтр удобство, он не должен прятать данные или ронять экран.

Один выбор на всё приложение (решение №23): сегмент есть в журнале, логах, матрице
и списке активностей, все экраны пишут одно событие `SettingsEvent.NatureFilterChanged`
и читают `SettingsState.natureFilter`. Своих копий состояния у экранов нет.

Важно (решение №24): фильтр меняет только **видимость**. Итог дня в журнале и
статистика считаются по всем записям; фильтрация записей идёт по **снимку**
`ActionRecord.nature`, поэтому история не зависит от текущей настройки активности.

### 4.3. Автозаполнение тикеров

При первом включении «тикеры в матрице» `SettingsViewModel`:

1. проверяет `AUTO_FILLED_TICKERS_DONE`;
2. если `false` — для каждой активности с пустым `ticker` пишет `name.take(3).uppercase()` и сохраняет через `actionRepository.update`;
3. ставит флаг `true`.

Логика одноразовая: если пользователь потом добавит активность — тикер у неё будет пустым, пока он не задаст его вручную (`tickerSettings`).

## 5. Правила расчёта очков

> **Сделано (шаг 2, 2026-12-01):** правила вынесены в `PointsCalculator`, UI другого расчёта не делает. См. [CONCEPT.md §8.3.2](CONCEPT.md#832-что-изменилось-в-правилах-очков).

### 5.1. Как считается сейчас

Единственный источник правил — `domain/service/PointsCalculator.kt`. Оба места UI вызывают его:

| Место | Что вызывает |
|---|---|
| `AddRecordViewModel.calculatePoints()` (предпросмотр «Очки за запись») | `PointsCalculator.calculatePoints(action, value)` |
| `AddRecordViewModel.saveRecord()` | пишет в `totalPoints` то же значение + снимок полей активности |
| `MainScreen.onAddBinaryRecord` (матрица; диалог «Да/Нет» или «Случилось») | `PointsCalculator.calculatePoints(action, value)` + снимок |
| `AddRecordViewModel.markHappened()` (кнопка «Случилось») | `HappenedValue.parse(...)` → `calculatePoints` + `saveRecord` |

Правила:

- **«Случилось»** (`domain/service/HappenedValue.kt`): пустое поле «Сколько» = одно событие (`1.0`), число `> 0` идёт как есть, `0`/отрицательное/нечисловое — сохранять нечего. Правило общее для экрана записи и диалога матрицы;

- **вредное** (`nature = HARMFUL`) → `-|value| × pointsPerUnit`: пользователь вводит обычное положительное число, минус ставит калькулятор;
- **`BINARY` «Нет»** (`value = -1.0`) → **0 очков**, не штраф (решение №4);
- **остальное** → `value × pointsPerUnit`;
- неположительное значение у вредного — это «не случилось», 0 очков.

Две перегрузки: `calculatePoints(action, value)` — по текущим правилам активности; `calculatePoints(record, value)` — по **снимку** записи (`nature`, `pointsPerUnit`), когда активности под рукой нет или она уже изменена.

Ограничение снимка: в нём нет `ActionType`, поэтому «Нет» бинарной записи распознаётся просто как неположительное значение. Для небинарных записей отрицательных значений в интерфейсе нет, так что это не мешает.

### 5.1.1. Снимок в записи

`ActionRecord.actionName/actionUnit/nature/pointsPerUnit` заполняются при сохранении из активности (`AddRecordViewModel.saveRecord`, `MainScreen.onAddBinaryRecord`). При редактировании записи снимок обновляется по текущей активности, а очки пересчитываются по тем же текущим правилам.

### 5.2. Кэширование

`ActionRecord.totalPoints` хранится в БД и **не пересчитывается** при изменении `pointsPerUnit` у активности. Если поменять коэффициент, старые записи сохранят старые очки — это осознанное решение (П2, «кешированное значение, чтобы быстро показывать статистику»), но его надо помнить при миграциях данных и при экспорте.

Следствие, которое нужно помнить: за один день могут встретиться записи, посчитанные по старым и новым правилам. Это не баг. Если начнёт мешать — пересчёт истории стоит делать отдельной кнопкой, а не молча в миграции.

### 5.3. Дубли и агрегация

- За день одна активность может иметь несколько записей; «Итого за день» суммирует `totalPoints` всех записей.
- В матрице ячейка показывает **сумму** очков, но хранит **id первой** записи (`entry.value.first().id`) — клик откроет только её (см. PITFALLS).
- Статистика считает по `getAllRecords()`: всего / с начала месяца / последние 7 дней (`now - 6 дней`, не «с понедельника»).

## 6. Экспорт

- `domain/service/ExportService.exportToJson(actions, records)` → `ExportData` → pretty-print JSON (`Json { prettyPrint = true }`).
- Запуск: Настройки → «Экспортировать данные в JSON» → `SettingsViewModel.exportData` (читает `getAllActionsSync`/`getAllRecordsSync`) → `ActivityResultContracts.CreateDocument("application/json")` → запись в выбранный файл (`SettingsScreen`, имя по умолчанию `majo_export.json`).
- Формат: `{ "actions": [ ... ], "records": [ ... ] }`, поля — как в доменных моделях (enum'ы — строками благодаря `@Serializable`).
- **Импорта нет.** Восстановление из экспорта потребует написать парсинг и стратегию слияния/замены (id конфликтуют).
  - **Решено 2026-12-01 (вечер):** импорт будет **заменой всего** с подтверждением и автоматическим сохранением текущей базы в резервный файл ([CONCEPT.md §8.3, п. 27](CONCEPT.md#83-второй-раунд-вопросов-2026-12-01-вечер)). Слияние по id не делаем.
  - Снимок полей в записи (название, единица, природа, очки) добавляет в формат поля `actionName`/`actionUnit`/`nature`/`pointsPerUnit` — экспорт и импорт менять синхронно.

## 7. Чек-лист при изменении данных

1. Изменил модель → обнови `*Entity`, оба маппера.
2. Добавил колонку → подними `version`, напиши `MIGRATION_n_n+1`, зарегистрируй в `AppDatabaseInstance`.
3. Проверь, не нужен ли `DEFAULT` для существующих строк.
4. Проверь `valueOf`-риски при переименовании enum.
5. Обнови экспорт (он сериализует модели напрямую).
6. Если меняется смысл `totalPoints` — реши, пересчитывать ли историю.
