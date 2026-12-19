package app.kalbukas.ui.lesson

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.engine.lesson.SessionMode
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.engine.lesson.XpBreakdown
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasTheme
import java.util.Locale
import kotlin.math.roundToInt

/** Triumph screen after a session (SPEC.md §6.2): counted-up XP, breakdown, light confetti. */
@Composable
fun LessonSummaryScreen(
    summary: SessionSummary,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val xp = remember { Animatable(0f) }
    val confetti = remember { Animatable(0f) }
    LaunchedEffect(summary) {
        xp.animateTo(summary.xp.total.toFloat(), tween(COUNT_UP_MS))
    }
    LaunchedEffect(summary) {
        confetti.animateTo(1f, tween(CONFETTI_MS, easing = LinearEasing))
    }
    val title =
        when {
            summary.mode == SessionMode.MISTAKES -> R.string.summary_title_mistakes
            summary.perfect -> R.string.summary_title_perfect
            else -> R.string.summary_title_lesson
        }
    Box(modifier.fillMaxSize()) {
        Confetti(progress = confetti.value, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                stringResource(title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.summary_xp, xp.value.roundToInt()),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (summary.mode == SessionMode.LESSON) {
                    Stat(stringResource(R.string.summary_accuracy), "${(summary.accuracy * PERCENT).roundToInt()}%")
                    Stat(stringResource(R.string.summary_combo), "${summary.maxCombo}")
                    Stat(stringResource(R.string.summary_gintarai), "+${summary.gintarai}")
                } else {
                    Stat(stringResource(R.string.summary_fixed), "${summary.fixedExerciseIds.size}")
                    Stat(stringResource(R.string.summary_combo), "${summary.maxCombo}")
                }
            }
            Breakdown(summary)
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(stringResource(R.string.summary_done), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun Stat(
    label: String,
    value: String,
) {
    Card {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
private fun Breakdown(summary: SessionSummary) {
    val xp = summary.xp
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (summary.mode == SessionMode.LESSON) {
                Line(stringResource(R.string.summary_breakdown_base), xp.base)
                if (xp.perfectBonus > 0) Line(stringResource(R.string.summary_breakdown_perfect), xp.perfectBonus)
                if (xp.combo > 0) Line(stringResource(R.string.summary_breakdown_combo), xp.combo)
            } else {
                Line(stringResource(R.string.summary_breakdown_mistakes), xp.base)
            }
            if (xp.multiplier != 1.0) {
                Text(
                    stringResource(
                        R.string.summary_breakdown_multiplier,
                        String.format(Locale.ROOT, "%.2f", xp.multiplier),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Line(
    label: String,
    value: Int,
) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text("+$value XP", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}

/** Light Canvas confetti, no third-party library; seeded so it falls the same way every time. */
@Composable
private fun Confetti(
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
            rotate(p.spin * t, pivot = Offset(x, y)) {
                drawRect(
                    color = colors[p.color].copy(alpha = 1f - t * t),
                    topLeft = Offset(x, y),
                    size = Size(PIECE_SIZE, PIECE_SIZE * 0.5f),
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float,
    val delay: Float,
    val speed: Float,
    val drift: Float,
    val spin: Float,
    val color: Int,
)

private const val COUNT_UP_MS = 900
private const val CONFETTI_MS = 2_600
private const val CONFETTI_SEED = 2026L
private const val PIECES = 70
private const val MAX_DELAY = 0.35f
private const val SPEED_MIN = 0.7f
private const val SPEED_RANGE = 0.6f
private const val DRIFT = 0.3f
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

@Preview(name = "Light")
@Composable
private fun SummaryLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LessonSummaryScreen(previewSummary, onDone = {}) }
}

@Preview(name = "Dark")
@Composable
private fun SummaryDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LessonSummaryScreen(previewSummary, onDone = {}) }
}
