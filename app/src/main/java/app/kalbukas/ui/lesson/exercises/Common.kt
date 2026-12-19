package app.kalbukas.ui.lesson.exercises

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.platform.speech.RecognitionEvent
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.lesson.LessonPrefs
import kotlinx.coroutines.flow.Flow

/** Everything an exercise can do; the lesson screen wires these to the ViewModel. */
class ExerciseActions(
    val speak: (text: String, slow: Boolean) -> Unit,
    val submitText: (String) -> Unit,
    val submitTiles: (List<String>) -> Unit,
    val submitDialogue: (Int) -> Unit,
    val submitMatch: (Set<Int>) -> Unit,
    val submitSpeaking: (Boolean) -> Unit,
    val matchesSpeech: (List<String>) -> Boolean,
    val listen: () -> Flow<RecognitionEvent>,
    val onRecognitionUnavailable: () -> Unit,
    val startRecording: () -> Boolean,
    val stopRecording: () -> Unit,
    val playRecording: (onDone: () -> Unit) -> Unit,
) {
    companion object {
        /** No-op actions for previews. */
        val Preview =
            ExerciseActions(
                speak = { _, _ -> },
                submitText = {},
                submitTiles = {},
                submitDialogue = {},
                submitMatch = {},
                submitSpeaking = {},
                matchesSpeech = { false },
                listen = { kotlinx.coroutines.flow.emptyFlow() },
                onRecognitionUnavailable = {},
                startRecording = { false },
                stopRecording = {},
                playRecording = {},
            )
    }
}

/** What every exercise gets besides its own data. */
class ExerciseEnv(
    val actions: ExerciseActions,
    val prefs: LessonPrefs,
    /** True while the feedback panel is shown: input is frozen. */
    val locked: Boolean,
    val speakingText: String?,
    val lastGrade: Grade?,
)

/** Standard exercise layout: instruction, scrollable body, the check button at the bottom. */
@Composable
fun ExerciseScaffold(
    instruction: String,
    modifier: Modifier = Modifier,
    checkEnabled: Boolean = false,
    showCheck: Boolean = true,
    onCheck: () -> Unit = {},
    footer: @Composable ColumnScope.() -> Unit = {},
    body: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                instruction,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            body()
        }
        footer()
        if (showCheck) {
            Button(
                onClick = onCheck,
                enabled = checkEnabled,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.lesson_check), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/** Play button plus "slow" button for a Lithuanian phrase. */
@Composable
fun ListenButtons(
    text: String,
    env: ExerciseEnv,
    modifier: Modifier = Modifier,
    large: Boolean = true,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AudioButton(
            onClick = { env.actions.speak(text, false) },
            playing = env.speakingText == text,
            size = if (large) 72.dp else 48.dp,
            contentDescription = stringResource(R.string.exercise_listen_again),
        )
        AudioButton(
            onClick = { env.actions.speak(text, true) },
            size = if (large) 52.dp else 40.dp,
            icon = R.drawable.ic_volume_slow,
            contentDescription = stringResource(R.string.exercise_listen_slow),
        )
    }
}

/** A Lithuanian line with a small play button in front of it. */
@Composable
fun SpokenLine(
    lt: String,
    env: ExerciseEnv,
    modifier: Modifier = Modifier,
    secondary: String? = null,
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AudioButton(onClick = { env.actions.speak(lt, false) }, playing = env.speakingText == lt, size = 44.dp)
        Column {
            Text(env.prefs.display(lt), style = MaterialTheme.typography.headlineSmall)
            if (secondary != null) {
                Text(secondary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
