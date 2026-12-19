package app.kalbukas.domain.engine.fsrs

import app.kalbukas.domain.engine.random.SplitMix64
import java.time.Duration
import java.time.Instant
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round

/**
 * FSRS-5 scheduler with (re)learning steps, matching py-fsrs 5.x (SPEC.md §5.1, golden values in `FsrsGoldenTest`).
 * Pure and deterministic: time comes in as [Instant], fuzz is seeded by card id and repetition count.
 */
class FsrsScheduler(
    private val params: FsrsParameters = FsrsParameters(),
) {
    private val w = params.w

    /** What each rating would do right now. */
    fun preview(
        card: FsrsCard,
        now: Instant,
    ): Map<Rating, SchedulingPreview> =
        Rating.entries.associateWith { rating ->
            val (next, _) = review(card, rating, now)
            SchedulingPreview(next.due, Duration.between(now, next.due), next.state)
        }

    /** Probability of recall at [now]; 0 for a card that was never rated. */
    fun retrievability(
        card: FsrsCard,
        now: Instant,
    ): Double {
        val last = card.lastReview ?: return 0.0
        val stability = card.stability ?: return 0.0
        return retrievability(max(0L, wholeDays(last, now)).toDouble(), stability)
    }

    fun review(
        card: FsrsCard,
        rating: Rating,
        now: Instant,
    ): Pair<FsrsCard, ReviewLog> {
        val daysSinceLast = card.lastReview?.let { wholeDays(it, now) }
        val sameDay = daysSinceLast != null && daysSinceLast < 1
        val s = card.stability
        val d = card.difficulty

        val (stability, difficulty) =
            when {
                s == null || d == null -> initialStability(rating) to initialDifficulty(rating)
                sameDay -> shortTermStability(s, rating) to nextDifficulty(d, rating)
                else -> nextStability(d, s, retrievability(card, now), rating) to nextDifficulty(d, rating)
            }

        val next: Step =
            when (card.state) {
                CardState.NEW, CardState.LEARNING -> {
                    stepThrough(params.learningSteps, CardState.LEARNING, card.step, rating, stability)
                }

                CardState.RELEARNING -> {
                    stepThrough(params.relearningSteps, CardState.RELEARNING, card.step, rating, stability)
                }

                CardState.REVIEW -> {
                    if (rating == Rating.AGAIN && params.relearningSteps.isNotEmpty()) {
                        Step(CardState.RELEARNING, 0, params.relearningSteps[0])
                    } else {
                        Step(CardState.REVIEW, 0, Duration.ofDays(nextIntervalDays(stability)))
                    }
                }
            }

        val interval =
            if (next.state == CardState.REVIEW && params.enableFuzz) {
                fuzzed(next.interval, card.id, card.reps)
            } else {
                next.interval
            }
        val due = now.plus(interval)
        val elapsed = max(0L, daysSinceLast ?: 0L).toInt()
        val updated =
            card.copy(
                state = next.state,
                step = next.step,
                stability = stability,
                difficulty = difficulty,
                due = due,
                lastReview = now,
                reps = card.reps + 1,
                lapses = card.lapses + if (card.state == CardState.REVIEW && rating == Rating.AGAIN) 1 else 0,
                elapsedDays = elapsed,
                scheduledDays = if (next.state == CardState.REVIEW) interval.toDays().toInt() else 0,
            )
        val log = ReviewLog(card.id, rating, card.state, due, stability, difficulty, elapsed, now)
        return updated to log
    }

    private data class Step(val state: CardState, val step: Int, val interval: Duration)

    private fun stepThrough(
        steps: List<Duration>,
        learningState: CardState,
        step: Int,
        rating: Rating,
        stability: Double,
    ): Step {
        val graduate = Step(CardState.REVIEW, 0, Duration.ofDays(nextIntervalDays(stability)))
        if (steps.isEmpty() || (step >= steps.size && rating != Rating.AGAIN)) return graduate
        return when (rating) {
            Rating.AGAIN -> {
                Step(learningState, 0, steps[0])
            }

            Rating.HARD -> {
                Step(
                    learningState,
                    step,
                    when {
                        step == 0 && steps.size == 1 -> steps[0].multipliedBy(3).dividedBy(2)
                        step == 0 -> steps[0].plus(steps[1]).dividedBy(2)
                        else -> steps[step]
                    },
                )
            }

            Rating.GOOD -> {
                if (step + 1 == steps.size) graduate else Step(learningState, step + 1, steps[step + 1])
            }

            Rating.EASY -> {
                graduate
            }
        }
    }

    private fun retrievability(
        elapsedDays: Double,
        stability: Double,
    ): Double = (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    private fun initialStability(rating: Rating): Double = max(w[rating.value - 1], MIN_INITIAL_STABILITY)

    private fun initialDifficulty(rating: Rating): Double = clampDifficulty(rawInitialDifficulty(rating))

    private fun rawInitialDifficulty(rating: Rating): Double = w[4] - exp(w[5] * (rating.value - 1)) + 1

    private fun nextDifficulty(
        difficulty: Double,
        rating: Rating,
    ): Double {
        val delta = -(w[6] * (rating.value - 3))
        val damped = difficulty + (10.0 - difficulty) * delta / 9.0
        val reverted = w[7] * initialDifficulty(Rating.EASY) + (1 - w[7]) * damped
        return clampDifficulty(reverted)
    }

    private fun shortTermStability(
        stability: Double,
        rating: Rating,
    ): Double = stability * exp(w[17] * (rating.value - 3 + w[18]))

    private fun nextStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        rating: Rating,
    ): Double =
        if (rating == Rating.AGAIN) {
            val longTerm =
                w[11] * difficulty.pow(-w[12]) * ((stability + 1).pow(w[13]) - 1) * exp((1 - retrievability) * w[14])
            min(longTerm, stability / exp(w[17] * w[18]))
        } else {
            val hardPenalty = if (rating == Rating.HARD) w[15] else 1.0
            val easyBonus = if (rating == Rating.EASY) w[16] else 1.0
            stability *
                (
                    1 +
                        exp(w[8]) * (11 - difficulty) * stability.pow(-w[9]) *
                        (exp((1 - retrievability) * w[10]) - 1) * hardPenalty * easyBonus
                )
        }

    /** Whole days, like `timedelta.days` in py-fsrs (rounded down). */
    private fun wholeDays(
        from: Instant,
        to: Instant,
    ): Long = Math.floorDiv(Duration.between(from, to).seconds, SECONDS_PER_DAY)

    private fun nextIntervalDays(stability: Double): Long {
        // kotlin.math.round rounds half to even, like Python's round().
        val days = round(stability / FACTOR * (params.desiredRetention.pow(1 / DECAY) - 1)).toLong()
        return days.coerceIn(1L, params.maximumInterval.toLong())
    }

    private fun clampDifficulty(d: Double): Double = d.coerceIn(1.0, 10.0)

    /** py-fsrs fuzz ranges, with a seeded generator instead of `random()`. */
    private fun fuzzed(
        interval: Duration,
        cardId: String,
        reps: Int,
    ): Duration {
        val days = interval.toDays()
        if (days < FUZZ_MIN_DAYS) return interval
        var delta = 1.0
        for ((start, end, factor) in FUZZ_RANGES) {
            delta += factor * max(min(days.toDouble(), end) - start, 0.0)
        }
        val maxIvl = min(round(days + delta).toLong(), params.maximumInterval.toLong())
        val minIvl = min(max(2L, round(days - delta).toLong()), maxIvl)
        val random = SplitMix64(SplitMix64.seedOf(cardId, reps)).nextDouble()
        val fuzzedDays = min(round(random * (maxIvl - minIvl + 1) + minIvl).toLong(), params.maximumInterval.toLong())
        return Duration.ofDays(fuzzedDays)
    }

    companion object {
        const val DECAY = -0.5

        /** `0.9^(1/DECAY) − 1` (≈ 19/81): retrievability is exactly 90% after S days. Computed as py-fsrs does. */
        val FACTOR = 0.9.pow(1 / DECAY) - 1
        private const val MIN_INITIAL_STABILITY = 0.1
        private const val SECONDS_PER_DAY = 86_400L
        private const val FUZZ_MIN_DAYS = 2.5
        private val FUZZ_RANGES =
            listOf(
                Triple(2.5, 7.0, 0.15),
                Triple(7.0, 20.0, 0.1),
                Triple(20.0, Double.POSITIVE_INFINITY, 0.05),
            )
    }
}
