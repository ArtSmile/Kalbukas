package app.kalbukas.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/*
 * User tables (SPEC.md §4). Content import never touches them; they reference content by stable string ids.
 * Timestamps are epoch milliseconds, local dates are ISO strings (yyyy-MM-dd), week ids are ISO weeks (2026-W51).
 */

@Entity(tableName = "lesson_progress")
data class LessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val status: String,
    val bestAccuracy: Float,
    val completions: Int,
    val lastCompletedAt: Long?,
)

@Entity(
    tableName = "fsrs_card",
    indices = [
        Index("due"),
        Index("vocabId"),
        Index(value = ["state", "due"]),
        Index(value = ["state", "createdAt"]),
    ],
)
data class FsrsCardEntity(
    @PrimaryKey val id: String,
    val vocabId: String?,
    val userLemma: String?,
    val contextLt: String,
    val contextRu: String,
    val highlight: String?,
    val state: String,
    val due: Long,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Int,
    val scheduledDays: Int,
    val reps: Int,
    val lapses: Int,
    val step: Int,
    val lastReview: Long?,
    val createdAt: Long,
    /** Translation of [userLemma] for cards added from a story word without a vocabulary entry (v2). */
    val userRu: String? = null,
)

@Entity(
    tableName = "fsrs_review_log",
    indices = [Index("cardId"), Index(value = ["state", "reviewedAt"])],
)
data class FsrsReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cardId: String,
    val rating: Int,
    val state: String,
    val due: Long,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Int,
    val reviewedAt: Long,
    val durationMs: Long,
)

@Entity(tableName = "mistake", indices = [Index("fixedAt"), Index("grammarTag")])
data class MistakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val exerciseId: String?,
    val drillId: String?,
    val grammarTag: String?,
    val vocabRefsJson: String,
    val userAnswer: String,
    val expected: String,
    val createdAt: Long,
    val fixedAt: Long?,
    val fixCount: Int,
)

@Entity(tableName = "xp_event", indices = [Index("localDate"), Index("weekId")])
data class XpEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Int,
    val source: String,
    val multiplier: Double,
    val at: Long,
    val localDate: String,
    val weekId: String,
)

@Entity(tableName = "wallet_tx", indices = [Index(value = ["reason", "refId"])])
data class WalletTxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val delta: Int,
    val reason: String,
    val refId: String?,
    val at: Long,
)

@Entity(tableName = "inventory")
data class InventoryEntity(
    @PrimaryKey val itemId: String,
    val count: Int,
    val activeUntil: Long?,
    val equipped: Boolean,
)

/** Single row (id = 1). */
@Entity(tableName = "league_state")
data class LeagueStateEntity(
    @PrimaryKey val id: Int = 1,
    val currentTier: Int,
    val currentWeekId: String?,
    val lastSimulatedAt: Long?,
    val groupSeed: Long,
)

@Entity(tableName = "league_member", primaryKeys = ["weekId", "memberId"])
data class LeagueMemberEntity(
    val weekId: String,
    val memberId: String,
    val isPlayer: Boolean,
    val botProfileId: String?,
    val archetype: String?,
    val xp: Int,
    val dailyTarget: Int,
    val rubberBand: Double?,
    val lastXpAt: Long?,
)

@Entity(tableName = "league_history")
data class LeagueHistoryEntity(
    @PrimaryKey val weekId: String,
    val tier: Int,
    val rank: Int,
    val playerXp: Int,
    val outcome: String,
)

@Entity(tableName = "daily_quest", primaryKeys = ["localDate", "slot"])
data class DailyQuestEntity(
    val localDate: String,
    val slot: Int,
    val templateId: String,
    val target: Int,
    val progress: Int,
    val claimed: Boolean,
)

@Entity(tableName = "achievement_progress")
data class AchievementProgressEntity(
    @PrimaryKey val achievementId: String,
    val value: Long,
    val tierReached: Int,
    val unlockedAt: Long?,
)

@Entity(tableName = "duel_result")
data class DuelResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val botProfileId: String,
    val playerScore: Int,
    val botScore: Int,
    val won: Boolean,
    val at: Long,
)

@Entity(tableName = "activity_day")
data class ActivityDayEntity(
    @PrimaryKey val localDate: String,
    val xp: Int,
    val lessons: Int,
    val reviews: Int,
    val frozen: Boolean,
)

/** Stories read to the end (v2). */
@Entity(tableName = "story_progress")
data class StoryProgressEntity(
    @PrimaryKey val storyId: String,
    val completions: Int,
    val bestCorrect: Int,
    val lastCompletedAt: Long,
)
