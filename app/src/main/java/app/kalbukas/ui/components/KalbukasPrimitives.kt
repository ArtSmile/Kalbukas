package app.kalbukas.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.ui.theme.KalbukasButtonDefaults
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import app.kalbukas.ui.theme.bannerWaveAccents

/** Flat bordered surface card matching the unified 24dp radius design system. */
@Composable
fun KalbukasCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        content = content,
    )
}

/** Pressable flat bordered card with shared snappy spring press feedback. */
@Composable
fun KalbukasCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    pressScale: Float = 0.98f,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = contentColorFor(containerColor),
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    borderWidth: Dp = 1.dp,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScale else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "card-press-scale",
    )
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier.scale(scale),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = 0.dp,
        content = content,
    )
}

/** Hero banner with wave corner accents, used across Learn, Review, League, Profile, Stories, and Achievements. */
@Composable
fun KalbukasHeroBanner(
    modifier: Modifier = Modifier,
    dark: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(12.dp),
    content: @Composable ColumnScope.(contentColor: Color) -> Unit,
) {
    val tokens = KalbukasTheme.colors
    val containerColor = if (dark) tokens.darkCardBg else tokens.unitBanner
    val contentColor = if (dark) tokens.darkCardFg else tokens.onUnitBanner
    val border = if (dark) BorderStroke(1.dp, tokens.darkCardBorder) else null
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .bannerWaveAccents(
                        color1 = contentColor.copy(alpha = 0.06f),
                        color2 = tokens.bannerAccent.copy(alpha = 0.14f),
                        color3 = tokens.cvPurple.copy(alpha = 0.12f),
                    ).padding(contentPadding),
            verticalArrangement = verticalArrangement,
        ) {
            content(contentColor)
        }
    }
}

/** Translucent track + amber/orange capsule progress bar used inside hero banners. */
@Composable
fun BannerProgressBar(
    progress: Float,
    contentColor: Color,
    modifier: Modifier = Modifier,
    barHeight: Dp = 8.dp,
) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = modifier.fillMaxWidth().height(barHeight).clip(CircleShape),
        color = KalbukasTheme.colors.bannerAccent,
        trackColor = contentColor.copy(alpha = 0.22f),
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

/** Translucent glass pill placed on top of hero banners. */
@Composable
fun GlassPill(
    contentColor: Color,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = contentColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.28f)),
        content = content,
    )
}

/** Primary full-pill button styled in solid ink (black on light, white on dark). */
@Composable
fun PrimaryPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = KalbukasButtonDefaults.inkPillColors(),
        modifier = modifier.heightIn(min = 50.dp),
        content = content,
    )
}

/** High-contrast full-pill CTA button placed inside hero banners. */
@Composable
fun BannerActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = KalbukasButtonDefaults.bannerActionColors(),
        modifier = modifier.heightIn(min = 50.dp),
        content = content,
    )
}

/** Accessible section heading label shared across scrollable screens. */
@Composable
fun SectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Text(
        text = title,
        style = style,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.semantics { heading() },
    )
}
