package app.kalbukas.domain.engine.fsrs

import java.time.Duration
import java.time.Instant

/**
 * One "smart review" session over a fixed set of cards (SPEC.md §5.1). A card whose next due time falls within
 * [learnAhead] (learning steps after "Снова"/"Трудно") comes back at the end of the queue, like in Anki, so the
 * session ends only when every card left the short steps.
 */
class ReviewSession(
    cards: List<FsrsCard>,
    private val scheduler: FsrsScheduler,
    private val learnAhead: Duration = DEFAULT_LEARN_AHEAD,
) {
    private val queue = ArrayDeque(cards)
    private val rated = mutableSetOf<String>()
    private var ratings = 0

    val current: FsrsCard? get() = queue.firstOrNull()
    val remaining: Int get() = queue.size
    val finished: Boolean get() = queue.isEmpty()

    /** Distinct cards rated at least once. */
    val cardsReviewed: Int get() = rated.size
    val totalRatings: Int get() = ratings

    fun preview(now: Instant): Map<Rating, SchedulingPreview> =
        scheduler.preview(checkNotNull(current) { "session is finished" }, now)

    /** Rates the current card and moves on. Returns the updated card and its log to save. */
    fun rate(
        rating: Rating,
        now: Instant,
    ): Pair<FsrsCard, ReviewLog> {
        val card = queue.removeFirstOrNull() ?: error("session is finished")
        val result = scheduler.review(card, rating, now)
        rated += card.id
        ratings++
        if (!result.first.due.isAfter(now.plus(learnAhead))) queue.addLast(result.first)
        return result
    }

    companion object {
        val DEFAULT_LEARN_AHEAD: Duration = Duration.ofMinutes(20)

        /** Learning and relearning cards first, then reviews by due date, then new cards; at most [limit]. */
        fun order(
            due: List<FsrsCard>,
            fresh: List<FsrsCard>,
            limit: Int,
        ): List<FsrsCard> {
            val (short, long) = due.partition { it.state == CardState.LEARNING || it.state == CardState.RELEARNING }
            return (short.sortedBy { it.due } + long.sortedBy { it.due } + fresh).distinctBy { it.id }.take(limit)
        }
    }
}
