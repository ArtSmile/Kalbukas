package app.kalbukas.domain.engine.gamification

import app.kalbukas.domain.model.StreakState
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class StreakEvaluation(
    val state: StreakState,
    val freezesUsed: Int,
    val frozenDates: List<LocalDate>,
    val wasReset: Boolean,
)

/**
 * Daily streak rules with freeze consumption (SPEC.md §5.5).
 * A day is active once it earns at least 1 XP.
 */
object StreakEngine {
    /**
     * Checks missed days between [StreakState.lastActiveDate] and [today] when opening the app.
     * - If yesterday (or today) was already active, streak stays intact.
     * - If `missed` days were skipped and `availableFreezes >= missed`, consumes freezes for each missed day.
     * - Otherwise resets `current` streak to 0 while keeping `longest`.
     */
    fun evaluateOnOpen(
        state: StreakState,
        today: LocalDate,
        availableFreezes: Int,
    ): StreakEvaluation {
        val last =
            state.lastActiveDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: return StreakEvaluation(state, 0, emptyList(), false)

        if (!today.isAfter(last)) {
            return StreakEvaluation(state, 0, emptyList(), false)
        }

        val gapDays = ChronoUnit.DAYS.between(last, today)
        // Gap == 1 means yesterday was active; no day missed yet.
        if (gapDays <= 1L) {
            return StreakEvaluation(state, 0, emptyList(), false)
        }

        val missedCount = (gapDays - 1L).toInt()
        if (state.current == 0) {
            return StreakEvaluation(state, 0, emptyList(), false)
        }

        return if (availableFreezes >= missedCount) {
            val frozenDates = (1..missedCount).map { last.plusDays(it.toLong()) }
            val updatedLast = today.minusDays(1).toString()
            StreakEvaluation(
                state = state.copy(lastActiveDate = updatedLast),
                freezesUsed = missedCount,
                frozenDates = frozenDates,
                wasReset = false,
            )
        } else {
            StreakEvaluation(
                state = state.copy(current = 0),
                freezesUsed = 0,
                frozenDates = emptyList(),
                wasReset = true,
            )
        }
    }

    /** Records an active day (earned ≥ 1 XP) on [today]. */
    fun onActivity(
        state: StreakState,
        today: LocalDate,
        availableFreezes: Int,
    ): StreakEvaluation {
        val evaluated = evaluateOnOpen(state, today, availableFreezes)
        val afterOpen = evaluated.state
        val last = afterOpen.lastActiveDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        if (last != null && !today.isAfter(last)) {
            // Already counted today (or clock moved back).
            return evaluated
        }

        val newCurrent =
            if (last != null && ChronoUnit.DAYS.between(last, today) == 1L) {
                afterOpen.current + 1
            } else {
                1
            }
        val newLongest = maxOf(afterOpen.longest, newCurrent)
        return evaluated.copy(
            state = StreakState(current = newCurrent, longest = newLongest, lastActiveDate = today.toString()),
        )
    }
}
