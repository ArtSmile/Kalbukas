package app.kalbukas.data.repository

import androidx.room.withTransaction
import app.kalbukas.data.content.ContentImporter
import app.kalbukas.data.content.ContentJson
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.AchievementDefEntity
import app.kalbukas.data.db.entity.AchievementProgressEntity
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.DailyQuestEntity
import app.kalbukas.data.db.entity.InventoryEntity
import app.kalbukas.data.db.entity.QuestTemplateEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.domain.engine.gamification.AchievementEngine
import app.kalbukas.domain.engine.gamification.DomainEventBus
import app.kalbukas.domain.engine.gamification.QuestEngine
import app.kalbukas.domain.engine.gamification.StreakEngine
import app.kalbukas.domain.engine.lesson.HeartsPolicy
import app.kalbukas.domain.model.AchievementDefinition
import app.kalbukas.domain.model.AchievementMetric
import app.kalbukas.domain.model.AchievementStatus
import app.kalbukas.domain.model.ActivityDay
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.DailySummary
import app.kalbukas.domain.model.DomainEvent
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.ProfileStats
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.QuestMetric
import app.kalbukas.domain.model.QuestRewards
import app.kalbukas.domain.model.QuestTemplate
import app.kalbukas.domain.model.StreakCelebration
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.model.buildStreakWeekDays
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GamificationRepositoryImpl
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val streakRepo: StreakRepository,
        private val settingsRepo: SettingsRepository,
        private val heartsRepo: HeartsRepository,
        private val eventBus: DomainEventBus,
        private val clock: Clock,
    ) : GamificationRepository {
        private val contentDao = db.contentDao()
        private val gamificationDao = db.gamificationDao()
        private val walletDao = db.walletDao()
        private val xpDao = db.xpDao()
        private val lessonDao = db.lessonProgressDao()
        private val fsrsDao = db.fsrsDao()
        private val mistakeDao = db.mistakeDao()
        private val storyDao = db.storyProgressDao()
        private val leagueDao = db.leagueDao()

        private val intListSerializer = ListSerializer(Int.serializer())
        private val stringIntMapSerializer = MapSerializer(String.serializer(), Int.serializer())

        private val activeDate = MutableStateFlow(LocalCalendar.localDate(clock.instant(), clock.zone))
        private val _streakCelebration = MutableStateFlow<StreakCelebration?>(null)
        override val streakCelebration: StateFlow<StreakCelebration?> = _streakCelebration.asStateFlow()

        @Volatile
        private var cachedQuestTemplates: Pair<Long, List<QuestTemplate>>? = null

        @Volatile
        private var cachedAchievements: Pair<Long, List<AchievementDefinition>>? = null

        @Volatile
        private var cachedQuestRewards: Pair<Long, QuestRewards>? = null

        private fun syncActiveDate(date: LocalDate) {
            if (activeDate.value != date) {
                activeDate.value = date
            }
        }

        override fun dismissStreakCelebration() {
            _streakCelebration.value = null
        }

        override suspend fun resetProgress(now: Instant) {
            syncActiveDate(LocalCalendar.localDate(now, clock.zone))
            db.withTransaction {
                gamificationDao.clearLessonProgress()
                gamificationDao.clearFsrsCards()
                gamificationDao.clearFsrsLogs()
                gamificationDao.clearMistakes()
                gamificationDao.clearXpEvents()
                gamificationDao.clearWalletTx()
                gamificationDao.clearInventory()
                gamificationDao.clearLeagueState()
                gamificationDao.clearLeagueMembers()
                gamificationDao.clearLeagueHistory()
                gamificationDao.clearDailyQuests()
                gamificationDao.clearAchievementProgress()
                gamificationDao.clearDuels()
                gamificationDao.clearActivityDays()
                gamificationDao.clearStoryProgress()
            }
            streakRepo.update { StreakState() }
            heartsRepo.clear()
            _streakCelebration.value = null
            refreshDaily(now)
        }

        init {
            eventBus.subscribe(::handleEvent)
        }

        override suspend fun refreshDaily(now: Instant) {
            val today = LocalCalendar.localDate(now, clock.zone)
            syncActiveDate(today)
            val freezes = walletDao.getInventoryItem(ITEM_FREEZE)?.count ?: 0
            val currentStreak = streakRepo.streak.first()
            val eval = StreakEngine.evaluateOnOpen(currentStreak, today, freezes)

            if (eval.freezesUsed > 0) {
                db.withTransaction {
                    val item = walletDao.getInventoryItem(ITEM_FREEZE)
                    val remaining = ((item?.count ?: 0) - eval.freezesUsed).coerceAtLeast(0)
                    walletDao.upsertInventory(
                        InventoryEntity(ITEM_FREEZE, remaining, item?.activeUntil, item?.equipped ?: false),
                    )
                    eval.frozenDates.forEach { d ->
                        val existing = xpDao.getDay(d.toString())
                        xpDao.upsertDay(
                            existing?.copy(frozen = true) ?: ActivityDayEntity(d.toString(), 0, 0, 0, true),
                        )
                    }
                }
            }
            if (eval.state != currentStreak) {
                streakRepo.update { eval.state }
            }

            ensureQuestsForDate(today)
            evaluateAchievements(now)
        }

        override fun observeBalance(): Flow<Int> = walletDao.observeBalance()

        override fun observeActiveBoosterUntil(): Flow<Instant?> =
            walletDao.observeInventory().map { rows ->
                val until = rows.firstOrNull { it.itemId == ITEM_BOOST }?.activeUntil ?: return@map null
                val instant = Instant.ofEpochMilli(until)
                instant.takeIf { it.isAfter(clock.instant()) }
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun observeDailySummary(): Flow<DailySummary> =
            activeDate.flatMapLatest { today ->
                combine(
                    xpDao.observeDayXp(today.toString()),
                    settingsRepo.settings.map { it.dailyGoalXp }.distinctUntilChanged(),
                    streakRepo.streak.map { it.current }.distinctUntilChanged(),
                ) { todayXp, goal, streakDays ->
                    DailySummary(todayXp = todayXp, dailyGoalXp = goal, streakDays = streakDays)
                }
            }

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun observeQuestBoard(): Flow<QuestBoard> =
            activeDate.flatMapLatest { todayDate ->
                val today = todayDate.toString()
                combine(
                    gamificationDao.observeQuests(today),
                    contentDao.observeQuestTemplates(),
                    contentDao.observeConfig(ContentImporter.CONFIG_QUEST_REWARDS),
                    walletDao.observeTxCount(REASON_QUEST_BONUS, today),
                ) { rows, templateEntities, configEntity, bonusTxCount ->
                    val templates = templateEntities.map { it.toDomain() }.associateBy { it.id }
                    val rewards = parseQuestRewards(configEntity?.json)
                    val bonusClaimed = bonusTxCount > 0
                    val quests =
                        rows.mapNotNull { row ->
                            val template = templates[row.templateId] ?: return@mapNotNull null
                            DailyQuest(
                                localDate = row.localDate,
                                slot = row.slot,
                                templateId = row.templateId,
                                difficulty = template.difficulty,
                                metric = template.metric,
                                titleRu = QuestEngine.formatTitle(template, row.target),
                                target = row.target,
                                progress = row.progress,
                                rewardGintarai = rewards.forDifficulty(template.difficulty),
                                claimed = row.claimed,
                            )
                        }
                    QuestBoard(
                        localDate = today,
                        quests = quests,
                        allThreeBonus = rewards.allThreeBonus,
                        bonusClaimed = bonusClaimed,
                    )
                }
            }

        override suspend fun claimQuest(
            slot: Int,
            now: Instant,
        ): Int {
            val todayDate = LocalCalendar.localDate(now, clock.zone)
            syncActiveDate(todayDate)
            val today = todayDate.toString()
            val rewards = loadQuestRewards()
            val templates = loadQuestTemplates().associateBy { it.id }
            return db.withTransaction {
                val rows = gamificationDao.getQuests(today)
                val targetRow = rows.firstOrNull { it.slot == slot } ?: return@withTransaction 0
                if (targetRow.claimed || targetRow.progress < targetRow.target) return@withTransaction 0
                val template = templates[targetRow.templateId] ?: return@withTransaction 0
                val reward = rewards.forDifficulty(template.difficulty)

                val updatedRow = targetRow.copy(claimed = true)
                gamificationDao.upsertQuests(listOf(updatedRow))
                walletDao.insertTx(
                    WalletTxEntity(
                        delta = reward,
                        reason = REASON_QUEST,
                        refId = "$today:$slot",
                        at = now.toEpochMilli(),
                    ),
                )

                var totalReward = reward
                val allNowClaimed = rows.all { if (it.slot == slot) true else it.claimed }
                if (allNowClaimed && rows.size == 3 && walletDao.countTx(REASON_QUEST_BONUS, today) == 0) {
                    walletDao.insertTx(
                        WalletTxEntity(
                            delta = rewards.allThreeBonus,
                            reason = REASON_QUEST_BONUS,
                            refId = today,
                            at = now.toEpochMilli(),
                        ),
                    )
                    totalReward += rewards.allThreeBonus
                }
                totalReward
            }
        }

        override fun observeAchievements(): Flow<List<AchievementStatus>> =
            combine(
                contentDao.observeAchievements(),
                gamificationDao.observeAchievements(),
            ) { defs, progressRows ->
                val byId = progressRows.associateBy { it.achievementId }
                defs.map { entity ->
                    val def = entity.toDomain()
                    val row = byId[def.id]
                    AchievementStatus(
                        definition = def,
                        value = row?.value ?: 0L,
                        tierReached = row?.tierReached ?: 0,
                        unlockedAt = row?.unlockedAt?.let(Instant::ofEpochMilli),
                    )
                }
            }

        override suspend fun evaluateAchievements(now: Instant) {
            val defs = loadAchievements()
            if (defs.isEmpty()) return

            val streak = streakRepo.streak.first()
            val totalXp = xpDao.getTotalXp().toLong()
            val cardsLearned = fsrsDao.countLearned().toLong()
            val perfectLessons = lessonDao.countPerfect().toLong()
            val reviewLogs = fsrsDao.countReviewLogs().toLong()
            val storiesCount = storyDao.countCompleted().toLong()
            val duelsWon = gamificationDao.countDuelsWon().toLong()
            val mistakesFixed = mistakeDao.countFixed().toLong()
            val firstPlaces = leagueDao.countFirstPlaces().toLong()
            val highestTier =
                maxOf(leagueDao.maxHistoryTier() ?: 1, leagueDao.getState()?.currentTier ?: 1).toLong()

            db.withTransaction {
                val existing = gamificationDao.getAchievements().associateBy { it.achievementId }
                defs.forEach { def ->
                    val prev = existing[def.id]
                    val value =
                        when (def.metric) {
                            AchievementMetric.STREAK_DAYS -> maxOf(streak.longest.toLong(), streak.current.toLong())
                            AchievementMetric.CARDS_LEARNED -> cardsLearned
                            AchievementMetric.PERFECT_LESSONS -> perfectLessons
                            AchievementMetric.CASE_DRILLS_CORRECT -> prev?.value ?: 0L
                            AchievementMetric.LEAGUE_FIRST_PLACES -> firstPlaces
                            AchievementMetric.HIGHEST_LEAGUE_TIER -> highestTier
                            AchievementMetric.DUELS_WON -> duelsWon
                            AchievementMetric.STORIES_COMPLETED -> storiesCount
                            AchievementMetric.FSRS_REVIEWS -> reviewLogs
                            AchievementMetric.LESSONS_BEFORE_9 -> prev?.value ?: 0L
                            AchievementMetric.LESSONS_AFTER_22 -> prev?.value ?: 0L
                            AchievementMetric.TOTAL_XP -> totalXp
                            AchievementMetric.MISTAKES_FIXED -> mistakesFixed
                            AchievementMetric.SHADOWING_DONE -> prev?.value ?: 0L
                        }
                    val eval = AchievementEngine.evaluate(def, prev?.tierReached ?: 0, value)
                    gamificationDao.upsertAchievement(
                        AchievementProgressEntity(
                            achievementId = def.id,
                            value = eval.value,
                            tierReached = eval.newTierReached,
                            unlockedAt =
                                when {
                                    eval.newlyUnlocked -> now.toEpochMilli()
                                    else -> prev?.unlockedAt
                                },
                        ),
                    )
                    if (eval.rewardGintarai > 0) {
                        walletDao.insertTx(
                            WalletTxEntity(
                                delta = eval.rewardGintarai,
                                reason = REASON_ACHIEVEMENT,
                                refId = "${def.id}:t${eval.newTierReached}",
                                at = now.toEpochMilli(),
                            ),
                        )
                    }
                }
            }
        }

        @OptIn(ExperimentalCoroutinesApi::class)
        override fun observeProfileStats(): Flow<ProfileStats> =
            activeDate.flatMapLatest { today ->
                val firstDay = today.withDayOfMonth(1)
                val lastDay = today.withDayOfMonth(today.lengthOfMonth())
                val fromDate = firstDay.toString()
                val toDate = today.toString()

                val coreFlow =
                    combine(
                        xpDao.observeTotalXp(),
                        xpDao.observeDayXp(toDate),
                        settingsRepo.settings,
                        streakRepo.streak,
                        walletDao.observeBalance(),
                    ) { totalXp, todayXp, settings, streak, balance ->
                        CoreStats(totalXp, todayXp, settings, streak, balance)
                    }

                val progressFlow =
                    combine(
                        walletDao.observeInventory(),
                        fsrsDao.observeLearnedCount(),
                        gamificationDao.observeDuelsWon(),
                        storyDao.observeCompletedCount(),
                        contentDao.observeTotalLessonCount(),
                    ) { inventory, learned, duelsWon, stories, totalLessons ->
                        ProgressBundle(inventory, learned, duelsWon, stories, totalLessons)
                    }

                val metaFlow =
                    combine(
                        lessonDao.observeCompletedCourseCount(),
                        leagueDao.observeState(),
                        contentDao.observeLeagues(),
                        observeAchievements(),
                        xpDao.observeDays(fromDate, lastDay.toString()),
                    ) { lessons, leagueState, leagues, achievements, days ->
                        MetaBundle(lessons, leagueState?.currentTier ?: 1, leagues, achievements, days)
                    }

                val heartsFlow = heartsRepo.observe().map { HeartsPolicy.current(it, clock.instant()) }

                combine(coreFlow, progressFlow, metaFlow, heartsFlow) { core, prog, meta, hearts ->
                    val now = clock.instant()
                    val freezes = prog.inventory.firstOrNull { it.itemId == ITEM_FREEZE }?.count ?: 0
                    val boosterUntil =
                        prog.inventory
                            .firstOrNull { it.itemId == ITEM_BOOST }
                            ?.activeUntil
                            ?.let(Instant::ofEpochMilli)
                            ?.takeIf { it.isAfter(now) }
                    val currentTier =
                        meta.leagues
                            .firstOrNull { it.tier == meta.tier }
                            ?.let { LeagueTier(it.tier, it.id, it.name, it.nameRu) }
                    val nextHeartMin =
                        if (hearts.hearts < HeartsPolicy.MAX_HEARTS) {
                            Duration
                                .between(now, hearts.updatedAt.plus(HeartsPolicy.REFILL_INTERVAL))
                                .toMinutes()
                                .coerceAtLeast(1)
                        } else {
                            null
                        }
                    val daysByDate = meta.days.associateBy { it.localDate }
                    val calendar =
                        (0 until today.lengthOfMonth()).map { offset ->
                            val d = firstDay.plusDays(offset.toLong()).toString()
                            val e = daysByDate[d]
                            ActivityDay(d, e?.xp ?: 0, e?.lessons ?: 0, e?.reviews ?: 0, e?.frozen ?: false)
                        }

                    ProfileStats(
                        totalXp = core.totalXp,
                        todayXp = core.todayXp,
                        dailyGoalXp = core.settings.dailyGoalXp,
                        streak = core.streak,
                        gintarai = core.balance,
                        freezes = freezes,
                        activeBoosterUntil = boosterUntil,
                        challengeMode = core.settings.challengeMode,
                        hearts = hearts.hearts,
                        maxHearts = HeartsPolicy.MAX_HEARTS,
                        nextHeartMinutes = nextHeartMin,
                        cardsLearned = prog.learned,
                        duelsWon = prog.duelsWon,
                        storiesCompleted = prog.stories,
                        lessonsCompleted = meta.lessons,
                        totalLessons = prog.totalLessons,
                        currentTier = currentTier,
                        achievementsUnlocked = meta.achievements.count { it.tierReached > 0 },
                        achievementsTotal = meta.achievements.size,
                        activityDays = calendar,
                        todayDate = toDate,
                    )
                }
            }

        private suspend fun handleEvent(event: DomainEvent) {
            val today = LocalCalendar.localDate(event.at, clock.zone)
            syncActiveDate(today)
            ensureQuestsForDate(today)

            when (event) {
                is DomainEvent.XpGained -> {
                    if (event.amount > 0) {
                        val isTraining = event.source in TRAINING_XP_SOURCES
                        recordStreakActivity(today, event.at, isTraining)
                        advanceQuests(today, QuestMetric.XP_TODAY, event.amount)
                    }
                }

                is DomainEvent.LessonCompleted -> {
                    advanceQuests(today, QuestMetric.LESSONS_COMPLETED, 1)
                    if (event.perfect) advanceQuests(today, QuestMetric.PERFECT_LESSONS, 1)
                    if (event.maxCombo > 0) advanceQuests(today, QuestMetric.BEST_COMBO, event.maxCombo)
                    if (event.shadowingCount > 0) {
                        incrementAchievementMetric(
                            AchievementMetric.SHADOWING_DONE,
                            event.shadowingCount.toLong(),
                            event.at,
                        )
                    }
                    val hour = LocalTime.from(event.at.atZone(clock.zone)).hour
                    if (hour < 9) incrementAchievementMetric(AchievementMetric.LESSONS_BEFORE_9, 1L, event.at)
                    if (hour >= 22) incrementAchievementMetric(AchievementMetric.LESSONS_AFTER_22, 1L, event.at)
                }

                is DomainEvent.MistakesFixed -> {
                    if (event.count > 0) advanceQuests(today, QuestMetric.MISTAKES_FIXED, event.count)
                }

                is DomainEvent.DrillAnswered -> {
                    if (event.correctCount > 0) {
                        advanceQuests(today, QuestMetric.CASE_DRILLS_CORRECT, event.correctCount)
                        incrementAchievementMetric(
                            AchievementMetric.CASE_DRILLS_CORRECT,
                            event.correctCount.toLong(),
                            event.at,
                        )
                    }
                    if (event.maxCombo > 0) advanceQuests(today, QuestMetric.BEST_COMBO, event.maxCombo)
                }

                is DomainEvent.CardReviewed -> {
                    if (event.count > 0) advanceQuests(today, QuestMetric.FSRS_REVIEWS, event.count)
                }

                is DomainEvent.StoryCompleted -> {
                    advanceQuests(today, QuestMetric.STORIES_COMPLETED, 1)
                }

                is DomainEvent.DuelFinished -> {
                    if (event.won) advanceQuests(today, QuestMetric.DUELS_WON, 1)
                }

                is DomainEvent.LeagueFinalized -> {}
            }

            evaluateAchievements(event.at)
        }

        private suspend fun recordStreakActivity(
            today: LocalDate,
            at: Instant,
            triggerCelebration: Boolean,
        ) {
            val freezes = walletDao.getInventoryItem(ITEM_FREEZE)?.count ?: 0
            val current = streakRepo.streak.first()
            val wasNewDay = current.lastActiveDate != today.toString()
            val eval = StreakEngine.onActivity(current, today, freezes)
            if (eval.freezesUsed > 0) {
                db.withTransaction {
                    val item = walletDao.getInventoryItem(ITEM_FREEZE)
                    val remaining = ((item?.count ?: 0) - eval.freezesUsed).coerceAtLeast(0)
                    walletDao.upsertInventory(
                        InventoryEntity(ITEM_FREEZE, remaining, item?.activeUntil, item?.equipped ?: false),
                    )
                    eval.frozenDates.forEach { d ->
                        val existing = xpDao.getDay(d.toString())
                        xpDao.upsertDay(
                            existing?.copy(frozen = true) ?: ActivityDayEntity(d.toString(), 0, 0, 0, true),
                        )
                    }
                }
            }
            if (eval.state != current) {
                streakRepo.update { eval.state }
            }
            if (triggerCelebration && wasNewDay && eval.state.lastActiveDate == today.toString()) {
                val weekStart = today.with(DayOfWeek.MONDAY)
                val weekEnd = weekStart.plusDays(6)
                val weekRows = xpDao.observeDays(weekStart.toString(), weekEnd.toString()).first()
                val weekActivity =
                    weekRows.map { ActivityDay(it.localDate, it.xp, it.lessons, it.reviews, it.frozen) }
                val endOfDay = today.plusDays(1).atStartOfDay(clock.zone).toInstant()
                val hoursLeft =
                    Duration
                        .between(at, endOfDay)
                        .toHours()
                        .toInt()
                        .coerceIn(0, 23)
                _streakCelebration.value =
                    StreakCelebration(
                        streakDays = eval.state.current,
                        longestStreak = eval.state.longest,
                        weekDays = buildStreakWeekDays(today, weekActivity),
                        hoursLeftToday = hoursLeft,
                        isNewRecord = eval.state.current >= 2 && eval.state.current >= eval.state.longest,
                    )
            }
        }

        private suspend fun ensureQuestsForDate(date: LocalDate) {
            val dateStr = date.toString()
            if (gamificationDao.getQuests(dateStr).isNotEmpty()) return
            val templates = loadQuestTemplates()
            val generated = QuestEngine.generateForDate(date, templates)
            if (generated.isNotEmpty()) {
                gamificationDao.upsertQuests(
                    generated.map {
                        DailyQuestEntity(dateStr, it.slot, it.templateId, it.target, progress = 0, claimed = false)
                    },
                )
            }
        }

        private suspend fun advanceQuests(
            date: LocalDate,
            metric: QuestMetric,
            delta: Int,
        ) {
            val dateStr = date.toString()
            val templates = loadQuestTemplates().associateBy { it.id }
            val rows = gamificationDao.getQuests(dateStr)
            val updated =
                rows.mapNotNull { row ->
                    val template = templates[row.templateId] ?: return@mapNotNull null
                    if (template.metric != metric || row.claimed) return@mapNotNull null
                    val next = QuestEngine.advanceProgress(metric, row.progress, row.target, delta)
                    if (next != row.progress) row.copy(progress = next) else null
                }
            if (updated.isNotEmpty()) gamificationDao.upsertQuests(updated)
        }

        private suspend fun incrementAchievementMetric(
            metric: AchievementMetric,
            delta: Long,
            now: Instant,
        ) {
            val defs = loadAchievements().filter { it.metric == metric }
            if (defs.isEmpty()) return
            db.withTransaction {
                defs.forEach { def ->
                    val prev = gamificationDao.getAchievement(def.id)
                    val newValue = (prev?.value ?: 0L) + delta
                    gamificationDao.upsertAchievement(
                        AchievementProgressEntity(
                            achievementId = def.id,
                            value = newValue,
                            tierReached = prev?.tierReached ?: 0,
                            unlockedAt = prev?.unlockedAt ?: now.toEpochMilli(),
                        ),
                    )
                }
            }
        }

        private suspend fun loadQuestTemplates(): List<QuestTemplate> {
            val stamp = contentDao.getContentStamp()
            val cached = cachedQuestTemplates
            if (stamp > 0L && cached != null && cached.first == stamp) return cached.second
            val loaded = contentDao.getAllQuestTemplates().map { it.toDomain() }
            if (stamp > 0L && loaded.isNotEmpty()) {
                cachedQuestTemplates = stamp to loaded
            }
            return loaded
        }

        private suspend fun loadAchievements(): List<AchievementDefinition> {
            val stamp = contentDao.getContentStamp()
            val cached = cachedAchievements
            if (stamp > 0L && cached != null && cached.first == stamp) return cached.second
            val loaded = contentDao.getAllAchievements().map { it.toDomain() }
            if (stamp > 0L && loaded.isNotEmpty()) {
                cachedAchievements = stamp to loaded
            }
            return loaded
        }

        private suspend fun loadQuestRewards(): QuestRewards {
            val stamp = contentDao.getContentStamp()
            val cached = cachedQuestRewards
            if (stamp > 0L && cached != null && cached.first == stamp) return cached.second
            val raw = contentDao.getConfig(ContentImporter.CONFIG_QUEST_REWARDS)?.json
            val loaded = parseQuestRewards(raw)
            if (stamp > 0L && raw != null) {
                cachedQuestRewards = stamp to loaded
            }
            return loaded
        }

        private fun parseQuestRewards(raw: String?): QuestRewards {
            if (raw == null) return DEFAULT_QUEST_REWARDS
            val map = ContentJson.decodeFromString(stringIntMapSerializer, raw)
            return QuestRewards(
                easy = map["EASY"] ?: 10,
                medium = map["MEDIUM"] ?: 15,
                hard = map["HARD"] ?: 20,
                allThreeBonus = map["allThreeBonus"] ?: 15,
            )
        }

        private fun QuestTemplateEntity.toDomain() =
            QuestTemplate(
                id = id,
                difficulty = QuestDifficulty.entries.firstOrNull { it.name == difficulty } ?: QuestDifficulty.EASY,
                metric = QuestMetric.entries.firstOrNull { it.name == metric } ?: QuestMetric.XP_TODAY,
                targets = ContentJson.decodeFromString(intListSerializer, targetsJson),
                textRu = textRu,
            )

        private fun AchievementDefEntity.toDomain() =
            AchievementDefinition(
                id = id,
                order = order,
                titleRu = titleRu,
                descriptionRu = descriptionRu,
                metric = AchievementMetric.entries.firstOrNull { it.name == metric } ?: AchievementMetric.TOTAL_XP,
                tiers = ContentJson.decodeFromString(intListSerializer, tiersJson),
                rewardGintarai = ContentJson.decodeFromString(intListSerializer, rewardsJson),
                icon = icon,
            )

        private data class CoreStats(
            val totalXp: Int,
            val todayXp: Int,
            val settings: app.kalbukas.domain.model.UserSettings,
            val streak: StreakState,
            val balance: Int,
        )

        private data class ProgressBundle(
            val inventory: List<InventoryEntity>,
            val learned: Int,
            val duelsWon: Int,
            val stories: Int,
            val totalLessons: Int,
        )

        private data class MetaBundle(
            val lessons: Int,
            val tier: Int,
            val leagues: List<app.kalbukas.data.db.entity.LeagueDefEntity>,
            val achievements: List<AchievementStatus>,
            val days: List<ActivityDayEntity>,
        )

        companion object {
            const val ITEM_FREEZE = "shop.freeze"
            const val ITEM_BOOST = "shop.boost2x"
            private const val REASON_QUEST = "QUEST"
            private const val REASON_QUEST_BONUS = "QUEST_BONUS"
            private const val REASON_ACHIEVEMENT = "ACHIEVEMENT"
            private val TRAINING_XP_SOURCES =
                setOf(
                    XpSource.LESSON,
                    XpSource.MISTAKES,
                    XpSource.REVIEW,
                    XpSource.STORY,
                    XpSource.DRILL,
                    XpSource.DUEL,
                )
            private val DEFAULT_QUEST_REWARDS = QuestRewards(10, 15, 20, 15)
        }
    }
