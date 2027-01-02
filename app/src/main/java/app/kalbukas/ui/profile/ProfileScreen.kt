package app.kalbukas.ui.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.AchievementDefinition
import app.kalbukas.domain.model.AchievementMetric
import app.kalbukas.domain.model.AchievementStatus
import app.kalbukas.domain.model.ActivityDay
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.ProfileStats
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.QuestMetric
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.BannerProgressBar
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
fun ProfileScreenRoute(
    onOpenLeague: () -> Unit,
    onOpenCards: () -> Unit,
    onOpenDuels: () -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val questBoard by viewModel.questBoard.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ProfileScreen(
        stats = stats,
        questBoard = questBoard,
        onClaimQuest = { slot ->
            haptics.confirm()
            viewModel.claimQuest(slot)
        },
        onOpenAchievements = {
            haptics.tap()
            onOpenAchievements()
        },
        onOpenShop = {
            haptics.tap()
            onOpenShop()
        },
        onOpenSettings = {
            haptics.tap()
            onOpenSettings()
        },
        onOpenAbout = {
            haptics.tap()
            onOpenAbout()
        },
        achievements = achievements,
        onOpenLeague = {
            haptics.tap()
            onOpenLeague()
        },
        onOpenCards = {
            haptics.tap()
            onOpenCards()
        },
        onOpenDuels = {
            haptics.tap()
            onOpenDuels()
        },
    )
}

@Composable
fun ProfileScreen(
    stats: ProfileStats?,
    questBoard: QuestBoard?,
    onClaimQuest: (Int) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    achievements: List<AchievementStatus> = emptyList(),
    onOpenLeague: () -> Unit = {},
    onOpenCards: () -> Unit = {},
    onOpenDuels: () -> Unit = {},
) {
    val scrollState = rememberScrollState()
    val collapseFraction by rememberStageCollapseFraction(scrollState)
    var headerHeight by remember { mutableStateOf(196.dp) }
    val baltic = KalbukasTheme.colors
    val goalTarget =
        stats?.let { (it.todayXp.toFloat() / it.dailyGoalXp.coerceAtLeast(1)).coerceIn(0f, 1f) } ?: 0f
    val goalProgress by animateFloatAsState(goalTarget, KalbukasMotion.gentleSpring(), label = "daily-goal")
    val bottomBarPadding = LocalBottomBarPadding.current

    Box(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            Spacer(Modifier.height(headerHeight))
            if (stats != null) {
                StreakChallengeCard(
                    streakDays = stats.streak.current,
                    modifier = Modifier.padding(top = 14.dp),
                )
                ProfileStatsCard(
                    stats = stats,
                    achievements = achievements,
                    onOpenCards = onOpenCards,
                    onOpenDuels = onOpenDuels,
                    onOpenAchievements = onOpenAchievements,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (stats.challengeMode) {
                    HeartsStatusCard(stats, Modifier.padding(top = 10.dp))
                }
            }
            if (questBoard != null && questBoard.quests.isNotEmpty()) {
                DailyQuestsSection(questBoard, onClaimQuest, Modifier.padding(top = 12.dp))
            }
            if (stats != null) {
                StreakCalendarCard(
                    days = stats.activityDays,
                    todayDate = stats.todayDate,
                    streak = stats.streak,
                    freezes = stats.freezes,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (achievements.isNotEmpty()) {
                AchievementsPreviewSection(
                    achievements = achievements,
                    onShowAll = onOpenAchievements,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
            KalbukasCard(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
            ) {
                ProfileEntry(R.drawable.ic_notes, stringResource(R.string.profile_about), onClick = onOpenAbout)
            }
            Spacer(Modifier.height(24.dp + bottomBarPadding))
        }
        KalbukasStageHeader(
            title = stringResource(R.string.tab_profile),
            collapseFraction = collapseFraction,
            progressRail = if (stats != null) goalProgress else null,
            onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
            topTrailingPersistent = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StageCompactPill(
                        text = "${stats?.gintarai ?: 0}",
                        iconRes = R.drawable.ic_star,
                        amber = true,
                        onClick = onOpenShop,
                    )
                    StageIconButton(
                        iconRes = R.drawable.ic_settings,
                        contentDescription = stringResource(R.string.profile_settings),
                        onClick = onOpenSettings,
                    )
                }
            },
            expandedBody =
                if (stats != null) {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text =
                                        if (stats.totalLessons > 0) {
                                            stringResource(
                                                R.string.profile_lessons_progress,
                                                stats.lessonsCompleted,
                                                stats.totalLessons,
                                            )
                                        } else {
                                            stringResource(R.string.profile_lessons_done_short, stats.lessonsCompleted)
                                        },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = baltic.onUnitBanner.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                stats.currentTier?.let { tier ->
                                    StageCompactPill(
                                        text = "${tier.nameRu} ›",
                                        onClick = onOpenLeague,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BannerProgressBar(
                                    progress = goalProgress,
                                    contentColor = baltic.onUnitBanner,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text =
                                        stringResource(
                                            R.string.profile_goal_short,
                                            stats.todayXp,
                                            stats.dailyGoalXp,
                                        ),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = baltic.bannerAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

private val previewProfileStats =
    ProfileStats(
        totalXp = 420,
        todayXp = 20,
        dailyGoalXp = 30,
        streak = StreakState(5, 9, "2026-12-19"),
        gintarai = 180,
        freezes = 1,
        activeBoosterUntil = null,
        challengeMode = true,
        hearts = 4,
        maxHearts = 5,
        nextHeartMinutes = 18,
        cardsLearned = 28,
        duelsWon = 2,
        storiesCompleted = 1,
        lessonsCompleted = 5,
        totalLessons = 48,
        currentTier = LeagueTier(1, "GINTARO", "Gintaro lyga", "Янтарная"),
        achievementsUnlocked = 3,
        achievementsTotal = 14,
        activityDays =
            List(31) { i ->
                val dayNum = i + 1
                ActivityDay(
                    "2026-12-${dayNum.toString().padStart(2, '0')}",
                    when {
                        dayNum > 19 -> 0
                        dayNum % 3 == 0 -> 45
                        dayNum % 2 == 0 -> 15
                        else -> 0
                    },
                    0,
                    0,
                    dayNum == 5,
                )
            },
        todayDate = "2026-12-19",
    )

private val previewQuestBoard =
    QuestBoard(
        localDate = "2026-12-19",
        quests =
            listOf(
                DailyQuest(
                    "2026-12-19",
                    0,
                    "q.xp",
                    QuestDifficulty.EASY,
                    QuestMetric.XP_TODAY,
                    "Набери 30 XP",
                    30,
                    30,
                    10,
                    false,
                ),
                DailyQuest(
                    "2026-12-19",
                    1,
                    "q.review",
                    QuestDifficulty.MEDIUM,
                    QuestMetric.FSRS_REVIEWS,
                    "Повтори 15 карточек",
                    15,
                    7,
                    15,
                    false,
                ),
            ),
        allThreeBonus = 15,
        bonusClaimed = false,
    )

private val previewAchievements =
    listOf(
        AchievementStatus(
            AchievementDefinition(
                "a1",
                1,
                "Первая серия",
                null,
                AchievementMetric.STREAK_DAYS,
                listOf(7),
                listOf(20),
                null,
            ),
            value = 5,
            tierReached = 0,
            unlockedAt = null,
        ),
        AchievementStatus(
            AchievementDefinition(
                "a2",
                2,
                "Полиглот",
                null,
                AchievementMetric.CARDS_LEARNED,
                listOf(50),
                listOf(30),
                null,
            ),
            value = 28,
            tierReached = 0,
            unlockedAt = null,
        ),
        AchievementStatus(
            AchievementDefinition(
                "a3",
                3,
                "Охотник за XP",
                null,
                AchievementMetric.TOTAL_XP,
                listOf(1000),
                listOf(50),
                null,
            ),
            value = 420,
            tierReached = 0,
            unlockedAt = null,
        ),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ProfileLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        ProfileScreen(
            stats = previewProfileStats,
            questBoard = previewQuestBoard,
            onClaimQuest = {},
            onOpenAchievements = {},
            onOpenShop = {},
            onOpenSettings = {},
            onOpenAbout = {},
            achievements = previewAchievements,
        )
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun ProfileDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        ProfileScreen(
            stats = previewProfileStats,
            questBoard = previewQuestBoard,
            onClaimQuest = {},
            onOpenAchievements = {},
            onOpenShop = {},
            onOpenSettings = {},
            onOpenAbout = {},
            achievements = previewAchievements,
        )
    }
}
