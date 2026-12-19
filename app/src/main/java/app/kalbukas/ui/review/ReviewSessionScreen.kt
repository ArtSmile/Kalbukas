package app.kalbukas.ui.review

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.engine.fsrs.CardState
import app.kalbukas.domain.engine.fsrs.FsrsCard
import app.kalbukas.domain.engine.fsrs.Rating
import app.kalbukas.domain.model.ReviewCard
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.KalbukasHaptics
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.highlighted
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import kotlin.math.roundToInt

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

@OptIn(ExperimentalMaterial3Api::class)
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
    val haptics = rememberKalbukasHaptics()
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.review_session_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            onClose()
                        },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                },
                actions = {
                    if (state.card != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.padding(end = 16.dp),
                        ) {
                            Text(
                                stringResource(R.string.review_remaining, state.remaining),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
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
                    CardContent(state, card, speaking, onSpeak, onReveal, onRate, haptics)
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
    haptics: KalbukasHaptics,
) {
    val done = (state.total - state.remaining).coerceAtLeast(0)
    val targetProgress = if (state.total == 0) 0f else done.toFloat() / state.total
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "review-progress",
    )

    Column(Modifier.fillMaxSize()) {
        LinearProgressIndicator(
            progress = { progress },
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .height(8.dp)
                    .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
        Box(Modifier.weight(1f)) {
            AnimatedContent(
                targetState = card,
                contentKey = { "${it.fsrs.id}#${it.fsrs.reps}#${it.fsrs.lapses}" },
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
                label = "fsrs-card",
            ) { shown ->
                FlashcardBody(
                    card = shown,
                    revealed = state.revealed,
                    showStress = state.showStress,
                    speaking = speaking,
                    onSpeak = onSpeak,
                    onReveal = {
                        haptics.tap()
                        onReveal()
                    },
                )
            }
        }
        BottomReviewBar(
            revealed = state.revealed,
            intervals = state.intervals,
            haptics = haptics,
            onReveal = {
                haptics.tap()
                onReveal()
            },
            onRate = onRate,
        )
    }
}

@Composable
private fun FlashcardBody(
    card: ReviewCard,
    revealed: Boolean,
    showStress: Boolean,
    speaking: String?,
    onSpeak: (String) -> Unit,
    onReveal: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val (stateLabel, stateContainer, stateContent) =
        when (card.fsrs.state) {
            CardState.NEW -> {
                Triple(R.string.review_card_state_new, scheme.secondaryContainer, scheme.onSecondaryContainer)
            }

            CardState.LEARNING -> {
                Triple(R.string.review_card_state_learning, baltic.warningContainer, baltic.onWarningContainer)
            }

            CardState.REVIEW -> {
                Triple(R.string.review_card_state_review, baltic.successContainer, baltic.onSuccessContainer)
            }

            CardState.RELEARNING -> {
                Triple(R.string.review_card_state_relearning, scheme.errorContainer, scheme.onErrorContainer)
            }
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                stringResource(R.string.review_question),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            TintedPill(
                text = stringResource(stateLabel),
                containerColor = stateContainer,
                contentColor = stateContent,
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = scheme.surface,
            border = BorderStroke(1.dp, if (revealed) scheme.primary.copy(alpha = 0.45f) else scheme.outlineVariant),
            shadowElevation = 2.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(if (!revealed) Modifier.clickable(onClick = onReveal) else Modifier),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text =
                            highlighted(
                                text = card.contextLt,
                                parts = card.highlight,
                                color = scheme.primary,
                                background = scheme.primaryContainer.copy(alpha = 0.48f),
                            ),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    AudioButton(
                        onClick = { onSpeak(card.contextLt) },
                        playing = speaking == card.contextLt,
                        size = 48.dp,
                    )
                }
                if (!revealed) {
                    Text(
                        stringResource(R.string.review_tap_to_reveal),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(
                    visible = revealed,
                    enter =
                        expandVertically(KalbukasMotion.gentleSpring()) +
                            fadeIn(tween(KalbukasMotion.MEDIUM_MS)),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            val word = if (showStress) card.wordStressed ?: card.word else card.word
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    word,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = scheme.primary,
                                )
                                Text(
                                    card.translation,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = scheme.onSurface,
                                )
                            }
                            AudioButton(
                                onClick = { onSpeak(card.wordAudio) },
                                playing = speaking == card.wordAudio,
                                size = 48.dp,
                                containerColor = scheme.secondaryContainer,
                                contentColor = scheme.onSecondaryContainer,
                            )
                        }
                        if (card.contextRu.isNotBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = scheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    card.contextRu,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontStyle = FontStyle.Italic,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomReviewBar(
    revealed: Boolean,
    intervals: Map<Rating, Duration>,
    haptics: KalbukasHaptics,
    onReveal: () -> Unit,
    onRate: (Rating) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
                AnimatedContent(
                    targetState = revealed,
                    transitionSpec = {
                        fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith fadeOut(tween(KalbukasMotion.FAST_MS))
                    },
                    label = "review-bottom-actions",
                ) { isRevealed ->
                    if (!isRevealed) {
                        Button(
                            onClick = onReveal,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        ) {
                            Text(
                                stringResource(R.string.review_show_answer),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                stringResource(R.string.review_rate_prompt),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            RatingButtons(
                                intervals = intervals,
                                onRate = { rating ->
                                    when (rating) {
                                        Rating.AGAIN -> haptics.reject()
                                        Rating.HARD -> haptics.tap()
                                        Rating.GOOD, Rating.EASY -> haptics.confirm()
                                    }
                                    onRate(rating)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class RatingPalette(
    val labelRes: Int,
    val container: Color,
    val content: Color,
    val accent: Color,
)

@Composable
private fun ratingPalette(rating: Rating): RatingPalette {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    return when (rating) {
        Rating.AGAIN -> {
            RatingPalette(R.string.review_rating_again, scheme.errorContainer, scheme.onErrorContainer, scheme.error)
        }

        Rating.HARD -> {
            RatingPalette(
                R.string.review_rating_hard,
                baltic.warningContainer,
                baltic.onWarningContainer,
                baltic.warning,
            )
        }

        Rating.GOOD -> {
            RatingPalette(
                R.string.review_rating_good,
                baltic.successContainer,
                baltic.onSuccessContainer,
                baltic.success,
            )
        }

        Rating.EASY -> {
            RatingPalette(
                R.string.review_rating_easy,
                scheme.secondaryContainer,
                scheme.onSecondaryContainer,
                scheme.secondary,
            )
        }
    }
}

@Composable
private fun RatingButtons(
    intervals: Map<Rating, Duration>,
    onRate: (Rating) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val singleRow = maxWidth >= MIN_SINGLE_ROW_WIDTH && fontScale <= MAX_SINGLE_ROW_FONT_SCALE
        if (singleRow) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Rating.entries.forEach { rating ->
                    RatingTile(rating, intervals[rating], onRate, Modifier.weight(1f))
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RatingTile(Rating.AGAIN, intervals[Rating.AGAIN], onRate, Modifier.weight(1f))
                    RatingTile(Rating.HARD, intervals[Rating.HARD], onRate, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RatingTile(Rating.GOOD, intervals[Rating.GOOD], onRate, Modifier.weight(1f))
                    RatingTile(Rating.EASY, intervals[Rating.EASY], onRate, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RatingTile(
    rating: Rating,
    duration: Duration?,
    onRate: (Rating) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = ratingPalette(rating)
    val name = stringResource(palette.labelRes)
    val interval = duration?.let { intervalLabel(it) }?.let { stringResource(it.format, it.value) }.orEmpty()
    val description = stringResource(R.string.review_rating_description, name, interval)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "rating-scale-${rating.name}",
    )

    Surface(
        onClick = { onRate(rating) },
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        color = palette.container,
        contentColor = palette.content,
        border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.55f)),
        shadowElevation = if (pressed) 0.dp else 1.dp,
        modifier =
            modifier
                .scale(scale)
                .heightIn(min = 68.dp)
                .semantics { contentDescription = description },
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(3.dp).background(palette.accent))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = name,
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    color = palette.content,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = interval,
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = palette.accent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun FinishedContent(
    result: ReviewResult,
    onDone: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val crestScale = remember { Animatable(0.6f) }
    val xp = remember { Animatable(0f) }
    val baltic = KalbukasTheme.colors
    LaunchedEffect(result) {
        haptics.confirm()
        launch { crestScale.animateTo(1f, KalbukasMotion.snappySpring()) }
        launch {
            xp.animateTo(
                result.xp.toFloat(),
                tween(KalbukasMotion.COUNT_UP_MS, easing = KalbukasMotion.EmphasizedDecel),
            )
        }
    }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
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
                        .background(baltic.successContainer, CircleShape)
                        .border(2.dp, baltic.success.copy(alpha = 0.45f), CircleShape),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(68.dp).background(baltic.success, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = baltic.onSuccess,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
        }
        Text(
            stringResource(R.string.review_finished_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        ) {
            Text(
                stringResource(R.string.summary_xp, xp.value.roundToInt()),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                pluralStringResource(R.plurals.review_finished_cards, result.cards, result.cards),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                haptics.tap()
                onDone()
            },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Text(stringResource(R.string.review_done), style = MaterialTheme.typography.titleMedium)
        }
    }
}

private val MIN_SINGLE_ROW_WIDTH = 330.dp
private const val MAX_SINGLE_ROW_FONT_SCALE = 1.25f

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

@Preview(name = "Light 360dp Revealed", widthDp = 360, showBackground = true)
@Composable
private fun ReviewSessionLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { ReviewSessionScreen(previewState, null, {}, {}, {}, {}) }
}

@Preview(name = "Dark 360dp Revealed", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun ReviewSessionDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { ReviewSessionScreen(previewState, null, {}, {}, {}, {}) }
}
