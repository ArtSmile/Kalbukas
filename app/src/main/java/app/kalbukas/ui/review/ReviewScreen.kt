package app.kalbukas.ui.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.DeckStats
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.theme.KalbukasTheme

@Composable
fun ReviewScreenRoute(
    onStartReview: () -> Unit,
    onOpenCase: (String) -> Unit,
    onMixedDrill: () -> Unit,
    viewModel: ReviewViewModel = hiltViewModel(),
) {
    val cases by viewModel.cases.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ReviewScreen(stats, cases, onStartReview, onOpenCase, onMixedDrill)
}

@Composable
fun ReviewScreen(
    stats: DeckStats?,
    cases: List<CaseInfo>,
    onStartReview: () -> Unit,
    onOpenCase: (String) -> Unit,
    onMixedDrill: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            ScreenHeader(stringResource(R.string.tab_review), subtitle = stringResource(R.string.review_subtitle))
        }
        item { DeckCard(stats, onStartReview) }
        item {
            Text(
                stringResource(R.string.review_case_lab),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
            )
        }
        item {
            Card(onClick = onMixedDrill, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painterResource(R.drawable.ic_play),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(stringResource(R.string.review_mixed_title), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.review_mixed_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
                }
            }
        }
        items(cases, key = { it.case.code }) { info ->
            CaseRow(info, onClick = { onOpenCase(info.case.code) })
        }
    }
}

@Composable
private fun DeckCard(
    stats: DeckStats?,
    onStartReview: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_tab_review),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Column(Modifier.padding(start = 16.dp)) {
                    Text(stringResource(R.string.review_fsrs_title), style = MaterialTheme.typography.titleMedium)
                    val body =
                        when {
                            stats == null -> {
                                ""
                            }

                            stats.total == 0 -> {
                                stringResource(R.string.review_deck_empty)
                            }

                            else -> {
                                stringResource(
                                    R.string.review_deck_stats,
                                    stats.due,
                                    stats.newAvailable,
                                    stats.total,
                                )
                            }
                        }
                    Text(
                        body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (stats != null && stats.total > 0) {
                if (stats.sessionSize > 0) {
                    Button(onClick = onStartReview, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                        Text(stringResource(R.string.review_start, minOf(stats.sessionSize, SESSION_LIMIT)))
                    }
                } else {
                    Text(
                        stringResource(R.string.review_all_done),
                        style = MaterialTheme.typography.bodyMedium,
                        color = KalbukasTheme.colors.success,
                    )
                }
            }
        }
    }
}

private const val SESSION_LIMIT = 20

@Composable
private fun CaseRow(info: CaseInfo, onClick: () -> Unit) {
    val color = KalbukasTheme.colors.case(info.case)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).background(color, CircleShape),
        ) {
            Text(
                info.name.take(1),
                color = MaterialTheme.colorScheme.surface,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Column(Modifier.weight(1f).padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(info.name, style = MaterialTheme.typography.titleMedium, color = color)
            Text(
                "${info.nameRu} · ${info.questions.joinToString(" ")}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            pluralStringResource(R.plurals.review_drill_count, info.drillCount, info.drillCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun previewCase(case: GrammaticalCase, name: String, nameRu: String, question: String, drills: Int) =
    CaseInfo(case, name, nameRu, listOf(question), emptyList(), emptyList(), drills)

private val previewCases =
    listOf(
        previewCase(GrammaticalCase.NOMINATIVE, "Vardininkas", "Именительный", "kas?", 5),
        previewCase(GrammaticalCase.LOCATIVE, "Vietininkas", "Местный", "kur?", 6),
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun ReviewLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { ReviewScreen(DeckStats(12, 5, 40), previewCases, {}, {}, {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ReviewDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { ReviewScreen(DeckStats(0, 0, 0), previewCases, {}, {}, {}) }
}
