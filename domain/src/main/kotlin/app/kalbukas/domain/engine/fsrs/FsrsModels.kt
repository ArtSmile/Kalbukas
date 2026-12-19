package app.kalbukas.domain.engine.fsrs

import java.time.Duration
import java.time.Instant

/** Review grades (SPEC.md §5.1). */
enum class Rating(val value: Int) {
    AGAIN(1),
    HARD(2),
    GOOD(3),
    EASY(4),
    ;

    companion object {
        fun of(value: Int): Rating = entries.first { it.value == value }
    }
}

/** `NEW → LEARNING → REVIEW ⇄ RELEARNING`. A NEW card is a learning card at step 0 that was never rated. */
enum class CardState { NEW, LEARNING, REVIEW, RELEARNING }

/**
 * Scheduling state of one card. [stability] and [difficulty] are null until the first rating.
 * [step] is the index into the (re)learning steps and is only meaningful in LEARNING / RELEARNING.
 */
data class FsrsCard(
    val id: String,
    val state: CardState = CardState.NEW,
    val step: Int = 0,
    val stability: Double? = null,
    val difficulty: Double? = null,
    val due: Instant,
    val lastReview: Instant? = null,
    val reps: Int = 0,
    val lapses: Int = 0,
    val elapsedDays: Int = 0,
    val scheduledDays: Int = 0,
)

/** What one rating did; [stateBefore] tells new cards (`NEW`) apart for the daily new-card limit. */
data class ReviewLog(
    val cardId: String,
    val rating: Rating,
    val stateBefore: CardState,
    val due: Instant,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Int,
    val reviewedAt: Instant,
)

/** Result of a rating that has not been applied yet, for the "10 мин / 3 дн" labels on the buttons. */
data class SchedulingPreview(val due: Instant, val interval: Duration, val state: CardState)

/** FSRS-5 parameters; defaults are the published FSRS-5 weights (SPEC.md §5.1). */
data class FsrsParameters(
    val w: List<Double> = DEFAULT_WEIGHTS,
    val desiredRetention: Double = 0.9,
    val learningSteps: List<Duration> = listOf(Duration.ofMinutes(1), Duration.ofMinutes(10)),
    val relearningSteps: List<Duration> = listOf(Duration.ofMinutes(10)),
    val maximumInterval: Int = 36_500,
    val enableFuzz: Boolean = true,
) {
    init {
        require(w.size == WEIGHT_COUNT) { "FSRS-5 needs $WEIGHT_COUNT weights, got ${w.size}" }
        require(desiredRetention > 0.0 && desiredRetention < 1.0) { "desiredRetention must be in (0, 1)" }
        require(maximumInterval >= 1) { "maximumInterval must be at least 1 day" }
    }

    companion object {
        const val WEIGHT_COUNT = 19
        val DEFAULT_WEIGHTS =
            listOf(
                0.40255,
                1.18385,
                3.173,
                15.69105,
                7.1949,
                0.5345,
                1.4604,
                0.0046,
                1.54575,
                0.1192,
                1.01925,
                1.9395,
                0.11,
                0.29605,
                2.2698,
                0.2315,
                2.9898,
                0.51655,
                0.6621,
            )
    }
}
