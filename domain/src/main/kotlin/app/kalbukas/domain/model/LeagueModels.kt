package app.kalbukas.domain.model

import java.time.Instant

enum class BotArchetype {
    SPRINTER,
    STEADY,
    NIGHT_OWL,
    WEEKEND_WARRIOR,
    RIVAL,
    ;

    companion object {
        fun fromCode(code: String?): BotArchetype =
            entries.firstOrNull { it.name == code } ?: STEADY
    }
}

data class BotProfile(
    val id: String,
    val name: String,
    val avatar: String,
)

data class ArchetypeConfig(
    val hourWeights: List<Double>,
    val weekdayFactor: List<Double>,
    val sessionXp: List<Int>,
    val dailyXpClamp: Pair<Int, Int>? = null,
    val followPlayer: Boolean = false,
)

data class BotBehaviourConfig(
    val archetypes: Map<BotArchetype, ArchetypeConfig>,
    val groupComposition: Map<BotArchetype, Int>,
)

data class LeagueRules(
    val promoteTop: Int,
    val demoteBottom: Int,
    val groupSize: Int,
    val rewardPlace1: Int,
    val rewardPlace2: Int,
    val rewardPlace3: Int,
    val rewardPromotion: Int,
)

data class LeagueDefinition(
    val tier: Int,
    val id: String,
    val name: String,
    val nameRu: String,
    val botDailyXpMin: Int,
    val botDailyXpMax: Int,
)

enum class LeagueOutcome { PROMOTED, STAYED, DEMOTED }

data class LeagueMemberState(
    val weekId: String,
    val memberId: String,
    val isPlayer: Boolean,
    val botProfileId: String?,
    val archetype: BotArchetype?,
    val xp: Int,
    val dailyTarget: Int,
    val rubberBand: Double?,
    val lastXpAt: Instant?,
)

data class LeagueState(
    val currentTier: Int = 1,
    val currentWeekId: String? = null,
    val lastSimulatedAt: Instant? = null,
    val groupSeed: Long = 0L,
)

data class LeagueHistoryEntry(
    val weekId: String,
    val tier: Int,
    val rank: Int,
    val playerXp: Int,
    val outcome: LeagueOutcome,
)

data class LeagueStanding(
    val rank: Int,
    val memberId: String,
    val name: String,
    val avatar: String,
    val isPlayer: Boolean,
    val archetype: BotArchetype?,
    val xp: Int,
    val zone: LeagueZone,
)

enum class LeagueZone { PROMOTE, STAY, DEMOTE }

data class LeagueSnapshot(
    val currentTier: LeagueDefinition,
    val allTiers: List<LeagueTier>,
    val weekId: String,
    val weekEnd: Instant,
    val standings: List<LeagueStanding>,
    val playerRank: Int,
    val playerXp: Int,
    val promoteTop: Int,
    val demoteBottom: Int,
    val history: List<LeagueHistoryEntry>,
    val lastFinalized: LeagueHistoryEntry? = null,
    val lastRewardGintarai: Int = 0,
)
