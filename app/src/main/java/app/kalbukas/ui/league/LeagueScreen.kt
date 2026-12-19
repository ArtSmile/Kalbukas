package app.kalbukas.ui.league

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class LeagueViewModel
    @Inject
    constructor(curriculum: CurriculumRepository) : ViewModel() {
        val tiers: StateFlow<List<LeagueTier>> =
            curriculum
                .observeLeagueTiers()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    }

@Composable
fun LeagueScreenRoute(onOpenDuel: () -> Unit, viewModel: LeagueViewModel = hiltViewModel()) {
    val tiers by viewModel.tiers.collectAsStateWithLifecycle()
    // League simulation arrives in Phase 4; until then everybody starts in tier 1.
    LeagueScreen(tiers = tiers, currentTier = 1, onOpenDuel = onOpenDuel)
}

@Composable
fun LeagueScreen(tiers: List<LeagueTier>, currentTier: Int, onOpenDuel: () -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            ScreenHeader(stringResource(R.string.tab_league), subtitle = stringResource(R.string.league_subtitle))
        }
        items(tiers.sortedByDescending { it.tier }, key = { it.id }) { tier ->
            TierRow(tier, isCurrent = tier.tier == currentTier)
        }
        item {
            Button(onClick = onOpenDuel, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Icon(painterResource(R.drawable.ic_star), contentDescription = null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.league_duel))
            }
        }
    }
}

@Composable
private fun TierRow(tier: LeagueTier, isCurrent: Boolean) {
    val colors =
        if (isCurrent) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    val badgeColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    Card(colors = colors, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(40.dp)
                        .background(badgeColor, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_tab_league),
                    contentDescription = null,
                    tint =
                        if (isCurrent) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(tier.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    tier.nameRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                if (isCurrent) {
                    stringResource(R.string.league_current)
                } else {
                    stringResource(R.string.league_tier, tier.tier)
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
            )
        }
    }
}

private val previewTiers =
    listOf(
        LeagueTier(1, "GINTARO", "Gintaro lyga", "Янтарная"),
        LeagueTier(2, "AZUOLO", "Ąžuolo lyga", "Дубовая"),
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun LeagueLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LeagueScreen(previewTiers, 1, {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun LeagueDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LeagueScreen(previewTiers, 1, {}) }
}
