package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Situation
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.CaseTagPill
import app.kalbukas.ui.components.grammaticalCaseFromTag
import app.kalbukas.ui.components.lithuanianName
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.russianName
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/** Cloze with options (SPEC.md §3.4 type 3): pick the right form for the gap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClozeChoiceContent(
    current: CurrentExercise,
    exercise: ClozeExercise,
    env: ExerciseEnv,
) {
    val options = exercise.options.orEmpty()
    val haptics = rememberKalbukasHaptics()
    var selected by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    ExerciseScaffold(
        instruction =
            stringResource(
                if (exercise.isEndingGap) R.string.exercise_cloze_ending_choice else R.string.exercise_cloze,
            ),
        checkEnabled = selected != null && !env.locked,
        showCheck = !env.locked,
        onCheck = { selected?.let { env.actions.submitText(options[it]) } },
    ) {
        PromptCard {
            grammaticalCaseFromTag(exercise.grammarTag)?.let { grammaticalCase ->
                CaseTagPill(
                    case = grammaticalCase,
                    label = "${grammaticalCase.lithuanianName()} · ${grammaticalCase.russianName()}",
                )
            }
            ClozeSentence(exercise, filled = selected?.let { options[it] }, env = env)
            Text(
                exercise.ru,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            exercise.hint?.let {
                Text(
                    stringResource(R.string.exercise_hint, it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            current.order.forEach { index ->
                val option = options[index]
                val chipLabel = if (exercise.isEndingGap) "-$option" else option
                val status =
                    when {
                        !env.locked -> ChoiceStatus.NEUTRAL
                        option in exercise.accepted -> ChoiceStatus.CORRECT
                        selected == index -> ChoiceStatus.WRONG
                        else -> ChoiceStatus.NEUTRAL
                    }
                ChoiceCard(
                    text = chipLabel,
                    selected = selected == index,
                    enabled = !env.locked,
                    status = status,
                    onClick = {
                        haptics.tap()
                        selected = index
                    },
                    centered = true,
                    modifier = Modifier.widthIn(min = if (exercise.isEndingGap) 80.dp else 104.dp),
                )
            }
        }
    }
}

/** The cloze sentence with the gap drawn as a blank or the chosen word. */
@Composable
fun ClozeSentence(
    exercise: ClozeExercise,
    filled: String?,
    env: ExerciseEnv,
) {
    val gapStyle =
        SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            background =
                if (filled != null) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
        )
    val cleanFill = filled?.trim()?.trimStart('-')?.ifEmpty { null }
    val text =
        buildAnnotatedString {
            append(exercise.before)
            withStyle(gapStyle) {
                if (exercise.isEndingGap) {
                    append(cleanFill ?: ENDING_GAP_PLACEHOLDER)
                } else {
                    append(if (cleanFill != null) " $cleanFill " else GAP_PLACEHOLDER)
                }
            }
            append(exercise.after)
        }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AnimatedVisibility(
            visible = env.locked,
            enter = fadeIn(tween(KalbukasMotion.SHORT_MS)) + expandHorizontally(clip = false),
            exit = fadeOut(tween(KalbukasMotion.FAST_MS)) + shrinkHorizontally(clip = false),
        ) {
            AudioButton(
                onClick = { env.actions.speak(exercise.solved, false) },
                playing = env.speakingText == exercise.solved,
                size = 48.dp,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Dialogue choice (SPEC.md §3.4 type 6): pick the natural reply. */
@Composable
fun DialogueContent(
    current: CurrentExercise,
    exercise: DialogueChoiceExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    var selected by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    ExerciseScaffold(
        instruction = stringResource(R.string.exercise_dialogue),
        checkEnabled = selected != null && !env.locked,
        showCheck = !env.locked,
        onCheck = { selected?.let(env.actions.submitDialogue) },
    ) {
        PromptCard {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    stringResource(exercise.situation.label()),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            exercise.context.forEach { line ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    line.speaker?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    SpokenLine(line.lt, env, secondary = line.ru)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            current.order.forEach { index ->
                val option = exercise.options[index]
                val status =
                    when {
                        !env.locked -> ChoiceStatus.NEUTRAL
                        option.correct -> ChoiceStatus.CORRECT
                        selected == index -> ChoiceStatus.WRONG
                        else -> ChoiceStatus.NEUTRAL
                    }
                ChoiceCard(
                    text = option.lt,
                    subtitle = if (env.locked) option.ru else null,
                    selected = selected == index,
                    enabled = !env.locked,
                    showIndicator = true,
                    status = status,
                    onClick = {
                        haptics.tap()
                        selected = index
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private enum class ChoiceStatus { NEUTRAL, CORRECT, WRONG }

@Composable
private fun ChoiceCard(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    centered: Boolean = false,
    showIndicator: Boolean = false,
    status: ChoiceStatus = ChoiceStatus.NEUTRAL,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "choice-scale",
    )
    val borderColor by animateColorAsState(
        targetValue =
            when {
                status == ChoiceStatus.CORRECT -> baltic.success
                status == ChoiceStatus.WRONG -> scheme.error
                selected -> scheme.primary
                else -> scheme.outlineVariant
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "choice-border",
    )
    val containerColor by animateColorAsState(
        targetValue =
            when {
                status == ChoiceStatus.CORRECT -> baltic.successContainer
                status == ChoiceStatus.WRONG -> scheme.errorContainer
                selected -> scheme.primaryContainer
                else -> scheme.surface
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "choice-bg",
    )
    val contentColor =
        when {
            status == ChoiceStatus.CORRECT -> baltic.onSuccessContainer
            status == ChoiceStatus.WRONG -> scheme.onErrorContainer
            selected -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        }
    val borderWidth = if (selected || status != ChoiceStatus.NEUTRAL) 2.dp else 1.dp

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(borderWidth, borderColor),
        color = containerColor,
        shadowElevation = if (selected || pressed) 0.dp else 1.dp,
        modifier =
            modifier
                .scale(scale)
                .heightIn(min = 54.dp)
                .semantics {
                    role = Role.RadioButton
                    this.selected = selected
                },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showIndicator) {
                ChoiceIndicator(selected = selected, status = status)
            }
            Column(
                modifier = if (centered) Modifier else Modifier.weight(1f),
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                    textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.78f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceIndicator(
    selected: Boolean,
    status: ChoiceStatus,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    when (status) {
        ChoiceStatus.CORRECT -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(baltic.success, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = baltic.onSuccess,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        ChoiceStatus.WRONG -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(scheme.error, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_wrong),
                    contentDescription = null,
                    tint = scheme.onError,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        ChoiceStatus.NEUTRAL -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(22.dp)
                        .border(2.dp, if (selected) scheme.primary else scheme.outline, CircleShape),
            ) {
                if (selected) {
                    Box(Modifier.size(10.dp).background(scheme.primary, CircleShape))
                }
            }
        }
    }
}

private const val GAP_PLACEHOLDER = " \u2007\u2007\u2007\u2007\u2007 "
private const val ENDING_GAP_PLACEHOLDER = "\u2007\u2007\u2007"

private fun Situation.label(): Int =
    when (this) {
        Situation.CAFE -> R.string.situation_cafe
        Situation.SHOP -> R.string.situation_shop
        Situation.TRANSPORT -> R.string.situation_transport
        Situation.DOCTOR -> R.string.situation_doctor
        Situation.MEETING -> R.string.situation_meeting
        Situation.CITY -> R.string.situation_city
        Situation.HOME -> R.string.situation_home
    }
