package app.kalbukas.ui.lesson.exercises

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kalbukas.R
import app.kalbukas.domain.engine.answer.SpeechMatchResult
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.platform.speech.RecognitionEvent
import app.kalbukas.platform.speech.SpeakingMode
import app.kalbukas.platform.speech.supportsRecognition
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shadowing (SPEC.md §3.4 type 7, ADR-4): listen, then say it. Uses on-device or system Lithuanian speech recognition
 * with word-by-word highlighting when available; otherwise the learner records themselves and compares manually.
 * Speaking never costs a heart or a mistake.
 */
@Composable
fun ShadowingContent(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
    speakingMode: SpeakingMode?,
) {
    var matchResult by remember(current.key) { mutableStateOf<SpeechMatchResult?>(null) }
    var forceSelfCheck by rememberSaveable(current.key) { mutableStateOf(false) }

    ExerciseScaffold(instruction = stringResource(R.string.exercise_shadowing), showCheck = false) {
        val shown = exercise.ltStress?.takeIf { env.prefs.showStress } ?: env.prefs.display(exercise.lt)
        PromptCard {
            val result = matchResult
            if (result == null) {
                Text(
                    text = shown,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = highlightedPhrase(result),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
                    SpeakingPanel(
                        current = current,
                        exercise = exercise,
                        expectedDisplay = shown,
                        env = env,
                        speakingMode = speakingMode,
                        forceSelfCheck = forceSelfCheck,
                        matchResult = matchResult,
                        onMatchResult = { matchResult = it },
                        onSwitchToSelfCheck = { forceSelfCheck = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun highlightedPhrase(result: SpeechMatchResult): AnnotatedString {
    val successColor = KalbukasTheme.colors.success
    val errorColor = MaterialTheme.colorScheme.error
    val errorBg = errorColor.copy(alpha = 0.12f)
    return buildAnnotatedString {
        result.words.forEachIndexed { index, word ->
            if (index > 0) append(' ')
            val style =
                when {
                    !word.scorable -> {
                        SpanStyle()
                    }

                    word.matched -> {
                        SpanStyle(
                            color = successColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    else -> {
                        SpanStyle(
                            color = errorColor,
                            background = errorBg,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                }
            pushStyle(style)
            append(word.display)
            pop()
        }
    }
}

@Composable
private fun SpeakingPanel(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    expectedDisplay: String,
    env: ExerciseEnv,
    speakingMode: SpeakingMode?,
    forceSelfCheck: Boolean,
    matchResult: SpeechMatchResult?,
    onMatchResult: (SpeechMatchResult?) -> Unit,
    onSwitchToSelfCheck: () -> Unit,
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
    val recognition = speakingMode?.supportsRecognition == true && !forceSelfCheck
    when {
        granted && recognition -> {
            RecognitionPanel(
                current = current,
                expectedDisplay = expectedDisplay,
                env = env,
                speakingMode = speakingMode,
                matchResult = matchResult,
                onMatchResult = onMatchResult,
                onSwitchToSelfCheck = onSwitchToSelfCheck,
            )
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

private enum class RecognitionUi { IDLE, LISTENING, NOT_MATCHED, NO_SPEECH, NETWORK_ERROR }

@Composable
private fun RecognitionPanel(
    current: CurrentExercise,
    expectedDisplay: String,
    env: ExerciseEnv,
    speakingMode: SpeakingMode,
    matchResult: SpeechMatchResult?,
    onMatchResult: (SpeechMatchResult?) -> Unit,
    onSwitchToSelfCheck: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val sfx = LocalSoundEffects.current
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
        onMatchResult(null)
        status = RecognitionUi.LISTENING
        haptics.tap()
        job =
            scope.launch {
                env.actions.listen().collect { event ->
                    when (event) {
                        RecognitionEvent.Ready -> {}

                        is RecognitionEvent.Partial -> {
                            heard = event.text
                        }

                        is RecognitionEvent.Result -> {
                            val result = env.actions.evaluateSpeech(expectedDisplay, event.alternatives)
                            onMatchResult(result)
                            heard = result.bestAlternative.ifBlank { event.alternatives.firstOrNull() }
                            if (result.accepted) {
                                haptics.confirm()
                                env.actions.submitSpeaking(true)
                            } else {
                                haptics.reject()
                                sfx.playWrong()
                                status = RecognitionUi.NOT_MATCHED
                            }
                        }

                        is RecognitionEvent.Error -> {
                            when {
                                event.languageUnavailable -> {
                                    status = RecognitionUi.IDLE
                                    env.actions.onRecognitionUnavailable()
                                }

                                event.networkError -> {
                                    haptics.reject()
                                    status = RecognitionUi.NETWORK_ERROR
                                }

                                else -> {
                                    haptics.reject()
                                    status = RecognitionUi.NO_SPEECH
                                }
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
        val statusText =
            when (status) {
                RecognitionUi.LISTENING -> {
                    stringResource(R.string.speaking_listening)
                }

                RecognitionUi.NOT_MATCHED -> {
                    if (matchResult != null && matchResult.totalWords > 1) {
                        stringResource(
                            R.string.speaking_matched_words,
                            matchResult.matchedCount,
                            matchResult.totalWords,
                        )
                    } else {
                        stringResource(R.string.speaking_not_matched)
                    }
                }

                RecognitionUi.NO_SPEECH -> {
                    stringResource(R.string.speaking_no_match)
                }

                RecognitionUi.NETWORK_ERROR -> {
                    stringResource(R.string.speaking_network_error)
                }

                RecognitionUi.IDLE -> {
                    stringResource(R.string.speaking_tap_to_speak)
                }
            }
        Text(
            statusText,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (speakingMode == SpeakingMode.SYSTEM_RECOGNITION && status == RecognitionUi.IDLE) {
            Text(
                stringResource(R.string.speaking_online_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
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
        if (status == RecognitionUi.NOT_MATCHED ||
            status == RecognitionUi.NETWORK_ERROR ||
            status == RecognitionUi.NO_SPEECH
        ) {
            TextButton(
                onClick = {
                    haptics.tap()
                    onSwitchToSelfCheck()
                },
            ) {
                Text(stringResource(R.string.speaking_switch_self_check))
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
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(
            onClick = onContinue,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.lesson_continue))
        }
    }
}
