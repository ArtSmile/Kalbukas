package app.kalbukas.domain.engine.fsrs

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class ReviewSessionTest {
    private val t0 = Instant.parse("2026-12-21T08:00:00Z")
    private val scheduler = FsrsScheduler(FsrsParameters(enableFuzz = false))

    private fun card(
        id: String,
        state: CardState = CardState.NEW,
        dueMinutes: Long = 0,
    ) = FsrsCard(id = id, state = state, due = t0.plus(Duration.ofMinutes(dueMinutes)))

    @Test
    fun `short steps come first, then reviews by due date, then new cards, within the limit`() {
        val due =
            listOf(
                card("r2", CardState.REVIEW, -10),
                card("l1", CardState.LEARNING, -1),
                card("r1", CardState.REVIEW, -100),
            )
        val fresh = listOf(card("n1"), card("n2"), card("n3"))
        assertThat(ReviewSession.order(due, fresh, limit = 5).map { it.id })
            .containsExactly("l1", "r1", "r2", "n1", "n2")
            .inOrder()
    }

    @Test
    fun `a new card rated good comes back once and then graduates`() {
        val session = ReviewSession(listOf(card("a"), card("b")), scheduler)
        assertThat(session.current!!.id).isEqualTo("a")
        val (learning, log) = session.rate(Rating.GOOD, t0)
        assertThat(log.stateBefore).isEqualTo(CardState.NEW)
        assertThat(learning.state).isEqualTo(CardState.LEARNING)
        assertThat(session.remaining).isEqualTo(2)
        session.rate(Rating.EASY, t0) // b graduates at once
        val (graduated, _) = session.rate(Rating.GOOD, t0.plusSeconds(60))
        assertThat(graduated.state).isEqualTo(CardState.REVIEW)
        assertThat(session.finished).isTrue()
        assertThat(session.cardsReviewed).isEqualTo(2)
        assertThat(session.totalRatings).isEqualTo(3)
    }

    @Test
    fun `again keeps a card in the session until it is known`() {
        val session = ReviewSession(listOf(card("a")), scheduler)
        var now = t0
        repeat(3) {
            session.rate(Rating.AGAIN, now)
            now = now.plusSeconds(30)
        }
        assertThat(session.remaining).isEqualTo(1)
        session.rate(Rating.GOOD, now)
        session.rate(Rating.GOOD, now.plusSeconds(30))
        assertThat(session.finished).isTrue()
        assertThat(session.cardsReviewed).isEqualTo(1)
    }

    @Test
    fun `preview shows what each button does for the current card`() {
        val session = ReviewSession(listOf(card("a")), scheduler)
        val preview = session.preview(t0)
        assertThat(preview.keys).containsExactlyElementsIn(Rating.entries)
        assertThat(preview.getValue(Rating.GOOD).interval).isEqualTo(Duration.ofMinutes(10))
        assertThat(session.remaining).isEqualTo(1)
    }
}
