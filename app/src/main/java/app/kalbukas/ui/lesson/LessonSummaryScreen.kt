package app.kalbukas.ui.lesson

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.engine.lesson.XpBreakdown
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.DailyQuest
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/** Triumph screen after a session (SPEC.md §6.2): Baltic crest, counted-up XP, breakdown, light confetti. */
@Composable
fun LessonSummaryScreen(
    summary: SessionSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    newCards: Int = 0,
    leagueRank: Int? = null,
    leagueTierName: String? = null,
    quests: List<DailyQuest> = emptyList(),
) {
    val haptics = rememberKalbukasHaptics()
    val crestScale = remember { Animatable(0.55f) }
    val contentReveal = remember { Animatable(0f) }
    val xp = remember { Animatable(0f) }
    val confetti = remember { Animatable(0f) }

    LaunchedEffect(summary) {
        haptics.confirm()
        launch { crestScale.animateTo(1f, KalbukasMotion.snappySpring()) }
        launch {
            delay(KalbukasMotion.STAGGER_MS.toLong())
            contentReveal.animateTo(1f, tween(KalbukasMotion.LONG_MS, easing = KalbukasMotion.EmphasizedDecel))
        }
        launch {
            delay(KalbukasMotion.STAGGER_MS.toLong())
            xp.animateTo(
                summary.xp.total.toFloat(),
                tween(KalbukasMotion.COUNT_UP_MS, easing = KalbukasMotion.EmphasizedDecel),
            )
        }
        launch {
            confetti.animateTo(1f, tween(KalbukasMotion.CONFETTI_MS, easing = LinearEasing))
        }
    }

    val title =
        when {
            summary.mode == SessionMode.MISTAKES -> R.string.summary_title_mistakes
            summary.mode == SessionMode.DRILL -> R.string.summary_title_drill
            summary.perfect -> R.string.summary_title_perfect
            else -> R.string.summary_title_lesson
        }

    Box(modifier.fillMaxSize()) {
        BalticConfetti(progress = confetti.value, modifier = Modifier.fillMaxSize())
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(116.dp),
            ) {
                TriumphCrest(
                    perfect = summary.perfect && summary.mode == SessionMode.LESSON,
                    modifier = Modifier.scale(crestScale.value),
                )
            }
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Text(
                    text = stringResource(R.string.summary_xp, xp.value.roundToInt()),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .alpha(contentReveal.value)
                        .graphicsLayer { translationY = (1f - contentReveal.value) * 28f },
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                StatsRow(summary)
                BreakdownCard(summary)
                if (newCards > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.summary_new_cards, newCards, newCards),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (leagueRank != null && leagueTierName != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_tab_league),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = stringResource(R.string.summary_league_place, leagueRank, leagueTierName),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (quests.isNotEmpty()) {
                    SummaryQuestsCard(quests)
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        haptics.tap()
                        onDone()
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.summary_done), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun TriumphCrest(
    perfect: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val outer = if (perfect) scheme.primaryContainer else baltic.successContainer
    val inner = if (perfect) scheme.primary else baltic.success
    val iconTint = if (perfect) scheme.onPrimary else baltic.onSuccess
    val iconRes = if (perfect) R.drawable.ic_star else R.drawable.ic_check

    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(100.dp)
                .background(outer, CircleShape)
                .border(2.dp, inner.copy(alpha = 0.4f), CircleShape),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(72.dp).background(inner, CircleShape),
        ) {
            Icon(
                painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}

@Composable
private fun StatsRow(summary: SessionSummary) {
    val baltic = KalbukasTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (summary.mode != SessionMode.MISTAKES) {
            StatCard(
                label = stringResource(R.string.summary_accuracy),
                value = "${(summary.accuracy * PERCENT).roundToInt()}%",
                iconRes = R.drawable.ic_check,
                accent = baltic.success,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.summary_combo),
                value = "${summary.maxCombo}",
                iconRes = R.drawable.ic_flame,
                accent = baltic.streak,
                modifier = Modifier.weight(1f),
            )
            if (summary.mode == SessionMode.LESSON) {
                StatCard(
                    label = stringResource(R.string.summary_gintarai),
                    value = "+${summary.gintarai}",
                    iconRes = R.drawable.ic_star,
                    accent = baltic.gintarai,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            StatCard(
                label = stringResource(R.string.summary_fixed),
                value = "${summary.fixedExerciseIds.size}",
                iconRes = R.drawable.ic_check,
                accent = baltic.success,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.summary_combo),
                value = "${summary.maxCombo}",
                iconRes = R.drawable.ic_flame,
                accent = baltic.streak,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    iconRes: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(30.dp).background(accent.copy(alpha = 0.14f), CircleShape),
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BreakdownCard(summary: SessionSummary) {
    val xp = summary.xp
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (summary.mode == SessionMode.LESSON) {
                BreakdownLine(stringResource(R.string.summary_breakdown_base), "+${xp.base} XP")
                if (xp.perfectBonus > 0) {
                    BreakdownLine(stringResource(R.string.summary_breakdown_perfect), "+${xp.perfectBonus} XP")
                }
                if (xp.combo > 0) {
                    BreakdownLine(stringResource(R.string.summary_breakdown_combo), "+${xp.combo} XP")
                }
            } else if (summary.mode == SessionMode.DRILL) {
                BreakdownLine(stringResource(R.string.summary_breakdown_drill), "+${xp.base} XP")
            } else {
                BreakdownLine(stringResource(R.string.summary_breakdown_mistakes), "+${xp.base} XP")
            }
            if (xp.multiplier != 1.0) {
                BreakdownLine(
                    label =
                        stringResource(
                            R.string.summary_breakdown_multiplier,
                            String.format(Locale.ROOT, "%.2f", xp.multiplier),
                        ),
                    value = "×${String.format(Locale.ROOT, "%.2f", xp.multiplier)}",
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 2.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.summary_breakdown_total),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.summary_xp, xp.total),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun SummaryQuestsCard(quests: List<DailyQuest>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.quests_title), style = MaterialTheme.typography.titleSmall)
            quests.forEach { quest ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        quest.titleRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${quest.progress}/${quest.target}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color =
                            if (quest.completed) {
                                KalbukasTheme.colors.success
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownLine(
    label: String,
    value: String,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            Modifier.weight(1f).padding(end = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Light Baltic Canvas confetti (amber diamonds, pine dots, linen ribbons), zero external libraries. */
@Composable
private fun BalticConfetti(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors =
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.tertiary,
            KalbukasTheme.colors.success,
            KalbukasTheme.colors.streak,
        )
    val pieces =
        remember {
            val rng = SplitMix64(CONFETTI_SEED)
            List(PIECES) {
                ConfettiPiece(
                    x = rng.nextDouble().toFloat(),
                    delay = rng.nextDouble().toFloat() * MAX_DELAY,
                    speed = SPEED_MIN + rng.nextDouble().toFloat() * SPEED_RANGE,
                    drift = (rng.nextDouble().toFloat() - 0.5f) * DRIFT,
                    spin = rng.nextDouble().toFloat() * FULL_TURN * 2,
                    color = rng.nextInt(colors.size),
                    shape = ConfettiShape.entries[rng.nextInt(ConfettiShape.entries.size)],
                    scale = 0.75f + rng.nextDouble().toFloat() * 0.55f,
                )
            }
        }
    if (progress <= 0f || progress >= 1f) return
    Canvas(modifier) {
        pieces.forEach { p ->
            val t = ((progress - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEach
            val x = (p.x + p.drift * t) * size.width
            val y = -PIECE_SIZE + t * p.speed * size.height
            val color = colors[p.color].copy(alpha = (1f - t * t) * 0.85f)
            val s = PIECE_SIZE * p.scale
            rotate(p.spin * t, pivot = Offset(x, y)) {
                when (p.shape) {
                    ConfettiShape.RIBBON -> {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x - s / 2f, y - s * 0.25f),
                            size = Size(s, s * 0.48f),
                            cornerRadius = CornerRadius(s * 0.2f, s * 0.2f),
                        )
                    }

                    ConfettiShape.DIAMOND -> {
                        val half = s * 0.45f
                        val diamond =
                            Path().apply {
                                moveTo(x, y - half)
                                lineTo(x + half * 0.7f, y)
                                lineTo(x, y + half)
                                lineTo(x - half * 0.7f, y)
                                close()
                            }
                        drawPath(diamond, color = color)
                    }

                    ConfettiShape.DOT -> {
                        drawCircle(color = color, radius = s * 0.26f, center = Offset(x, y))
                    }
                }
            }
        }
    }
}

private enum class ConfettiShape { RIBBON, DIAMOND, DOT }

private data class ConfettiPiece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val drift: Float,
    val spin: Float,
    val color: Int,
    val shape: ConfettiShape,
    val scale: Float,
)

private const val CONFETTI_SEED = 2026L
private const val PIECES = 64
private const val MAX_DELAY = 0.35f
private const val SPEED_MIN = 0.7f
private const val SPEED_RANGE = 0.55f
private const val DRIFT = 0.26f
private const val FULL_TURN = 360f
private const val PIECE_SIZE = 18f
private const val PERCENT = 100

private val previewSummary =
    SessionSummary(
        mode = SessionMode.LESSON,
        xp = XpBreakdown(15, 5, 4, 1.0, 24),
        gintarai = 10,
        accuracy = 1f,
        perfect = true,
        firstTryCorrect = 12,
        graded = 12,
        maxCombo = 12,
        heartsLeft = null,
        fixedExerciseIds = emptySet(),
        wrongExerciseIds = emptySet(),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun SummaryLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LessonSummaryScreen(previewSummary, onDone = {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun SummaryDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LessonSummaryScreen(previewSummary, onDone = {}) }
}
