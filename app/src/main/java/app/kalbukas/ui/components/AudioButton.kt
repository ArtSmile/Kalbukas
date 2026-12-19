package app.kalbukas.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
    val transition = rememberInfiniteTransition(label = "audio-pulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(KalbukasMotion.LONG_MS), RepeatMode.Reverse),
        label = "audio-pulse-scale",
    )
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = {
                haptics.tap()
                onClick()
            },
            enabled = available,
            modifier = Modifier.size(size).scale(if (playing) pulse else 1f),
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                ),
        ) {
            Icon(painterResource(icon), contentDescription = contentDescription, Modifier.size(size * 0.5f))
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
