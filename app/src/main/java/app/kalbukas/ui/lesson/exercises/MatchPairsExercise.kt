package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kalbukas.R
import app.kalbukas.domain.model.MatchKind
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Match pairs (SPEC.md §3.4 type 5): tap a Lithuanian card, then its pair. A wrong attempt flashes red and shakes,
 * marking that pair as a mistake; the exercise finishes by itself once every pair is found.
 */
@Composable
fun MatchPairsContent(
    current: CurrentExercise,
    exercise: MatchPairsExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    val sfx = LocalSoundEffects.current
    var left by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    var right by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    var matched by rememberSaveable(current.key) { mutableStateOf(emptyList<Int>()) }
    var mistakes by rememberSaveable(current.key) { mutableStateOf(emptyList<Int>()) }
    var flash by rememberSaveable(current.key) { mutableStateOf(emptyList<Int>()) }

    fun tryMatch() {
        val l = left ?: return
        val r = right ?: return
        if (l == r) {
            matched = matched + l
            haptics.confirm()
            if (matched.size == exercise.pairs.size) {
                env.actions.submitMatch(mistakes.toSet())
            } else {
                sfx.playCorrect()
            }
        } else {
            mistakes = (mistakes + l + r).distinct()
            flash = listOf(l, r)
            haptics.reject()
            sfx.playWrong()
        }
        left = null
        right = null
    }

    LaunchedEffect(flash) {
        if (flash.isNotEmpty()) {
            delay(FLASH_MS)
            flash = emptyList()
        }
    }

    ExerciseScaffold(
        instruction =
            stringResource(
                if (exercise.kind == MatchKind.WORD_CASE) {
                    R.string.exercise_match_word_case
                } else {
                    R.string.exercise_match_lt_ru
                },
            ),
        showCheck = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.leftOrder.forEach { index ->
                    val lt = exercise.pairs[index].first
                    PairCard(
                        text = env.prefs.display(lt),
                        state = cardState(index, left, matched, flash),
                        enabled = !env.locked && index !in matched,
                        onClick = {
                            if (right == null) haptics.tap()
                            left = index
                            if (env.prefs.autoplay) env.actions.speak(lt, false)
                            tryMatch()
                        },
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.order.forEach { index ->
                    PairCard(
                        text = exercise.pairs[index].second,
                        state = cardState(index, right, matched, flash),
                        enabled = !env.locked && index !in matched,
                        onClick = {
                            if (left == null) haptics.tap()
                            right = index
                            tryMatch()
                        },
                    )
                }
            }
        }
    }
}

private enum class CardState { IDLE, SELECTED, MATCHED, WRONG }

private fun cardState(
    index: Int,
    selected: Int?,
    matched: List<Int>,
    flash: List<Int>,
): CardState =
    when {
        index in matched -> CardState.MATCHED
        index in flash -> CardState.WRONG
        index == selected -> CardState.SELECTED
        else -> CardState.IDLE
    }

@Composable
private fun PairCard(
    text: String,
    state: CardState,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "pair-scale",
    )
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state) {
        if (state == CardState.WRONG) {
            listOf(-8f, 8f, -5f, 5f, 0f).forEach { target ->
                shake.animateTo(target, tween(SHAKE_STEP_MS))
            }
        } else if (shake.value != 0f) {
            shake.snapTo(0f)
        }
    }

    val border by animateColorAsState(
        targetValue =
            when (state) {
                CardState.IDLE -> scheme.outlineVariant
                CardState.SELECTED -> scheme.primary
                CardState.MATCHED -> baltic.success
                CardState.WRONG -> scheme.error
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "pair-border",
    )
    val background by animateColorAsState(
        targetValue =
            when (state) {
                CardState.IDLE -> scheme.surface
                CardState.SELECTED -> scheme.primaryContainer
                CardState.MATCHED -> baltic.successContainer
                CardState.WRONG -> scheme.errorContainer
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "pair-bg",
    )
    val textColor =
        when (state) {
            CardState.IDLE -> scheme.onSurface
            CardState.SELECTED -> scheme.onPrimaryContainer
            CardState.MATCHED -> baltic.onSuccessContainer
            CardState.WRONG -> scheme.onErrorContainer
        }
    val alpha by animateFloatAsState(
        targetValue = if (state == CardState.MATCHED) 0.58f else 1f,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "pair-alpha",
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (state == CardState.IDLE) 1.dp else 2.dp, border),
        color = background,
        shadowElevation = if (state == CardState.IDLE && !pressed) 1.dp else 0.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .scale(pressScale)
                .alpha(alpha)
                .semantics {
                    role = Role.Button
                    selected = state == CardState.SELECTED
                },
    ) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (state == CardState.MATCHED) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = baltic.success,
                    modifier = Modifier.align(Alignment.TopEnd).size(14.dp),
                )
            }
            Text(
                text = text,
                style =
                    MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Medium,
                        lineHeight = 20.sp,
                        hyphens = Hyphens.Auto,
                        lineBreak = LineBreak.Heading,
                    ),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

private const val FLASH_MS = 600L
private const val SHAKE_STEP_MS = 55
