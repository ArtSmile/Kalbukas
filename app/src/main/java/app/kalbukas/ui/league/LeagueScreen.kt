package app.kalbukas.ui.league

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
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
        items(snapshot.standings, key = { it.memberId }) { standing ->
            StandingRow(standing)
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
    val bg =
        when (entry.outcome) {
            LeagueOutcome.PROMOTED -> baltic.successContainer
            LeagueOutcome.DEMOTED -> MaterialTheme.colorScheme.errorContainer
            LeagueOutcome.STAYED -> MaterialTheme.colorScheme.secondaryContainer
        }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = bg,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.league_finalized_title, entry.weekId),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                stringResource(R.string.league_finalized_body, entry.rank, entry.playerXp, outcomeText),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (rewardGintarai > 0) {
                Text(
                    stringResource(R.string.league_finalized_reward, rewardGintarai),
                    style = MaterialTheme.typography.labelLarge,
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
    Surface(
        shape = MaterialTheme.shapes.large,
        color = baltic.unitBanner,
        contentColor = baltic.onUnitBanner,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp).background(scheme.primary, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_tab_league),
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(snapshot.currentTier.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${snapshot.currentTier.nameRu} · #${snapshot.playerRank} · ${snapshot.playerXp} XP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = baltic.onUnitBanner.copy(alpha = 0.88f),
                    )
                }
            }
            Text(
                timerText,
                style = MaterialTheme.typography.labelMedium,
                color = baltic.onUnitBanner.copy(alpha = 0.85f),
            )
            Button(
                onClick = onOpenDuel,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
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
private fun StandingRow(standing: LeagueStanding) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val zoneColor =
        when (standing.zone) {
            LeagueZone.PROMOTE -> baltic.success
            LeagueZone.DEMOTE -> scheme.error
            LeagueZone.STAY -> scheme.outlineVariant
        }
    val container = if (standing.isPlayer) scheme.primaryContainer else scheme.surface
    val border = if (standing.isPlayer) scheme.primary else scheme.outlineVariant

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = container,
        border = BorderStroke(if (standing.isPlayer) 1.5.dp else 1.dp, border),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(30.dp).background(zoneColor.copy(alpha = 0.2f), CircleShape),
            ) {
                Text(
                    "${standing.rank}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (standing.zone == LeagueZone.STAY) scheme.onSurfaceVariant else zoneColor,
                )
            }
            Column(Modifier.weight(1f)) {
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
            Text(
                stringResource(R.string.league_xp_value, standing.xp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (standing.isPlayer) scheme.primary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HistoryRow(entry: LeagueHistoryEntry) {
    val outcomeText =
        stringResource(
            when (entry.outcome) {
                LeagueOutcome.PROMOTED -> R.string.league_outcome_promoted
                LeagueOutcome.STAYED -> R.string.league_outcome_stayed
                LeagueOutcome.DEMOTED -> R.string.league_outcome_demoted
            },
        )
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.league_history_row, entry.weekId, entry.tier, entry.rank, entry.playerXp),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TintedPill(text = outcomeText)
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
        border = BorderStroke(1.dp, if (isCurrent) scheme.primary else scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "${tier.tier}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) scheme.primary else scheme.onSurfaceVariant,
            )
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
        currentTier = LeagueDefinition(1, "GINTARO", "Gintaro lyga", "Янтарная", 20, 90),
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
            ),
        playerRank = 2,
        playerXp = 210,
        promoteTop = 5,
        demoteBottom = 3,
        history = listOf(LeagueHistoryEntry("2026-W50", 1, 6, 120, LeagueOutcome.STAYED)),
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
