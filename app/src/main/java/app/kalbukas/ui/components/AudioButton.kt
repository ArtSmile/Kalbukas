package app.kalbukas.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasMotion
import app.kalbukas.ui.theme.KalbukasTheme
import kotlin.math.PI
import kotlin.math.sin

/**
 * Unified round play button for Lithuanian audio across stories, lessons, prep cards, cheat sheets, and reviews.
 * Idle buttons stay calm and neutral; active playback transitions smoothly into the primary accent with a soft
 * acoustic halo, expanding sonar ring, and animated three-bar waveform. Shows "no voice" below when unavailable.
 */
@Composable
fun AudioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    available: Boolean = true,
    size: Dp = 56.dp,
    @DrawableRes icon: Int = R.drawable.ic_volume,
    slow: Boolean = false,
    contentDescription: String = stringResource(R.string.audio_play),
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = rememberKalbukasHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val targetContainer =
        when {
            !available -> scheme.surfaceVariant.copy(alpha = 0.5f)
            playing -> scheme.primary
            else -> scheme.surfaceVariant
        }
    val targetBorder =
        when {
            !available -> scheme.outlineVariant.copy(alpha = 0.4f)
            playing -> scheme.primary
            else -> scheme.outlineVariant.copy(alpha = 0.85f)
        }
    val targetContent =
        when {
            !available -> scheme.onSurface.copy(alpha = 0.38f)
            playing -> scheme.onPrimary
            else -> scheme.onSurface
        }

    val colorSpec = tween<Color>(KalbukasMotion.SHORT_MS, easing = KalbukasMotion.EmphasizedDecel)
    val containerColor by animateColorAsState(targetContainer, colorSpec, label = "audio-container")
    val borderColor by animateColorAsState(targetBorder, colorSpec, label = "audio-border")
    val contentColor by animateColorAsState(targetContent, colorSpec, label = "audio-content")

    val pressScale by animateFloatAsState(
        targetValue = if (pressed && available) PRESSED_SCALE else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "audio-press",
    )
    val activeScale by animateFloatAsState(
        targetValue = if (playing && available) ACTIVE_SCALE else 1f,
        animationSpec = KalbukasMotion.snappySpring(),
        label = "audio-active-scale",
    )
    val scale = pressScale * activeScale

    val haloAlpha by animateFloatAsState(
        targetValue = if (playing && available) 1f else 0f,
        animationSpec = tween(KalbukasMotion.SHORT_MS),
        label = "audio-halo-alpha",
    )

    val outerSize = size + (size * HALO_HEADROOM_FRACTION).coerceIn(MIN_HALO_HEADROOM, MAX_HALO_HEADROOM)
    val glyphSize = size * GLYPH_FRACTION

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(outerSize),
        ) {
            if ((playing && available) || haloAlpha > 0.01f) {
                AudioHalo(
                    playing = playing && available,
                    haloAlpha = haloAlpha,
                    color = scheme.primary,
                    buttonSize = size,
                    slow = slow,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Surface(
                onClick = {
                    haptics.tap()
                    onClick()
                },
                enabled = available,
                interactionSource = interactionSource,
                shape = CircleShape,
                color = containerColor,
                contentColor = contentColor,
                border = BorderStroke(1.dp, borderColor),
                modifier =
                    Modifier
                        .semantics { this.contentDescription = contentDescription }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }.size(size),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = playing && available,
                        transitionSpec = {
                            val enter =
                                fadeIn(tween(150)) +
                                    scaleIn(
                                        tween(170, easing = KalbukasMotion.EmphasizedDecel),
                                        initialScale = 0.78f,
                                    )
                            val exit = fadeOut(tween(110)) + scaleOut(tween(130), targetScale = 0.78f)
                            enter togetherWith exit
                        },
                        label = "audio-glyph",
                    ) { isPlaying ->
                        if (isPlaying) {
                            AudioWaveformGlyph(
                                color = contentColor,
                                slow = slow,
                                modifier = Modifier.size(glyphSize),
                            )
                        } else {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(glyphSize),
                            )
                        }
                    }
                }
            }
        }
        if (!available) {
            Text(
                stringResource(R.string.audio_no_voice),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.outline,
            )
        }
    }
}

@Composable
private fun AudioHalo(
    playing: Boolean,
    haloAlpha: Float,
    color: Color,
    buttonSize: Dp,
    slow: Boolean,
    modifier: Modifier = Modifier,
) {
    val rippleProgress: Float
    val breath: Float
    if (playing) {
        val transition = rememberInfiniteTransition(label = "audio-halo")
        val animatedRipple by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(if (slow) SONAR_SLOW_MS else SONAR_NORMAL_MS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            label = "audio-sonar",
        )
        val animatedBreath by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec =
                infiniteRepeatable(
                    animation = tween(if (slow) BREATH_SLOW_MS else BREATH_NORMAL_MS, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            label = "audio-breath",
        )
        rippleProgress = animatedRipple
        breath = animatedBreath
    } else {
        rippleProgress = 0f
        breath = 0.5f
    }

    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val buttonRadius = (buttonSize.toPx() / 2f) * ACTIVE_SCALE
        val maxRippleRadius = (size.minDimension / 2f) - 1.dp.toPx()
        val span = (maxRippleRadius - buttonRadius).coerceAtLeast(0f)

        val auraRadius = buttonRadius + span * (0.42f + 0.12f * breath)
        drawCircle(
            color = color.copy(alpha = 0.14f * haloAlpha),
            radius = auraRadius,
            center = center,
        )

        if (playing) {
            val ringRadius = buttonRadius + span * rippleProgress
            val ringAlpha = 0.42f * (1f - rippleProgress) * haloAlpha
            if (ringAlpha > 0.005f) {
                drawCircle(
                    color = color.copy(alpha = ringAlpha),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 1.75.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun AudioWaveformGlyph(
    color: Color,
    slow: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "audio-wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec =
            infiniteRepeatable(
                animation = tween(if (slow) WAVE_SLOW_MS else WAVE_NORMAL_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
        label = "audio-wave-phase",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val strokeWidth = w * 0.16f
        val halfCap = strokeWidth / 2f
        val centerY = h / 2f

        val positions = floatArrayOf(0.20f, 0.50f, 0.80f)
        val offsets = floatArrayOf(0f, 2.1f, 4.0f)
        val minHeights = floatArrayOf(0.26f, 0.30f, 0.26f)
        val maxHeights = floatArrayOf(0.78f, 0.92f, 0.78f)

        for (i in 0..2) {
            val wave = (sin((phase + offsets[i]).toDouble()).toFloat() + 1f) * 0.5f
            val frac = minHeights[i] + (maxHeights[i] - minHeights[i]) * wave
            val halfLen = (h * frac * 0.5f - halfCap).coerceAtLeast(0.5f)
            val x = w * positions[i]
            drawLine(
                color = color,
                start = Offset(x, centerY - halfLen),
                end = Offset(x, centerY + halfLen),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AudioButtonLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        AudioButtonPreviewRow()
    }
}

@Preview(showBackground = true)
@Composable
private fun AudioButtonDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        AudioButtonPreviewRow()
    }
}

@Composable
private fun AudioButtonPreviewRow() {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AudioButton(onClick = {}, playing = false, size = 36.dp)
            AudioButton(onClick = {}, playing = true, size = 36.dp)
            AudioButton(onClick = {}, playing = false, size = 56.dp)
            AudioButton(onClick = {}, playing = true, size = 56.dp)
            AudioButton(
                onClick = {},
                playing = true,
                size = 48.dp,
                icon = R.drawable.ic_volume_slow,
                slow = true,
            )
        }
    }
}

private const val PRESSED_SCALE = 0.90f
private const val ACTIVE_SCALE = 1.03f
private const val GLYPH_FRACTION = 0.48f
private const val HALO_HEADROOM_FRACTION = 0.28f
private val MIN_HALO_HEADROOM = 10.dp
private val MAX_HALO_HEADROOM = 18.dp
private const val SONAR_NORMAL_MS = 1_150
private const val SONAR_SLOW_MS = 1_550
private const val BREATH_NORMAL_MS = 680
private const val BREATH_SLOW_MS = 920
private const val WAVE_NORMAL_MS = 780
private const val WAVE_SLOW_MS = 1_180
