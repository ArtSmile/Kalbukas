package app.kalbukas.ui.league

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.model.BotArchetype
import app.kalbukas.domain.model.LeagueDefinition
import app.kalbukas.domain.model.LeagueHistoryEntry
import app.kalbukas.domain.model.LeagueOutcome
import app.kalbukas.domain.model.LeagueSnapshot
import app.kalbukas.domain.model.LeagueStanding
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LeagueZone
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.ui.components.BotAvatarBadge
import app.kalbukas.ui.components.KalbukasMascot
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import app.kalbukas.ui.theme.ModernUi.drawCvWaveAccents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class LeagueUiState(
    val loading: Boolean = true,
    val snapshot: LeagueSnapshot? = null,
    val nowMs: Long = 0L,
)

@HiltViewModel
class LeagueViewModel
    @Inject
    constructor(
        private val league: LeagueRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(LeagueUiState(nowMs = clock.instant().toEpochMilli()))
        val state: StateFlow<LeagueUiState> = mutableState.asStateFlow()

        fun refresh() {
            viewModelScope.launch {
                val now = clock.instant()
                val snapshot = league.sync(now)
                mutableState.value = LeagueUiState(loading = false, snapshot = snapshot, nowMs = now.toEpochMilli())
            }
        }
    }

@Composable
fun LeagueScreenRoute(
    onOpenDuel: () -> Unit,
    viewModel: LeagueViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = rememberKalbukasHaptics()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    LeagueScreen(
        state = state,
        onOpenDuel = {
            haptics.tap()
            onOpenDuel()
        },
    )
}

@Composable
fun LeagueScreen(
    state: LeagueUiState,
    onOpenDuel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = state.snapshot
    if (state.loading && snapshot == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (snapshot == null) return

    var nowMs by remember(snapshot.weekId, state.nowMs) { mutableLongStateOf(state.nowMs) }
    LaunchedEffect(snapshot.weekEnd) {
        while (true) {
            delay(60_000L)
            nowMs += 60_000L
        }
    }

    val remaining = Duration.between(Instant.ofEpochMilli(nowMs), snapshot.weekEnd).coerceAtLeast(Duration.ZERO)
    val days = remaining.toDays()
    val hours = remaining.toHours() % 24
    val minutes = remaining.toMinutes() % 60
    val timerText =
        if (days > 0) {
            stringResource(R.string.league_time_left, days, hours, minutes)
        } else {
            stringResource(R.string.league_time_left_short, hours, minutes)
        }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "header") {
            ScreenHeader(stringResource(R.string.tab_league), subtitle = stringResource(R.string.league_subtitle))
        }
        snapshot.lastFinalized?.let { finalized ->
            item(key = "finalized") {
                FinalizedBanner(finalized, snapshot.lastRewardGintarai)
            }
        }
        item(key = "banner") {
            LeagueBanner(snapshot, timerText, onOpenDuel)
        }
        item(key = "legend") {
            ZoneLegend(snapshot.promoteTop, snapshot.demoteBottom)
        }
        itemsIndexed(snapshot.standings, key = { _, item -> item.memberId }) { index, standing ->
            val prevZone = snapshot.standings.getOrNull(index - 1)?.zone
            Column(
                modifier = Modifier.animateItem(placementSpec = KalbukasMotion.gentleSpring()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (prevZone == LeagueZone.PROMOTE && standing.zone != LeagueZone.PROMOTE) {
                    ZoneDivider(
                        label = stringResource(R.string.league_zone_divider_promote),
                        color = KalbukasTheme.colors.success,
                    )
                } else if (prevZone != null && prevZone != LeagueZone.DEMOTE && standing.zone == LeagueZone.DEMOTE) {
                    ZoneDivider(
                        label = stringResource(R.string.league_zone_divider_demote),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                StandingRow(standing)
            }
        }
        if (snapshot.history.isNotEmpty()) {
            item(key = "history-header") {
                Text(
                    stringResource(R.string.league_history_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
                )
            }
            items(snapshot.history, key = { "hist-${it.weekId}" }) { entry ->
                HistoryRow(entry)
            }
        }
        item(key = "tiers-header") {
            Text(
                stringResource(R.string.league_tiers_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
            )
        }
        items(snapshot.allTiers.sortedByDescending { it.tier }, key = { "tier-${it.id}" }) { tier ->
            TierChipRow(tier, isCurrent = tier.tier == snapshot.currentTier.tier)
        }
    }
}

@Composable
private fun FinalizedBanner(
    entry: LeagueHistoryEntry,
    rewardGintarai: Int,
) {
    val baltic = KalbukasTheme.colors
    val outcomeText =
        stringResource(
            when (entry.outcome) {
                LeagueOutcome.PROMOTED -> R.string.league_outcome_promoted
                LeagueOutcome.STAYED -> R.string.league_outcome_stayed
                LeagueOutcome.DEMOTED -> R.string.league_outcome_demoted
            },
        )
    val (bg, accent) =
        when (entry.outcome) {
            LeagueOutcome.PROMOTED -> baltic.successContainer to baltic.success
            LeagueOutcome.DEMOTED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
            LeagueOutcome.STAYED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
        }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.league_finalized_title, entry.weekId),
                style = MaterialTheme.typography.titleMedium,
                color = accent,
            )
            Text(
                stringResource(R.string.league_finalized_body, entry.rank, entry.playerXp, outcomeText),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (rewardGintarai > 0) {
                Text(
                    stringResource(R.string.league_finalized_reward, rewardGintarai),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun LeagueBanner(
    snapshot: LeagueSnapshot,
    timerText: String,
    onOpenDuel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    val waveTint = baltic.onUnitBanner.copy(alpha = 0.08f)
    val pulseTransition = rememberInfiniteTransition(label = "league-timer")
    val dotScale by pulseTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(KalbukasMotion.PULSE_MS), RepeatMode.Reverse),
        label = "league-dot-scale",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = baltic.unitBanner,
        contentColor = baltic.onUnitBanner,
        shadowElevation = ModernUi.cardElevation(2.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (modern) {
                            Modifier.drawCvWaveAccents(
                                color1 = baltic.onUnitBanner.copy(alpha = 0.06f),
                                color2 = baltic.bannerAccent.copy(alpha = 0.14f),
                                color3 = baltic.cvPurple.copy(alpha = 0.12f),
                            )
                        } else {
                            Modifier.drawBehind {
                                val wave =
                                    Path().apply {
                                        moveTo(0f, size.height * 0.74f)
                                        cubicTo(
                                            size.width * 0.30f,
                                            size.height * 0.50f,
                                            size.width * 0.68f,
                                            size.height * 0.94f,
                                            size.width,
                                            size.height * 0.62f,
                                        )
                                        lineTo(size.width, size.height)
                                        lineTo(0f, size.height)
                                        close()
                                    }
                                drawPath(wave, color = waveTint)
                            }
                        },
                    ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(50.dp)
                            .background(if (modern) baltic.bannerAccent else scheme.primary, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_tab_league),
                        contentDescription = null,
                        tint = if (modern) baltic.pillYellowFg else scheme.onPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(snapshot.currentTier.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${snapshot.currentTier.nameRu} · #${snapshot.playerRank} · ${snapshot.playerXp} XP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = baltic.onUnitBanner.copy(alpha = 0.88f),
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = baltic.onUnitBanner.copy(alpha = 0.14f),
                border = if (modern) BorderStroke(1.dp, baltic.onUnitBanner.copy(alpha = 0.28f)) else null,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(12.dp),
                    ) {
                        Box(
                            Modifier
                                .scale(dotScale)
                                .size(8.dp)
                                .background(if (modern) baltic.bannerAccent else scheme.primary, CircleShape),
                        )
                    }
                    Text(
                        timerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = baltic.onUnitBanner,
                    )
                }
            }
            Button(
                onClick = onOpenDuel,
                shape = ModernUi.pillButtonShape(),
                colors =
                    if (modern) {
                        androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = baltic.bannerActionBg,
                            contentColor = baltic.bannerActionFg,
                        )
                    } else {
                        androidx.compose.material3.ButtonDefaults
                            .buttonColors()
                    },
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Icon(painterResource(R.drawable.ic_star), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.league_duel), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun ZoneLegend(
    promoteTop: Int,
    demoteBottom: Int,
) {
    val baltic = KalbukasTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TintedPill(
            text = stringResource(R.string.league_zone_promote, promoteTop),
            containerColor = baltic.successContainer,
            contentColor = baltic.onSuccessContainer,
        )
        TintedPill(
            text = stringResource(R.string.league_zone_demote, demoteBottom),
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

@Composable
private fun ZoneDivider(
    label: String,
    color: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f), color = color.copy(alpha = 0.45f))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
        HorizontalDivider(Modifier.weight(1f), color = color.copy(alpha = 0.45f))
    }
}

@Composable
private fun StandingRow(standing: LeagueStanding) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val zoneColor =
        when (standing.zone) {
            LeagueZone.PROMOTE -> baltic.success
            LeagueZone.DEMOTE -> scheme.error
            LeagueZone.STAY -> Color.Transparent
        }
    val rankColor =
        when (standing.rank) {
            1 -> baltic.gold
            2 -> baltic.silver
            3 -> baltic.bronze
            else -> if (standing.zone == LeagueZone.STAY) scheme.onSurfaceVariant else zoneColor
        }
    val container by animateColorAsState(
        targetValue = if (standing.isPlayer) scheme.primaryContainer else scheme.surface,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "standing-bg-${standing.memberId}",
    )
    val borderColor =
        when {
            standing.isPlayer && KalbukasTheme.isModern -> scheme.onBackground
            standing.isPlayer -> scheme.primary
            else -> scheme.outlineVariant
        }
    val xpScale by animateFloatAsState(
        targetValue = if (standing.isPlayer) 1.04f else 1f,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "xp-scale-${standing.memberId}",
    )

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border =
            BorderStroke(
                when {
                    standing.isPlayer && KalbukasTheme.isModern -> 2.dp
                    standing.isPlayer -> 1.5.dp
                    else -> 1.dp
                },
                borderColor,
            ),
        shadowElevation = ModernUi.cardElevation(if (standing.isPlayer) 2.dp else 0.5.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!KalbukasTheme.isModern) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(zoneColor))
            }
            Row(
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(30.dp)
                            .background(
                                if (standing.rank <= 3) rankColor.copy(alpha = 0.2f) else scheme.surfaceContainerHigh,
                                CircleShape,
                            ),
                ) {
                    Text(
                        "${standing.rank}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = rankColor,
                    )
                    if (KalbukasTheme.isModern && standing.zone != LeagueZone.STAY) {
                        Box(
                            modifier =
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .size(8.dp)
                                    .background(zoneColor, CircleShape),
                        )
                    }
                }
                if (standing.isPlayer) {
                    KalbukasMascot(equippedIds = emptySet(), size = 36.dp)
                } else {
                    BotAvatarBadge(name = standing.name, avatarKey = standing.avatar, size = 34.dp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            standing.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (standing.isPlayer) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (standing.isPlayer) {
                            TintedPill(
                                text = stringResource(R.string.league_you_badge),
                                containerColor = scheme.primary,
                                contentColor = scheme.onPrimary,
                            )
                        }
                    }
                    standing.archetype?.let { arch ->
                        Text(
                            stringResource(arch.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color =
                        if (standing.isPlayer) {
                            scheme.primary.copy(alpha = 0.14f)
                        } else {
                            scheme.surfaceContainerLow
                        },
                    modifier = Modifier.scale(xpScale),
                ) {
                    Text(
                        stringResource(R.string.league_xp_value, standing.xp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (standing.isPlayer) scheme.primary else scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(entry: LeagueHistoryEntry) {
    val baltic = KalbukasTheme.colors
    val (outcomeText, container, content) =
        when (entry.outcome) {
            LeagueOutcome.PROMOTED -> {
                Triple(R.string.league_outcome_promoted, baltic.successContainer, baltic.onSuccessContainer)
            }

            LeagueOutcome.DEMOTED -> {
                Triple(
                    R.string.league_outcome_demoted,
                    MaterialTheme.colorScheme.errorContainer,
                    MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            LeagueOutcome.STAYED -> {
                Triple(
                    R.string.league_outcome_stayed,
                    MaterialTheme.colorScheme.surfaceContainerHigh,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource(R.string.league_history_row, entry.weekId, entry.tier, entry.rank, entry.playerXp),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TintedPill(text = stringResource(outcomeText), containerColor = container, contentColor = content)
        }
    }
}

@Composable
private fun TierChipRow(
    tier: LeagueTier,
    isCurrent: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isCurrent) scheme.primaryContainer else scheme.surface,
        border =
            BorderStroke(
                if (isCurrent) 1.5.dp else 1.dp,
                if (isCurrent) scheme.primary else scheme.outlineVariant,
            ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(34.dp)
                        .background(
                            if (isCurrent) scheme.primary else scheme.surfaceContainerHigh,
                            CircleShape,
                        ),
            ) {
                Text(
                    "${tier.tier}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCurrent) scheme.onPrimary else scheme.onSurfaceVariant,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(tier.name, style = MaterialTheme.typography.titleSmall)
                Text(tier.nameRu, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            if (isCurrent) {
                TintedPill(
                    text = stringResource(R.string.league_current),
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                )
            }
        }
    }
}

private fun BotArchetype.labelRes(): Int =
    when (this) {
        BotArchetype.SPRINTER -> R.string.league_archetype_sprinter
        BotArchetype.STEADY -> R.string.league_archetype_steady
        BotArchetype.NIGHT_OWL -> R.string.league_archetype_night_owl
        BotArchetype.WEEKEND_WARRIOR -> R.string.league_archetype_weekend
        BotArchetype.RIVAL -> R.string.league_archetype_rival
    }

private val previewSnapshot =
    LeagueSnapshot(
        currentTier = LeagueDefinition(2, "AZUOLO", "Ąžuolo lyga", "Дубовая", 30, 120),
        allTiers =
            listOf(
                LeagueTier(1, "GINTARO", "Gintaro lyga", "Янтарная"),
                LeagueTier(2, "AZUOLO", "Ąžuolo lyga", "Дубовая"),
            ),
        weekId = "2026-W51",
        weekEnd = Instant.parse("2026-12-20T23:59:59Z"),
        standings =
            listOf(
                LeagueStanding(1, "bot.0", "Jonas", "bear", false, BotArchetype.SPRINTER, 240, LeagueZone.PROMOTE),
                LeagueStanding(2, "player", "Ты", "kalbukas", true, null, 210, LeagueZone.PROMOTE),
                LeagueStanding(3, "bot.1", "Rūta", "stork", false, BotArchetype.RIVAL, 195, LeagueZone.PROMOTE),
                LeagueStanding(4, "bot.2", "Mantas", "lynx", false, BotArchetype.STEADY, 120, LeagueZone.STAY),
                LeagueStanding(5, "bot.3", "Eglė", "owl", false, BotArchetype.NIGHT_OWL, 40, LeagueZone.DEMOTE),
            ),
        playerRank = 2,
        playerXp = 210,
        promoteTop = 3,
        demoteBottom = 1,
        history = listOf(LeagueHistoryEntry("2026-W50", 1, 2, 180, LeagueOutcome.PROMOTED)),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun LeagueLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        LeagueScreen(LeagueUiState(false, previewSnapshot, Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()), {})
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun LeagueDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        LeagueScreen(LeagueUiState(false, previewSnapshot, Instant.parse("2026-12-19T12:00:00Z").toEpochMilli()), {})
    }
}
