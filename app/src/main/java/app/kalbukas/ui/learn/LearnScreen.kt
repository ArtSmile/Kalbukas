package app.kalbukas.ui.learn

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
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
import app.kalbukas.ui.components.BannerActionButton
import app.kalbukas.ui.components.BannerProgressBar
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.LocalBottomBarPadding
import app.kalbukas.ui.components.STAGE_COLLAPSE_RANGE
import app.kalbukas.ui.components.STAGE_COMPACT_BAR_HEIGHT
import app.kalbukas.ui.components.StatusBarAppearanceEffect
import app.kalbukas.ui.components.TintedPill
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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

private data class LearnHeroModel(
    val targetUnit: PathUnit,
    val targetLesson: PathLesson,
    val completedRegular: Int,
    val totalRegular: Int,
    val hasAnyCompleted: Boolean,
)

private fun resolveLearnHeroModel(units: List<PathUnit>): LearnHeroModel? {
    if (units.isEmpty()) return null
    val regularUnits = units.filter { !it.unit.standalone }.ifEmpty { units }
    val completedRegular = regularUnits.sumOf { it.completedCount }
    val totalRegular = regularUnits.sumOf { it.lessons.size }
    val hasAnyCompleted = units.any { it.completedCount > 0 }

    val targetPair =
        regularUnits
            .asSequence()
            .flatMap { u -> u.lessons.asSequence().map { u to it } }
            .firstOrNull { (_, l) -> l.status == LessonStatus.AVAILABLE && !l.isFutureJump }
            ?: regularUnits
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .firstOrNull { (_, l) -> l.status != LessonStatus.COMPLETED }
            ?: units
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .firstOrNull { (_, l) -> l.status != LessonStatus.COMPLETED }
            ?: regularUnits
                .asSequence()
                .flatMap { u -> u.lessons.asSequence().map { u to it } }
                .lastOrNull()
            ?: return null

    return LearnHeroModel(
        targetUnit = targetPair.first,
        targetLesson = targetPair.second,
        completedRegular = completedRegular,
        totalRegular = totalRegular,
        hasAnyCompleted = hasAnyCompleted,
    )
}

@Composable
private fun LearnHeroStage(
    model: LearnHeroModel,
    todayXp: Int,
    dailyGoalXp: Int,
    streakDays: Int,
    onLaunch: () -> Unit,
) {
    val tokens = KalbukasTheme.colors
    val contentColor = tokens.onStreakCard
    val goalReached = model.hasAnyCompleted && dailyGoalXp > 0 && todayXp >= dailyGoalXp
    val remainingXp = (dailyGoalXp - todayXp).coerceAtLeast(0)
    val xpPillText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_xp_goal, dailyGoalXp)
            goalReached -> stringResource(R.string.learn_hero_xp_done, todayXp)
            else -> stringResource(R.string.learn_hero_xp_today, todayXp, dailyGoalXp)
        }
    val streakPillText =
        if (streakDays > 0) {
            stringResource(R.string.learn_hero_streak_days, streakDays)
        } else {
            stringResource(R.string.learn_hero_streak_start)
        }
    val headlineText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_start_title)
            goalReached -> stringResource(R.string.learn_hero_done_title)
            else -> stringResource(R.string.learn_hero_continue_title)
        }
    val subtitleText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_start_body)
            goalReached -> stringResource(R.string.learn_hero_done_body)
            else -> stringResource(R.string.learn_hero_continue_body, remainingXp)
        }
    val nextKicker =
        if (model.hasAnyCompleted) {
            stringResource(R.string.learn_hero_next_kicker, model.targetUnit.unit.order)
        } else {
            stringResource(R.string.learn_hero_start_kicker, model.targetUnit.unit.order)
        }
    val ctaText =
        when {
            !model.hasAnyCompleted -> stringResource(R.string.learn_hero_cta_start)
            goalReached -> stringResource(R.string.learn_hero_cta_more)
            else -> stringResource(R.string.learn_hero_cta_continue)
        }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = tokens.streakCardBg,
        contentColor = contentColor,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .bannerWaveAccents(
                        color1 = tokens.pillYellowBg.copy(alpha = 0.28f),
                        color2 = tokens.darkCardBg.copy(alpha = 0.14f),
                        color3 = Color.White.copy(alpha = 0.08f),
                    ).statusBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TintedPill(
                    text = xpPillText,
                    containerColor = tokens.darkCardBg,
                    contentColor = tokens.darkCardFg,
                    borderColor = Color.Transparent,
                    uppercase = false,
                )
                TintedPill(
                    text = streakPillText,
                    iconRes = if (streakDays > 0) R.drawable.ic_flame else null,
                    iconTint = tokens.streakCardBg,
                    containerColor = tokens.darkCardFg,
                    contentColor = tokens.darkCardBg,
                    borderColor = Color.Transparent,
                    uppercase = false,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = headlineText,
                    style = MaterialTheme.typography.headlineMedium,
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.92f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = tokens.darkCardBg.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, contentColor.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(28.dp)
                                .background(tokens.pillYellowBg, CircleShape),
                    ) {
                        Text(
                            text =
                                model.targetLesson.lesson.order
                                    .toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = tokens.pillYellowFg,
                            maxLines = 1,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = nextKicker.uppercase(),
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                ),
                            color = contentColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text =
                                stringResource(
                                    R.string.learn_hero_next_lesson,
                                    model.targetLesson.lesson.titleRu,
                                    model.targetLesson.lesson.title,
                                ),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.learn_hero_duration),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.pillYellowBg,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            BannerActionButton(
                onClick = onLaunch,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    painterResource(R.drawable.ic_play),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = ctaText,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun MistakesBannerSlot(
    openMistakes: Int,
    onOpenMistakes: () -> Unit,
) {
    var displayedCount by remember { mutableIntStateOf(openMistakes.coerceAtLeast(1)) }
    if (openMistakes > 0) {
        displayedCount = openMistakes
    }
    AnimatedVisibility(
        visible = openMistakes > 0,
        enter =
            expandVertically(KalbukasMotion.gentleSpring()) +
                fadeIn(tween(KalbukasMotion.SHORT_MS)),
        exit =
            shrinkVertically(KalbukasMotion.gentleSpring()) +
                fadeOut(tween(KalbukasMotion.FAST_MS)),
    ) {
        MistakesBanner(count = displayedCount, onClick = onOpenMistakes)
    }
}

@Composable
private fun UnlockSelectionBanner(onCancel: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    KalbukasCard(
        containerColor = scheme.primaryContainer,
        borderColor = scheme.primary.copy(alpha = 0.45f),
        borderWidth = 1.5.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.learn_unlock_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.learn_unlock_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.86f),
                )
            }
            TextButton(onClick = onCancel) {
                Text(
                    text = stringResource(R.string.learn_unlock_banner_cancel),
                    fontWeight = FontWeight.Bold,
                    color = scheme.primary,
                )
            }
        }
    }
}

@Composable
private fun MistakesBanner(
    count: Int,
    onClick: () -> Unit,
) {
    val tokens = KalbukasTheme.colors
    KalbukasCard(
        onClick = onClick,
        containerColor = tokens.mistakesContainer,
        borderColor = tokens.pillOrangeBg.copy(alpha = 0.55f),
        borderWidth = 1.5.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(42.dp).background(tokens.pillOrangeBg, CircleShape),
            ) {
                Icon(
                    painterResource(R.drawable.ic_mistakes),
                    contentDescription = null,
                    tint = tokens.pillOrangeFg,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = pluralStringResource(R.plurals.learn_mistakes_banner_title, count, count),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = tokens.onMistakesContainer,
                )
                Text(
                    text = stringResource(R.string.learn_mistakes_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onMistakesContainer.copy(alpha = 0.86f),
                )
            }
            Surface(
                shape = CircleShape,
                color = tokens.pillOrangeBg,
            ) {
                Text(
                    text = stringResource(R.string.learn_mistakes_banner_cta),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = tokens.pillOrangeFg,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

internal data class VisibleItemSnapshot(
    val index: Int,
    val offset: Int,
    val size: Int,
)

internal data class StickyUnitPlacement(
    val unitIndex: Int,
    val collapseFraction: Float,
    val translationYPx: Float,
)

internal fun resolveStickyUnitHeader(
    unitHeaderIndices: IntArray,
    firstVisibleItemIndex: Int,
    visibleItems: List<VisibleItemSnapshot>,
    compactHeightForUnit: (unitIndex: Int) -> Int,
    anchorTopPx: Int = 0,
    maxCollapseRangePx: Int = Int.MAX_VALUE,
): StickyUnitPlacement? {
    if (unitHeaderIndices.isEmpty()) return null
    val k =
        unitHeaderIndices.indexOfLast { headerIdx ->
            headerIdx < firstVisibleItemIndex ||
                visibleItems.firstOrNull { it.index == headerIdx }?.let { it.offset <= anchorTopPx } == true
        }
    if (k < 0) return null

    val compactHeightPx = compactHeightForUnit(k)
    if (compactHeightPx <= 0) return null

    val currentHeader = visibleItems.firstOrNull { it.index == unitHeaderIndices[k] }
    val collapseFraction =
        if (currentHeader == null) {
            1f
        } else {
            val scrolledPastAnchorPx = (anchorTopPx - currentHeader.offset).coerceAtLeast(0)
            val rawRangePx = (currentHeader.size - compactHeightPx + anchorTopPx).coerceAtLeast(1)
            val collapseRangePx = minOf(rawRangePx, maxCollapseRangePx.coerceAtLeast(1))
            (scrolledPastAnchorPx.toFloat() / collapseRangePx.toFloat()).coerceIn(0f, 1f)
        }

    val nextHeader =
        if (k + 1 < unitHeaderIndices.size) {
            visibleItems.firstOrNull { it.index == unitHeaderIndices[k + 1] }
        } else {
            null
        }
    val dockOffset = anchorTopPx * (1f - collapseFraction)
    val pushOffset =
        if (nextHeader != null && nextHeader.offset < compactHeightPx) {
            (nextHeader.offset - compactHeightPx).toFloat()
        } else {
            0f
        }
    val translationY = dockOffset + minOf(0f, pushOffset)

    return StickyUnitPlacement(
        unitIndex = k,
        collapseFraction = collapseFraction,
        translationYPx = translationY,
    )
}

/**
 * Single unified module header that physically compacts 1:1 with scroll (`collapseFraction` 0f -> 1f).
 * Every child is measured strictly once at t-invariant text constraints so no text reflow occurs during scroll.
 */
@Composable
private fun MorphingUnitHeader(
    pathUnit: PathUnit,
    collapseFraction: Float,
    isTopStage: Boolean,
    onOpenCheatSheet: () -> Unit,
    modifier: Modifier = Modifier,
    compactMistakesCount: Int = 0,
    onOpenMistakes: () -> Unit = {},
    actionsEnabled: Boolean = true,
    onCompactHeightMeasured: (Int) -> Unit = {},
) {
    val unit = pathUnit.unit
    val total = pathUnit.lessons.size
    val t = collapseFraction.coerceIn(0f, 1f)
    val dock = if (isTopStage) 1f else t
    val targetProgress = if (total == 0) 0f else pathUnit.completedCount.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.Emphasized),
        label = "unit-progress-${unit.id}",
    )
    val tokens = KalbukasTheme.colors
    val dark = unit.order % 2 == 0
    val containerColor = if (dark) tokens.darkCardBg else tokens.unitBanner
    val contentColor = if (dark) tokens.darkCardFg else tokens.onUnitBanner
    val border = if (dark && dock < 0.99f) BorderStroke(1.dp, tokens.darkCardBorder) else null
    val progressDesc = pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total)
    val fullProgressText = stringResource(R.string.learn_unit_progress_short, pathUnit.completedCount, total)
    val shortProgressText = "${pathUnit.completedCount}/$total"
    val suffixProgressText = fullProgressText.removePrefix(shortProgressText)
    val cheatSheetLabel = stringResource(R.string.learn_cheat_sheet)

    val secondaryAlpha = (1f - t / 0.52f).coerceIn(0f, 1f)
    val suffixAlpha = (1f - t * 2.2f).coerceIn(0f, 1f)
    val showMistakeChip = compactMistakesCount > 0
    val mistakeAlpha by animateFloatAsState(
        targetValue = if (showMistakeChip) 1f else 0f,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "compact-mistake-alpha",
    )
    val btnCompact = t > 0.65f || showMistakeChip
    val btnMorph by animateFloatAsState(
        targetValue = if (btnCompact) 1f else t,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "cheat-btn-morph",
    )
    val countScale = lerpFloat(1f, 0.84f, t)
    val outerHorizontalPad = lerp(16.dp, 0.dp, dock)
    val outerTopPad = lerp(UNIT_HEADER_VERTICAL_PAD, 0.dp, dock)
    val outerBottomPad = lerp(UNIT_HEADER_VERTICAL_PAD, 0.dp, dock)
    val topCorner = lerp(24.dp, 0.dp, dock)
    val bottomCorner = lerp(if (isTopStage) 28.dp else 24.dp, 18.dp, t)
    val waveAlpha = 1f - 0.82f * t
    val density = LocalDensity.current
    val statusBarTopPx =
        with(density) {
            WindowInsets.statusBars
                .asPaddingValues()
                .calculateTopPadding()
                .roundToPx()
        }
    val pendingCompactH = remember { IntArray(1) { -1 } }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    start = outerHorizontalPad,
                    end = outerHorizontalPad,
                    top = outerTopPad,
                    bottom = outerBottomPad,
                ).onPlaced {
                    val h = pendingCompactH[0]
                    if (h > 0) onCompactHeightMeasured(h)
                },
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape =
                RoundedCornerShape(
                    topStart = topCorner,
                    topEnd = topCorner,
                    bottomStart = bottomCorner,
                    bottomEnd = bottomCorner,
                ),
            color = containerColor,
            contentColor = contentColor,
            border = border,
            shadowElevation = 0.dp,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bannerWaveAccents(
                            color1 = contentColor.copy(alpha = 0.06f * waveAlpha),
                            color2 = tokens.bannerAccent.copy(alpha = 0.14f * waveAlpha),
                            color3 = tokens.cvPurple.copy(alpha = 0.12f * waveAlpha),
                        ),
            ) {
                Layout(
                    modifier = Modifier.fillMaxWidth(),
                    content = {
                        LevelChip(
                            level = unit.level,
                            modifier = Modifier.layoutId(ID_CHIP),
                        )
                        Text(
                            text =
                                if (unit.standalone) {
                                    stringResource(R.string.learn_unit_exam_badge)
                                } else {
                                    stringResource(R.string.learn_unit_number, unit.order)
                                },
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_UNIT_NUM),
                        )
                        Text(
                            text = unit.titleRu,
                            style = KalbukasTextStyles.unitCardTitle,
                            color = contentColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_RU).semantics { heading() },
                        )
                        Text(
                            text = unit.titleRu,
                            style = KalbukasTextStyles.compactStageTitle,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_RU_COMPACT).clearAndSetSemantics {},
                        )
                        Text(
                            text = unit.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = contentColor.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.layoutId(ID_TITLE_LT),
                        )
                        Canvas(
                            modifier =
                                Modifier
                                    .layoutId(ID_PROGRESS_BAR)
                                    .semantics { contentDescription = progressDesc },
                        ) {
                            val radius = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = contentColor.copy(alpha = 0.22f),
                                cornerRadius = radius,
                            )
                            val fillWidth = (size.width * animatedProgress.coerceIn(0f, 1f))
                            if (fillWidth > 0f) {
                                drawRoundRect(
                                    color = tokens.bannerAccent,
                                    size = Size(fillWidth, size.height),
                                    cornerRadius = radius,
                                )
                            }
                        }
                        Text(
                            text = shortProgressText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.bannerAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_COUNT_SHORT),
                        )
                        Text(
                            text = suffixProgressText,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = tokens.bannerAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_COUNT_SUFFIX),
                        )
                        Surface(
                            onClick = onOpenMistakes,
                            enabled = actionsEnabled && showMistakeChip,
                            shape = CircleShape,
                            color = tokens.pillOrangeBg,
                            contentColor = tokens.pillOrangeFg,
                            modifier =
                                Modifier
                                    .layoutId(ID_MISTAKE_CHIP)
                                    .semantics {
                                        if (compactMistakesCount > 0) {
                                            contentDescription = "$compactMistakesCount"
                                        }
                                    },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    painterResource(R.drawable.ic_mistakes),
                                    contentDescription = null,
                                    tint = tokens.pillOrangeFg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "$compactMistakesCount",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = tokens.pillOrangeFg,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenCheatSheet,
                            enabled = actionsEnabled,
                            shape = CircleShape,
                            color = contentColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, contentColor.copy(alpha = 0.30f)),
                            modifier =
                                Modifier
                                    .layoutId(ID_CHEAT_BTN)
                                    .semantics { contentDescription = cheatSheetLabel },
                        ) {}
                        Icon(
                            painterResource(R.drawable.ic_notes),
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.layoutId(ID_CHEAT_ICON).size(18.dp),
                        )
                        Text(
                            text = cheatSheetLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.layoutId(ID_CHEAT_LABEL),
                        )
                    },
                ) { measurables, constraints ->
                    val cardW = constraints.maxWidth
                    val padH = 16.dp.roundToPx()
                    val padTop0 = 12.dp.roundToPx()
                    val padBottom0 = 16.dp.roundToPx()
                    val topInset = lerpInt(0, statusBarTopPx, dock)
                    val fullInnerW = (cardW - padH * 2).coerceAtLeast(1)

                    val byId = measurables.associateBy { it.layoutId }
                    val relaxed = Constraints()

                    val chip = byId.getValue(ID_CHIP).measure(relaxed)
                    val mistakeChip = byId.getValue(ID_MISTAKE_CHIP).measure(relaxed)
                    val cheatIcon = byId.getValue(ID_CHEAT_ICON).measure(relaxed)
                    val cheatLabel = byId.getValue(ID_CHEAT_LABEL).measure(relaxed)
                    val countShort = byId.getValue(ID_COUNT_SHORT).measure(relaxed)
                    val countSuffix = byId.getValue(ID_COUNT_SUFFIX).measure(relaxed)

                    val gap6 = 6.dp.roundToPx()
                    val gap8 = 8.dp.roundToPx()
                    val gap10 = 10.dp.roundToPx()
                    val btnPadH0 = 12.dp.roundToPx()
                    val btnH0 = 36.dp.roundToPx()
                    val btnSize1 = 38.dp.roundToPx()
                    val btnW0 = cheatIcon.width + gap6 + cheatLabel.width + btnPadH0 * 2
                    val btnW = lerpInt(btnW0, btnSize1, btnMorph)
                    val btnH = lerpInt(btnH0, btnSize1, btnMorph)

                    val unitNum =
                        byId.getValue(ID_UNIT_NUM).measure(
                            Constraints(
                                maxWidth = (fullInnerW - chip.width - btnW0 - gap8 * 2).coerceAtLeast(0),
                            ),
                        )
                    val titleRu = byId.getValue(ID_TITLE_RU).measure(Constraints(maxWidth = fullInnerW))
                    val titleLt = byId.getValue(ID_TITLE_LT).measure(Constraints(maxWidth = fullInnerW))

                    val barH0 = 8.dp.roundToPx()
                    val barH1 = 3.5.dp.roundToPx()
                    val countRowH0 = maxOf(barH0, countShort.height, countSuffix.height)

                    // Expanded geometry (t = 0):
                    // Row 1: [A1] Модуль N  |  [Шпаргалка]
                    // Row 2: Title + Subtitle (tightly paired)
                    // Row 3: Progress bar + 2/4 уроков
                    val row1H0 = maxOf(chip.height, unitNum.height, btnH0)
                    val row1Y0 = topInset + padTop0
                    val titleY0 = row1Y0 + row1H0 + 10.dp.roundToPx()
                    val titleLtY0 = titleY0 + titleRu.height + 3.dp.roundToPx()
                    val row3Y0 = titleLtY0 + titleLt.height + 12.dp.roundToPx()
                    val expandedCardH = row3Y0 + countRowH0 + padBottom0

                    val barW0 = (fullInnerW - countShort.width - countSuffix.width - gap10).coerceAtLeast(40)
                    val btnX0 = cardW - padH - btnW0
                    val btnY0 = row1Y0 + (row1H0 - btnH0) / 2

                    // Compact geometry (t = 1)
                    val compactInnerH = STAGE_COMPACT_BAR_HEIGHT.roundToPx()
                    val usableCompactH = compactInnerH - (barH1 / 2)
                    val compactCardH = topInset + compactInnerH
                    val btnX1 = cardW - padH - btnSize1
                    val mistakeReserve = if (showMistakeChip) mistakeChip.width + gap6 else 0
                    val chipX1 = padH
                    val chipY1 = topInset + (usableCompactH - chip.height) / 2
                    val centerX1 = chipX1 + chip.width + gap8
                    val rightLimit1 = btnX1 - mistakeReserve - gap8
                    val centerW1 = (rightLimit1 - centerX1).coerceAtLeast(60)
                    val titleRuCompact = byId.getValue(ID_TITLE_RU_COMPACT).measure(Constraints(maxWidth = centerW1))
                    val fixedCompactScale =
                        KalbukasTextStyles.COMPACT_STAGE_TITLE_SP / KalbukasTextStyles.UNIT_CARD_TITLE_SP
                    val isSingleLineExpanded =
                        titleRu.height <= (titleRuCompact.height / fixedCompactScale * 1.25f).roundToInt()
                    val fitsCompactWithoutEllipsis =
                        (titleRu.width * fixedCompactScale) <= centerW1 + 1f
                    val canPureScale = isSingleLineExpanded && fitsCompactWithoutEllipsis
                    val btnY1 = topInset + (usableCompactH - btnSize1) / 2

                    pendingCompactH[0] = statusBarTopPx + compactInnerH

                    val barW = lerpInt(barW0, cardW, t)
                    val barH = lerpInt(barH0, barH1, t)
                    val cardH = lerpInt(expandedCardH, compactCardH, t)

                    val progressBar = byId.getValue(ID_PROGRESS_BAR).measure(Constraints.fixed(barW, barH))
                    val cheatBtn = byId.getValue(ID_CHEAT_BTN).measure(Constraints.fixed(btnW, btnH))

                    layout(cardW, cardH) {
                        val chipX = lerpInt(padH, chipX1, t)
                        val chipY = lerpInt(row1Y0 + (row1H0 - chip.height) / 2, chipY1, t)
                        chip.placeRelative(chipX, chipY)

                        unitNum.placeRelativeWithLayer(
                            x = chipX + chip.width + gap8,
                            y = lerpInt(row1Y0 + (row1H0 - unitNum.height) / 2, chipY1, t),
                        ) {
                            alpha = secondaryAlpha
                        }

                        if (canPureScale) {
                            val titleY1 =
                                topInset + ((usableCompactH - titleRu.height * fixedCompactScale) / 2f).roundToInt()
                            val curScale = lerpFloat(1f, fixedCompactScale, t)
                            titleRu.placeRelativeWithLayer(
                                x = lerpInt(padH, centerX1, t),
                                y = lerpInt(titleY0, titleY1, t),
                            ) {
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = curScale
                                scaleY = curScale
                            }
                        } else {
                            val titleY1 = topInset + (usableCompactH - titleRuCompact.height) / 2
                            val curX = lerpInt(padH, centerX1, t)
                            val curY = lerpInt(titleY0, titleY1, t)
                            val expAlpha = (1f - ((t - 0.16f) / 0.34f)).coerceIn(0f, 1f)
                            val compAlpha = ((t - 0.32f) / 0.42f).coerceIn(0f, 1f)
                            if (expAlpha > 0.005f) {
                                val expScale = lerpFloat(1f, fixedCompactScale, t)
                                titleRu.placeRelativeWithLayer(x = curX, y = curY) {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = expScale
                                    scaleY = expScale
                                    alpha = expAlpha
                                }
                            }
                            if (compAlpha > 0.005f) {
                                val compScale = lerpFloat(1f / fixedCompactScale, 1f, t)
                                titleRuCompact.placeRelativeWithLayer(x = curX, y = curY) {
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = compScale
                                    scaleY = compScale
                                    alpha = compAlpha
                                }
                            }
                        }

                        titleLt.placeRelativeWithLayer(
                            x = padH,
                            y = titleLtY0,
                        ) {
                            alpha = secondaryAlpha
                            translationY = -6.dp.toPx() * t
                        }

                        progressBar.placeRelative(
                            x = lerpInt(padH, 0, t),
                            y = lerpInt(row3Y0 + (countRowH0 - barH0) / 2, cardH - barH1, t),
                        )

                        val countShortX0 = padH + barW0 + gap10
                        val countShortY0 = row3Y0 + (countRowH0 - countShort.height) / 2
                        countShort.placeRelativeWithLayer(x = countShortX0, y = countShortY0) {
                            alpha = secondaryAlpha
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            scaleX = countScale
                            scaleY = countScale
                        }
                        countSuffix.placeRelativeWithLayer(
                            x = countShortX0 + countShort.width,
                            y = row3Y0 + (countRowH0 - countSuffix.height) / 2,
                        ) {
                            alpha = suffixAlpha
                        }

                        val actualBtnX = lerpInt(btnX0, btnX1, btnMorph)
                        val actualBtnY = lerpInt(btnY0, btnY1, t)
                        cheatBtn.placeRelative(x = actualBtnX, y = actualBtnY)
                        val iconOffsetX = lerpInt(btnPadH0, (btnSize1 - cheatIcon.width) / 2, btnMorph)
                        cheatIcon.placeRelative(
                            x = actualBtnX + iconOffsetX,
                            y = actualBtnY + (btnH - cheatIcon.height) / 2,
                        )
                        cheatLabel.placeRelativeWithLayer(
                            x = actualBtnX + btnPadH0 + cheatIcon.width + gap6,
                            y = actualBtnY + (btnH - cheatLabel.height) / 2,
                        ) {
                            alpha = (1f - btnMorph * 2.1f).coerceIn(0f, 1f)
                        }

                        if (mistakeAlpha > 0.01f) {
                            mistakeChip.placeRelativeWithLayer(
                                x = actualBtnX - gap6 - mistakeChip.width,
                                y = topInset + (usableCompactH - mistakeChip.height) / 2,
                            ) {
                                alpha = mistakeAlpha
                                val mScale = lerpFloat(0.88f, 1f, mistakeAlpha)
                                scaleX = mScale
                                scaleY = mScale
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun lerpInt(
    start: Int,
    stop: Int,
    fraction: Float,
): Int = (start + (stop - start) * fraction).roundToInt()

private fun lerpFloat(
    start: Float,
    stop: Float,
    fraction: Float,
): Float = start + (stop - start) * fraction

private const val ID_CHIP = "chip"
private const val ID_UNIT_NUM = "unitNum"
private const val ID_TITLE_RU = "titleRu"
private const val ID_TITLE_RU_COMPACT = "titleRuCompact"
private const val ID_TITLE_LT = "titleLt"
private const val ID_PROGRESS_BAR = "progressBar"
private const val ID_COUNT_SHORT = "countShort"
private const val ID_COUNT_SUFFIX = "countSuffix"
private const val ID_MISTAKE_CHIP = "mistakeChip"
private const val ID_CHEAT_BTN = "cheatBtn"
private const val ID_CHEAT_ICON = "cheatIcon"
private const val ID_CHEAT_LABEL = "cheatLabel"

/** Normalized horizontal swing (-1..1) repeating every eight lessons. */
private val ZigZagFactors = listOf(0f, 0.65f, 1f, 0.65f, 0f, -0.65f, -1f, -0.65f)

private fun factorForOrder(order: Int): Float = ZigZagFactors[(order - 1).mod(ZigZagFactors.size)]

@Composable
private fun LessonPathStep(
    pathLesson: PathLesson,
    previousLesson: PathLesson?,
    isCurrentFocus: Boolean,
    onClick: () -> Unit,
) {
    val lesson = pathLesson.lesson
    val currentFactor = factorForOrder(lesson.order)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Reserve 196dp for the centered label column + safe margins so labels never clip on 360dp phones.
        val maxOffset = ((maxWidth - LABEL_RESERVED_WIDTH) / 2f).coerceIn(0.dp, MAX_ZIGZAG_OFFSET)
        val xOffset = maxOffset * currentFactor

        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (previousLesson != null) {
                val prevFactor = factorForOrder(previousLesson.lesson.order)
                PathConnector(
                    fromOffset = maxOffset * prevFactor,
                    toOffset = xOffset,
                    completed = previousLesson.status == LessonStatus.COMPLETED,
                )
            } else {
                Spacer(Modifier.height(6.dp))
            }
            LessonNode(
                pathLesson = pathLesson,
                xOffset = xOffset,
                isCurrentFocus = isCurrentFocus,
                onClick = onClick,
            )
        }
    }
}

@Composable
private fun PathConnector(
    fromOffset: Dp,
    toOffset: Dp,
    completed: Boolean,
) {
    val color = if (completed) KalbukasTheme.colors.pathTrackDone else KalbukasTheme.colors.pathTrack
    Canvas(Modifier.fillMaxWidth().height(CONNECTOR_HEIGHT)) {
        val cx = size.width / 2f
        val startX = cx + fromOffset.toPx()
        val endX = cx + toOffset.toPx()
        val path =
            Path().apply {
                moveTo(startX, 0f)
                cubicTo(startX, size.height * 0.55f, endX, size.height * 0.45f, endX, size.height)
            }
        drawPath(
            path = path,
            color = color.copy(alpha = if (completed) 0.72f else 0.85f),
            style =
                Stroke(
                    width = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                    pathEffect =
                        if (completed) {
                            null
                        } else {
                            PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx()))
                        },
                ),
        )
    }
}

@Composable
private fun LessonNode(
    pathLesson: PathLesson,
    xOffset: Dp,
    isCurrentFocus: Boolean,
    onClick: () -> Unit,
) {
    val lesson = pathLesson.lesson
    val scheme = MaterialTheme.colorScheme
    val baltic = KalbukasTheme.colors
    val description =
        when (pathLesson.status) {
            LessonStatus.COMPLETED -> stringResource(R.string.learn_lesson_completed, lesson.titleRu)
            LessonStatus.AVAILABLE -> stringResource(R.string.learn_lesson_available, lesson.titleRu)
            LessonStatus.LOCKED -> stringResource(R.string.learn_lesson_locked, lesson.titleRu)
        }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "node-press",
    )
    val isPerfect =
        pathLesson.status == LessonStatus.COMPLETED &&
            (pathLesson.bestAccuracy ?: 0f) >= PERFECT_ACCURACY
    val outerSize =
        when {
            isCurrentFocus -> NODE_FOCUS_OUTER_SIZE
            pathLesson.status == LessonStatus.AVAILABLE -> NODE_ACTIVE_RING_SIZE + 2.dp
            pathLesson.status == LessonStatus.COMPLETED -> NODE_COMPLETED_OUTER_SIZE
            else -> NODE_LOCKED_OUTER_SIZE
        }

    Column(
        modifier =
            Modifier
                .offset(x = xOffset)
                .widthIn(max = LABEL_MAX_WIDTH)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isCurrentFocus) {
            Surface(
                shape = CircleShape,
                color = baltic.pillInkBg,
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                ) {
                    Box(Modifier.size(6.dp).background(baltic.bannerAccent, CircleShape))
                    Text(
                        text = stringResource(R.string.learn_start_badge).uppercase(),
                        style =
                            MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                        color = baltic.pillInkFg,
                    )
                }
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(outerSize).scale(pressScale),
        ) {
            when (pathLesson.status) {
                LessonStatus.AVAILABLE -> {
                    if (isCurrentFocus) {
                        FocusRippleRing(color = scheme.primary)
                    }
                    Box(
                        Modifier
                            .size(NODE_ACTIVE_RING_SIZE)
                            .border(1.5.dp, scheme.primary.copy(alpha = 0.28f), CircleShape),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(NODE_ACTIVE_DISC_SIZE)
                                .clip(CircleShape)
                                .background(scheme.primary, CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = onClick,
                                ).semantics { contentDescription = description },
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_play),
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                LessonStatus.COMPLETED -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(NODE_COMPLETED_SIZE)
                                .clip(CircleShape)
                                .background(scheme.surface, CircleShape)
                                .border(1.5.dp, baltic.success.copy(alpha = 0.45f), CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = onClick,
                                ).semantics { contentDescription = description },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(NODE_COMPLETED_CORE_SIZE)
                                    .background(baltic.success, CircleShape),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                tint = baltic.onSuccess,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }
                    if (isPerfect) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(22.dp)
                                    .background(scheme.background, CircleShape)
                                    .padding(2.dp)
                                    .background(baltic.bannerAccent, CircleShape),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_star),
                                contentDescription = stringResource(R.string.learn_perfect_badge),
                                tint = baltic.pillYellowFg,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                    }
                }

                LessonStatus.LOCKED -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier =
                            Modifier
                                .size(NODE_LOCKED_SIZE)
                                .clip(CircleShape)
                                .background(scheme.surface, CircleShape)
                                .border(1.dp, scheme.outlineVariant, CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                    onClick = onClick,
                                ).semantics { contentDescription = description },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier =
                                Modifier
                                    .size(NODE_LOCKED_CORE_SIZE)
                                    .background(baltic.grayCardBg, CircleShape),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_lock),
                                contentDescription = null,
                                tint = scheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = lesson.titleRu,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = if (pathLesson.status == LessonStatus.LOCKED) scheme.onSurfaceVariant else scheme.onBackground,
        )
        Text(
            text = lesson.title,
            style = MaterialTheme.typography.labelSmall,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FocusRippleRing(color: Color) {
    val transition = rememberInfiniteTransition(label = "node-ripple")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(KalbukasMotion.PULSE_MS, easing = KalbukasMotion.EmphasizedDecel),
                repeatMode = RepeatMode.Restart,
            ),
        label = "node-ripple-progress",
    )
    val scale = 1f + progress * 0.18f
    val alpha = (1f - progress) * 0.42f
    Box(
        Modifier
            .size(NODE_ACTIVE_RING_SIZE)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }.border(1.5.dp, color, CircleShape),
    )
}

private const val LEARN_PREAMBLE_ITEM_COUNT = 2
private val UNIT_HEADER_VERTICAL_PAD = 14.dp
private val STICKY_DEFAULT_HEIGHT = STAGE_COMPACT_BAR_HEIGHT
private val LABEL_RESERVED_WIDTH = 196.dp
private val LABEL_MAX_WIDTH = 176.dp
private val MAX_ZIGZAG_OFFSET = 64.dp
private val CONNECTOR_HEIGHT = 28.dp
private val NODE_FOCUS_OUTER_SIZE = 92.dp
private val NODE_ACTIVE_RING_SIZE = 76.dp
private val NODE_ACTIVE_DISC_SIZE = 68.dp
private val NODE_COMPLETED_OUTER_SIZE = 68.dp
private val NODE_COMPLETED_SIZE = 64.dp
private val NODE_COMPLETED_CORE_SIZE = 52.dp
private val NODE_LOCKED_OUTER_SIZE = 62.dp
private val NODE_LOCKED_SIZE = 60.dp
private val NODE_LOCKED_CORE_SIZE = 48.dp
private const val PERFECT_ACCURACY = 0.999f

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
