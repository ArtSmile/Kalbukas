package app.kalbukas.ui.lesson

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.engine.answer.AnswerChecker
import app.kalbukas.domain.engine.answer.AnswerVerdict
import app.kalbukas.domain.engine.answer.SpeechMatchResult
import app.kalbukas.domain.engine.answer.SpeechMatcher
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.domain.engine.lesson.HeartsPolicy
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.engine.lesson.LessonSession
import app.kalbukas.domain.engine.lesson.QueueItem
import app.kalbukas.domain.engine.lesson.SessionConfig
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionState
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.CheatSheetPage
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.LessonVocab
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.ListenMode
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.NewMistake
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.domain.model.pagesForLesson
import app.kalbukas.domain.model.selectRelevantCheatSheetPage
import app.kalbukas.domain.model.toExercise
import app.kalbukas.domain.repository.CaseLabRepository
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.domain.repository.LessonRepository
import app.kalbukas.domain.repository.MistakeRepository
import app.kalbukas.domain.repository.ProgressRepository
import app.kalbukas.domain.repository.ReviewRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.speech.RecognitionEvent
import app.kalbukas.platform.speech.SpeakingMode
import app.kalbukas.platform.speech.SpeechRecognition
import app.kalbukas.platform.speech.VoiceRecorder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

/**
 * Runs one lesson (route `LessonRoute`) or a "Fix mistakes" session (route `MistakesRoute`, no lesson id) on top of
 * the pure [LessonSession] engine. Grading happens here; the screens only collect input.
 */
@HiltViewModel
class LessonViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val lessons: LessonRepository,
        private val mistakes: MistakeRepository,
        private val progress: ProgressRepository,
        private val review: ReviewRepository,
        private val caseLab: CaseLabRepository,
        private val settingsRepository: SettingsRepository,
        private val heartsRepository: HeartsRepository,
        private val gamification: GamificationRepository,
        private val league: LeagueRepository,
        private val speech: SpeechOutput,
        private val recognition: SpeechRecognition,
        private val recorder: VoiceRecorder,
        private val clock: Clock,
    ) : ViewModel() {
        private val lessonId: String? = savedStateHandle.get<String>(LESSON_ID_ARG)
        private val caseCode: String? = savedStateHandle.get<String>(CASE_CODE_ARG)
        private val mode =
            when {
                lessonId != null -> SessionMode.LESSON
                caseCode != null -> SessionMode.DRILL
                else -> SessionMode.MISTAKES
            }

        private val mutableState = MutableStateFlow(LessonUiState(mode = mode))
        val state: StateFlow<LessonUiState> = mutableState.asStateFlow()

        val speaking: StateFlow<String?> = speech.speaking

        private var session: LessonSession? = null
        private var exercises: List<Exercise> = emptyList()
        private var settings = UserSettings()
        private var heartsBefore: HeartsState? = null
        private var isStandaloneLesson = false
        private var saved = false

        init {
            viewModelScope.launch { load() }
        }

        private suspend fun load() {
            settings = settingsRepository.settings.first()
            val title: String
            val stress: Map<String, String>
            var cheatSheet: CheatSheet? = null
            var prepTheoryPages: List<CheatSheetPage> = emptyList()
            var initialTheoryPage = 0
            var newVocab: List<LessonVocab> = emptyList()
            var initialStage = LessonStage.PRACTICE
            if (lessonId != null) {
                val lesson = lessons.getLesson(lessonId)
                if (lesson == null || lesson.exercises.isEmpty()) {
                    mutableState.update { it.copy(loading = false, notFound = true) }
                    return
                }
                exercises = lesson.exercises
                title = lesson.titleRu
                stress = lesson.stressMarks
                cheatSheet = lesson.cheatSheet
                newVocab = lesson.newVocab
                isStandaloneLesson = lesson.standalone
                initialTheoryPage =
                    cheatSheet?.let { selectRelevantCheatSheetPage(lesson.order, lesson.exercises, it, lesson.id) } ?: 0
                prepTheoryPages =
                    cheatSheet?.pagesForLesson(lesson.id, lesson.order, lesson.exercises).orEmpty()
                val alreadyCompleted = (progress.observeLessonProgress().first()[lessonId]?.completions ?: 0) > 0
                initialStage =
                    when {
                        !alreadyCompleted && prepTheoryPages.isNotEmpty() -> LessonStage.THEORY
                        !alreadyCompleted && newVocab.isNotEmpty() -> LessonStage.VOCAB
                        else -> LessonStage.PRACTICE
                    }
            } else if (caseCode != null) {
                val case = GrammaticalCase.fromCode(caseCode)
                val drills = caseLab.drills(case)
                if (drills.isEmpty()) {
                    mutableState.update { it.copy(loading = false, notFound = true) }
                    return
                }
                // A new order every day, the same one within a day.
                val day = LocalCalendar.localDate(clock.instant(), clock.zone).toString()
                exercises =
                    SplitMix64(SplitMix64.seedOf(caseCode + day))
                        .shuffled(drills)
                        .take(DRILLS_PER_SESSION)
                        .map { it.toExercise() }
                title = case?.let { caseLab.getCase(it)?.name }.orEmpty()
                stress = emptyMap()
            } else {
                val ids =
                    mistakes
                        .openMistakes()
                        .mapNotNull { it.exerciseId }
                        .distinct()
                        .take(MISTAKES_PER_SESSION)
                exercises = lessons.getExercises(ids)
                title = ""
                stress = lessons.stressMarks()
                if (exercises.isEmpty()) {
                    mutableState.update { it.copy(loading = false, noMistakes = true) }
                    return
                }
            }
            val now = clock.instant()
            val challenge = settings.challengeMode && mode == SessionMode.LESSON
            val hearts = if (challenge) HeartsPolicy.current(heartsRepository.load(), now) else null
            heartsBefore = hearts
            val prefs =
                LessonPrefs(
                    showStress = settings.showStress,
                    stressMarks = stress,
                    autoplay = settings.autoplayAudio,
                    speakingEnabled = settings.speakingEnabled,
                    speed = settings.ttsSpeed,
                    slowSpeed = settings.slowSpeed,
                )
            mutableState.update {
                it.copy(
                    title = title,
                    prefs = prefs,
                    stage = initialStage,
                    cheatSheet = cheatSheet,
                    prepTheoryPages = prepTheoryPages,
                    initialTheoryPage = initialTheoryPage,
                    newVocab = newVocab,
                    exerciseCount = exercises.size,
                )
            }
            // Detecting on-device recognition can take a moment; the lesson does not wait for it.
            viewModelScope.launch {
                val speakingMode = recognition.mode()
                mutableState.update { it.copy(speakingMode = speakingMode) }
            }
            if (hearts != null && hearts.hearts == 0) {
                mutableState.update { it.copy(loading = false, outOfHeartsMinutes = minutesToNextHeart(hearts)) }
                return
            }
            val boosterActive = gamification.observeActiveBoosterUntil().first() != null
            val engine =
                LessonSession(
                    exercises,
                    SessionConfig(
                        mode = mode,
                        challengeMode = challenge,
                        startHearts = hearts?.hearts ?: 0,
                        boosterActive = boosterActive,
                    ),
                )
            session = engine
            render(engine.state)
        }

        fun speak(
            text: String,
            slow: Boolean = false,
        ) {
            val prefs = state.value.prefs
            speech.speak(text, if (slow) prefs.slowSpeed else prefs.speed)
        }

        fun stopAudio() = speech.stop()

        fun nextPrepStep() {
            speech.stop()
            mutableState.update { current ->
                val next =
                    when (current.stage) {
                        LessonStage.THEORY -> {
                            if (current.newVocab.isNotEmpty()) LessonStage.VOCAB else LessonStage.PRACTICE
                        }

                        LessonStage.VOCAB -> {
                            LessonStage.PRACTICE
                        }

                        LessonStage.PRACTICE -> {
                            LessonStage.PRACTICE
                        }
                    }
                current.copy(stage = next)
            }
        }

        fun previousPrepStep() {
            speech.stop()
            mutableState.update { current ->
                val hasTheory =
                    current.prepTheoryPages.isNotEmpty() || current.cheatSheet?.pages?.isNotEmpty() == true
                val previous =
                    if (current.stage == LessonStage.VOCAB && hasTheory) {
                        LessonStage.THEORY
                    } else {
                        current.stage
                    }
                current.copy(stage = previous)
            }
        }

        fun startPractice() {
            speech.stop()
            mutableState.update { it.copy(stage = LessonStage.PRACTICE) }
        }

        /** Typed answers: translate, listen (type) and cloze, typed or chosen. */
        fun submitText(answer: String) {
            val current = state.value.current ?: return
            if (state.value.feedback != null) return
            val strictness = settings.answerStrictness
            val (verdict, audio, explanation) =
                when (val e = current.exercise) {
                    is TranslateExercise -> {
                        val audio = if (e.direction == Direction.RU_LT) e.accepted.first() else e.prompt
                        Triple(AnswerChecker.check(answer, e.accepted, strictness, allowTypo = true), audio, null)
                    }

                    is ListenExercise -> {
                        Triple(AnswerChecker.check(answer, e.accepted, strictness, allowTypo = true), null, null)
                    }

                    is ClozeExercise -> {
                        // Picking a wrong diacritic option (e.g. -a vs -ą, -ė vs -ę) is a wrong case, not a typo.
                        val effectiveStrictness =
                            if (e.options.isNullOrEmpty()) strictness else AnswerStrictness.STRICT
                        val raw =
                            AnswerChecker.check(
                                answer,
                                e.acceptedForCheck,
                                effectiveStrictness,
                                allowTypo = false,
                            )
                        val verdict = if (e.isEndingGap) raw.copy(expected = e.formatExpected(raw.expected)) else raw
                        Triple(verdict, e.solved, e.hint)
                    }

                    else -> {
                        return
                    }
                }
            gradeAnswer(current, answer, verdict, audio, explanation)
        }

        /** Word-bank and listen-assemble answers. */
        fun submitTiles(tiles: List<String>) {
            val current = state.value.current ?: return
            if (state.value.feedback != null || tiles.isEmpty()) return
            val (answers, audio) =
                when (val e = current.exercise) {
                    is WordBankExercise -> {
                        val lt = if (e.direction == Direction.RU_LT) e.answer.joinToString(" ") else e.prompt
                        (listOf(e.answer) + e.alternatives) to lt
                    }

                    is ListenExercise -> {
                        listOf(sentenceWords(e.lt)) to null
                    }

                    else -> {
                        return
                    }
                }
            val verdict = AnswerChecker.checkTiles(tiles, answers)
            gradeAnswer(current, tiles.joinToString(" "), verdict, audio, null)
        }

        /** @param optionIndex index in the content's option list, not the display order. */
        fun submitDialogue(optionIndex: Int) {
            val current = state.value.current ?: return
            val e = current.exercise as? DialogueChoiceExercise ?: return
            if (state.value.feedback != null) return
            val chosen = e.options[optionIndex]
            val correct = e.options.first { it.correct }
            val grade = if (chosen.correct) Grade.CORRECT else Grade.WRONG
            val feedback =
                Feedback(
                    grade = grade,
                    expected = if (chosen.correct) null else correct.lt,
                    explanation = if (chosen.correct) null else chosen.why,
                    audioText = correct.lt,
                )
            applyGrade(current, grade, feedback, userAnswer = chosen.lt, expected = correct.lt)
        }

        /** @param mismatches indices of pairs the user tried to match wrongly at least once. */
        fun submitMatch(mismatches: Set<Int>) {
            val current = state.value.current ?: return
            val e = current.exercise as? MatchPairsExercise ?: return
            if (state.value.feedback != null) return
            val grade = if (mismatches.isEmpty()) Grade.CORRECT else Grade.WRONG
            val remember = mismatches.sorted().map { "${e.pairs[it].first} — ${e.pairs[it].second}" }
            val feedback = Feedback(grade = grade, pairsToRemember = remember)
            applyGrade(current, grade, feedback, userAnswer = "", expected = remember.joinToString("; "))
        }

        /** Speaking never counts as a mistake: it is [Grade.CORRECT] or [Grade.NEUTRAL] (SPEC.md ADR-4). */
        fun submitSpeaking(success: Boolean) {
            val current = state.value.current ?: return
            if (current.exercise !is ShadowingExercise || state.value.feedback != null) return
            recorder.clear()
            val grade = if (success) Grade.CORRECT else Grade.NEUTRAL
            applyGrade(current, grade, Feedback(grade = grade), userAnswer = "", expected = "")
        }

        /** Evaluates recognized speech word-by-word against the expected phrase. */
        fun evaluateSpeech(
            expectedDisplay: String,
            alternatives: List<String>,
        ): SpeechMatchResult = SpeechMatcher.evaluate(expectedDisplay, alternatives)

        fun onRecognitionUnavailable() {
            val next = recognition.fallbackMode()
            mutableState.update { it.copy(speakingMode = next) }
        }

        /** One recognition attempt using the active [LessonUiState.speakingMode]. */
        fun listen(): Flow<RecognitionEvent> {
            speech.stop()
            val mode = state.value.speakingMode ?: SpeakingMode.SYSTEM_RECOGNITION
            return recognition.listen(mode)
        }

        fun startRecording(): Boolean {
            speech.stop()
            return recorder.start()
        }

        fun stopRecording() = recorder.stop()

        fun playRecording(onDone: () -> Unit) {
            speech.stop()
            recorder.play(onDone)
        }

        fun continueNext() {
            val engine = session ?: return
            if (state.value.feedback == null) return
            speech.stop()
            render(engine.advance())
        }

        private fun gradeAnswer(
            current: CurrentExercise,
            userAnswer: String,
            verdict: AnswerVerdict,
            audio: String?,
            explanation: String?,
        ) {
            val grade = if (verdict.accepted) Grade.CORRECT else Grade.WRONG
            val feedback =
                Feedback(
                    grade = grade,
                    verdict = verdict.kind,
                    expected = verdict.expected,
                    diacriticsOnly = verdict.diacriticsOnly,
                    explanation = if (grade == Grade.WRONG) explanation else null,
                    audioText = audio,
                )
            applyGrade(current, grade, feedback, userAnswer, verdict.expected)
        }

        private fun applyGrade(
            current: CurrentExercise,
            grade: Grade,
            feedback: Feedback,
            userAnswer: String,
            expected: String,
        ) {
            val engine = session ?: return
            val next = engine.grade(grade) as? SessionState.Active ?: return
            mutableState.update {
                it.copy(feedback = feedback, hearts = next.hearts, combo = next.combo, progress = next.progress)
            }
            if (grade == Grade.WRONG && !isStandaloneLesson) {
                val e = current.exercise
                viewModelScope.launch {
                    val now = clock.instant()
                    if (mode != SessionMode.MISTAKES) {
                        mistakes.log(NewMistake(e.id, e.grammarTag, e.vocabRefs, userAnswer, expected), now)
                    }
                    // A forgotten word comes back in today's review.
                    review.resurface(e.vocabRefs, now)
                }
            }
            if (state.value.prefs.autoplay) feedback.audioText?.let { if (grade != Grade.NEUTRAL) speak(it) }
        }

        private fun render(sessionState: SessionState) {
            when (sessionState) {
                is SessionState.Active -> {
                    mutableState.update {
                        it.copy(
                            loading = false,
                            current = prepare(sessionState.item),
                            progress = sessionState.progress,
                            hearts = sessionState.hearts,
                            combo = sessionState.combo,
                            feedback = null,
                        )
                    }
                }

                is SessionState.Finished -> {
                    mutableState.update {
                        it.copy(
                            loading = false,
                            progress = 1f,
                            feedback = null,
                            finished = FinishedUi(sessionState.summary),
                        )
                    }
                    save(sessionState)
                }

                is SessionState.OutOfHearts -> {
                    val now = clock.instant()
                    val before = heartsBefore ?: HeartsState(0, now)
                    val after = HeartsPolicy.afterSession(before, 0, now)
                    viewModelScope.launch { heartsRepository.save(after) }
                    mutableState.update {
                        it.copy(
                            loading = false,
                            feedback = null,
                            current = null,
                            outOfHeartsMinutes = minutesToNextHeart(after),
                        )
                    }
                }
            }
        }

        private fun save(finished: SessionState.Finished) {
            if (saved) return
            saved = true
            val summary = finished.summary
            val now = clock.instant()
            viewModelScope.launch {
                progress.recordSession(lessonId, summary, now)
                if (lessonId != null) {
                    val added = review.addLessonVocab(lessonId, now)
                    mutableState.update { it.copy(finished = it.finished?.copy(newCards = added)) }
                }
                // In a lesson only first-try answers close old mistakes; one fixed in its own repeat stays open.
                val fixed =
                    if (mode == SessionMode.MISTAKES) {
                        summary.fixedExerciseIds
                    } else {
                        summary.fixedExerciseIds - summary.wrongExerciseIds
                    }
                mistakes.markFixed(fixed, now)
                heartsBefore?.let { heartsRepository.save(HeartsPolicy.afterSession(it, summary.heartsLeft ?: 0, now)) }
                val snapshot = league.sync(now)
                val questList = gamification.observeQuestBoard().first().quests
                mutableState.update { state ->
                    state.copy(
                        finished =
                            state.finished?.copy(
                                leagueRank = snapshot.playerRank,
                                leagueTierName = snapshot.currentTier.nameRu,
                                quests = questList,
                            ),
                    )
                }
            }
        }

        private fun minutesToNextHeart(hearts: HeartsState): Long {
            val next = hearts.updatedAt.plus(HeartsPolicy.REFILL_INTERVAL)
            return Duration.between(clock.instant(), next).toMinutes().coerceAtLeast(1)
        }

        private fun prepare(item: QueueItem): CurrentExercise {
            val e = item.exercise
            val rng = SplitMix64(SplitMix64.seedOf(e.id, item.attempt))
            return when (e) {
                is WordBankExercise -> {
                    CurrentExercise(e, item.attempt, tiles = rng.shuffled(e.answer + e.distractors))
                }

                is ListenExercise -> {
                    if (e.mode == ListenMode.ASSEMBLE) {
                        val words = sentenceWords(e.lt)
                        CurrentExercise(e, item.attempt, tiles = rng.shuffled(words + listenDistractors(words, rng)))
                    } else {
                        CurrentExercise(e, item.attempt)
                    }
                }

                is ClozeExercise -> {
                    CurrentExercise(
                        e,
                        item.attempt,
                        order =
                            rng.shuffled(
                                e.options
                                    .orEmpty()
                                    .indices
                                    .toList(),
                            ),
                    )
                }

                is DialogueChoiceExercise -> {
                    CurrentExercise(e, item.attempt, order = rng.shuffled(e.options.indices.toList()))
                }

                is MatchPairsExercise -> {
                    val indices = e.pairs.indices.toList()
                    CurrentExercise(e, item.attempt, order = rng.shuffled(indices), leftOrder = rng.shuffled(indices))
                }

                is TranslateExercise, is ShadowingExercise -> {
                    CurrentExercise(e, item.attempt)
                }
            }
        }

        /** Two extra Lithuanian words from the same session that are not in the sentence. */
        private fun listenDistractors(
            words: List<String>,
            rng: SplitMix64,
        ): List<String> {
            val inSentence = words.map(::wordKey).toSet()
            val pool =
                exercises
                    .flatMap { other ->
                        when (other) {
                            is ListenExercise -> sentenceWords(other.lt)
                            is ShadowingExercise -> sentenceWords(other.lt)
                            is ClozeExercise -> sentenceWords(other.solved)
                            else -> emptyList()
                        }
                    }.distinctBy(::wordKey)
                    .filter { wordKey(it) !in inSentence }
            return rng.shuffled(pool).take(LISTEN_DISTRACTORS)
        }

        override fun onCleared() {
            speech.stop()
            recorder.clear()
        }

        companion object {
            /** Argument name of `LessonRoute.lessonId` in the saved state. */
            const val LESSON_ID_ARG = "lessonId"
            const val CASE_CODE_ARG = "caseCode"
            const val MISTAKES_PER_SESSION = 12
            const val DRILLS_PER_SESSION = 10
            private const val LISTEN_DISTRACTORS = 2
        }
    }
