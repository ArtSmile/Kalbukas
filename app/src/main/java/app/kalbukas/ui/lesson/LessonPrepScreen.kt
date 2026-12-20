package app.kalbukas.ui.lesson

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.LessonVocab
import app.kalbukas.ui.components.AudioButton
import app.kalbukas.ui.components.CheatSheetPageBody
import app.kalbukas.ui.components.CheatSheetPageSelector
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.launch

/** Two-step pre-lesson preparation screen: Step 1 (Theory) → Step 2 (New Words) → Practice. */
@Composable
fun LessonPrepScreen(
    state: LessonUiState,
    speakingText: String?,
    onSpeak: (text: String, slow: Boolean) -> Unit,
    onNextStep: () -> Unit,
    onPreviousStep: () -> Unit,
    onSkipToPractice: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasTheory = state.cheatSheet?.pages?.isNotEmpty() == true
    val hasVocab = state.newVocab.isNotEmpty()
    val totalSteps = (if (hasTheory) 1 else 0) + (if (hasVocab) 1 else 0)
    val currentStep = if (state.stage == LessonStage.THEORY || !hasTheory) 1 else 2

    Column(modifier.fillMaxSize()) {
        PrepTopBar(
            stage = state.stage,
            hasTheory = hasTheory,
            currentStep = currentStep,
            totalSteps = totalSteps.coerceAtLeast(1),
            onBackOrClose = {
                if (state.stage == LessonStage.VOCAB && hasTheory) onPreviousStep() else onClose()
            },
            onSkip = onSkipToPractice,
        )
        when (state.stage) {
            LessonStage.THEORY -> {
                val sheet = state.cheatSheet
                if (sheet != null && sheet.pages.isNotEmpty()) {
                    TheoryPrepStep(
                        lessonTitle = state.title,
                        sheet = sheet,
                        vocabCount = state.newVocab.size,
                        exerciseCount = state.exerciseCount,
                        speakingText = speakingText,
                        onSpeak = { text -> onSpeak(text, false) },
                        onContinue = onNextStep,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            LessonStage.VOCAB -> {
                VocabPrepStep(
                    vocab = state.newVocab,
                    prefs = state.prefs,
                    exerciseCount = state.exerciseCount,
                    speakingText = speakingText,
                    onSpeak = onSpeak,
                    onStartPractice = onNextStep,
                    modifier = Modifier.weight(1f),
                )
            }

            LessonStage.PRACTICE -> {
                Unit
            }
        }
    }
}

@Composable
private fun PrepTopBar(
    stage: LessonStage,
    hasTheory: Boolean,
    currentStep: Int,
    totalSteps: Int,
    onBackOrClose: () -> Unit,
    onSkip: () -> Unit,
) {
    val haptics = rememberKalbukasHaptics()
    val showBack = stage == LessonStage.VOCAB && hasTheory
    val label =
        if (stage == LessonStage.THEORY) {
            stringResource(R.string.lesson_prep_step_theory, currentStep, totalSteps)
        } else {
            stringResource(R.string.lesson_prep_step_vocab, currentStep, totalSteps)
        }
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconButton(
            onClick = {
                haptics.tap()
                onBackOrClose()
            },
        ) {
            Icon(
                painterResource(if (showBack) R.drawable.ic_back else R.drawable.ic_close),
                contentDescription = stringResource(if (showBack) R.string.action_back else R.string.lesson_close),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (step in 1..totalSteps) {
                    val filled = step <= currentStep
                    Box(
                        modifier =
                            Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (filled) scheme.primary else scheme.outlineVariant.copy(alpha = 0.55f)),
                    )
                }
            }
        }
        TextButton(
            onClick = {
                haptics.tap()
                onSkip()
            },
        ) {
            Text(
                text = stringResource(R.string.lesson_prep_skip),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TheoryPrepStep(
    lessonTitle: String,
    sheet: CheatSheet,
    vocabCount: Int,
    exerciseCount: Int,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    val pager = rememberPagerState { sheet.pages.size }
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val isLastPage = pager.currentPage >= sheet.pages.lastIndex

    Column(modifier.fillMaxSize()) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { pageIndex ->
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.lesson_prep_theory_eyebrow),
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                    )
                    if (lessonTitle.isNotBlank()) {
                        Text(
                            text = lessonTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                }
                CheatSheetPageBody(
                    page = sheet.pages[pageIndex],
                    speakingText = speakingText,
                    onSpeak = onSpeak,
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        Surface(
            color = scheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sheet.pages.size > 1) {
                        val pageLabel =
                            stringResource(R.string.cheat_sheet_page, pager.currentPage + 1, sheet.pages.size)
                        Row(
                            modifier = Modifier.semantics { contentDescription = pageLabel },
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(sheet.pages.size) { i ->
                                val active = i == pager.currentPage
                                val width by animateDpAsState(
                                    targetValue = if (active) 22.dp else 8.dp,
                                    animationSpec = KalbukasMotion.snappySpring(),
                                    label = "theory-dot-$i",
                                )
                                Box(
                                    Modifier
                                        .width(width)
                                        .height(8.dp)
                                        .background(
                                            if (active) scheme.primary else scheme.outlineVariant,
                                            CircleShape,
                                        ),
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            haptics.tap()
                            if (isLastPage) {
                                onContinue()
                            } else {
                                scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier =
                            Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                    ) {
                        val cta =
                            when {
                                !isLastPage -> stringResource(R.string.cheat_sheet_next)
                                vocabCount > 0 -> stringResource(R.string.lesson_prep_next_vocab, vocabCount)
                                else -> stringResource(R.string.lesson_prep_start_practice, exerciseCount)
                            }
                        Text(cta, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabPrepStep(
    vocab: List<LessonVocab>,
    prefs: LessonPrefs,
    exerciseCount: Int,
    speakingText: String?,
    onSpeak: (text: String, slow: Boolean) -> Unit,
    onStartPractice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberKalbukasHaptics()
    var listMode by rememberSaveable { mutableStateOf(false) }
    var cardIndex by rememberSaveable(vocab.size) { mutableIntStateOf(0) }
    val safeIndex = cardIndex.coerceIn(0, (vocab.size - 1).coerceAtLeast(0))
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(safeIndex, listMode) {
        if (!listMode && prefs.autoplay && vocab.isNotEmpty()) {
            onSpeak(vocab[safeIndex].lt, false)
        }
    }

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "${stringResource(R.string.lesson_prep_vocab_title)} (${vocab.size})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(
                    selected = !listMode,
                    onClick = {
                        haptics.tap()
                        listMode = false
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    label = { Text(stringResource(R.string.lesson_prep_vocab_mode_cards), maxLines = 1) },
                )
                SegmentedButton(
                    selected = listMode,
                    onClick = {
                        haptics.tap()
                        listMode = true
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    label = { Text(stringResource(R.string.lesson_prep_vocab_mode_list), maxLines = 1) },
                )
            }
        }

        if (listMode) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(vocab, key = { it.id }) { item ->
                    VocabListCard(
                        item = item,
                        prefs = prefs,
                        speakingText = speakingText,
                        onSpeak = { text -> onSpeak(text, false) },
                    )
                }
            }
        } else {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                AnimatedContent(
                    targetState = safeIndex,
                    transitionSpec = {
                        val dir = if (targetState >= initialState) 1 else -1
                        val enter =
                            slideInHorizontally(
                                tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.EmphasizedDecel),
                            ) { dir * it / 4 } + fadeIn(tween(KalbukasMotion.SHORT_MS))
                        val exit =
                            slideOutHorizontally(
                                tween(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedAccel),
                            ) { -dir * it / 4 } + fadeOut(tween(KalbukasMotion.FAST_MS))
                        (enter togetherWith exit).using(SizeTransform(clip = false))
                    },
                    label = "vocab-card",
                ) { idx ->
                    vocab.getOrNull(idx)?.let { item ->
                        VocabFlashCard(
                            item = item,
                            index = idx,
                            total = vocab.size,
                            prefs = prefs,
                            speakingText = speakingText,
                            onSpeak = onSpeak,
                        )
                    }
                }
            }
        }

        Surface(color = scheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.6f))
                if (listMode || safeIndex >= vocab.lastIndex) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (!listMode && safeIndex > 0) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    cardIndex = safeIndex - 1
                                },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.heightIn(min = 54.dp),
                            ) {
                                Text(stringResource(R.string.lesson_prep_vocab_prev))
                            }
                        }
                        Button(
                            onClick = {
                                haptics.tap()
                                onStartPractice()
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                        ) {
                            Text(
                                stringResource(R.string.lesson_prep_start_practice, exerciseCount),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (safeIndex > 0) {
                            OutlinedButton(
                                onClick = {
                                    haptics.tap()
                                    cardIndex = safeIndex - 1
                                },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.heightIn(min = 54.dp),
                            ) {
                                Text(stringResource(R.string.lesson_prep_vocab_prev))
                            }
                        }
                        Button(
                            onClick = {
                                haptics.tap()
                                cardIndex = safeIndex + 1
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.weight(1f).heightIn(min = 54.dp),
                        ) {
                            Text(
                                stringResource(R.string.lesson_prep_vocab_next, safeIndex + 2, vocab.size),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VocabFlashCard(
    item: LessonVocab,
    index: Int,
    total: Int,
    prefs: LessonPrefs,
    speakingText: String?,
    onSpeak: (text: String, slow: Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val displayLt = item.ltStress?.takeIf { prefs.showStress } ?: prefs.display(item.lt)
    val metaLabel = vocabMetaLabel(item.pos, item.gender)

    KalbukasCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (metaLabel != null) {
                    TintedPill(
                        text = metaLabel,
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                Text(
                    text = "${index + 1} / $total",
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = displayLt,
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                AudioButton(
                    onClick = { onSpeak(item.lt, false) },
                    playing = speakingText == item.lt,
                    size = 56.dp,
                )
            }

            Text(
                text = item.ru,
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurfaceVariant,
            )

            if (item.forms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item.forms.forEach { (key, value) ->
                        VocabFormPill(formKey = key, formValue = value)
                    }
                }
            }

            val exLt = item.exampleLt
            if (!exLt.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.lesson_prep_vocab_example),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.primary,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AudioButton(
                                onClick = { onSpeak(exLt, false) },
                                playing = speakingText == exLt,
                                size = 40.dp,
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = highlightExample(exLt, item.exampleHighlight, scheme.primary),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = scheme.onSurface,
                                )
                                item.exampleRu?.takeIf(String::isNotBlank)?.let { exRu ->
                                    Text(
                                        text = exRu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VocabListCard(
    item: LessonVocab,
    prefs: LessonPrefs,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val displayLt = item.ltStress?.takeIf { prefs.showStress } ?: prefs.display(item.lt)
    val metaLabel = vocabMetaLabel(item.pos, item.gender)

    KalbukasCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AudioButton(
                    onClick = { onSpeak(item.lt) },
                    playing = speakingText == item.lt,
                    size = 42.dp,
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = displayLt,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = item.ru,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (metaLabel != null) {
                    TintedPill(
                        text = metaLabel,
                        containerColor = scheme.secondaryContainer,
                        contentColor = scheme.onSecondaryContainer,
                    )
                }
            }
            if (item.forms.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item.forms.forEach { (key, value) ->
                        VocabFormPill(formKey = key, formValue = value)
                    }
                }
            }
            val exLt = item.exampleLt
            if (!exLt.isNullOrBlank()) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AudioButton(
                        onClick = { onSpeak(exLt) },
                        playing = speakingText == exLt,
                        size = 34.dp,
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = highlightExample(exLt, item.exampleHighlight, scheme.primary),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurface,
                        )
                        item.exampleRu?.takeIf(String::isNotBlank)?.let { exRu ->
                            Text(
                                text = exRu,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Modal bottom sheet giving access to the lesson's words and unit theory at any time during practice. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonReferenceSheet(
    state: LessonUiState,
    speakingText: String?,
    onSpeak: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberKalbukasHaptics()
    val hasWords = state.newVocab.isNotEmpty()
    val hasTheory = state.cheatSheet?.pages?.isNotEmpty() == true
    if (!hasWords && !hasTheory) return

    var showTheory by rememberSaveable(hasWords, hasTheory) { mutableStateOf(!hasWords && hasTheory) }
    var selectedTheoryPage by rememberSaveable(state.cheatSheet?.unitId, state.initialTheoryPage) {
        val lastIdx = (state.cheatSheet?.pages?.lastIndex ?: 0).coerceAtLeast(0)
        mutableIntStateOf(state.initialTheoryPage.coerceIn(0, lastIdx))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (hasWords && hasTheory) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !showTheory,
                        onClick = {
                            haptics.tap()
                            showTheory = false
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text(stringResource(R.string.lesson_ref_tab_words, state.newVocab.size)) },
                    )
                    SegmentedButton(
                        selected = showTheory,
                        onClick = {
                            haptics.tap()
                            showTheory = true
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text(stringResource(R.string.lesson_ref_tab_theory)) },
                    )
                }
            }

            if (showTheory && hasTheory) {
                val sheet = state.cheatSheet
                val pageIndex = selectedTheoryPage.coerceIn(0, sheet.pages.lastIndex)
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (sheet.pages.size > 1) {
                        CheatSheetPageSelector(
                            pages = sheet.pages,
                            selectedIndex = pageIndex,
                            recommendedIndex = state.initialTheoryPage,
                            onSelect = { selectedTheoryPage = it },
                        )
                    }
                    CheatSheetPageBody(
                        page = sheet.pages[pageIndex],
                        speakingText = speakingText,
                        onSpeak = onSpeak,
                    )
                }
            } else if (hasWords) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.newVocab, key = { it.id }) { item ->
                        VocabListCard(
                            item = item,
                            prefs = state.prefs,
                            speakingText = speakingText,
                            onSpeak = onSpeak,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabFormPill(
    formKey: String,
    formValue: String,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val label = formatFormLabel(formKey)
    val case = formKeyToCase(formKey)
    val container = case?.let { tokens.case(it).copy(alpha = 0.14f) } ?: scheme.surfaceContainerHigh
    val content = case?.let { tokens.case(it) } ?: scheme.onSurface
    val text = if (label != null) "$label $formValue" else formValue
    TintedPill(
        text = text,
        containerColor = container,
        contentColor = content,
        borderColor = case?.let { tokens.case(it).copy(alpha = 0.35f) },
    )
}

@Composable
private fun vocabMetaLabel(
    pos: String?,
    gender: String?,
): String? {
    val posLabel =
        when (pos?.uppercase()) {
            "NOUN" -> stringResource(R.string.vocab_pos_noun)
            "VERB" -> stringResource(R.string.vocab_pos_verb)
            "ADJ" -> stringResource(R.string.vocab_pos_adj)
            "ADV" -> stringResource(R.string.vocab_pos_adv)
            "PRON" -> stringResource(R.string.vocab_pos_pron)
            "NUM" -> stringResource(R.string.vocab_pos_num)
            "PREP" -> stringResource(R.string.vocab_pos_prep)
            "CONJ" -> stringResource(R.string.vocab_pos_conj)
            "INTJ" -> stringResource(R.string.vocab_pos_intj)
            "PART" -> stringResource(R.string.vocab_pos_part)
            else -> null
        }
    val genderLabel =
        when (gender?.uppercase()) {
            "M" -> stringResource(R.string.vocab_gender_m)
            "F" -> stringResource(R.string.vocab_gender_f)
            else -> null
        }
    return listOfNotNull(posLabel, genderLabel).takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

private fun formKeyToCase(key: String): GrammaticalCase? {
    val prefix = key.uppercase().substringBefore('.')
    return GrammaticalCase.fromCode(prefix)
}

@Composable
private fun formatFormLabel(rawKey: String): String? {
    val upper = rawKey.uppercase()
    val parts = upper.split('.')
    val plural = if ("PL" in parts) stringResource(R.string.vocab_form_plural) else null
    val base =
        when (upper) {
            "INF" -> {
                stringResource(R.string.vocab_form_inf)
            }

            "PRES.1", "PRES.1SG" -> {
                stringResource(R.string.vocab_form_pres1)
            }

            "PRES.2", "PRES.2SG" -> {
                stringResource(R.string.vocab_form_pres2)
            }

            "PRES.3" -> {
                stringResource(R.string.vocab_form_pres3)
            }

            "PRES.1PL" -> {
                stringResource(R.string.vocab_form_pres1pl)
            }

            "PRES.2PL" -> {
                stringResource(R.string.vocab_form_pres2pl)
            }

            "NEG.PRES.3" -> {
                stringResource(R.string.vocab_form_neg_pres3)
            }

            "PAST.1", "PAST.1SG" -> {
                stringResource(R.string.vocab_form_past1)
            }

            "PAST.2PL" -> {
                stringResource(R.string.vocab_form_past2pl)
            }

            "PAST.3" -> {
                stringResource(R.string.vocab_form_past3)
            }

            "PAST_FREQ.1" -> {
                stringResource(R.string.vocab_form_past_freq1)
            }

            "FUT.1", "FUT.1SG" -> {
                stringResource(R.string.vocab_form_fut1)
            }

            "FUT.1PL" -> {
                stringResource(R.string.vocab_form_fut1pl)
            }

            "FUT.2PL" -> {
                stringResource(R.string.vocab_form_fut2pl)
            }

            "FUT.3" -> {
                stringResource(R.string.vocab_form_fut3)
            }

            "IMP.2" -> {
                stringResource(R.string.vocab_form_imp2)
            }

            "IMP.2PL", "IMP.2.PL" -> {
                stringResource(R.string.vocab_form_imp2pl)
            }

            "COND.1SG" -> {
                stringResource(R.string.vocab_form_cond1)
            }

            "COND.2PL" -> {
                stringResource(R.string.vocab_form_cond2pl)
            }

            else -> {
                val caseLabel =
                    when (parts.firstOrNull()) {
                        "NOM" -> stringResource(R.string.vocab_form_nom)
                        "GEN" -> stringResource(R.string.vocab_form_gen)
                        "DAT" -> stringResource(R.string.vocab_form_dat)
                        "ACC" -> stringResource(R.string.vocab_form_acc)
                        "INS" -> stringResource(R.string.vocab_form_ins)
                        "LOC" -> stringResource(R.string.vocab_form_loc)
                        "VOC" -> stringResource(R.string.vocab_form_voc)
                        else -> null
                    }
                if (caseLabel != null && plural != null) {
                    "$caseLabel $plural"
                } else {
                    caseLabel
                }
            }
        }
    return base ?: rawKey
}

private fun highlightExample(
    sentence: String,
    highlights: List<String>,
    accentColor: androidx.compose.ui.graphics.Color,
): AnnotatedString =
    buildAnnotatedString {
        var rest = sentence
        while (rest.isNotEmpty()) {
            val hit =
                highlights
                    .filter(String::isNotBlank)
                    .mapNotNull { h -> rest.indexOf(h, ignoreCase = true).takeIf { it >= 0 }?.let { it to h } }
                    .minByOrNull { it.first }
            if (hit == null) {
                append(rest)
                break
            }
            append(rest.substring(0, hit.first))
            val matched = rest.substring(hit.first, hit.first + hit.second.length)
            withStyle(SpanStyle(color = accentColor, fontWeight = FontWeight.Bold)) {
                append(matched)
            }
            rest = rest.substring(hit.first + hit.second.length)
        }
    }
