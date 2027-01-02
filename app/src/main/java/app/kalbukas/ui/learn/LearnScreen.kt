package app.kalbukas.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kalbukas.R
import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.STAGE_COLLAPSE_RANGE
import app.kalbukas.ui.components.StatusBarAppearanceEffect
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlinx.coroutines.launch

@Composable
fun LearnRoute(
    snackbarHostState: SnackbarHostState,
    onOpenLesson: (String) -> Unit,
    onOpenCheatSheet: (String) -> Unit,
    onOpenMistakes: () -> Unit,
    viewModel: LearnViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val haptics = rememberKalbukasHaptics()
    val lockedHint = stringResource(R.string.learn_locked_hint)
    var pendingJumpLesson by remember { mutableStateOf<PathLesson?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LearnEffect.OpenLesson -> onOpenLesson(effect.lessonId)
            }
        }
    }

    LearnScreen(
        state = state,
        onLessonClick = { lesson ->
            when {
                lesson.status == LessonStatus.LOCKED -> {
                    haptics.reject()
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(lockedHint)
                    }
                }

                lesson.isFutureJump -> {
                    haptics.tap()
                    pendingJumpLesson = lesson
                }

                else -> {
                    haptics.tap()
                    onOpenLesson(lesson.lesson.id)
                }
            }
        },
        onOpenCheatSheet = {
            haptics.tap()
            onOpenCheatSheet(it)
        },
        onOpenMistakes = {
            haptics.tap()
            onOpenMistakes()
        },
        onStartLesson = { lessonId ->
            haptics.tap()
            onOpenLesson(lessonId)
        },
        onCancelUnlockAll = {
            haptics.tap()
            viewModel.cancelUnlockAll()
        },
    )

    pendingJumpLesson?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingJumpLesson = null },
            title = { Text(stringResource(R.string.learn_jump_dialog_title)) },
            text = { Text(stringResource(R.string.learn_jump_dialog_body, target.lesson.titleRu)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingJumpLesson = null
                        haptics.confirm()
                        viewModel.confirmJumpToLesson(target.lesson.id)
                    },
                ) { Text(stringResource(R.string.learn_jump_dialog_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingJumpLesson = null }) {
                    Text(stringResource(R.string.learn_jump_dialog_cancel))
                }
            },
        )
    }
}

@Composable
fun LearnScreen(
    state: LearnUiState,
    onLessonClick: (PathLesson) -> Unit,
    onOpenCheatSheet: (String) -> Unit,
    onOpenMistakes: () -> Unit,
    modifier: Modifier = Modifier,
    onStartLesson: (String) -> Unit = {},
    onCancelUnlockAll: () -> Unit = {},
) {
    if (state.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val heroModel = remember(state.units) { resolveLearnHeroModel(state.units) }
    val nextAvailableId =
        remember(state.units) {
            state.units
                .asSequence()
                .filter { !it.unit.standalone }
                .flatMap { it.lessons.asSequence() }
                .firstOrNull { it.status == LessonStatus.AVAILABLE && !it.isFutureJump }
                ?.lesson
                ?.id
                ?: state.units
                    .asSequence()
                    .flatMap { it.lessons.asSequence() }
                    .firstOrNull { it.status == LessonStatus.AVAILABLE && !it.isFutureJump }
                    ?.lesson
                    ?.id
        }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val statusBarTopPx =
        with(density) {
            WindowInsets.statusBars
                .asPaddingValues()
                .calculateTopPadding()
                .roundToPx()
        }
    val maxCollapseRangePx =
        remember(density) {
            with(density) { STAGE_COLLAPSE_RANGE.roundToPx() }
        }
    val defaultCompactHeightPx =
        remember(density, statusBarTopPx) {
            statusBarTopPx +
                with(density) { STICKY_DEFAULT_HEIGHT.roundToPx() }
        }
    val compactHeightsPx = remember { mutableStateMapOf<String, Int>() }
    val unitHeaderIndices =
        remember(state.units) {
            // Indices 0 and 1 are the top hero stage and permanent banners slot.
            var nextIndex = LEARN_PREAMBLE_ITEM_COUNT
            IntArray(state.units.size) { i ->
                val current = nextIndex
                nextIndex += 1 + state.units[i].lessons.size
                current
            }
        }
    val stickyPlacement by remember(
        state.units,
        unitHeaderIndices,
        defaultCompactHeightPx,
        statusBarTopPx,
        maxCollapseRangePx,
    ) {
        derivedStateOf {
            val info = listState.layoutInfo
            resolveStickyUnitHeader(
                unitHeaderIndices = unitHeaderIndices,
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                visibleItems = info.visibleItemsInfo.map { VisibleItemSnapshot(it.index, it.offset, it.size) },
                compactHeightForUnit = { idx ->
                    state.units
                        .getOrNull(idx)
                        ?.unit
                        ?.id
                        ?.let { compactHeightsPx[it] } ?: defaultCompactHeightPx
                },
                anchorTopPx = statusBarTopPx,
                maxCollapseRangePx = maxCollapseRangePx,
            )
        }
    }
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val isHeroUnderStatusBar by remember {
        derivedStateOf {
            state.units.isEmpty() || listState.firstVisibleItemIndex == 0
        }
    }
    StatusBarAppearanceEffect(
        lightIcons =
            isDarkTheme ||
                isHeroUnderStatusBar ||
                (stickyPlacement != null && (stickyPlacement?.collapseFraction ?: 0f) > 0.35f),
    )
    val showCompactMistakes by remember(state.openMistakes) {
        derivedStateOf {
            state.openMistakes > 0 && stickyPlacement != null
        }
    }
    val pinnedUnitIndex = stickyPlacement?.unitIndex

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp + LocalBottomBarPadding.current),
        ) {
            if (state.units.isEmpty()) {
                item(key = "empty-header") {
                    Surface(
                        color = KalbukasTheme.colors.unitBanner,
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.tab_learn),
                            style = MaterialTheme.typography.headlineMedium,
                            color = KalbukasTheme.colors.onUnitBanner,
                            modifier = Modifier.statusBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp),
                        )
                    }
                }
                item(key = "empty") {
                    Text(
                        stringResource(R.string.learn_empty),
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item(key = "learn-hero") {
                    if (heroModel != null) {
                        LearnHeroStage(
                            model = heroModel,
                            todayXp = state.todayXp,
                            dailyGoalXp = state.dailyGoalXp,
                            streakDays = state.streakDays,
                            onLaunch = { onStartLesson(heroModel.targetLesson.lesson.id) },
                        )
                    }
                }
                item(key = "learn-banners") {
                    Column(Modifier.fillMaxWidth()) {
                        AnimatedVisibility(
                            visible = state.unlockAllPending,
                            enter =
                                expandVertically(KalbukasMotion.gentleSpring()) +
                                    fadeIn(tween(KalbukasMotion.SHORT_MS)),
                            exit =
                                shrinkVertically(KalbukasMotion.gentleSpring()) +
                                    fadeOut(tween(KalbukasMotion.FAST_MS)),
                        ) {
                            UnlockSelectionBanner(onCancel = onCancelUnlockAll)
                        }
                        MistakesBannerSlot(openMistakes = state.openMistakes, onOpenMistakes = onOpenMistakes)
                    }
                }
            }
            state.units.forEachIndexed { unitIndex, pathUnit ->
                item(key = pathUnit.unit.id) {
                    val hiddenBehindOverlay = pinnedUnitIndex == unitIndex
                    MorphingUnitHeader(
                        pathUnit = pathUnit,
                        collapseFraction = 0f,
                        isTopStage = false,
                        onOpenCheatSheet = { onOpenCheatSheet(pathUnit.unit.id) },
                        actionsEnabled = !hiddenBehindOverlay,
                        onCompactHeightMeasured = { h ->
                            if (h > 0 && compactHeightsPx[pathUnit.unit.id] != h) {
                                compactHeightsPx[pathUnit.unit.id] = h
                            }
                        },
                        modifier =
                            if (hiddenBehindOverlay) {
                                Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics {}
                            } else {
                                Modifier
                            },
                    )
                }
                itemsIndexed(pathUnit.lessons, key = { _, item -> item.lesson.id }) { index, lesson ->
                    val prev = pathUnit.lessons.getOrNull(index - 1)
                    LessonPathStep(
                        pathLesson = lesson,
                        previousLesson = prev,
                        isCurrentFocus = lesson.lesson.id == nextAvailableId,
                        onClick = { onLessonClick(lesson) },
                    )
                }
            }
        }
        val placement = stickyPlacement
        val activeUnit = placement?.let { state.units.getOrNull(it.unitIndex) }
        if (placement != null && activeUnit != null) {
            MorphingUnitHeader(
                pathUnit = activeUnit,
                collapseFraction = placement.collapseFraction,
                isTopStage = false,
                compactMistakesCount = if (showCompactMistakes) state.openMistakes else 0,
                onOpenMistakes = onOpenMistakes,
                onOpenCheatSheet = { onOpenCheatSheet(activeUnit.unit.id) },
                onCompactHeightMeasured = { h ->
                    if (h > 0 && compactHeightsPx[activeUnit.unit.id] != h) {
                        compactHeightsPx[activeUnit.unit.id] = h
                    }
                },
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer { translationY = placement.translationYPx },
            )
        }
    }
}

private const val LEARN_PREAMBLE_ITEM_COUNT = 2

private val previewState =
    LearnUiState(
        loading = false,
        openMistakes = 3,
        todayXp = 20,
        dailyGoalXp = 30,
        streakDays = 5,
        units =
            listOf(
                PathUnit(
                    LearningUnit("u01", 1, CefrLevel.A1, "Sveiki!", "Приветствия, знакомство, вежливость", "wave"),
                    listOf(
                        PathLesson(
                            LessonSummary("u01.l01", "u01", 1, "Labas!", "Привет!", 12),
                            LessonStatus.COMPLETED,
                            1f,
                        ),
                        PathLesson(
                            LessonSummary("u01.l02", "u01", 2, "Kaip sekasi?", "Как дела?", 12),
                            LessonStatus.AVAILABLE,
                            null,
                        ),
                        PathLesson(
                            LessonSummary("u01.l03", "u01", 3, "Susipažinkime", "Давай познакомимся", 12),
                            LessonStatus.LOCKED,
                            null,
                        ),
                    ),
                ),
            ),
    )

@Preview(name = "Light 360dp", widthDp = 360, showBackground = true)
@Composable
private fun LearnScreenLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) { LearnScreen(previewState, {}, {}, {}) }
}

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF0A0B0D)
@Composable
private fun LearnScreenDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LearnScreen(previewState, {}, {}, {}) }
}
