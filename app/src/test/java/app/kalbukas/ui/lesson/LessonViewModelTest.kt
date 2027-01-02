package app.kalbukas.ui.lesson

import android.app.Application
import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.repository.CaseLabRepositoryImpl
import app.kalbukas.data.repository.GamificationRepositoryImpl
import app.kalbukas.data.repository.LeagueRepositoryImpl
import app.kalbukas.data.repository.LessonRepositoryImpl
import app.kalbukas.data.repository.MistakeRepositoryImpl
import app.kalbukas.data.repository.ProgressRepositoryImpl
import app.kalbukas.data.repository.ReviewRepositoryImpl
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.ListenMode
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import app.kalbukas.inMemoryDatabase
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.audio.SystemTtsStatus
import app.kalbukas.platform.audio.VoiceSource
import app.kalbukas.platform.speech.SpeechRecognition
import app.kalbukas.platform.speech.VoiceRecorder
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The whole lesson loop through the ViewModel, on real content and a real (in-memory) database. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class LessonViewModelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val clock = Clock.fixed(Instant.parse("2026-12-21T08:00:00Z"), ZoneOffset.UTC)
    private lateinit var db: KalbukasDatabase
    private val spoken = mutableListOf<String>()

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        db = inMemoryDatabase()
        runBlocking { ContentImporter(AndroidAssetSource(context.assets), db, clock, Dispatchers.IO).sync() }
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun viewModel(
        lessonId: String?,
        settings: UserSettings = UserSettings(autoplayAudio = false),
        caseCode: String? = null,
    ): LessonViewModel {
        val bus = DomainEventBus()
        return LessonViewModel(
            savedStateHandle =
                SavedStateHandle(
                    listOfNotNull(
                        lessonId?.let { LessonViewModel.LESSON_ID_ARG to it },
                        caseCode?.let { LessonViewModel.CASE_CODE_ARG to it },
                    ).toMap(),
                ),
            lessons = LessonRepositoryImpl(db.contentDao()),
            mistakes = MistakeRepositoryImpl(db.mistakeDao()),
            progress = ProgressRepositoryImpl(db, clock, bus),
            review = ReviewRepositoryImpl(db, clock),
            caseLab = CaseLabRepositoryImpl(db.contentDao()),
            settingsRepository = FakeSettings(settings),
            heartsRepository = FakeHearts(),
            gamification =
                GamificationRepositoryImpl(
                    db = db,
                    streakRepo = FakeStreak(),
                    settingsRepo = FakeSettings(settings),
                    heartsRepo = FakeHearts(),
                    eventBus = bus,
                    clock = clock,
                ),
            league = LeagueRepositoryImpl(db, clock, bus),
            speech = FakeSpeech(spoken),
            recognition = SpeechRecognition(context),
            recorder = VoiceRecorder(context),
            clock = clock,
        )
    }

    @Test
    fun `a lesson with one mistake repeats it, saves progress and logs the mistake`() =
        runBlocking<Unit> {
            val vm = viewModel("u01.l01")
            awaitState(vm) { !it.loading }
            var wrongId: String? = null
            var shown = 0
            while (vm.state.value.finished == null) {
                val current = vm.state.value.current!!
                shown++
                if (wrongId == null && current.exercise !is ShadowingExercise) {
                    wrongId = current.exercise.id
                    answerWrong(vm, current.exercise)
                } else {
                    answerRight(vm, current)
                }
                assertThat(vm.state.value.feedback).isNotNull()
                vm.continueNext()
            }
            val summary =
                vm.state.value.finished!!
                    .summary
            val total = LessonRepositoryImpl(db.contentDao()).getLesson("u01.l01")!!.exercises.size
            assertThat(shown).isEqualTo(total + 1)
            assertThat(summary.perfect).isFalse()
            assertThat(summary.xp.total).isAtLeast(15)

            awaitDb { db.lessonProgressDao().get("u01.l01") != null }
            assertThat(db.lessonProgressDao().get("u01.l01")!!.completions).isEqualTo(1)
            // fixed only in its own repeat: stays in "Fix mistakes"
            assertThat(db.mistakeDao().getOpen().map { it.exerciseId }).containsExactly(wrongId)
            assertThat(db.walletDao().observeBalance().first()).isEqualTo(5)
            // the lesson's new words are now in the review deck
            awaitDb { db.fsrsDao().countCards() == 12 }
            awaitState(vm) { it.finished?.newCards == 12 && it.finished.quests.isNotEmpty() }
            assertThat(
                vm.state.value.finished!!
                    .quests
                    .any { it.progress > 0 },
            ).isTrue()
        }

    @Test
    fun `first-time lesson opens in THEORY and navigates THEORY - VOCAB - PRACTICE and back`() =
        runBlocking<Unit> {
            val vm = viewModel("u01.l01")
            awaitState(vm) { !it.loading }

            val initial = vm.state.value
            assertThat(initial.stage).isEqualTo(LessonStage.THEORY)
            assertThat(initial.cheatSheet).isNotNull()
            assertThat(initial.cheatSheet!!.pages).isNotEmpty()
            assertThat(initial.newVocab).isNotEmpty()
            assertThat(initial.exerciseCount).isGreaterThan(0)

            vm.nextPrepStep()
            assertThat(vm.state.value.stage).isEqualTo(LessonStage.VOCAB)

            vm.previousPrepStep()
            assertThat(vm.state.value.stage).isEqualTo(LessonStage.THEORY)

            vm.nextPrepStep()
            vm.nextPrepStep()
            assertThat(vm.state.value.stage).isEqualTo(LessonStage.PRACTICE)
        }

    @Test
    fun `startPractice skips directly from THEORY to PRACTICE`() =
        runBlocking<Unit> {
            val vm = viewModel("u01.l01")
            awaitState(vm) { !it.loading }
            assertThat(vm.state.value.stage).isEqualTo(LessonStage.THEORY)

            vm.startPractice()
            assertThat(vm.state.value.stage).isEqualTo(LessonStage.PRACTICE)
        }

    @Test
    fun `completed lesson opens directly in PRACTICE while keeping reference data loaded`() =
        runBlocking<Unit> {
            val vm1 = viewModel("u01.l01")
            awaitState(vm1) { !it.loading }
            vm1.startPractice()
            while (vm1.state.value.finished == null) {
                answerRight(vm1, vm1.state.value.current!!)
                vm1.continueNext()
            }
            awaitDb { db.lessonProgressDao().get("u01.l01") != null }

            val vm2 = viewModel("u01.l01")
            awaitState(vm2) { !it.loading }
            assertThat(vm2.state.value.stage).isEqualTo(LessonStage.PRACTICE)
            assertThat(vm2.state.value.cheatSheet).isNotNull()
            assertThat(vm2.state.value.newVocab).isNotEmpty()
        }

    @Test
    fun `a case drill session uses the case drills, gives drill XP and logs drill mistakes`() =
        runBlocking<Unit> {
            val vm = viewModel(lessonId = null, caseCode = "LOC")
            awaitState(vm) { !it.loading }
            assertThat(vm.state.value.mode).isEqualTo(SessionMode.DRILL)
            assertThat(vm.state.value.title).isEqualTo("Vietininkas")
            var first = true
            var wrongId = ""
            while (vm.state.value.finished == null) {
                val e =
                    vm.state.value.current!!
                        .exercise as ClozeExercise
                assertThat(e.grammarTag).isEqualTo("LOC")
                if (first) {
                    wrongId = e.id
                    vm.submitText(e.options?.first { it != e.accepted.first() } ?: "netinka")
                    first = false
                } else {
                    vm.submitText(e.accepted.first())
                }
                vm.continueNext()
            }
            val summary =
                vm.state.value.finished!!
                    .summary
            assertThat(summary.xp.total).isEqualTo(9) // 10 drills, 9 right the first time
            assertThat(summary.gintarai).isEqualTo(0)
            awaitDb { db.mistakeDao().getOpen().map { it.exerciseId } == listOf(wrongId) }
            awaitDb { db.xpDao().observeTotalXp().first() == 9 }
        }

    @Test
    fun `the mixed drill takes ten drills from several cases`() =
        runBlocking<Unit> {
            val vm = viewModel(lessonId = null, caseCode = "MIX")
            awaitState(vm) { !it.loading }
            val tags = mutableSetOf<String?>()
            var count = 0
            while (vm.state.value.finished == null) {
                val e =
                    vm.state.value.current!!
                        .exercise as ClozeExercise
                tags += e.grammarTag
                count++
                vm.submitText(e.accepted.first())
                vm.continueNext()
            }
            assertThat(count).isEqualTo(10)
            assertThat(tags.size).isAtLeast(3)
            assertThat(
                vm.state.value.finished!!
                    .summary.xp.total,
            ).isEqualTo(10)
        }

    @Test
    fun `ending-gap exercise accepts bare, hyphenated, and full word and formats wrong feedback`() =
        runBlocking<Unit> {
            val vm = viewModel("u02.l01")
            awaitState(vm) { !it.loading }
            var foundEnding: ClozeExercise? = null
            while (vm.state.value.finished == null) {
                val cur = vm.state.value.current!!
                val ex = cur.exercise
                if (ex is ClozeExercise && ex.isEndingGap && foundEnding == null) {
                    foundEnding = ex
                    val wrong = ex.options?.first { it != ex.accepted.first() } ?: "zzz"
                    vm.submitText(wrong)
                    val fb = vm.state.value.feedback!!
                    assertThat(fb.grade).isEqualTo(Grade.WRONG)
                    assertThat(fb.expected).isEqualTo("-${ex.accepted.first()} (${ex.stem}${ex.accepted.first()})")
                    vm.continueNext()
                } else if (ex is ClozeExercise && ex.id == foundEnding?.id) {
                    vm.submitText("-${ex.accepted.first()}")
                    assertThat(
                        vm.state.value.feedback!!
                            .grade,
                    ).isEqualTo(Grade.CORRECT)
                    vm.continueNext()
                } else {
                    answerRight(vm, cur)
                    vm.continueNext()
                }
            }
            assertThat(foundEnding).isNotNull()

            // Also verify typing full word passes on the ending-gap exercise
            val vm2 = viewModel("u02.l01")
            awaitState(vm2) { !it.loading }
            while (vm2.state.value.current!!
                    .exercise.id != foundEnding!!.id
            ) {
                answerRight(vm2, vm2.state.value.current!!)
                vm2.continueNext()
            }
            vm2.submitText(foundEnding.stem + foundEnding.accepted.first())
            assertThat(
                vm2.state.value.feedback!!
                    .grade,
            ).isEqualTo(Grade.CORRECT)
        }

    @Test
    fun `fix mistakes closes the mistakes answered correctly`() =
        runBlocking<Unit> {
            MistakeRepositoryImpl(db.mistakeDao()).log(
                app.kalbukas.domain.model
                    .NewMistake("u02.l01.e03", null, emptyList(), "x", "y"),
                clock.instant(),
            )
            val vm = viewModel(lessonId = null)
            awaitState(vm) { !it.loading }
            assertThat(vm.state.value.mode).isEqualTo(SessionMode.MISTAKES)
            while (vm.state.value.finished == null) {
                answerRight(vm, vm.state.value.current!!)
                vm.continueNext()
            }
            assertThat(
                vm.state.value.finished!!
                    .summary.xp.total,
            ).isEqualTo(1)
            awaitDb { db.mistakeDao().getOpen().isEmpty() }
        }

    @Test
    fun `fix mistakes without mistakes says so`() =
        runBlocking<Unit> {
            val vm = viewModel(lessonId = null)
            awaitState(vm) { !it.loading }
            assertThat(vm.state.value.noMistakes).isTrue()
        }

    @Test
    fun `standalone constitution module is excluded from mistakes, FSRS review, and duels`() =
        runBlocking<Unit> {
            val reviewRepo = ReviewRepositoryImpl(db, clock)
            assertThat(reviewRepo.addLessonVocab("u13.l01", clock.instant())).isEqualTo(0)

            val duelRepo =
                app.kalbukas.data.repository
                    .DuelRepositoryImpl(db, clock, DomainEventBus())
            val duelQuestions = duelRepo.generateQuestions(seed = 42L, count = 200)
            val konstVocabIds =
                db
                    .contentDao()
                    .getAllVocab()
                    .filter { it.unitId == "u13" }
                    .map { it.id }
                    .toSet()
            assertThat(konstVocabIds).isNotEmpty()
            val duelVocabIds =
                duelQuestions
                    .map { q ->
                        q.id
                            .split('.')
                            .drop(2)
                            .joinToString(".")
                    }.toSet()
            assertThat(duelVocabIds.none { it in konstVocabIds }).isTrue()

            val vm = viewModel("u13.l01")
            awaitState(vm) { !it.loading }
            vm.startPractice()
            val first = vm.state.value.current!!
            answerWrong(vm, first.exercise)
            assertThat(
                vm.state.value.feedback!!
                    .grade,
            ).isEqualTo(Grade.WRONG)
            delay(100)
            assertThat(db.mistakeDao().getOpen()).isEmpty()
            assertThat(db.fsrsDao().countCards()).isEqualTo(0)
        }

    @Test
    fun `fastForwardToLesson marks preceding regular lessons non-perfect and preserves perfect or standalone`() =
        runBlocking<Unit> {
            val progressRepo = ProgressRepositoryImpl(db, clock, DomainEventBus())
            db.lessonProgressDao().upsert(
                app.kalbukas.data.db.entity.LessonProgressEntity(
                    lessonId = "u01.l01",
                    status = "COMPLETED",
                    bestAccuracy = 1.0f,
                    completions = 1,
                    lastCompletedAt = clock.millis(),
                ),
            )
            val newly = progressRepo.fastForwardToLesson("u02.l01", clock.instant())
            assertThat(newly).containsExactly("u01.l02", "u01.l03", "u01.l04")
            assertThat(db.lessonProgressDao().get("u01.l01")!!.bestAccuracy).isEqualTo(1.0f)
            assertThat(db.lessonProgressDao().get("u01.l02")!!.bestAccuracy).isLessThan(0.99f)
            assertThat(db.lessonProgressDao().get("u02.l01")).isNull()
            assertThat(db.lessonProgressDao().get("u13.l01")).isNull()
        }

    @Test
    fun `diacritics are forgiven softly and the model answer is played`() =
        runBlocking<Unit> {
            val vm = viewModel("u01.l01", UserSettings(autoplayAudio = true))
            awaitState(vm) { !it.loading }
            while (vm.state.value.current!!
                    .exercise !is TranslateExercise
            ) {
                answerRight(vm, vm.state.value.current!!)
                vm.continueNext()
            }
            val exercise =
                vm.state.value.current!!
                    .exercise as TranslateExercise
            val plain =
                exercise.accepted
                    .first()
                    .map { FOLD[it] ?: it }
                    .joinToString("")
            spoken.clear()
            vm.submitText(plain)
            val feedback = vm.state.value.feedback!!
            assertThat(feedback.grade).isEqualTo(app.kalbukas.domain.engine.lesson.Grade.CORRECT)
            assertThat(spoken).containsExactly(exercise.accepted.first())
        }

    private fun answerRight(
        vm: LessonViewModel,
        current: CurrentExercise,
    ) {
        when (val e = current.exercise) {
            is WordBankExercise -> {
                vm.submitTiles(e.answer)
            }

            is TranslateExercise -> {
                vm.submitText(e.accepted.first())
            }

            is ClozeExercise -> {
                vm.submitText(e.accepted.first())
            }

            is ListenExercise -> {
                if (e.mode == ListenMode.ASSEMBLE) vm.submitTiles(sentenceWords(e.lt)) else vm.submitText(e.lt)
            }

            is MatchPairsExercise -> {
                vm.submitMatch(emptySet())
            }

            is DialogueChoiceExercise -> {
                vm.submitDialogue(e.options.indexOfFirst { it.correct })
            }

            is ShadowingExercise -> {
                vm.submitSpeaking(true)
            }
        }
    }

    private fun answerWrong(
        vm: LessonViewModel,
        exercise: Exercise,
    ) {
        when (exercise) {
            is WordBankExercise -> {
                vm.submitTiles(exercise.answer.reversed() + "x")
            }

            is MatchPairsExercise -> {
                vm.submitMatch(setOf(0, 1))
            }

            is DialogueChoiceExercise -> {
                vm.submitDialogue(exercise.options.indexOfFirst { !it.correct })
            }

            is ListenExercise -> {
                if (exercise.mode ==
                    ListenMode.ASSEMBLE
                ) {
                    vm.submitTiles(listOf("x"))
                } else {
                    vm.submitText("x")
                }
            }

            else -> {
                vm.submitText("zzz")
            }
        }
    }

    private suspend fun awaitState(
        vm: LessonViewModel,
        condition: (LessonUiState) -> Boolean,
    ) = withTimeout(TIMEOUT_MS) { while (!condition(vm.state.value)) delay(POLL_MS) }

    private suspend fun awaitDb(condition: suspend () -> Boolean) =
        withTimeout(TIMEOUT_MS) { while (!condition()) delay(POLL_MS) }

    private class FakeSettings(
        value: UserSettings,
    ) : SettingsRepository {
        override val settings = flowOf(value)

        override suspend fun update(transform: (UserSettings) -> UserSettings) = Unit
    }

    private class FakeHearts : HeartsRepository {
        private val state = MutableStateFlow<HeartsState?>(null)

        override fun observe() = state

        override suspend fun load() = state.value

        override suspend fun save(state: HeartsState) {
            this.state.value = state
        }

        override suspend fun clear() {
            state.value = null
        }
    }

    private class FakeStreak : StreakRepository {
        private val flow = MutableStateFlow(StreakState())
        override val streak = flow

        override suspend fun update(transform: (StreakState) -> StreakState) {
            flow.value = transform(flow.value)
        }
    }

    private class FakeSpeech(
        private val log: MutableList<String>,
    ) : SpeechOutput {
        override val speaking: StateFlow<String?> = MutableStateFlow(null)
        override val systemTtsStatus: StateFlow<SystemTtsStatus> = MutableStateFlow(SystemTtsStatus.READY)
        override val bundledClipCount = 0

        override fun sourceFor(
            text: String,
            voice: String,
        ) = VoiceSource.INGUTE_CLIP

        override fun speak(
            text: String,
            speed: Float,
            voice: String,
        ) {
            log += text
        }

        override fun stop() = Unit

        override fun probeSystemTts() = Unit
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 20L
        val FOLD =
            mapOf(
                'ą' to 'a',
                'č' to 'c',
                'ę' to 'e',
                'ė' to 'e',
                'į' to 'i',
                'š' to 's',
                'ų' to 'u',
                'ū' to 'u',
                'ž' to 'z',
            )
    }
}
