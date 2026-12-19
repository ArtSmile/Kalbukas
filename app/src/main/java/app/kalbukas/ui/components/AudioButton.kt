package app.kalbukas.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.R
import app.kalbukas.ui.theme.KalbukasMotion

/**
 * Round play button for Lithuanian audio. Pulses while [playing]; shows "no voice" under itself when neither a clip
 * nor a system voice exists (SPEC.md ADR-3, step 3 of the cascade).
 */
@Composable
fun AudioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    available: Boolean = true,
    size: Dp = 56.dp,
    icon: Int = R.drawable.ic_volume,
    containerColor: Color = MaterialTheme.colorScheme.secondary,
    contentColor: Color = MaterialTheme.colorScheme.onSecondary,
    contentDescription: String = stringResource(R.string.audio_play),
) {
    val haptics = rememberKalbukasHaptics()
    val pulse =
        if (playing) {
            val transition = rememberInfiniteTransition(label = "audio-pulse")
            val animated by transition.animateFloat(
                initialValue = 1f,
                targetValue = MAX_PULSE_SCALE,
                animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
                label = "audio-pulse-scale",
            )
            animated
        } else {
            1f
        }
    // Reserve headroom around the circle so scaling up never exceeds the container and clips into a square.
    val outerSize = size + (size * PULSE_HEADROOM_FRACTION).coerceAtLeast(MIN_PULSE_HEADROOM)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(outerSize),
        ) {
            FilledIconButton(
                onClick = {
                    haptics.tap()
                    onClick()
                },
                enabled = available,
                shape = CircleShape,
                modifier =
                    Modifier
                        .graphicsLayer {
                            scaleX = pulse
                            scaleY = pulse
                        }.size(size),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = containerColor,
                        contentColor = contentColor,
                    ),
            ) {
                Icon(painterResource(icon), contentDescription = contentDescription, Modifier.size(size * 0.5f))
            }
        }
        if (!available) {
            Text(
                stringResource(R.string.audio_no_voice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

private const val MAX_PULSE_SCALE = 1.08f
private const val PULSE_HEADROOM_FRACTION = 0.16f
private val MIN_PULSE_HEADROOM = 8.dp
