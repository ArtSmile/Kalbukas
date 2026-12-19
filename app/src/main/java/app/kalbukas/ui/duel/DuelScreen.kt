package app.kalbukas.ui.duel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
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
import app.kalbukas.ui.components.PlaceholderContent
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuelScreen(
    state: DuelUiState,
    onAnswer: (Int) -> Unit,
    onPlayAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.duel_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                },
                actions = {
                    if (state.outcome == null && !state.loading && !state.empty) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 16.dp),
                        ) {
                            Text(
                                stringResource(R.string.duel_seconds, state.remainingSec),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
                        Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ScoreBars(state)
                        val q = state.currentQuestion
                        if (q != null) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        stringResource(R.string.duel_prompt),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        q.promptLt,
                                        style = MaterialTheme.typography.headlineMedium,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                q.optionsRu.forEachIndexed { idx, opt ->
                                    val chosen = state.selectedOption == idx
                                    val isCorrect = idx == q.correctIndex
                                    val bg =
                                        when {
                                            state.selectedOption == null -> MaterialTheme.colorScheme.surface
                                            isCorrect -> KalbukasTheme.colors.successContainer
                                            chosen -> MaterialTheme.colorScheme.errorContainer
                                            else -> MaterialTheme.colorScheme.surface
                                        }
                                    val border =
                                        when {
                                            state.selectedOption == null -> MaterialTheme.colorScheme.outlineVariant
                                            isCorrect -> KalbukasTheme.colors.success
                                            chosen -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.outlineVariant
                                        }
                                    Surface(
                                        onClick = {
                                            if (idx == q.correctIndex) haptics.confirm() else haptics.reject()
                                            onAnswer(idx)
                                        },
                                        enabled = state.selectedOption == null,
                                        shape = MaterialTheme.shapes.medium,
                                        color = bg,
                                        border = BorderStroke(1.5.dp, border),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    ) {
                                        Box(
                                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(opt, style = MaterialTheme.typography.titleMedium)
                                        }
                                    }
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
private fun ScoreBars(state: DuelUiState) {
    val maxScore = maxOf(10, state.playerScore, state.botScore).toFloat()
    val playerFrac by animateFloatAsState(state.playerScore / maxScore, KalbukasMotion.gentleSpring(), label = "p")
    val botFrac by animateFloatAsState(state.botScore / maxScore, KalbukasMotion.gentleSpring(), label = "b")
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DuelBarRow(
                stringResource(R.string.duel_you),
                state.playerScore,
                playerFrac,
                MaterialTheme.colorScheme.primary,
            )
            DuelBarRow(
                state.bot?.name ?: "Bot",
                state.botScore,
                botFrac,
                MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun DuelBarRow(
    label: String,
    score: Int,
    fraction: Float,
    color: androidx.compose.ui.graphics.Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("$score", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(10.dp).clip(CircleShape),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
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
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(84.dp).background(accent.copy(alpha = 0.16f), CircleShape),
        ) {
            Icon(
                painterResource(if (outcome.won) R.drawable.ic_star else R.drawable.ic_tab_league),
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(40.dp),
            )
        }
        Text(
            stringResource(if (outcome.won) R.string.duel_win_title else R.string.duel_loss_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.duel_score_summary, outcome.playerScore, outcome.botName, outcome.botScore),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            stringResource(R.string.summary_xp, outcome.xpEarned),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Button(onClick = onPlayAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.duel_again))
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.review_done))
        }
    }
}

private val previewDuelState =
    DuelUiState(
        loading = false,
        bot = BotProfile("b.ruta", "Rūta", "stork"),
        questions = listOf(DuelQuestion("q1", "kava", listOf("кофе", "чай", "молоко", "вода"), 0)),
        playerScore = 5,
        botScore = 4,
        elapsedMs = 35_000L,
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun DuelLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { DuelScreen(previewDuelState, {}, {}, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun DuelDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { DuelScreen(previewDuelState, {}, {}, {}) }
}
