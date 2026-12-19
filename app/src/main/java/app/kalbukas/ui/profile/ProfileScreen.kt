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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.ActivityDay
import app.kalbukas.domain.model.AppThemeStyle
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.ProfileStats
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.model.QuestDifficulty
import app.kalbukas.domain.model.QuestMetric
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.ui.components.KalbukasMascot
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import app.kalbukas.ui.theme.PlayfairDisplayFamily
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

        val colorTheme: StateFlow<String> =
            settings.settings
                .map { it.colorTheme }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserSettings.DEFAULT_COLOR_THEME)

        val stats: StateFlow<ProfileStats?> =
            gamification
                .observeProfileStats()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val questBoard: StateFlow<QuestBoard?> =
            gamification
                .observeQuestBoard()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun refresh() {
            viewModelScope.launch { gamification.refreshDaily(clock.instant()) }
        }

        fun setThemeMode(mode: ThemeMode) {
            viewModelScope.launch { settings.update { it.copy(themeMode = mode) } }
        }

        fun setColorTheme(themeId: String) {
            viewModelScope.launch { settings.update { it.copy(colorTheme = themeId) } }
        }

        fun claimQuest(slot: Int) {
            viewModelScope.launch { gamification.claimQuest(slot, clock.instant()) }
        }
    }

@Composable
fun ProfileScreenRoute(
    onOpenAchievements: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val colorTheme by viewModel.colorTheme.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val questBoard by viewModel.questBoard.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ProfileScreen(
        themeMode = themeMode,
        colorTheme = colorTheme,
        stats = stats,
        questBoard = questBoard,
        onThemeModeChange = {
            haptics.tap()
            viewModel.setThemeMode(it)
        },
        onColorThemeChange = {
            haptics.tap()
            viewModel.setColorTheme(it)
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
    )
}

@Composable
fun ProfileScreen(
    themeMode: ThemeMode,
    colorTheme: String,
    stats: ProfileStats?,
    questBoard: QuestBoard?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorThemeChange: (String) -> Unit,
    onClaimQuest: (Int) -> Unit,
    onOpenAchievements: () -> Unit,
    onOpenShop: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
        ScreenHeader(stringResource(R.string.tab_profile), subtitle = stringResource(R.string.profile_subtitle))
        if (stats != null) {
            ProfileHeroCard(stats)
            ProfileStatsCard(stats, Modifier.padding(top = 12.dp))
            if (stats.challengeMode) {
                HeartsStatusCard(stats, Modifier.padding(top = 10.dp))
            }
            StreakCalendarCard(stats.activityDays, stats.streak, stats.freezes, Modifier.padding(top = 12.dp))
        }
        if (questBoard != null && questBoard.quests.isNotEmpty()) {
            DailyQuestsSection(questBoard, onClaimQuest, Modifier.padding(top = 14.dp))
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
        Text(
            stringResource(R.string.profile_theme_style),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp).semantics { heading() },
        )
        val activeStyle = AppThemeStyle.fromId(colorTheme)
        val baltic = KalbukasTheme.colors
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ThemeStyleCard(
                title = stringResource(R.string.theme_style_classic),
                subtitle = stringResource(R.string.theme_style_classic_desc),
                swatchColors =
                    listOf(
                        baltic.classicPreviewBg,
                        baltic.classicPreviewPrimary,
                        baltic.classicPreviewSecondary,
                    ),
                selected = activeStyle == AppThemeStyle.CLASSIC,
                onClick = { onColorThemeChange(AppThemeStyle.CLASSIC.id) },
                modifier = Modifier.weight(1f),
            )
            ThemeStyleCard(
                title = stringResource(R.string.theme_style_modern),
                subtitle = stringResource(R.string.theme_style_modern_desc),
                swatchColors =
                    listOf(
                        baltic.modernPreviewBg,
                        baltic.modernPreviewPrimary,
                        baltic.modernPreviewAccent,
                    ),
                selected = activeStyle == AppThemeStyle.MODERN,
                useModernTitleFont = true,
                onClick = { onColorThemeChange(AppThemeStyle.MODERN.id) },
                modifier = Modifier.weight(1f),
            )
        }
        if (KalbukasTheme.isModern) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Column {
                    ProfileEntry(
                        icon = R.drawable.ic_tab_league,
                        title = stringResource(R.string.profile_achievements),
                        trailing = stats?.let { "${it.achievementsUnlocked}/${it.achievementsTotal}" },
                        onClick = onOpenAchievements,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    )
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
        } else {
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            ProfileEntry(
                icon = R.drawable.ic_tab_league,
                title = stringResource(R.string.profile_achievements),
                trailing = stats?.let { "${it.achievementsUnlocked}/${it.achievementsTotal}" },
                onClick = onOpenAchievements,
            )
            ProfileEntry(
                icon = R.drawable.ic_star,
                title = stringResource(R.string.profile_shop),
                trailing = stats?.let { "${it.gintarai}" },
                onClick = onOpenShop,
            )
            ProfileEntry(
                R.drawable.ic_construction,
                stringResource(R.string.profile_settings),
                onClick = onOpenSettings,
            )
            ProfileEntry(R.drawable.ic_notes, stringResource(R.string.profile_about), onClick = onOpenAbout)
        }
    }
}

@Composable
private fun ProfileHeroCard(stats: ProfileStats) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    val equippedIds = stats.equippedAccessories.map { it.id }.toSet()
    val goalTarget = (stats.todayXp.toFloat() / stats.dailyGoalXp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val goalProgress by animateFloatAsState(goalTarget, KalbukasMotion.gentleSpring(), label = "daily-goal")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(72.dp)
                            .background(
                                if (modern) baltic.unitBanner else scheme.primaryContainer.copy(alpha = 0.55f),
                                if (modern) RoundedCornerShape(20.dp) else CircleShape,
                            ).border(
                                1.5.dp,
                                if (modern) {
                                    baltic.darkCardBorder.copy(alpha = 0.2f)
                                } else {
                                    scheme.primary.copy(alpha = 0.35f)
                                },
                                if (modern) RoundedCornerShape(20.dp) else CircleShape,
                            ),
                ) {
                    KalbukasMascot(equippedIds = equippedIds, size = 60.dp, animated = true)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    stats.currentTier?.let { tier ->
                        TintedPill(
                            text = "${tier.name} · ${tier.nameRu}",
                            containerColor = if (modern) baltic.pillInkBg else scheme.secondaryContainer,
                            contentColor = if (modern) baltic.pillInkFg else scheme.onSecondaryContainer,
                        )
                    }
                    Text(
                        text = stringResource(R.string.profile_today_goal, stats.todayXp, stats.dailyGoalXp),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier.fillMaxWidth().height(9.dp).clip(CircleShape),
                color = if (goalProgress >= 1f) baltic.success else scheme.primary,
                trackColor = scheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
private fun ProfileStatsCard(
    stats: ProfileStats,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (modern) baltic.grayCardBg else scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(0.5.dp),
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
                )
                MiniStat(
                    stringResource(R.string.profile_stat_duels),
                    "${stats.duelsWon}",
                    scheme.tertiary,
                    Modifier.weight(1f),
                )
                MiniStat(
                    stringResource(R.string.achievements_title),
                    "${stats.achievementsUnlocked}/${stats.achievementsTotal}",
                    baltic.gold,
                    Modifier.weight(1f),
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
) {
    val modern = KalbukasTheme.isModern
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color =
            if (modern) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                value,
                style =
                    if (modern) {
                        MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = PlayfairDisplayFamily,
                            fontFeatureSettings = "lnum, tnum",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = if (value.length >= 5) 24.sp else 28.sp,
                            lineHeight = 30.sp,
                            letterSpacing = (-0.5).sp,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                            lineHeightStyle =
                                LineHeightStyle(
                                    alignment = LineHeightStyle.Alignment.Center,
                                    trim = LineHeightStyle.Trim.Both,
                                ),
                        )
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                fontWeight = if (modern) FontWeight.ExtraBold else FontWeight.Bold,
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
}

@Composable
private fun HeartsStatusCard(
    stats: ProfileStats,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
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
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(0.5.dp),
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
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(0.5.dp),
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

@Composable
private fun ThemeStyleCard(
    title: String,
    subtitle: String,
    swatchColors: List<Color>,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useModernTitleFont: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) scheme.primaryContainer.copy(alpha = 0.45f) else scheme.surface,
        border =
            BorderStroke(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) scheme.primary else scheme.outlineVariant,
            ),
        modifier =
            modifier
                .heightIn(min = 88.dp)
                .clip(MaterialTheme.shapes.medium)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                swatchColors.forEach { color ->
                    Box(
                        modifier =
                            Modifier
                                .size(18.dp)
                                .background(color, CircleShape)
                                .border(1.dp, scheme.outlineVariant, CircleShape),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style =
                        if (useModernTitleFont) {
                            MaterialTheme.typography.titleMedium.copy(
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        } else {
                            MaterialTheme.typography.titleSmall
                        },
                    fontWeight = if (selected || useModernTitleFont) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ProfileLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT, AppThemeStyle.CLASSIC.id) {
        ProfileScreen(
            ThemeMode.SYSTEM,
            AppThemeStyle.CLASSIC.id,
            previewProfileStats,
            previewQuestBoard,
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "Modern Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ProfileModernLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT, AppThemeStyle.MODERN.id) {
        ProfileScreen(
            ThemeMode.LIGHT,
            AppThemeStyle.MODERN.id,
            previewProfileStats,
            previewQuestBoard,
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "Modern Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun ProfileModernDarkPreview() {
    KalbukasTheme(ThemeMode.DARK, AppThemeStyle.MODERN.id) {
        ProfileScreen(
            ThemeMode.DARK,
            AppThemeStyle.MODERN.id,
            previewProfileStats,
            previewQuestBoard,
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ProfileDarkPreview() {
    KalbukasTheme(ThemeMode.DARK, AppThemeStyle.CLASSIC.id) {
        ProfileScreen(
            ThemeMode.DARK,
            AppThemeStyle.CLASSIC.id,
            previewProfileStats,
            previewQuestBoard,
            {},
            {},
            {},
            {},
            {},
            {},
            {},
        )
    }
}
