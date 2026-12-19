package app.kalbukas.ui.story

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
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
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.PlaceholderContent
import app.kalbukas.ui.components.rememberKalbukasHaptics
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

@Composable
fun StoryScreen(
    state: StoryUiState,
    speaking: String?,
    actions: StoryActions,
    modifier: Modifier = Modifier,
) {
    val story = state.story
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(story?.titleRu.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            painterResource(R.drawable.ic_back),
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    if (story != null) {
                        IconButton(onClick = actions.onToggleAllTranslations) {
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
                                tint = translationTint(state.showAllTranslations),
                            )
                        }
                        IconButton(onClick = if (state.playingAll) actions.onStop else actions.onPlayAll) {
                            Icon(
                                painterResource(if (state.playingAll) R.drawable.ic_stop else R.drawable.ic_play),
                                contentDescription =
                                    stringResource(
                                        if (state.playingAll) R.string.story_stop else R.string.story_play_all,
                                    ),
                            )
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
        WordSheet(
            token = token,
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
private fun translationTint(active: Boolean): Color =
    if (active) MaterialTheme.colorScheme.primary else LocalContentColor.current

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
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        story.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    LevelChip(story.level)
                }
                Text(
                    stringResource(R.string.story_tap_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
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
            item {
                Text(
                    stringResource(R.string.story_questions),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 16.dp).semantics { heading() },
                )
            }
            itemsIndexed(story.questions, key = { _, q -> q.id }) { _, question ->
                QuestionCard(question, state.answers[question.id], state.checked, actions.onAnswer)
            }
            item { QuestionsFooter(state, story.questions.size, actions) }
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
    val container = if (playing) scheme.primaryContainer else scheme.surface
    val borderColor = if (playing) scheme.primary else scheme.outlineVariant
    val translationColor = if (showTranslation) scheme.primary else scheme.onSurfaceVariant
    Surface(
        color = container,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)) {
            if (showSpeaker) {
                Text(
                    line.speaker,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                InteractiveLine(line, lineIndex, state, actions.onSelectWord, Modifier.weight(1f))
                IconButton(onClick = { actions.onPlayLine(line) }) {
                    Icon(
                        painterResource(R.drawable.ic_volume),
                        contentDescription = stringResource(R.string.audio_play),
                    )
                }
                IconButton(onClick = { actions.onToggleTranslation(line.id) }) {
                    Icon(
                        painterResource(R.drawable.ic_translate),
                        contentDescription = stringResource(R.string.story_line_translation),
                        tint = translationColor,
                    )
                }
            }
            AnimatedVisibility(showTranslation) {
                Text(
                    line.ru,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 12.dp, bottom = 4.dp),
                )
            }
        }
    }
}

/** Words are links: tapping one opens its card. Words already in the deck are underlined. */
@Composable
private fun InteractiveLine(
    line: StoryLine,
    lineIndex: Int,
    state: StoryUiState,
    onSelectWord: (Int, Int) -> Unit,
    modifier: Modifier,
) {
    val selectedColor = MaterialTheme.colorScheme.primary
    val deckColor = MaterialTheme.colorScheme.secondary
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
                        selected -> SpanStyle(color = selectedColor, background = selectedColor.copy(alpha = 0.15f))
                        inDeck -> SpanStyle(textDecoration = TextDecoration.Underline, color = deckColor)
                        else -> SpanStyle()
                    }
                withLink(LinkAnnotation.Clickable("w$i", TextLinkStyles(style)) { onSelectWord(lineIndex, i) }) {
                    append(shown)
                }
            }
        }
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier.padding(vertical = 4.dp))
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun WordSheet(
    token: StoryToken,
    caseName: Pair<String, String>?,
    inDeck: Boolean,
    speaking: Boolean,
    onSpeak: () -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        token.text,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    token.ru?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
                }
                AudioButton(onClick = onSpeak, playing = speaking, size = 48.dp)
            }
            val lemma = token.lemma
            if (lemma != null && lemma != token.text) {
                Text(stringResource(R.string.word_lemma, lemma), style = MaterialTheme.typography.bodyLarge)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                grammarLabels(token).forEach { GrammarChip(it) }
                val case = token.case
                if (case != null && caseName != null) {
                    GrammarChip(
                        stringResource(R.string.word_case, caseName.first, caseName.second),
                        KalbukasTheme.colors.case(case),
                    )
                }
            }
            if (token.cardId != null) {
                if (inDeck) {
                    OutlinedButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(stringResource(R.string.word_in_deck), modifier = Modifier.padding(start = 8.dp))
                    }
                } else {
                    FilledTonalButton(
                        onClick = {
                            haptics.confirm()
                            onAdd()
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_add),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(stringResource(R.string.word_add), modifier = Modifier.padding(start = 8.dp))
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
private fun GrammarChip(
    label: String,
    accent: Color? = null,
) {
    AssistChip(
        onClick = {},
        label = { Text(label) },
        colors =
            if (accent == null) {
                AssistChipDefaults.assistChipColors()
            } else {
                AssistChipDefaults.assistChipColors(containerColor = accent.copy(alpha = 0.15f), labelColor = accent)
            },
        border = accent?.let { BorderStroke(1.dp, it) },
    )
}

@Composable
private fun QuestionCard(
    question: StoryQuestion,
    answer: Int?,
    checked: Boolean,
    onAnswer: (String, Int) -> Unit,
) {
    val colors = KalbukasTheme.colors
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 8.dp).selectableGroup()) {
            Text(
                question.ru,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            question.options.forEachIndexed { i, option ->
                val tint =
                    when {
                        !checked -> null
                        i == question.correctIndex -> colors.success
                        i == answer -> MaterialTheme.colorScheme.error
                        else -> null
                    }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = answer == i, enabled = !checked, role = Role.RadioButton) {
                                onAnswer(question.id, i)
                            }.padding(horizontal = 8.dp),
                ) {
                    RadioButton(selected = answer == i, onClick = null, enabled = !checked)
                    Text(
                        option,
                        style = MaterialTheme.typography.bodyLarge,
                        color = tint ?: MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 8.dp),
                    )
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
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            !state.checked -> {
                Button(
                    onClick = actions.onCheck,
                    enabled = state.allAnswered,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.story_check)) }
            }

            state.finishedXp == null -> {
                Text(
                    stringResource(R.string.story_score, state.correctCount, total),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(onClick = actions.onFinish, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text(stringResource(R.string.story_finish))
                }
            }

            else -> {
                Text(
                    stringResource(R.string.story_score, state.correctCount, total),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (state.finishedXp > 0) {
                        stringResource(R.string.story_finished_xp, state.finishedXp)
                    } else {
                        stringResource(R.string.story_finished_again)
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = KalbukasTheme.colors.success,
                )
                OutlinedButton(onClick = actions.onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.review_done))
                }
            }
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
                    "s01.l02",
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
            ),
        questions = listOf(StoryQuestion("s01.q1", "Куда идёт Рута?", listOf("В магазин", "В кафе"), 1)),
    )

@Preview(name = "Light", showBackground = true)
@Composable
private fun StoryLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        StoryScreen(
            StoryUiState(loading = false, story = previewStory, openTranslations = setOf("s01.l02")),
            null,
            StoryActions(),
        )
    }
}

@Preview(name = "Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun StoryDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        StoryScreen(
            StoryUiState(loading = false, story = previewStory, answers = mapOf("s01.q1" to 1)),
            null,
            StoryActions(),
        )
    }
}
