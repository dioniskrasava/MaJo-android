# Сборка и окружение

> Сверено с коммитом `a124394` (2026-12-02) + шаг 8 в рабочем дереве, дата сверки 2026-12-02; шаги 1–7 закоммичены, шаг 8 («Обязательное на сегодня») сделан в рабочем дереве.
> Дополнено 2026-12-01 (шаг 3, рабочее дерево): «Случилось» + «Сколько», природа в форме активности, починены `update()` и `collectAsState()`.
> Дополнено (шаг 4, рабочее дерево): общий фильтр природы; сборка и тесты прогнаны на JBR 25 — успешно.
> **Важно:** при подготовке этого документа сборка/тесты не запускались (см. §5). Всё ниже — из конфигурации и осмотра окружения, а не из прогона Gradle.
> **Прогон 2026-12-01 (шаг 4):** `JAVA_HOME=~/android-studio/jbr ./gradlew :app:assembleDebug` и `:app:testDebugUnitTest` — `BUILD SUCCESSFUL`; kapt печатает `warning: The following options were not recognized …`, это не ошибка.

---

## 1. Версии

### 1.1. Тулчейн

| Компонент | Версия | Где задано |
|---|---|---|
| Gradle | 9.4.1 | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin (AGP) | 9.2.1 | `gradle/libs.versions.toml` (`agp`) |
| Kotlin | 2.2.10 | `libs.versions.toml` (`kotlin`) |
| Compose Compiler | через плагин `org.jetbrains.kotlin.plugin.compose` 2.2.10 | `libs.versions.toml` |
| KSP/kapt | **kapt** (плагин `kotlin-kapt`) | `app/build.gradle.kts` |
| Java (source/target) | 11 | `compileOptions` / `kotlinOptions.jvmTarget` |
| compileSdk / targetSdk | 36 / 36 | `android {}` (DSL-блок `compileSdk { version = release(36) }`) |
| minSdk | 24 | `defaultConfig` |
| applicationId / namespace | `app.majo` | `defaultConfig` / `android` |

### 1.2. Ключевые зависимости

| Библиотека | Версия | Примечание |
|---|---|---|
| Compose BOM | 2024.09.00 | управляет `compose.ui*`, `foundation`, `material3` — но см. ниже |
| material3 | **1.2.0 (явно)** | переопределяет BOM, т.к. подключён строкой `implementation("androidx.compose.material3:material3:1.2.0")` |
| material-icons-core / extended | 1.7.0 (явно) | не из BOM |
| navigation-compose | 2.7.7 (явно) | не из BOM |
| Room | 2.7.0 | runtime, ktx, compiler (kapt) |
| Hilt | 2.56 | android, compiler (kapt), navigation-compose 1.2.0 |
| DataStore Preferences | 1.0.0 | |
| kotlinx-serialization-json | 1.6.0 + плагин | экспорт JSON |
| lifecycle-runtime-ktx | 2.9.4 | |
| activity-compose | 1.11.0 | |
| core-ktx | 1.17.0 | |
| JUnit / AndroidJUnit4 / Espresso | 4.13.2 / 1.3.0 / 3.7.0 | шаблонные тесты |
| firebase-perf-ktx | 21.0.1 | **в коде не используется** |
| media3-effect | 1.9.2 | **в коде не используется** |
| sceneform `com.google.ar.sceneform:rendering` | 1.17.1 | **в коде не используется**, AR-зависимость |
| javapoet | 1.13.0 (force) | форсится в 4 местах |

## 2. Структура Gradle и где что менять

| Задача | Файл |
|---|---|
| Добавить/обновить библиотеку | `gradle/libs.versions.toml` (`[versions]`, `[libraries]`), затем `alias(libs.…)` или `libs.…` в `app/build.gradle.kts` |
| Изменить SDK/версию приложения | `app/build.gradle.kts` → `android { … }`, `defaultConfig` |
| Добавить плагин | `settings.gradle.kts` (репозитории), `app/build.gradle.kts` (`plugins {}`), при необходимости корневой `build.gradle.kts` (`apply false`) |
| Флаги Gradle | `gradle.properties` |
| Локальный путь к SDK | `local.properties` (`sdk.dir=…`), не в git |

Странности конфигурации, которые стоит помнить:

- `compileSdk { version = release(36) }` — новый AGP 9 DSL, не классический `compileSdk = 36`.
- `gradle.properties` переполнен экспериментальными флагами AGP 9 (`android.newDsl=false`, `android.builtInKotlin=false`, `android.enableAppCompileTimeRClass=false` и др.). `android.newDsl=false` означает, что используется **старый** DSL, хотя `compileSdk {}` — из нового; это сочетание хрупкое и при обновлении AGP проверить в первую очередь.
- `javapoet` форсится в четырёх местах (`buildscript` корня, `configurations.all`, `configurations.kapt`, плюс `implementation`). Это обход конфликта версий javapoet между Room/Hilt-процессорами и Sceneform. Удаление Sceneform, вероятно, позволит убрать все форсы — но проверять сборкой.
- `kapt { correctErrorTypes = true; useBuildCache = true }` — классический kapt, не KSP. С Kotlin 2.2/AGP 9 kapt работает, но медленнее и хуже поддерживается; миграция на KSP — отдельная задача.
- `isMinifyEnabled = false` в release, `proguard-rules.pro` — пустой шаблон.

## 3. Требования к машине и локальное окружение

Фактическое состояние этой машины (проверено 2026-11-30):

| Что | Состояние |
|---|---|
| `java` в `PATH` | **отсутствует** |
| JDK | Android Studio JBR: `~/android-studio/jbr`, OpenJDK **25.0.4** |
| Android SDK | `~/Android/Sdk` (`sdk.dir` в `local.properties`) |
| Platforms | `android-36`, `android-37.0` |
| Build-tools | `36.0.0` |
| Gradle-кэш | `~/.gradle` ~1.6 ГБ, есть `9.4.1`, `modules-2`, `jars-9` |
| `app/build/` | отсутствует — проект не собирался |

Android Studio: `~/android-studio` (JBR 25, `project-jdk-name="jbr-25"` в `.idea/misc.xml`).

Следствия:

- запускать Gradle нужно либо из Android Studio, либо явно задав JDK:
  ```bash
  JAVA_HOME=~/android-studio/jbr ./gradlew :app:assembleDebug
  ```
- AGP 9 требует JDK 17+; JBR 25 подходит по версии, но `jvmTarget = 11` + kapt + JDK 25 — комбинация, которую стоит проверить первым прогоном;
- `compileSdk 36` требует установленного platform 36 (есть) и build-tools (36.0.0 есть); упоминание `android-37.0` — неиспользуемый platform.

## 4. Команды

Из корня `MaJo-android/`:

```bash
export JAVA_HOME=~/android-studio/jbr          # иначе: java: command not found

./gradlew tasks                                # список задач
./gradlew :app:assembleDebug                   # debug APK → app/build/outputs/apk/debug/
./gradlew :app:assembleRelease                 # release APK (без минификации)
./gradlew :app:installDebug                    # на подключённый эмулятор/устройство
./gradlew :app:testDebugUnitTest               # JVM-тесты (PointsCalculatorTest, ExampleUnitTest)
./gradlew :app:connectedDebugAndroidTest       # инструментальные (нужен эмулятор)
./gradlew clean                                # очистка
```

Полезные точечные команды:

```bash
./gradlew :app:testDebugUnitTest --tests "app.majo.domain.service.PointsCalculatorTest"
./gradlew :app:dependencies --configuration debugRuntimeClasspath | grep -i javapoet
./gradlew --version                            # проверка JDK/Gradle
```

Эмулятор (если понадобится):

```bash
~/Android/Sdk/emulator/emulator -list-avds
~/Android/Sdk/platform-tools/adb devices
```

## 5. Проверено на практике

**2026-12-01 (вечер), коммит `09480e8`, JBR 25.0.4, SDK android-36:**

- `JAVA_HOME=~/android-studio/jbr ./gradlew :app:assembleDebug` → **BUILD SUCCESSFUL** (26 с, многое из кэша).
- `JAVA_HOME=~/android-studio/jbr ./gradlew :app:testDebugUnitTest` → **BUILD SUCCESSFUL**, тесты проходят.
- kapt на JDK 25 **не падает** — опасение из прошлой версии этого раздела не подтвердилось.
- Предупреждение kapt про нераспознанные опции (`dagger.fastInit`, `kapt.kotlin.generated` и др.) безвредно.

Важное про окружение агента: `~/.gradle` вне рабочей папки, поэтому при работе в песочнице нужен доступ на запись вне workspace, иначе wrapper падает с «Файловая система доступна только для чтения».

## 6. Чего не проверяли

- Не проверялись миграции на реальной БД и `Room`-схемы (schema export не включён: нет `kapt`-аргумента `room.schemaLocation`).
- Не проверялся запуск на устройстве/эмуляторе (только компиляция и юнит-тесты).
- Не проверялось соответствие `compileSdk {}`-DSL и `android.newDsl=false` на AGP 9.2.1 за пределами успешной сборки.

## 7. Если сборка падает — порядок диагностики

1. `./gradlew --version` — какой JDK подхватился.
2. `JAVA_HOME=~/android-studio/jbr ./gradlew :app:assembleDebug --stacktrace`.
3. Если ошибка в kapt/JavaPoet — проверить форсы javapoet и версии процессоров (Hilt 2.56, Room 2.7.0).
4. Если ошибка в Compose-компиляторе — сверить `kotlin` в `libs.versions.toml` с плагином `kotlin-compose` (должны совпадать).
5. Если ошибка `Failed to resolve` — проверить сеть/прокси и репозитории в `settings.gradle.kts`.
6. Если ошибка Room-схемы — поднять `version` и добавить миграцию, а не `fallbackToDestructiveMigration`.
