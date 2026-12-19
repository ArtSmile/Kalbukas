package app.kalbukas.domain.engine.league

import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.ArchetypeConfig
import app.kalbukas.domain.model.BotArchetype
import app.kalbukas.domain.model.BotBehaviourConfig
import app.kalbukas.domain.model.BotProfile
import app.kalbukas.domain.model.LeagueDefinition
import app.kalbukas.domain.model.LeagueHistoryEntry
import app.kalbukas.domain.model.LeagueMemberState
import app.kalbukas.domain.model.LeagueOutcome
import app.kalbukas.domain.model.LeagueRules
import app.kalbukas.domain.model.LeagueZone
import java.time.Instant
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Deterministic hourly league and bot simulator (SPEC.md §5.4, ADR-5).
 *
 * Pure and stateless: identical `(weekId, groupSeed, botId, hourIndex, playerPaceSnapshot)` always yields identical
 * bot XP. Bot XP never decreases. Going backwards in time (`now < lastSimulatedAt`) safely skips simulation.
 */
object LeagueSimulationEngine {
    const val PLAYER_MEMBER_ID = "player"
    private const val MAX_HOUR_PROBABILITY = 0.95
    private const val RUBBER_BAND_PULL = 0.35
    private const val RUBBER_BAND_MIN_MULT = 0.60
    private const val RUBBER_BAND_MAX_MULT = 1.40
    private const val RUBBER_BAND_COUNT = 3
    private const val RUBBER_BAND_LOW = 0.85
    private const val RUBBER_BAND_HIGH = 1.15
    private const val RIVAL_LOW = 0.9
    private const val RIVAL_HIGH = 1.1
    private const val RIVAL_MIN_FACTOR = 0.5
    private const val RIVAL_MAX_FACTOR = 2.0
    private const val MAX_TIER = 6
    private const val MIN_TIER = 1

    /**
     * Generates a fresh 16-member group (player + 15 bots) for [weekId].
     * Bot names are drawn from [namePool] without duplicates using [groupSeed].
     */
    fun createGroup(
        weekId: String,
        groupSeed: Long,
        league: LeagueDefinition,
        namePool: List<BotProfile>,
        behaviour: BotBehaviourConfig,
        rules: LeagueRules,
        playerXp: Int = 0,
        playerPaceDailyXp: Double = 0.0,
        playerLastXpAt: Instant? = null,
    ): List<LeagueMemberState> {
        val rng = SplitMix64(groupSeed xor SplitMix64.seedOf(weekId))
        val targetBotCount = (rules.groupSize - 1).coerceAtLeast(1)
        val shuffledPool = rng.shuffled(namePool)

        val archetypes =
            buildList {
                behaviour.groupComposition.entries.sortedBy { it.key.name }.forEach { (archetype, count) ->
                    repeat(count) { add(archetype) }
                }
            }.take(targetBotCount).let { list ->
                if (list.size >= targetBotCount) {
                    list
                } else {
                    list + List(targetBotCount - list.size) { BotArchetype.STEADY }
                }
            }

        val minXp = league.botDailyXpMin.toDouble()
        val maxXp = league.botDailyXpMax.coerceAtLeast(league.botDailyXpMin).toDouble()

        val rawBots =
            archetypes.mapIndexed { index, archetype ->
                val profile = shuffledPool[index % shuffledPool.size]
                val config = behaviour.archetypes[archetype]
                val baseDaily =
                    if (config?.followPlayer == true && playerPaceDailyXp > 0.0) {
                        val factor = RIVAL_LOW + rng.nextDouble() * (RIVAL_HIGH - RIVAL_LOW)
                        (playerPaceDailyXp * factor).coerceIn(minXp * RIVAL_MIN_FACTOR, maxXp * RIVAL_MAX_FACTOR)
                    } else {
                        minXp + rng.nextDouble() * (maxXp - minXp)
                    }
                val clampedDaily =
                    config?.dailyXpClamp?.let { (lo, hi) ->
                        baseDaily.coerceIn(lo.toDouble(), hi.toDouble())
                    } ?: baseDaily
                LeagueMemberState(
                    weekId = weekId,
                    memberId = "bot.$index.${profile.id}",
                    isPlayer = false,
                    botProfileId = profile.id,
                    archetype = archetype,
                    xp = 0,
                    dailyTarget = clampedDaily.roundToInt().coerceAtLeast(10),
                    rubberBand = null,
                    lastXpAt = null,
                )
            }

        // Top 3 bots with the highest dailyTarget receive rubber-banding factors in [0.85, 1.15].
        val topIndices =
            rawBots.indices
                .sortedByDescending { rawBots[it].dailyTarget }
                .take(RUBBER_BAND_COUNT.coerceAtMost(rawBots.size))
                .toSet()

        val bots =
            rawBots.mapIndexed { idx, bot ->
                if (idx in topIndices) {
                    val rb = RUBBER_BAND_LOW + rng.nextDouble() * (RUBBER_BAND_HIGH - RUBBER_BAND_LOW)
                    bot.copy(rubberBand = rb)
                } else {
                    bot
                }
            }

        val player =
            LeagueMemberState(
                weekId = weekId,
                memberId = PLAYER_MEMBER_ID,
                isPlayer = true,
                botProfileId = null,
                archetype = null,
                xp = playerXp.coerceAtLeast(0),
                dailyTarget = 0,
                rubberBand = null,
                lastXpAt = playerLastXpAt,
            )

        return listOf(player) + bots
    }

    /**
     * Simulates bot XP hour by hour from [from] up to `min(to, weekEnd)`.
     *
     * Idempotent: calling again with the same `(from, to)` or when `to <= from` does not add duplicate XP.
     * Clock rollback protection: if `to < from`, returns [members] unchanged and preserves [from].
     */
    fun simulate(
        members: List<LeagueMemberState>,
        weekId: String,
        groupSeed: Long,
        weekStart: Instant,
        weekEnd: Instant,
        from: Instant?,
        to: Instant,
        zone: ZoneId,
        league: LeagueDefinition,
        behaviour: BotBehaviourConfig,
        playerPaceSnapshot: Double,
    ): SimulationResult {
        val cappedTo = if (to.isAfter(weekEnd)) weekEnd else to

        // Clock rolled back relative to the last simulation timestamp: skip safely.
        if (from != null && cappedTo.isBefore(from)) {
            return SimulationResult(members = members, simulatedTo = from, skippedRollback = true)
        }

        // First hour to simulate: start from weekStart if never simulated, otherwise the next hour boundary after `from`.
        val startHour =
            if (from == null || from.isBefore(weekStart)) {
                0
            } else {
                // Only simulate hours strictly after the last already-simulated hour index.
                val lastHour = WeekClock.hourIndexInWeek(from, weekStart)
                if (from == weekEnd) WeekClock.HOURS_IN_WEEK else lastHour + 1
            }

        val endHour =
            if (cappedTo.isBefore(weekStart)) {
                -1
            } else {
                WeekClock.hourIndexInWeek(cappedTo, weekStart)
            }

        if (endHour < startHour || startHour >= WeekClock.HOURS_IN_WEEK) {
            val nextTs = if (from == null || cappedTo.isAfter(from)) cappedTo else from
            return SimulationResult(members = members, simulatedTo = nextTs, skippedRollback = false)
        }

        val updated =
            members.map { member ->
                if (member.isPlayer) {
                    member
                } else {
                    simulateBot(
                        bot = member,
                        weekId = weekId,
                        groupSeed = groupSeed,
                        weekStart = weekStart,
                        startHour = startHour,
                        endHour = endHour,
                        zone = zone,
                        league = league,
                        behaviour = behaviour,
                        playerPace = playerPaceSnapshot,
                    )
                }
            }

        return SimulationResult(members = updated, simulatedTo = cappedTo, skippedRollback = false)
    }

    private fun simulateBot(
        bot: LeagueMemberState,
        weekId: String,
        groupSeed: Long,
        weekStart: Instant,
        startHour: Int,
        endHour: Int,
        zone: ZoneId,
        league: LeagueDefinition,
        behaviour: BotBehaviourConfig,
        playerPace: Double,
    ): LeagueMemberState {
        val archetype = bot.archetype ?: BotArchetype.STEADY
        val config = behaviour.archetypes[archetype] ?: return bot
        if (config.sessionXp.isEmpty() || config.hourWeights.size < WeekClock.HOURS_IN_DAY ||
            config.weekdayFactor.size < WeekClock.DAYS_IN_WEEK
        ) {
            return bot
        }

        val avgSessionXp = config.sessionXp.average()
        val sumHourWeights = config.hourWeights.sum().coerceAtLeast(0.01)
        val effectiveDailyTarget = effectiveDailyTarget(bot, config, league, playerPace)
        // Calibration factor k so expected daily XP across a normal day matches effectiveDailyTarget.
        val k = effectiveDailyTarget / (avgSessionXp * sumHourWeights)

        var xp = bot.xp
        var lastXpAt = bot.lastXpAt
        for (h in startHour..endHour) {
            val dow = (h / WeekClock.HOURS_IN_DAY).coerceIn(0, WeekClock.DAYS_IN_WEEK - 1)
            val hod = (h % WeekClock.HOURS_IN_DAY).coerceIn(0, WeekClock.HOURS_IN_DAY - 1)
            val probability =
                (config.hourWeights[hod] * config.weekdayFactor[dow] * k).coerceIn(
                    0.0,
                    MAX_HOUR_PROBABILITY,
                )
            val rng = SplitMix64(hourSeed(weekId, groupSeed, bot.memberId, h))
            if (rng.nextDouble() < probability) {
                val gain = config.sessionXp[rng.nextInt(config.sessionXp.size)]
                if (gain > 0) {
                    xp += gain
                    val ts = WeekClock.hourStart(weekStart, h, zone)
                    if (lastXpAt == null || ts.isAfter(lastXpAt)) lastXpAt = ts
                }
            }
        }
        return bot.copy(xp = xp, lastXpAt = lastXpAt)
    }

    /** Softly adjusts target for RIVAL or rubber-banded top bots, clamped to ±40% of original dailyTarget. */
    internal fun effectiveDailyTarget(
        bot: LeagueMemberState,
        config: ArchetypeConfig,
        league: LeagueDefinition,
        playerPace: Double,
    ): Double {
        val base = bot.dailyTarget.toDouble()
        if (playerPace <= 0.0) return base

        if (config.followPlayer) {
            val minTarget = league.botDailyXpMin * RIVAL_MIN_FACTOR
            val maxTarget = league.botDailyXpMax * RIVAL_MAX_FACTOR
            val pulled = base + RUBBER_BAND_PULL * (playerPace - base)
            return pulled.coerceIn(minTarget, maxTarget.coerceAtLeast(minTarget))
        }

        val rb = bot.rubberBand ?: return base
        val pulled = base + RUBBER_BAND_PULL * (playerPace * rb - base)
        return pulled.coerceIn(base * RUBBER_BAND_MIN_MULT, base * RUBBER_BAND_MAX_MULT)
    }

    /** Sorts members descending by XP, breaking ties by whoever reached that XP earlier. */
    fun rank(members: List<LeagueMemberState>): List<LeagueMemberState> =
        members.sortedWith(
            compareByDescending<LeagueMemberState> { it.xp }
                .thenBy { it.lastXpAt ?: Instant.MAX }
                .thenBy { if (it.isPlayer) 0 else 1 }
                .thenBy { it.memberId },
        )

    fun zoneForRank(
        rank: Int,
        total: Int,
        currentTier: Int,
        rules: LeagueRules,
    ): LeagueZone =
        when {
            rank <= rules.promoteTop && currentTier < MAX_TIER -> LeagueZone.PROMOTE
            rank > total - rules.demoteBottom && currentTier > MIN_TIER -> LeagueZone.DEMOTE
            else -> LeagueZone.STAY
        }

    /** Finalizes a completed week, computing outcome, next tier, rewards, and history entry. */
    fun finalizeWeek(
        weekId: String,
        currentTier: Int,
        members: List<LeagueMemberState>,
        rules: LeagueRules,
    ): WeekFinalization {
        val ranked = rank(members)
        val playerIndex = ranked.indexOfFirst { it.isPlayer }
        val playerRank = if (playerIndex >= 0) playerIndex + 1 else ranked.size
        val playerXp = if (playerIndex >= 0) ranked[playerIndex].xp else 0
        val total = ranked.size

        // A player with 0 XP for the week never promotes (SPEC.md §5.4).
        val outcome =
            when {
                playerXp > 0 && playerRank <= rules.promoteTop && currentTier < MAX_TIER -> LeagueOutcome.PROMOTED
                playerRank > total - rules.demoteBottom && currentTier > MIN_TIER -> LeagueOutcome.DEMOTED
                else -> LeagueOutcome.STAYED
            }
        val nextTier =
            when (outcome) {
                LeagueOutcome.PROMOTED -> (currentTier + 1).coerceAtMost(MAX_TIER)
                LeagueOutcome.DEMOTED -> (currentTier - 1).coerceAtLeast(MIN_TIER)
                LeagueOutcome.STAYED -> currentTier
            }

        var reward = 0
        if (playerXp > 0) {
            reward +=
                when (playerRank) {
                    1 -> rules.rewardPlace1
                    2 -> rules.rewardPlace2
                    3 -> rules.rewardPlace3
                    else -> 0
                }
            if (outcome == LeagueOutcome.PROMOTED) {
                reward += rules.rewardPromotion
            }
        }

        val entry =
            LeagueHistoryEntry(
                weekId = weekId,
                tier = currentTier,
                rank = playerRank,
                playerXp = playerXp,
                outcome = outcome,
            )
        return WeekFinalization(
            historyEntry = entry,
            nextTier = nextTier,
            rewardGintarai = reward,
            rankedMembers = ranked,
        )
    }

    private fun hourSeed(
        weekId: String,
        groupSeed: Long,
        botMemberId: String,
        hourIndex: Int,
    ): Long {
        var h = groupSeed
        h = h * 31L + weekId.hashCode().toLong()
        h = h * 31L + botMemberId.hashCode().toLong()
        h = h * 31L + hourIndex.toLong()
        return h
    }
}

data class SimulationResult(
    val members: List<LeagueMemberState>,
    val simulatedTo: Instant,
    val skippedRollback: Boolean,
)

data class WeekFinalization(
    val historyEntry: LeagueHistoryEntry,
    val nextTier: Int,
    val rewardGintarai: Int,
    val rankedMembers: List<LeagueMemberState>,
)
