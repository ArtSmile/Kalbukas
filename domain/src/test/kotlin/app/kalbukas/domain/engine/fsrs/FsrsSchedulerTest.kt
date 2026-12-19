package app.kalbukas.domain.engine.fsrs

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class FsrsSchedulerTest {
    private val t0 = Instant.parse("2026-12-21T08:00:00Z")
    private val plain = FsrsScheduler(FsrsParameters(enableFuzz = false))
    private val fuzzy = FsrsScheduler()

    private fun newCard(id: String = "v.kava") = FsrsCard(id = id, due = t0)

    @Test
    fun `preview of a new card gives the learning steps and graduation`() {
        val preview = plain.preview(newCard(), t0)
        assertThat(preview.getValue(Rating.AGAIN).interval).isEqualTo(Duration.ofMinutes(1))
        assertThat(preview.getValue(Rating.HARD).interval).isEqualTo(Duration.ofSeconds(330))
        assertThat(preview.getValue(Rating.GOOD).interval).isEqualTo(Duration.ofMinutes(10))
        assertThat(preview.getValue(Rating.EASY).interval).isEqualTo(Duration.ofDays(16))
        assertThat(preview.getValue(Rating.EASY).state).isEqualTo(CardState.REVIEW)
    }

    @Test
    fun `preview does not change the card and agrees with review`() {
        val card = newCard()
        val preview = fuzzy.preview(card, t0)
        Rating.entries.forEach { rating ->
            assertThat(fuzzy.review(card, rating, t0).first.due).isEqualTo(preview.getValue(rating).due)
        }
        assertThat(card.reps).isEqualTo(0)
    }

    @Test
    fun `counters and the log describe the review`() {
        var card = newCard()
        val (learning, log) = plain.review(card, Rating.GOOD, t0)
        assertThat(log.stateBefore).isEqualTo(CardState.NEW)
        assertThat(log.rating).isEqualTo(Rating.GOOD)
        assertThat(learning.reps).isEqualTo(1)
        card = plain.review(learning, Rating.GOOD, learning.due).first
        assertThat(card.state).isEqualTo(CardState.REVIEW)
        assertThat(card.scheduledDays).isEqualTo(4)
        val lapsed = plain.review(card, Rating.AGAIN, card.due).first
        assertThat(lapsed.lapses).isEqualTo(1)
        assertThat(lapsed.elapsedDays).isEqualTo(4)
        assertThat(lapsed.state).isEqualTo(CardState.RELEARNING)
    }

    @Test
    fun `fuzz is deterministic and stays close to the plain interval`() {
        var card = newCard()
        repeat(5) { card = plain.review(card, Rating.GOOD, card.due).first }
        val now = card.due
        val plainDays = plain.review(card, Rating.GOOD, now).first.scheduledDays
        val fuzzed = fuzzy.review(card, Rating.GOOD, now).first
        assertThat(fuzzy.review(card, Rating.GOOD, now).first).isEqualTo(fuzzed)
        // py-fsrs range for this interval: ±(1 + 0.15·4.5 + 0.1·13 + 0.05·(days − 20))
        val delta = 1 + 0.675 + 1.3 + 0.05 * (plainDays - 20)
        assertThat(fuzzed.scheduledDays.toDouble()).isWithin(delta + 1).of(plainDays.toDouble())
        val otherCard = fuzzy.review(card.copy(id = "v.arbata"), Rating.GOOD, now).first
        assertThat(otherCard.stability).isEqualTo(fuzzed.stability)
    }

    @Test
    fun `short intervals are never fuzzed and the maximum interval holds`() {
        val capped = FsrsScheduler(FsrsParameters(maximumInterval = 30))
        var card = newCard()
        repeat(8) { card = capped.review(card, Rating.EASY, card.due).first }
        assertThat(card.scheduledDays).isAtMost(30)
        val learning = fuzzy.review(newCard(), Rating.GOOD, t0).first
        assertThat(Duration.between(t0, learning.due)).isEqualTo(Duration.ofMinutes(10))
    }

    @Test
    fun `difficulty stays within 1 to 10`() {
        var hard = newCard("a")
        var easy = newCard("b")
        repeat(30) {
            hard = plain.review(hard, Rating.AGAIN, hard.due).first
            easy = plain.review(easy, Rating.EASY, easy.due).first
        }
        assertThat(hard.difficulty).isAtMost(10.0)
        assertThat(easy.difficulty).isAtLeast(1.0)
        assertThat(easy.scheduledDays).isAtMost(36_500)
    }

    @Test
    fun `wrong number of weights is rejected`() {
        val result = runCatching { FsrsParameters(w = List(17) { 1.0 }) }
        assertThat(result.isFailure).isTrue()
    }
}
