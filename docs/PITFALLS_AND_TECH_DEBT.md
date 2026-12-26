# Подводные камни и техдолг

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Дополнено 2026-12-02 (шаг 5, коммит `0c6a652`): архив на периодах, запрет удаления непустой активности, убран `!!` в матрице.
> Дополнено 2026-12-02 (шаг 6, коммит `2ead39f`): клик по ячейке матрицы открывает список записей дня (баг B8 закрыт), состояние ячейки — `MatrixCell` вместо пары.
> Дополнено 2026-12-02 (шаг 7, коммит `a124394`): ручная сортировка активностей; порядок скрытых карточек не сдвигается (`mergeVisibleOrder`), перетаскивание выключено при фильтре.
> Дополнено 2026-12-02 (шаг 8, рабочее дерево): «Обязательное на сегодня»; правило вынесено в `DailyProgress.kt`, минимум сравнивается с суммой дня, вредным метка не предлагается.
> Пути — относительно `MaJo-android/app/src/main/java/app/majo/`.
> Здесь только то, что реально видно в коде. Severity — субъективная оценка: **P1** (портит данные/падает), **P2** (заметный баг/UX), **P3** (косметика/долг).

---

## 1. P1 — портят данные или падают

### 1.1. Редактирование активности теряет тикер, `createdAt` и `isActive` — ✅ исправлено (шаг 3)

Было: `ui/screens/add_action/AddActionViewModel.kt`, `update()` собирал `Action` заново только из полей формы, поэтому `ticker` сбрасывался в `""`, `createdAt` уезжал на «сейчас» (менялась сортировка списка), `isActive` принудительно становился `true`, а новые поля шага 1 (`sortOrder`, `isDaily`, `dailyMinValue`) терялись бы при любом редактировании.

Стало:

```kotlin
val existing = repository.getActionById(s.editId) ?: return@launch
val updated = existing.copy(name = …, type = …, unit = …, pointsPerUnit = …, category = …, nature = …, color = …)
repository.update(updated)
```

Правило на будущее: новое поле `Action` **не нужно** добавлять в `update()` — `copy` подхватит его само. Если поле редактируется формой — добавить его в `AddActionState`/`AddActionEvent` и в `copy`.

### 1.2. Удаление активности не удаляет её записи — ✅ решено в шаге 5

**Было: не баг, а непроектированная продуктовая семантика.** См. [CONCEPT.md §5](CONCEPT.md#5-удаление-и-сохранность-истории) — автор считает сохранение записей правильным для «журнала жизни», но интерфейс этого не объясняет.

Технически: `ActionDao.delete(id)` — простой `DELETE FROM actions WHERE id = :id`. FK/каскада нет (`RecordEntity` не объявляет `@ForeignKey`). Записи остаются и отображаются как «Удаленная активность»; статистика продолжает их учитывать (в топе/категориях они отфильтруются из-за `actionMap[id] == null`, но в `totalPointsAllTime` и в сумме по дням — остаются).

Проблема не в том, что строки остаются, а в том, что:

- восстановить активность нельзя (корзины нет);
- иконка корзины у «удалённой активности» намекает на восстановление, которого нет;
- «удалить» и «архивировать» — разные намерения, а действия для них нет ни одного.

Варианты решения (запрет удаления при записях, архив, корзина, снимок полей) — в [CONCEPT.md §5.1](CONCEPT.md#51-варианты-не-решение).

**Стало (шаг 5):** `ActionRepository.delete(id)` возвращает `DeleteResult` и удаляет активность только при
`countForActivity == 0`. Иначе форма показывает диалог «Удалить нельзя… записи: N» с кнопкой «В архив».
Архив — `archive`/`unarchive` поверх `action_periods`; статус для UI берётся из открытого периода
(`ActionWithStatus.activeNow`), а не из колонки `isActive`. Остаётся техническая деталь: снимок полей в записи
по-прежнему заполняется при сохранении, поэтому удалённая когда-то активность показывает «Удаленная активность»,
а не последнее имя — это отдельная задача (снимок есть, UI его не использует в карточке).

Также записи «повиснут», если пользователь удалит активность и создаст новую с тем же id (id autoincrement — маловероятно, но при импорте реально).

### 1.3. Нет миграции 1→2

`AppDatabaseInstance` регистрирует только `MIGRATION_2_3`, `MIGRATION_3_4` и `MIGRATION_4_5`, а `@Database(version = 5)`. При БД версии 1 (ранний билд) Room не найдёт путь и бросит `IllegalStateException: A migration from 1 to 4 was necessary but was not found`. `fallbackToDestructiveMigration()` нет — данные не потеряются, но приложение не откроется. Для текущих пользователей (установка поверх) — вероятно уже 2+, но первый же тест на старой сборке упрётся.

### 1.4. `!!` на поиске активности в диалоге матрицы — ✅ исправлено (шаг 5)

`ui/screens/matrix/MatrixScreen.kt`:

```kotlin
action = state.actions.find { it.id == pendingBinaryActionId }!!,
```

Если активность удалили (или список перезагрузился) между открытием диалога и рекомпозицией — `NullPointerException`. Достаточно `?: return@Dialog`/`let`.

Стало: активность ищется в `state.actions` один раз в переменную `pendingAction`, и диалог открывается только
при `pendingAction != null`. Заодно это закрывает случай «активность отправили в архив, пока диалог открыт»:
матрица больше не хранит архивные строки.

### 1.5. Ошибки репозитория не перехватываются

Все `viewModelScope.launch { repository.insert/update/delete(...) }` — без `try/catch`. Ошибка Room/IO уронит корутину: пользователь увидит «ничего не произошло», в лучшем случае — `Crash` при необработанном exception в Main-диспетчере.

## 2. P2 — заметные баги и UX

### 2.1. Два разных расчёта очков — ✅ исправлено (шаг 2)

Было: `AddRecordViewModel.calculatePoints()` и `MainScreen.onAddBinaryRecord` считали `value * pointsPerUnit` **всегда**, а `PointsCalculator` был «правильным, но неиспользуемым». «Нет» (`-1.0`) давало отрицательные очки.

Стало: единственный источник правил — `PointsCalculator`; оба места UI вызывают его. «Нет» = 0 очков, вредное уходит в минус по природе, запись хранит снимок полей активности. Тестов в `PointsCalculatorTest` — 16.

Осталось помнить: старые `totalPoints` не пересчитываются (решение П2), поэтому в истории возможны записи по старым правилам.

### 2.2. `collectAsState()` внутри условия в `AddRecordScreen` — ✅ исправлено (шаг 3)

Было: `if (… && !viewModel.showNumberInput.collectAsState().value) { … }` — количество и порядок подписок менялись в зависимости от типа активности.

Стало: `val showNumberInput by viewModel.showNumberInput.collectAsState()` на верхнем уровне Composable, в условии используется простое значение. Правило остаётся: **никаких `collectAsState()` внутри `if`/циклов**.

### 2.3. Гонка в `selectActionById`

```kotlin
fun selectActionById(activityId: Long) {
    viewModelScope.launch {
        actionRepository.getActions().first()   // результат игнорируется
        val action = activities.value.find { it.id == activityId }
        action?.let { selectAction(it) }
    }
}
```

`first()` не гарантирует, что `init`-подписка уже записала `_activities` (две независимые корутины). При открытии `add_record?activityId=…` предвыбор может не сработать. Надёжнее — использовать значение из `first()` напрямую.

### 2.4. «Сегодня» через разницу миллисекунд

`RecordListScreen.DateControlBar`: `val diff = now - currentDayStart; diff in 0 until 86400000`. При переходе на летнее/зимнее время или смене пояса сутки не равны 24 ч → день определится неверно. Аналогично `atStartOfDay()` через `Calendar` корректен, а вся арифметика «+1 день» — в миллисекундах (`TimeUnit.DAYS.toMillis(1)`).

### 2.5. Два источника «текущего дня»

`SharedRecordsViewModel.currentDayStartMs` и `RecordListViewModel.currentDayStartMs`. Синхронизируются вручную: `RecordListScreen` при старте читает shared, при листании пишет в оба. Любой новый экран, меняющий день, обязан помнить про оба — иначе рассинхрон (матрица откроет один день, журнал покажет другой).

### 2.6. Матрица: несколько записей за день — ✅ исправлено (шаг 6)

~~`entry.value.first().id to entry.value.sumOf { it.totalPoints }`; клик вёл на первую запись.~~
Теперь `groupRecordsByDay()` кладёт в `MatrixCell` все записи дня, а непустая ячейка открывает
`MatrixDayRecordsDialog` со списком и кнопкой «Добавить». Ячейка с несколькими записями показывает
их количество. Осталось помнить при правках: диалог берёт записи из `state.cells` и переживёт
изменение списка активностей, но если активность ушла в архив, пока диалог открыт, он просто
не покажется (`pendingRecordsAction == null`) — так же, как у бинарного диалога.

### 2.7. Матрица: левая колонка и заголовок дней не закреплены

В `HorizontalMatrixContent` один общий `horizontalScrollState` применяется и к строке заголовков дней, и к каждой строке активности — за счёт этого горизонтальная прокрутка синхронизирована между строками (это работает). Но:

- названия активностей находятся **внутри** прокручиваемой строки, поэтому при горизонтальном скролле уезжают вместе с ячейками — нельзя понять, какая строка к какой активности относится;
- заголовок дней тоже уезжает при вертикальном скролле (он не «липкий»);
- для 31-дневного месяца на телефоне одновременно видно лишь несколько дней.

Это UX-долг, отмеченный и в `DEVLEARNLOG.md` («Матрица не прокручивается по вертикали», «ползунок горизонтальной прокрутки»).

### 2.8. Локализация неполная

- Строки 41, 70–95 в `values-en/strings.xml` — **русские** (справка, настройки, лог-строки).
- `values/` (дефолт) — русский; `values-ru/` — точный дубль. Смысл дефолта в том, что он применяется к любому языку без перевода — сейчас любой не-`en` пользователь увидит русский.
- Хардкод русского в Compose: `MatrixScreen` («Да», «Нет», «Отмена», «Стандартный ввод»), `AddRecordScreen` (то же + «ОК»), `MatrixSettingsScreen` («Настройки матрицы», «Настроить тикеры», «Тип периода», «Месяц», «Неделя…», «Размер ячеек»), `TickerSettingsScreen` («Настройка тикеров», «Тикер», «Сохранить»), `AddActionViewModel` (тексты ошибок).
- `SimpleDateFormat` с жёстким `Locale("ru")`: `RecordListScreen`, `LogsViewModel`, `MatrixScreen`, `AddRecordScreen`.
- Подпись поля значения в `AddRecordScreen` берётся из enum, а не из ресурса: `selectedAction?.unit?.name?.lowercase()` → «km», «minute», «repetition» вместо локализованных «км», «мин», «повтор».
- Неиспользуемые строки: `validation_error`, `theme_label_on_settings_screen`, `purple/blue/green/red`.

### 2.9. Смена языка через `snapshotFlow` и `recreate()`

`SettingsScreen`:

```kotlin
LaunchedEffect(state.currentLanguageCode) {
    val initial = state.currentLanguageCode
    snapshotFlow { state.currentLanguageCode }
        .collect { newCode -> if (newCode != initial) onLanguageChange() }
}
```

`initial` читается из того же `state`, который является ключом `LaunchedEffect`. При смене языка эффект перезапускается уже с новым значением, `initial` == текущее, и первое же испускание `snapshotFlow` не проходит условие. То есть `onLanguageChange()` (и `recreate()`) в этом коде, скорее всего, **не вызывается вовсе** — выбор языка сохраняется в DataStore, но UI остаётся на старом языке до перезапуска приложения. Требует проверки на устройстве; исправление — либо `LaunchedEffect(Unit)` + сравнение с запомненным при старте значением, либо `rememberSaveable`-флаг первого запуска, либо переход на `AppCompatDelegate.setApplicationLocales`/`LocaleManager`.

Дополнительно: `MainActivity.applyLocale` использует `resources.updateConfiguration` (deprecated с API 25; на API 33+ для per-app language есть `LocaleManager`/`AppCompatDelegate.setApplicationLocales`).

### 2.10. Диалог времени и DatePicker в `AddRecordScreen`

- `TimePickerDialog` создаётся в теле композиции на каждый кадр (не `remember`);
- поле времени `enabled = false` + `clickable { timePickerDialog.show() }` — клик работает, но семантика/доступность страдают;
- `DatePicker` возвращает UTC-миллисекунды, которые передаются напрямую в `updateTimestamp` → возможен сдвиг дня в поясах с отрицательным смещением.

### 2.11. `Map<ActionRecord, Action?>` как модель списка

`RecordListViewModel.recordsWithActivities` использует data-класс записи в качестве ключа `Map`. Две разные записи с одинаковыми полями (совпали `activityId`, `value`, `timestamp`, `totalPoints`) схлопнутся в одну. `LazyColumn` с `items(recordsMap.entries.toList())` без ключей — ещё и пересоздаёт элементы при каждом обновлении. Правильнее `List<Pair<ActionRecord, Action?>>` с `key = { it.first.id }`.

### 2.12. Одноразовая навигация из ViewModel

`AddActionScreen`: `if (state.isSaved) { onSaved(); viewModel.onEvent(OnSavedHandled) }` — навигация вызывается в теле композиции. Это работает, но провоцирует «повторный pop» при рекомпозиции до сброса флага и ломает предсказуемость. Идиоматично — `LaunchedEffect(state.isSaved)` или `Channel`/`SharedFlow` событий.

### 2.13. `ActionListViewModel` — мёртвый контракт

`ActionListEvent` + `onEvent()` не вызываются из UI; навигация сделана колбэками. `recordRepository` в конструкторе не используется. Экран не обрабатывает `isLoading`/`error` (просто рисует `LazyColumn`).

Замечание по шагу 7: новый канал (`onOrderChange`) сделан отдельным методом, а не через `ActionListEvent` — мёртвый контракт не расширяли. Если браться за чистку `ActionListEvent`, `recordRepository` можно удалить вместе с ним.

### 2.15. Ручная сортировка: не проверено на устройстве

Жест перетаскивания (долгое нажатие + ручка, автоскролл у краёв) проверен только сборкой: `/dev/kvm`
в среде нет, эмулятор не поднять. На телефоне стоит прогнать: длинный список (перетаскивание в самый
низ), узкий экран (ручка не должна отнимать место у названия), перетаскивание при включённом фильтре
природы (должно быть выключено — ручки нет).

Ещё один нюанс: `ActionReorderState` ищет элемент в `layoutInfo.visibleItemsInfo` по `key == id`.
Ключи в `ActivityReorderList` заданы как `action.id`, так что совпадение гарантировано; если кто-то
поменяет `key` на индекс — перетаскивание молча перестанет работать (жест стартует, но `draggedId`
не выставится).

### 2.14. Два экземпляра `SettingsDataStore` в `MainActivity`

`MainActivity` инжектит `settingsDataStore` (Hilt, `@Singleton`) и передаёт его в `SettingsViewModelFactory`, но для первичного чтения языка создаёт **новый** экземпляр: `SettingsDataStore(this@MainActivity).getLanguageCode()`. Обёртка над `preferencesDataStore` делегированная и общая на `Context`, поэтому данные не конфликтуют, но экземпляр лишний и вводит в заблуждение (кажется, что DI не обязателен). Правильно — `settingsDataStore.getLanguageCode()`.

## 3. P3 — косметика, мёртвый код, долг

### 3.1. Мёртвый/неиспользуемый код

| Что | Где |
|---|---|
| `PointsCalculator` (не вызывается из UI) | `domain/service/PointsCalculator.kt` |
| `UserSettings` (модель не используется) | `domain/model/UserSettings.kt` |
| `PeriodSummary` (модель не используется) | `domain/model/action/PeriodSummary.kt` |
| `getRecordsForActivity` / `getByActivityId` (нет вызовов из UI) | `RecordDao`, `RecordRepositoryImpl` |
| `Screen.AddRecord`, `Screen.AddActivity`, `Screen.withArgs` (не используются) | `ui/util/Screen.kt` |
| `SettingsViewModel.mapLanguageToCode()` | `ui/screens/settings/SettingsViewModel.kt` |
| `DarkColorScheme` | `ui/theme/Theme.kt` |
| `ActionListEvent` + `onEvent` | `ui/screens/action_list/` |
| Комментарии-«хвосты» и закомментированный код | `MainScreen.kt` (см. `// В MainScreen, внутри NavHost…`), `Theme.kt`, `HelpDetailScreen.kt` |
| Неиспользуемые `getColorByName`-импорты | `StatisticsScreen.kt`, `LogsScreen.kt` (импорт есть, вызов закомментирован) |
| Строковые ресурсы `validation_error`, `theme_label_on_settings_screen`, `purple/blue/green/red` | `values*/strings.xml` |

### 3.2. Зависимости-балласт

`firebase-perf-ktx`, `media3-effect`, `com.google.ar.sceneform:rendering` — не используются ни в одном `.kt`. Они тянут лишние зависимости (и, вероятно, и есть причина форса javapoet). Удаление — самый безопасный техдолг, но требует прогона сборки.

### 3.3. Дизайн-система разъезжается

- 12 цветов активностей (`ActionColors`) vs 4 акцентных цвета темы (`availableAccentColors`);
- цвета категорий зашиты в `ActionCard.CategoryChip` (`0xFF4CAF50` и т.д.);
- «зелёный/красный» матрицы зашиты в `MatrixScreen` (`0xFF4CAF50`, `0xFFFF5252`);
- `values/colors.xml` — шаблонные цвета, не используются.

### 3.4. Данные и запросы

- нет индексов на `records(timestamp)`, `records(activityId)` — при росте истории матрица и логи будут тормозить;
- нет `room.schemaLocation` — схемы не экспортируются, автотестов миграций нет;
- `allowBackup=true` с пустыми правилами: бэкапится вся БД (может быть и плюс, и риск).

### 3.5. Тесты

Покрыт один чистый сервис, который не используется. Нет тестов на: `PointsCalculator` (BINARY/отрицательные), мапперы, `MatrixViewModel.generateDays` (границы месяцев/недель), `RecordListViewModel` (день/границы), экспорт JSON, миграции.

### 3.6. Структура пакетов и имён

- `ui/screens/matrix_setting/` (единственное число) vs `settings`, `statistics` — мелочь, но при рефакторинге учесть;
- `AddActivityScreen` в пакете `add_action` (имя функции ≠ имя пакета);
- `SettingsState`/`MatrixPeriodType` лежат в UI, но используются в data — при выносе в domain это ломающее изменение;
- фабрики ViewModel почти дословно дублируются (можно заменить на `viewModelFactory { initializer { … } }` или Hilt).

## 4. Что проверить перед релизом 1.0

1. Прогнать сборку и `testDebugUnitTest` на JDK 17/21 (не только на JBR 25).
2. Проверить миграции 2→3→4 на копии реальной БД; решить судьбу 1→2.
3. Проверить поведение BINARY: «Нет» даёт минус — так и должно быть? Зафиксировать тестом.
4. Проверить смену языка `ru ↔ en` (пересоздание Activity, все экраны).
5. Проверить матрицу на 31 дне, на неделях, при нескольких записях в день.
6. Проверить экспорт JSON и открыть файл глазами.
7. Просмотреть `values-en` на остатки русского.
