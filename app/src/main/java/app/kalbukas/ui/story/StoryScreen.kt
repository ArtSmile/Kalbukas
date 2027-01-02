package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasStageHeader
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.StageIconButton
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.components.rememberStageCollapseFraction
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
    Surface(
        modifier = modifier.fillMaxSize(),
        color = scheme.background,
    ) {
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            }

            story == null -> {
                Column(Modifier.fillMaxSize()) {
                    KalbukasStageHeader(
                        title = stringResource(R.string.tab_stories),
                        collapseFraction = 1f,
                        compactOnly = true,
                        navigationIcon = {
                            StageIconButton(
                                iconRes = R.drawable.ic_back,
                                contentDescription = stringResource(R.string.action_back),
                                onClick = {
                                    haptics.tap()
                                    actions.onBack()
                                },
                            )
                        },
                    )
                    PlaceholderContent(R.drawable.ic_tab_stories, stringResource(R.string.story_missing), "")
                }
            }

            else -> {
                StoryContent(state, story, speaking, actions, Modifier.fillMaxSize())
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
    val collapseFraction by rememberStageCollapseFraction(listState)
    var headerHeight by remember { mutableStateOf(228.dp) }
    val haptics = rememberKalbukasHaptics()
    val displayItems = remember(story.lines) { groupStoryLines(story.lines) }
    val playingIndex =
        state.activeLineId
            ?.let { id -> story.lines.indexOfFirst { it.id == id } }
            ?.takeIf { it >= 0 }
            ?: story.lines.indexOfFirst { it.lt == speaking }
    val playingItemIndex =
        if (playingIndex < 0) {
            -1
        } else {
            displayItems.indexOfFirst { block -> block.lines.any { it.index == playingIndex } }
        }
    LaunchedEffect(playingItemIndex, state.playingAll) {
        // Keep the block being read in view while the whole story plays.
        if (state.playingAll && playingItemIndex >= 0) listState.animateScrollToItem(playingItemIndex + 1)
    }
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "story-header-spacer") {
                Spacer(Modifier.height(headerHeight + 6.dp))
            }
            items(displayItems, key = { it.key }) { block ->
                StorySpeakerBlockCard(
                    block = block,
                    playingIndex = playingIndex,
                    state = state,
                    actions = actions,
                )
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
        KalbukasStageHeader(
            title = story.title,
            subtitle = story.titleRu,
            collapseFraction = collapseFraction,
            onExpandedHeightMeasured = { if (it > headerHeight || collapseFraction == 0f) headerHeight = it },
            navigationIcon = {
                StageIconButton(
                    iconRes = R.drawable.ic_back,
                    contentDescription = stringResource(R.string.action_back),
                    onClick = {
                        haptics.tap()
                        actions.onBack()
                    },
                )
            },
            topTrailingExpanded = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LevelChip(story.level)
                    GlassPill(contentColor = Color.White) {
                        Text(
                            pluralStringResource(R.plurals.stories_line_count, story.lines.size, story.lines.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            },
            topTrailingCompact = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StageIconButton(
                        iconRes = if (state.playingAll) R.drawable.ic_stop else R.drawable.ic_play,
                        contentDescription =
                            stringResource(if (state.playingAll) R.string.story_stop else R.string.story_play_all),
                        darkFill = !state.playingAll,
                        activeFill = state.playingAll,
                        onClick = {
                            haptics.tap()
                            if (state.playingAll) actions.onStop() else actions.onPlayAll()
                        },
                    )
                    StageIconButton(
                        iconRes = R.drawable.ic_translate,
                        contentDescription =
                            stringResource(
                                if (state.showAllTranslations) {
                                    R.string.story_hide_translation
                                } else {
                                    R.string.story_show_translation
                                },
                            ),
                        activeFill = state.showAllTranslations,
                        onClick = {
                            haptics.tap()
                            actions.onToggleAllTranslations()
                        },
                    )
                }
            },
            expandedBody = {
                StoryStageActions(state = state, actions = actions)
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StoryStageActions(
    state: StoryUiState,
    actions: StoryActions,
) {
    val tokens = KalbukasTheme.colors
    val haptics = rememberKalbukasHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            containerColor = Color.White,
                            contentColor = tokens.unitBanner,
                        )
                    } else {
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White,
                        )
                    },
                border =
                    BorderStroke(
                        1.dp,
                        if (state.showAllTranslations) {
                            Color.White
                        } else {
                            Color.White.copy(alpha = 0.45f)
                        },
                    ),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_translate),
                    contentDescription = null,
                    tint = if (state.showAllTranslations) tokens.unitBanner else Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.story_translations_short),
                    color = if (state.showAllTranslations) tokens.unitBanner else Color.White,
                )
            }
        }
        AnimatedVisibility(
            visible = state.playingAll,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            PlayingBanner(Color.White)
        }
    }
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
                    "Labas rytas!",
                    "Доброе утро!",
                    listOf(
                        previewToken("Labas", "ADJ", "labas", "добрый", GrammaticalCase.NOMINATIVE, space = false),
                        previewToken("rytas", "NOUN", "rytas", "утро", GrammaticalCase.NOMINATIVE),
                        previewToken("!", "PUNCT", space = false),
                    ),
                ),
                StoryLine(
                    "s01.l04",
                    "Rūta",
                    "Vieną kavą su pienu, prašom.",
                    "Один кофе с молоком, пожалуйста.",
                    listOf(
                        previewToken("Vieną", "NUM", "vienas", "один", GrammaticalCase.ACCUSATIVE, space = false),
                        previewToken("kavą", "NOUN", "kava", "кофе", GrammaticalCase.ACCUSATIVE),
                        previewToken("su", "PREP", "su", "с"),
                        previewToken("pienu", "NOUN", "pienas", "молоком", GrammaticalCase.INSTRUMENTAL),
                        previewToken(",", "PUNCT", space = false),
                        previewToken("prašom", "PART", "prašom", "пожалуйста"),
                        previewToken(".", "PUNCT", space = false),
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
