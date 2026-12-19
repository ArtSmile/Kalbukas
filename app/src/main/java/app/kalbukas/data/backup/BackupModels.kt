package app.kalbukas.data.backup

import kotlinx.serialization.Serializable

/** Single-file JSON backup envelope matching SPEC.md §8 (user data only, never curriculum content). */
@Serializable
data class BackupPayload(
    val backupSchema: Int,
    val appVersion: String,
    val createdAt: String,
    val dbVersion: Int,
    val tables: BackupTables,
    val settings: BackupSettings,
    val streak: BackupStreak,
    val hearts: BackupHearts? = null,
)

@Serializable
data class BackupTables(
    val lessonProgress: List<LessonProgressDto> = emptyList(),
    val fsrsCards: List<FsrsCardDto> = emptyList(),
    val fsrsReviewLogs: List<FsrsReviewLogDto> = emptyList(),
    val mistakes: List<MistakeDto> = emptyList(),
    val xpEvents: List<XpEventDto> = emptyList(),
    val walletTxs: List<WalletTxDto> = emptyList(),
    val inventory: List<InventoryDto> = emptyList(),
    val leagueStates: List<LeagueStateDto> = emptyList(),
    val leagueMembers: List<LeagueMemberDto> = emptyList(),
    val leagueHistory: List<LeagueHistoryDto> = emptyList(),
    val dailyQuests: List<DailyQuestDto> = emptyList(),
    val achievementProgress: List<AchievementProgressDto> = emptyList(),
    val duelResults: List<DuelResultDto> = emptyList(),
    val activityDays: List<ActivityDayDto> = emptyList(),
    val storyProgress: List<StoryProgressDto> = emptyList(),
)

@Serializable
data class BackupSettings(
    val answerStrictness: String,
    val showStress: Boolean,
    val ttsSpeed: Float,
    val slowSpeed: Float,
    val autoplayAudio: Boolean,
    val challengeMode: Boolean,
    val dailyGoalXp: Int,
    val reminderMinuteOfDay: Int,
    val notificationsEnabled: Boolean,
    val themeMode: String,
    val colorTheme: String,
    val speakingEnabled: Boolean,
    val onboardingDone: Boolean,
    val autoCheckUpdates: Boolean = true,
)

@Serializable
data class BackupStreak(
    val current: Int,
    val longest: Int,
    val lastActiveDate: String? = null,
)

@Serializable
data class BackupHearts(
    val hearts: Int,
    val updatedAtMs: Long,
)

@Serializable data class LessonProgressDto(
    val lessonId: String,
    val status: String,
    val bestAccuracy: Float,
    val completions: Int,
    val lastCompletedAt: Long? = null,
)

@Serializable data class FsrsCardDto(
    val id: String,
    val vocabId: String? = null,
    val userLemma: String? = null,
    val contextLt: String,
    val contextRu: String,
    val highlight: String? = null,
    val state: String,
    val due: Long,
    val stability: Double,
    val difficulty: Double,
    val elapsedDays: Int,
    val scheduledDays: Int,
    val reps: Int,
    val lapses: Int,
    val step: Int,
    val lastReview: Long? = null,
    val createdAt: Long,
    val userRu: String? = null,
)

@Serializable data class FsrsReviewLogDto(
    val id: Long,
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

@Serializable data class MistakeDto(
    val id: Long,
    val exerciseId: String? = null,
    val drillId: String? = null,
    val grammarTag: String? = null,
    val vocabRefsJson: String,
    val userAnswer: String,
    val expected: String,
    val createdAt: Long,
    val fixedAt: Long? = null,
    val fixCount: Int,
)

@Serializable data class XpEventDto(
    val id: Long,
    val amount: Int,
    val source: String,
    val multiplier: Double,
    val at: Long,
    val localDate: String,
    val weekId: String,
)

@Serializable data class WalletTxDto(
    val id: Long,
    val delta: Int,
    val reason: String,
    val refId: String? = null,
    val at: Long,
)

@Serializable data class InventoryDto(
    val itemId: String,
    val count: Int,
    val activeUntil: Long? = null,
    val equipped: Boolean,
)

@Serializable data class LeagueStateDto(
    val id: Int,
    val currentTier: Int,
    val currentWeekId: String? = null,
    val lastSimulatedAt: Long? = null,
    val groupSeed: Long,
)

@Serializable data class LeagueMemberDto(
    val weekId: String,
    val memberId: String,
    val isPlayer: Boolean,
    val botProfileId: String? = null,
    val archetype: String? = null,
    val xp: Int,
    val dailyTarget: Int,
    val rubberBand: Double? = null,
    val lastXpAt: Long? = null,
)

@Serializable data class LeagueHistoryDto(
    val weekId: String,
    val tier: Int,
    val rank: Int,
    val playerXp: Int,
    val outcome: String,
)

@Serializable data class DailyQuestDto(
    val localDate: String,
    val slot: Int,
    val templateId: String,
    val target: Int,
    val progress: Int,
    val claimed: Boolean,
)

@Serializable data class AchievementProgressDto(
    val achievementId: String,
    val value: Long,
    val tierReached: Int,
    val unlockedAt: Long? = null,
)

@Serializable data class DuelResultDto(
    val id: Long,
    val botProfileId: String,
    val playerScore: Int,
    val botScore: Int,
    val won: Boolean,
    val at: Long,
)

@Serializable data class ActivityDayDto(
    val localDate: String,
    val xp: Int,
    val lessons: Int,
    val reviews: Int,
    val frozen: Boolean,
)

@Serializable data class StoryProgressDto(
    val storyId: String,
    val completions: Int,
    val bestCorrect: Int,
    val lastCompletedAt: Long,
)
