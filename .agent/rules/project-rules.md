# Kalbukas — архитектурные правила и код-стайл

Документ дополняет [SPEC.md](../../SPEC.md). Правила обязательны для любого кода в репозитории.

## 1. Архитектура

### 1.1 Слои и зависимости
```
ui (Compose, ViewModel) ──► domain (use case, модели, интерфейсы, engine) ◄── data (Room, DataStore, assets)
                                     ▲
                         platform (аудио, речь, уведомления) реализует интерфейсы domain
```
- `:domain` не знает об Android, Room, Compose, Hilt. Разрешено: Kotlin stdlib, `kotlinx-coroutines-core`,
  `java.time`, `javax.inject` (аннотации). Сериализация контента живёт в `:app` (`data/content/dto`).
- ViewModel обращается только к use case'ам / интерфейсам из `:domain`. DAO и `Context` во ViewModel запрещены.
- Entity Room ≠ доменные модели. Маппинг — функции-расширения `toDomain()` / `toEntity()` в `data/…/mapper/`.
- DTO контента (`data/content/dto`) ≠ доменные модели. Импортёр маппит DTO → Entity.

### 1.2 UDF / MVVM
- Каждый экран: `XxxScreen` (stateless, принимает `state` и лямбды) + `XxxRoute` (берёт `hiltViewModel()`,
  собирает state через `collectAsStateWithLifecycle()`) + `XxxViewModel`.
- Состояние — один `data class XxxUiState` (иммутабельный) в `StateFlow`; события UI → `fun onEvent(event: XxxEvent)`
  с `sealed interface XxxEvent`.
- Одноразовые эффекты (навигация, тосты, хаптика) — `Channel<XxxEffect>` → `receiveAsFlow()`; не хранить их в state.
- Никакой бизнес-логики в composable-функциях: проверка ответов, расчёт XP, планирование FSRS — только в `:domain`.

### 1.3 Движки (`domain/engine`)
- Чистые функции или классы без скрытого состояния: вход (state, input, `now`) → выход (новый state, события).
- Время передаётся аргументом (`Instant`, `TimeZone`), случайность — сидом/RNG-аргументом.
- Каждый движок покрыт юнит-тестами до интеграции в UI. Для FSRS — golden-тесты с эталонными значениями.
- Доменные события (`DomainEvent`) публикуются через `DomainEventBus` (SharedFlow) после успешной записи в БД;
  квесты, достижения, стрик подписаны на шину и не вызываются из UI напрямую.

### 1.4 Данные
- Все записи, затрагивающие несколько таблиц (завершение урока = прогресс + XP + карточки FSRS + ошибки), — в одной
  `@Transaction` / `withTransaction`.
- DAO возвращают `Flow` для наблюдаемых данных и `suspend` для разовых операций.
- Импорт контента идемпотентен; повторный запуск с той же версией ничего не меняет.
- Пользовательские таблицы не очищаются импортом контента никогда.

### 1.5 Платформа
- Аудио: только через интерфейс `SpeechOutput` (`domain`), реализация-каскад в `platform/audio`.
- Распознавание: `SpeechInput` с явным `availability(): SpeechAvailability` (`ON_DEVICE`, `SELF_CHECK_ONLY`).
- Хаптика, уведомления, файловые диалоги — за интерфейсами, чтобы ViewModel тестировались без Android.

## 2. Код-стайл Kotlin

- Официальный Kotlin style guide; форматирование — ktlint через Spotless (`./gradlew spotlessApply`). Отступ 4, длина строки 120.
- Имена: классы `PascalCase`, функции/свойства `camelCase`, константы `UPPER_SNAKE_CASE`, composable — `PascalCase`.
- Пакеты — по фичам внутри слоя: `ui.lesson`, `ui.league`, `data.db.dao`, `domain.engine.fsrs`.
- Предпочитать `val`, иммутабельные коллекции (`List`, `Map`), `data class` и `sealed interface`.
- `!!` запрещён (кроме тестов). `lateinit` — только для DI-полей, которых в проекте почти нет (конструкторная инъекция).
- Корутины: `viewModelScope` в ViewModel, `Dispatchers.IO` инжектируется (`@IoDispatcher`), `GlobalScope` запрещён.
- Исключения не глотаем молча: `runCatching` только с явной обработкой `onFailure` (лог + понятное состояние ошибки).
- Логи — `android.util.Log` только в `:app` через обёртку `Logger`; никакого логирования пользовательского ввода в release.
- Комментарии — «почему», а не «что». KDoc — для публичного API движков.
- Магические числа движков (веса FSRS, XP, пороги) — именованные константы или JSON-конфиг, не литералы в коде.

## 3. Compose / UI

- Material 3, цвета/типографика/формы только из `KalbukasTheme` (`MaterialTheme.colorScheme…`, `KalbukasTheme.caseColors`).
  Хардкод `Color(0xFF…)` вне `ui/theme` запрещён.
- Каждый `Screen` имеет `@Preview` в светлой и тёмной теме с фейковым state.
- Модификатор — первый необязательный параметр composable: `modifier: Modifier = Modifier`.
- Списки — `LazyColumn` с `key = { it.id }`.
- Строки UI — `stringResource(R.string.…)`, множественные числа — `pluralStringResource`. Русский — базовая локаль (`values/`).
- Доступность: `contentDescription` для иконок, зона нажатия ≥ 48 dp, текст масштабируется (`sp`), цвет не единственный носитель смысла.
- Анимации — через `animate*AsState`, `AnimatedContent`, `updateTransition`; длительности из `KalbukasMotion`.
- Хаптика — через `LocalHapticFeedback` в обёртке `rememberKalbukasHaptics()`.

## 4. Контент

- Формат и поля — строго по SPEC.md §3. Новые поля добавляются в SPEC.md и DTO одновременно; неизвестные поля DTO
  игнорирует (`ignoreUnknownKeys = true`), чтобы старые сборки переживали новый контент.
- Новый модуль = новый файл `units/uNN.json` + запись в `manifest.json` + `contentVersion++` + аудио (`tools/audio/render.py`).
- Изменение существующего модуля = `version++` в файле и манифесте.
- Перед коммитом контента — `python3 tools/content/validate.py` без ошибок.
- Литовский: NFC; диакритика обязательна; ударения — только в `ltStress`; каждое падежное окончание проверять по
  парадигме (основа + тип склонения). Русские переводы — естественные, не калька.
- Цены: после `kainuoti` нормой считается Galininkas (`kainuoja penkis eurus`) — это основной ответ. Короткий ответ без
  глагола (`Penkis eurus.`) дополнительно принимает разговорный Vardininkas (`Penki eurai.`); валидатор это проверяет.
- Vietininkas в упражнениях и дриллах с целыми предложениями — только места (`kavinėje`, `mieste`, `stotyje`).
  Формы одушевлённых существительных (`mokytojuje`, `studente`) допустимы лишь в справочных таблицах (`forms`).
- Синонимы вопросов (`Kuo tu vardu?` = `Koks tavo vardas?`) добавляются в `accepted` перевода вопроса, а не как ответ.
- Объём урока: 8–12 упражнений, 3–5 минут; в каждом уроке ≥ 3 разных типа заданий; новые слова урока встречаются
  в нём минимум дважды.

## 5. Тестирование

- `:domain` — JUnit 5 (или kotlin.test) + Truth/AssertK; без моков, где можно обойтись фейками.
- `:app` — JUnit 4 + Robolectric для Room/импорта/бэкапа; `Turbine` для `Flow`; фейковый `Clock`.
- Имена тестов — `` `глагол ожидание при условии`() `` на русском или английском, единообразно в пределах файла.
- Каждый баг-фикс в движке сопровождается регрессионным тестом.
- Фаза считается завершённой только при зелёных `./gradlew :domain:test testDebugUnitTest assembleDebug`.

## 6. Git

- Ветка `main` + ветки `phase-N/<кратко>`. Коммит — одна логическая единица, сообщение на английском в повелительном
  наклонении (`Add FSRS-5 scheduler with golden tests`).
- Не коммитить: `local.properties`, `build/`, `.gradle/`, `.idea/` (кроме общих code style), временные аудио-файлы.

## 7. Безопасность и приватность

- Обучение работает 100% офлайн, без рекламы, аналитики и телеметрии. `INTERNET` разрешён исключительно для
  HTTPS-обновлений из GitHub Releases (`network_security_config.xml`, белый список хостов, проверка SHA-256) и
  `REQUEST_INSTALL_PACKAGES` по SPEC.md §9; других сетевых разрешений не добавлять без обновления SPEC.md §9.
- Записи голоса пользователя (самопроверка) — только во временном кэше, удаляются после упражнения.
- Экспорт резервной копии — только по явному действию пользователя через SAF.
