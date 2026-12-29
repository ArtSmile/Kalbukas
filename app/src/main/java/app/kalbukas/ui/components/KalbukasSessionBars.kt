package app.kalbukas.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme

/** 48dp touch-target bordered round icon button for light/dark sand session top bars. */
@Composable
fun SessionRoundIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "session-icon-scale",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp),
    ) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = CircleShape,
            color = scheme.surface,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, scheme.outlineVariant),
            modifier =
                Modifier
                    .size(38.dp)
                    .scale(scale)
                    .semantics {
                        this.contentDescription = contentDescription
                        role = Role.Button
                    },
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = scheme.onSurface,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

/** Shared bordered 12dp capsule progress bar used across Lesson and FSRS Review sessions. */
@Composable
fun BalticCapsuleProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = KalbukasMotion.gentleSpring(),
        label = "baltic-capsule-progress",
    )
    val percent = (clamped * 100).toInt()
    val progressLabel = stringResource(R.string.lesson_progress, percent)
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    val trackColor = scheme.surface
    val trackBorder = scheme.onBackground.copy(alpha = 0.22f)
    val fill = if (clamped >= 1f) tokens.success else scheme.primary

    Canvas(
        modifier =
            modifier
                .height(12.dp)
                .clip(CircleShape)
                .semantics { contentDescription = progressLabel },
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = radius)
        val stroke = 1.dp.toPx()
        drawRoundRect(
            color = trackBorder,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = radius,
            style = Stroke(width = stroke),
        )
        val inset = 2.dp.toPx()
        val innerWidth = (size.width - inset * 2f).coerceAtLeast(0f)
        val innerHeight = (size.height - inset * 2f).coerceAtLeast(0f)
        val fillWidth = (innerWidth * animatedProgress).coerceAtLeast(0f)
        if (fillWidth > 0f && innerHeight > 0f) {
            val fillRadius = CornerRadius(innerHeight / 2f, innerHeight / 2f)
            drawRoundRect(
                color = fill,
                topLeft = Offset(inset, inset),
                size = Size(fillWidth.coerceAtLeast(innerHeight).coerceAtMost(innerWidth), innerHeight),
                cornerRadius = fillRadius,
            )
        }
    }
}

/** Compact full-pill segmented switch (e.g. Карточки | Список) matching the floating nav bar grammar. */
@Composable
fun KalbukasCapsuleSwitch(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tokens = KalbukasTheme.colors
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEachIndexed { index, label ->
                val active = index == selectedIndex
                val bg by animateColorAsState(
                    targetValue = if (active) tokens.pillInkBg else Color.Transparent,
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "capsule-switch-bg-$index",
                )
                val fg by animateColorAsState(
                    targetValue = if (active) tokens.pillInkFg else scheme.onSurfaceVariant,
                    animationSpec = tween(KalbukasMotion.SHORT_MS),
                    label = "capsule-switch-fg-$index",
                )
                Surface(
                    shape = CircleShape,
                    color = bg,
                    modifier =
                        Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.RadioButton) { onSelect(index) }
                            .semantics { selected = active },
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

/** Flat bottom action bar shared across CheatSheet, LessonPrep, and FSRS Review screens. */
@Composable
fun KalbukasBottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = scheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                content = content,
            )
        }
    }
}
