package app.kalbukas.ui.lesson.exercises

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.kalbukas.R
import app.kalbukas.domain.engine.answer.SpeechMatchResult
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.platform.speech.RecognitionEvent
import app.kalbukas.platform.speech.SpeakingMode
import app.kalbukas.platform.speech.supportsRecognition
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.lesson.CurrentExercise
import app.kalbukas.ui.lesson.LessonPrefs
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Shadowing (SPEC.md §3.4 type 7, ADR-4): listen, then say it. Uses on-device or system Lithuanian speech recognition
 * with live RMS reactivity and word-by-word highlighting when available; otherwise records for self-check.
 * Speaking never costs a heart or a mistake.
 */
@Composable
fun ShadowingContent(
    current: CurrentExercise,
    exercise: ShadowingExercise,
    env: ExerciseEnv,
    speakingMode: SpeakingMode?,
) {
    val context = LocalContext.current
    var matchResult by remember(current.key) { mutableStateOf<SpeechMatchResult?>(null) }
    var forceSelfCheck by rememberSaveable(current.key) { mutableStateOf(false) }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    val showSkipFooter = !env.locked && env.prefs.speakingEnabled && !denied
    val scheme = MaterialTheme.colorScheme
    val shown = exercise.ltStress?.takeIf { env.prefs.showStress } ?: env.prefs.display(exercise.lt)

    ExerciseScaffold(
        instruction = stringResource(R.string.exercise_shadowing),
        showCheck = false,
        footer = {
            if (showSkipFooter) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    SkipButton(env)
                }
            }
        },
    ) {
        KalbukasCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AnimatedContent(
                        targetState = matchResult,
                        transitionSpec = {
                            fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith
                                fadeOut(tween(KalbukasMotion.FAST_MS))
                        },
                        label = "shadowing-phrase",
                    ) { result ->
                        Text(
                            text = if (result == null) AnnotatedString(shown) else highlightedPhrase(result),
                            style = MaterialTheme.typography.headlineSmall,
                            color = scheme.onSurface,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Text(
                        text = exercise.ru,
                        style = KalbukasTextStyles.shadowingTranslation,
                        color = scheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                ShadowingListenBar(text = exercise.lt, env = env)
            }
        }

        if (!env.locked) {
            if (!env.prefs.speakingEnabled) {
                SkipOnlyCard(stringResource(R.string.speaking_disabled)) { env.actions.submitSpeaking(false) }
            } else {
                SpeakingPanel(
                    current = current,
                    exercise = exercise,
                    expectedDisplay = shown,
                    env = env,
                    speakingMode = speakingMode,
                    forceSelfCheck = forceSelfCheck,
                    granted = granted,
                    denied = denied,
                    onPermissionResult = { isGranted ->
                        granted = isGranted
                        denied = !isGranted
                    },
                    matchResult = matchResult,
                    onMatchResult = { matchResult = it },
                    onSwitchToSelfCheck = { forceSelfCheck = true },
                )
            }
        }
    }
}

@Composable
private fun ShadowingListenBar(
    text: String,
    env: ExerciseEnv,
) {
    var lastClickSlow by remember(text) { mutableStateOf(false) }
    val isSpeaking = env.speakingText == text
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AudioButton(
                onClick = {
                    lastClickSlow = false
                    env.actions.speak(text, false)
                },
                playing = isSpeaking && !lastClickSlow,
                size = 48.dp,
                contentDescription = stringResource(R.string.exercise_listen_again),
            )
            Text(
                text = stringResource(R.string.speaking_listen_normal),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            AudioButton(
                onClick = {
                    lastClickSlow = true
                    env.actions.speak(text, true)
                },
                playing = isSpeaking && lastClickSlow,
                size = 42.dp,
                icon = R.drawable.ic_volume_slow,
                slow = true,
                contentDescription = stringResource(R.string.exercise_listen_slow),
            )
            Text(
                text = stringResource(R.string.speaking_listen_slow),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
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
    granted: Boolean,
    denied: Boolean,
    onPermissionResult: (Boolean) -> Unit,
    matchResult: SpeechMatchResult?,
    onMatchResult: (SpeechMatchResult?) -> Unit,
    onSwitchToSelfCheck: () -> Unit,
) {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            onPermissionResult(isGranted)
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
            SkipOnlyCard(stringResource(R.string.speaking_permission_denied)) { env.actions.submitSpeaking(false) }
        }

        else -> {
            PermissionRequestCard(onGrant = { launcher.launch(Manifest.permission.RECORD_AUDIO) })
        }
    }
}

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
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(current.key) { onDispose { job?.cancel() } }

    fun start() {
        job?.cancel()
        heard = null
        rmsLevel = 0f
        onMatchResult(null)
        status = RecognitionUi.LISTENING
        haptics.tap()
        job =
            scope.launch {
                env.actions.listen().collect { event ->
                    when (event) {
                        RecognitionEvent.Ready -> {}

                        is RecognitionEvent.Rms -> {
                            rmsLevel = event.level
                        }

                        is RecognitionEvent.Partial -> {
                            heard = event.text
                        }

                        is RecognitionEvent.Result -> {
                            rmsLevel = 0f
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
                            rmsLevel = 0f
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

    SpeakingStudioCard(
        status = status,
        rmsLevel = rmsLevel,
        heard = heard,
        speakingMode = speakingMode,
        matchResult = matchResult,
        onMicClick = {
            if (status == RecognitionUi.LISTENING) {
                haptics.tap()
                job?.cancel()
                rmsLevel = 0f
                status = RecognitionUi.IDLE
            } else {
                start()
            }
        },
        onContinue = {
            haptics.tap()
            env.actions.submitSpeaking(false)
        },
        onSwitchToSelfCheck = {
            haptics.tap()
            onSwitchToSelfCheck()
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ShadowingIdleLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        ShadowingPreviewContent(status = RecognitionUi.IDLE)
    }
}

@Preview(showBackground = true)
@Composable
private fun ShadowingListeningDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        ShadowingPreviewContent(status = RecognitionUi.LISTENING)
    }
}

@Composable
private fun ShadowingPreviewContent(status: RecognitionUi) {
    val env =
        ExerciseEnv(
            actions = ExerciseActions.Preview,
            prefs = LessonPrefs(showStress = false, stressMarks = emptyMap()),
            locked = false,
            speakingText = null,
            lastGrade = null,
        )
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            KalbukasCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Jis lietuvis ir gyvena Lietuvoje.", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Он литовец и живёт в Литве.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ShadowingListenBar(text = "Jis lietuvis ir gyvena Lietuvoje.", env = env)
                }
            }
            SpeakingStudioCard(
                status = status,
                rmsLevel = if (status == RecognitionUi.LISTENING) 0.65f else 0f,
                heard = if (status == RecognitionUi.LISTENING) "Jis lietuvis…" else null,
                speakingMode = SpeakingMode.SYSTEM_RECOGNITION,
                matchResult = null,
                onMicClick = {},
                onContinue = {},
                onSwitchToSelfCheck = {},
            )
        }
    }
}
