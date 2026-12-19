package app.kalbukas.ui.lesson.exercises

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kalbukas.R
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.platform.speech.RecognitionEvent
import app.kalbukas.platform.speech.SpeakingMode
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shadowing (SPEC.md §3.4 type 7, ADR-4): listen, then say it. With on-device Lithuanian recognition the phrase is
 * checked automatically; otherwise the learner records themselves, compares with the model and rates the attempt.
 * Speaking never costs a heart or a mistake.
 */
@Composable
fun ShadowingContent(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
    speakingMode: SpeakingMode?,
) {
    ExerciseScaffold(instruction = stringResource(R.string.exercise_shadowing), showCheck = false) {
        val shown = exercise.ltStress?.takeIf { env.prefs.showStress } ?: env.prefs.display(exercise.lt)
        PromptCard {
            Text(
                text = shown,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = exercise.ru,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ListenButtons(exercise.lt, env, modifier = Modifier.padding(top = 6.dp))
        }
        if (!env.locked) {
            when {
                !env.prefs.speakingEnabled -> {
                    SkipOnly(stringResource(R.string.speaking_disabled)) { env.actions.submitSpeaking(false) }
                }

                else -> {
                    SpeakingPanel(current, exercise, env, speakingMode)
                }
            }
        }
    }
}

@Composable
private fun SpeakingPanel(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
    speakingMode: SpeakingMode?,
) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            granted = it
            denied = !it
        }
    val recognition =
        speakingMode == SpeakingMode.ON_DEVICE_RECOGNITION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    when {
        granted && recognition -> {
            RecognitionPanel(current, exercise, env)
        }

        granted -> {
            SelfCheckPanel(current, exercise, env)
        }

        denied -> {
            SkipOnly(stringResource(R.string.speaking_permission_denied)) { env.actions.submitSpeaking(false) }
        }

        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.speaking_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { launcher.launch(Manifest.permission.RECORD_AUDIO) },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.speaking_permission_grant))
                }
                SkipButton(env)
            }
        }
    }
}

private enum class RecognitionUi { IDLE, LISTENING, NOT_MATCHED }

@Composable
private fun RecognitionPanel(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    var status by rememberSaveable(current.key) { mutableStateOf(RecognitionUi.IDLE) }
    var heard by rememberSaveable(current.key) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(current.key) { onDispose { job?.cancel() } }

    val pulse =
        if (status == RecognitionUi.LISTENING) {
            val pulseTransition = rememberInfiniteTransition(label = "mic-pulse")
            val animated by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.18f,
                animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
                label = "mic-pulse-scale",
            )
            animated
        } else {
            1f
        }

    fun start() {
        job?.cancel()
        heard = null
        status = RecognitionUi.LISTENING
        haptics.tap()
        job =
            scope.launch {
                @Suppress("NewApi") // guarded by the caller: only shown on API 31+
                env.actions.listen().collect { event ->
                    when (event) {
                        RecognitionEvent.Ready -> {}

                        is RecognitionEvent.Partial -> {
                            heard = event.text
                        }

                        is RecognitionEvent.Result -> {
                            heard = event.alternatives.firstOrNull()
                            if (env.actions.matchesSpeech(event.alternatives)) {
                                env.actions.submitSpeaking(true)
                            } else {
                                haptics.reject()
                                status = RecognitionUi.NOT_MATCHED
                            }
                        }

                        is RecognitionEvent.Error -> {
                            if (event.languageUnavailable) {
                                env.actions.onRecognitionUnavailable()
                            } else {
                                status = RecognitionUi.NOT_MATCHED
                            }
                        }
                    }
                }
            }
    }

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(124.dp)) {
            if (status == RecognitionUi.LISTENING) {
                Box(
                    Modifier
                        .scale(pulse)
                        .size(96.dp)
                        .border(3.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                )
            }
            LargeFloatingActionButton(
                onClick = {
                    if (status == RecognitionUi.LISTENING) {
                        haptics.tap()
                        job?.cancel()
                        status = RecognitionUi.IDLE
                    } else {
                        start()
                    }
                },
                shape = CircleShape,
                containerColor =
                    if (status == RecognitionUi.LISTENING) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                contentColor =
                    if (status == RecognitionUi.LISTENING) {
                        MaterialTheme.colorScheme.onError
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
            ) {
                Icon(
                    painterResource(if (status == RecognitionUi.LISTENING) R.drawable.ic_stop else R.drawable.ic_mic),
                    contentDescription = stringResource(R.string.speaking_tap_to_speak),
                    modifier = Modifier.size(36.dp),
                )
            }
        }
        Text(
            stringResource(
                when (status) {
                    RecognitionUi.LISTENING -> R.string.speaking_listening
                    RecognitionUi.NOT_MATCHED -> R.string.speaking_not_matched
                    RecognitionUi.IDLE -> R.string.speaking_tap_to_speak
                },
            ),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        heard?.let {
            Text(
                stringResource(R.string.speaking_heard, it),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (status == RecognitionUi.NOT_MATCHED) {
            OutlinedButton(onClick = { env.actions.submitSpeaking(false) }) {
                Text(stringResource(R.string.lesson_continue))
            }
        }
        SkipButton(env)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelfCheckPanel(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
) {
    val haptics = rememberKalbukasHaptics()
    var recording by remember(current.key) { mutableStateOf(false) }
    var hasRecording by rememberSaveable(current.key) { mutableStateOf(false) }
    var micError by remember(current.key) { mutableStateOf(false) }
    DisposableEffect(current.key) { onDispose { if (recording) env.actions.stopRecording() } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.speaking_self_check_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                haptics.tap()
                if (recording) {
                    env.actions.stopRecording()
                    recording = false
                    hasRecording = true
                } else {
                    micError = !env.actions.startRecording()
                    recording = !micError
                }
            },
            shape = MaterialTheme.shapes.medium,
            colors =
                if (recording) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    ButtonDefaults.buttonColors()
                },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Icon(painterResource(if (recording) R.drawable.ic_stop else R.drawable.ic_mic), contentDescription = null)
            Text(
                stringResource(if (recording) R.string.speaking_stop else R.string.speaking_record),
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (recording) Text(stringResource(R.string.speaking_recording), color = MaterialTheme.colorScheme.error)
        if (micError) Text(stringResource(R.string.speaking_mic_error), color = MaterialTheme.colorScheme.error)
        if (hasRecording && !recording) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        haptics.tap()
                        env.actions.playRecording {}
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.speaking_play_mine))
                }
                FilledTonalButton(
                    onClick = {
                        haptics.tap()
                        env.actions.speak(exercise.lt, false)
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.speaking_play_reference))
                }
            }
            Text(stringResource(R.string.speaking_rate_title), style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { env.actions.submitSpeaking(true) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.speaking_rate_good))
                }
                FilledTonalButton(
                    onClick = { env.actions.submitSpeaking(true) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.speaking_rate_almost))
                }
                OutlinedButton(
                    onClick = { env.actions.submitSpeaking(false) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.speaking_rate_bad))
                }
            }
        }
        SkipButton(env)
    }
}

@Composable
private fun SkipButton(env: ExerciseEnv) {
    val haptics = rememberKalbukasHaptics()
    TextButton(
        onClick = {
            haptics.tap()
            env.actions.submitSpeaking(false)
        },
    ) {
        Text(stringResource(R.string.speaking_skip))
    }
}

@Composable
private fun SkipOnly(
    message: String,
    onContinue: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = onContinue,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.lesson_continue))
        }
    }
}
