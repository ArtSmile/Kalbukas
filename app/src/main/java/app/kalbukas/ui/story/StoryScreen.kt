package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.Story
import app.kalbukas.domain.model.StoryLine
import app.kalbukas.domain.model.StoryQuestion
import app.kalbukas.domain.model.StoryToken
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.CaseTagPill
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import app.kalbukas.ui.theme.ModernUi.drawCvWaveAccents

@Composable
fun StoryRoute(
    onBack: () -> Unit,
    viewModel: StoryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val speaking by viewModel.speaking.collectAsStateWithLifecycle()
    StoryScreen(
        state = state,
        speaking = speaking,
        actions =
            StoryActions(
                onBack = onBack,
                onPlayAll = viewModel::playAll,
                onStop = viewModel::stopAll,
                onPlayLine = viewModel::playLine,
                onSpeak = viewModel::speak,
                onToggleAllTranslations = viewModel::toggleAllTranslations,
                onToggleTranslation = viewModel::toggleTranslation,
                onSelectWord = viewModel::selectWord,
                onDismissWord = viewModel::dismissWord,
                onAddWord = viewModel::addSelectedToDeck,
                onAnswer = viewModel::answer,
                onCheck = viewModel::check,
                onFinish = viewModel::finish,
            ),
    )
}

class StoryActions(
    val onBack: () -> Unit = {},
    val onPlayAll: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onPlayLine: (StoryLine) -> Unit = {},
    val onSpeak: (String) -> Unit = {},
    val onToggleAllTranslations: () -> Unit = {},
    val onToggleTranslation: (String) -> Unit = {},
    val onSelectWord: (Int, Int) -> Unit = { _, _ -> },
    val onDismissWord: () -> Unit = {},
    val onAddWord: () -> Unit = {},
    val onAnswer: (String, Int) -> Unit = { _, _ -> },
    val onCheck: () -> Unit = {},
    val onFinish: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryScreen(
    state: StoryUiState,
    speaking: String?,
    actions: StoryActions,
    modifier: Modifier = Modifier,
) {
    val story = state.story
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    Scaffold(
        modifier = modifier,
        containerColor = scheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        story?.titleRu.orEmpty(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            haptics.tap()
                            actions.onBack()
                        },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (story != null) {
                        IconButton(
                            onClick = {
                                haptics.tap()
                                actions.onToggleAllTranslations()
                            },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(36.dp)
                                        .background(
                                            if (state.showAllTranslations) {
                                                scheme.primaryContainer
                                            } else {
                                                scheme.surface.copy(alpha = 0f)
                                            },
                                            CircleShape,
                                        ),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_translate),
                                    contentDescription =
                                        stringResource(
                                            if (state.showAllTranslations) {
                                                R.string.story_hide_translation
                                            } else {
                                                R.string.story_show_translation
                                            },
                                        ),
                                    tint =
                                        if (state.showAllTranslations) {
                                            scheme.onPrimaryContainer
                                        } else {
                                            scheme.onSurface
                                        },
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptics.tap()
                                if (state.playingAll) actions.onStop() else actions.onPlayAll()
                            },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier =
                                    Modifier
                                        .size(36.dp)
                                        .background(
                                            if (state.playingAll) {
                                                scheme.primaryContainer
                                            } else {
                                                scheme.surface.copy(
                                                    alpha = 0f,
                                                )
                                            },
                                            CircleShape,
                                        ),
                            ) {
                                Icon(
                                    painterResource(if (state.playingAll) R.drawable.ic_stop else R.drawable.ic_play),
                                    contentDescription =
                                        stringResource(
                                            if (state.playingAll) R.string.story_stop else R.string.story_play_all,
                                        ),
                                    tint = if (state.playingAll) scheme.primary else scheme.onSurface,
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            }

            story == null -> {
                Box(Modifier.fillMaxSize().padding(padding)) {
                    PlaceholderContent(R.drawable.ic_tab_stories, stringResource(R.string.story_missing), "")
                }
            }

            else -> {
                StoryContent(state, story, speaking, actions, Modifier.padding(padding))
            }
        }
    }
    val token = state.selectedToken
    if (token != null) {
        val displayWord = if (state.showStress) state.stressMarks[token.text] ?: token.text else token.text
        WordSheet(
            token = token,
            displayWord = displayWord,
            caseName = token.case?.let { state.cases[it] }?.let { it.name to it.nameRu },
            inDeck = token.cardId in state.deckIds,
            speaking = speaking == token.text,
            onSpeak = { actions.onSpeak(token.text) },
            onAdd = actions.onAddWord,
            onDismiss = actions.onDismissWord,
        )
    }
}

@Composable
private fun StoryContent(
    state: StoryUiState,
    story: Story,
    speaking: String?,
    actions: StoryActions,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    val playingIndex = story.lines.indexOfFirst { it.lt == speaking }
    LaunchedEffect(playingIndex, state.playingAll) {
        // Keep the line being read in view while the whole story plays.
        if (state.playingAll && playingIndex >= 0) listState.animateScrollToItem(playingIndex + 1)
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "story-header") {
            StoryHeaderCard(story = story, state = state, actions = actions)
        }
        itemsIndexed(story.lines, key = { _, line -> line.id }) { index, line ->
            val previousSpeaker = story.lines.getOrNull(index - 1)?.speaker
            LineCard(
                line = line,
                lineIndex = index,
                showSpeaker = line.speaker != previousSpeaker,
                playing = index == playingIndex,
                showTranslation = state.showAllTranslations || line.id in state.openTranslations,
                state = state,
                actions = actions,
            )
        }
        if (story.questions.isNotEmpty()) {
            item(key = "questions-header") {
                Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 2.dp)) {
                    Text(
                        stringResource(R.string.story_questions),
                        style =
                            if (KalbukasTheme.isModern) {
                                MaterialTheme.typography.headlineSmall
                            } else {
                                MaterialTheme.typography.titleLarge
                            },
                        modifier = Modifier.semantics { heading() },
                    )
                    if (KalbukasTheme.isModern) {
                        Spacer(Modifier.height(6.dp))
                        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
            itemsIndexed(story.questions, key = { _, q -> q.id }) { _, question ->
                QuestionCard(question, state.answers[question.id], state.checked, actions.onAnswer)
            }
            item(key = "questions-footer") { QuestionsFooter(state, story.questions.size, actions) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryHeaderCard(
    story: Story,
    state: StoryUiState,
    actions: StoryActions,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    val haptics = rememberKalbukasHaptics()
    val cardBg = if (modern) tokens.unitBanner else scheme.surface
    val cardFg = if (modern) tokens.onUnitBanner else scheme.onSurface
    val cardMuted = if (modern) tokens.onUnitBanner.copy(alpha = 0.85f) else scheme.onSurfaceVariant
    Surface(
        shape = MaterialTheme.shapes.large,
        color = cardBg,
        contentColor = cardFg,
        border = if (modern) null else BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (modern) {
                            Modifier.drawCvWaveAccents(
                                color1 = tokens.onUnitBanner.copy(alpha = 0.06f),
                                color2 = tokens.bannerAccent.copy(alpha = 0.14f),
                                color3 = tokens.cvPurple.copy(alpha = 0.12f),
                            )
                        } else {
                            Modifier
                        },
                    ).padding(if (modern) 18.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (modern) {
                LevelChip(story.level)
                Text(
                    story.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = cardFg,
                    modifier = Modifier.semantics { heading() },
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        story.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    LevelChip(story.level)
                }
            }
            Text(
                stringResource(R.string.story_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = cardMuted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        haptics.tap()
                        if (state.playingAll) actions.onStop() else actions.onPlayAll()
                    },
                    shape = ModernUi.pillButtonShape(),
                    colors =
                        when {
                            modern && state.playingAll -> {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = tokens.pillYellowBg,
                                    contentColor = tokens.pillYellowFg,
                                )
                            }

                            modern -> {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = tokens.bannerActionBg,
                                    contentColor = tokens.bannerActionFg,
                                )
                            }

                            state.playingAll -> {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = scheme.primaryContainer,
                                    contentColor = scheme.onPrimaryContainer,
                                )
                            }

                            else -> {
                                ButtonDefaults.filledTonalButtonColors(
                                    containerColor = scheme.secondaryContainer,
                                    contentColor = scheme.onSecondaryContainer,
                                )
                            }
                        },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        painterResource(if (state.playingAll) R.drawable.ic_stop else R.drawable.ic_play),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(if (state.playingAll) R.string.story_stop else R.string.story_play_all))
                }
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        actions.onToggleAllTranslations()
                    },
                    shape = ModernUi.pillButtonShape(),
                    colors =
                        if (modern && state.showAllTranslations) {
                            ButtonDefaults.outlinedButtonColors(
                                containerColor = tokens.onUnitBanner,
                                contentColor = tokens.unitBanner,
                            )
                        } else if (modern) {
                            ButtonDefaults.outlinedButtonColors(
                                containerColor = tokens.onUnitBanner.copy(alpha = 0.14f),
                                contentColor = tokens.onUnitBanner,
                            )
                        } else {
                            ButtonDefaults.outlinedButtonColors()
                        },
                    border =
                        BorderStroke(
                            1.dp,
                            when {
                                modern && state.showAllTranslations -> tokens.onUnitBanner
                                modern -> tokens.onUnitBanner.copy(alpha = 0.45f)
                                state.showAllTranslations -> scheme.primary
                                else -> scheme.outlineVariant
                            },
                        ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_translate),
                        contentDescription = null,
                        tint =
                            when {
                                modern && state.showAllTranslations -> tokens.unitBanner
                                modern -> tokens.onUnitBanner
                                state.showAllTranslations -> scheme.primary
                                else -> scheme.onSurfaceVariant
                            },
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.story_translations_short),
                        color =
                            when {
                                modern && state.showAllTranslations -> tokens.unitBanner
                                modern -> tokens.onUnitBanner
                                state.showAllTranslations -> scheme.primary
                                else -> scheme.onSurface
                            },
                    )
                }
            }
            AnimatedVisibility(
                visible = state.playingAll,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                PlayingBanner(onCobalt = modern)
            }
        }
    }
}

@Composable
private fun PlayingBanner(onCobalt: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "story-playing")
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
        label = "story-playing-dot",
    )
    val tokens = KalbukasTheme.colors
    Surface(
        shape = if (onCobalt) CircleShape else MaterialTheme.shapes.small,
        color =
            if (onCobalt) {
                tokens.onUnitBanner.copy(alpha = 0.16f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            },
        border = if (onCobalt) BorderStroke(1.dp, tokens.onUnitBanner.copy(alpha = 0.28f)) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(14.dp),
            ) {
                Box(
                    Modifier
                        .scale(pulse)
                        .size(9.dp)
                        .background(
                            if (onCobalt) tokens.bannerAccent else MaterialTheme.colorScheme.primary,
                            CircleShape,
                        ),
                )
            }
            Text(
                stringResource(R.string.story_playing_now),
                style = MaterialTheme.typography.labelMedium,
                color = if (onCobalt) tokens.onUnitBanner else MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@Composable
private fun LineCard(
    line: StoryLine,
    lineIndex: Int,
    showSpeaker: Boolean,
    playing: Boolean,
    showTranslation: Boolean,
    state: StoryUiState,
    actions: StoryActions,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val modern = KalbukasTheme.isModern
    val haptics = rememberKalbukasHaptics()
    val isNarrator = line.speaker == NARRATOR_SPEAKER
    val baseBg =
        if (modern && isNarrator) {
            tokens.grayCardBg
        } else {
            scheme.surface
        }
    val activeContainer =
        if (modern) {
            lerp(baseBg, scheme.primaryContainer, 0.25f)
        } else {
            lerp(scheme.surface, scheme.primaryContainer, 0.52f)
        }
    val container by animateColorAsState(
        targetValue = if (playing) activeContainer else baseBg,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-bg-${line.id}",
    )
    val borderColor by animateColorAsState(
        targetValue = if (playing) scheme.primary else scheme.outlineVariant,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-border-${line.id}",
    )
    val borderWidth by animateDpAsState(
        targetValue =
            when {
                playing && modern -> 2.dp
                playing -> 1.75.dp
                else -> 1.dp
            },
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-border-w-${line.id}",
    )
    val elevation by animateDpAsState(
        targetValue =
            when {
                modern -> 0.dp
                playing -> 2.dp
                else -> 0.5.dp
            },
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-elev-${line.id}",
    )
    val accentAlpha by animateFloatAsState(
        targetValue = if (playing) 1f else 0f,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-accent-${line.id}",
    )
    val accentColor = scheme.primary
    val audioScale =
        if (playing) {
            val audioPulseTransition = rememberInfiniteTransition(label = "line-audio-pulse")
            val animated by audioPulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.10f,
                animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
                label = "line-audio-scale",
            )
            animated
        } else {
            1f
        }

    Surface(
        color = container,
        shape = if (modern) MaterialTheme.shapes.large else MaterialTheme.shapes.medium,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = elevation,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (!modern) {
                            Modifier.drawBehind {
                                if (accentAlpha > 0.01f) {
                                    val pillWidth = 3.dp.toPx()
                                    val verticalInset = 12.dp.toPx()
                                    val pillHeight = (size.height - verticalInset * 2f).coerceAtLeast(0f)
                                    if (pillHeight > 0f) {
                                        drawRoundRect(
                                            color = accentColor.copy(alpha = accentAlpha),
                                            topLeft = Offset(x = 6.dp.toPx(), y = verticalInset),
                                            size = Size(width = pillWidth, height = pillHeight),
                                            cornerRadius = CornerRadius(pillWidth / 2f, pillWidth / 2f),
                                        )
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ).padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 6.dp),
        ) {
            if (showSpeaker) {
                if (modern) {
                    if (isNarrator) {
                        Text(
                            text = line.speaker.uppercase(),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                    } else {
                        val (pillBg, pillFg) = speakerPillColors(line.speaker)
                        Surface(
                            shape = CircleShape,
                            color = pillBg,
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = line.speaker.uppercase(),
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.7.sp,
                                    ),
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 2.dp),
                    ) {
                        if (!isNarrator) {
                            Box(Modifier.size(7.dp).background(scheme.secondary, CircleShape))
                        }
                        Text(
                            text = line.speaker,
                            style = MaterialTheme.typography.labelMedium,
                            fontStyle = if (isNarrator) FontStyle.Italic else FontStyle.Normal,
                            fontWeight = if (isNarrator) FontWeight.Medium else FontWeight.SemiBold,
                            color = if (isNarrator) scheme.onSurfaceVariant else scheme.secondary,
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                InteractiveLine(
                    line = line,
                    lineIndex = lineIndex,
                    state = state,
                    onSelectWord = { lIdx, tIdx ->
                        haptics.tap()
                        actions.onSelectWord(lIdx, tIdx)
                    },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        haptics.tap()
                        actions.onPlayLine(line)
                    },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .graphicsLayer {
                                    scaleX = audioScale
                                    scaleY = audioScale
                                }.size(if (modern) 36.dp else 32.dp)
                                .background(
                                    when {
                                        playing -> scheme.primary
                                        modern -> scheme.surfaceVariant.copy(alpha = 0.7f)
                                        else -> scheme.surface.copy(alpha = 0f)
                                    },
                                    CircleShape,
                                ),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_volume),
                            contentDescription = stringResource(R.string.audio_play),
                            tint = if (playing) scheme.onPrimary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                IconButton(
                    onClick = {
                        haptics.tap()
                        actions.onToggleTranslation(line.id)
                    },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(if (modern) 36.dp else 32.dp)
                                .background(
                                    when {
                                        modern && showTranslation -> scheme.primaryContainer
                                        modern -> scheme.surfaceVariant.copy(alpha = 0.7f)
                                        else -> scheme.surface.copy(alpha = 0f)
                                    },
                                    CircleShape,
                                ),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_translate),
                            contentDescription = stringResource(R.string.story_line_translation),
                            tint = if (showTranslation) scheme.primary else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            AnimatedVisibility(
                visible = showTranslation,
                enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
                exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
            ) {
                Column(Modifier.padding(end = 12.dp, top = 6.dp, bottom = 2.dp)) {
                    HorizontalDivider(
                        color = scheme.outlineVariant.copy(alpha = 0.6f),
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    Text(
                        line.ru,
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun speakerPillColors(
    speaker: String,
): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    val tokens = KalbukasTheme.colors
    val palette =
        listOf(
            tokens.pillBlueBg to tokens.pillBlueFg,
            tokens.pillInkBg to tokens.pillInkFg,
            tokens.pillYellowBg to tokens.pillYellowFg,
            tokens.pillOrangeBg to tokens.pillOrangeFg,
        )
    val index = (speaker.hashCode() and Int.MAX_VALUE) % palette.size
    return palette[index]
}

/** Words are links: tapping one opens its pocket dictionary popup. Words already in the deck are underlined. */
@Composable
private fun InteractiveLine(
    line: StoryLine,
    lineIndex: Int,
    state: StoryUiState,
    onSelectWord: (Int, Int) -> Unit,
    modifier: Modifier,
) {
    val modern = KalbukasTheme.isModern
    val selectedColor = MaterialTheme.colorScheme.primary
    val deckColor = if (modern) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val text =
        buildAnnotatedString {
            line.tokens.forEachIndexed { i, token ->
                if (token.spaceBefore) append(' ')
                val shown = if (state.showStress) state.stressMarks[token.text] ?: token.text else token.text
                if (!token.isWord) {
                    append(shown)
                    return@forEachIndexed
                }
                val selected = state.selected == SelectedWord(lineIndex, i)
                val inDeck = token.cardId in state.deckIds
                val style =
                    when {
                        selected -> {
                            SpanStyle(
                                color = selectedColor,
                                fontWeight = FontWeight.Bold,
                                background = selectedColor.copy(alpha = 0.18f),
                            )
                        }

                        inDeck -> {
                            SpanStyle(textDecoration = TextDecoration.Underline, color = deckColor)
                        }

                        else -> {
                            SpanStyle()
                        }
                    }
                withLink(LinkAnnotation.Clickable("w$i", TextLinkStyles(style)) { onSelectWord(lineIndex, i) }) {
                    append(shown)
                }
            }
        }
    val lineStyle =
        if (modern) {
            MaterialTheme.typography.bodyLarge.copy(
                fontFamily = FontFamily.SansSerif,
                fontSize = 18.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Medium,
            )
        } else {
            MaterialTheme.typography.titleLarge
        }
    Text(text, style = lineStyle, modifier = modifier.padding(vertical = 4.dp))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WordSheet(
    token: StoryToken,
    displayWord: String,
    caseName: Pair<String, String>?,
    inDeck: Boolean,
    speaking: Boolean,
    onSpeak: () -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        displayWord,
                        style = MaterialTheme.typography.headlineMedium,
                        color = scheme.primary,
                    )
                    token.ru?.let {
                        Text(it, style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
                    }
                }
                AudioButton(onClick = onSpeak, playing = speaking, size = 50.dp)
            }
            val lemma = token.lemma
            if (lemma != null && lemma != token.text) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.word_lemma, lemma),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            val labels = grammarLabels(token)
            val case = token.case
            if (labels.isNotEmpty() || (case != null && caseName != null)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (case != null && caseName != null) {
                        CaseTagPill(
                            case = case,
                            label = stringResource(R.string.word_case, caseName.first, caseName.second),
                        )
                    }
                    labels.forEach { label ->
                        TintedPill(text = label)
                    }
                }
            }
            if (token.cardId != null) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                AnimatedContent(
                    targetState = inDeck,
                    transitionSpec = {
                        fadeIn(tween(KalbukasMotion.SHORT_MS)) togetherWith fadeOut(tween(KalbukasMotion.FAST_MS))
                    },
                    label = "word-deck-cta",
                ) { alreadyInDeck ->
                    if (alreadyInDeck) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = baltic.successContainer,
                            border = BorderStroke(1.dp, baltic.success.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = baltic.success,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.word_in_deck),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = baltic.onSuccessContainer,
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                haptics.confirm()
                                onAdd()
                            },
                            shape = ModernUi.pillButtonShape(),
                            colors = ModernUi.primaryPillColors(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.word_add), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun grammarLabels(token: StoryToken): List<String> =
    buildList {
        posLabel(token.pos)?.let { add(stringResource(it)) }
        when (token.number) {
            "SG" -> add(stringResource(R.string.grammar_num_SG))
            "PL" -> add(stringResource(R.string.grammar_num_PL))
        }
        when (token.gender) {
            "M" -> add(stringResource(R.string.grammar_gender_M))
            "F" -> add(stringResource(R.string.grammar_gender_F))
        }
        when (token.tense) {
            "PRES" -> add(stringResource(R.string.grammar_tense_PRES))
            "PAST" -> add(stringResource(R.string.grammar_tense_PAST))
            "FUT" -> add(stringResource(R.string.grammar_tense_FUT))
        }
        token.person?.let { add(stringResource(R.string.grammar_person, it)) }
        when (token.mood) {
            "IMP" -> add(stringResource(R.string.grammar_mood_IMP))
            "COND" -> add(stringResource(R.string.grammar_mood_COND))
        }
    }

private fun posLabel(pos: String): Int? =
    when (pos) {
        "NOUN" -> R.string.grammar_pos_NOUN
        "VERB" -> R.string.grammar_pos_VERB
        "ADJ" -> R.string.grammar_pos_ADJ
        "ADV" -> R.string.grammar_pos_ADV
        "PRON" -> R.string.grammar_pos_PRON
        "PREP" -> R.string.grammar_pos_PREP
        "NUM" -> R.string.grammar_pos_NUM
        "PART" -> R.string.grammar_pos_PART
        "CONJ" -> R.string.grammar_pos_CONJ
        "INTJ" -> R.string.grammar_pos_INTJ
        else -> null
    }

@Composable
private fun QuestionCard(
    question: StoryQuestion,
    answer: Int?,
    checked: Boolean,
    onAnswer: (String, Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    Surface(
        shape = MaterialTheme.shapes.large,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        shadowElevation = ModernUi.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                question.ru,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            question.options.forEachIndexed { i, option ->
                val isSelected = answer == i
                val isCorrect = checked && i == question.correctIndex
                val isWrong = checked && isSelected && i != question.correctIndex
                val rowBg by animateColorAsState(
                    targetValue =
                        when {
                            isCorrect -> baltic.successContainer
                            isWrong -> scheme.errorContainer
                            isSelected -> scheme.primaryContainer
                            else -> scheme.surfaceContainerLow
                        },
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "q-bg-${question.id}-$i",
                )
                val rowBorder by animateColorAsState(
                    targetValue =
                        when {
                            isCorrect -> baltic.success
                            isWrong -> scheme.error
                            isSelected -> scheme.primary
                            else -> scheme.outlineVariant.copy(alpha = 0.7f)
                        },
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "q-border-${question.id}-$i",
                )
                val rowText =
                    when {
                        isCorrect -> baltic.onSuccessContainer
                        isWrong -> scheme.onErrorContainer
                        isSelected -> scheme.onPrimaryContainer
                        else -> scheme.onSurface
                    }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = rowBg,
                    border = BorderStroke(if (isSelected || isCorrect || isWrong) 1.5.dp else 1.dp, rowBorder),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .selectable(selected = isSelected, enabled = !checked, role = Role.RadioButton) {
                                haptics.tap()
                                onAnswer(question.id, i)
                            },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        QuestionIndicator(selected = isSelected, correct = isCorrect, wrong = isWrong)
                        Text(
                            option,
                            style = MaterialTheme.typography.bodyLarge,
                            color = rowText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionIndicator(
    selected: Boolean,
    correct: Boolean,
    wrong: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    when {
        correct -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(baltic.success, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = baltic.onSuccess,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        wrong -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(22.dp).background(scheme.error, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_wrong),
                    contentDescription = null,
                    tint = scheme.onError,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        else -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(22.dp)
                        .border(2.dp, if (selected) scheme.primary else scheme.outline, CircleShape),
            ) {
                if (selected) {
                    Box(Modifier.size(10.dp).background(scheme.primary, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun QuestionsFooter(
    state: StoryUiState,
    total: Int,
    actions: StoryActions,
) {
    val haptics = rememberKalbukasHaptics()
    val baltic = KalbukasTheme.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when {
            !state.checked -> {
                Button(
                    onClick = {
                        haptics.confirm()
                        actions.onCheck()
                    },
                    enabled = state.allAnswered,
                    shape = ModernUi.pillButtonShape(),
                    colors = ModernUi.primaryPillColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_check), style = MaterialTheme.typography.titleMedium)
                }
            }

            state.finishedXp == null -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(R.string.story_score, state.correctCount, total),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                Button(
                    onClick = {
                        haptics.confirm()
                        actions.onFinish()
                    },
                    shape = ModernUi.pillButtonShape(),
                    colors = ModernUi.primaryPillColors(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_finish), style = MaterialTheme.typography.titleMedium)
                }
            }

            else -> {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = baltic.successContainer,
                    border = BorderStroke(1.dp, baltic.success.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(30.dp).background(baltic.success, CircleShape),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = baltic.onSuccess,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                stringResource(R.string.story_score, state.correctCount, total),
                                style = MaterialTheme.typography.titleMedium,
                                color = baltic.onSuccessContainer,
                            )
                        }
                        Text(
                            if (state.finishedXp > 0) {
                                stringResource(R.string.story_finished_xp, state.finishedXp)
                            } else {
                                stringResource(R.string.story_finished_again)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = baltic.onSuccessContainer,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        actions.onBack()
                    },
                    shape = ModernUi.pillButtonShape(),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.review_done), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

private const val NARRATOR_SPEAKER = "Pasakotojas"

private fun previewToken(
    text: String,
    pos: String,
    lemma: String? = null,
    ru: String? = null,
    case: GrammaticalCase? = null,
    space: Boolean = true,
) = StoryToken(text, pos, lemma, ru, case, "SG", "F", null, null, null, null, space)

private val previewStory =
    Story(
        id = "s01",
        level = CefrLevel.A1,
        title = "Rytinė kava",
        titleRu = "Утренний кофе",
        lines =
            listOf(
                StoryLine(
                    "s01.l01",
                    "Pasakotojas",
                    "Rūta eina į kavinę.",
                    "Рута идёт в кафе.",
                    listOf(
                        previewToken("Rūta", "NOUN", "Rūta", "Рута", GrammaticalCase.NOMINATIVE, space = false),
                        previewToken("eina", "VERB", "eiti", "идёт"),
                        previewToken("į", "PREP", "į", "в"),
                        previewToken("kavinę", "NOUN", "kavinė", "кафе", GrammaticalCase.ACCUSATIVE),
                        previewToken(".", "PUNCT", space = false),
                    ),
                ),
                StoryLine(
                    "s01.l02",
                    "Rūta",
                    "Labas rytas! Vieną kavą su pienu, prašom.",
                    "Доброе утро! Один кофе с молоком, пожалуйста.",
                    listOf(
                        previewToken("Labas", "ADJ", "labas", "добрый", GrammaticalCase.NOMINATIVE, space = false),
                        previewToken("rytas", "NOUN", "rytas", "утро", GrammaticalCase.NOMINATIVE),
                        previewToken("!", "PUNCT", space = false),
                    ),
                ),
            ),
        questions = listOf(StoryQuestion("s01.q1", "Куда идёт Рута?", listOf("В магазин", "В кафе"), 1)),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun StoryLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        StoryScreen(
            StoryUiState(loading = false, story = previewStory, openTranslations = setOf("s01.l01"), playingAll = true),
            "Rūta eina į kavinę.",
            StoryActions(),
        )
    }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun StoryDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        StoryScreen(
            StoryUiState(loading = false, story = previewStory, answers = mapOf("s01.q1" to 1)),
            "Labas rytas! Vieną kavą su pienu, prašom.",
            StoryActions(),
        )
    }
}
