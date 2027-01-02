package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.content.dto.BotBehaviourDto
import app.kalbukas.data.content.dto.LeagueRulesDto
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.LeagueHistoryEntity
import app.kalbukas.data.db.entity.LeagueMemberEntity
import app.kalbukas.data.db.entity.LeagueStateEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.league.LeagueSimulationEngine
import app.kalbukas.domain.engine.league.WeekClock
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.ArchetypeConfig
import app.kalbukas.domain.model.BotArchetype
import app.kalbukas.domain.model.BotBehaviourConfig
import app.kalbukas.domain.model.BotProfile
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.LeagueDefinition
import app.kalbukas.domain.model.LeagueHistoryEntry
import app.kalbukas.domain.model.LeagueMemberState
import app.kalbukas.domain.model.LeagueOutcome
import app.kalbukas.domain.model.LeagueRules
import app.kalbukas.domain.model.LeagueSnapshot
import app.kalbukas.domain.model.LeagueStanding
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.repository.LeagueRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LeagueRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
        private val eventBus: DomainEventBus,
    ) : LeagueRepository {
        private val leagueDao = db.leagueDao()
        private val contentDao = db.contentDao()
        private val xpDao = db.xpDao()
        private val walletDao = db.walletDao()

        private val mutableSnapshot = MutableStateFlow<LeagueSnapshot?>(null)

        override fun observeSnapshot(): Flow<LeagueSnapshot?> = mutableSnapshot.asStateFlow()

        override suspend fun sync(now: Instant): LeagueSnapshot {
            val zone = clock.zone
            val leagues = loadLeagues()
            val rules = loadRules()
            val behaviour = loadBehaviour()
            val bots = contentDao.getAllBots().map { BotProfile(it.id, it.name, it.avatar) }
            val botsById = bots.associateBy { it.id }

            var finalizedEvent: DomainEvent.LeagueFinalized? = null
            var lastFinalized: LeagueHistoryEntry? = null
            var lastReward = 0

            val snapshot =
                db.withTransaction {
                    val currentWeekId = WeekClock.weekId(now, zone)
                    val currentWeekStart = WeekClock.weekStart(now, zone)
                    val currentWeekEnd = WeekClock.weekEnd(now, zone)

                    var state =
                        leagueDao.getState() ?: LeagueStateEntity(
                            id = 1,
                            currentTier = 1,
                            currentWeekId = null,
                            lastSimulatedAt = null,
                            groupSeed = SplitMix64.seedOf("kalbukas-league:$currentWeekId"),
                        )

                    // Finalize the previous week if it has ended (skipped inactive weeks keep the tier).
                    val prevWeekId = state.currentWeekId
                    if (prevWeekId != null && prevWeekId != currentWeekId) {
                        val prevMembers = leagueDao.getMembers(prevWeekId).map { it.toDomain() }
                        val prevLeagueDef = leagues.firstOrNull { it.tier == state.currentTier } ?: leagues.first()
                        val lastSim = state.lastSimulatedAt?.let(Instant::ofEpochMilli)
                        // If the clock moved backwards relative to lastSimulatedAt, skip finalizing.
                        if (lastSim == null || !now.isBefore(lastSim)) {
                            val prevWeekRef = lastSim ?: currentWeekStart.minusSeconds(3600L)
                            val prevStart = WeekClock.weekStart(prevWeekRef, zone)
                            val prevEnd = WeekClock.weekEnd(prevWeekRef, zone)
                            val prevPlayerXp = xpDao.getWeekXp(prevWeekId)
                            val prevPace = prevPlayerXp / 7.0
                            val completedMembers =
                                if (prevMembers.isNotEmpty()) {
                                    LeagueSimulationEngine
                                        .simulate(
                                            members = prevMembers,
                                            weekId = prevWeekId,
                                            groupSeed = state.groupSeed,
                                            weekStart = prevStart,
                                            weekEnd = prevEnd,
                                            from = lastSim,
                                            to = prevEnd,
                                            zone = zone,
                                            league = prevLeagueDef,
                                            behaviour = behaviour,
                                            playerPaceSnapshot = prevPace,
                                        ).members
                                        .map { m ->
                                            if (m.isPlayer) {
                                                val lastAt =
                                                    xpDao.getLastXpAtInWeek(prevWeekId)?.let(Instant::ofEpochMilli)
                                                m.copy(xp = prevPlayerXp, lastXpAt = lastAt)
                                            } else {
                                                m
                                            }
                                        }
                                } else {
                                    emptyList()
                                }

                            if (completedMembers.isNotEmpty()) {
                                leagueDao.upsertMembers(completedMembers.map { it.toEntity() })
                                val fin =
                                    LeagueSimulationEngine.finalizeWeek(
                                        weekId = prevWeekId,
                                        currentTier = state.currentTier,
                                        members = completedMembers,
                                        rules = rules,
                                    )
                                leagueDao.upsertHistory(fin.historyEntry.toEntity())
                                if (fin.rewardGintarai > 0 &&
                                    walletDao.countTx(REASON_LEAGUE_REWARD, prevWeekId) == 0
                                ) {
                                    walletDao.insertTx(
                                        WalletTxEntity(
                                            delta = fin.rewardGintarai,
                                            reason = REASON_LEAGUE_REWARD,
                                            refId = prevWeekId,
                                            at = now.toEpochMilli(),
                                        ),
                                    )
                                }
                                state = state.copy(currentTier = fin.nextTier)
                                lastFinalized = fin.historyEntry
                                lastReward = fin.rewardGintarai
                                finalizedEvent =
                                    DomainEvent.LeagueFinalized(
                                        tier = fin.nextTier,
                                        rank = fin.historyEntry.rank,
                                        outcome = fin.historyEntry.outcome,
                                        at = now,
                                    )
                            }
                            val seedKey = "kalbukas-league:$currentWeekId:${state.currentTier}"
                            state =
                                state.copy(
                                    currentWeekId = null,
                                    lastSimulatedAt = null,
                                    groupSeed = SplitMix64.seedOf(seedKey),
                                )
                        }
                    }

                    val tierDef = leagues.firstOrNull { it.tier == state.currentTier } ?: leagues.first()
                    val playerXp = xpDao.getWeekXp(currentWeekId)
                    val playerLastAt = xpDao.getLastXpAtInWeek(currentWeekId)?.let(Instant::ofEpochMilli)
                    val elapsedDays = WeekClock.elapsedDaysInWeek(now, currentWeekStart)
                    val playerPace = playerXp / elapsedDays

                    // Create a fresh 16-member group when entering a new week.
                    var members =
                        if (state.currentWeekId == currentWeekId) {
                            leagueDao.getMembers(currentWeekId).map { it.toDomain() }
                        } else {
                            emptyList()
                        }

                    if (members.isEmpty()) {
                        val newSeed = SplitMix64.seedOf("kalbukas-league:$currentWeekId:${state.currentTier}")
                        state = state.copy(currentWeekId = currentWeekId, lastSimulatedAt = null, groupSeed = newSeed)
                        members =
                            LeagueSimulationEngine.createGroup(
                                weekId = currentWeekId,
                                groupSeed = newSeed,
                                league = tierDef,
                                namePool = bots,
                                behaviour = behaviour,
                                rules = rules,
                                playerXp = playerXp,
                                playerPaceDailyXp = playerPace,
                                playerLastXpAt = playerLastAt,
                            )
                    } else {
                        members =
                            members.map { m ->
                                if (m.isPlayer) m.copy(xp = playerXp, lastXpAt = playerLastAt) else m
                            }
                    }

                    val sim =
                        LeagueSimulationEngine.simulate(
                            members = members,
                            weekId = currentWeekId,
                            groupSeed = state.groupSeed,
                            weekStart = currentWeekStart,
                            weekEnd = currentWeekEnd,
                            from = state.lastSimulatedAt?.let(Instant::ofEpochMilli),
                            to = now,
                            zone = zone,
                            league = tierDef,
                            behaviour = behaviour,
                            playerPaceSnapshot = playerPace,
                        )

                    leagueDao.upsertMembers(sim.members.map { it.toEntity() })
                    state = state.copy(lastSimulatedAt = sim.simulatedTo.toEpochMilli())
                    leagueDao.upsertState(state)

                    val ranked = LeagueSimulationEngine.rank(sim.members)
                    val standings =
                        ranked.mapIndexed { idx, m ->
                            val rank = idx + 1
                            val bot = m.botProfileId?.let(botsById::get)
                            LeagueStanding(
                                rank = rank,
                                memberId = m.memberId,
                                name = if (m.isPlayer) PLAYER_DISPLAY_NAME else bot?.name ?: m.memberId,
                                avatar = if (m.isPlayer) PLAYER_AVATAR else bot?.avatar ?: "bear",
                                isPlayer = m.isPlayer,
                                archetype = m.archetype,
                                xp = m.xp,
                                zone = LeagueSimulationEngine.zoneForRank(rank, ranked.size, tierDef.tier, rules),
                            )
                        }
                    val playerStanding = standings.firstOrNull { it.isPlayer }
                    val history = leagueDao.getHistory().map { it.toDomain() }

                    LeagueSnapshot(
                        currentTier = tierDef,
                        allTiers = leagues.map { LeagueTier(it.tier, it.id, it.name, it.nameRu) },
                        weekId = currentWeekId,
                        weekEnd = currentWeekEnd,
                        standings = standings,
                        playerRank = playerStanding?.rank ?: standings.size,
                        playerXp = playerStanding?.xp ?: 0,
                        promoteTop = rules.promoteTop,
                        demoteBottom = rules.demoteBottom,
                        history = history,
                        lastFinalized = lastFinalized,
                        lastRewardGintarai = lastReward,
                    )
                }

            mutableSnapshot.value = snapshot
            finalizedEvent?.let { eventBus.publish(it) }
            return snapshot
        }

        private suspend fun loadLeagues(): List<LeagueDefinition> {
            val rows = contentDao.getAllLeagues()
            if (rows.isEmpty()) {
                return listOf(LeagueDefinition(1, "GINTARO", "Gintaro lyga", "Янтарная", 20, 90))
            }
            return rows.map {
                LeagueDefinition(it.tier, it.id, it.name, it.nameRu, it.botDailyXpMin, it.botDailyXpMax)
            }
        }

        private suspend fun loadRules(): LeagueRules {
            val raw = contentDao.getConfig(ContentImporter.CONFIG_LEAGUE_RULES)?.json
            if (raw == null) return DEFAULT_RULES
            val dto: LeagueRulesDto = ContentJson.decodeFromString(raw)
            return LeagueRules(
                promoteTop = dto.promoteTop,
                demoteBottom = dto.demoteBottom,
                groupSize = dto.groupSize,
                rewardPlace1 = dto.rewards["place1"] ?: 50,
                rewardPlace2 = dto.rewards["place2"] ?: 30,
                rewardPlace3 = dto.rewards["place3"] ?: 20,
                rewardPromotion = dto.rewards["promotion"] ?: 10,
            )
        }

        private suspend fun loadBehaviour(): BotBehaviourConfig {
            val raw = contentDao.getConfig(ContentImporter.CONFIG_BOT_BEHAVIOUR)?.json
            if (raw == null) return BotBehaviourConfig(emptyMap(), emptyMap())
            val dto: BotBehaviourDto = ContentJson.decodeFromString(raw)
            return BotBehaviourConfig(
                archetypes =
                    dto.archetypes
                        .mapNotNull { (key, value) ->
                            val archetype =
                                BotArchetype.entries.firstOrNull { it.name == key }
                                    ?: return@mapNotNull null
                            val clamp =
                                value.dailyXpClamp?.takeIf { it.size == 2 }?.let { it[0] to it[1] }
                            archetype to
                                ArchetypeConfig(
                                    hourWeights = value.hourWeights,
                                    weekdayFactor = value.weekdayFactor,
                                    sessionXp = value.sessionXp,
                                    dailyXpClamp = clamp,
                                    followPlayer = value.followPlayer,
                                )
                        }.toMap(),
                groupComposition =
                    dto.groupComposition
                        .mapNotNull { (key, count) ->
                            val archetype =
                                BotArchetype.entries.firstOrNull { it.name == key }
                                    ?: return@mapNotNull null
                            archetype to count
                        }.toMap(),
            )
        }

        private fun LeagueMemberEntity.toDomain() =
            LeagueMemberState(
                weekId = weekId,
                memberId = memberId,
                isPlayer = isPlayer,
                botProfileId = botProfileId,
                archetype = archetype?.let(BotArchetype::fromCode),
                xp = xp,
                dailyTarget = dailyTarget,
                rubberBand = rubberBand,
                lastXpAt = lastXpAt?.let(Instant::ofEpochMilli),
            )

        private fun LeagueMemberState.toEntity() =
            LeagueMemberEntity(
                weekId = weekId,
                memberId = memberId,
                isPlayer = isPlayer,
                botProfileId = botProfileId,
                archetype = archetype?.name,
                xp = xp,
                dailyTarget = dailyTarget,
                rubberBand = rubberBand,
                lastXpAt = lastXpAt?.toEpochMilli(),
            )

        private fun LeagueHistoryEntity.toDomain() =
            LeagueHistoryEntry(
                weekId = weekId,
                tier = tier,
                rank = rank,
                playerXp = playerXp,
                outcome = LeagueOutcome.entries.firstOrNull { it.name == outcome } ?: LeagueOutcome.STAYED,
            )

        private fun LeagueHistoryEntry.toEntity() =
            LeagueHistoryEntity(
                weekId = weekId,
                tier = tier,
                rank = rank,
                playerXp = playerXp,
                outcome = outcome.name,
            )

        private companion object {
            const val PLAYER_DISPLAY_NAME = "Ты"
            const val PLAYER_AVATAR = "kalbukas"
            const val REASON_LEAGUE_REWARD = "LEAGUE"
            val DEFAULT_RULES = LeagueRules(5, 3, 16, 50, 30, 20, 10)
        }
    }
