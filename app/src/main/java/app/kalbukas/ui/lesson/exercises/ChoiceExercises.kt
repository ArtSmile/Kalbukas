package app.kalbukas.ui.lesson.exercises

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Situation
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.lesson.CurrentExercise

/** Cloze with options (SPEC.md §3.4 type 3): pick the right form for the gap. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClozeChoiceContent(
    current: CurrentExercise,
    exercise: ClozeExercise,
    env: ExerciseEnv,
) {
    val options = exercise.options.orEmpty()
    var selected by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    ExerciseScaffold(
        instruction = stringResource(R.string.exercise_cloze),
        checkEnabled = selected != null && !env.locked,
        showCheck = !env.locked,
        onCheck = { selected?.let { env.actions.submitText(options[it]) } },
    ) {
        ClozeSentence(exercise, filled = selected?.let { options[it] }, env = env)
        Text(exercise.ru, color = MaterialTheme.colorScheme.outline)
        exercise.hint?.let {
            Text(stringResource(R.string.exercise_hint, it), style = MaterialTheme.typography.bodySmall)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            current.order.forEach { index ->
                ChoiceCard(
                    text = options[index],
                    selected = selected == index,
                    enabled = !env.locked,
                    onClick = { selected = index },
                    modifier = Modifier.widthIn(min = 96.dp),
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
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
        )
    val text =
        buildAnnotatedString {
            append(exercise.before)
            withStyle(gapStyle) { append(filled ?: GAP_PLACEHOLDER) }
            append(exercise.after)
        }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (env.locked) {
            AudioButton(
                onClick = { env.actions.speak(exercise.solved, false) },
                playing = env.speakingText == exercise.solved,
                size = 44.dp,
            )
        }
        Text(text, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Dialogue choice (SPEC.md §3.4 type 6): pick the natural reply. */
@Composable
fun DialogueContent(
    current: CurrentExercise,
    exercise: DialogueChoiceExercise,
    env: ExerciseEnv,
) {
    var selected by rememberSaveable(current.key) { mutableStateOf<Int?>(null) }
    ExerciseScaffold(
        instruction = stringResource(R.string.exercise_dialogue),
        checkEnabled = selected != null && !env.locked,
        showCheck = !env.locked,
        onCheck = { selected?.let(env.actions.submitDialogue) },
    ) {
        AssistChip(onClick = {}, label = { Text(stringResource(exercise.situation.label())) })
        exercise.context.forEach { line ->
            Column {
                line.speaker?.let {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                }
                SpokenLine(line.lt, env, secondary = line.ru)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            current.order.forEach { index ->
                val option = exercise.options[index]
                ChoiceCard(
                    text = option.lt,
                    subtitle = if (env.locked) option.ru else null,
                    selected = selected == index,
                    enabled = !env.locked,
                    onClick = { selected = index },
                    modifier = Modifier.fillMaxWidth(),
                    highlight =
                        when {
                            !env.locked -> null
                            option.correct -> MaterialTheme.colorScheme.secondary
                            selected == index -> MaterialTheme.colorScheme.error
                            else -> null
                        },
                )
            }
        }
    }
}

@Composable
private fun ChoiceCard(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlight: Color? = null,
) {
    val border =
        when {
            highlight != null -> BorderStroke(2.dp, highlight)
            selected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        border = border,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        modifier =
            modifier.heightIn(min = 52.dp).semantics {
                role = Role.RadioButton
                this.selected = selected
            },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(text, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

private const val GAP_PLACEHOLDER = "\u2007\u2007\u2007\u2007\u2007"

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
