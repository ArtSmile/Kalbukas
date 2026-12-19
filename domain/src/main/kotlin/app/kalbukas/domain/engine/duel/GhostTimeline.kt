package app.kalbukas.domain.engine.duel

import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.BotArchetype

/** One pre-generated answer event of the bot ghost during a 120s blitz duel (SPEC.md §5.4). */
data class GhostAnswer(
    val timeMs: Long,
    val correct: Boolean,
)

/**
 * Deterministic opponent timeline for a 120-second blitz duel (SPEC.md §5.4).
 * Average response time 3–6 s and accuracy 70–95% depend on league tier and bot archetype.
 */
data class GhostTimeline(
    val durationMs: Long,
    val events: List<GhostAnswer>,
) {
    /** Number of correct answers reached by [elapsedMs]. */
    fun scoreAt(elapsedMs: Long): Int = events.count { it.correct && it.timeMs <= elapsedMs }

    /** Total answered questions reached by [elapsedMs]. */
    fun answeredAt(elapsedMs: Long): Int = events.count { it.timeMs <= elapsedMs }

    /** Timestamp of the last correct answer at or before [elapsedMs], or null if none. */
    fun lastCorrectTimeAt(elapsedMs: Long): Long? =
        events.lastOrNull { it.correct && it.timeMs <= elapsedMs }?.timeMs

    /** Final winner calculation: higher correct count wins; tie-break is earlier last correct timestamp. */
    fun playerWon(
        playerScore: Int,
        playerLastCorrectMs: Long?,
        elapsedMs: Long = durationMs,
    ): Boolean {
        val botScore = scoreAt(elapsedMs)
        if (playerScore != botScore) return playerScore > botScore
        if (playerScore == 0) return false
        val pTime = playerLastCorrectMs ?: Long.MAX_VALUE
        val bTime = lastCorrectTimeAt(elapsedMs) ?: Long.MAX_VALUE
        return pTime < bTime
    }

    companion object {
        const val DUEL_DURATION_MS = 120_000L
        private const val MIN_TIER = 1
        private const val MAX_TIER = 6
        private const val BASE_TIME_LOW_TIER_MS = 5_800.0
        private const val BASE_TIME_HIGH_TIER_MS = 3_400.0
        private const val BASE_ACC_LOW_TIER = 0.72
        private const val BASE_ACC_HIGH_TIER = 0.93
        private const val MIN_ANSWER_MS = 2_000L
        private const val MAX_ANSWER_MS = 7_500L

        fun generate(
            seed: Long,
            tier: Int,
            archetype: BotArchetype,
            durationMs: Long = DUEL_DURATION_MS,
        ): GhostTimeline {
            val rng = SplitMix64(seed)
            val t = ((tier.coerceIn(MIN_TIER, MAX_TIER) - MIN_TIER).toDouble() / (MAX_TIER - MIN_TIER))

            val archetypeTimeShiftMs =
                when (archetype) {
                    BotArchetype.SPRINTER -> -400.0
                    BotArchetype.RIVAL -> -200.0
                    BotArchetype.STEADY -> 0.0
                    BotArchetype.NIGHT_OWL -> 150.0
                    BotArchetype.WEEKEND_WARRIOR -> 250.0
                }
            val archetypeAccShift =
                when (archetype) {
                    BotArchetype.RIVAL -> 0.03
                    BotArchetype.SPRINTER -> -0.02
                    BotArchetype.STEADY -> 0.02
                    BotArchetype.NIGHT_OWL -> 0.0
                    BotArchetype.WEEKEND_WARRIOR -> -0.01
                }

            val avgMs =
                (
                    BASE_TIME_LOW_TIER_MS + (BASE_TIME_HIGH_TIER_MS - BASE_TIME_LOW_TIER_MS) * t +
                        archetypeTimeShiftMs
                ).coerceIn(3_000.0, 6_000.0)
            val accuracy =
                (BASE_ACC_LOW_TIER + (BASE_ACC_HIGH_TIER - BASE_ACC_LOW_TIER) * t + archetypeAccShift)
                    .coerceIn(0.70, 0.95)

            val events = mutableListOf<GhostAnswer>()
            var elapsed = 0L
            while (true) {
                // Jitter in [0.75, 1.25] around average response time.
                val step = (avgMs * (0.75 + rng.nextDouble() * 0.5)).toLong().coerceIn(MIN_ANSWER_MS, MAX_ANSWER_MS)
                elapsed += step
                if (elapsed > durationMs) break
                val correct = rng.nextDouble() < accuracy
                events += GhostAnswer(timeMs = elapsed, correct = correct)
            }
            return GhostTimeline(durationMs = durationMs, events = events)
        }
    }
}
