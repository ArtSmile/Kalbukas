package app.kalbukas.domain.engine.league

import app.kalbukas.domain.model.ArchetypeConfig
import app.kalbukas.domain.model.BotArchetype
import app.kalbukas.domain.model.BotBehaviourConfig
import app.kalbukas.domain.model.BotProfile
import app.kalbukas.domain.model.LeagueDefinition
import app.kalbukas.domain.model.LeagueMemberState
import app.kalbukas.domain.model.LeagueOutcome
import app.kalbukas.domain.model.LeagueRules
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneOffset

class LeagueSimulationEngineTest {
    private val zone = ZoneOffset.UTC
    private val league = LeagueDefinition(tier = 1, id = "GINTARO", name = "Gintaro lyga", nameRu = "Янтарная", 20, 90)
    private val rules = LeagueRules(promoteTop = 5, demoteBottom = 3, groupSize = 16, 50, 30, 20, 10)
    private val namePool = (1..20).map { BotProfile("b.$it", "Bot $it", "bear") }
    private val uniformWeights = List(24) { 0.5 }
    private val behaviour =
        BotBehaviourConfig(
            archetypes =
                mapOf(
                    BotArchetype.SPRINTER to
                        ArchetypeConfig(
                            hourWeights = List(24) { if (it in 7..10) 1.0 else 0.1 },
                            weekdayFactor = listOf(1.8, 1.5, 1.1, 0.8, 0.6, 0.5, 0.4),
                            sessionXp = listOf(10, 15, 20),
                        ),
                    BotArchetype.STEADY to
                        ArchetypeConfig(
                            hourWeights = uniformWeights,
                            weekdayFactor = List(7) { 1.0 },
                            sessionXp = listOf(10, 15),
                            dailyXpClamp = 40 to 80,
                        ),
                    BotArchetype.NIGHT_OWL to
                        ArchetypeConfig(
                            hourWeights = List(24) { if (it in 20..23) 1.0 else 0.05 },
                            weekdayFactor = listOf(1.0, 1.0, 1.0, 1.0, 1.1, 1.2, 1.0),
                            sessionXp = listOf(10, 15, 20),
                        ),
                    BotArchetype.WEEKEND_WARRIOR to
                        ArchetypeConfig(
                            hourWeights = uniformWeights,
                            weekdayFactor = listOf(0.4, 0.4, 0.5, 0.6, 1.4, 2.2, 2.0),
                            sessionXp = listOf(15, 20, 25),
                        ),
                    BotArchetype.RIVAL to
                        ArchetypeConfig(
                            hourWeights = uniformWeights,
                            weekdayFactor = List(7) { 1.0 },
                            sessionXp = listOf(10, 15, 20),
                            followPlayer = true,
                        ),
                ),
            groupComposition =
                mapOf(
                    BotArchetype.SPRINTER to 3,
                    BotArchetype.STEADY to 5,
                    BotArchetype.NIGHT_OWL to 3,
                    BotArchetype.WEEKEND_WARRIOR to 3,
                    BotArchetype.RIVAL to 1,
                ),
        )

    private val weekStart = Instant.parse("2026-12-14T00:00:00Z") // Monday
    private val weekEnd = WeekClock.weekEnd(weekStart, zone)
    private val weekId = WeekClock.weekId(weekStart, zone)

    @Test
    fun `createGroup produces 16 members with unique bot names and composition`() {
        val group = LeagueSimulationEngine.createGroup(weekId, 1234L, league, namePool, behaviour, rules)
        assertThat(group).hasSize(16)
        assertThat(group.count { it.isPlayer }).isEqualTo(1)
        val bots = group.filter { !it.isPlayer }
        assertThat(bots.map { it.botProfileId }.toSet()).hasSize(15)
        assertThat(bots.count { it.archetype == BotArchetype.SPRINTER }).isEqualTo(3)
        assertThat(bots.count { it.archetype == BotArchetype.STEADY }).isEqualTo(5)
        assertThat(bots.count { it.archetype == BotArchetype.NIGHT_OWL }).isEqualTo(3)
        assertThat(bots.count { it.archetype == BotArchetype.WEEKEND_WARRIOR }).isEqualTo(3)
        assertThat(bots.count { it.archetype == BotArchetype.RIVAL }).isEqualTo(1)
        assertThat(bots.count { it.rubberBand != null }).isEqualTo(3)
    }

    @Test
    fun `simulation is strictly deterministic for identical inputs`() {
        val groupA = LeagueSimulationEngine.createGroup(weekId, 777L, league, namePool, behaviour, rules)
        val groupB = LeagueSimulationEngine.createGroup(weekId, 777L, league, namePool, behaviour, rules)
        val target = weekStart.plusSeconds(72 * 3600L)

        val simA =
            LeagueSimulationEngine.simulate(
                groupA,
                weekId,
                777L,
                weekStart,
                weekEnd,
                null,
                target,
                zone,
                league,
                behaviour,
                40.0,
            )
        val simB =
            LeagueSimulationEngine.simulate(
                groupB,
                weekId,
                777L,
                weekStart,
                weekEnd,
                null,
                target,
                zone,
                league,
                behaviour,
                40.0,
            )

        assertThat(simA.members).isEqualTo(simB.members)
        assertThat(simA.members.filter { !it.isPlayer }.sumOf { it.xp }).isGreaterThan(0)
    }

    @Test
    fun `simulation is idempotent and bot xp never decreases`() {
        val group = LeagueSimulationEngine.createGroup(weekId, 999L, league, namePool, behaviour, rules)
        val t1 = weekStart.plusSeconds(30 * 3600L)
        val first =
            LeagueSimulationEngine.simulate(
                group,
                weekId,
                999L,
                weekStart,
                weekEnd,
                null,
                t1,
                zone,
                league,
                behaviour,
                50.0,
            )
        val repeated =
            LeagueSimulationEngine.simulate(
                first.members,
                weekId,
                999L,
                weekStart,
                weekEnd,
                first.simulatedTo,
                t1,
                zone,
                league,
                behaviour,
                50.0,
            )
        assertThat(repeated.members).isEqualTo(first.members)

        val t2 = weekStart.plusSeconds(100 * 3600L)
        val later =
            LeagueSimulationEngine.simulate(
                first.members,
                weekId,
                999L,
                weekStart,
                weekEnd,
                first.simulatedTo,
                t2,
                zone,
                league,
                behaviour,
                50.0,
            )
        first.members.zip(later.members).forEach { (before, after) ->
            assertThat(after.xp).isAtLeast(before.xp)
        }
    }

    @Test
    fun `clock rollback skips simulation without modifying xp or lastSimulatedAt`() {
        val group = LeagueSimulationEngine.createGroup(weekId, 55L, league, namePool, behaviour, rules)
        val tFuture = weekStart.plusSeconds(80 * 3600L)
        val simulated =
            LeagueSimulationEngine.simulate(
                group,
                weekId,
                55L,
                weekStart,
                weekEnd,
                null,
                tFuture,
                zone,
                league,
                behaviour,
                30.0,
            )
        val tPast = weekStart.plusSeconds(20 * 3600L)
        val rolledBack =
            LeagueSimulationEngine.simulate(
                simulated.members,
                weekId,
                55L,
                weekStart,
                weekEnd,
                simulated.simulatedTo,
                tPast,
                zone,
                league,
                behaviour,
                30.0,
            )
        assertThat(rolledBack.skippedRollback).isTrue()
        assertThat(rolledBack.members).isEqualTo(simulated.members)
        assertThat(rolledBack.simulatedTo).isEqualTo(simulated.simulatedTo)
    }

    @Test
    fun `rubber banding stays clamped within 40 percent of original daily target`() {
        val bot = LeagueMemberState(weekId, "bot.0", false, "b.1", BotArchetype.STEADY, 0, 100, 1.0, null)
        val config = behaviour.archetypes.getValue(BotArchetype.STEADY)
        val high = LeagueSimulationEngine.effectiveDailyTarget(bot, config, league, playerPace = 10_000.0)
        val low = LeagueSimulationEngine.effectiveDailyTarget(bot, config, league, playerPace = 1.0)
        assertThat(high).isWithin(0.01).of(140.0)
        assertThat(low).isWithin(0.01).of(65.35)
        assertThat(low).isIn(
            com.google.common.collect.Range
                .closed(60.0, 140.0),
        )
    }

    @Test
    fun `finalizeWeek handles promotion, demotion, zero-xp player, ceiling, floor, and tie-breaks`() {
        fun members(playerXp: Int, playerAt: Instant?, botXps: List<Int>): List<LeagueMemberState> {
            val player = LeagueMemberState(weekId, "player", true, null, null, playerXp, 0, null, playerAt)
            val bots =
                botXps.mapIndexed { i, xp ->
                    LeagueMemberState(
                        weekId,
                        "bot.$i",
                        false,
                        "b.$i",
                        BotArchetype.STEADY,
                        xp,
                        50,
                        null,
                        weekStart.plusSeconds(3600L * (i + 1)),
                    )
                }
            return listOf(player) + bots
        }

        // 1st place in tier 1 promotes with 50 + 10 = 60 Gintarai.
        val win = LeagueSimulationEngine.finalizeWeek(weekId, 1, members(900, weekStart, List(15) { it * 10 }), rules)
        assertThat(win.historyEntry.outcome).isEqualTo(LeagueOutcome.PROMOTED)
        assertThat(win.nextTier).isEqualTo(2)
        assertThat(win.rewardGintarai).isEqualTo(60)

        // 0 XP player never promotes even if everyone has 0 XP.
        val inactive = LeagueSimulationEngine.finalizeWeek(weekId, 1, members(0, null, List(15) { 0 }), rules)
        assertThat(inactive.historyEntry.outcome).isEqualTo(LeagueOutcome.STAYED)
        assertThat(inactive.nextTier).isEqualTo(1)
        assertThat(inactive.rewardGintarai).isEqualTo(0)

        // Tier 6 ceiling never promotes above 6.
        val topTier = LeagueSimulationEngine.finalizeWeek(weekId, 6, members(999, weekStart, List(15) { 10 }), rules)
        assertThat(topTier.historyEntry.outcome).isEqualTo(LeagueOutcome.STAYED)
        assertThat(topTier.nextTier).isEqualTo(6)
        assertThat(topTier.rewardGintarai).isEqualTo(50)

        // Tier 1 floor never demotes below 1.
        val bottomTier1 = LeagueSimulationEngine.finalizeWeek(weekId, 1, members(0, null, List(15) { 100 }), rules)
        assertThat(bottomTier1.historyEntry.outcome).isEqualTo(LeagueOutcome.STAYED)
        assertThat(bottomTier1.nextTier).isEqualTo(1)

        // Tier 3 bottom 3 demotes to tier 2.
        val demote = LeagueSimulationEngine.finalizeWeek(weekId, 3, members(5, weekStart, List(15) { 100 }), rules)
        assertThat(demote.historyEntry.outcome).isEqualTo(LeagueOutcome.DEMOTED)
        assertThat(demote.nextTier).isEqualTo(2)

        // Tie-break: earlier timestamp ranks higher.
        val earlier = members(100, weekStart.plusSeconds(10), List(15) { 100 })
        val ranked = LeagueSimulationEngine.rank(earlier)
        assertThat(ranked.first().isPlayer).isTrue()
    }
}
