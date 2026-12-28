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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
import app.kalbukas.ui.components.BannerProgressBar
import app.kalbukas.ui.components.GlassPill
import app.kalbukas.ui.components.KalbukasCard
import app.kalbukas.ui.components.KalbukasHeroBanner
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents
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
    LearnScreen(
        state = state,
        onLessonClick = { lesson ->
            if (lesson.status == LessonStatus.LOCKED) {
                haptics.reject()
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(lockedHint)
                }
            } else {
                haptics.tap()
                onOpenLesson(lesson.lesson.id)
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
    )
}

@Composable
fun LearnScreen(
    state: LearnUiState,
    onLessonClick: (PathLesson) -> Unit,
    onOpenCheatSheet: (String) -> Unit,
    onOpenMistakes: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (state.loading) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val nextAvailableId =
        remember(state.units) {
            state.units
                .asSequence()
                .flatMap { it.lessons.asSequence() }
                .firstOrNull { it.status == LessonStatus.AVAILABLE }
                ?.lesson
                ?.id
        }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val headerVerticalPadPx = remember(density) { with(density) { UNIT_HEADER_VERTICAL_PAD.roundToPx() } }
    val crossfadeRangePx = remember(density) { with(density) { STICKY_CROSSFADE_RANGE.roundToPx() } }
    val defaultCompactHeightPx = remember(density) { with(density) { STICKY_DEFAULT_HEIGHT.roundToPx() } }
    var compactHeightPx by remember { mutableIntStateOf(defaultCompactHeightPx) }
    val unitHeaderIndices =
        remember(state.units) {
            var nextIndex = 1
            IntArray(state.units.size) { i ->
                val current = nextIndex
                nextIndex += 1 + state.units[i].lessons.size
                current
            }
        }
    val stickyPlacement by remember(unitHeaderIndices, headerVerticalPadPx, crossfadeRangePx) {
        derivedStateOf {
            val info = listState.layoutInfo
            resolveStickyUnitHeader(
                unitHeaderIndices = unitHeaderIndices,
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                visibleItems = info.visibleItemsInfo.map { VisibleItemSnapshot(it.index, it.offset, it.size) },
                compactHeightPx = compactHeightPx,
                headerVerticalPadPx = headerVerticalPadPx,
                crossfadeRangePx = crossfadeRangePx,
            )
        }
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp),
        ) {
            item(key = "header") {
                LearnTopSection(openMistakes = state.openMistakes, onOpenMistakes = onOpenMistakes)
            }
            if (state.units.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.learn_empty),
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.units.forEach { pathUnit ->
                item(key = pathUnit.unit.id) {
                    UnitHeader(pathUnit, onOpenCheatSheet = { onOpenCheatSheet(pathUnit.unit.id) })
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
            CompactUnitStickyHeader(
                pathUnit = activeUnit,
                onOpenCheatSheet = { onOpenCheatSheet(activeUnit.unit.id) },
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .onSizeChanged { size ->
                            if (size.height > 0 && size.height != compactHeightPx) {
                                compactHeightPx = size.height
                            }
                        }.graphicsLayer {
                            translationY = placement.translationYPx
                            alpha = placement.alpha
                        },
            )
        }
    }
}

@Composable
private fun LearnTopSection(
    openMistakes: Int,
    onOpenMistakes: () -> Unit,
) {
    var displayedCount by remember { mutableIntStateOf(openMistakes.coerceAtLeast(1)) }
    if (openMistakes > 0) {
        displayedCount = openMistakes
    }
    Column(Modifier.fillMaxWidth()) {
        ScreenHeader(
            title = stringResource(R.string.tab_learn),
            subtitle = stringResource(R.string.learn_subtitle),
        )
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
}

@Composable
private fun MistakesBanner(
    count: Int,
    onClick: () -> Unit,
) {
    val tokens = KalbukasTheme.colors
    KalbukasCard(
        onClick = onClick,
        containerColor = tokens.warningContainer,
        borderColor = tokens.pillOrangeBg.copy(alpha = 0.45f),
        borderWidth = 1.5.dp,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp),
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
                    color = tokens.onWarningContainer,
                )
                Text(
                    text = stringResource(R.string.learn_mistakes_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.onWarningContainer.copy(alpha = 0.86f),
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

@Composable
private fun CompactUnitStickyHeader(
    pathUnit: PathUnit,
    onOpenCheatSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unit = pathUnit.unit
    val total = pathUnit.lessons.size
    val targetProgress = if (total == 0) 0f else pathUnit.completedCount.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.Emphasized),
        label = "sticky-unit-progress-${unit.id}",
    )
    val tokens = KalbukasTheme.colors
    val dark = unit.order % 2 == 0
    val containerColor = if (dark) tokens.darkCardBg else tokens.unitBanner
    val contentColor = if (dark) tokens.darkCardFg else tokens.onUnitBanner
    val border = if (dark) BorderStroke(1.dp, tokens.darkCardBorder) else null
    val progressDesc = pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = containerColor,
            contentColor = contentColor,
            border = border,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .bannerWaveAccents(
                            color1 = contentColor.copy(alpha = 0.06f),
                            color2 = tokens.bannerAccent.copy(alpha = 0.14f),
                            color3 = tokens.cvPurple.copy(alpha = 0.12f),
                        ).padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LevelChip(unit.level)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${stringResource(R.string.learn_unit_number, unit.order)} · ${unit.titleRu}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.semantics { contentDescription = progressDesc },
                    ) {
                        BannerProgressBar(
                            progress = animatedProgress,
                            contentColor = contentColor,
                            barHeight = 5.dp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${pathUnit.completedCount}/$total",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = tokens.bannerAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onOpenCheatSheet),
                ) {
                    GlassPill(
                        contentColor = contentColor,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                painterResource(R.drawable.ic_notes),
                                contentDescription = stringResource(R.string.learn_cheat_sheet),
                                tint = contentColor,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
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
    val translationYPx: Float,
    val alpha: Float,
)

internal fun resolveStickyUnitHeader(
    unitHeaderIndices: IntArray,
    firstVisibleItemIndex: Int,
    visibleItems: List<VisibleItemSnapshot>,
    compactHeightPx: Int,
    headerVerticalPadPx: Int,
    crossfadeRangePx: Int,
): StickyUnitPlacement? {
    if (unitHeaderIndices.isEmpty() || compactHeightPx <= 0) return null
    val k = unitHeaderIndices.indexOfLast { it <= firstVisibleItemIndex }
    if (k < 0) return null

    val currentHeader = visibleItems.firstOrNull { it.index == unitHeaderIndices[k] }
    val cardBottom = currentHeader?.let { it.offset + it.size - headerVerticalPadPx }
    val safeFadeRange = crossfadeRangePx.coerceAtLeast(1)
    val enterStart = compactHeightPx + safeFadeRange
    if (cardBottom != null && cardBottom >= enterStart) return null
    val alpha =
        if (cardBottom != null && cardBottom > compactHeightPx) {
            ((enterStart - cardBottom).toFloat() / safeFadeRange).coerceIn(0f, 1f)
        } else {
            1f
        }

    val nextHeader =
        if (k + 1 < unitHeaderIndices.size) {
            visibleItems.firstOrNull { it.index == unitHeaderIndices[k + 1] }
        } else {
            null
        }
    val translationY =
        if (nextHeader != null && nextHeader.offset < compactHeightPx) {
            (nextHeader.offset - compactHeightPx).toFloat()
        } else {
            0f
        }

    return StickyUnitPlacement(
        unitIndex = k,
        translationYPx = translationY,
        alpha = alpha,
    )
}

@Composable
private fun UnitHeader(
    pathUnit: PathUnit,
    onOpenCheatSheet: () -> Unit,
) {
    val unit = pathUnit.unit
    val total = pathUnit.lessons.size
    val targetProgress = if (total == 0) 0f else pathUnit.completedCount.toFloat() / total
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(KalbukasMotion.MEDIUM_MS, easing = KalbukasMotion.Emphasized),
        label = "unit-progress-${unit.id}",
    )
    val tokens = KalbukasTheme.colors
    KalbukasHeroBanner(
        dark = unit.order % 2 == 0,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = UNIT_HEADER_VERTICAL_PAD),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { bannerContent ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LevelChip(unit.level)
            Text(
                stringResource(R.string.learn_unit_number, unit.order),
                style = MaterialTheme.typography.labelLarge,
                color = bannerContent.copy(alpha = 0.9f),
            )
        }
        Text(
            unit.titleRu,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            unit.title,
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic,
            color = bannerContent.copy(alpha = 0.82f),
        )
        Spacer(Modifier.height(2.dp))
        BannerProgressBar(progress = animatedProgress, contentColor = bannerContent)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val progressDesc =
                pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total)
            GlassPill(
                contentColor = bannerContent,
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .padding(end = 10.dp)
                        .semantics { contentDescription = progressDesc },
            ) {
                Text(
                    text = stringResource(R.string.learn_unit_progress_short, pathUnit.completedCount, total),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tokens.bannerAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            OutlinedButton(
                onClick = onOpenCheatSheet,
                shape = CircleShape,
                border = BorderStroke(1.dp, bannerContent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    painterResource(R.drawable.ic_notes),
                    contentDescription = null,
                    tint = bannerContent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.learn_cheat_sheet),
                    color = bannerContent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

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

private val UNIT_HEADER_VERTICAL_PAD = 14.dp
private val STICKY_DEFAULT_HEIGHT = 72.dp
private val STICKY_CROSSFADE_RANGE = 32.dp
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
