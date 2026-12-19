package app.kalbukas.data.backup

import androidx.room.withTransaction
import app.kalbukas.BuildConfig
import app.kalbukas.data.db.KalbukasDatabase
import app.kalbukas.data.db.entity.AchievementProgressEntity
import app.kalbukas.data.db.entity.ActivityDayEntity
import app.kalbukas.data.db.entity.DailyQuestEntity
import app.kalbukas.data.db.entity.DuelResultEntity
import app.kalbukas.data.db.entity.FsrsCardEntity
import app.kalbukas.data.db.entity.FsrsReviewLogEntity
import app.kalbukas.data.db.entity.InventoryEntity
import app.kalbukas.data.db.entity.LeagueHistoryEntity
import app.kalbukas.data.db.entity.LeagueMemberEntity
import app.kalbukas.data.db.entity.LeagueStateEntity
import app.kalbukas.data.db.entity.LessonProgressEntity
import app.kalbukas.data.db.entity.MistakeEntity
import app.kalbukas.data.db.entity.StoryProgressEntity
import app.kalbukas.data.db.entity.WalletTxEntity
import app.kalbukas.data.db.entity.XpEventEntity
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.LocalCalendar
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.HeartsRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.repository.StreakRepository
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BackupImportResult {
    data object Success : BackupImportResult

    data class Invalid(val reason: String) : BackupImportResult
}

/** Exports and imports all user progress as one JSON file via SAF (SPEC.md §8). */
@Singleton
class BackupManager
    @Inject
    constructor(
        private val db: KalbukasDatabase,
        private val settingsRepo: SettingsRepository,
        private val streakRepo: StreakRepository,
        private val heartsRepo: HeartsRepository,
    ) {
        private val json =
            Json {
                prettyPrint = true
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

        suspend fun exportJson(now: Instant): String {
            val dao = db.backupDao()
            val settings = settingsRepo.settings.first()
            val streak = streakRepo.streak.first()
            val hearts = heartsRepo.load()

            val payload =
                db.withTransaction {
                    BackupPayload(
                        backupSchema = BACKUP_SCHEMA_VERSION,
                        appVersion = BuildConfig.VERSION_NAME,
                        createdAt = now.toString(),
                        dbVersion = DB_VERSION,
                        tables =
                            BackupTables(
                                lessonProgress =
                                    dao.lessonProgress().map {
                                        LessonProgressDto(
                                            it.lessonId,
                                            it.status,
                                            it.bestAccuracy,
                                            it.completions,
                                            it.lastCompletedAt,
                                        )
                                    },
                                fsrsCards =
                                    dao.fsrsCards().map {
                                        FsrsCardDto(
                                            it.id,
                                            it.vocabId,
                                            it.userLemma,
                                            it.contextLt,
                                            it.contextRu,
                                            it.highlight,
                                            it.state,
                                            it.due,
                                            it.stability,
                                            it.difficulty,
                                            it.elapsedDays,
                                            it.scheduledDays,
                                            it.reps,
                                            it.lapses,
                                            it.step,
                                            it.lastReview,
                                            it.createdAt,
                                            it.userRu,
                                        )
                                    },
                                fsrsReviewLogs =
                                    dao.fsrsReviewLogs().map {
                                        FsrsReviewLogDto(
                                            it.id,
                                            it.cardId,
                                            it.rating,
                                            it.state,
                                            it.due,
                                            it.stability,
                                            it.difficulty,
                                            it.elapsedDays,
                                            it.reviewedAt,
                                            it.durationMs,
                                        )
                                    },
                                mistakes =
                                    dao.mistakes().map {
                                        MistakeDto(
                                            it.id,
                                            it.exerciseId,
                                            it.drillId,
                                            it.grammarTag,
                                            it.vocabRefsJson,
                                            it.userAnswer,
                                            it.expected,
                                            it.createdAt,
                                            it.fixedAt,
                                            it.fixCount,
                                        )
                                    },
                                xpEvents =
                                    dao.xpEvents().map {
                                        XpEventDto(
                                            it.id,
                                            it.amount,
                                            it.source,
                                            it.multiplier,
                                            it.at,
                                            it.localDate,
                                            it.weekId,
                                        )
                                    },
                                walletTxs =
                                    dao.walletTxs().map {
                                        WalletTxDto(it.id, it.delta, it.reason, it.refId, it.at)
                                    },
                                inventory =
                                    dao.inventory().map {
                                        InventoryDto(it.itemId, it.count, it.activeUntil, it.equipped)
                                    },
                                leagueStates =
                                    dao.leagueStates().map {
                                        LeagueStateDto(
                                            it.id,
                                            it.currentTier,
                                            it.currentWeekId,
                                            it.lastSimulatedAt,
                                            it.groupSeed,
                                        )
                                    },
                                leagueMembers =
                                    dao.leagueMembers().map {
                                        LeagueMemberDto(
                                            it.weekId,
                                            it.memberId,
                                            it.isPlayer,
                                            it.botProfileId,
                                            it.archetype,
                                            it.xp,
                                            it.dailyTarget,
                                            it.rubberBand,
                                            it.lastXpAt,
                                        )
                                    },
                                leagueHistory =
                                    dao.leagueHistory().map {
                                        LeagueHistoryDto(it.weekId, it.tier, it.rank, it.playerXp, it.outcome)
                                    },
                                dailyQuests =
                                    dao.dailyQuests().map {
                                        DailyQuestDto(
                                            it.localDate,
                                            it.slot,
                                            it.templateId,
                                            it.target,
                                            it.progress,
                                            it.claimed,
                                        )
                                    },
                                achievementProgress =
                                    dao.achievementProgress().map {
                                        AchievementProgressDto(
                                            it.achievementId,
                                            it.value,
                                            it.tierReached,
                                            it.unlockedAt,
                                        )
                                    },
                                duelResults =
                                    dao.duelResults().map {
                                        DuelResultDto(
                                            it.id,
                                            it.botProfileId,
                                            it.playerScore,
                                            it.botScore,
                                            it.won,
                                            it.at,
                                        )
                                    },
                                activityDays =
                                    dao.activityDays().map {
                                        ActivityDayDto(it.localDate, it.xp, it.lessons, it.reviews, it.frozen)
                                    },
                                storyProgress =
                                    dao.storyProgress().map {
                                        StoryProgressDto(it.storyId, it.completions, it.bestCorrect, it.lastCompletedAt)
                                    },
                            ),
                        settings =
                            BackupSettings(
                                answerStrictness = settings.answerStrictness.name,
                                showStress = settings.showStress,
                                ttsSpeed = settings.ttsSpeed,
                                slowSpeed = settings.slowSpeed,
                                autoplayAudio = settings.autoplayAudio,
                                challengeMode = settings.challengeMode,
                                dailyGoalXp = settings.dailyGoalXp,
                                reminderMinuteOfDay = settings.reminderMinuteOfDay,
                                notificationsEnabled = settings.notificationsEnabled,
                                themeMode = settings.themeMode.name,
                                colorTheme = settings.colorTheme,
                                speakingEnabled = settings.speakingEnabled,
                                onboardingDone = settings.onboardingDone,
                                autoCheckUpdates = settings.autoCheckUpdates,
                            ),
                        streak = BackupStreak(streak.current, streak.longest, streak.lastActiveDate),
                        hearts = hearts?.let { BackupHearts(it.hearts, it.updatedAt.toEpochMilli()) },
                    )
                }

            return json.encodeToString(payload)
        }

        suspend fun importJson(raw: String): BackupImportResult {
            val payload =
                runCatching { json.decodeFromString<BackupPayload>(raw) }
                    .getOrElse { return BackupImportResult.Invalid(it.message ?: "invalid json") }

            if (payload.backupSchema != BACKUP_SCHEMA_VERSION) {
                return BackupImportResult.Invalid("unsupported backupSchema: ${payload.backupSchema}")
            }

            val dao = db.backupDao()
            val t = payload.tables
            db.withTransaction {
                dao.clearLessonProgress()
                dao.clearFsrsCards()
                dao.clearFsrsReviewLogs()
                dao.clearMistakes()
                dao.clearXpEvents()
                dao.clearWalletTxs()
                dao.clearInventory()
                dao.clearLeagueStates()
                dao.clearLeagueMembers()
                dao.clearLeagueHistory()
                dao.clearDailyQuests()
                dao.clearAchievementProgress()
                dao.clearDuelResults()
                dao.clearActivityDays()
                dao.clearStoryProgress()

                if (t.lessonProgress.isNotEmpty()) {
                    dao.insertLessonProgress(
                        t.lessonProgress.map {
                            LessonProgressEntity(
                                it.lessonId,
                                it.status,
                                it.bestAccuracy,
                                it.completions,
                                it.lastCompletedAt,
                            )
                        },
                    )
                }
                if (t.fsrsCards.isNotEmpty()) {
                    dao.insertFsrsCards(
                        t.fsrsCards.map {
                            FsrsCardEntity(
                                it.id,
                                it.vocabId,
                                it.userLemma,
                                it.contextLt,
                                it.contextRu,
                                it.highlight,
                                it.state,
                                it.due,
                                it.stability,
                                it.difficulty,
                                it.elapsedDays,
                                it.scheduledDays,
                                it.reps,
                                it.lapses,
                                it.step,
                                it.lastReview,
                                it.createdAt,
                                it.userRu,
                            )
                        },
                    )
                }
                if (t.fsrsReviewLogs.isNotEmpty()) {
                    dao.insertFsrsReviewLogs(
                        t.fsrsReviewLogs.map {
                            FsrsReviewLogEntity(
                                it.id,
                                it.cardId,
                                it.rating,
                                it.state,
                                it.due,
                                it.stability,
                                it.difficulty,
                                it.elapsedDays,
                                it.reviewedAt,
                                it.durationMs,
                            )
                        },
                    )
                }
                if (t.mistakes.isNotEmpty()) {
                    dao.insertMistakes(
                        t.mistakes.map {
                            MistakeEntity(
                                it.id,
                                it.exerciseId,
                                it.drillId,
                                it.grammarTag,
                                it.vocabRefsJson,
                                it.userAnswer,
                                it.expected,
                                it.createdAt,
                                it.fixedAt,
                                it.fixCount,
                            )
                        },
                    )
                }
                if (t.xpEvents.isNotEmpty()) {
                    dao.insertXpEvents(
                        t.xpEvents.map {
                            XpEventEntity(it.id, it.amount, it.source, it.multiplier, it.at, it.localDate, it.weekId)
                        },
                    )
                }
                if (t.walletTxs.isNotEmpty()) {
                    dao.insertWalletTxs(
                        t.walletTxs.map {
                            WalletTxEntity(it.id, it.delta, it.reason, it.refId, it.at)
                        },
                    )
                }
                if (t.inventory.isNotEmpty()) {
                    dao.insertInventory(
                        t.inventory.map {
                            InventoryEntity(it.itemId, it.count, it.activeUntil, it.equipped)
                        },
                    )
                }
                if (t.leagueStates.isNotEmpty()) {
                    dao.insertLeagueStates(
                        t.leagueStates.map {
                            LeagueStateEntity(it.id, it.currentTier, it.currentWeekId, it.lastSimulatedAt, it.groupSeed)
                        },
                    )
                }
                if (t.leagueMembers.isNotEmpty()) {
                    dao.insertLeagueMembers(
                        t.leagueMembers.map {
                            LeagueMemberEntity(
                                it.weekId,
                                it.memberId,
                                it.isPlayer,
                                it.botProfileId,
                                it.archetype,
                                it.xp,
                                it.dailyTarget,
                                it.rubberBand,
                                it.lastXpAt,
                            )
                        },
                    )
                }
                if (t.leagueHistory.isNotEmpty()) {
                    dao.insertLeagueHistory(
                        t.leagueHistory.map {
                            LeagueHistoryEntity(it.weekId, it.tier, it.rank, it.playerXp, it.outcome)
                        },
                    )
                }
                if (t.dailyQuests.isNotEmpty()) {
                    dao.insertDailyQuests(
                        t.dailyQuests.map {
                            DailyQuestEntity(it.localDate, it.slot, it.templateId, it.target, it.progress, it.claimed)
                        },
                    )
                }
                if (t.achievementProgress.isNotEmpty()) {
                    dao.insertAchievementProgress(
                        t.achievementProgress.map {
                            AchievementProgressEntity(it.achievementId, it.value, it.tierReached, it.unlockedAt)
                        },
                    )
                }
                if (t.duelResults.isNotEmpty()) {
                    dao.insertDuelResults(
                        t.duelResults.map {
                            DuelResultEntity(it.id, it.botProfileId, it.playerScore, it.botScore, it.won, it.at)
                        },
                    )
                }
                if (t.activityDays.isNotEmpty()) {
                    dao.insertActivityDays(
                        t.activityDays.map {
                            ActivityDayEntity(it.localDate, it.xp, it.lessons, it.reviews, it.frozen)
                        },
                    )
                }
                if (t.storyProgress.isNotEmpty()) {
                    dao.insertStoryProgress(
                        t.storyProgress.map {
                            StoryProgressEntity(it.storyId, it.completions, it.bestCorrect, it.lastCompletedAt)
                        },
                    )
                }
            }

            val s = payload.settings
            settingsRepo.update {
                UserSettings(
                    answerStrictness =
                        AnswerStrictness.entries.firstOrNull { e -> e.name == s.answerStrictness }
                            ?: AnswerStrictness.SOFT,
                    showStress = s.showStress,
                    ttsSpeed = s.ttsSpeed,
                    slowSpeed = s.slowSpeed,
                    autoplayAudio = s.autoplayAudio,
                    challengeMode = s.challengeMode,
                    dailyGoalXp = s.dailyGoalXp,
                    reminderMinuteOfDay = s.reminderMinuteOfDay,
                    notificationsEnabled = s.notificationsEnabled,
                    themeMode =
                        ThemeMode.entries.firstOrNull { e -> e.name == s.themeMode } ?: ThemeMode.SYSTEM,
                    colorTheme = s.colorTheme,
                    speakingEnabled = s.speakingEnabled,
                    onboardingDone = s.onboardingDone,
                    autoCheckUpdates = s.autoCheckUpdates,
                )
            }
            streakRepo.update {
                StreakState(
                    payload.streak.current,
                    payload.streak.longest,
                    payload.streak.lastActiveDate,
                )
            }
            payload.hearts?.let { heartsRepo.save(HeartsState(it.hearts, Instant.ofEpochMilli(it.updatedAtMs))) }
            return BackupImportResult.Success
        }

        companion object {
            const val BACKUP_SCHEMA_VERSION = 1
            const val DB_VERSION = 2

            fun suggestedFileName(
                now: Instant,
                zone: ZoneId,
            ): String {
                val date = LocalCalendar.localDate(now, zone).format(DateTimeFormatter.BASIC_ISO_DATE)
                return "kalbukas-backup-$date.json"
            }
        }
    }
