package app.kalbukas.ui.learn

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTextStyles
import app.kalbukas.ui.theme.KalbukasTheme

/** Normalized horizontal swing (-1..1) repeating every eight lessons. */
private val ZigZagFactors = listOf(0f, 0.65f, 1f, 0.65f, 0f, -0.65f, -1f, -0.65f)

private fun factorForOrder(order: Int): Float = ZigZagFactors[(order - 1).mod(ZigZagFactors.size)]

@Composable
internal fun LessonPathStep(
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
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(CONNECTOR_HEIGHT)
            .drawWithCache {
                val cx = size.width / 2f
                val startX = cx + fromOffset.toPx()
                val endX = cx + toOffset.toPx()
                val path =
                    Path().apply {
                        moveTo(startX, 0f)
                        cubicTo(startX, size.height * 0.55f, endX, size.height * 0.45f, endX, size.height)
                    }
                val stroke =
                    Stroke(
                        width = 4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect =
                            if (completed) {
                                null
                            } else {
                                PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 8.dp.toPx()))
                            },
                    )
                val strokeColor = color.copy(alpha = if (completed) 0.72f else 0.85f)
                onDrawBehind {
                    drawPath(
                        path = path,
                        color = strokeColor,
                        style = stroke,
                    )
                }
            },
    )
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
                        style = KalbukasTextStyles.kickerUppercase,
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
