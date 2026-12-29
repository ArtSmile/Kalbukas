package app.kalbukas.ui.achievements

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.AchievementDefinition
import app.kalbukas.domain.model.AchievementMetric
import app.kalbukas.domain.model.AchievementStatus
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class AchievementsViewModel
    @Inject
    constructor(
        private val gamification: GamificationRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val achievements: StateFlow<List<AchievementStatus>> =
            gamification
                .observeAchievements()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        init {
            viewModelScope.launch { gamification.evaluateAchievements(clock.instant()) }
        }
    }

@Composable
fun AchievementsRoute(
    onBack: () -> Unit,
    viewModel: AchievementsViewModel = hiltViewModel(),
) {
    val items by viewModel.achievements.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    AchievementsScreen(
        items = items,
        onBack = {
            haptics.tap()
            onBack()
        },
    )
}

@Composable
fun AchievementsScreen(
    items: List<AchievementStatus>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unlocked = items.count { it.tierReached > 0 }
    val totalMedals = items.sumOf { it.tierReached }
    val maxMedals = items.sumOf { it.maxTier }
    val ratio by animateFloatAsState(
        targetValue = if (maxMedals == 0) 0f else totalMedals.toFloat() / maxMedals,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "ach-summary-ratio",
    )
    val listState = rememberLazyListState()
    val collapseFraction by rememberStageCollapseFraction(listState)
    var headerHeight by remember { mutableStateOf(168.dp) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "header-spacer") {
                    Spacer(Modifier.height(headerHeight))
                }
                items(items, key = { it.definition.id }) { status ->
                    AchievementCard(status)
                }
            }
            KalbukasStageHeader(
                title = stringResource(R.string.achievements_title),
                subtitle = stringResource(R.string.achievements_stage_subtitle),
                collapseFraction = collapseFraction,
                progressRail = if (items.isNotEmpty()) ratio else null,
                onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
                navigationIcon = {
                    StageIconButton(
                        iconRes = R.drawable.ic_back,
                        contentDescription = stringResource(R.string.action_back),
                        onClick = onBack,
                    )
                },
                topTrailingExpanded =
                    if (items.isNotEmpty()) {
                        {
                            GlassPill(contentColor = Color.White) {
                                Text(
                                    stringResource(R.string.achievements_summary, unlocked, items.size),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    } else {
                        null
                    },
                topTrailingCompact =
                    if (items.isNotEmpty()) {
                        {
                            StageCompactPill(
                                text = "$totalMedals/$maxMedals",
                                amber = true,
                            )
                        }
                    } else {
                        null
                    },
                titleTrailing =
                    if (items.isNotEmpty()) {
                        {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(58.dp)) {
                                CircularProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier.size(58.dp),
                                    color = KalbukasTheme.colors.bannerAccent,
                                    trackColor = Color.White.copy(alpha = 0.22f),
                                    strokeWidth = 5.5.dp,
                                    strokeCap = StrokeCap.Round,
                                )
                                Text(
                                    "$totalMedals/$maxMedals",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }
                    } else {
                        null
                    },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

@Composable
private fun AchievementCard(status: AchievementStatus) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val def = status.definition
    val target = status.nextTarget ?: def.tiers.lastOrNull() ?: 1
    val progressTarget = (status.value.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val progress by animateFloatAsState(
        progressTarget,
        KalbukasMotion.gentleSpring(),
        label = "ach-prog-${def.id}",
    )
    val reward = def.rewardGintarai.getOrNull(status.tierReached) ?: def.rewardGintarai.lastOrNull() ?: 0
    val tierLabel =
        stringResource(
            when (status.tierReached) {
                1 -> R.string.achievements_tier_1
                2 -> R.string.achievements_tier_2
                3 -> R.string.achievements_tier_3
                else -> R.string.achievements_tier_0
            },
        )
    val medalColor =
        when (status.tierReached) {
            3 -> baltic.gold
            2 -> baltic.silver
            1 -> baltic.bronze
            else -> scheme.outlineVariant
        }

    KalbukasCard(
        borderColor = if (status.tierReached > 0) medalColor.copy(alpha = 0.55f) else scheme.outlineVariant,
        borderWidth = if (status.tierReached > 0) 1.5.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Metallic Bronze/Silver/Gold Baltic medallion
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(54.dp)
                        .background(medalColor.copy(alpha = 0.16f), CircleShape)
                        .border(
                            2.dp,
                            medalColor.copy(
                                alpha =
                                    if (status.tierReached >
                                        0
                                    ) {
                                        0.75f
                                    } else {
                                        0.45f
                                    },
                            ),
                            CircleShape,
                        ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(38.dp)
                            .background(
                                if (status.tierReached > 0) medalColor else scheme.surfaceContainerHigh,
                                CircleShape,
                            ),
                ) {
                    Icon(
                        painterResource(if (status.tierReached > 0) R.drawable.ic_star else R.drawable.ic_lock),
                        contentDescription = null,
                        tint = if (status.tierReached > 0) Color.White else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        def.titleRu,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TintedPill(
                        text = tierLabel,
                        containerColor = medalColor.copy(alpha = 0.18f),
                        contentColor = if (status.tierReached > 0) medalColor else scheme.onSurfaceVariant,
                    )
                }
                def.descriptionRu?.let { desc ->
                    Text(
                        desc.replace("{n}", target.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                // 3-tier medal pips (Bronze / Silver / Gold)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tierColors = listOf(baltic.bronze, baltic.silver, baltic.gold)
                    repeat(status.maxTier) { idx ->
                        val earned = idx < status.tierReached
                        Box(
                            Modifier
                                .size(9.dp)
                                .background(
                                    if (earned) {
                                        tierColors.getOrElse(
                                            idx,
                                        ) { baltic.gold }
                                    } else {
                                        scheme.surfaceContainerHighest
                                    },
                                    CircleShape,
                                ),
                        )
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        stringResource(R.string.achievements_progress, status.value.toInt(), target),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                    if (!status.isMaxed && reward > 0) {
                        Text(
                            stringResource(R.string.achievements_reward, reward),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private val previewAchievements =
    listOf(
        AchievementStatus(
            AchievementDefinition(
                "ach.ugnis",
                0,
                "Огонь серии",
                "Занимайся {n} дней подряд",
                AchievementMetric.STREAK_DAYS,
                listOf(7, 30, 100),
                listOf(20, 60, 200),
                "flame",
            ),
            value = 35,
            tierReached = 2,
            unlockedAt = null,
        ),
        AchievementStatus(
            AchievementDefinition(
                "ach.cempionas",
                1,
                "Чемпион лиги",
                "Займи 1-е место в лиге {n} раз",
                AchievementMetric.LEAGUE_FIRST_PLACES,
                listOf(1, 3, 10),
                listOf(30, 80, 200),
                "trophy",
            ),
            value = 10,
            tierReached = 3,
            unlockedAt = null,
        ),
        AchievementStatus(
            AchievementDefinition(
                "ach.xp",
                2,
                "Коллекционер XP",
                "Набери {n} XP",
                AchievementMetric.TOTAL_XP,
                listOf(1000, 5000, 20000),
                listOf(20, 80, 250),
                "bolt",
            ),
            value = 340,
            tierReached = 0,
            unlockedAt = null,
        ),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun AchievementsLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { AchievementsScreen(previewAchievements, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun AchievementsDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { AchievementsScreen(previewAchievements, {}) }
}
