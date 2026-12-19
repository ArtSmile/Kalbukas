package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.MatchKind
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.delay

/**
 * Match pairs (SPEC.md §3.4 type 5): tap a Lithuanian card, then its pair. A wrong attempt flashes red and marks
 * that pair as a mistake; the exercise finishes by itself once every pair is found.
 */
@Composable
fun MatchPairsContent(
    current: CurrentExercise,
    exercise: MatchPairsExercise,
    env: ExerciseEnv,
) {
    val haptics = LocalHapticFeedback.current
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
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            if (matched.size == exercise.pairs.size) env.actions.submitMatch(mistakes.toSet())
        } else {
            mistakes = (mistakes + l + r).distinct()
            flash = listOf(l, r)
            haptics.performHapticFeedback(HapticFeedbackType.Reject)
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
                if (exercise.kind ==
                    MatchKind.WORD_CASE
                ) {
                    R.string.exercise_match_word_case
                } else {
                    R.string.exercise_match_lt_ru
                },
            ),
        showCheck = false,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.leftOrder.forEach { index ->
                    val lt = exercise.pairs[index].first
                    PairCard(
                        text = env.prefs.display(lt),
                        state = cardState(index, left, matched, flash),
                        enabled = !env.locked && index !in matched,
                        onClick = {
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
    val colors = MaterialTheme.colorScheme
    val border by animateColorAsState(
        when (state) {
            CardState.IDLE -> colors.outlineVariant
            CardState.SELECTED -> colors.primary
            CardState.MATCHED -> KalbukasTheme.colors.success
            CardState.WRONG -> colors.error
        },
        label = "pair-border",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (state == CardState.IDLE) 1.dp else 2.dp, border),
        color = if (state == CardState.SELECTED) colors.primaryContainer else colors.surface,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .alpha(if (state == CardState.MATCHED) 0.45f else 1f)
                .semantics {
                    role = Role.Button
                    selected = state == CardState.SELECTED
                },
    ) {
        Box(Modifier.padding(horizontal = 12.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        }
    }
}

private const val FLASH_MS = 600L
