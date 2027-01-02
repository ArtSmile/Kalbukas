package app.kalbukas.data.repository

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.engine.lesson.XpBreakdown
import app.kalbukas.domain.model.NewMistake
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class MistakeAndProgressRepositoryTest {
    private val db: KalbukasDatabase = inMemoryDatabase()
    private val zone = ZoneId.of("Europe/Vilnius")
    private val clock = Clock.fixed(Instant.parse("2026-12-20T22:30:00Z"), zone)
    private val mistakes = MistakeRepositoryImpl(db.mistakeDao())
    private val progress = ProgressRepositoryImpl(db, clock, DomainEventBus())

    @After
    fun tearDown() {
        db.close()
    }

    private fun mistake(id: String) = NewMistake(id, "ACC.SG", listOf("v.kava"), "kava", "kavą")

    @Test
    fun `a wrong answer is logged once while it stays open`() =
        runTest {
            val t = clock.instant()
            mistakes.log(mistake("u02.l01.e03"), t)
            mistakes.log(mistake("u02.l01.e03"), t.plusSeconds(5))
            mistakes.log(mistake("u02.l01.e04"), t.plusSeconds(10))
            val open = mistakes.openMistakes()
            assertThat(open.map { it.exerciseId }).containsExactly("u02.l01.e04", "u02.l01.e03").inOrder()
            assertThat(open.last().vocabRefs).containsExactly("v.kava")
            assertThat(mistakes.observeOpenCount().first()).isEqualTo(2)

            mistakes.markFixed(setOf("u02.l01.e03"), t.plusSeconds(60))
            assertThat(mistakes.openMistakes().map { it.exerciseId }).containsExactly("u02.l01.e04")

            // fixed mistakes do not block a new one for the same exercise
            mistakes.log(mistake("u02.l01.e03"), t.plusSeconds(120))
            assertThat(mistakes.observeOpenCount().first()).isEqualTo(2)
        }

    @Test
    fun `a finished lesson saves progress, XP, Gintarai and the local activity day`() =
        runTest {
            val summary = summary(SessionMode.LESSON, xp = 25, gintarai = 10, accuracy = 0.75f)
            progress.recordSession("u01.l01", summary, clock.instant())
            progress.recordSession("u01.l01", summary.copy(accuracy = 0.5f), clock.instant())

            val lesson = db.lessonProgressDao().get("u01.l01")!!
            assertThat(lesson.status).isEqualTo("COMPLETED")
            assertThat(lesson.completions).isEqualTo(2)
            assertThat(lesson.bestAccuracy).isEqualTo(0.75f)
            assertThat(db.xpDao().observeTotalXp().first()).isEqualTo(50)
            assertThat(db.walletDao().observeBalance().first()).isEqualTo(20)
            // 22:30 UTC is already 00:30 on Monday in Vilnius: ISO week 52
            val day = db.xpDao().getDay("2026-12-21")!!
            assertThat(day.lessons).isEqualTo(2)
            assertThat(day.xp).isEqualTo(50)
            assertThat(db.xpDao().observeWeekXp("2026-W52").first()).isEqualTo(50)
        }

    @Test
    fun `a mistakes session gives XP without lesson progress or Gintarai`() =
        runTest {
            progress.recordSession(
                null,
                summary(SessionMode.MISTAKES, xp = 3, gintarai = 0, accuracy = 1f),
                clock.instant(),
            )
            assertThat(db.lessonProgressDao().observeAll().first()).isEmpty()
            assertThat(db.xpDao().observeTotalXp().first()).isEqualTo(3)
            assertThat(db.walletDao().observeBalance().first()).isEqualTo(0)
            assertThat(db.xpDao().getDay("2026-12-21")!!.lessons).isEqualTo(0)
        }

    private fun summary(
        mode: SessionMode,
        xp: Int,
        gintarai: Int,
        accuracy: Float,
    ) = SessionSummary(
        mode = mode,
        xp = XpBreakdown(xp, 0, 0, 1.0, xp),
        gintarai = gintarai,
        accuracy = accuracy,
        perfect = false,
        firstTryCorrect = 0,
        graded = 0,
        maxCombo = 0,
        heartsLeft = null,
        fixedExerciseIds = emptySet(),
        wrongExerciseIds = emptySet(),
    )
}
