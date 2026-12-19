package app.kalbukas.domain.engine.lesson

import java.time.Duration
import java.time.Instant

/** Hearts of the challenge mode (SPEC.md §5.3): 5 at most, one back every 30 minutes. */
data class HeartsState(
    val hearts: Int,
    val updatedAt: Instant,
)

object HeartsPolicy {
    const val MAX_HEARTS = 5
    val REFILL_INTERVAL: Duration = Duration.ofMinutes(30)

    /** Applies the refill that happened between [HeartsState.updatedAt] and [now]. Never goes back in time. */
    fun current(
        state: HeartsState?,
        now: Instant,
    ): HeartsState {
        if (state == null) return HeartsState(MAX_HEARTS, now)
        if (state.hearts >= MAX_HEARTS || !now.isAfter(state.updatedAt)) {
            return state.copy(hearts = state.hearts.coerceAtMost(MAX_HEARTS))
        }
        val refills = Duration.between(state.updatedAt, now).toMillis() / REFILL_INTERVAL.toMillis()
        if (refills == 0L) return state
        val hearts = (state.hearts + refills).coerceAtMost(MAX_HEARTS.toLong()).toInt()
        val updatedAt = if (hearts >= MAX_HEARTS) now else state.updatedAt.plus(REFILL_INTERVAL.multipliedBy(refills))
        return HeartsState(hearts, updatedAt)
    }

    /** After a session that ended with [left] hearts: the refill clock starts now if a heart was lost. */
    fun afterSession(
        before: HeartsState,
        left: Int,
        now: Instant,
    ): HeartsState =
        when {
            left >= before.hearts -> before
            before.hearts >= MAX_HEARTS -> HeartsState(left, now)
            else -> HeartsState(left, before.updatedAt)
        }
}
