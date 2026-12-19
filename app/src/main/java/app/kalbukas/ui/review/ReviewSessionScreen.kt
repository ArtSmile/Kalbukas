package app.kalbukas.ui.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.engine.fsrs.FsrsCard
import app.kalbukas.domain.engine.fsrs.Rating
import app.kalbukas.domain.model.ReviewCard
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.highlighted
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasTheme
import java.time.Duration
import java.time.Instant

@Composable
fun ReviewSessionRoute(
    onClose: () -> Unit,
    viewModel: ReviewSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speaking by viewModel.speaking.collectAsStateWithLifecycle()
    ReviewSessionScreen(
        state = state,
        speaking = speaking,
        onSpeak = viewModel::speak,
        onReveal = viewModel::reveal,
        onRate = viewModel::rate,
        onClose = {
            viewModel.close()
            onClose()
        },
    )
}

@Composable
fun ReviewSessionScreen(
    state: ReviewSessionUiState,
    speaking: String?,
    onSpeak: (String) -> Unit,
    onReveal: () -> Unit,
    onRate: (Rating) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review_session_title)) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                },
                actions = {
                    if (state.card != null) {
                        Text(
                            stringResource(R.string.review_remaining, state.remaining),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(end = 16.dp),
                        )
                    }
                },
            )
        },
    ) { padding ->
        val card = state.card
        val finished = state.finished
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> {
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                }

                state.empty -> {
                    PlaceholderContent(
                        R.drawable.ic_tab_review,
                        stringResource(R.string.review_nothing_due),
                        stringResource(R.string.review_nothing_due_body),
                    )
                }

                finished != null -> {
                    FinishedContent(finished, onClose)
                }

                card != null -> {
                    CardContent(state, card, speaking, onSpeak, onReveal, onRate)
                }
            }
        }
    }
}

@Composable
private fun CardContent(
    state: ReviewSessionUiState,
    card: ReviewCard,
    speaking: String?,
    onSpeak: (String) -> Unit,
    onReveal: () -> Unit,
    onRate: (Rating) -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    Column(Modifier.fillMaxSize()) {
        val done = (state.total - state.remaining).coerceAtLeast(0)
        LinearProgressIndicator(
            progress = { if (state.total == 0) 0f else done.toFloat() / state.total },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                stringResource(R.string.review_question),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            highlighted(card.contextLt, card.highlight, MaterialTheme.colorScheme.primary),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.weight(1f),
                        )
                        AudioButton(
                            onClick = { onSpeak(card.contextLt) },
                            playing = speaking == card.contextLt,
                            size = 48.dp,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                    AnimatedVisibility(state.revealed, enter = fadeIn()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            HorizontalDivider()
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val word = if (state.showStress) card.wordStressed ?: card.word else card.word
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        word,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(card.translation, style = MaterialTheme.typography.titleMedium)
                                }
                                AudioButton(
                                    onClick = { onSpeak(card.wordAudio) },
                                    playing = speaking == card.wordAudio,
                                    size = 40.dp,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text(
                                card.contextRu,
                                style = MaterialTheme.typography.bodyLarge,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
            if (!state.revealed) {
                Button(
                    onClick = {
                        haptics.tap()
                        onReveal()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) { Text(stringResource(R.string.review_show_answer), style = MaterialTheme.typography.titleMedium) }
            } else {
                RatingButtons(state.intervals) {
                    haptics.tap()
                    onRate(it)
                }
            }
        }
    }
}

@Composable
private fun RatingButtons(
    intervals: Map<Rating, Duration>,
    onRate: (Rating) -> Unit,
) {
    val colors = KalbukasTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Rating.entries.forEach { rating ->
            val (label, color) =
                when (rating) {
                    Rating.AGAIN -> R.string.review_rating_again to MaterialTheme.colorScheme.error
                    Rating.HARD -> R.string.review_rating_hard to colors.warning
                    Rating.GOOD -> R.string.review_rating_good to colors.success
                    Rating.EASY -> R.string.review_rating_easy to MaterialTheme.colorScheme.secondary
                }
            val name = stringResource(label)
            val interval =
                intervals[rating]?.let { intervalLabel(it) }?.let { stringResource(it.format, it.value) }.orEmpty()
            val description = stringResource(R.string.review_rating_description, name, interval)
            RatingButton(name, interval, color, Modifier.weight(1f).semantics { contentDescription = description }) {
                onRate(rating)
            }
        }
    }
}

@Composable
private fun RatingButton(
    name: String,
    interval: String,
    color: Color,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = MaterialTheme.shapes.medium,
        contentPadding = ButtonDefaults.TextButtonContentPadding,
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Text(interval, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun FinishedContent(
    result: ReviewResult,
    onDone: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Icon(
            painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = KalbukasTheme.colors.success,
            modifier = Modifier.height(64.dp),
        )
        Text(
            stringResource(R.string.review_finished_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.summary_xp, result.xp),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            pluralStringResource(R.plurals.review_finished_cards, result.cards, result.cards),
            style = MaterialTheme.typography.bodyLarge,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
            Text(stringResource(R.string.review_done), style = MaterialTheme.typography.titleMedium)
        }
    }
}

private val previewState =
    ReviewSessionUiState(
        loading = false,
        card =
            ReviewCard(
                fsrs = FsrsCard(id = "v.kava", due = Instant.EPOCH),
                vocabId = "v.kava",
                word = "kava",
                wordStressed = "kavà",
                translation = "кофе",
                contextLt = "Prašom kavą su pienu.",
                contextRu = "Кофе с молоком, пожалуйста.",
                highlight = listOf("kavą"),
            ),
        revealed = true,
        intervals =
            mapOf(
                Rating.AGAIN to Duration.ofMinutes(1),
                Rating.HARD to Duration.ofMinutes(6),
                Rating.GOOD to Duration.ofMinutes(10),
                Rating.EASY to Duration.ofDays(16),
            ),
        remaining = 7,
        total = 12,
        showStress = true,
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun ReviewSessionLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { ReviewSessionScreen(previewState, null, {}, {}, {}, {}) }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ReviewSessionDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { ReviewSessionScreen(previewState.copy(revealed = false), null, {}, {}, {}, {}) }
}
