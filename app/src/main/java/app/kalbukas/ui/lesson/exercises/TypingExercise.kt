package app.kalbukas.ui.lesson.exercises

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import app.kalbukas.R
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.ui.components.CaseTagPill
import app.kalbukas.ui.components.DiacriticBar
import app.kalbukas.ui.components.grammaticalCaseFromTag
import app.kalbukas.ui.components.insert
import app.kalbukas.ui.components.lithuanianName
import app.kalbukas.ui.components.russianName
import app.kalbukas.ui.lesson.CurrentExercise

/** Translation typed from memory (SPEC.md §3.4 type 2). */
@Composable
fun TranslateContent(
    current: CurrentExercise,
    exercise: TranslateExercise,
    env: ExerciseEnv,
) {
    val toLithuanian = exercise.direction == Direction.RU_LT
    TypingBoard(
        key = current.key,
        instruction =
            stringResource(
                if (toLithuanian) R.string.exercise_translate_ru_lt else R.string.exercise_translate_lt_ru,
            ),
        lithuanianInput = toLithuanian,
        env = env,
    ) { _ ->
        PromptCard {
            if (toLithuanian) {
                Text(exercise.prompt, style = MaterialTheme.typography.headlineSmall)
            } else {
                SpokenLine(exercise.prompt, env)
            }
        }
    }
}

/** Listening, typing mode (SPEC.md §3.4 type 4). */
@Composable
fun ListenTypeContent(
    current: CurrentExercise,
    exercise: ListenExercise,
    env: ExerciseEnv,
) {
    TypingBoard(current.key, stringResource(R.string.exercise_listen_type), lithuanianInput = true, env = env) { _ ->
        PromptCard {
            ListenButtons(exercise.lt, env)
            if (env.locked) {
                Text(
                    exercise.ru,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** Cloze without options: the gap is typed (SPEC.md §3.4 type 3). */
@Composable
fun ClozeTypeContent(
    current: CurrentExercise,
    exercise: ClozeExercise,
    env: ExerciseEnv,
) {
    TypingBoard(
        key = current.key,
        instruction =
            stringResource(
                if (exercise.isEndingGap) R.string.exercise_cloze_ending_type else R.string.exercise_cloze,
            ),
        lithuanianInput = true,
        env = env,
        inputLabelRes =
            if (exercise.isEndingGap) R.string.exercise_ending_answer_hint else R.string.exercise_answer_hint,
        capitalization = if (exercise.isEndingGap) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
        singleLine = exercise.isEndingGap,
    ) { typed ->
        PromptCard {
            grammaticalCaseFromTag(exercise.grammarTag)?.let { grammaticalCase ->
                CaseTagPill(
                    case = grammaticalCase,
                    label = "${grammaticalCase.lithuanianName()} · ${grammaticalCase.russianName()}",
                )
            }
            ClozeSentence(exercise, filled = typed.ifBlank { null }, env = env)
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
    }
}

@Composable
private fun TypingBoard(
    key: String,
    instruction: String,
    lithuanianInput: Boolean,
    env: ExerciseEnv,
    inputLabelRes: Int = R.string.exercise_answer_hint,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Sentences,
    singleLine: Boolean = false,
    prompt: @Composable (currentText: String) -> Unit,
) {
    var value by rememberSaveable(key, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val focusRequester = remember(key) { FocusRequester() }
    val canCheck = value.text.isNotBlank() && !env.locked
    val scheme = MaterialTheme.colorScheme
    ExerciseScaffold(
        instruction = instruction,
        checkEnabled = canCheck,
        showCheck = !env.locked,
        onCheck = { env.actions.submitText(value.text) },
        footer = {
            AnimatedVisibility(
                visible = lithuanianInput && !env.locked,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut(),
            ) {
                DiacriticBar(
                    onInsert = {
                        value = value.insert(it)
                        focusRequester.requestFocus()
                    },
                )
            }
        },
    ) {
        prompt(value.text)
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            enabled = !env.locked,
            shape = MaterialTheme.shapes.medium,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 4,
            label = { Text(stringResource(inputLabelRes)) },
            supportingText =
                if (lithuanianInput && !env.locked) {
                    {
                        Text(
                            stringResource(R.string.diacritic_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    null
                },
            colors =
                OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = scheme.surface,
                    unfocusedContainerColor = scheme.surface,
                    focusedBorderColor = scheme.primary,
                    unfocusedBorderColor = scheme.outlineVariant,
                ),
            keyboardOptions =
                KeyboardOptions(
                    capitalization = capitalization,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { if (canCheck) env.actions.submitText(value.text) }),
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Start),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
        )
    }
}
