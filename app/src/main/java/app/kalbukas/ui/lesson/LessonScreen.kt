package app.kalbukas.ui.lesson

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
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
import app.kalbukas.ui.components.rememberKalbukasHaptics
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

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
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
                LessonSummaryScreen(
                    summary = state.finished.summary,
                    onDone = onClose,
                    newCards = state.finished.newCards,
                    leagueRank = state.finished.leagueRank,
                    leagueTierName = state.finished.leagueTierName,
                    quests = state.finished.quests,
                )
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
    val haptics = rememberKalbukasHaptics()
    LaunchedEffect(state.feedback) {
        when (state.feedback?.grade) {
            Grade.CORRECT -> haptics.confirm()
            Grade.WRONG -> haptics.reject()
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
                    val enter =
                        slideInHorizontally(
                            tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.EmphasizedDecel),
                        ) { it / 4 } +
                            fadeIn(tween(KalbukasMotion.MEDIUM_MS)) +
                            scaleIn(
                                initialScale = 0.97f,
                                animationSpec =
                                    tween(
                                        KalbukasMotion.MEDIUM_MS,
                                        easing = KalbukasMotion.EmphasizedDecel,
                                    ),
                            )
                    val exit =
                        slideOutHorizontally(
                            tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedAccel),
                        ) { -it / 5 } +
                            fadeOut(tween(KalbukasMotion.SHORT_MS))
                    (enter togetherWith exit).using(SizeTransform(clip = false))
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
                        RepeatBadge(Modifier.padding(start = 20.dp, top = 6.dp))
                    }
                    ExerciseContent(shown, env, state)
                }
            }
            FeedbackOverlay(
                feedback = state.feedback,
                combo = state.combo,
                speakingText = speakingText,
                actions = actions,
                onContinue = onContinue,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun RepeatBadge(modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.tertiary
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Text(
            text = stringResource(R.string.lesson_repeat_badge),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun FeedbackOverlay(
    feedback: Feedback?,
    combo: Int,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Keeps the last feedback while the panel slides out.
    var shown by remember { mutableStateOf(feedback) }
    var shownCombo by remember { mutableIntStateOf(combo) }
    if (feedback != null) {
        shown = feedback
        shownCombo = combo
    }
    AnimatedVisibility(
        visible = feedback != null,
        enter =
            slideInVertically(tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.EmphasizedDecel)) { it } +
                fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit =
            slideOutVertically(tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedAccel)) { it } +
                fadeOut(tween(KalbukasMotion.FAST_MS)),
        modifier = modifier,
    ) {
        shown?.let { FeedbackPanel(it, shownCombo, speakingText, actions, onContinue) }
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
            if (e.mode == ListenMode.ASSEMBLE) {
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
    val haptics = rememberKalbukasHaptics()
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = {
                haptics.tap()
                onClose()
            },
        ) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.lesson_close))
        }
        BalticProgressBar(
            progress = state.progress,
            modifier = Modifier.weight(1f),
        )
        ComboBadge(combo = state.combo)
        state.hearts?.let { hearts ->
            HeartsBadge(hearts = hearts)
        }
    }
}

@Composable
private fun BalticProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "lesson-progress",
    )
    var lastProgress by remember { mutableFloatStateOf(clamped) }
    val sheen = remember { Animatable(0f) }
    LaunchedEffect(clamped) {
        if (clamped > lastProgress) {
            sheen.snapTo(0f)
            sheen.animateTo(1f, tween(KalbukasMotion.LONG_MS, easing = KalbukasMotion.Emphasized))
        }
        lastProgress = clamped
    }

    val percent = (clamped * PERCENT).toInt()
    val progressLabel = stringResource(R.string.lesson_progress, percent)
    val modern = KalbukasTheme.isModern
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val trackColor = if (modern) scheme.surface else scheme.surfaceContainerHighest
    val trackBorder = scheme.onBackground.copy(alpha = 0.22f)
    val fillStart = scheme.primary
    val fillEnd = tokens.gintarai
    val modernFill = if (clamped >= 1f) tokens.success else scheme.primary
    val shineColor = scheme.onPrimary

    Canvas(
        modifier =
            modifier
                .height(12.dp)
                .clip(CircleShape)
                .semantics { contentDescription = progressLabel },
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        if (modern) {
            drawRoundRect(color = trackColor, cornerRadius = radius)
            val stroke = 1.dp.toPx()
            drawRoundRect(
                color = trackBorder,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = radius,
                style = Stroke(width = stroke),
            )
            val inset = 2.dp.toPx()
            val innerWidth = (size.width - inset * 2f).coerceAtLeast(0f)
            val innerHeight = (size.height - inset * 2f).coerceAtLeast(0f)
            val fillWidth = (innerWidth * animatedProgress).coerceAtLeast(0f)
            if (fillWidth > 0f && innerHeight > 0f) {
                val fillRadius = CornerRadius(innerHeight / 2f, innerHeight / 2f)
                drawRoundRect(
                    color = modernFill,
                    topLeft = Offset(inset, inset),
                    size = Size(fillWidth.coerceAtLeast(innerHeight).coerceAtMost(innerWidth), innerHeight),
                    cornerRadius = fillRadius,
                )
            }
        } else {
            drawRoundRect(color = trackColor, cornerRadius = radius)
            val fillWidth = (size.width * animatedProgress).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(fillStart, fillEnd), endX = fillWidth.coerceAtLeast(1f)),
                    size = Size(fillWidth, size.height),
                    cornerRadius = radius,
                )
                // Soft upper edge highlight gives the bar a calm amber-stone depth.
                val inset = size.height * 0.22f
                if (fillWidth > inset * 3f) {
                    drawRoundRect(
                        color = shineColor.copy(alpha = 0.22f),
                        topLeft = Offset(inset, size.height * 0.18f),
                        size = Size(fillWidth - inset * 2f, size.height * 0.24f),
                        cornerRadius = radius,
                    )
                }
                // Brief subtle gleam wave sweeping across when progress advances.
                if (sheen.value > 0f && sheen.value < 1f) {
                    val band = (fillWidth * 0.35f).coerceAtLeast(16.dp.toPx())
                    val sweepX = -band + (fillWidth + band) * sheen.value
                    drawRoundRect(
                        brush =
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, shineColor.copy(alpha = 0.32f), Color.Transparent),
                                startX = sweepX,
                                endX = sweepX + band,
                            ),
                        size = Size(fillWidth, size.height),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}

@Composable
private fun ComboBadge(combo: Int) {
    val haptics = rememberKalbukasHaptics()
    var lastCombo by remember { mutableIntStateOf(combo) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(combo) {
        if (combo >= COMBO_VISIBLE && combo > lastCombo) {
            if (combo in COMBO_MILESTONES) haptics.longPress()
            pop.snapTo(1f)
            pop.animateTo(1.22f, tween(KalbukasMotion.FAST_MS, easing = KalbukasMotion.EmphasizedDecel))
            pop.animateTo(1f, KalbukasMotion.snappySpring())
        }
        lastCombo = combo
    }

    val label = stringResource(R.string.lesson_combo, combo)
    AnimatedVisibility(
        visible = combo >= COMBO_VISIBLE,
        enter = scaleIn(KalbukasMotion.snappySpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit = scaleOut(tween(KalbukasMotion.SHORT_MS)) + fadeOut(tween(KalbukasMotion.SHORT_MS)),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        ) {
            val modern = KalbukasTheme.isModern
            val tokens = KalbukasTheme.colors
            Surface(
                shape = CircleShape,
                color = if (modern) tokens.pillOrangeBg else tokens.warningContainer,
                border = if (modern) null else BorderStroke(1.dp, tokens.streak.copy(alpha = 0.45f)),
                modifier =
                    Modifier
                        .scale(pop.value)
                        .semantics(mergeDescendants = true) { contentDescription = label },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_flame),
                        contentDescription = null,
                        tint = if (modern) tokens.pillOrangeFg else tokens.streak,
                        modifier = Modifier.size(16.dp),
                    )
                    AnimatedContent(
                        targetState = combo,
                        transitionSpec = {
                            (slideInVertically { -it / 2 } + fadeIn(tween(KalbukasMotion.SHORT_MS))) togetherWith
                                (slideOutVertically { it / 2 } + fadeOut(tween(KalbukasMotion.FAST_MS)))
                        },
                        label = "combo-count",
                    ) { shown ->
                        Text(
                            stringResource(R.string.lesson_combo_short, shown),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = KalbukasTheme.colors.streak,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeartsBadge(hearts: Int) {
    var lastHearts by remember { mutableIntStateOf(hearts) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(hearts) {
        if (hearts < lastHearts) {
            listOf(-6f, 6f, -3f, 3f, 0f).forEach { target ->
                shake.animateTo(target, tween(HEART_SHAKE_MS))
            }
        }
        lastHearts = hearts
    }
    val label = stringResource(R.string.lesson_hearts, hearts)
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier =
            Modifier
                .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                .semantics(mergeDescendants = true) { contentDescription = label },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_heart),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
            )
            Text(
                "$hearts",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

private data class FeedbackPalette(
    val container: Color,
    val content: Color,
    val accent: Color,
    val buttonContent: Color,
    val iconRes: Int,
)

@Composable
private fun FeedbackPanel(
    feedback: Feedback,
    combo: Int,
    speakingText: String?,
    actions: ExerciseActions,
    onContinue: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val softWarning =
        feedback.grade == Grade.CORRECT &&
            (feedback.verdict == VerdictKind.CORRECT_DIACRITICS || feedback.verdict == VerdictKind.CORRECT_TYPO)
    val palette =
        when {
            feedback.grade == Grade.WRONG -> {
                FeedbackPalette(
                    container = scheme.errorContainer,
                    content = scheme.onErrorContainer,
                    accent = scheme.error,
                    buttonContent = scheme.onError,
                    iconRes = R.drawable.ic_wrong,
                )
            }

            softWarning -> {
                FeedbackPalette(
                    container = baltic.warningContainer,
                    content = baltic.onWarningContainer,
                    accent = baltic.warning,
                    buttonContent = baltic.onWarning,
                    iconRes = R.drawable.ic_check,
                )
            }

            feedback.grade == Grade.NEUTRAL -> {
                FeedbackPalette(
                    container = scheme.surfaceContainerHigh,
                    content = scheme.onSurface,
                    accent = scheme.secondary,
                    buttonContent = scheme.onSecondary,
                    iconRes = R.drawable.ic_check,
                )
            }

            else -> {
                FeedbackPalette(
                    container = baltic.successContainer,
                    content = baltic.onSuccessContainer,
                    accent = baltic.success,
                    buttonContent = baltic.onSuccess,
                    iconRes = R.drawable.ic_check,
                )
            }
        }
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    Surface(
        color = palette.container,
        contentColor = palette.content,
        shadowElevation = 10.dp,
        shape = shape,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(30.dp).background(palette.accent, CircleShape),
                ) {
                    Icon(
                        painterResource(palette.iconRes),
                        contentDescription = null,
                        tint = palette.buttonContent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    feedbackTitle(feedback),
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.accent,
                    modifier = Modifier.weight(1f),
                )
                if (feedback.grade == Grade.CORRECT && combo >= COMBO_VISIBLE) {
                    Surface(
                        shape = CircleShape,
                        color = baltic.warningContainer,
                        border = BorderStroke(1.dp, baltic.streak.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_flame),
                                contentDescription = null,
                                tint = baltic.streak,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                stringResource(R.string.lesson_combo_bonus, combo),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = baltic.onWarningContainer,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                feedback.audioText?.let { text ->
                    AudioButton(
                        onClick = { actions.speak(text, false) },
                        playing = speakingText == text,
                        size = 48.dp,
                        contentDescription = stringResource(R.string.feedback_play_answer),
                    )
                }
            }
            feedbackBody(feedback)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.content)
            }
            feedback.expected?.takeIf { feedback.verdict != VerdictKind.CORRECT }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.content,
                )
            }
            feedback.pairsToRemember.forEach {
                Text(it, style = MaterialTheme.typography.titleMedium, color = palette.content)
            }
            feedback.explanation?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = palette.content.copy(alpha = 0.88f))
            }
            Button(
                onClick = {
                    haptics.tap()
                    onContinue()
                },
                shape = MaterialTheme.shapes.medium,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.buttonContent,
                    ),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 54.dp),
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
        Button(onClick = onClose, shape = MaterialTheme.shapes.medium, modifier = Modifier.padding(top = 24.dp)) {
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
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(92.dp).background(MaterialTheme.colorScheme.errorContainer, CircleShape),
        ) {
            Icon(
                painterResource(R.drawable.ic_heart),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(48.dp),
            )
        }
        Text(
            stringResource(R.string.out_of_hearts_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.out_of_hearts_body),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.out_of_hearts_next, minutes.toInt()),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Button(
            onClick = onClose,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        ) {
            Text(stringResource(R.string.action_back))
        }
    }
}

private val PRAISE = listOf(R.string.feedback_correct, R.string.feedback_correct_alt, R.string.feedback_correct_alt2)
private val COMBO_MILESTONES = setOf(3, 5, 8, 10)
private const val PERCENT = 100
private const val COMBO_VISIBLE = 3
private const val HEART_SHAKE_MS = 50

@Preview(name = "Light 360dp", widthDp = 360)
@Composable
private fun LessonScreenLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LessonScreen(previewState, null, ExerciseActions.Preview, {}, {}) }
}

@Preview(name = "Dark 360dp Feedback", widthDp = 360)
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
                    "Я пью кофе с молоком.",
                    listOf("Aš", "geriu", "kavą", "su", "pienu"),
                    distractors = listOf("kava", "pienas"),
                ),
                attempt = 0,
                tiles = listOf("kavą", "Aš", "pienu", "kava", "geriu", "su", "pienas"),
            ),
        progress = 0.45f,
        combo = 4,
        hearts = 5,
    )

private val previewFeedback =
    Feedback(grade = Grade.CORRECT, verdict = VerdictKind.CORRECT_DIACRITICS, expected = "Aš geriu kavą su pienu.")
