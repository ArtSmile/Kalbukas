package app.kalbukas.domain.engine.gamification

import app.kalbukas.domain.model.AchievementDefinition

data class AchievementEvaluation(
    val value: Long,
    val newTierReached: Int,
    val rewardGintarai: Int,
    val newlyUnlocked: Boolean,
)

/**
 * Pure tier evaluation for achievements (SPEC.md §3.8, §5.5).
 * Each achievement has Bronze/Silver/Gold thresholds and grants the reward for each newly crossed tier once.
 */
object AchievementEngine {
    fun evaluate(
        definition: AchievementDefinition,
        previousTierReached: Int,
        currentValue: Long,
    ): AchievementEvaluation {
        val reached = definition.tiers.count { currentValue >= it.toLong() }
        val newTier = maxOf(previousTierReached, reached).coerceAtMost(definition.tiers.size)
        var reward = 0
        if (newTier > previousTierReached) {
            for (tierIndex in previousTierReached until newTier) {
                reward += definition.rewardGintarai.getOrElse(tierIndex) { 0 }
            }
        }
        return AchievementEvaluation(
            value = currentValue,
            newTierReached = newTier,
            rewardGintarai = reward,
            newlyUnlocked = newTier > previousTierReached,
        )
    }
}
