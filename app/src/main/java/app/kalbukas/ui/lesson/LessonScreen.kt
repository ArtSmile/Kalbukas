package app.kalbukas.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.engine.answer.VerdictKind
import app.kalbukas.domain.engine.lesson.Grade
import app.kalbukas.domain.model.ClozeExercise
import app.kalbukas.domain.model.DialogueChoiceExercise
import app.kalbukas.domain.model.Direction
import app.kalbukas.domain.model.ListenExercise
import app.kalbukas.domain.model.ListenMode
import app.kalbukas.domain.model.MatchPairsExercise
import app.kalbukas.domain.model.ShadowingExercise
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.TranslateExercise
import app.kalbukas.domain.model.WordBankExercise
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.lesson.exercises.ClozeChoiceContent
import app.kalbukas.ui.lesson.exercises.ClozeTypeContent
import app.kalbukas.ui.lesson.exercises.DialogueContent
import app.kalbukas.ui.lesson.exercises.ExerciseActions
import app.kalbukas.ui.lesson.exercises.ExerciseEnv
import app.kalbukas.ui.lesson.exercises.ListenAssembleContent
import app.kalbukas.ui.lesson.exercises.ListenTypeContent
import app.kalbukas.ui.lesson.exercises.MatchPairsContent
import app.kalbukas.ui.lesson.exercises.ShadowingContent
import app.kalbukas.ui.lesson.exercises.TranslateContent
import app.kalbukas.ui.lesson.exercises.WordBankContent
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/** Lesson and "Fix mistakes" sessions share this screen (SPEC.md §5.3). */
@Composable
fun LessonRoute(
    onClose: () -> Unit,
    viewModel: LessonViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speaking by viewModel.speaking.collectAsStateWithLifecycle()
    val actions =
        remember(viewModel) {
            ExerciseActions(
                speak = viewModel::speak,
                submitText = viewModel::submitText,
                submitTiles = viewModel::submitTiles,
                submitDialogue = viewModel::submitDialogue,
                submitMatch = viewModel::submitMatch,
                submitSpeaking = viewModel::submitSpeaking,
                matchesSpeech = { alternatives ->
                    val exercise =
                        viewModel.state.value.current
                            ?.exercise as? ShadowingExercise
                    exercise != null && viewModel.matchesSpeech(exercise, alternatives)
                },
                listen = {
                    @Suppress("NewApi") // the speaking panel only offers recognition on API 31+
                    viewModel.listen()
                },
                onRecognitionUnavailable = viewModel::onRecognitionUnavailable,
                startRecording = viewModel::startRecording,
                stopRecording = viewModel::stopRecording,
                playRecording = viewModel::playRecording,
            )
        }
    LessonScreen(
        state = state,
        speakingText = speaking,
        actions = actions,
        onContinue = viewModel::continueNext,
        onClose = {
            viewModel.stopAudio()
            onClose()
        },
    )
}

@Composable
fun LessonScreen(
    state: LessonUiState,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmExit by rememberSaveable { mutableStateOf(false) }
    val inProgress = state.current != null && state.finished == null && state.outOfHeartsMinutes == null
    BackHandler(enabled = inProgress) { confirmExit = true }

    Surface(modifier.fillMaxSize()) {
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }

            state.notFound -> {
                MessageScreen(stringResource(R.string.lesson_not_found), null, onClose)
            }

            state.noMistakes -> {
                MessageScreen(
                    stringResource(R.string.lesson_mistakes_empty_title),
                    stringResource(R.string.lesson_mistakes_empty_body),
                    onClose,
                )
            }

            state.finished != null -> {
                LessonSummaryScreen(state.finished.summary, onDone = onClose)
            }

            state.outOfHeartsMinutes != null -> {
                OutOfHeartsScreen(state.outOfHeartsMinutes, onClose)
            }

            state.current != null -> {
                ActiveLesson(state, speakingText, actions, onContinue, onClose = { confirmExit = true })
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text(stringResource(R.string.lesson_exit_title)) },
            text = { Text(stringResource(R.string.lesson_exit_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmExit = false
                    onClose()
                }) { Text(stringResource(R.string.lesson_exit_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmExit = false }) { Text(stringResource(R.string.lesson_exit_stay)) }
            },
        )
    }
}

@Composable
private fun ActiveLesson(
    state: LessonUiState,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
    onClose: () -> Unit,
) {
    val current = state.current ?: return
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state.feedback) {
        when (state.feedback?.grade) {
            Grade.CORRECT -> haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            Grade.WRONG -> haptics.performHapticFeedback(HapticFeedbackType.Reject)
            else -> Unit
        }
    }
    // Autoplay the phrase the exercise is about, once per exercise.
    LaunchedEffect(current.key) {
        if (!state.prefs.autoplay) return@LaunchedEffect
        when (val e = current.exercise) {
            is ListenExercise -> actions.speak(e.lt, false)
            is ShadowingExercise -> actions.speak(e.lt, false)
            is WordBankExercise -> if (e.direction == Direction.LT_RU) actions.speak(e.prompt, false)
            is TranslateExercise -> if (e.direction == Direction.LT_RU) actions.speak(e.prompt, false)
            else -> Unit
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        LessonTopBar(state, onClose)
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = current,
                contentKey = { it.key },
                transitionSpec = {
                    (slideInHorizontally(tween(KalbukasMotion.MEDIUM_MS)) { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally(tween(KalbukasMotion.MEDIUM_MS)) { -it / 3 } + fadeOut())
                },
                label = "exercise",
            ) { shown ->
                val env =
                    ExerciseEnv(
                        actions = actions,
                        prefs = state.prefs,
                        locked = state.feedback != null,
                        speakingText = speakingText,
                        lastGrade = state.feedback?.grade,
                    )
                Column {
                    if (shown.attempt > 0) {
                        Text(
                            stringResource(R.string.lesson_repeat_badge),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(start = 20.dp, top = 8.dp),
                        )
                    }
                    ExerciseContent(shown, env, state)
                }
            }
            FeedbackOverlay(
                feedback = state.feedback,
                speakingText = speakingText,
                actions = actions,
                onContinue = onContinue,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun FeedbackOverlay(
    feedback: Feedback?,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keeps the last feedback while the panel slides out.
    var shown by remember { mutableStateOf(feedback) }
    if (feedback != null) shown = feedback
    AnimatedVisibility(
        visible = feedback != null,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        shown?.let { FeedbackPanel(it, speakingText, actions, onContinue) }
    }
}

@Composable
private fun ExerciseContent(
    current: CurrentExercise,
    env: ExerciseEnv,
    state: LessonUiState,
) {
    when (val e = current.exercise) {
        is WordBankExercise -> {
            WordBankContent(current, e, env)
        }

        is TranslateExercise -> {
            TranslateContent(current, e, env)
        }

        is ClozeExercise -> {
            if (e.options.isNullOrEmpty()) ClozeTypeContent(current, e, env) else ClozeChoiceContent(current, e, env)
        }

        is ListenExercise -> {
            if (e.mode ==
                ListenMode.ASSEMBLE
            ) {
                ListenAssembleContent(current, e, env)
            } else {
                ListenTypeContent(current, e, env)
            }
        }

        is MatchPairsExercise -> {
            MatchPairsContent(current, e, env)
        }

        is DialogueChoiceExercise -> {
            DialogueContent(current, e, env)
        }

        is ShadowingExercise -> {
            ShadowingContent(current, e, env, state.speakingMode)
        }
    }
}

@Composable
private fun LessonTopBar(
    state: LessonUiState,
    onClose: () -> Unit,
) {
    val progress by animateFloatAsState(
        state.progress,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.Emphasized),
        label = "lesson-progress",
    )
    val percent = (state.progress * PERCENT).toInt()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.lesson_close))
        }
        val progressLabel = stringResource(R.string.lesson_progress, percent)
        LinearProgressIndicator(
            progress = { progress },
            modifier =
                Modifier
                    .weight(1f)
                    .height(12.dp)
                    .semantics { contentDescription = progressLabel },
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        AnimatedVisibility(
            visible = state.combo >= COMBO_VISIBLE,
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    painterResource(R.drawable.ic_flame),
                    contentDescription = null,
                    tint = KalbukasTheme.colors.streak,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    stringResource(R.string.lesson_combo, state.combo),
                    style = MaterialTheme.typography.labelLarge,
                    color = KalbukasTheme.colors.streak,
                )
            }
        }
        state.hearts?.let { hearts ->
            val label = stringResource(R.string.lesson_hearts, hearts)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = label },
            ) {
                Icon(
                    painterResource(R.drawable.ic_heart),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
                Text("$hearts", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FeedbackPanel(
    feedback: Feedback,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
) {
    val good = feedback.grade != Grade.WRONG
    val accent = if (good) KalbukasTheme.colors.success else MaterialTheme.colorScheme.error
    val container = if (good) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.errorContainer
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 8.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(container)
                .padding(20.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(
                    painterResource(if (good) R.drawable.ic_check else R.drawable.ic_wrong),
                    contentDescription = null,
                    tint = accent,
                )
                Text(
                    feedbackTitle(feedback),
                    style = MaterialTheme.typography.titleLarge,
                    color = accent,
                    modifier = Modifier.weight(1f),
                )
                feedback.audioText?.let { text ->
                    AudioButton(
                        onClick = { actions.speak(text, false) },
                        playing = speakingText == text,
                        size = 44.dp,
                        contentDescription = stringResource(R.string.feedback_play_answer),
                    )
                }
            }
            feedbackBody(feedback)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            feedback.expected?.takeIf { feedback.verdict != VerdictKind.CORRECT }?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            feedback.pairsToRemember.forEach { Text(it, style = MaterialTheme.typography.titleMedium) }
            feedback.explanation?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.lesson_continue), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun feedbackTitle(feedback: Feedback): String =
    when {
        feedback.grade == Grade.NEUTRAL -> {
            stringResource(R.string.feedback_speaking_skipped)
        }

        feedback.grade == Grade.WRONG -> {
            stringResource(R.string.feedback_wrong_title)
        }

        feedback.verdict == null && feedback.pairsToRemember.isEmpty() && feedback.expected == null -> {
            stringResource(R.string.feedback_correct_alt2)
        }

        else -> {
            stringResource(PRAISE[(feedback.expected?.length ?: 0) % PRAISE.size])
        }
    }

@Composable
private fun feedbackBody(feedback: Feedback): String? =
    when {
        feedback.pairsToRemember.isNotEmpty() -> stringResource(R.string.feedback_match_wrong)
        feedback.verdict == VerdictKind.CORRECT_DIACRITICS -> stringResource(R.string.feedback_diacritics)
        feedback.verdict == VerdictKind.CORRECT_TYPO -> stringResource(R.string.feedback_typo)
        feedback.grade == Grade.WRONG && feedback.diacriticsOnly -> stringResource(R.string.feedback_diacritics_strict)
        feedback.grade == Grade.WRONG && feedback.expected != null -> stringResource(R.string.feedback_wrong)
        else -> null
    }

@Composable
private fun MessageScreen(
    title: String,
    body: String?,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PlaceholderContent(icon = R.drawable.ic_mistakes, title = title, body = body.orEmpty())
        Button(onClick = onClose, modifier = Modifier.padding(top = 24.dp)) {
            Text(stringResource(R.string.action_back))
        }
    }
}

@Composable
private fun OutOfHeartsScreen(
    minutes: Long,
    onClose: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painterResource(R.drawable.ic_heart),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(72.dp),
        )
        Text(stringResource(R.string.out_of_hearts_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.out_of_hearts_body), style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(R.string.out_of_hearts_next, minutes.toInt()), style = MaterialTheme.typography.titleMedium)
        Button(onClick = onClose) { Text(stringResource(R.string.action_back)) }
    }
}

private val PRAISE = listOf(R.string.feedback_correct, R.string.feedback_correct_alt, R.string.feedback_correct_alt2)
private const val PERCENT = 100
private const val COMBO_VISIBLE = 3

@Preview(name = "Light")
@Composable
private fun LessonScreenLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LessonScreen(previewState, null, ExerciseActions.Preview, {}, {}) }
}

@Preview(name = "Dark")
@Composable
private fun LessonScreenDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        LessonScreen(previewState.copy(feedback = previewFeedback), null, ExerciseActions.Preview, {}, {})
    }
}

private val previewState =
    LessonUiState(
        loading = false,
        current =
            CurrentExercise(
                WordBankExercise(
                    "p.e1",
                    Direction.RU_LT,
                    "Я пью кофе.",
                    listOf("Aš", "geriu", "kavą"),
                    distractors = listOf("kava"),
                ),
                attempt = 0,
                tiles = listOf("kavą", "Aš", "kava", "geriu"),
            ),
        progress = 0.4f,
        combo = 3,
    )

private val previewFeedback =
    Feedback(grade = Grade.CORRECT, verdict = VerdictKind.CORRECT_DIACRITICS, expected = "Aš geriu kavą.")
