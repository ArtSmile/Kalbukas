package app.kalbukas.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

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
    val isAllDone: Boolean
        get() = quests.isNotEmpty() && quests.all { it.completed && it.claimed } && (quests.size < 3 || bonusClaimed)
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
            .mapNotNull { status ->
                if (status.isMaxed) null else status.nextTarget?.let { target -> status to target }
            }.sortedWith(
                compareByDescending<Pair<AchievementStatus, Int>> { (status, target) ->
                    status.value.toDouble() / target.coerceAtLeast(1)
                }.thenBy { (status, target) ->
                    (target - status.value).coerceAtLeast(0L)
                }.thenBy { (status, _) ->
                    status.definition.order
                },
            ).map { (status, _) -> status }
    val maxed = items.filter { it.isMaxed }.sortedBy { it.definition.order }
    return (incomplete + maxed).take(limit)
}

enum class ShopItemKind {
    STREAK_FREEZE,
    XP_BOOST,
    HEART_REFILL,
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

data class DailySummary(
    val todayXp: Int,
    val dailyGoalXp: Int,
    val streakDays: Int,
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
    val totalLessons: Int = 0,
    val currentTier: LeagueTier?,
    val achievementsUnlocked: Int,
    val achievementsTotal: Int,
    val activityDays: List<ActivityDay>,
    val todayDate: String = "",
)

data class MonthCalendarCell(
    val localDate: String,
    val dayOfMonth: Int,
    val xp: Int,
    val frozen: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
)

enum class WeekDayStatus { DONE, TODAY_DONE, FROZEN, MISSED, UPCOMING }

data class StreakWeekDay(
    val localDate: String,
    /** ISO-8601 day of week: 1 = Monday .. 7 = Sunday. */
    val dayOfWeek: Int,
    val status: WeekDayStatus,
)

data class StreakCelebration(
    val streakDays: Int,
    val longestStreak: Int,
    val weekDays: List<StreakWeekDay>,
    val hoursLeftToday: Int,
    val isNewRecord: Boolean,
)

/** Builds Monday-first calendar rows (7 cells per row) for [today]'s month with `null` padding outside the month. */
fun buildMonthCalendarWeeks(
    today: LocalDate,
    activityDays: List<ActivityDay>,
): List<List<MonthCalendarCell?>> {
    val firstDay = today.withDayOfMonth(1)
    val daysByDate = activityDays.associateBy { it.localDate }
    val leadingNulls = firstDay.dayOfWeek.value - 1
    val cells = mutableListOf<MonthCalendarCell?>()
    repeat(leadingNulls) { cells += null }
    for (dayOfMonth in 1..today.lengthOfMonth()) {
        val date = firstDay.withDayOfMonth(dayOfMonth)
        val dateStr = date.toString()
        val activity = daysByDate[dateStr]
        cells +=
            MonthCalendarCell(
                localDate = dateStr,
                dayOfMonth = dayOfMonth,
                xp = activity?.xp ?: 0,
                frozen = activity?.frozen ?: false,
                isToday = date == today,
                isFuture = date.isAfter(today),
            )
    }
    val remainder = cells.size % 7
    if (remainder != 0) {
        repeat(7 - remainder) { cells += null }
    }
    return cells.chunked(7)
}

/** Builds the 7 Monday..Sunday day badges for the streak celebration splash screen. */
fun buildStreakWeekDays(
    today: LocalDate,
    days: List<ActivityDay>,
): List<StreakWeekDay> {
    val weekStart = today.with(DayOfWeek.MONDAY)
    val byDate = days.associateBy { it.localDate }
    return (0..6).map { offset ->
        val date = weekStart.plusDays(offset.toLong())
        val dateStr = date.toString()
        val day = byDate[dateStr]
        val status =
            when {
                date == today -> WeekDayStatus.TODAY_DONE
                date.isAfter(today) -> WeekDayStatus.UPCOMING
                (day?.xp ?: 0) > 0 -> WeekDayStatus.DONE
                day?.frozen == true -> WeekDayStatus.FROZEN
                else -> WeekDayStatus.MISSED
            }
        StreakWeekDay(localDate = dateStr, dayOfWeek = date.dayOfWeek.value, status = status)
    }
}

/** Progressive streak challenge ladder (7 → 14 → 30 → 50 → 100 days). */
data class StreakChallengeProgress(
    val currentDays: Int,
    val firstMilestone: Int,
    val secondMilestone: Int,
    val firstSegmentProgress: Float,
    val secondSegmentProgress: Float,
    val activeTarget: Int,
    val allCompleted: Boolean,
)

private val STREAK_MILESTONES = listOf(7, 14, 30, 50, 100)

fun computeStreakChallenge(currentStreak: Int): StreakChallengeProgress {
    val days = currentStreak.coerceAtLeast(0)
    // Pick the pair (firstMilestone, secondMilestone) & floor so the active bar is always visible:
    // 0..13 -> (0, 7, 14); 14..29 -> (7, 14, 30); 30..49 -> (14, 30, 50); 50+ -> (30, 50, 100).
    val pairIndex =
        when {
            days < STREAK_MILESTONES[1] -> 0
            days < STREAK_MILESTONES[2] -> 1
            days < STREAK_MILESTONES[3] -> 2
            else -> 3
        }
    val segmentStart = if (pairIndex == 0) 0 else STREAK_MILESTONES[pairIndex - 1]
    val first = STREAK_MILESTONES[pairIndex]
    val second = STREAK_MILESTONES[pairIndex + 1]
    val firstProgress = ((days - segmentStart).toFloat() / (first - segmentStart)).coerceIn(0f, 1f)
    val secondProgress = ((days - first).toFloat() / (second - first)).coerceIn(0f, 1f)
    val activeTarget = if (days < first) first else second
    return StreakChallengeProgress(
        currentDays = days,
        firstMilestone = first,
        secondMilestone = second,
        firstSegmentProgress = firstProgress,
        secondSegmentProgress = secondProgress,
        activeTarget = activeTarget,
        allCompleted = days >= second,
    )
}
