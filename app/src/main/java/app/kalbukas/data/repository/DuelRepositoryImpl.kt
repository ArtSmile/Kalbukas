package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.DuelResultEntity
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.BotArchetype
import app.kalbukas.domain.model.BotProfile
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.DuelOutcome
import app.kalbukas.domain.model.DuelQuestion
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.repository.DuelRepository
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DuelRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val clock: Clock,
        private val eventBus: DomainEventBus,
    ) : DuelRepository {
        private val contentDao = db.contentDao()
        private val leagueDao = db.leagueDao()
        private val fsrsDao = db.fsrsDao()
        private val gamificationDao = db.gamificationDao()
        private val ledger = XpLedger(db)

        override suspend fun pickOpponent(preferredBotId: String?): Pair<BotProfile, Pair<Int, BotArchetype>> {
            val state = leagueDao.getState()
            val tier = state?.currentTier ?: 1
            val bots = contentDao.getAllBots().map { BotProfile(it.id, it.name, it.avatar) }
            val fallbackBot = bots.firstOrNull() ?: BotProfile("b.jonas", "Jonas", "bear")

            val weekId = state?.currentWeekId
            val members = if (weekId != null) leagueDao.getMembers(weekId) else emptyList()
            val botMember =
                when {
                    preferredBotId != null -> {
                        members.firstOrNull { !it.isPlayer && it.botProfileId == preferredBotId }
                    }

                    else -> {
                        members.firstOrNull { !it.isPlayer && it.archetype == BotArchetype.RIVAL.name }
                            ?: members.firstOrNull { !it.isPlayer }
                    }
                }

            val profile =
                (preferredBotId ?: botMember?.botProfileId)
                    ?.let { id -> bots.firstOrNull { it.id == id } }
                    ?: fallbackBot
            val archetype = BotArchetype.fromCode(botMember?.archetype)
            return profile to (tier to archetype)
        }

        override suspend fun generateQuestions(
            seed: Long,
            count: Int,
        ): List<DuelQuestion> {
            val rng = SplitMix64(seed)
            val allVocab = contentDao.getCourseVocab()
            if (allVocab.isEmpty()) return emptyList()

            // Prefer learned words from FSRS; top up with general curriculum vocab so the duel always has variety.
            val seenIds = fsrsDao.getSeenCards().mapNotNull { it.vocabId }.toSet()
            val seenVocab = allVocab.filter { it.id in seenIds }
            val sourcePool =
                if (seenVocab.size >= MIN_LEARNED_POOL) {
                    rng.shuffled(seenVocab)
                } else {
                    rng.shuffled(seenVocab) + rng.shuffled(allVocab.filter { it.id !in seenIds })
                }

            val allTranslations = allVocab.map { it.ru }.distinct()
            return sourcePool.take(count).mapIndexed { index, vocab ->
                val distractors =
                    rng.shuffled(allTranslations.filter { it != vocab.ru }).take(OPTIONS_COUNT - 1)
                val options = rng.shuffled(listOf(vocab.ru) + distractors)
                val correctIndex = options.indexOf(vocab.ru).coerceAtLeast(0)
                DuelQuestion(
                    id = "duel.$index.${vocab.id}",
                    promptLt = vocab.lt,
                    optionsRu = options,
                    correctIndex = correctIndex,
                )
            }
        }

        override suspend fun recordResult(
            outcome: DuelOutcome,
            at: Instant,
        ) {
            db.withTransaction {
                gamificationDao.insertDuel(
                    DuelResultEntity(
                        botProfileId = outcome.botProfileId,
                        playerScore = outcome.playerScore,
                        botScore = outcome.botScore,
                        won = outcome.won,
                        at = at.toEpochMilli(),
                    ),
                )
                ledger.add(XpSource.DUEL, outcome.xpEarned, 1.0, at, clock.zone)
            }
            eventBus.publish(DomainEvent.XpGained(outcome.xpEarned, XpSource.DUEL, at))
            eventBus.publish(DomainEvent.DuelFinished(outcome.botProfileId, outcome.won, at))
        }

        private companion object {
            const val MIN_LEARNED_POOL = 12
            const val OPTIONS_COUNT = 4
        }
    }
