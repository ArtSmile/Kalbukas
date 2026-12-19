package app.kalbukas.ui.review

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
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
import app.kalbukas.ui.components.CaseSpectrumDots
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import app.kalbukas.ui.theme.ModernUi.drawCvWaveAccents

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
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") {
            ScreenHeader(stringResource(R.string.tab_review), subtitle = stringResource(R.string.review_subtitle))
        }
        item(key = "deck") {
            DeckCard(stats, onStartReview)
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
                            top = 14.dp,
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
}

@Composable
private fun DeckCard(
    stats: DeckStats?,
    onStartReview: () -> Unit,
) {
    val baltic = KalbukasTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = MaterialTheme.shapes.large,
        color = baltic.unitBanner,
        contentColor = baltic.onUnitBanner,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawCvWaveAccents(
                        color1 = baltic.onUnitBanner.copy(alpha = 0.06f),
                        color2 = baltic.bannerAccent.copy(alpha = 0.14f),
                        color3 = baltic.cvPurple.copy(alpha = 0.12f),
                    ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(50.dp).background(baltic.bannerAccent, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_tab_review),
                        contentDescription = null,
                        tint = baltic.pillYellowFg,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.review_fsrs_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = baltic.onUnitBanner,
                    )
                    if (stats != null && stats.total == 0) {
                        Text(
                            stringResource(R.string.review_deck_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = baltic.onUnitBanner.copy(alpha = 0.85f),
                        )
                    }
                }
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
                        accent = baltic.bannerAccent,
                        modifier = Modifier.weight(1f),
                    )
                    DeckMetricTile(
                        value = "${stats.newAvailable}",
                        label = stringResource(R.string.review_stat_new),
                        accent = baltic.onUnitBanner,
                        modifier = Modifier.weight(1f),
                    )
                    DeckMetricTile(
                        value = "${stats.total}",
                        label = stringResource(R.string.review_stat_total),
                        accent = baltic.onUnitBanner,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (stats.sessionSize > 0) {
                    Button(
                        onClick = onStartReview,
                        shape = ModernUi.pillButtonShape(),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = baltic.bannerActionBg,
                                contentColor = baltic.bannerActionFg,
                            ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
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
                        color = baltic.onUnitBanner.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, baltic.onUnitBanner.copy(alpha = 0.28f)),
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
                                color = baltic.onUnitBanner,
                            )
                        }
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "mixed-drill-scale",
    )
    Surface(
        onClick = onMixedDrill,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        color = tokens.grayCardBg,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).scale(scale),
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
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.98f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "case-row-scale-${info.case.code}",
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).scale(scale),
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
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(10.dp).background(caseColor, CircleShape))
                        Text(
                            info.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = caseColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (info.questions.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = caseColor.copy(alpha = 0.12f),
                        ) {
                            Text(
                                text = info.questions.joinToString(", "),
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
                    modifier = Modifier.padding(start = 18.dp),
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

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ReviewDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { ReviewScreen(DeckStats(0, 0, 24), previewCases, {}, {}, {}) }
}
