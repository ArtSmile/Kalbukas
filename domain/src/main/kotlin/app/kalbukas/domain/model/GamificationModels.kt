package app.kalbukas.domain.model

import java.time.Instant

enum class QuestDifficulty { EASY, MEDIUM, HARD }

enum class QuestMetric {
    XP_TODAY,
    STORIES_COMPLETED,
    LESSONS_COMPLETED,
    PERFECT_LESSONS,
    FSRS_REVIEWS,
    MISTAKES_FIXED,
    CASE_DRILLS_CORRECT,
    DUELS_WON,
    BEST_COMBO,
}

data class QuestTemplate(
    val id: String,
    val difficulty: QuestDifficulty,
    val metric: QuestMetric,
    val targets: List<Int>,
    val textRu: String,
)

data class QuestRewards(
    val easy: Int,
    val medium: Int,
    val hard: Int,
    val allThreeBonus: Int,
) {
    fun forDifficulty(difficulty: QuestDifficulty): Int =
        when (difficulty) {
            QuestDifficulty.EASY -> easy
            QuestDifficulty.MEDIUM -> medium
            QuestDifficulty.HARD -> hard
        }
}

data class DailyQuest(
    val localDate: String,
    val slot: Int,
    val templateId: String,
    val difficulty: QuestDifficulty,
    val metric: QuestMetric,
    val titleRu: String,
    val target: Int,
    val progress: Int,
    val rewardGintarai: Int,
    val claimed: Boolean,
) {
    val completed: Boolean get() = progress >= target
    val claimable: Boolean get() = completed && !claimed
}

data class QuestBoard(
    val localDate: String,
    val quests: List<DailyQuest>,
    val allThreeBonus: Int,
    val bonusClaimed: Boolean,
) {
    val allClaimed: Boolean get() = quests.isNotEmpty() && quests.all { it.claimed }
}

enum class AchievementMetric {
    STREAK_DAYS,
    CARDS_LEARNED,
    PERFECT_LESSONS,
    CASE_DRILLS_CORRECT,
    LEAGUE_FIRST_PLACES,
    HIGHEST_LEAGUE_TIER,
    DUELS_WON,
    STORIES_COMPLETED,
    FSRS_REVIEWS,
    LESSONS_BEFORE_9,
    LESSONS_AFTER_22,
    TOTAL_XP,
    MISTAKES_FIXED,
    SHADOWING_DONE,
}

data class AchievementDefinition(
    val id: String,
    val order: Int,
    val titleRu: String,
    val descriptionRu: String?,
    val metric: AchievementMetric,
    val tiers: List<Int>,
    val rewardGintarai: List<Int>,
    val icon: String?,
)

data class AchievementStatus(
    val definition: AchievementDefinition,
    val value: Long,
    /** 0 = locked, 1 = bronze, 2 = silver, 3 = gold. */
    val tierReached: Int,
    val unlockedAt: Instant?,
) {
    val nextTarget: Int? get() = definition.tiers.getOrNull(tierReached)
    val maxTier: Int get() = definition.tiers.size
    val isMaxed: Boolean get() = tierReached >= maxTier
}

/**
 * Picks up to [limit] achievements closest to their next tier (highest progress ratio, then smallest remaining
 * count, then definition order). Fills remaining slots with maxed achievements if fewer incomplete items exist.
 */
fun selectClosestAchievements(
    items: List<AchievementStatus>,
    limit: Int = 3,
): List<AchievementStatus> {
    if (limit <= 0 || items.isEmpty()) return emptyList()
    val incomplete =
        items
            .filter { !it.isMaxed && it.nextTarget != null }
            .sortedWith(
                compareByDescending<AchievementStatus> {
                    it.value.toDouble() / it.nextTarget!!.coerceAtLeast(1)
                }.thenBy {
                    (it.nextTarget!! - it.value).coerceAtLeast(0L)
                }.thenBy {
                    it.definition.order
                },
            )
    val maxed = items.filter { it.isMaxed }.sortedBy { it.definition.order }
    return (incomplete + maxed).take(limit)
}

enum class ShopItemKind {
    STREAK_FREEZE,
    XP_BOOST,
    HEART_REFILL,
    MASCOT_ACCESSORY,
}

data class ShopItem(
    val id: String,
    val kind: ShopItemKind,
    val price: Int,
    val titleRu: String,
    val descriptionRu: String?,
    val maxOwned: Int?,
    val multiplier: Double?,
    val durationMin: Int?,
    val slot: String?,
)

data class InventoryItem(
    val itemId: String,
    val count: Int,
    val activeUntil: Instant?,
    val equipped: Boolean,
)

data class ShopCatalogItem(
    val item: ShopItem,
    val ownedCount: Int,
    val activeUntil: Instant?,
    val equipped: Boolean,
) {
    val isOwned: Boolean get() = ownedCount > 0
}

sealed interface PurchaseResult {
    data class Success(val newBalance: Int, val itemId: String) : PurchaseResult

    data object NotEnoughGintarai : PurchaseResult

    data object AlreadyOwned : PurchaseResult

    data object MaxOwnedReached : PurchaseResult

    data object HeartsAlreadyFull : PurchaseResult

    data object ItemNotFound : PurchaseResult
}

data class ActivityDay(
    val localDate: String,
    val xp: Int,
    val lessons: Int,
    val reviews: Int,
    val frozen: Boolean,
)

data class DuelQuestion(
    val id: String,
    val promptLt: String,
    val optionsRu: List<String>,
    val correctIndex: Int,
)

data class DuelOutcome(
    val botProfileId: String,
    val botName: String,
    val botAvatar: String,
    val playerScore: Int,
    val botScore: Int,
    val playerLastCorrectMs: Long?,
    val botLastCorrectMs: Long?,
    val won: Boolean,
    val xpEarned: Int,
)

data class ProfileStats(
    val totalXp: Int,
    val todayXp: Int,
    val dailyGoalXp: Int,
    val streak: StreakState,
    val gintarai: Int,
    val freezes: Int,
    val activeBoosterUntil: Instant?,
    val challengeMode: Boolean,
    val hearts: Int,
    val maxHearts: Int,
    val nextHeartMinutes: Long?,
    val cardsLearned: Int,
    val duelsWon: Int,
    val storiesCompleted: Int,
    val lessonsCompleted: Int,
    val currentTier: LeagueTier?,
    val achievementsUnlocked: Int,
    val achievementsTotal: Int,
    val activityDays: List<ActivityDay>,
    val equippedAccessories: List<ShopItem>,
)
