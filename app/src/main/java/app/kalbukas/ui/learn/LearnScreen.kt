package app.kalbukas.ui.learn

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.unit.IntOffset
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
import app.kalbukas.ui.components.LevelChip
import app.kalbukas.ui.components.ScreenHeader
import app.kalbukas.ui.components.rememberKalbukasHaptics
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.ModernUi
import app.kalbukas.ui.theme.ModernUi.drawCvWaveAccents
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
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 36.dp),
    ) {
        item(key = "header") {
            LearnTopHeader(openMistakes = state.openMistakes, onOpenMistakes = onOpenMistakes)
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
}

@Composable
private fun LearnTopHeader(
    openMistakes: Int,
    onOpenMistakes: () -> Unit,
) {
    val hasMistakes = openMistakes > 0
    val modern = KalbukasTheme.isModern
    val tokens = KalbukasTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(end = 16.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.tab_learn),
            subtitle = stringResource(R.string.learn_subtitle),
            modifier = Modifier.weight(1f),
        )
        FilledTonalButton(
            onClick = onOpenMistakes,
            shape = ModernUi.pillButtonShape(),
            border =
                if (modern && !hasMistakes) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground)
                } else {
                    null
                },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            colors =
                when {
                    modern && hasMistakes -> {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.pillOrangeBg,
                            contentColor = tokens.pillOrangeFg,
                        )
                    }

                    modern -> {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                        )
                    }

                    hasMistakes -> {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = tokens.warningContainer,
                            contentColor = tokens.onWarningContainer,
                        )
                    }

                    else -> {
                        ButtonDefaults.filledTonalButtonColors()
                    }
                },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(painterResource(R.drawable.ic_mistakes), contentDescription = null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text =
                    if (hasMistakes) {
                        stringResource(R.string.learn_mistakes_count, openMistakes)
                    } else {
                        stringResource(R.string.learn_mistakes)
                    },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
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
    val modern = KalbukasTheme.isModern
    val tokens = KalbukasTheme.colors
    val isDarkCard = modern && unit.order % 2 == 0
    val bannerContainer = if (isDarkCard) tokens.darkCardBg else tokens.unitBanner
    val bannerContent = if (isDarkCard) tokens.darkCardFg else tokens.onUnitBanner
    val bannerBorder = if (isDarkCard) BorderStroke(1.dp, tokens.darkCardBorder) else null
    val waveTint = bannerContent.copy(alpha = 0.08f)

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        shape = MaterialTheme.shapes.large,
        border = bannerBorder,
        colors = CardDefaults.cardColors(containerColor = bannerContainer, contentColor = bannerContent),
        elevation = CardDefaults.cardElevation(defaultElevation = ModernUi.cardElevation(2.dp)),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .then(
                        if (modern) {
                            Modifier.drawCvWaveAccents(
                                color1 = bannerContent.copy(alpha = 0.06f),
                                color2 = tokens.bannerAccent.copy(alpha = 0.14f),
                                color3 = tokens.cvPurple.copy(alpha = 0.12f),
                            )
                        } else {
                            Modifier.drawBehind {
                                // Subtle Baltic dune contour across the lower half of the banner.
                                val wave =
                                    Path().apply {
                                        moveTo(0f, size.height * 0.72f)
                                        cubicTo(
                                            size.width * 0.30f,
                                            size.height * 0.48f,
                                            size.width * 0.68f,
                                            size.height * 0.94f,
                                            size.width,
                                            size.height * 0.62f,
                                        )
                                        lineTo(size.width, size.height)
                                        lineTo(0f, size.height)
                                        close()
                                    }
                                drawPath(wave, color = waveTint)
                            }
                        },
                    ).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
                color = tokens.bannerAccent,
                trackColor = bannerContent.copy(alpha = 0.22f),
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (modern) {
                    Surface(
                        shape = CircleShape,
                        color = bannerContent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, bannerContent.copy(alpha = 0.28f)),
                        modifier = Modifier.weight(1f, fill = false).padding(end = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${pathUnit.completedCount}/$total",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = tokens.bannerAccent,
                            )
                            Text(
                                text =
                                    pluralStringResource(
                                        R.plurals.learn_unit_progress,
                                        total,
                                        pathUnit.completedCount,
                                        total,
                                    ),
                                style = MaterialTheme.typography.labelSmall,
                                color = bannerContent.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                } else {
                    Text(
                        pluralStringResource(R.plurals.learn_unit_progress, total, pathUnit.completedCount, total),
                        style = MaterialTheme.typography.labelMedium,
                        color = bannerContent.copy(alpha = 0.88f),
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                    )
                }
                OutlinedButton(
                    onClick = onOpenCheatSheet,
                    shape = ModernUi.pillButtonShape(),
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
    val modern = KalbukasTheme.isModern
    val (container, rim, content, iconRes) =
        when (pathLesson.status) {
            LessonStatus.COMPLETED -> {
                if (modern) {
                    NodeColors(baltic.success, baltic.pineRim, baltic.onSuccess, R.drawable.ic_check)
                } else {
                    NodeColors(scheme.secondary, baltic.pineRim, scheme.onSecondary, R.drawable.ic_check)
                }
            }

            LessonStatus.AVAILABLE -> {
                if (modern) {
                    NodeColors(baltic.pillInkBg, baltic.bannerAccent, baltic.pillInkFg, R.drawable.ic_play)
                } else {
                    NodeColors(scheme.primary, baltic.amberRim, scheme.onPrimary, R.drawable.ic_play)
                }
            }

            LessonStatus.LOCKED -> {
                NodeColors(
                    baltic.lockedNode,
                    baltic.lockedRim,
                    scheme.onSurfaceVariant,
                    R.drawable.ic_lock,
                )
            }
        }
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
                color = if (modern) baltic.pillYellowBg else scheme.primaryContainer,
                border =
                    if (modern) {
                        null
                    } else {
                        BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f))
                    },
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                Text(
                    text =
                        if (modern) {
                            stringResource(R.string.learn_start_badge).uppercase()
                        } else {
                            stringResource(R.string.learn_start_badge)
                        },
                    style =
                        if (modern) {
                            MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            )
                        } else {
                            MaterialTheme.typography.labelSmall
                        },
                    color = if (modern) baltic.pillYellowFg else scheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(NODE_OUTER_SIZE).scale(pressScale),
        ) {
            if (isCurrentFocus) {
                BreathingAmberRing(color = scheme.primary)
            }
            // Tactile bottom rim for subtle Baltic depth.
            Box(
                modifier =
                    Modifier
                        .size(NODE_DISC_SIZE)
                        .offset { IntOffset(0, (if (pressed) 1.dp else 4.dp).roundToPx()) }
                        .background(rim, CircleShape),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(NODE_DISC_SIZE)
                        .offset { IntOffset(0, (if (pressed) 2.dp else 0.dp).roundToPx()) }
                        .clip(CircleShape)
                        .background(container, CircleShape)
                        .then(
                            if (pathLesson.status == LessonStatus.AVAILABLE) {
                                Modifier.border(
                                    2.5.dp,
                                    if (modern) baltic.bannerAccent else scheme.primaryContainer,
                                    CircleShape,
                                )
                            } else {
                                Modifier
                            },
                        ).clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            role = Role.Button,
                            onClick = onClick,
                        ).semantics { contentDescription = description },
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(30.dp),
                )
            }
            if (isPerfect) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = (-2).dp, y = (-2).dp)
                            .size(24.dp)
                            .background(scheme.background, CircleShape)
                            .padding(2.dp)
                            .background(baltic.gintarai, CircleShape),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_star),
                        contentDescription = stringResource(R.string.learn_perfect_badge),
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(13.dp),
                    )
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
private fun BreathingAmberRing(color: Color) {
    val transition = rememberInfiniteTransition(label = "node-halo")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
            infiniteRepeatable(
                tween(KalbukasMotion.PULSE_MS, easing = KalbukasMotion.Emphasized),
                RepeatMode.Reverse,
            ),
        label = "node-halo-progress",
    )
    val scale = 0.98f + pulse * 0.14f
    val alpha = 0.34f - pulse * 0.24f
    Box(
        Modifier
            .scale(scale)
            .size(NODE_HALO_BASE_SIZE)
            .border(3.dp, color.copy(alpha = alpha), CircleShape),
    )
}

private data class NodeColors(
    val container: Color,
    val rim: Color,
    val content: Color,
    val iconRes: Int,
)

private val LABEL_RESERVED_WIDTH = 196.dp
private val LABEL_MAX_WIDTH = 176.dp
private val MAX_ZIGZAG_OFFSET = 64.dp
private val CONNECTOR_HEIGHT = 28.dp
private val NODE_OUTER_SIZE = 92.dp
private val NODE_HALO_BASE_SIZE = 76.dp
private val NODE_DISC_SIZE = 68.dp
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

@Preview(name = "Dark 360dp", widthDp = 360, showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun LearnScreenDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) { LearnScreen(previewState, {}, {}, {}) }
}
