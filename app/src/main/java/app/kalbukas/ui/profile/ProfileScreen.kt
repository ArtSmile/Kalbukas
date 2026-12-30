package app.kalbukas.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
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
import app.kalbukas.domain.model.buildMonthCalendarWeeks
import app.kalbukas.domain.model.computeStreakChallenge
import app.kalbukas.domain.model.selectClosestAchievements
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.ui.components.BannerProgressBar
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        private val gamification: GamificationRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val stats: StateFlow<ProfileStats?> =
            gamification
                .observeProfileStats()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val questBoard: StateFlow<QuestBoard?> =
            gamification
                .observeQuestBoard()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val achievements: StateFlow<List<AchievementStatus>> =
            gamification
                .observeAchievements()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        fun refresh() {
            viewModelScope.launch {
                val now = clock.instant()
                gamification.refreshDaily(now)
                gamification.evaluateAchievements(now)
            }
        }

        fun claimQuest(slot: Int) {
            viewModelScope.launch { gamification.claimQuest(slot, clock.instant()) }
        }
    }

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

@Composable
private fun ProfileStatsCard(
    stats: ProfileStats,
    achievements: List<AchievementStatus>,
    onOpenCards: () -> Unit,
    onOpenDuels: () -> Unit,
    onOpenAchievements: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val xpSub =
        if (stats.totalLessons > 0) {
            stringResource(R.string.profile_stat_xp_lessons, stats.lessonsCompleted, stats.totalLessons)
        } else {
            stringResource(R.string.profile_stat_xp_lessons_short, stats.lessonsCompleted)
        }
    val closestAchievement =
        remember(achievements) { selectClosestAchievements(achievements, limit = 1).firstOrNull() }
    val achievementsSub =
        when {
            stats.achievementsTotal > 0 && stats.achievementsUnlocked >= stats.achievementsTotal -> {
                stringResource(R.string.profile_achievements_all_done)
            }

            closestAchievement != null -> {
                stringResource(R.string.profile_achievements_closest, closestAchievement.definition.titleRu)
            }

            else -> {
                null
            }
        }
    val xpText = formatSpacedInt(stats.totalXp)
    val achValue =
        stringResource(R.string.profile_achievements_value, stats.achievementsUnlocked, stats.achievementsTotal)

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier.weight(1.32f).fillMaxHeight().heightIn(min = 108.dp),
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    TintedPill(
                        text = stringResource(R.string.profile_stat_course_xp),
                        containerColor = baltic.pillBlueBg,
                        contentColor = baltic.pillBlueFg,
                        borderColor = Color.Transparent,
                        uppercase = true,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = xpText,
                            style = KalbukasTextStyles.statNumber(compact = xpText.length >= 7),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = xpSub,
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Surface(
                onClick = onOpenDuels,
                modifier = Modifier.weight(0.88f).fillMaxHeight().heightIn(min = 108.dp),
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(30.dp)
                                    .background(scheme.tertiaryContainer, RoundedCornerShape(9.dp)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_bolt),
                                contentDescription = null,
                                tint = scheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stats.duelsWon.toString(),
                            style = KalbukasTextStyles.statNumber(compact = false),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.profile_stat_duels),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                onClick = onOpenCards,
                modifier = Modifier.weight(0.88f).fillMaxHeight().heightIn(min = 108.dp),
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(30.dp)
                                    .background(scheme.primaryContainer, RoundedCornerShape(9.dp)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tab_review),
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stats.cardsLearned.toString(),
                            style = KalbukasTextStyles.statNumber(compact = stats.cardsLearned >= 10000),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.profile_stat_cards),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Surface(
                onClick = onOpenAchievements,
                modifier = Modifier.weight(1.32f).fillMaxHeight().heightIn(min = 108.dp),
                shape = MaterialTheme.shapes.large,
                color = scheme.surface,
                border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.achievements_title),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                        )
                        TintedPill(
                            text = stringResource(R.string.profile_achievements_medals_cta),
                            containerColor = baltic.pillYellowBg,
                            contentColor = baltic.pillYellowFg,
                            borderColor = Color.Transparent,
                            uppercase = false,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = achValue,
                            style = KalbukasTextStyles.statNumber(compact = achValue.length >= 8),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (achievementsSub != null) {
                            Text(
                                text = achievementsSub,
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatSpacedInt(value: Int): String {
    val abs = kotlin.math.abs(value).toString()
    val grouped =
        abs
            .reversed()
            .chunked(3)
            .joinToString("\u00A0")
            .reversed()
    return if (value < 0) "-$grouped" else grouped
}

@Composable
private fun HeartsStatusCard(
    stats: ProfileStats,
    modifier: Modifier = Modifier,
) {
    KalbukasCard(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_heart),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.profile_hearts_status, stats.hearts, stats.maxHearts),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                stats.nextHeartMinutes?.let { mins ->
                    Text(
                        stringResource(R.string.profile_hearts_refill, mins.toInt()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakCalendarCard(
    days: List<ActivityDay>,
    todayDate: String,
    streak: StreakState,
    freezes: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val today = runCatching { LocalDate.parse(todayDate) }.getOrNull() ?: LocalDate.now()
    val weeks = buildMonthCalendarWeeks(today, days)
    val weekdayLabels = stringArrayResource(R.array.weekday_short_labels)
    val monthNames = stringArrayResource(R.array.month_names_nominative)
    val monthTitle = "${monthNames.getOrElse(today.monthValue - 1) { "" }} ${today.year}"

    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.profile_calendar_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        monthTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                StreakDaysBadge(streakDays = streak.current)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                weekdayLabels.forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Spacer(Modifier.weight(1f).aspectRatio(1.18f))
                            } else {
                                val bg =
                                    when {
                                        cell.xp >= 40 -> baltic.streak
                                        cell.xp > 0 -> baltic.streak.copy(alpha = 0.65f)
                                        cell.frozen -> scheme.tertiary
                                        cell.isFuture -> scheme.surfaceContainerLow
                                        else -> scheme.surfaceContainerHighest
                                    }
                                val fg =
                                    when {
                                        cell.xp > 0 -> baltic.pillOrangeFg
                                        cell.frozen -> scheme.onTertiary
                                        cell.isFuture -> scheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        else -> scheme.onSurfaceVariant
                                    }
                                val borderMod =
                                    when {
                                        cell.isToday -> {
                                            Modifier.border(2.dp, scheme.onBackground, RoundedCornerShape(8.dp))
                                        }

                                        cell.isFuture -> {
                                            Modifier.border(
                                                1.dp,
                                                scheme.outlineVariant.copy(alpha = 0.45f),
                                                RoundedCornerShape(8.dp),
                                            )
                                        }

                                        else -> {
                                            Modifier
                                        }
                                    }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier =
                                        Modifier
                                            .weight(1f)
                                            .aspectRatio(1.18f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(bg)
                                            .then(borderMod),
                                ) {
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight =
                                            if (cell.isToday ||
                                                cell.xp > 0
                                            ) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.Medium
                                            },
                                        color = fg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.profile_calendar_footer_meta, streak.longest, freezes),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(9.dp).background(baltic.streak, RoundedCornerShape(2.dp)))
                    Box(Modifier.size(9.dp).background(scheme.tertiary, RoundedCornerShape(2.dp)))
                    Text(
                        stringResource(R.string.profile_calendar_legend),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StreakChallengeCard(
    streakDays: Int,
    modifier: Modifier = Modifier,
) {
    val baltic = KalbukasTheme.colors
    Surface(
        shape = MaterialTheme.shapes.large,
        color = baltic.streakCardBg,
        contentColor = baltic.onStreakCard,
        border = BorderStroke(1.dp, baltic.onStreakCard.copy(alpha = 0.16f)),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                val topWave =
                    Path().apply {
                        moveTo(w * (190f / 340f), 0f)
                        cubicTo(
                            w * (240f / 340f),
                            h * (68f / 160f),
                            w * (292f / 340f),
                            h * (30f / 160f),
                            w,
                            h * (74f / 160f),
                        )
                        lineTo(w, 0f)
                        close()
                    }
                drawPath(topWave, color = baltic.pillYellowBg.copy(alpha = 0.28f))
                val bottomWave =
                    Path().apply {
                        moveTo(0f, h * (124f / 160f))
                        cubicTo(
                            w * (115f / 340f),
                            h * (92f / 160f),
                            w * (225f / 340f),
                            h * (165f / 160f),
                            w,
                            h * (120f / 160f),
                        )
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                drawPath(bottomWave, color = baltic.darkCardBg.copy(alpha = 0.14f))
            }
            Box(Modifier.padding(16.dp)) {
                StreakChallengeBlock(streakDays = streakDays)
            }
        }
    }
}

@Composable
private fun StreakChallengeBlock(streakDays: Int) {
    val baltic = KalbukasTheme.colors
    val challenge = computeStreakChallenge(streakDays)
    val seg1 by animateFloatAsState(
        targetValue = challenge.firstSegmentProgress,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "streak-challenge-seg1",
    )
    val seg2 by animateFloatAsState(
        targetValue = challenge.secondSegmentProgress,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "streak-challenge-seg2",
    )
    val progressText =
        if (challenge.allCompleted) {
            stringResource(R.string.profile_streak_challenge_done, challenge.currentDays)
        } else {
            stringResource(
                R.string.profile_streak_challenge_progress,
                challenge.currentDays,
                challenge.activeTarget,
            )
        }
    val left = (challenge.activeTarget - challenge.currentDays).coerceAtLeast(0)
    val subtitleText =
        when {
            challenge.currentDays == 0 -> {
                stringResource(R.string.profile_streak_challenge_start)
            }

            challenge.allCompleted -> {
                stringResource(R.string.profile_streak_challenge_all_done)
            }

            challenge.currentDays == challenge.firstMilestone -> {
                stringResource(
                    R.string.profile_streak_challenge_reached,
                    challenge.firstMilestone,
                    challenge.secondMilestone,
                )
            }

            else -> {
                pluralStringResource(R.plurals.profile_streak_challenge_left, left, left, challenge.activeTarget)
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TintedPill(
                    text = stringResource(R.string.profile_streak_challenge_title),
                    containerColor = baltic.darkCardBg,
                    contentColor = baltic.darkCardFg,
                    borderColor = Color.Transparent,
                    uppercase = true,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = challenge.currentDays.toString(),
                        style =
                            MaterialTheme.typography.displaySmall.copy(
                                fontFeatureSettings = "lnum, tnum",
                            ),
                        color = baltic.onStreakCard,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = pluralStringResource(R.plurals.streak_splash_days_label, challenge.currentDays),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = baltic.onStreakCard.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
            TintedPill(
                text = progressText,
                containerColor = baltic.darkCardFg,
                contentColor = baltic.darkCardBg,
                borderColor = Color.Transparent,
                uppercase = false,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChallengeSegmentBar(progress = seg1, modifier = Modifier.weight(1f))
            MilestoneCalendarBadge(
                days = challenge.firstMilestone,
                reached = challenge.currentDays >= challenge.firstMilestone,
                active = challenge.activeTarget == challenge.firstMilestone,
            )
            ChallengeSegmentBar(progress = seg2, modifier = Modifier.weight(1f))
            MilestoneCalendarBadge(
                days = challenge.secondMilestone,
                reached = challenge.currentDays >= challenge.secondMilestone,
                active = challenge.activeTarget == challenge.secondMilestone,
            )
        }
        Text(
            text = subtitleText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = baltic.onStreakCard.copy(alpha = 0.92f),
        )
    }
}

@Composable
private fun ChallengeSegmentBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val baltic = KalbukasTheme.colors
    Box(
        modifier =
            modifier
                .height(14.dp)
                .clip(CircleShape)
                .background(baltic.darkCardBg.copy(alpha = 0.22f)),
    ) {
        if (progress > 0f) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(baltic.pillYellowBg),
            )
        }
    }
}

@Composable
private fun MilestoneCalendarBadge(
    days: Int,
    reached: Boolean,
    active: Boolean,
) {
    val baltic = KalbukasTheme.colors
    val containerColor =
        when {
            reached -> baltic.pillYellowBg
            active -> baltic.darkCardFg
            else -> baltic.onStreakCard.copy(alpha = 0.18f)
        }
    val borderColor =
        when {
            reached -> baltic.darkCardBg
            active -> baltic.darkCardFg
            else -> baltic.onStreakCard.copy(alpha = 0.45f)
        }
    val stripColor =
        if (reached || active) baltic.darkCardBg else baltic.darkCardBg.copy(alpha = 0.28f)
    val textColor =
        if (reached || active) baltic.darkCardBg else baltic.onStreakCard
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(if (reached || active) 2.dp else 1.5.dp, borderColor),
        modifier = Modifier.size(38.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(stripColor),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                Text(
                    text = days.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun StreakDaysBadge(streakDays: Int) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val active = streakDays >= 2
    val container = if (active) baltic.pillYellowBg else scheme.surfaceContainerHighest
    val content = if (active) baltic.pillYellowFg else scheme.onSurfaceVariant
    val border = if (active) BorderStroke(1.dp, baltic.pillYellowFg.copy(alpha = 0.14f)) else null
    Surface(
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (active) {
                Icon(
                    painterResource(R.drawable.ic_flame),
                    contentDescription = null,
                    tint = baltic.pillYellowFg,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = pluralStringResource(R.plurals.profile_streak_badge, streakDays, streakDays),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun DailyQuestsSection(
    board: QuestBoard,
    onClaim: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        AnimatedContent(
            targetState = board.isAllDone,
            transitionSpec = {
                (
                    fadeIn(tween(KalbukasMotion.MEDIUM_MS)) togetherWith
                        fadeOut(tween(KalbukasMotion.FAST_MS))
                ).using(SizeTransform(clip = false))
            },
            label = "daily-quests-compact",
        ) { allDone ->
            if (allDone) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(36.dp).background(baltic.successContainer, CircleShape),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = baltic.success,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.quests_all_done_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            stringResource(R.string.quests_all_done_subtitle, board.allThreeBonus),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    TintedPill(
                        text = "${board.quests.size}/${board.quests.size}",
                        containerColor = baltic.successContainer,
                        contentColor = baltic.onSuccessContainer,
                    )
                }
            } else {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.quests_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).semantics { heading() },
                        )
                        TintedPill(
                            text = "${board.quests.count { it.completed }}/${board.quests.size}",
                            containerColor =
                                if (board.quests.all { it.completed }) {
                                    baltic.successContainer
                                } else {
                                    scheme.primaryContainer
                                },
                            contentColor =
                                if (board.quests.all { it.completed }) {
                                    baltic.onSuccessContainer
                                } else {
                                    scheme.onPrimaryContainer
                                },
                        )
                    }
                    board.quests.forEach { quest ->
                        QuestRow(quest, onClaim = { onClaim(quest.slot) })
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = scheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.quest_all_bonus, board.allThreeBonus),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestRow(
    quest: DailyQuest,
    onClaim: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val targetProgress = (quest.progress.toFloat() / quest.target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(targetProgress, KalbukasMotion.gentleSpring(), label = "quest-${quest.slot}")

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(quest.titleRu, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${quest.progress} / ${quest.target} · " +
                        stringResource(
                            when (quest.difficulty) {
                                QuestDifficulty.EASY -> R.string.quest_difficulty_easy
                                QuestDifficulty.MEDIUM -> R.string.quest_difficulty_medium
                                QuestDifficulty.HARD -> R.string.quest_difficulty_hard
                            },
                        ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            AnimatedContent(
                targetState =
                    when {
                        quest.claimed -> 2
                        quest.claimable -> 1
                        else -> 0
                    },
                transitionSpec = {
                    fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith
                        fadeOut(tween(KalbukasMotion.FAST_MS))
                },
                label = "quest-cta-${quest.slot}",
            ) { state ->
                when (state) {
                    2 -> {
                        TintedPill(
                            text = stringResource(R.string.quest_claimed),
                            containerColor = baltic.successContainer,
                            contentColor = baltic.onSuccessContainer,
                        )
                    }

                    1 -> {
                        Button(onClick = onClaim, modifier = Modifier.heightIn(min = 40.dp)) {
                            Text(
                                stringResource(R.string.quest_claim, quest.rewardGintarai),
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    else -> {
                        TintedPill(text = "+${quest.rewardGintarai}")
                    }
                }
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = if (quest.completed) baltic.success else scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun AchievementsPreviewSection(
    achievements: List<AchievementStatus>,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val unlocked = achievements.count { it.tierReached > 0 }
    val closest = selectClosestAchievements(achievements, limit = 3)
    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.achievements_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                TintedPill(
                    text = "$unlocked/${achievements.size}",
                    containerColor =
                        if (achievements.isNotEmpty() && unlocked == achievements.size) {
                            baltic.successContainer
                        } else {
                            scheme.primaryContainer
                        },
                    contentColor =
                        if (achievements.isNotEmpty() && unlocked == achievements.size) {
                            baltic.onSuccessContainer
                        } else {
                            scheme.onPrimaryContainer
                        },
                )
            }
            closest.forEach { status ->
                AchievementPreviewRow(status)
            }
            TextButton(
                onClick = onShowAll,
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp),
            ) {
                Text(
                    stringResource(R.string.profile_achievements_show_all),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun AchievementPreviewRow(status: AchievementStatus) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val def = status.definition
    val target = status.nextTarget ?: def.tiers.lastOrNull() ?: 1
    val targetProgress = (status.value.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        targetProgress,
        KalbukasMotion.gentleSpring(),
        label = "ach-preview-${def.id}",
    )
    val reward = def.rewardGintarai.getOrNull(status.tierReached) ?: def.rewardGintarai.lastOrNull() ?: 0
    val tierSuffix =
        when (status.tierReached) {
            1 -> " · " + stringResource(R.string.achievements_tier_1)
            2 -> " · " + stringResource(R.string.achievements_tier_2)
            3 -> " · " + stringResource(R.string.achievements_tier_3)
            else -> ""
        }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(def.titleRu, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${status.value} / $target$tierSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (status.isMaxed) {
                TintedPill(
                    text = stringResource(R.string.achievements_tier_3),
                    containerColor = baltic.successContainer,
                    contentColor = baltic.onSuccessContainer,
                )
            } else {
                TintedPill(text = "+$reward")
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = if (status.isMaxed) baltic.success else scheme.primary,
            trackColor = scheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
private fun ProfileEntry(
    @DrawableRes icon: Int,
    title: String,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(start = 16.dp))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
        }
        Icon(
            painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
