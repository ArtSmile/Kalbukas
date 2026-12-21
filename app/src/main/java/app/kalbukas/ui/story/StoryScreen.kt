package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasHeroBanner
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.PrimaryPillButton
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme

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
                onPlayLines = viewModel::playLines,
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
    val onPlayLines: (List<StoryLine>) -> Unit = {},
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
    val displayItems = remember(story.lines) { groupStoryLines(story.lines) }
    val playingIndex = story.lines.indexOfFirst { it.lt == speaking }
    val playingItemIndex =
        if (playingIndex < 0) {
            -1
        } else {
            displayItems.indexOfFirst { item ->
                when (item) {
                    is StoryDisplayItem.NarratorBlock -> item.lines.any { it.index == playingIndex }
                    is StoryDisplayItem.DialogueLine -> item.index == playingIndex
                }
            }
        }
    LaunchedEffect(playingItemIndex, state.playingAll) {
        // Keep the line being read in view while the whole story plays.
        if (state.playingAll && playingItemIndex >= 0) listState.animateScrollToItem(playingItemIndex + 1)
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
        items(displayItems, key = { it.key }) { item ->
            when (item) {
                is StoryDisplayItem.NarratorBlock -> {
                    NarratorBlockCard(
                        lines = item.lines,
                        playingIndex = playingIndex,
                        state = state,
                        actions = actions,
                    )
                }

                is StoryDisplayItem.DialogueLine -> {
                    LineCard(
                        line = item.line,
                        lineIndex = item.index,
                        showSpeaker = item.showSpeaker,
                        playing = item.index == playingIndex,
                        showTranslation = state.showAllTranslations || item.line.id in state.openTranslations,
                        state = state,
                        actions = actions,
                    )
                }
            }
        }
        if (story.questions.isNotEmpty()) {
            item(key = "questions-header") {
                Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 16.dp, bottom = 2.dp)) {
                    Text(
                        stringResource(R.string.story_questions),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.onBackground)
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
    val tokens = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    KalbukasHeroBanner(
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { contentColor ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LevelChip(story.level)
            Text(
                pluralStringResource(R.plurals.stories_line_count, story.lines.size, story.lines.size),
                style = MaterialTheme.typography.labelLarge,
                color = contentColor.copy(alpha = 0.9f),
            )
        }
        Text(
            story.title,
            style = MaterialTheme.typography.headlineMedium,
            color = contentColor,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.story_tap_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = contentColor.copy(alpha = 0.85f),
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
                shape = CircleShape,
                colors =
                    if (state.playingAll) {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.pillYellowBg,
                            contentColor = tokens.pillYellowFg,
                        )
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.bannerActionBg,
                            contentColor = tokens.bannerActionFg,
                        )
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
                shape = CircleShape,
                colors =
                    if (state.showAllTranslations) {
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = contentColor,
                            contentColor = tokens.unitBanner,
                        )
                    } else {
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = contentColor.copy(alpha = 0.14f),
                            contentColor = contentColor,
                        )
                    },
                border =
                    BorderStroke(
                        1.dp,
                        if (state.showAllTranslations) {
                            contentColor
                        } else {
                            contentColor.copy(alpha = 0.45f)
                        },
                    ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_translate),
                    contentDescription = null,
                    tint = if (state.showAllTranslations) tokens.unitBanner else contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.story_translations_short),
                    color = if (state.showAllTranslations) tokens.unitBanner else contentColor,
                )
            }
        }
        AnimatedVisibility(
            visible = state.playingAll,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            PlayingBanner(contentColor)
        }
    }
}

@Composable
private fun PlayingBanner(contentColor: Color) {
    val transition = rememberInfiniteTransition(label = "story-playing")
    val pulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
        label = "story-playing-dot",
    )
    val tokens = KalbukasTheme.colors
    GlassPill(contentColor = contentColor, modifier = Modifier.fillMaxWidth()) {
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
                        .background(tokens.bannerAccent, CircleShape),
                )
            }
            Text(
                stringResource(R.string.story_playing_now),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun NarratorBlockCard(
    lines: List<IndexedValue<StoryLine>>,
    playingIndex: Int,
    state: StoryUiState,
    actions: StoryActions,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    val blockKey = lines.first().value.id
    val anyPlaying = lines.any { it.index == playingIndex }
    val showTranslation = state.showAllTranslations || blockKey in state.openTranslations
    val baseBg = tokens.grayCardBg
    val activeBg = lerp(baseBg, scheme.primaryContainer, 0.25f)
    val container by animateColorAsState(
        targetValue = if (anyPlaying) activeBg else baseBg,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "narrator-bg-$blockKey",
    )
    val borderColor by animateColorAsState(
        targetValue = if (anyPlaying) scheme.primary else scheme.outlineVariant,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "narrator-border-$blockKey",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (anyPlaying) 2.dp else 1.dp,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "narrator-border-w-$blockKey",
    )

    Surface(
        color = container,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 6.dp),
        ) {
            Text(
                text = lines.first().value.speaker,
                style = MaterialTheme.typography.labelMedium,
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
            StoryActionRow(
                playing = anyPlaying,
                showTranslation = showTranslation,
                onPlay = { actions.onPlayLines(lines.map { it.value }) },
                onToggleTranslation = { actions.onToggleTranslation(blockKey) },
            ) {
                InteractiveLines(
                    lines = lines,
                    playingIndex = playingIndex,
                    state = state,
                    onSelectWord = { lIdx, tIdx ->
                        haptics.tap()
                        actions.onSelectWord(lIdx, tIdx)
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            TranslationPanel(
                visible = showTranslation,
                text = lines.joinToString(" ") { it.value.ru },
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
    val haptics = rememberKalbukasHaptics()
    val baseBg = scheme.surface
    val activeContainer = lerp(baseBg, scheme.primaryContainer, 0.25f)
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
        targetValue = if (playing) 2.dp else 1.dp,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS),
        label = "line-border-w-${line.id}",
    )

    Surface(
        color = container,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, bottom = 10.dp, end = 6.dp),
        ) {
            if (showSpeaker) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 4.dp),
                ) {
                    val accent = speakerColor(line.speaker)
                    Box(Modifier.size(8.dp).background(accent, CircleShape))
                    Text(
                        text = line.speaker,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
            StoryActionRow(
                playing = playing,
                showTranslation = showTranslation,
                onPlay = { actions.onPlayLine(line) },
                onToggleTranslation = { actions.onToggleTranslation(line.id) },
            ) {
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
            }
            TranslationPanel(
                visible = showTranslation,
                text = line.ru,
            )
        }
    }
}

@Composable
private fun StoryActionRow(
    playing: Boolean,
    showTranslation: Boolean,
    onPlay: () -> Unit,
    onToggleTranslation: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberKalbukasHaptics()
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

    Row(verticalAlignment = Alignment.CenterVertically) {
        content()
        IconButton(
            onClick = {
                haptics.tap()
                onPlay()
            },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .graphicsLayer {
                            scaleX = audioScale
                            scaleY = audioScale
                        }.size(36.dp)
                        .background(
                            if (playing) scheme.primary else scheme.surfaceVariant.copy(alpha = 0.7f),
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
                onToggleTranslation()
            },
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(36.dp)
                        .background(
                            if (showTranslation) {
                                scheme.primaryContainer
                            } else {
                                scheme.surfaceVariant.copy(alpha = 0.7f)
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
}

@Composable
private fun TranslationPanel(
    visible: Boolean,
    text: String,
) {
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(KalbukasMotion.gentleSpring()) + fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit = shrinkVertically(KalbukasMotion.gentleSpring()) + fadeOut(tween(KalbukasMotion.FAST_MS)),
    ) {
        Column(Modifier.padding(end = 12.dp, top = 6.dp, bottom = 2.dp)) {
            HorizontalDivider(
                color = scheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 6.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InteractiveLines(
    lines: List<IndexedValue<StoryLine>>,
    playingIndex: Int,
    state: StoryUiState,
    onSelectWord: (Int, Int) -> Unit,
    modifier: Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val highlightSpokenSentence = lines.size > 1
    val text =
        buildAnnotatedString {
            lines.forEachIndexed { pos, (lineIndex, line) ->
                if (pos > 0) append(' ')
                val isSpoken = highlightSpokenSentence && lineIndex == playingIndex
                val baseStyle =
                    if (isSpoken) {
                        SpanStyle(color = primaryColor, fontWeight = FontWeight.Medium)
                    } else {
                        SpanStyle()
                    }
                line.tokens.forEachIndexed { i, token ->
                    if (token.spaceBefore) append(' ')
                    val shown = if (state.showStress) state.stressMarks[token.text] ?: token.text else token.text
                    if (!token.isWord) {
                        pushStyle(baseStyle)
                        append(shown)
                        pop()
                        return@forEachIndexed
                    }
                    val selected = state.selected == SelectedWord(lineIndex, i)
                    val inDeck = token.cardId in state.deckIds
                    val style =
                        when {
                            selected -> {
                                SpanStyle(
                                    color = primaryColor,
                                    fontWeight = FontWeight.Bold,
                                    background = primaryColor.copy(alpha = 0.18f),
                                )
                            }

                            inDeck -> {
                                baseStyle.copy(textDecoration = TextDecoration.Underline, color = primaryColor)
                            }

                            else -> {
                                baseStyle
                            }
                        }
                    withLink(
                        LinkAnnotation.Clickable(
                            "w_${lineIndex}_$i",
                            TextLinkStyles(style),
                        ) { onSelectWord(lineIndex, i) },
                    ) {
                        append(shown)
                    }
                }
            }
        }
    Text(text, style = KalbukasTextStyles.storyLine, modifier = modifier.padding(vertical = 4.dp))
}

@Composable
private fun speakerColor(speaker: String): Color {
    val palette = KalbukasTheme.colors.speakerColors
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
    val selectedColor = MaterialTheme.colorScheme.primary
    val deckColor = MaterialTheme.colorScheme.primary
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
    Text(text, style = KalbukasTextStyles.storyLine, modifier = modifier.padding(vertical = 4.dp))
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
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
                        PrimaryPillButton(
                            onClick = {
                                haptics.confirm()
                                onAdd()
                            },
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
    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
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
                PrimaryPillButton(
                    onClick = {
                        haptics.confirm()
                        actions.onCheck()
                    },
                    enabled = state.allAnswered,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_check), style = MaterialTheme.typography.titleMedium)
                }
            }

            state.finishedXp == null -> {
                KalbukasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        stringResource(R.string.story_score, state.correctCount, total),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                PrimaryPillButton(
                    onClick = {
                        haptics.confirm()
                        actions.onFinish()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                ) {
                    Text(stringResource(R.string.story_finish), style = MaterialTheme.typography.titleMedium)
                }
            }

            else -> {
                KalbukasCard(
                    containerColor = baltic.successContainer,
                    borderColor = baltic.success.copy(alpha = 0.4f),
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
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Text(stringResource(R.string.review_done), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

private const val NARRATOR_SPEAKER = "Pasakotojas"

internal sealed interface StoryDisplayItem {
    val key: String

    data class NarratorBlock(val lines: List<IndexedValue<StoryLine>>) : StoryDisplayItem {
        override val key: String = "narrator-${lines.first().value.id}"
    }

    data class DialogueLine(
        val index: Int,
        val line: StoryLine,
        val showSpeaker: Boolean,
    ) : StoryDisplayItem {
        override val key: String = line.id
    }
}

internal fun groupStoryLines(lines: List<StoryLine>): List<StoryDisplayItem> {
    val result = mutableListOf<StoryDisplayItem>()
    var i = 0
    while (i < lines.size) {
        if (lines[i].speaker == NARRATOR_SPEAKER) {
            val block = mutableListOf<IndexedValue<StoryLine>>()
            while (i < lines.size && lines[i].speaker == NARRATOR_SPEAKER) {
                block += IndexedValue(i, lines[i])
                i++
            }
            result += StoryDisplayItem.NarratorBlock(block)
        } else {
            val previousSpeaker = lines.getOrNull(i - 1)?.speaker
            result +=
                StoryDisplayItem.DialogueLine(
                    index = i,
                    line = lines[i],
                    showSpeaker = lines[i].speaker != previousSpeaker,
                )
            i++
        }
    }
    return result
}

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
                    "Pasakotojas",
                    "Lauke šviečia rytinė saulė.",
                    "На улице светит утреннее солнце.",
                    listOf(
                        previewToken("Lauke", "NOUN", "laukas", "на улице", GrammaticalCase.LOCATIVE, space = false),
                        previewToken("šviečia", "VERB", "šviesti", "светит"),
                        previewToken("rytinė", "ADJ", "rytinis", "утреннее", GrammaticalCase.NOMINATIVE),
                        previewToken("saulė", "NOUN", "saulė", "солнце", GrammaticalCase.NOMINATIVE),
                        previewToken(".", "PUNCT", space = false),
                    ),
                ),
                StoryLine(
                    "s01.l03",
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

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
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
