package app.kalbukas.ui.profile

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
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
import app.kalbukas.domain.model.selectClosestAchievements
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.ui.components.BannerProgressBar
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasHeroBanner
import app.kalbukas.ui.components.KalbukasMascot
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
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
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        private val settings: SettingsRepository,
        private val gamification: GamificationRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val themeMode: StateFlow<ThemeMode> =
            settings.settings
                .map { it.themeMode }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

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

        fun setThemeMode(mode: ThemeMode) {
            viewModelScope.launch { settings.update { it.copy(themeMode = mode) } }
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
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val questBoard by viewModel.questBoard.collectAsStateWithLifecycle()
    val achievements by viewModel.achievements.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ProfileScreen(
        themeMode = themeMode,
        stats = stats,
        questBoard = questBoard,
        onThemeModeChange = {
            haptics.tap()
            viewModel.setThemeMode(it)
        },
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
    themeMode: ThemeMode,
    stats: ProfileStats?,
    questBoard: QuestBoard?,
    onThemeModeChange: (ThemeMode) -> Unit,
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
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        ScreenHeader(stringResource(R.string.tab_profile), subtitle = stringResource(R.string.profile_subtitle))
        if (stats != null) {
            ProfileHeroCard(stats, onOpenLeague = onOpenLeague)
            ProfileStatsCard(
                stats = stats,
                onOpenCards = onOpenCards,
                onOpenDuels = onOpenDuels,
                onOpenAchievements = onOpenAchievements,
                modifier = Modifier.padding(top = 12.dp),
            )
            if (stats.challengeMode) {
                HeartsStatusCard(stats, Modifier.padding(top = 10.dp))
            }
            StreakCalendarCard(stats.activityDays, stats.streak, stats.freezes, Modifier.padding(top = 12.dp))
        }
        if (questBoard != null && questBoard.quests.isNotEmpty()) {
            DailyQuestsSection(questBoard, onClaimQuest, Modifier.padding(top = 14.dp))
        }
        if (achievements.isNotEmpty()) {
            AchievementsPreviewSection(
                achievements = achievements,
                onShowAll = onOpenAchievements,
                modifier = Modifier.padding(top = 14.dp),
            )
        }
        Text(
            stringResource(R.string.profile_theme),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        )
        val modes =
            listOf(
                ThemeMode.SYSTEM to R.string.theme_system,
                ThemeMode.LIGHT to R.string.theme_light,
                ThemeMode.DARK to R.string.theme_dark,
            )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                ) { Text(stringResource(label)) }
            }
        }
        KalbukasCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Column {
                ProfileEntry(
                    icon = R.drawable.ic_star,
                    title = stringResource(R.string.profile_shop),
                    trailing = stats?.let { "${it.gintarai}" },
                    onClick = onOpenShop,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                )
                ProfileEntry(
                    R.drawable.ic_construction,
                    stringResource(R.string.profile_settings),
                    onClick = onOpenSettings,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                )
                ProfileEntry(R.drawable.ic_notes, stringResource(R.string.profile_about), onClick = onOpenAbout)
            }
        }
    }
}

@Composable
private fun ProfileHeroCard(
    stats: ProfileStats,
    onOpenLeague: () -> Unit,
) {
    val baltic = KalbukasTheme.colors
    val equippedIds = stats.equippedAccessories.map { it.id }.toSet()
    val goalTarget = (stats.todayXp.toFloat() / stats.dailyGoalXp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val goalProgress by animateFloatAsState(goalTarget, KalbukasMotion.gentleSpring(), label = "daily-goal")
    val hasLeague = stats.currentTier != null

    KalbukasHeroBanner(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .then(if (hasLeague) Modifier.clickable(onClick = onOpenLeague) else Modifier),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) { contentColor ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(72.dp)
                        .background(contentColor.copy(alpha = 0.14f), CircleShape)
                        .border(1.dp, contentColor.copy(alpha = 0.28f), CircleShape),
            ) {
                KalbukasMascot(equippedIds = equippedIds, size = 60.dp, animated = true)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                stats.currentTier?.let { tier ->
                    Surface(
                        shape = CircleShape,
                        color = baltic.bannerActionBg,
                        contentColor = baltic.bannerActionFg,
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${tier.name} · ${tier.nameRu}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.profile_today_goal, stats.todayXp, stats.dailyGoalXp),
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.88f),
                )
            }
        }
        BannerProgressBar(progress = goalProgress, contentColor = contentColor)
    }
}

@Composable
private fun ProfileStatsCard(
    stats: ProfileStats,
    onOpenCards: () -> Unit,
    onOpenDuels: () -> Unit,
    onOpenAchievements: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    KalbukasCard(
        containerColor = baltic.grayCardBg,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat(
                    stringResource(R.string.profile_stat_xp),
                    "${stats.totalXp}",
                    scheme.primary,
                    Modifier.weight(1f),
                )
                MiniStat(
                    stringResource(R.string.profile_stat_streak),
                    "${stats.streak.current}",
                    baltic.streak,
                    Modifier.weight(1f),
                )
                MiniStat(
                    stringResource(R.string.profile_stat_gintarai),
                    "${stats.gintarai}",
                    baltic.gintarai,
                    Modifier.weight(1f),
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat(
                    stringResource(R.string.profile_stat_cards),
                    "${stats.cardsLearned}",
                    scheme.secondary,
                    Modifier.weight(1f),
                    onClick = onOpenCards,
                )
                MiniStat(
                    stringResource(R.string.profile_stat_duels),
                    "${stats.duelsWon}",
                    scheme.tertiary,
                    Modifier.weight(1f),
                    onClick = onOpenDuels,
                )
                MiniStat(
                    stringResource(R.string.achievements_title),
                    "${stats.achievementsUnlocked}/${stats.achievementsTotal}",
                    baltic.gold,
                    Modifier.weight(1f),
                    onClick = onOpenAchievements,
                )
            }
        }
    }
}

@Composable
private fun MiniStat(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                value,
                style = KalbukasTextStyles.statNumber(compact = value.length >= 5),
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            content = content,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            content = content,
        )
    }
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
    streak: StreakState,
    freezes: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    KalbukasCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_flame),
                    contentDescription = null,
                    tint = baltic.streak,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(R.string.profile_calendar_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f).padding(start = 6.dp),
                )
                TintedPill(
                    text = stringResource(R.string.profile_stat_freezes, freezes),
                    containerColor = scheme.tertiary.copy(alpha = 0.14f),
                    contentColor = scheme.tertiary,
                )
            }
            val rows = days.chunked(7)
            val lastIdx = days.lastIndex
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEachIndexed { rIdx, week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.forEachIndexed { cIdx, day ->
                            val isToday = rIdx * 7 + cIdx == lastIdx
                            val bg =
                                when {
                                    day.xp >= 40 -> baltic.streak
                                    day.xp > 0 -> baltic.streak.copy(alpha = 0.62f)
                                    day.frozen -> scheme.tertiary
                                    else -> scheme.surfaceContainerHighest
                                }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1.35f)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(bg)
                                    .then(
                                        if (isToday) {
                                            Modifier.border(2.dp, scheme.onBackground, RoundedCornerShape(7.dp))
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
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
                    stringResource(R.string.profile_stat_longest, streak.longest),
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
                color =
                    if (board.bonusClaimed) {
                        baltic.successContainer
                    } else {
                        scheme.primaryContainer.copy(
                            alpha = 0.45f,
                        )
                    },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (board.bonusClaimed) R.string.quest_all_bonus_claimed else R.string.quest_all_bonus,
                        board.allThreeBonus,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (board.bonusClaimed) baltic.onSuccessContainer else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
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
        currentTier = LeagueTier(1, "GINTARO", "Gintaro lyga", "Янтарная"),
        achievementsUnlocked = 3,
        achievementsTotal = 14,
        activityDays =
            List(28) { i ->
                ActivityDay(
                    "d$i",
                    if (i % 3 ==
                        0
                    ) {
                        45
                    } else if (i % 2 == 0) {
                        15
                    } else {
                        0
                    },
                    0,
                    0,
                    i == 5,
                )
            },
        equippedAccessories = emptyList(),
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
            themeMode = ThemeMode.LIGHT,
            stats = previewProfileStats,
            questBoard = previewQuestBoard,
            onThemeModeChange = {},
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
            themeMode = ThemeMode.DARK,
            stats = previewProfileStats,
            questBoard = previewQuestBoard,
            onThemeModeChange = {},
            onClaimQuest = {},
            onOpenAchievements = {},
            onOpenShop = {},
            onOpenSettings = {},
            onOpenAbout = {},
            achievements = previewAchievements,
        )
    }
}
