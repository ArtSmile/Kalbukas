package app.kalbukas.ui.lesson.exercises

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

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
                        style =
                            MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Normal,
                            ),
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
private fun PermissionRequestCard(onGrant: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(52.dp).background(scheme.primaryContainer, CircleShape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_mic),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(
                text = stringResource(R.string.speaking_permission_rationale),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onGrant,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.speaking_permission_grant))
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

@Composable
private fun SpeakingStudioCard(
    status: RecognitionUi,
    rmsLevel: Float,
    heard: String?,
    speakingMode: SpeakingMode,
    matchResult: SpeechMatchResult?,
    onMicClick: () -> Unit,
    onContinue: () -> Unit,
    onSwitchToSelfCheck: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val listening = status == RecognitionUi.LISTENING
    val smoothRms by animateFloatAsState(
        targetValue = if (listening) rmsLevel else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "speaking-rms",
    )
    val borderColor by animateColorAsState(
        targetValue =
            when (status) {
                RecognitionUi.LISTENING -> scheme.error.copy(alpha = 0.5f)
                RecognitionUi.NOT_MATCHED -> baltic.warning.copy(alpha = 0.55f)
                RecognitionUi.NO_SPEECH, RecognitionUi.NETWORK_ERROR -> scheme.error.copy(alpha = 0.45f)
                RecognitionUi.IDLE -> scheme.outlineVariant
            },
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "studio-border",
    )

    KalbukasCard(
        borderColor = borderColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SpeakingStatusBadge(status = status)

            SpeakingMicButton(
                listening = listening,
                smoothRms = smoothRms,
                onClick = onMicClick,
            )

            AnimatedVisibility(
                visible = listening,
                enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
                exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
            ) {
                VoiceLevelBars(
                    rms = smoothRms,
                    color = scheme.error,
                    modifier = Modifier.width(128.dp).height(26.dp),
                )
            }

            AnimatedContent(
                targetState = status,
                transitionSpec = {
                    fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith fadeOut(tween(KalbukasMotion.FAST_MS))
                },
                label = "speaking-prompt",
            ) { currentStatus ->
                val message =
                    when (currentStatus) {
                        RecognitionUi.IDLE -> {
                            stringResource(R.string.speaking_tap_to_speak)
                        }

                        RecognitionUi.LISTENING -> {
                            stringResource(R.string.speaking_tap_to_stop)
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
                    }
                Text(
                    text = message,
                    style =
                        if (currentStatus == RecognitionUi.IDLE) {
                            MaterialTheme.typography.titleMedium
                        } else {
                            MaterialTheme.typography.bodyMedium
                        },
                    color =
                        if (currentStatus == RecognitionUi.IDLE) {
                            scheme.onSurface
                        } else {
                            scheme.onSurfaceVariant
                        },
                    textAlign = TextAlign.Center,
                )
            }

            AnimatedVisibility(
                visible = !heard.isNullOrBlank(),
                enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
                exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.speaking_heard, heard.orEmpty()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            if (status == RecognitionUi.NOT_MATCHED ||
                status == RecognitionUi.NETWORK_ERROR ||
                status == RecognitionUi.NO_SPEECH
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (status == RecognitionUi.NOT_MATCHED) {
                        OutlinedButton(
                            onClick = onContinue,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.lesson_continue))
                        }
                    }
                    TextButton(onClick = onSwitchToSelfCheck) {
                        Text(stringResource(R.string.speaking_switch_self_check))
                    }
                }
            }

            if (speakingMode == SpeakingMode.SYSTEM_RECOGNITION && status == RecognitionUi.IDLE) {
                Text(
                    text = stringResource(R.string.speaking_online_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SpeakingStatusBadge(status: RecognitionUi) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val dotPulse =
        if (status == RecognitionUi.LISTENING) {
            val transition = rememberInfiniteTransition(label = "live-dot")
            val animated by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "live-dot-alpha",
            )
            animated
        } else {
            1f
        }

    AnimatedContent(
        targetState = status,
        transitionSpec = {
            fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith fadeOut(tween(KalbukasMotion.FAST_MS))
        },
        label = "speaking-badge",
    ) { s ->
        val (container, content, dotColor, labelRes) =
            when (s) {
                RecognitionUi.IDLE -> {
                    BadgeVisual(
                        scheme.surfaceVariant,
                        scheme.onSurfaceVariant,
                        scheme.primary,
                        R.string.speaking_status_ready,
                    )
                }

                RecognitionUi.LISTENING -> {
                    BadgeVisual(
                        scheme.errorContainer,
                        scheme.onErrorContainer,
                        scheme.error,
                        R.string.speaking_listening,
                    )
                }

                RecognitionUi.NOT_MATCHED -> {
                    BadgeVisual(
                        baltic.warningContainer,
                        baltic.onWarningContainer,
                        baltic.warning,
                        R.string.speaking_status_retry,
                    )
                }

                RecognitionUi.NO_SPEECH, RecognitionUi.NETWORK_ERROR -> {
                    BadgeVisual(
                        scheme.errorContainer,
                        scheme.onErrorContainer,
                        scheme.error,
                        R.string.speaking_status_error,
                    )
                }
            }
        Surface(shape = CircleShape, color = container) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(8.dp)
                            .graphicsLayer { alpha = if (s == RecognitionUi.LISTENING) dotPulse else 1f }
                            .background(dotColor, CircleShape),
                )
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = content,
                )
            }
        }
    }
}

private data class BadgeVisual(
    val container: Color,
    val content: Color,
    val dotColor: Color,
    val labelRes: Int,
)

@Composable
private fun SpeakingMicButton(
    listening: Boolean,
    smoothRms: Float,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "mic-press",
    )
    val containerColor by animateColorAsState(
        targetValue = if (listening) scheme.error else scheme.primary,
        animationSpec = tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedDecel),
        label = "mic-container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (listening) scheme.onError else scheme.onPrimary,
        animationSpec = tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedDecel),
        label = "mic-content",
    )
    val label = stringResource(if (listening) R.string.speaking_tap_to_stop else R.string.speaking_tap_to_speak)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(132.dp),
    ) {
        if (listening) {
            ListeningSonarRings(
                color = scheme.error,
                smoothRms = smoothRms,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.size(96.dp).background(scheme.primary.copy(alpha = 0.10f), CircleShape),
            )
        }
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 0.dp,
            modifier =
                Modifier
                    .semantics { contentDescription = label }
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }.size(84.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AnimatedContent(
                    targetState = listening,
                    transitionSpec = {
                        (
                            fadeIn(tween(150)) +
                                scaleIn(tween(170, easing = KalbukasMotion.EmphasizedDecel), initialScale = 0.76f)
                        ) togetherWith (
                            fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.76f)
                        )
                    },
                    label = "mic-icon",
                ) { isListening ->
                    Icon(
                        painter = painterResource(if (isListening) R.drawable.ic_stop else R.drawable.ic_mic),
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(if (isListening) 30.dp else 34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ListeningSonarRings(
    color: Color,
    smoothRms: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "mic-sonar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_300, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "mic-sonar-phase",
    )

    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val buttonRadius = 42.dp.toPx()
        val maxRadius = (size.minDimension / 2f) - 2.dp.toPx()
        val span = (maxRadius - buttonRadius).coerceAtLeast(0f)

        val auraRadius = buttonRadius + span * (0.30f + 0.38f * smoothRms)
        drawCircle(
            color = color.copy(alpha = 0.14f + 0.10f * smoothRms),
            radius = auraRadius,
            center = center,
        )

        repeat(2) { ring ->
            val p = (phase + ring * 0.5f) % 1f
            val r = buttonRadius + span * p
            val a = 0.42f * (1f - p)
            if (a > 0.01f) {
                drawCircle(
                    color = color.copy(alpha = a),
                    radius = r,
                    center = center,
                    style = Stroke(width = 1.75.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun VoiceLevelBars(
    rms: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "voice-bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(920, easing = LinearEasing), RepeatMode.Restart),
        label = "voice-bars-phase",
    )

    Canvas(modifier) {
        val weights = floatArrayOf(0.35f, 0.55f, 0.78f, 0.92f, 1.0f, 0.92f, 0.78f, 0.55f, 0.35f)
        val count = weights.size
        val slotW = size.width / count
        val barW = (slotW * 0.46f).coerceAtLeast(3.dp.toPx())
        val halfCap = barW / 2f
        val centerY = size.height / 2f

        for (i in 0 until count) {
            val wave = (sin((phase + i * 0.75f).toDouble()).toFloat() + 1f) * 0.5f
            val energy = (0.20f + 0.24f * wave + 0.56f * rms * (0.65f + 0.35f * wave)).coerceIn(0.18f, 1f)
            val frac = (energy * weights[i]).coerceIn(0.16f, 1f)
            val halfLen = (size.height * frac * 0.5f - halfCap).coerceAtLeast(1.dp.toPx())
            val x = slotW * (i + 0.5f)
            drawLine(
                color = color.copy(alpha = 0.45f + 0.55f * frac),
                start = Offset(x, centerY - halfLen),
                end = Offset(x, centerY + halfLen),
                strokeWidth = barW,
                cap = StrokeCap.Round,
            )
        }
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
    val scheme = MaterialTheme.colorScheme
    var recording by remember(current.key) { mutableStateOf(false) }
    var hasRecording by rememberSaveable(current.key) { mutableStateOf(false) }
    var micError by remember(current.key) { mutableStateOf(false) }
    DisposableEffect(current.key) { onDispose { if (recording) env.actions.stopRecording() } }

    KalbukasCard(
        borderColor = if (recording) scheme.error.copy(alpha = 0.5f) else scheme.outlineVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.speaking_self_check_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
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
                shape = CircleShape,
                colors =
                    if (recording) {
                        ButtonDefaults.buttonColors(
                            containerColor = scheme.error,
                            contentColor = scheme.onError,
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(
                    painterResource(if (recording) R.drawable.ic_stop else R.drawable.ic_mic),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(if (recording) R.string.speaking_stop else R.string.speaking_record),
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            AnimatedVisibility(visible = recording) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(Modifier.size(8.dp).background(scheme.error, CircleShape))
                    Text(
                        stringResource(R.string.speaking_recording),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.error,
                    )
                }
            }
            if (micError) {
                Text(
                    stringResource(R.string.speaking_mic_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.error,
                )
            }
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
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(stringResource(R.string.speaking_play_mine), modifier = Modifier.padding(start = 6.dp))
                    }
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            env.actions.speak(exercise.lt, false)
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_volume),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            stringResource(R.string.speaking_play_reference),
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Text(stringResource(R.string.speaking_rate_title), style = MaterialTheme.typography.titleSmall)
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
        }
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
        Text(
            stringResource(R.string.speaking_skip),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SkipOnlyCard(
    message: String,
    onContinue: () -> Unit,
) {
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onContinue,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.lesson_continue))
            }
        }
    }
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
