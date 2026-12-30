package app.kalbukas.ui.review

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import app.kalbukas.ui.components.BannerActionButton
import app.kalbukas.ui.components.CaseSpectrumDots
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.StageCompactPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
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
    val haptics = rememberKalbukasHaptics()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    ReviewScreen(
        stats = stats,
        cases = cases,
        onStartReview = {
            haptics.tap()
            onStartReview()
        },
        onOpenCase = {
            haptics.tap()
            onOpenCase(it)
        },
        onMixedDrill = {
            haptics.tap()
            onMixedDrill()
        },
    )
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
    val listState = rememberLazyListState()
    val collapseFraction by rememberStageCollapseFraction(listState)
    var headerHeight by remember { mutableStateOf(256.dp) }
    val baltic = KalbukasTheme.colors

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp + LocalBottomBarPadding.current),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "header-spacer") {
                Spacer(Modifier.height(headerHeight))
            }
            item(key = "caselab-header") {
                Text(
                    stringResource(R.string.review_case_lab),
                    style = MaterialTheme.typography.titleLarge,
                    modifier =
                        Modifier
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = 8.dp,
                                bottom = 2.dp,
                            ).semantics { heading() },
                )
            }
            item(key = "mixed-drill") {
                MixedDrillCard(onMixedDrill)
            }
            itemsIndexed(cases, key = { _, info -> info.case.code }) { _, info ->
                CaseRow(info, onClick = { onOpenCase(info.case.code) })
            }
        }
        KalbukasStageHeader(
            title = stringResource(R.string.review_fsrs_title),
            collapseFraction = collapseFraction,
            onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
            topTrailingCompact =
                if (stats != null && stats.sessionSize > 0) {
                    {
                        StageCompactPill(
                            text = "${minOf(stats.sessionSize, SESSION_LIMIT)}",
                            iconRes = R.drawable.ic_play,
                            darkFill = true,
                            onClick = onStartReview,
                        )
                    }
                } else {
                    null
                },
            expandedBody = {
                ReviewStageBody(stats = stats, baltic = baltic, onStartReview = onStartReview)
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun ReviewStageBody(
    stats: DeckStats?,
    baltic: app.kalbukas.ui.theme.KalbukasColors,
    onStartReview: () -> Unit,
) {
    val contentColor = baltic.onUnitBanner
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (stats != null && stats.total == 0) {
            Text(
                stringResource(R.string.review_deck_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.88f),
            )
        }
        if (stats != null && stats.total > 0) {
            val statsDescription =
                stringResource(R.string.review_deck_stats, stats.due, stats.newAvailable, stats.total)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) { contentDescription = statsDescription },
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DeckMetricTile(
                    value = "${stats.due}",
                    label = stringResource(R.string.review_stat_due),
                    accent = if (stats.due > 0) baltic.bannerAccent else contentColor,
                    modifier = Modifier.weight(1f),
                )
                DeckMetricTile(
                    value = "${stats.newAvailable}",
                    label = stringResource(R.string.review_stat_new),
                    accent = contentColor,
                    modifier = Modifier.weight(1f),
                )
                DeckMetricTile(
                    value = "${stats.total}",
                    label = stringResource(R.string.review_stat_total),
                    accent = contentColor,
                    modifier = Modifier.weight(1f),
                )
            }
            if (stats.sessionSize > 0) {
                BannerActionButton(
                    onClick = onStartReview,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(painterResource(R.drawable.ic_play), contentDescription = null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.review_start, minOf(stats.sessionSize, SESSION_LIMIT)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = contentColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, contentColor.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = baltic.pillGreenBg,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            stringResource(R.string.review_all_done),
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckMetricTile(
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val tokens = KalbukasTheme.colors
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = tokens.onUnitBanner.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tokens.onUnitBanner.copy(alpha = 0.28f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tokens.onUnitBanner.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MixedDrillCard(onMixedDrill: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    KalbukasCard(
        onClick = onMixedDrill,
        containerColor = tokens.grayCardBg,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(46.dp).background(tokens.pillInkBg, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    tint = tokens.pillInkFg,
                    modifier = Modifier.size(24.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.review_mixed_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.review_mixed_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                CaseSpectrumDots()
            }
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = scheme.onSurface,
            )
        }
    }
}

private const val SESSION_LIMIT = 20

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaseRow(
    info: CaseInfo,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val caseColor = KalbukasTheme.colors.case(info.case)
    KalbukasCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        info.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = caseColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (info.questions.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = caseColor.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = info.questions.joinToString(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = caseColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    info.nameRu,
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    pluralStringResource(R.plurals.review_drill_count, info.drillCount, info.drillCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
                Icon(
                    painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun previewCase(
    case: GrammaticalCase,
    name: String,
    nameRu: String,
    questions: List<String>,
    drills: Int,
) = CaseInfo(case, name, nameRu, questions, emptyList(), emptyList(), drills)

private val previewCases =
    listOf(
        previewCase(GrammaticalCase.NOMINATIVE, "Vardininkas", "Именительный", listOf("kas?"), 5),
        previewCase(GrammaticalCase.GENITIVE, "Kilmininkas", "Родительный", listOf("ko?", "kieno?"), 6),
        previewCase(GrammaticalCase.LOCATIVE, "Vietininkas", "Местный", listOf("kur?", "kame?"), 6),
        previewCase(GrammaticalCase.VOCATIVE, "Šauksmininkas", "Звательный", emptyList(), 4),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun ReviewLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { ReviewScreen(DeckStats(12, 5, 40), previewCases, {}, {}, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun ReviewDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { ReviewScreen(DeckStats(0, 0, 24), previewCases, {}, {}, {}) }
}
