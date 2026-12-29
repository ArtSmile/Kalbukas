package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/**
 * Match pairs (SPEC.md §3.4 type 5): link every Lithuanian card with its Russian pair first, then tap "Проверить".
 * Linked pairs show matching numbered badges; correctness is evaluated only after submission.
 */
@Composable
fun MatchPairsContent(
    current: CurrentExercise,
    exercise: MatchPairsExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    var selectedLeft by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    var selectedRight by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    var linkedLefts by rememberSaveable(current.key) { mutableStateOf(emptyList<Int>()) }
    var linkedRights by rememberSaveable(current.key) { mutableStateOf(emptyList<Int>()) }
    var submitted by rememberSaveable(current.key) { mutableStateOf(false) }

    fun link(
        l: Int,
        r: Int,
    ) {
        val keep = linkedLefts.indices.filter { linkedLefts[it] != l && linkedRights[it] != r }
        linkedLefts = keep.map { linkedLefts[it] } + l
        linkedRights = keep.map { linkedRights[it] } + r
        selectedLeft = null
        selectedRight = null
    }

    fun unlinkAt(slot: Int) {
        if (slot !in linkedLefts.indices) return
        linkedLefts = linkedLefts.filterIndexed { i, _ -> i != slot }
        linkedRights = linkedRights.filterIndexed { i, _ -> i != slot }
    }

    val isChecked = env.locked || submitted
    val pairColors = KalbukasTheme.colors.speakerColors

    ExerciseScaffold(
        instruction = stringResource(R.string.exercise_match_lt_ru),
        showCheck = true,
        checkEnabled = !env.locked && linkedLefts.size == exercise.pairs.size,
        onCheck = {
            submitted = true
            val mismatches =
                linkedLefts.indices
                    .filter { linkedLefts[it] != linkedRights[it] }
                    .flatMap { listOf(linkedLefts[it], linkedRights[it]) }
                    .toSet()
            env.actions.submitMatch(mismatches)
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.leftOrder.forEach { index ->
                    val lt = exercise.pairs[index].first
                    val slot = linkedLefts.indexOf(index).takeIf { it >= 0 }
                    val isMatch = slot != null && linkedLefts[slot] == linkedRights[slot]
                    val state = resolveCardState(index == selectedLeft, slot, isMatch, isChecked)
                    val accent = slot?.let { pairColors[it % pairColors.size] }
                    PairCard(
                        text = env.prefs.display(lt),
                        state = state,
                        pairNumber = slot?.plus(1),
                        pairAccent = accent,
                        enabled = !env.locked,
                        onClick = {
                            haptics.tap()
                            if (env.prefs.autoplay) env.actions.speak(lt, false)
                            val r = selectedRight
                            when {
                                r != null -> link(index, r)
                                slot != null -> unlinkAt(slot)
                                else -> selectedLeft = if (selectedLeft == index) null else index
                            }
                        },
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                current.order.forEach { index ->
                    val slot = linkedRights.indexOf(index).takeIf { it >= 0 }
                    val isMatch = slot != null && linkedLefts[slot] == linkedRights[slot]
                    val state = resolveCardState(index == selectedRight, slot, isMatch, isChecked)
                    val accent = slot?.let { pairColors[it % pairColors.size] }
                    PairCard(
                        text = exercise.pairs[index].second,
                        state = state,
                        pairNumber = slot?.plus(1),
                        pairAccent = accent,
                        enabled = !env.locked,
                        onClick = {
                            haptics.tap()
                            val l = selectedLeft
                            when {
                                l != null -> link(l, index)
                                slot != null -> unlinkAt(slot)
                                else -> selectedRight = if (selectedRight == index) null else index
                            }
                        },
                    )
                }
            }
        }
    }
}

private enum class CardState { IDLE, SELECTED, LINKED, CORRECT, WRONG }

private fun resolveCardState(
    isSelected: Boolean,
    pairSlot: Int?,
    isMatch: Boolean,
    isChecked: Boolean,
): CardState =
    when {
        isChecked && pairSlot != null -> if (isMatch) CardState.CORRECT else CardState.WRONG
        isSelected -> CardState.SELECTED
        pairSlot != null -> CardState.LINKED
        else -> CardState.IDLE
    }

@Composable
private fun PairCard(
    text: String,
    state: CardState,
    pairNumber: Int?,
    pairAccent: Color?,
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

    val linkColor = pairAccent ?: scheme.primary
    val border by animateColorAsState(
        targetValue =
            when (state) {
                CardState.IDLE -> scheme.outlineVariant
                CardState.SELECTED -> scheme.primary
                CardState.LINKED -> linkColor.copy(alpha = 0.72f)
                CardState.CORRECT -> baltic.success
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
                CardState.LINKED -> linkColor.copy(alpha = 0.13f)
                CardState.CORRECT -> baltic.successContainer
                CardState.WRONG -> scheme.errorContainer
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "pair-bg",
    )
    val textColor =
        when (state) {
            CardState.IDLE, CardState.LINKED -> scheme.onSurface
            CardState.SELECTED -> scheme.onPrimaryContainer
            CardState.CORRECT -> baltic.onSuccessContainer
            CardState.WRONG -> scheme.onErrorContainer
        }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (state == CardState.IDLE) 1.dp else 1.5.dp, border),
        color = background,
        shadowElevation = if (state == CardState.IDLE && !pressed) 1.dp else 0.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 60.dp)
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .scale(pressScale)
                .semantics {
                    role = Role.Button
                    selected = state == CardState.SELECTED
                },
    ) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            when {
                state == CardState.CORRECT -> {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = baltic.success,
                        modifier = Modifier.align(Alignment.TopEnd).size(14.dp),
                    )
                }

                pairNumber != null && (state == CardState.LINKED || state == CardState.WRONG) -> {
                    val badgeColor = if (state == CardState.WRONG) scheme.error else linkColor
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .align(Alignment.TopEnd)
                                .size(20.dp)
                                .background(badgeColor.copy(alpha = 0.20f), CircleShape),
                    ) {
                        Text(
                            text = "$pairNumber",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            maxLines = 1,
                        )
                    }
                }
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
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

private const val SHAKE_STEP_MS = 55
