package app.kalbukas.ui.duel

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.kalbukas.R
import app.kalbukas.domain.engine.duel.GhostTimeline
import app.kalbukas.domain.engine.lesson.Rewards
import app.kalbukas.domain.engine.random.SplitMix64
import app.kalbukas.domain.model.BotProfile
import app.kalbukas.domain.model.DuelOutcome
import app.kalbukas.domain.model.DuelQuestion
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.repository.DuelRepository
import app.kalbukas.platform.audio.LocalSoundEffects
import app.kalbukas.ui.components.BotAvatarBadge
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.SessionRoundIconButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject
import kotlin.math.roundToInt

data class DuelUiState(
    val loading: Boolean = true,
    val empty: Boolean = false,
    val bot: BotProfile? = null,
    val questions: List<DuelQuestion> = emptyList(),
    val questionIndex: Int = 0,
    val playerScore: Int = 0,
    val botScore: Int = 0,
    val elapsedMs: Long = 0L,
    val durationMs: Long = GhostTimeline.DUEL_DURATION_MS,
    val selectedOption: Int? = null,
    val lastCorrect: Boolean? = null,
    val outcome: DuelOutcome? = null,
) {
    val currentQuestion: DuelQuestion? get() = questions.getOrNull(questionIndex)
    val remainingSec: Int get() = ((durationMs - elapsedMs).coerceAtLeast(0L) / 1000L).toInt()
}

@HiltViewModel
class DuelViewModel
    @Inject
    constructor(
        private val duel: DuelRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(DuelUiState())
        val state: StateFlow<DuelUiState> = mutableState.asStateFlow()

        private var timeline: GhostTimeline? = null
        private var playerLastCorrectMs: Long? = null
        private var timerJob: Job? = null
        private var finished = false

        init {
            startNewDuel()
        }

        fun startNewDuel() {
            timerJob?.cancel()
            finished = false
            playerLastCorrectMs = null
            viewModelScope.launch {
                val now = clock.instant()
                val seed = SplitMix64.seedOf("duel:${now.toEpochMilli()}")
                val (bot, tierAndArch) = duel.pickOpponent(preferredBotId = null)
                val questions = duel.generateQuestions(seed, count = 40)
                if (questions.isEmpty()) {
                    mutableState.value = DuelUiState(loading = false, empty = true)
                    return@launch
                }
                val ghost = GhostTimeline.generate(seed, tierAndArch.first, tierAndArch.second)
                timeline = ghost
                mutableState.value =
                    DuelUiState(loading = false, bot = bot, questions = questions, durationMs = ghost.durationMs)
                runTimer(ghost)
            }
        }

        private fun runTimer(ghost: GhostTimeline) {
            timerJob =
                viewModelScope.launch {
                    var elapsed = 0L
                    while (elapsed < ghost.durationMs && !finished) {
                        delay(TICK_MS)
                        elapsed = (elapsed + TICK_MS).coerceAtMost(ghost.durationMs)
                        mutableState.update { it.copy(elapsedMs = elapsed, botScore = ghost.scoreAt(elapsed)) }
                    }
                    if (!finished) finishDuel()
                }
        }

        fun answer(optionIndex: Int) {
            val s = mutableState.value
            val q = s.currentQuestion ?: return
            if (s.selectedOption != null || s.outcome != null) return
            val correct = optionIndex == q.correctIndex
            if (correct) playerLastCorrectMs = s.elapsedMs
            mutableState.update {
                it.copy(
                    selectedOption = optionIndex,
                    lastCorrect = correct,
                    playerScore = if (correct) it.playerScore + 1 else it.playerScore,
                )
            }
            viewModelScope.launch {
                delay(FEEDBACK_MS)
                val current = mutableState.value
                if (current.outcome != null) return@launch
                if (current.questionIndex + 1 >= current.questions.size) {
                    finishDuel()
                } else {
                    mutableState.update {
                        it.copy(questionIndex = it.questionIndex + 1, selectedOption = null, lastCorrect = null)
                    }
                }
            }
        }

        private fun finishDuel() {
            if (finished) return
            finished = true
            timerJob?.cancel()
            val s = mutableState.value
            val ghost = timeline ?: return
            val bot = s.bot ?: return
            val elapsed = s.elapsedMs.coerceAtMost(ghost.durationMs)
            val botScore = ghost.scoreAt(elapsed)
            val won = ghost.playerWon(s.playerScore, playerLastCorrectMs, elapsed)
            val xp = if (won) Rewards.DUEL_WIN_XP else Rewards.DUEL_LOSS_XP
            val outcome =
                DuelOutcome(
                    botProfileId = bot.id,
                    botName = bot.name,
                    botAvatar = bot.avatar,
                    playerScore = s.playerScore,
                    botScore = botScore,
                    playerLastCorrectMs = playerLastCorrectMs,
                    botLastCorrectMs = ghost.lastCorrectTimeAt(elapsed),
                    won = won,
                    xpEarned = xp,
                )
            mutableState.update { it.copy(botScore = botScore, outcome = outcome) }
            viewModelScope.launch { duel.recordResult(outcome, clock.instant()) }
        }

        override fun onCleared() {
            timerJob?.cancel()
        }

        private companion object {
            const val TICK_MS = 250L
            const val FEEDBACK_MS = 320L
        }
    }

@Composable
fun DuelRoute(
    onBack: () -> Unit,
    viewModel: DuelViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DuelScreen(state, onAnswer = viewModel::answer, onPlayAgain = viewModel::startNewDuel, onBack = onBack)
}

@Composable
fun DuelScreen(
    state: DuelUiState,
    onAnswer: (Int) -> Unit,
    onPlayAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val inMatch = state.outcome == null && !state.loading && !state.empty
    Surface(
        modifier = modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        Column(Modifier.fillMaxSize()) {
            DuelTopBar(
                state = state,
                inMatch = inMatch,
                onBack = {
                    haptics.tap()
                    onBack()
                },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    }

                    state.empty -> {
                        PlaceholderContent(R.drawable.ic_star, stringResource(R.string.duel_empty), "")
                    }

                    state.outcome != null -> {
                        DuelOutcomeView(state.outcome, onPlayAgain, onBack)
                    }

                    else -> {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            LiveRaceCard(state)
                            val q = state.currentQuestion
                            if (q != null) {
                                AnimatedContent(
                                    targetState = q,
                                    contentKey = { it.id },
                                    transitionSpec = {
                                        (
                                            slideInHorizontally(tween(KalbukasMotion.SHORT_MS)) { it / 4 } +
                                                fadeIn(tween(KalbukasMotion.SHORT_MS))
                                        ) togetherWith (
                                            slideOutHorizontally(tween(KalbukasMotion.FAST_MS)) { -it / 5 } +
                                                fadeOut(tween(KalbukasMotion.FAST_MS))
                                        )
                                    },
                                    label = "duel-question",
                                ) { question ->
                                    DuelQuestionPanel(state, question, haptics, onAnswer)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuelTopBar(
    state: DuelUiState,
    inMatch: Boolean,
    onBack: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SessionRoundIconButton(
            iconRes = R.drawable.ic_close,
            contentDescription = stringResource(R.string.action_close),
            onClick = onBack,
        )
        if (inMatch) {
            Text(
                text = stringResource(R.string.duel_progress_label, state.questionIndex + 1),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            val statusText =
                when {
                    state.playerScore > state.botScore -> R.string.duel_live_lead
                    state.playerScore == state.botScore -> R.string.duel_live_tie
                    else -> R.string.duel_live_behind
                }
            val statusBg =
                when {
                    state.playerScore > state.botScore -> baltic.successContainer
                    state.playerScore == state.botScore -> scheme.surfaceContainerHigh
                    else -> scheme.errorContainer
                }
            val statusFg =
                when {
                    state.playerScore > state.botScore -> baltic.onSuccessContainer
                    state.playerScore == state.botScore -> scheme.onSurfaceVariant
                    else -> scheme.onErrorContainer
                }
            TintedPill(text = stringResource(statusText), containerColor = statusBg, contentColor = statusFg)
            DuelTimerBadge(state.remainingSec)
        } else {
            Text(
                text = stringResource(R.string.duel_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DuelTimerBadge(
    secondsLeft: Int,
    modifier: Modifier = Modifier,
) {
    val urgent = secondsLeft <= 15
    val scheme = MaterialTheme.colorScheme
    val pulse =
        if (urgent) {
            val pulseTransition = rememberInfiniteTransition(label = "duel-timer")
            val animated by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.09f,
                animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
                label = "duel-timer-scale",
            )
            animated
        } else {
            1f
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 3.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = if (urgent) scheme.errorContainer else scheme.primaryContainer,
            border = BorderStroke(1.dp, if (urgent) scheme.error else scheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.scale(pulse),
        ) {
            Text(
                stringResource(R.string.duel_seconds, secondsLeft),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (urgent) scheme.onErrorContainer else scheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun LiveRaceCard(state: DuelUiState) {
    val scheme = MaterialTheme.colorScheme
    val maxScore = maxOf(12, state.playerScore + 2, state.botScore + 2).toFloat()
    val playerFrac by animateFloatAsState(
        (state.playerScore / maxScore).coerceIn(0f, 1f),
        KalbukasMotion.gentleSpring(),
        label = "race-player",
    )
    val botFrac by animateFloatAsState(
        (state.botScore / maxScore).coerceIn(0f, 1f),
        KalbukasMotion.gentleSpring(),
        label = "race-bot",
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            RaceTrackRow(
                label = stringResource(R.string.duel_you),
                score = state.playerScore,
                fraction = playerFrac,
                color = scheme.primary,
                avatar = {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(28.dp).background(scheme.primary, CircleShape),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_tab_profile),
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                },
            )
            RaceTrackRow(
                label = state.bot?.name ?: "Bot",
                score = state.botScore,
                fraction = botFrac,
                color = scheme.secondary,
                avatar = { BotAvatarBadge(state.bot?.name ?: "B", state.bot?.avatar ?: "bear", size = 28.dp) },
            )
        }
    }
}

@Composable
private fun RaceTrackRow(
    label: String,
    score: Int,
    fraction: Float,
    color: Color,
    avatar: @Composable () -> Unit,
) {
    var lastScore by remember { mutableIntStateOf(score) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(score) {
        if (score > lastScore) {
            pop.snapTo(1.28f)
            pop.animateTo(1f, KalbukasMotion.snappySpring())
        }
        lastScore = score
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        avatar()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(
                    "$score",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.scale(pop.value),
                )
            }
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth().height(12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val trackW = maxWidth
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                )
                Box(
                    Modifier
                        .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                        .height(10.dp)
                        .clip(CircleShape)
                        .background(color),
                )
                // Moving runner marker
                Box(
                    Modifier
                        .offset {
                            val px = ((trackW - 12.dp).toPx() * fraction).roundToInt().coerceAtLeast(0)
                            IntOffset(px, 0)
                        }.size(12.dp)
                        .background(color, CircleShape)
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun DuelQuestionPanel(
    state: DuelUiState,
    question: DuelQuestion,
    haptics: app.kalbukas.ui.components.KalbukasHaptics,
    onAnswer: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val sfx = LocalSoundEffects.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shadowElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.duel_prompt),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    question.promptLt,
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            question.optionsRu.forEachIndexed { idx, opt ->
                val chosen = state.selectedOption == idx
                val isCorrect = idx == question.correctIndex
                val bg by animateColorAsState(
                    targetValue =
                        when {
                            state.selectedOption == null -> scheme.surface
                            isCorrect -> baltic.successContainer
                            chosen -> scheme.errorContainer
                            else -> scheme.surface
                        },
                    animationSpec = tween(KalbukasMotion.FAST_MS),
                    label = "duel-opt-bg-$idx",
                )
                val border by animateColorAsState(
                    targetValue =
                        when {
                            state.selectedOption == null -> scheme.outlineVariant
                            isCorrect -> baltic.success
                            chosen -> scheme.error
                            else -> scheme.outlineVariant
                        },
                    animationSpec = tween(KalbukasMotion.FAST_MS),
                    label = "duel-opt-border-$idx",
                )
                val shake = remember(question.id, idx) { Animatable(0f) }
                LaunchedEffect(chosen, state.selectedOption) {
                    if (chosen && !isCorrect) {
                        listOf(-8f, 8f, -5f, 5f, 0f).forEach { shake.animateTo(it, tween(45)) }
                    }
                }
                Surface(
                    onClick = {
                        if (idx == question.correctIndex) {
                            haptics.confirm()
                            sfx.playCorrect()
                        } else {
                            haptics.reject()
                            sfx.playWrong()
                        }
                        onAnswer(idx)
                    },
                    enabled = state.selectedOption == null,
                    shape = MaterialTheme.shapes.medium,
                    color = bg,
                    border = BorderStroke(1.5.dp, border),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(shake.value.dp.roundToPx(), 0) }
                            .heightIn(min = 56.dp),
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(opt, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (state.selectedOption != null && (isCorrect || chosen)) {
                            Icon(
                                painterResource(if (isCorrect) R.drawable.ic_check else R.drawable.ic_wrong),
                                contentDescription = null,
                                tint = if (isCorrect) baltic.success else scheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuelOutcomeView(
    outcome: DuelOutcome,
    onPlayAgain: () -> Unit,
    onBack: () -> Unit,
) {
    val baltic = KalbukasTheme.colors
    val accent = if (outcome.won) baltic.success else MaterialTheme.colorScheme.secondary
    val crestScale = remember { Animatable(0.55f) }
    val confetti = remember { Animatable(0f) }
    val haptics = rememberKalbukasHaptics()

    LaunchedEffect(outcome) {
        if (outcome.won) haptics.confirm() else haptics.tap()
        launch { crestScale.animateTo(1f, KalbukasMotion.snappySpring()) }
        if (outcome.won) launch { confetti.animateTo(1f, tween(KalbukasMotion.CONFETTI_MS, easing = LinearEasing)) }
    }

    Box(Modifier.fillMaxSize().systemBarsPadding()) {
        if (outcome.won) DuelConfetti(confetti.value, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(112.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .scale(crestScale.value)
                            .size(96.dp)
                            .background(accent.copy(alpha = 0.16f), CircleShape)
                            .border(2.dp, accent.copy(alpha = 0.45f), CircleShape),
                ) {
                    Icon(
                        painterResource(if (outcome.won) R.drawable.ic_star else R.drawable.ic_tab_league),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }
            Text(
                stringResource(if (outcome.won) R.string.duel_win_title else R.string.duel_loss_title),
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
            )
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Text(
                    stringResource(R.string.duel_score_summary, outcome.playerScore, outcome.botName, outcome.botScore),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
            AnimatedContent(
                targetState = outcome.xpEarned,
                transitionSpec = { (scaleIn() + fadeIn()) togetherWith fadeOut() },
                label = "duel-xp",
            ) { xp ->
                Text(
                    stringResource(R.string.summary_xp, xp),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = {
                    haptics.tap()
                    onPlayAgain()
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Text(stringResource(R.string.duel_again))
            }
            OutlinedButton(
                onClick = {
                    haptics.tap()
                    onBack()
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.review_done))
            }
        }
    }
}

@Composable
private fun DuelConfetti(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val colors =
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            KalbukasTheme.colors.success,
            KalbukasTheme.colors.gold,
        )
    val pieces =
        remember {
            val rng = SplitMix64(1990L)
            List(42) {
                Triple(rng.nextDouble().toFloat(), rng.nextDouble().toFloat() * 0.3f, rng.nextInt(colors.size))
            }
        }
    if (progress <= 0f || progress >= 1f) return
    Canvas(modifier) {
        pieces.forEachIndexed { i, (xFrac, delay, cIdx) ->
            val t = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (t <= 0f) return@forEachIndexed
            val x = xFrac * size.width
            val y = -16f + t * (0.85f + (i % 4) * 0.1f) * size.height
            rotate(t * 360f * (if (i % 2 == 0) 1 else -1), pivot = Offset(x, y)) {
                drawRoundRect(
                    color = colors[cIdx].copy(alpha = (1f - t * t) * 0.85f),
                    topLeft = Offset(x, y),
                    size = Size(16f, 8f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
            }
        }
    }
}

private val previewDuelState =
    DuelUiState(
        loading = false,
        bot = BotProfile("b.ruta", "Rūta", "stork"),
        questions = listOf(DuelQuestion("q1", "kava", listOf("кофе", "чай", "молоко", "вода"), 0)),
        playerScore = 6,
        botScore = 4,
        elapsedMs = 45_000L,
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun DuelLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { DuelScreen(previewDuelState, {}, {}, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun DuelDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { DuelScreen(previewDuelState.copy(elapsedMs = 109_000L), {}, {}, {}) }
}
