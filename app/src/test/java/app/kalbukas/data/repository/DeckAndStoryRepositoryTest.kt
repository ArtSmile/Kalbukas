package app.kalbukas.data.repository

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kalbukas.data.content.AndroidAssetSource
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.domain.engine.answer.AnswerChecker
import app.kalbukas.domain.engine.fsrs.CardState
import app.kalbukas.domain.engine.fsrs.FsrsScheduler
import app.kalbukas.domain.engine.fsrs.Rating
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.NewCard
import app.kalbukas.domain.model.toExercise
import app.kalbukas.inMemoryDatabase
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Phase 3 data on the real bundled content: the deck, stories and case drills. */
@RunWith(AndroidJUnit4::class)
@Config(application = Application::class)
class DeckAndStoryRepositoryTest {
    private val zone = ZoneId.of("Europe/Vilnius")
    private val t0 = Instant.parse("2026-12-21T08:00:00Z")
    private val clock = Clock.fixed(t0, zone)
    private lateinit var db: KalbukasDatabase
    private lateinit var deck: ReviewRepositoryImpl
    private lateinit var stories: StoryRepositoryImpl
    private lateinit var caseLab: CaseLabRepositoryImpl

    @Before
    fun setUp() {
        db = inMemoryDatabase()
        runBlocking {
            val assets = AndroidAssetSource(ApplicationProvider.getApplicationContext<Context>().assets)
            ContentImporter(assets, db, clock, Dispatchers.IO).sync()
        }
        deck = ReviewRepositoryImpl(db, clock)
        stories = StoryRepositoryImpl(db, clock, DomainEventBus())
        caseLab = CaseLabRepositoryImpl(db.contentDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `a finished lesson puts its new words into the deck once`() =
        runTest {
            assertThat(deck.addLessonVocab("u01.l01", t0)).isEqualTo(12)
            assertThat(deck.addLessonVocab("u01.l01", t0.plusSeconds(60))).isEqualTo(0)
            assertThat(deck.observeDeckIds().first()).contains("v.aciu")
            val stats = deck.stats(t0)
            assertThat(stats.total).isEqualTo(12)
            assertThat(stats.due).isEqualTo(0)
            assertThat(stats.newAvailable).isEqualTo(12)
        }

    @Test
    fun `cards carry the vocabulary word and its example with the highlight`() =
        runTest {
            deck.addLessonVocab("u01.l01", t0)
            val cards = deck.sessionCards(t0)
            val labas = cards.first { it.vocabId == "p.labas" }
            assertThat(labas.word).isEqualTo("Labas!")
            assertThat(labas.wordStressed).isEqualTo("Lãbas!")
            assertThat(labas.contextLt).isEqualTo("Labas, Rūta!")
            assertThat(labas.highlight).containsExactly("Labas")
            // a phrase without an example is its own context
            val morning = cards.first { it.vocabId == "p.labas_rytas" }
            assertThat(morning.contextLt).isEqualTo(morning.word)
            assertThat(morning.highlight).containsExactly(morning.word)
        }

    @Test
    fun `at most 15 new cards start per local day`() =
        runTest {
            listOf("u01.l01", "u01.l02", "u01.l03").forEach { deck.addLessonVocab(it, t0) }
            val scheduler = FsrsScheduler()
            val first = deck.sessionCards(t0)
            assertThat(first).hasSize(15)
            first.forEach { card ->
                val (next, log) = scheduler.review(card.fsrs, Rating.EASY, t0)
                deck.saveReview(next, log, 1_000)
            }
            assertThat(deck.stats(t0).newAvailable).isEqualTo(0)
            assertThat(deck.sessionCards(t0)).isEmpty()
            // midnight in Vilnius is 22:00 UTC: a new day, new cards again
            val tomorrow = Instant.parse("2026-12-21T22:30:00Z")
            assertThat(deck.stats(tomorrow).newAvailable).isGreaterThan(0)
        }

    @Test
    fun `ratings are saved and a mistake brings a seen card back today`() =
        runTest {
            deck.addLessonVocab("u02.l01", t0)
            val card = deck.sessionCards(t0).first()
            val (next, log) = FsrsScheduler().review(card.fsrs, Rating.EASY, t0)
            deck.saveReview(next, log, 2_500)
            val saved = db.fsrsDao().getCard(card.fsrs.id)!!
            assertThat(saved.state).isEqualTo(CardState.REVIEW.name)
            assertThat(saved.due).isGreaterThan(t0.plus(Duration.ofDays(2)).toEpochMilli())
            assertThat(saved.reps).isEqualTo(1)

            val later = t0.plus(Duration.ofHours(2))
            assertThat(deck.stats(later).due).isEqualTo(0)
            deck.resurface(listOf(card.fsrs.id), later)
            assertThat(deck.stats(later).due).isEqualTo(1)
            assertThat(db.fsrsDao().getCard(card.fsrs.id)!!.stability).isEqualTo(saved.stability)
        }

    @Test
    fun `a story word without a vocabulary entry becomes a user card`() =
        runTest {
            val added =
                deck.addCards(
                    listOf(
                        NewCard(
                            "user.šeštadienis",
                            null,
                            "šeštadienis",
                            "суббота",
                            "Šiandien šeštadienis.",
                            "Сегодня суббота.",
                            listOf("šeštadienis"),
                        ),
                    ),
                    t0,
                )
            assertThat(added).isEqualTo(1)
            val card = deck.sessionCards(t0).single()
            assertThat(card.word).isEqualTo("šeštadienis")
            assertThat(card.translation).isEqualTo("суббота")
            assertThat(card.wordAudio).isEqualTo("šeštadienis")
        }

    @Test
    fun `stories load with tokens that join back into every line`() =
        runTest {
            listOf("s01", "s02", "s03", "s04", "s05", "s06", "s07", "s08").forEach { id ->
                val story = stories.getStory(id)!!
                assertThat(story.questions.size).isAtLeast(5)
                story.lines.forEach { line ->
                    val joined = line.tokens.joinToString("") { (if (it.spaceBefore) " " else "") + it.text }
                    assertWithMessage(line.id).that(joined).isEqualTo(line.lt)
                    line.tokens.filter { it.isWord }.forEach { token ->
                        assertWithMessage("${line.id} ${token.text}").that(token.cardId).isNotNull()
                        assertWithMessage("${line.id} ${token.text}").that(token.ru).isNotNull()
                    }
                }
                story.questions.forEach { assertThat(it.correctIndex).isIn(it.options.indices) }
            }
            val kavine =
                stories
                    .getStory("s01")!!
                    .lines[1]
                    .tokens
                    .first { it.text == "kavinę" }
            assertThat(kavine.case).isEqualTo(GrammaticalCase.ACCUSATIVE)
            assertThat(kavine.cardId).isEqualTo("v.kavine")
        }

    @Test
    fun `a story gives XP once per local day`() =
        runTest {
            assertThat(stories.recordCompletion("s01", 2, t0)).isEqualTo(10)
            assertThat(stories.recordCompletion("s01", 3, t0.plusSeconds(600))).isEqualTo(0)
            assertThat(stories.recordCompletion("s01", 1, t0.plus(Duration.ofDays(1)))).isEqualTo(10)
            val progress = stories.observeProgress().first().getValue("s01")
            assertThat(progress.completions).isEqualTo(3)
            assertThat(progress.bestCorrect).isEqualTo(3)
            assertThat(db.xpDao().observeTotalXp().first()).isEqualTo(20)
        }

    @Test
    fun `every case has a reference card and drills that its own answer passes`() =
        runTest {
            GrammaticalCase.entries.forEach { case ->
                val info = caseLab.getCase(case)!!
                assertWithMessage(case.code).that(info.endings).isNotEmpty()
                assertWithMessage(case.code).that(info.drillCount).isAtLeast(4)
            }
            val drills = caseLab.drills(null)
            assertThat(drills.size).isAtLeast(30)
            drills.forEach { drill ->
                val exercise = drill.toExercise()
                if (exercise.options != null) {
                    assertWithMessage(drill.id).that(exercise.options).contains(drill.accepted.first())
                }
                assertWithMessage(drill.id)
                    .that(
                        AnswerChecker
                            .check(
                                drill.accepted.first(),
                                exercise.accepted,
                                AnswerStrictness.STRICT,
                                false,
                            ).accepted,
                    ).isTrue()
                assertWithMessage(drill.id).that(exercise.lt).contains("___")
            }
            GrammaticalCase.entries.forEach { case ->
                val caseExercises = drills.filter { it.case == case }.map { it.toExercise() }
                assertWithMessage("${case.code} ending-choice")
                    .that(caseExercises.count { it.isEndingGap && it.options != null })
                    .isAtLeast(1)
                assertWithMessage("${case.code} ending-typing")
                    .that(caseExercises.count { it.isEndingGap && it.options == null })
                    .isAtLeast(1)
            }
            assertThat(
                caseLab.drills(GrammaticalCase.LOCATIVE).map { it.case }.toSet(),
            ).containsExactly(GrammaticalCase.LOCATIVE)
        }

    @Test
    fun `drill mistakes can be loaded again for Fix mistakes`() =
        runTest {
            val lessons = LessonRepositoryImpl(db.contentDao())
            val found = lessons.getExercises(listOf("cd.001", "u01.l01.e01"))
            assertThat(found.map { it.id }).containsExactly("cd.001", "u01.l01.e01").inOrder()
            assertThat(found.first().grammarTag).isEqualTo("NOM")
        }
}
