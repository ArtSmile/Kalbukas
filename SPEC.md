# Kalbukas — техническая спецификация (v0.4, после Фазы 3)

> Офлайновое однопользовательское Android-приложение для изучения литовского языка (A1–B1).
> Язык интерфейса и объяснений — русский. Этот документ — источник истины для архитектуры,
> модели данных и форматов контента. Изменения в схемах сначала вносятся сюда.

---

## 0. Итоги анализа окружения (2026-12-19)

| Компонент | Состояние | Действие |
|---|---|---|
| JDK | Только Temurin **25.0.1** (arm64), `JAVA_HOME` не задан | ✅ Установлен **OpenJDK 21** (Homebrew `openjdk@21`) — JDK сборки |
| Android SDK | **Отсутствует** (`~/Library/Android/sdk` нет, `adb`/`sdkmanager` нет) | ✅ `~/Library/Android/sdk`: platform-tools, platforms 36 / 37.0 / 37.2, build-tools 36.1.0 / 37.0.0 |
| Gradle | Не установлен | ✅ Gradle Wrapper 9.9.4 в проекте |
| Python | 3.9.6 (системный) | ✅ Python 3.12 и ffmpeg установлены; `piper-tts>=1.9.0` ставится в venv в Фазе 2 |
| Диск | 142 ГБ свободно | Достаточно |
| Эмулятор | Нет | Опционально: `emulator` + `system-images;android-35;google_apis;arm64-v8a` |

Актуальные стабильные версии на дату анализа (пиннинг в `gradle/libs.versions.toml`, перепроверяется в Фазе 1):

| Библиотека | Версия |
|---|---|
| Gradle | 9.9.4 |
| Android Gradle Plugin | 9.5.3 (встроенная поддержка Kotlin) |
| Kotlin | 2.4.21 (2.5.0 пока не поддерживается Hilt 2.61: kotlin-metadata ≤ 2.4) |
| KSP | 2.3.16 |
| Compose BOM | 2026.12.00 |
| Navigation Compose | 2.10.2 |
| Room | 2.8.5 |
| Hilt | 2.61 |
| DataStore | 1.3.0 |
| WorkManager | 2.12.0 |
| kotlinx-serialization-json | 1.13.0 |
| Media3 (ExoPlayer) | 1.11.1 |

SDK: `minSdk 26`, `targetSdk 35` (по требованию), `compileSdk 37.2` (минимум для core-ktx 1.20 и Compose BOM 2026.12).

Тесты: JUnit 6 (`:domain`), JUnit 4 + Robolectric 4.18.1 (SDK 35) + Turbine + Truth (`:app`). Стиль: Spotless 8.12 + ktlint 1.8.

---

## 1. Ключевые архитектурные решения (ADR-кратко)

### ADR-1. DI — Hilt
Hilt (через KSP) — проверка графа на этапе компиляции, стандарт для Android/WorkManager (`HiltWorker`), `hiltViewModel()` в Compose. Koin быстрее компилируется, но ошибки графа ловятся только в рантайме. Скорость сборки компенсируем KSP + configuration cache + build cache.

### ADR-2. Модули Gradle
```
:app      — Android: ui (Compose), data (Room, DataStore, assets), platform (аудио, речь, уведомления), di
:domain   — чистый Kotlin/JVM: модели, интерфейсы репозиториев, use case'ы, движки (engine/*)
tools/    — не Gradle: Python-скрипты валидации контента и генерации аудио
```
`:domain` не зависит от Android SDK — движки FSRS, проверки ответов, симуляции лиг тестируются быстрыми JVM-тестами. Больше модулей не заводим: скорость сборки важнее изоляции для однокомандного проекта.

### ADR-3. TTS-голос Ingutė: заранее озвученные клипы + каскад fallback'ов
**Находка:** модель `RobertasTa/lt_LT-ingute-medium` (Piper VITS, 22 050 Гц, 63.5 МБ ONNX) использует
`phoneme_type: text` с собственной картой фонем (IPA + литовские знаки ударения `ˈ ˌ ˋ`).
Текст обязательно проходит через `phonemize_lithuanian.py`: espeak-ng (голос `lt`) → правки IPA →
расстановка ударения по словарю `lt_kirciai.tsv` (3 МБ) → раскрытие чисел (`skaiciu_pletiklis.py`).
«Голый» Piper/sherpa-onnx на устройстве без этого фонемизатора литовской речи не даст.

**Решение (рекомендуемое):** весь учебный контент известен на этапе сборки, поэтому
`tools/audio/render.py` озвучивает каждую уникальную литовскую строку контента (фразы, реплики
историй, слова и леммы) настоящим Piper ≥ 1.9 с фонемизатором Ingutė и кладёт клипы в
`assets/audio/` как Ogg/Opus (~24 кбит/с). Плюсы: максимальное качество (родной фонемизатор и
раскрытие чисел), APK ≈ +3–6 МБ вместо +90 МБ (модель + espeak-ng-data + onnxruntime),
мгновенное воспроизведение, нулевая нагрузка на CPU.

Скорость: воспроизведение через Media3 `setPlaybackSpeed(0.6…1.25)` с сохранением высоты тона
(Sonic). «Замедленно» = 0.7×.

**Каскад `SpeechOutput` (рантайм):**
1. `BundledClipSource` — клип Ingutė из `assets/audio/` по ключу: первые 16 hex-символов SHA-1 от UTF-8 текста
   после NFC, обрезки краёв и схлопывания пробелов (регистр и пунктуация сохраняются — они влияют на интонацию).
   Ключ считают одинаково `tools/audio/render.py` и `ClipKey` в `:domain`; тестовый вектор:
   `"Labas rytas!"` → `7ec518ca7cca242c`.
2. `SystemTtsSource` — Android `TextToSpeech` с `Locale("lt","LT")`, если язык доступен.
3. Нет ни того, ни другого → кнопки аудио показывают текст + бейдж «Нет голоса»; в Настройках —
   карточка-подсказка «Установите литовский голосовой пакет» (`TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA`).

**Реализация (Фаза 2).** `piper-tts` 1.9.2 содержит литовский фонемизатор (`phoneme_type: "lithuanian"`), поэтому
`render.py` использует его напрямую, без скриптов из репозитория голоса. Голос скачивается в
`tools/audio/cache/voice/` с закреплённой ревизией HF и проверкой SHA-256; venv — `tools/audio/.venv` (Python 3.12).
Озвучиваются: слова словаря и их примеры, примеры шпаргалок, все литовские строки упражнений (для `word_bank`/`translate`
RU→LT — первый эталон, для `cloze` — фраза с первым ответом, для `match_pairs` — левая часть пар), реплики и токены
историй, дриллы с подставленным ответом. Opus 24 кбит/с, 24 кГц, моно; длительность клипов 0,4–5,5 с;
616 клипов ≈ 2,3 МБ. `render.py --check` (без тяжёлых зависимостей) падает, если какого-то клипа нет.
Плеер: Media3 без оценки пропускной способности (`setResetOnNetworkTypeChange(false)`), так что за сетью он не следит.

**Бэклог (вне 5 фаз, при необходимости):** on-device Piper для произвольного текста — Kotlin-порт
фонемизатора + espeak-ng через NDK + `onnxruntime-android` 1.32. Интерфейс `SpeechOutput` сразу
проектируется так, чтобы этот источник подключался без изменений UI.

**Лицензия голоса:** NewGenLTU Open RAIL-D 1.0. Обязательства, которые выполняем:
`LICENSE-VOICE` поставляется в `assets/licenses/` и показывается в «О приложении»; атрибуция
*«Ingutė (lt_LT-ingute-medium), Robertas & Claude, grown from Reginutė»* + атрибуция LIEPA (CC BY 4.0)
и словаря ударений (CC BY 4.0); явная пометка «Голос синтезирован ИИ» рядом с настройкой голоса и
в онбординге (п. Attachment A c — раскрытие неречевой природы системы).

### ADR-4. Распознавание речи — только on-device
`SpeechRecognizer` с `lt-LT` допускается **только в офлайн-режиме**, чтобы не отправлять голос
в облако: API 31+ → `SpeechRecognizer.createOnDeviceSpeechRecognizer()`; API 33+ →
`checkRecognitionSupport()` для `lt-LT` (с таймаутом 2 с: некоторые распознаватели не отвечают); API < 31 →
всегда самопроверка (обычный распознаватель с `EXTRA_PREFER_OFFLINE` не гарантирует, что звук не уйдёт в облако).
Ошибка `ERROR_LANGUAGE_NOT_SUPPORTED/UNAVAILABLE` во время упражнения переключает сессию на самопроверку.
Если офлайн-распознавания литовского нет → режим самопроверки:
«Послушай эталон → Запиши себя (`MediaRecorder`, файл во временном кэше) → Прослушай оба
по очереди → Оцени себя (Похоже / Почти / Не похоже)». Разрешение `RECORD_AUDIO` запрашивается
при первом упражнении на говорение, отказ → упражнение пропускается без штрафа. Говорение никогда не считается
ошибкой: оценка `CORRECT` (распознано / «Похоже» / «Почти») или нейтральная `NEUTRAL` (пропуск / «Не похоже»).

### ADR-5. Детерминированная симуляция ботов
XP ботов — чистая функция от `(weekId, groupSeed, botId, hourIndex, playerPaceSnapshot)` на
генераторе SplitMix64. Догон симуляции идемпотентен: повторный запуск за тот же час ничего не меняет,
XP ботов никогда не уменьшается. Защита от перевода часов назад: `now < lastSimulatedAt` → симуляция
пропускается.

### ADR-6. Контент в JSON → Room
Контент живёт в `app/src/main/assets/curriculum/`, импортируется в Room при первом запуске и при
повышении версии модуля. Прогресс пользователя ссылается на контент по **стабильным строковым ID**
(`u01.l02.e05`), поэтому переимпорт контента не теряет прогресс.

---

## 2. Структура пакетов

```
app/src/main/java/app/kalbukas/
├── KalbukasApp.kt                 // @HiltAndroidApp, WorkManager config
├── MainActivity.kt
├── di/                            // Hilt-модули
├── data/
│   ├── db/                        // KalbukasDatabase, entity/, dao/, converters/, migrations/
│   ├── content/                   // ContentImporter, dto/ (kotlinx.serialization), ContentManifest
│   ├── prefs/                     // DataStore: SettingsStore, StreakStore
│   ├── repository/                // реализации интерфейсов из :domain
│   └── backup/                    // экспорт/импорт JSON
├── platform/
│   ├── audio/                     // SpeechOutput, BundledClipSource, SystemTtsSource, AudioPlayer
│   ├── speech/                    // SpeechInput (on-device recognizer), SelfCheckRecorder
│   ├── haptics/
│   ├── notifications/             // workers, каналы
│   └── time/                      // Clock, ZoneProvider (подменяются в тестах)
└── ui/
    ├── theme/                     // цвета, типографика, формы, CaseColors
    ├── components/                // общие компоненты (DiacriticBar, KButton, ProgressBar…)
    ├── navigation/                // KalbukasNavHost, BottomBar, маршруты
    ├── learn/  lesson/  review/  caselab/  stories/  league/  duel/  profile/  shop/  settings/  onboarding/

domain/src/main/kotlin/app/kalbukas/domain/
├── model/                         // Unit, Lesson, Exercise (sealed), VocabItem, Story, Case, …
├── repository/                    // интерфейсы
├── usecase/
└── engine/
    ├── fsrs/                      // FsrsScheduler, FsrsParameters, Card, Rating, ReviewLog
    ├── answer/                    // AnswerChecker, LtNormalizer
    ├── lesson/                    // LessonSession (state machine), XpCalculator
    ├── league/                    // LeagueSimulationEngine, BotArchetype, SplitMix64, WeekClock
    ├── duel/                      // GhostTimeline
    ├── gamification/              // StreakEngine, QuestEngine, AchievementEngine, Wallet rules
    └── random/                    // детерминированные RNG
```

---

## 3. Модель контента и JSON-схемы

Все файлы — UTF-8, NFC-нормализация литовского текста. Каталог:

```
assets/
├── curriculum/
│   ├── manifest.json
│   ├── units/u01.json … u03.json
│   ├── stories/s01.json … s03.json
│   ├── grammar/cases.json             // справочник падежей (таблицы окончаний)
│   ├── grammar/case_drills.json       // ≥ 30 контекстных дриллов
│   └── gamification/{bots,achievements,quests,shop,leagues}.json
├── audio/
│   ├── index.json                     // {"version":1,"voice":"lt_LT-ingute-medium","format":"ogg/opus",
│   │                                  //  "clips":{"<key>":{"f":"clips/7e/<key>.ogg","t":"<текст>"}}}
│   └── clips/<key[0:2]>/<key>.ogg     // Ogg/Opus клипы Ingutė
└── licenses/LICENSE-VOICE, ATTRIBUTION.md
```

### 3.1 Общие соглашения
- **ID** — стабильные, иерархические, ASCII: `u01`, `u01.l03`, `u01.l03.e07`, `v.kava`, `s02.l05`.
  Удалённые ID никогда не переиспользуются.
- **Литовский текст**: поле `lt`; опциональное `ltStress` — та же строка со знаками ударения
  (комбинируемые U+0300 grave, U+0301 acute, U+0303 tilde). Проверка ответов всегда идёт по `lt`.
- **Русский текст**: поле `ru`.
- **Падежи** (коды → отображение):

| Код | Литовский | Русский аналог | Вопросы | Цвет (свет/тёмн.) |
|---|---|---|---|---|
| `NOM` | Vardininkas | именительный | kas? | `#3B6EA8` / `#8DB4E2` |
| `GEN` | Kilmininkas | родительный | ko? | `#8E5BB5` / `#C9A6E6` |
| `DAT` | Naudininkas | дательный | kam? | `#2E8B7A` / `#7FD1C1` |
| `ACC` | Galininkas | винительный | ką? | `#C0532B` / `#F0A07F` |
| `INS` | Įnagininkas | творительный | kuo? | `#A3772A` / `#E4C07A` |
| `LOC` | Vietininkas | местный (предложный) | kur? kame? | `#3F7D3A` / `#94CE8D` |
| `VOC` | Šauksmininkas | звательный | — | `#B23A5E` / `#EE93B0` |

- **Морфологические теги токена**: `pos` ∈ {`NOUN`,`VERB`,`ADJ`,`ADV`,`PRON`,`NUM`,`PREP`,`CONJ`,`PART`,`INTJ`,`PUNCT`};
  `case`, `num` ∈ {`SG`,`PL`}, `gender` ∈ {`M`,`F`}, `tense` ∈ {`PRES`,`PAST`,`PAST_FREQ`,`FUT`},
  `person` ∈ {`1`,`2`,`3`}, `mood` ∈ {`IND`,`COND`,`IMP`}.

### 3.2 `manifest.json`
```json
{
  "schemaVersion": 1,
  "contentVersion": 3,
  "modules": [
    { "id": "u01", "file": "units/u01.json", "version": 1, "sha256": "…" },
    { "id": "u02", "file": "units/u02.json", "version": 1, "sha256": "…" }
  ],
  "stories": [ { "id": "s01", "file": "stories/s01.json", "version": 1, "sha256": "…" } ],
  "grammar":  [ { "id": "cases", "file": "grammar/cases.json", "version": 1, "sha256": "…" },
                { "id": "case_drills", "file": "grammar/case_drills.json", "version": 1, "sha256": "…" } ],
  "gamification": [ { "id": "bots", "file": "gamification/bots.json", "version": 1, "sha256": "…" } ]
}
```
Импорт: для каждого файла сравниваем `version` с `content_meta.version`; изменился → в одной
транзакции удаляем контент этого файла и вставляем заново. `sha256` проверяется в debug-сборке и
тестом `ContentIntegrityTest`. `schemaVersion` > поддерживаемой → импорт файла пропускается с
логом (forward compatibility).

### 3.3 Модуль (Unit) — `units/u02.json`
```json
{
  "id": "u02",
  "version": 1,
  "order": 2,
  "standalone": false, // опционально: независимый всегда открытый модуль вне FSRS, дуэлей и общих ошибок
  "level": "A1",
  "title": "Kavinėje",
  "titleRu": "В кафе: еда, числа, покупки",
  "icon": "coffee",
  "cheatSheet": {
    "id": "u02.cs",
    "pages": [
      {
        "title": "Galininkas — «что? кого?»",
        "lessonIds": ["u02.l01", "u02.l02"],
        "blocks": [
          { "type": "text", "ru": "Прямое дополнение после большинства глаголов стоит в Galininkas (винительном падеже)." },
          { "type": "table", "case": "ACC",
            "header": ["Vardininkas", "Galininkas"],
            "rows": [["kava", "kavą"], ["pienas", "pieną"], ["arbata", "arbatą"], ["sūris", "sūrį"]] },
          { "type": "example", "lt": "Aš geriu kavą.", "ru": "Я пью кофе.", "highlight": ["kavą"] },
          { "type": "tip", "ru": "Короткая практическая подсказка или частая ошибка." }
        ]
      }
    ]
  },
  "vocabulary": [
    { "id": "v.kava", "lt": "kava", "ltStress": "kavà", "ru": "кофе", "pos": "NOUN", "gender": "F",
      "forms": { "GEN.SG": "kavos", "ACC.SG": "kavą", "INS.SG": "kava", "LOC.SG": "kavoje" },
      "example": { "lt": "Prašom vieną kavą.", "ru": "Один кофе, пожалуйста.", "highlight": ["kavą"] } }
  ],
  "lessons": [
    {
      "id": "u02.l01",
      "order": 1,
      "title": "Užsakome kavą",
      "titleRu": "Заказываем кофе",
      "newVocab": ["v.kava", "v.arbata", "v.pienas"],
      "exercises": [ /* 8–12 объектов, см. 3.4 */ ]
    }
  ]
}
```

### 3.4 Упражнения (дискриминатор `type`)
Общие поля: `id`, `type`, `vocabRefs` (какие единицы тренирует — для FSRS и журнала ошибок),
опционально `grammarTag` (например `ACC.SG`) для раздела «Ошибки» и дриллов.

```jsonc
// 1. Сборка из облака слов. direction: "LT_RU" | "RU_LT"
{ "id": "u02.l01.e01", "type": "word_bank", "direction": "RU_LT",
  "prompt": "Я пью кофе с молоком.",
  "answer": ["Aš", "geriu", "kavą", "su", "pienu"],
  "acceptedAlternatives": [["Geriu", "kavą", "su", "pienu"]],
  "distractors": ["kava", "pienas", "valgau"],
  "vocabRefs": ["v.kava", "v.pienas"] }

// 2. Ввод перевода (Active Recall)
{ "id": "u02.l01.e02", "type": "translate", "direction": "RU_LT",
  "prompt": "Спасибо!", "accepted": ["Ačiū!", "Ačiū labai!", "Labai ačiū!"],
  "vocabRefs": ["v.aciu"] }

// 3. Cloze Deletion. "___" — ровно один пропуск. options — опционально (тогда это выбор, иначе ввод)
{ "id": "u02.l01.e03", "type": "cloze",
  "lt": "Prašom vieną ___ su pienu.", "ru": "Один кофе с молоком, пожалуйста.",
  "accepted": ["kavą"], "hint": "kava → Galininkas", "options": ["kava", "kavą", "kavos"],
  "grammarTag": "ACC.SG", "vocabRefs": ["v.kava"] }

// 4. Аудирование. mode: "assemble" (облако слов) | "type"
{ "id": "u02.l01.e04", "type": "listen", "mode": "type",
  "lt": "Kiek kainuoja arbata?", "ru": "Сколько стоит чай?",
  "accepted": ["Kiek kainuoja arbata?"], "vocabRefs": ["v.arbata", "v.kainuoti"] }

// 5. Сопоставление пар (до 5 пар). kind: "LT_RU"
{ "id": "u02.l01.e05", "type": "match_pairs", "kind": "LT_RU",
  "pairs": [["kava", "кофе"], ["arbata", "чай"], ["pienas", "молоко"], ["vanduo", "вода"], ["duona", "хлеб"]],
  "vocabRefs": ["v.kava", "v.arbata", "v.pienas", "v.vanduo", "v.duona"] }

// 6. Диалоговый выбор
{ "id": "u02.l01.e06", "type": "dialogue_choice", "situation": "CAFE",
  "context": [ { "speaker": "Padavėja", "lt": "Laba diena! Ko norėtumėte?", "ru": "Добрый день! Что желаете?" } ],
  "options": [
    { "lt": "Vieną kavą, prašom.", "ru": "Один кофе, пожалуйста.", "correct": true },
    { "lt": "Aš esu kava.", "ru": "Я — кофе.", "correct": false, "why": "«esu» — «я есть»; здесь нужен заказ." },
    { "lt": "Iki pasimatymo!", "ru": "До свидания!", "correct": false, "why": "Это прощание." }
  ], "vocabRefs": ["v.kava"] }

// 7. Shadowing
{ "id": "u02.l01.e07", "type": "shadowing",
  "lt": "Prašom sąskaitą.", "ru": "Счёт, пожалуйста.", "vocabRefs": ["v.saskaita"] }
```
`situation` ∈ {`CAFE`,`SHOP`,`TRANSPORT`,`DOCTOR`,`MEETING`,`CITY`,`HOME`}.

### 3.5 Мини-история — `stories/s01.json`
```json
{
  "id": "s01",
  "version": 1,
  "level": "A1",
  "title": "Rytinė kava",
  "titleRu": "Утренний кофе",
  "requiresUnit": "u02",
  "lines": [
    {
      "id": "s01.l01",
      "speaker": "Pasakotojas",
      "lt": "Ona eina į kavinę.",
      "ru": "Она идёт в кафе.",
      "tokens": [
        { "t": "Ona", "lemma": "Ona", "pos": "NOUN", "case": "NOM", "num": "SG", "gender": "F", "ru": "Она (имя)" },
        { "t": "eina", "lemma": "eiti", "pos": "VERB", "tense": "PRES", "person": "3", "ru": "идёт" },
        { "t": "į", "lemma": "į", "pos": "PREP", "ru": "в (куда?) + Galininkas" },
        { "t": "kavinę", "lemma": "kavinė", "pos": "NOUN", "case": "ACC", "num": "SG", "gender": "F", "ru": "кафе", "vocabRef": "v.kavine" },
        { "t": ".", "pos": "PUNCT" }
      ]
    }
  ],
  "questions": [
    { "id": "s01.q01", "ru": "Куда идёт Она?",
      "options": ["В магазин", "В кафе", "Домой"], "correctIndex": 1 }
  ]
}
```
Конкатенация `tokens[].t` обязана давать `lt` — проверяется валидатором. Пробел ставится перед каждым
токеном, кроме первого и кроме «приклеенных»: `glue` по умолчанию `true` для `PUNCT` и `false` для слов;
явное `"glue": false` у тире в середине фразы даёт пробел перед ним. «Добавить в повторение» на слове создаёт карточку
с контекстом этой строки и выделенной формой слова: со `vocabRef` — карточку словаря (id = `vocabRef`), без него —
пользовательскую `user.<lemma>` с переводом токена в `fsrs_card.userRu`. Уже существующая карточка не меняется.
Экран истории: построчное аудио (клип строки) и «Слушать всю историю» с подсветкой текущей строки и автопрокруткой;
перевод строки по кнопке или для всех строк сразу; нажатие на слово — карточка с переводом, леммой, частью речи,
числом, родом, временем/лицом/наклонением и падежом (цвет и название из `cases.json`). После вопросов — «Завершить»:
`10 XP` (источник `STORY`) один раз за историю в локальный день, запись в `story_progress`.
`requiresUnit` пока только рекомендация: истории не блокируются.

### 3.6 Падежи — `grammar/cases.json` и `grammar/case_drills.json`
```json
{ "version": 1,
  "cases": [
    { "code": "LOC", "name": "Vietininkas", "nameRu": "Местный", "questions": ["kur?", "kame?"],
      "usageRu": ["Где находится предмет или действие: mieste, Vilniuje, kavinėje"],
      "endings": [
        { "paradigm": "-as (miestas)", "sg": "-e (mieste)",     "pl": "-uose (miestuose)" },
        { "paradigm": "-is (brolis)",  "sg": "-yje (brolyje)",  "pl": "-iuose (broliuose)" },
        { "paradigm": "-us (turgus)",  "sg": "-uje (turguje)",  "pl": "-uose (turguose)" },
        { "paradigm": "-ius (Vilnius)","sg": "-iuje (Vilniuje)","pl": "-iuose" },
        { "paradigm": "-a (mama)",     "sg": "-oje (mamoje)",   "pl": "-ose (mamose)" },
        { "paradigm": "-ė (gatvė)",    "sg": "-ėje (gatvėje)",  "pl": "-ėse (gatvėse)" }
      ] }
  ] }
```
```json
{ "version": 1,
  "drills": [
    { "id": "cd.001", "case": "LOC", "lemma": "Vilnius", "lt": "Aš gyvenu ___.", "ru": "Я живу в Вильнюсе.",
      "accepted": ["Vilniuje"], "options": ["Vilnius", "Vilniuje", "Vilniaus"], "level": "A1" },
    { "id": "cd.002", "case": "GEN", "lemma": "laikas", "lt": "Neturiu ___.", "ru": "У меня нет времени.",
      "accepted": ["laiko"], "options": ["laikas", "laiką", "laiko"], "level": "A1",
      "noteRu": "После отрицания прямое дополнение переходит в Kilmininkas." }
  ] }
```
*(Примеры здесь иллюстрируют формат; полные таблицы и формулировки пишутся в Фазе 1 и проходят лингвистическую проверку.)*

### 3.7 Боты и лиги — `gamification/bots.json`, `leagues.json`
```json
{
  "version": 1,
  "namePool": [
    { "id": "b.jonas", "name": "Jonas", "avatar": "bear" },
    { "id": "b.ruta",  "name": "Rūta",  "avatar": "stork" },
    { "id": "b.mantas","name": "Mantas","avatar": "lynx" }
  ],
  "archetypes": {
    "SPRINTER": {
      "hourWeights":   [0,0,0,0,0,0,0.3,0.9,1,0.8,0.5,0.4,0.4,0.3,0.3,0.3,0.3,0.3,0.4,0.4,0.3,0.2,0.1,0],
      "weekdayFactor": [1.8,1.5,1.1,0.8,0.6,0.5,0.4],
      "sessionXp": [10, 15, 20]
    },
    "STEADY": {
      "hourWeights":   [0,0,0,0,0,0,0.2,0.4,0.5,0.5,0.5,0.6,0.7,0.6,0.5,0.5,0.5,0.6,0.7,0.7,0.6,0.4,0.2,0.1],
      "weekdayFactor": [1,1,1,1,1,1,1],
      "dailyXpClamp": [40, 80],
      "sessionXp": [10, 15]
    },
    "NIGHT_OWL":       { "hourWeights": "…", "weekdayFactor": [1,1,1,1,1.1,1.2,1], "sessionXp": [10, 15, 20] },
    "WEEKEND_WARRIOR": { "hourWeights": "…", "weekdayFactor": [0.4,0.4,0.5,0.6,1.4,2.2,2.0], "sessionXp": [15, 20, 25] },
    "RIVAL":           { "hourWeights": "…", "weekdayFactor": [1,1,1,1,1,1,1], "followPlayer": true, "sessionXp": [10, 15, 20] }
  },
  "groupComposition": { "SPRINTER": 3, "STEADY": 5, "NIGHT_OWL": 3, "WEEKEND_WARRIOR": 3, "RIVAL": 1 }
}
```
```json
{ "version": 1,
  "leagues": [
    { "tier": 1, "id": "GINTARO", "name": "Gintaro lyga",  "nameRu": "Янтарная",     "botDailyXp": [20, 90] },
    { "tier": 2, "id": "AZUOLO",  "name": "Ąžuolo lyga",   "nameRu": "Дубовая",      "botDailyXp": [30, 120] },
    { "tier": 3, "id": "KURSIU",  "name": "Kuršių lyga",   "nameRu": "Куршская",     "botDailyXp": [40, 160] },
    { "tier": 4, "id": "TRAKU",   "name": "Trakų lyga",    "nameRu": "Тракайская",   "botDailyXp": [60, 200] },
    { "tier": 5, "id": "GEDIMINO","name": "Gedimino lyga", "nameRu": "Гедиминаса",   "botDailyXp": [80, 260] },
    { "tier": 6, "id": "VYCIO",   "name": "Vyčio lyga",    "nameRu": "Витиса",       "botDailyXp": [100, 340] }
  ],
  "promoteTop": 5, "demoteBottom": 3, "groupSize": 16,
  "rewards": { "place1": 50, "place2": 30, "place3": 20, "promotion": 10 }
}
```

### 3.8 Достижения, квесты, магазин
```json
// achievements.json — пороги Бронза/Серебро/Золото
{ "version": 1, "achievements": [
  { "id": "ach.ugnis",      "titleRu": "Огонь серии",        "metric": "STREAK_DAYS",         "tiers": [7, 30, 100],     "rewardGintarai": [20, 60, 200] },
  { "id": "ach.zodynas",    "titleRu": "Словарный запас",    "metric": "CARDS_LEARNED",       "tiers": [50, 200, 500],   "rewardGintarai": [20, 60, 150] },
  { "id": "ach.tobulas",    "titleRu": "Без единой ошибки",  "metric": "PERFECT_LESSONS",     "tiers": [5, 20, 50],      "rewardGintarai": [20, 50, 120] },
  { "id": "ach.linksniai",  "titleRu": "Мастер падежей",     "metric": "CASE_DRILLS_CORRECT", "tiers": [50, 200, 500],   "rewardGintarai": [20, 50, 120] },
  { "id": "ach.cempionas",  "titleRu": "Чемпион лиги",       "metric": "LEAGUE_FIRST_PLACES", "tiers": [1, 3, 10],       "rewardGintarai": [30, 80, 200] },
  { "id": "ach.kopejas",    "titleRu": "Восхождение",        "metric": "HIGHEST_LEAGUE_TIER", "tiers": [3, 5, 6],        "rewardGintarai": [30, 80, 200] },
  { "id": "ach.dvikova",    "titleRu": "Дуэлянт",            "metric": "DUELS_WON",           "tiers": [1, 10, 50],      "rewardGintarai": [10, 50, 150] },
  { "id": "ach.skaitytojas","titleRu": "Читатель",           "metric": "STORIES_COMPLETED",   "tiers": [1, 3, 10],       "rewardGintarai": [10, 40, 100] },
  { "id": "ach.kartotojas", "titleRu": "Повторение — мать учения", "metric": "FSRS_REVIEWS",  "tiers": [100, 1000, 5000],"rewardGintarai": [20, 80, 250] },
  { "id": "ach.paukstis",   "titleRu": "Ранняя пташка",      "metric": "LESSONS_BEFORE_9",    "tiers": [5, 20, 50],      "rewardGintarai": [15, 40, 100] },
  { "id": "ach.peleda",     "titleRu": "Ночная сова",        "metric": "LESSONS_AFTER_22",    "tiers": [5, 20, 50],      "rewardGintarai": [15, 40, 100] },
  { "id": "ach.xp",         "titleRu": "Коллекционер XP",    "metric": "TOTAL_XP",            "tiers": [1000, 5000, 20000],"rewardGintarai": [20, 80, 250] },
  { "id": "ach.klaidos",    "titleRu": "Работа над ошибками","metric": "MISTAKES_FIXED",      "tiers": [10, 50, 200],    "rewardGintarai": [15, 40, 120] },
  { "id": "ach.kalbetojas", "titleRu": "Говорун",            "metric": "SHADOWING_DONE",      "tiers": [10, 50, 200],    "rewardGintarai": [15, 40, 120] }
] }

// quests.json — шаблоны; ежедневно выбираются 3 (1 лёгкий, 1 средний, 1 сложный) детерминированно по дате
{ "version": 1, "templates": [
  { "id": "q.xp",      "difficulty": "EASY",   "metric": "XP_TODAY",          "targets": [30, 60, 90], "textRu": "Набери {n} XP" },
  { "id": "q.perfect", "difficulty": "MEDIUM", "metric": "PERFECT_LESSONS",   "targets": [1],          "textRu": "Пройди урок без ошибок" },
  { "id": "q.review",  "difficulty": "MEDIUM", "metric": "FSRS_REVIEWS",      "targets": [15, 25],     "textRu": "Повтори {n} карточек" },
  { "id": "q.story",   "difficulty": "EASY",   "metric": "STORIES_COMPLETED", "targets": [1],          "textRu": "Прочитай мини-историю" },
  { "id": "q.cases",   "difficulty": "HARD",   "metric": "CASE_DRILLS_CORRECT","targets": [20],        "textRu": "Ответь верно на {n} дриллов падежей" },
  { "id": "q.duel",    "difficulty": "HARD",   "metric": "DUELS_WON",         "targets": [1],          "textRu": "Выиграй блиц-дуэль" }
], "rewardGintarai": { "EASY": 10, "MEDIUM": 15, "HARD": 20, "allThreeBonus": 15 } }

// shop.json
{ "version": 2, "items": [
  { "id": "shop.freeze",  "kind": "STREAK_FREEZE", "price": 200, "maxOwned": 2,
    "titleRu": "Заморозка серии", "descriptionRu": "Сохранит серию, если пропустишь день" },
  { "id": "shop.boost2x", "kind": "XP_BOOST", "price": 100, "multiplier": 2.0, "durationMin": 15 },
  { "id": "shop.hearts",  "kind": "HEART_REFILL", "price": 50 },
  { "id": "acc.scarf_amber",    "kind": "MASCOT_ACCESSORY", "price": 150, "slot": "NECK" }
] }
```

---

## 4. База данных (Room, `kalbukas.db`)

Контентные таблицы перезаписываются импортом; пользовательские — никогда.

**Контент:** `content_meta(fileId PK, version, importedAt)`, `unit`, `lesson`, `exercise(id PK, lessonId, order, type, payloadJson)`,
`vocab_item(id PK, lt, ltStress, ru, pos, gender, formsJson, exampleJson, unitId)`, `cheat_sheet`, `story`, `story_line(id, storyId, order, speaker, lt, ru, tokensJson)`,
`story_question`, `case_info`, `case_drill`, `bot_profile`, `achievement_def`, `quest_template`, `shop_item`, `league_def`,
`content_config(key PK, json)` — правила, которые не являются строками таблиц: поведение ботов (`bots.behaviour`),
правила лиг (`leagues.rules`), награды квестов (`quests.rewards`).

> Упражнения хранятся как `payloadJson` (полиморфный sealed-класс через kotlinx.serialization): типов много,
> по полям упражнений не делаем SQL-запросов. Поля, по которым фильтруем (`type`, `lessonId`), вынесены в колонки.

**Пользователь:**
| Таблица | Ключевые поля |
|---|---|
| `lesson_progress` | `lessonId PK, status(LOCKED/AVAILABLE/COMPLETED), bestAccuracy, completions, lastCompletedAt` |
| `fsrs_card` | `id PK, vocabId?, userLemma?, userRu? (v2), contextLt, contextRu, highlight (JSON-массив), state, due, stability, difficulty, elapsedDays, scheduledDays, reps, lapses, step, lastReview, createdAt` |
| `fsrs_review_log` | `id, cardId, rating, state, due, stability, difficulty, elapsedDays, reviewedAt, durationMs` |
| `mistake` | `id, exerciseId?, drillId?, grammarTag?, vocabRefs, userAnswer, expected, createdAt, fixedAt?, fixCount` |
| `xp_event` | `id, amount, source(LESSON/MISTAKES/REVIEW/STORY/DRILL/DUEL/QUEST/ACHIEVEMENT), multiplier, at, localDate, weekId` |
| `wallet_tx` | `id, delta, reason, refId, at` (баланс = SUM) |
| `inventory` | `itemId PK, count, activeUntil?, equipped` |
| `league_state` | `id=1, currentTier, currentWeekId, lastSimulatedAt, groupSeed` |
| `league_member` | `weekId, memberId, isPlayer, botProfileId?, archetype, xp, dailyTarget, rubberBand` (PK weekId+memberId) |
| `league_history` | `weekId PK, tier, rank, playerXp, outcome(PROMOTED/STAYED/DEMOTED)` |
| `daily_quest` | `localDate, slot, templateId, target, progress, claimed` |
| `achievement_progress` | `achievementId PK, value, tierReached, unlockedAt` |
| `duel_result` | `id, botProfileId, playerScore, botScore, won, at` |
| `activity_day` | `localDate PK, xp, lessons, reviews, frozen(bool)` (календарь стрика) |
| `story_progress` (v2) | `storyId PK, completions, bestCorrect, lastCompletedAt` |

DataStore (`settings`): `answerStrictness(SOFT/STRICT)`, `showStress`, `ttsSpeed`, `slowSpeed`, `autoplayAudio`,
`challengeMode`, `hearts`, `heartsUpdatedAt`, `dailyGoalXp(10/20/30/50)`, `reminderTime`, `notificationsEnabled`,
`theme`, `equippedAccessories`, `onboardingDone`, `speakingEnabled`.
DataStore (`streak`): `currentStreak`, `longestStreak`, `lastActiveDate`. Число заморозок хранится только в `inventory` (`shop.freeze`).

Миграции: `exportSchema = true`, схемы в `app/schemas/`, ручные `Migration` в `data/db/migrations/` и тест на каждую.
`MigrationTest` (Robolectric) строит БД ровно по `1.json`, наполняет её и открывает текущей Room — Room сверяет все
таблицы с текущей схемой. **v1 → v2 (Фаза 3):** `fsrs_card.userRu TEXT NULL`, новая таблица `story_progress`.
**v2 → v3:** `unit.standalone INTEGER NOT NULL DEFAULT 0` для независимого модуля подготовки к экзамену по Конституции.

---

## 5. Движки (`:domain/engine`)

### 5.1 FSRS-5
Состояния `NEW → LEARNING → REVIEW ⇄ RELEARNING`; оценки `AGAIN=1, HARD=2, GOOD=3, EASY=4`.
Параметры по умолчанию (19 весов FSRS-5):
```
w = [0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192,
     1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621]
DECAY = -0.5;  FACTOR = 19/81;  desiredRetention = 0.9;  maximumInterval = 36500
learningSteps = [1 мин, 10 мин];  relearningSteps = [10 мин];  fuzz = on (сид = hash(cardId, reps))
```
Формулы:
- Извлекаемость: `R(t,S) = (1 + FACTOR·t/S)^DECAY`
- Интервал: `I(S) = S/FACTOR · (r^(1/DECAY) − 1)`, округление, `1 ≤ I ≤ maximumInterval`
- Начальные: `S₀(G) = w[G−1]`; `D₀(G) = w₄ − e^(w₅·(G−1)) + 1`, clamp `[1,10]`
- Сложность: `D' = D − w₆·(G−3)`; линейное затухание `D'' = D + (D' − D)·(10 − D)/9`;
  возврат к среднему `D''' = w₇·D₀(4) + (1 − w₇)·D''`, clamp `[1,10]`
- Успешное повторение: `S'ᵣ = S·(1 + e^w₈·(11−D)·S^(−w₉)·(e^(w₁₀·(1−R)) − 1)·h·b)`, `h = w₁₅` для HARD, `b = w₁₆` для EASY
- Забывание: `S'_f = min(w₁₁·D^(−w₁₂)·((S+1)^w₁₃ − 1)·e^(w₁₄·(1−R)), S / e^(w₁₇·w₁₈))` (как в py-fsrs 5.x)
- Краткосрочное (в тот же день): `S' = S·e^(w₁₇·(G − 3 + w₁₈))`

API: `FsrsScheduler.preview(card, now): Map<Rating, SchedulingInfo>` (для подписей «через 10 мин / 3 дн / 8 дн»)
и `review(card, rating, now): Pair<Card, ReviewLog>`. Время — `java.time.Instant`/`Duration` через инжектируемый `java.time.Clock`.
Тесты: эталонные последовательности против py-fsrs 5.1.3 (значения зафиксированы в `FsrsGoldenTest`: 7 сценариев,
включая забывание, «Трудно» на шагах, просроченные и ранние повторения).

Детали, совпадающие с py-fsrs 5.x: `NEW` ведёт себя как `LEARNING` на шаге 0 без S/D; `S₀ ≥ 0.1`; прошедшие дни —
целые сутки (`floor`); «в тот же день» (< 1 сут.) — краткосрочная формула и в `REVIEW`; «Трудно» на шаге 0 —
среднее первых двух шагов (5,5 мин); округление интервала — к ближайшему чётному при .5. Fuzz — диапазоны py-fsrs
(для интервалов ≥ 2,5 дн.), но вместо `random()` — `SplitMix64(seedOf(cardId, reps))`, поэтому превью кнопок
совпадает с реальной оценкой.

Сессия «Умного повторения» (`ReviewSession`): до 20 карточек; сначала `LEARNING/RELEARNING`, затем `REVIEW` по `due`,
затем новые; новых — не больше 15 в локальные сутки (считаются по `fsrs_review_log` с `state = NEW`). Карточка,
чей новый `due` ≤ сейчас + 20 мин, возвращается в конец очереди (как learn-ahead в Anki), так что сессия кончается,
когда все карточки ушли с коротких шагов. Каждая оценка сохраняется сразу; XP (`1` за карточку, ≤ 20, источник
`REVIEW`) и `activity_day.reviews` пишутся в конце или при выходе.
Экран: фраза-контекст с выделенным словом и аудио → «Показать ответ» → слово (с ударением, если включено и есть в
словаре), перевод, перевод фразы → 4 кнопки с прогнозом интервала («1 мин», «10 мин», «16 дн»).

Наполнение колоды: по завершении урока каждая `vocabRef` из `newVocab` становится карточкой
(`NEW`, id = id слова) с контекстом = `example` слова; у фраз без примера контекстом служит сама фраза.
Повторное прохождение урока карточки не дублирует. Неверный ответ в любом режиме ставит уже виденные карточки
его `vocabRefs` на `due = now` (без изменения S/D — на них влияет только оценка в режиме повторения).

### 5.2 Проверка ответов (`AnswerChecker`)
Нормализация `LtNormalizer.normalize(s)`: NFC → lowercase (Locale `lt`) → удалить знаки ударения
(NFD, затем убрать только U+0300/U+0301/U+0303, сохранив U+0328 ˛, U+030C ˇ, U+0307 ˙, U+0304 ¯) → NFC →
убрать пунктуацию `.,!?;:"'«»„“—–-()` → схлопнуть пробелы → trim.

Результат (`AnswerVerdict`):
1. `CORRECT` — совпадение с любым `accepted` (или вариантом из `acceptedAlternatives`).
2. `CORRECT_DIACRITICS` — совпадение после снятия диакритики (`ą→a, č→c, ę→e, ė→e, į→i, š→s, ų→u, ū→u, ž→z`).
   Мягкий режим: засчитано + «Обрати внимание на диакритику: **ačiū**». Строгий: `WRONG`.
3. `CORRECT_TYPO` — расстояние Левенштейна = 1, слово ≥ 6 букв, правка **не** в последних 3 буквах слова
   (зона окончаний — именно её мы тренируем). Только для `translate`/`listen`; для `cloze` и дриллов падежей отключено.
4. `WRONG` — с ближайшим эталоном для показа и подсветкой расхождения.

Порядок слов: для `word_bank` сравнение по последовательности токенов; для `translate` допустимые
перестановки задаются в `accepted` явно (литовский порядок свободный — автогенерация перестановок даёт ложные положительные).

### 5.3 Сессия урока
`LessonSession` — конечный автомат: `Exercise(i) → Checked(verdict) → Exercise(i+1) … → Finished(summary)`.
Ошибочные упражнения повторяются в конце урока (один раз). Комбо: 3+ правильных подряд → анимация и
`+1 XP` за каждый ответ комбо (макс. +5 за урок).
XP: урок `15` + идеальный `+5` + комбо ≤ `5`; ×1.25 в режиме вызова; ×2 при активном бустере.
Повторение: `1 XP` за карточку (≤ 20 за сессию). История: `10 XP` (раз в день на историю). Дриллы: `1 XP` за верный
с первой попытки (≤ 10 за сессию), без Gintarai, источник `DRILL`.
Дриллы падежей идут через тот же `LessonSession` (режим `DRILL`) как `cloze` с вариантами: дрилл одного падежа —
все его дриллы (4–7), смешанный — 10 из всех; порядок — `SplitMix64` с сидом «падеж + локальная дата».
Ошибки дриллов (id `cd.*`, `grammarTag` = код падежа) попадают в «Исправить ошибки».
Дуэль: победа `15`, поражение `5`. Сердца (режим вызова): 5, `−1` за ошибку, `+1` каждые 30 мин, 0 → урок прерывается без XP.
Gintarai: урок `5`, идеальный `+5`, квесты и места в лиге — по JSON.

Оценки: `CORRECT`, `WRONG`, `NEUTRAL` (говорение: не влияет на комбо, точность и сердца). Точность — доля верных с первой
попытки среди оценённых заданий. «Идеальный» — ни одного `WRONG`, включая повторы.
«Исправить ошибки»: до 12 последних открытых ошибок (по одной на задание), те же правила повтора; `1 XP` за задание,
верно решённое в последней попытке (≤ 10), без Gintarai, источник XP — `MISTAKES`; такие ошибки закрываются.
В обычном уроке ошибка закрывается, только если задание решено с первой попытки; неверный ответ записывается в журнал,
если у задания ещё нет открытой ошибки. Сердца хранятся в DataStore `settings` (`hearts`, `hearts_updated_at`).
Раскладка плиток и вариантов перемешивается `SplitMix64` с сидом `hash(exerciseId) + attempt`.

### 5.4 Лиги (`LeagueSimulationEngine`)
- **Неделя:** `weekId = ISO-неделя` (`2026-W51`), начало — понедельник 00:00 локального времени, конец — воскресенье 23:59:59.999.
- **Группа:** игрок + 15 ботов. Состав по `groupComposition`, имена — из `namePool` без повторов (сид = `groupSeed`).
  `dailyTarget` бота ~ U(`botDailyXp`) лиги, далее модифицируется архетипом.
- **Почасовой шаг** для бота `b` и часа `h` (от начала недели):
  `p = clamp(hourWeights[hod] · weekdayFactor[dow] · k, 0, 0.95)`, где `k` калибрует ожидаемое
  дневное число сессий под `dailyTarget`; при `rng(weekId,groupSeed,b,h) < p` бот получает `sessionXp`
  (случайный элемент) — XP растёт «уроками», как у живого человека.
- **Rival:** `dailyTarget = clamp(playerAvgDailyXp · U(0.9, 1.1), лига_мин·0.5, лига_макс·2)`.
- **Rubber-banding:** 2–3 бота с наибольшим `dailyTarget` получают `rubberBand ∈ [0.85, 1.15]`; их цель
  мягко подтягивается: `target' = target + 0.35·(playerPace·rubberBand − target)`, ограничение ±40% от исходной.
  `playerPace` = средний XP игрока за прошедшие дни недели (снимок на момент симуляции часа).
- **Догон:** при открытии приложения/вкладки `simulate(from = lastSimulatedAt, to = min(now, weekEnd))` почасово.
- **Финал недели:** если `now ≥ weekEnd`, досимулировать до `weekEnd`, рассчитать место (тай-брейк: XP, затем
  кто раньше набрал), применить правила: топ-5 вверх (кроме лиги 6), последние 3 вниз (кроме лиги 1),
  выдать награды, записать `league_history`. Игрок с 0 XP за неделю не повышается.
  Пропущенные недели без активности игрока не формируют группы (лига сохраняется).
- **Блиц-дуэль:** 120 с, быстрые задания (выбор перевода, пары) из изученной лексики. «Призрак» бота — заранее
  сгенерированная временная шкала `[(t_i, correct_i)]`: среднее время ответа 3–6 с и точность 70–95% зависят от
  лиги и архетипа. Полоса прогресса соперника интерполирует шкалу в реальном времени. Победа — по числу верных,
  при равенстве — по времени последнего верного.

### 5.5 Серия, квесты, достижения
- День «активный», если получен хотя бы 1 XP. Серия считается по `activity_day` в локальных датах.
- При первом открытии дня: если вчера неактивно и `freeze > 0` → тратим заморозку (`frozen = true`), серия сохраняется;
  пропусков больше, чем заморозок → серия сбрасывается.
- Квесты: 3 в день, выбор детерминированный (`seed = localDate`), прогресс обновляется событиями домена
  (`DomainEvent`: `LessonCompleted`, `CardReviewed`, `StoryCompleted`, `DrillAnswered`, `DuelFinished`, `XpGained`).
- Достижения подписаны на те же события через `AchievementEngine` (чистые функции метрика → уровень).

---

## 6. UI / UX

### 6.1 Навигация
Bottom bar (5 вкладок): **Учиться** · **Повторение** · **Истории** · **Лига** · **Профиль**.
Полноэкранные маршруты без bottom bar: `lesson/{id}`, `cheatsheet/{unitId}`, `review/session`, `caselab/{case}`
(справочник падежа), `caselab/drill/{case|MIX}`,
`story/{id}`, `duel/{botId}`, `mistakes/session`, `shop`, `settings`, `achievements`, `onboarding`, `about`.
Навигация — type-safe маршруты Navigation Compose (`@Serializable` объекты).

### 6.2 Дизайн-система
| Токен | Светлая | Тёмная |
|---|---|---|
| `primary` (янтарь) | `#D98A1F` | `#F2B45A` |
| `secondary` (балтийский хвойный) | `#1F5C4A` | `#6FB89F` |
| `background` | лён `#F7F2E8` | сланец `#1C2124` |
| `surface` | `#FFFBF3` | `#252B2F` |
| `error` | `#B3261E` | `#F2B8B5` |
| `success` | `#2E7D4F` | `#7DD3A0` |

Типографика: Playfair Display (заголовки, маюскульные цифры `lnum`) + Onest (интерфейс) и системный sans-serif
для основного текста упражнений и диалогов, чтобы литовская диакритика и знаки ударения отрисовывались корректно.
Формы: концентрические скругления 8/12/16/24/32 dp (`large = 24 dp` для карточек, `medium = 16 dp` для вложенных плиток,
`CircleShape` для кнопок и пилюль). Единая тема оформления (светлая и тёмная), вдохновлённая `ArtSmile/CV`.
Цвета падежей — п. 3.1. Тактильный отклик: `HapticFeedbackType.Confirm` / `Reject` (fallback `LongPress`).
Анимации: `animateFloatAsState` для прогресса, `AnimatedContent` для смены заданий, конфетти на экране триумфа —
лёгкий Canvas без сторонних библиотек.

### 6.3 Панель диакритики
`DiacriticBar` над клавиатурой (`imePadding`), кнопки `ą č ę ė į š ų ū ž`; долгое нажатие — заглавная.
Вставка в позицию курсора `TextFieldValue`.

### 6.4 Доступность
Минимальная зона нажатия 48 dp, `contentDescription` на русском, поддержка масштаба шрифта до 200%,
цвет падежа всегда дублируется подписью (не единственный носитель смысла).

---

## 7. Уведомления
`WorkManager`: `DailyReminderWorker` (периодический, раз в сутки, первое срабатывание в `reminderTime`,
по умолчанию 19:00): если сегодня нет активности → «Серия N дней под угрозой»; иначе если созрело ≥ 10 карточек →
«N карточек ждут повторения». Канал `reminders`, `POST_NOTIFICATIONS` запрашивается на API 33+ в онбординге
(отказ не блокирует приложение). Никаких точных будильников (`SCHEDULE_EXACT_ALARM` не нужен).

## 8. Резервная копия
Экспорт через SAF (`ACTION_CREATE_DOCUMENT`, `kalbukas-backup-YYYYMMDD.json`):
`{ "backupSchema": 1, "appVersion": "…", "createdAt": "…", "dbVersion": N, "tables": { … }, "settings": { … } }` —
только пользовательские таблицы и DataStore. Импорт: валидация схемы → подтверждение пользователя → замена в
одной транзакции. Контент не экспортируется (он в APK).

## 9. Приватность и сеть
- Весь учебный цикл (уроки, аудио, FSRS, истории, падежи, лиги, напоминания, резервная копия) работает **на 100% офлайн**
  — без аналитики, рекламы и телеметрии.
- Для встроенных OTA-обновлений из GitHub Releases приложение запрашивает `android.permission.INTERNET` (только HTTPS
  через `network_security_config.xml`, без cleartext-трафика и только к доверенным хостам GitHub) и
  `android.permission.REQUEST_INSTALL_PACKAGES` + `FileProvider` для передачи проверенного по SHA-256 APK системному
  установщику Android. Автопроверку можно отключить в Настройках.
- Разрешения: `RECORD_AUDIO` (по запросу), `POST_NOTIFICATIONS` (по запросу), `INTERNET` (только OTA-обновления),
  `REQUEST_INSTALL_PACKAGES` (по подтверждению пользователя). `ACCESS_NETWORK_STATE`, `WAKE_LOCK` и
  `FOREGROUND_SERVICE`, которые подтягивают зависимости, удаляются из итогового манифеста (`tools:node="remove"`);
  `ManifestTest` проверяет точный список разрешений и наличие `FileProvider`.
- `<queries>`: `TTS_SERVICE` (запасной системный голос) и `RecognitionService` (распознавание на устройстве).
- `android:allowBackup="false"` — резервная копия только явная, через экспорт.

## 10. Качество
- JVM-юнит-тесты `:domain`: FSRS (golden), AnswerChecker (диакритика/ударения/опечатки/окончания), LessonSession,
  LeagueSimulationEngine (детерминизм, идемпотентность, переходы недели, перевод часов назад), Streak, Quests, Achievements.
- Тесты `:app` (Robolectric): ContentImporter (импорт всех ассетов, обновление версии без потери прогресса), Room DAO,
  миграции, Backup round-trip.
- `tools/content/validate.py`: JSON-схемы, уникальность ID, ссылки `vocabRefs`, сборка `tokens → lt`, ровно один `___`
  в cloze, наличие аудио для каждой литовской строки, NFC.
- Статический анализ: `./gradlew lint` + ktlint (через Spotless).

## 11. Нефункциональные требования
- Холодный старт < 1.5 с на среднем устройстве после первого импорта; первый импорт < 2 с (фоновый, со сплэшем).
- APK debug ≤ 25 МБ при стартовом контенте.
- Никаких блокировок главного потока: Room и импорт — `Dispatchers.IO`.

---

## 12. План реализации

Каждая фаза заканчивается зелёными `./gradlew :domain:test testDebugUnitTest assembleDebug`, отчётом и ожиданием подтверждения.

### Фаза 1 — Каркас, БД, навигация, дизайн-система, импорт контента
0. Окружение: Temurin 21, Android command-line tools + SDK 36/35, Gradle Wrapper 9.9.4, `git init`, `.gitignore`.
1. Gradle: `settings.gradle.kts`, version catalog, модули `:app` и `:domain`, Spotless/ktlint, Hilt/KSP, Room-схемы.
2. `KalbukasTheme` (светлая/тёмная, цвета падежей, типографика, `KalbukasMotion`), базовые компоненты.
3. Навигация: bottom bar на 5 вкладок + полноэкранные маршруты-заглушки.
4. Room: все entity/DAO из §4 (v1), DataStore (`SettingsStore`, `StreakStore`), инжектируемый `Clock`.
5. `ContentImporter` + DTO + manifest + версионирование; `tools/content/validate.py`.
6. Контент: модули u01–u03 (по 4 урока, 40+/45+/45+ слов и фраз, шпаргалки), 3 истории с пословной разметкой,
   `cases.json`, ≥ 30 дриллов, gamification-JSON (боты, лиги, ачивки, квесты, магазин).
7. Экран «Учиться» с реальным путём уроков из БД (без прохождения уроков).
8. Тесты: импорт всех ассетов, переимпорт с новой версией без потери прогресса, DAO, `ManifestTest` (нет INTERNET).
**Результат:** APK открывается, путь из 12 уроков отрисован из JSON, тёмная/светлая темы.

### Фаза 2 — Движок уроков
1. `LtNormalizer`, `AnswerChecker` (диакритика мягко/строго, ударения, опечатки вне зоны окончаний) + тесты.
2. `LessonSession` (автомат, повтор ошибок, комбо, XP, сердца) + тесты.
3. UI всех 7 типов упражнений, `DiacriticBar`, экран результата проверки, экран триумфа, хаптика.
4. Аудио: `tools/audio/render.py` (Piper ≥ 1.9 + Ingutė → Ogg/Opus + `index.json`), `SpeechOutput`-каскад
   (клип → системный TTS lt-LT → текст + подсказка в настройках), скорость 0.6–1.25×.
5. Говорение: on-device `SpeechRecognizer` lt-LT или режим самопроверки с записью.
6. Журнал ошибок + режим «Исправить ошибки»; разблокировка уроков; шпаргалки перед модулем; настройки (строгость, ударения, скорость).
**Результат:** все 12 уроков проходятся от начала до конца, ошибки логируются.
**Статус:** выполнено. Кроме плана: экран «О приложении» с лицензией голоса и атрибуцией (обязательство лицензии,
раз голос уже в APK). Ударения показываются только там, где они есть в словаре (`ltStress` есть у 8 из 154 слов).

### Фаза 3 — FSRS, Лаборатория падежей, Мини-истории
1. FSRS-5 в `domain/engine/fsrs` с golden-тестами; наполнение колоды из уроков.
2. «Умное повторение»: 4 оценки с прогнозом интервала, контекстные фразы с подсветкой, ударения по настройке.
3. Лаборатория падежей: справочник 7 падежей с цветовым кодом, дриллы по падежу/смешанные.
4. Истории: интерактивный текст (тап по слову → перевод, лемма, грамматика, «Добавить в FSRS»), построчное
   воспроизведение с подсветкой, вопросы на понимание.
**Результат:** полный цикл «урок → карточки → повторение», 3 истории, ≥ 30 дриллов.
**Статус:** выполнено. БД v2 (миграция с тестом). Справочник падежа — отдельный экран со списком «Когда нужен» и
таблицей окончаний по типам слов; кнопка «Тренировать» ведёт в дриллы.

### Фаза 4 — Геймификация, лиги, дуэль, экономика
1. `LeagueSimulationEngine` (архетипы, почасовая детерминированная симуляция, rubber-banding, финал недели,
   повышение/понижение) + обширные тесты (детерминизм, идемпотентность, перевод часов, пропуск недель).
2. Экран лиги (таблица 16 участников, зоны повышения/вылета, таймер до конца недели), история лиг.
3. Блиц-дуэль 1×1 с призраком бота (120 с, живая полоса соперника).
4. Стрик + заморозки, Gintarai-кошелёк, 3 ежедневных квеста, 14 достижений × 3 уровня, магазин
   (заморозки, бустер ×2, темы, аксессуары маскота), режим вызова с сердцами.
5. Профиль: статистика, календарь стрика, достижения; экран триумфа показывает квесты и позицию в лиге.
**Результат:** полная мотивационная петля без сети.

### Фаза 5 — Уведомления, полировка, резервная копия, релизная сборка
1. `DailyReminderWorker` (стрик, созревшие карточки), каналы, разрешение на API 33+, время в настройках.
2. Полировка анимаций (прогресс, комбо, конфетти, переходы), маскот Kalbukas с аксессуарами, онбординг.
3. Экспорт/импорт резервной копии JSON через SAF + round-trip тест.
4. «О приложении»: лицензии, атрибуция голоса Ingutė и LIEPA, пометка о синтезированном голосе.
5. Lint/Spotless без ошибок, проверка на эмуляторе (минимум API 26 и 35), `./gradlew assembleDebug`, размер APK.
**Результат:** готовый debug APK.
