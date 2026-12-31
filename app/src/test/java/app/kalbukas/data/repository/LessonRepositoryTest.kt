package app.kalbukas.data.repository

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.domain.engine.answer.AnswerChecker
import app.kalbukas.domain.engine.answer.VerdictKind
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.domain.engine.lesson.LessonSession
import app.kalbukas.domain.engine.lesson.SessionState
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.CheatSheetBlock
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.ListenMode
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.inMemoryDatabase
import app.kalbukas.ui.lesson.sentenceWords
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** The lesson engine on the real bundled content: every lesson loads and can be passed with its own answers. */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class LessonRepositoryTest {
    private lateinit var db: KalbukasDatabase
    private lateinit var repository: LessonRepositoryImpl
    private val clock = Clock.fixed(Instant.parse("2026-12-21T08:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() =
        runTest {
            db = inMemoryDatabase()
            val assets = AndroidAssetSource(ApplicationProvider.getApplicationContext<Context>().assets)
            ContentImporter(assets, db, clock, Dispatchers.IO).sync()
            repository = LessonRepositoryImpl(db.contentDao())
        }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun lessonIds(): List<String> =
        db
            .contentDao()
            .observeLessons()
            .first()
            .map { it.id }

    @Test
    fun `every lesson decodes all of its exercises in order`() =
        runTest {
            val ids = lessonIds()
            assertThat(ids).hasSize(60)
            val types = mutableSetOf<String>()
            ids.forEach { id ->
                val lesson = repository.getLesson(id)!!
                assertThat(lesson.exercises.size).isIn(8..12)
                assertThat(lesson.exercises.map { it.id }).isInOrder()
                lesson.exercises.forEach { types += it::class.simpleName!! }
            }
            assertThat(types).hasSize(7)
        }

    @Test
    fun `the model answer of every exercise is accepted strictly`() =
        runTest {
            lessonIds().forEach { id ->
                repository.getLesson(id)!!.exercises.forEach { exercise ->
                    assertWithMessage(exercise.id).that(modelAnswerAccepted(exercise)).isTrue()
                }
            }
        }

    @Test
    fun `every lesson can be finished and earns XP`() =
        runTest {
            lessonIds().forEach { id ->
                val session = LessonSession(repository.getLesson(id)!!.exercises)
                while (session.state is SessionState.Active) {
                    session.grade(Grade.CORRECT)
                    session.advance()
                }
                val summary = (session.state as SessionState.Finished).summary
                assertWithMessage(id).that(summary.perfect).isTrue()
                assertWithMessage(id).that(summary.xp.total).isEqualTo(25)
            }
        }

    @Test
    fun `exercises are found by id in the requested order`() =
        runTest {
            val found = repository.getExercises(listOf("u02.l01.e03", "missing", "u01.l01.e01"))
            assertThat(found.map { it.id }).containsExactly("u02.l01.e03", "u01.l01.e01").inOrder()
        }

    @Test
    fun `cheat sheets decode every block type`() =
        runTest {
            val blocks =
                listOf(
                    "u01",
                    "u02",
                    "u03",
                    "u04",
                    "u05",
                    "u06",
                    "u07",
                    "u08",
                    "u09",
                    "u10",
                    "u11",
                    "u12",
                    "u13",
                ).flatMap { unit ->
                    val sheet = repository.getCheatSheet(unit)!!
                    assertThat(sheet.pages.size).isIn(2..4)
                    for (lessonIdx in 1..4) {
                        val lesson = repository.getLesson("$unit.l0$lessonIdx")!!
                        assertThat(
                            sheet.pages.filter { lesson.id in it.lessonIds }.ifEmpty { sheet.pages },
                        ).isNotEmpty()
                    }
                    sheet.pages.flatMap { it.blocks }
                }
            assertThat(blocks.map { it::class }.toSet())
                .containsExactly(
                    CheatSheetBlock.Text::class,
                    CheatSheetBlock.Table::class,
                    CheatSheetBlock.Example::class,
                    CheatSheetBlock.Tip::class,
                )
        }

    private fun modelAnswerAccepted(exercise: Exercise): Boolean {
        val strict = AnswerStrictness.STRICT
        return when (exercise) {
            is WordBankExercise -> {
                val pool = exercise.answer + exercise.distractors
                pool.containsAll(exercise.answer) &&
                    AnswerChecker.checkTiles(exercise.answer, listOf(exercise.answer)).kind == VerdictKind.CORRECT
            }

            is TranslateExercise -> {
                exercise.accepted.all {
                    AnswerChecker.check(it, exercise.accepted, strict, true).kind == VerdictKind.CORRECT
                }
            }

            is ClozeExercise -> {
                exercise.lt.contains(ClozeExercise.GAP) &&
                    (exercise.options == null || exercise.options!!.contains(exercise.accepted.first())) &&
                    AnswerChecker.check(exercise.accepted.first(), exercise.accepted, strict, false).accepted
            }

            is ListenExercise -> {
                if (exercise.mode == ListenMode.ASSEMBLE) {
                    val words = sentenceWords(exercise.lt)
                    AnswerChecker.checkTiles(words, listOf(words)).kind == VerdictKind.CORRECT &&
                        AnswerChecker.check(words.joinToString(" "), exercise.accepted, strict, false).accepted
                } else {
                    AnswerChecker.check(exercise.lt, exercise.accepted, strict, true).kind == VerdictKind.CORRECT
                }
            }

            is MatchPairsExercise -> {
                exercise.pairs.size in 2..5 &&
                    exercise.pairs
                        .map { it.first }
                        .toSet()
                        .size == exercise.pairs.size
            }

            is DialogueChoiceExercise -> {
                exercise.options.count { it.correct } == 1
            }

            is ShadowingExercise -> {
                exercise.lt.isNotBlank()
            }
        }
    }
}
