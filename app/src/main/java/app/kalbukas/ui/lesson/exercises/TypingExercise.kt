package app.kalbukas.ui.lesson.exercises

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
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
import app.kalbukas.ui.components.DiacriticBar
import app.kalbukas.ui.components.insert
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
    ) {
        if (toLithuanian) {
            Text(exercise.prompt, style = MaterialTheme.typography.headlineSmall)
        } else {
            SpokenLine(exercise.prompt, env)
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
    TypingBoard(current.key, stringResource(R.string.exercise_listen_type), lithuanianInput = true, env = env) {
        ListenButtons(exercise.lt, env)
        if (env.locked) Text(exercise.ru, color = MaterialTheme.colorScheme.outline)
    }
}

/** Cloze without options: the gap is typed (SPEC.md §3.4 type 3). */
@Composable
fun ClozeTypeContent(
    current: CurrentExercise,
    exercise: ClozeExercise,
    env: ExerciseEnv,
) {
    TypingBoard(current.key, stringResource(R.string.exercise_cloze), lithuanianInput = true, env = env) {
        ClozeSentence(exercise, filled = null, env = env)
        Text(exercise.ru, color = MaterialTheme.colorScheme.outline)
        exercise.hint?.let {
            Text(stringResource(R.string.exercise_hint, it), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TypingBoard(
    key: String,
    instruction: String,
    lithuanianInput: Boolean,
    env: ExerciseEnv,
    prompt: @Composable () -> Unit,
) {
    var value by rememberSaveable(key, stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var focused by remember(key) { mutableStateOf(false) }
    val focusRequester = remember(key) { FocusRequester() }
    val canCheck = value.text.isNotBlank() && !env.locked
    ExerciseScaffold(
        instruction = instruction,
        checkEnabled = canCheck,
        showCheck = !env.locked,
        onCheck = { env.actions.submitText(value.text) },
        footer = {
            if (lithuanianInput && focused && !env.locked) {
                DiacriticBar(onInsert = {
                    value = value.insert(it)
                    focusRequester.requestFocus()
                })
            }
        },
    ) {
        prompt()
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            enabled = !env.locked,
            label = { Text(stringResource(R.string.exercise_answer_hint)) },
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { if (canCheck) env.actions.submitText(value.text) }),
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Start),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focused = it.isFocused },
        )
    }
}
