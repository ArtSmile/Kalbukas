# Kalbukas — инструкции для Claude

Офлайновое однопользовательское Android-приложение для изучения литовского (интерфейс на русском).
Полная спецификация — [SPEC.md](SPEC.md). Подробные правила — [.agent/rules/project-rules.md](.agent/rules/project-rules.md).
При конфликте приоритет: явное указание пользователя → SPEC.md → project-rules.md → этот файл.

## Текущая фаза
Фазы 0–3 завершены (каркас и контент; движок уроков, озвучка, говорение, «Исправить ошибки»; FSRS-5 и «Умное повторение», Лаборатория падежей, интерактивные истории). Следующая — **Фаза 4** после подтверждения пользователем.
Работаем строго по фазам; после каждой фазы — сборка и юнит-тесты, затем отчёт и ожидание подтверждения.

## Стек
Kotlin 2.4.21 · AGP 9.5 · Gradle 9.9 (wrapper) · Jetpack Compose (BOM 2026.12) · Material 3 · Navigation Compose (type-safe)
· Room 2.8 (KSP) · DataStore Preferences · Hilt 2.61 (KSP) · kotlinx.serialization · Media3 ExoPlayer · WorkManager.
`minSdk 26`, `targetSdk 35`, `compileSdk 37.2`. JDK сборки — **21** (Homebrew `openjdk@21`).
Kotlin не поднимать до 2.5, пока Hilt не поддержит его метаданные.

## Модули
- `:domain` — чистый Kotlin/JVM: модели, интерфейсы репозиториев, use case'ы, `engine/` (fsrs, answer, lesson, league, duel, gamification). **Никаких `android.*` / `androidx.*`.**
- `:app` — `ui/`, `data/`, `platform/`, `di/`.
- `tools/` — Python: `content/validate.py`, `audio/render.py` (Piper + голос Ingutė).

## Команды
```bash
./gradlew assembleDebug                 # сборка APK
./gradlew :domain:test                  # быстрые JVM-тесты движков
./gradlew testDebugUnitTest             # все юнит-тесты (включая Robolectric в :app)
./gradlew lint spotlessCheck            # статический анализ и стиль
./gradlew spotlessApply                 # автоформатирование
./gradlew :app:installDebug             # установка на устройство/эмулятор
python3 tools/content/validate.py       # валидация JSON-контента (--skip-sha при правке, --fix-manifest после)
python3 tools/content/link_story_vocab.py  # проставить vocabRef в историях по леммам словаря
tools/audio/.venv/bin/python tools/audio/render.py   # (пере)озвучка нового/изменённого контента (--prune, --force)
python3 tools/audio/render.py --check   # все ли нужные клипы на месте (без зависимостей)
```
Окружение: `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` (системный `java` — 25, он не подходит), `ANDROID_HOME=$HOME/Library/Android/sdk`.
Путь к SDK — в `local.properties` (`sdk.dir=…`), файл не коммитится.

## Жёсткие правила
1. **Офлайн.** Нет `INTERNET` в манифесте, нет бэкенда, Firebase, аналитики, аккаунтов. Распознавание речи — только on-device.
2. **Контент только в JSON** (`app/src/main/assets/curriculum/`). В UI нет литовских слов/фраз/уроков. Строки интерфейса — в `strings.xml`.
3. **Стабильные ID контента** не меняются и не переиспользуются; прогресс ссылается на них.
4. **Литовский текст** — NFC, правильная диакритика (`ą č ę ė į š ų ū ž`), проверенные падежные окончания. Если сомневаешься в форме, не угадывай: вынеси вопрос в отчёт фазы (комментарии в JSON невозможны).
5. **Время** — только через инжектируемый `Clock`/`TimeZone`; `System.currentTimeMillis()` и `LocalDate.now()` без параметров запрещены.
6. **Случайность** в движках — только детерминированные сидируемые RNG из `domain/engine/random`.
7. Room-схема меняется только с миграцией и тестом миграции; `exportSchema = true`. Текущая версия БД — 2 (`MigrationTest`).
8. Не коммитить `local.properties`, ключи, большие бинарники вне `assets/audio/`.

## Порядок работы над задачей
1. Прочитать относящийся раздел SPEC.md.
2. Для движков — сначала тесты в `:domain`, затем реализация.
3. `./gradlew :domain:test testDebugUnitTest assembleDebug` перед отчётом. Ошибки сборки/тестов — честно в отчёте.
4. Изменил формат JSON или схему БД — обнови SPEC.md в том же изменении.
5. Изменил или добавил литовский текст в контенте — `render.py` для новых клипов; `ClipCoverageTest` и `render.py --check` поймают пропуск.
