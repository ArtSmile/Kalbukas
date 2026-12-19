package app.kalbukas.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.ui.theme.KalbukasTheme

/**
 * Geometric Baltic owl mascot Kalbukas drawn in pure Compose Canvas.
 * Dynamically renders equipped shop accessories (`acc.scarf_amber`, `acc.hat_straw`,
 * `acc.glasses_round`, `acc.crown_oak`) without any external assets.
 */
@Composable
fun KalbukasMascot(
    equippedIds: Set<String>,
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
    animated: Boolean = false,
    description: String? = null,
) {
    val breath =
        if (animated) {
            val transition = rememberInfiniteTransition(label = "mascot-breath")
            val v by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(2_200), RepeatMode.Reverse),
                label = "mascot-breath-v",
            )
            v
        } else {
            0f
        }
    val baltic = KalbukasTheme.colors
    val scheme = MaterialTheme.colorScheme
    val feather = baltic.mascotFeather
    val belly = baltic.mascotBelly
    val beak = baltic.mascotBeak
    val eyeInk = scheme.onBackground
    val straw = baltic.mascotStraw
    val amber = baltic.gintarai
    val leaf = baltic.success
    val rim = scheme.outline

    val semanticsModifier =
        if (description != null) modifier.semantics { contentDescription = description } else modifier
    val motionModifier =
        if (animated) {
            semanticsModifier.graphicsLayer {
                translationY = -breath * 3.5f
                val s = 1f + breath * 0.03f
                scaleX = s
                scaleY = s
            }
        } else {
            semanticsModifier
        }

    Canvas(modifier = motionModifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w * 0.5f

        // Ear tufts
        val leftEar =
            Path().apply {
                moveTo(w * 0.24f, h * 0.34f)
                lineTo(w * 0.20f, h * 0.14f)
                lineTo(w * 0.38f, h * 0.26f)
                close()
            }
        val rightEar =
            Path().apply {
                moveTo(w * 0.76f, h * 0.34f)
                lineTo(w * 0.80f, h * 0.14f)
                lineTo(w * 0.62f, h * 0.26f)
                close()
            }
        drawPath(leftEar, color = feather)
        drawPath(rightEar, color = feather)

        // Body
        drawOval(
            color = feather,
            topLeft = Offset(w * 0.16f, h * 0.22f),
            size = Size(w * 0.68f, h * 0.70f),
        )

        // Soft linen belly
        drawOval(
            color = belly,
            topLeft = Offset(w * 0.28f, h * 0.52f),
            size = Size(w * 0.44f, h * 0.36f),
        )

        // Eye mask discs
        val eyeY = h * 0.44f
        val eyeRadius = w * 0.125f
        drawCircle(color = belly, radius = eyeRadius, center = Offset(cx - w * 0.135f, eyeY))
        drawCircle(color = belly, radius = eyeRadius, center = Offset(cx + w * 0.135f, eyeY))

        // Pupils + highlights
        val pupilR = w * 0.052f
        drawCircle(color = eyeInk, radius = pupilR, center = Offset(cx - w * 0.135f, eyeY))
        drawCircle(color = eyeInk, radius = pupilR, center = Offset(cx + w * 0.135f, eyeY))
        drawCircle(color = Color.White, radius = pupilR * 0.38f, center = Offset(cx - w * 0.15f, eyeY - pupilR * 0.35f))
        drawCircle(color = Color.White, radius = pupilR * 0.38f, center = Offset(cx + w * 0.12f, eyeY - pupilR * 0.35f))

        // Amber beak
        val beakPath =
            Path().apply {
                moveTo(cx - w * 0.065f, h * 0.49f)
                lineTo(cx + w * 0.065f, h * 0.49f)
                lineTo(cx, h * 0.59f)
                close()
            }
        drawPath(beakPath, color = beak)

        // Optional accessory: Round glasses (FACE)
        if ("acc.glasses_round" in equippedIds) {
            val stroke = Stroke(width = w * 0.032f)
            val glassR = w * 0.135f
            drawCircle(color = amber, radius = glassR, center = Offset(cx - w * 0.135f, eyeY), style = stroke)
            drawCircle(color = amber, radius = glassR, center = Offset(cx + w * 0.135f, eyeY), style = stroke)
            drawLine(
                color = amber,
                start = Offset(cx - w * 0.005f, eyeY),
                end = Offset(cx + w * 0.005f, eyeY),
                strokeWidth = w * 0.032f,
            )
        }

        // Optional accessory: Amber scarf (NECK)
        if ("acc.scarf_amber" in equippedIds) {
            drawRoundRect(
                color = amber,
                topLeft = Offset(w * 0.21f, h * 0.59f),
                size = Size(w * 0.58f, h * 0.10f),
                cornerRadius = CornerRadius(w * 0.05f, w * 0.05f),
            )
            // Hanging tail of the scarf
            drawRoundRect(
                color = beak,
                topLeft = Offset(w * 0.56f, h * 0.65f),
                size = Size(w * 0.13f, h * 0.20f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )
        }

        // Optional accessory: Straw hat (HEAD)
        if ("acc.hat_straw" in equippedIds) {
            // Brim
            drawOval(
                color = straw,
                topLeft = Offset(w * 0.10f, h * 0.19f),
                size = Size(w * 0.80f, h * 0.13f),
            )
            // Crown
            drawRoundRect(
                color = straw,
                topLeft = Offset(w * 0.27f, h * 0.07f),
                size = Size(w * 0.46f, h * 0.18f),
                cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
            )
            // Amber hat band
            drawRect(
                color = amber,
                topLeft = Offset(w * 0.27f, h * 0.18f),
                size = Size(w * 0.46f, h * 0.04f),
            )
        }

        // Optional accessory: Oak wreath crown (HEAD)
        if ("acc.crown_oak" in equippedIds) {
            drawArc(
                color = leaf,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(w * 0.22f, h * 0.13f),
                size = Size(w * 0.56f, h * 0.24f),
                style = Stroke(width = w * 0.05f, cap = StrokeCap.Round),
            )
            listOf(0.28f, 0.39f, 0.50f, 0.61f, 0.72f).forEachIndexed { i, xFrac ->
                val yFrac =
                    if (i == 2) {
                        0.12f
                    } else if (i == 1 || i == 3) {
                        0.145f
                    } else {
                        0.18f
                    }
                drawCircle(color = amber, radius = w * 0.032f, center = Offset(w * xFrac, h * yFrac))
            }
        }

        // Tiny feet
        drawLine(
            color = beak,
            start = Offset(cx - w * 0.14f, h * 0.90f),
            end = Offset(cx - w * 0.10f, h * 0.95f),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = beak,
            start = Offset(cx + w * 0.14f, h * 0.90f),
            end = Offset(cx + w * 0.10f, h * 0.95f),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round,
        )
        // Subtle base shadow
        drawOval(
            color = rim.copy(alpha = 0.14f),
            topLeft = Offset(w * 0.24f, h * 0.93f),
            size = Size(w * 0.52f, h * 0.05f),
        )
    }
}

@Preview(name = "Mascot Light", showBackground = true)
@Composable
private fun MascotLightPreview() {
    KalbukasTheme(ThemeMode.LIGHT) {
        KalbukasMascot(setOf("acc.scarf_amber", "acc.glasses_round", "acc.crown_oak"), size = 96.dp)
    }
}

@Preview(name = "Mascot Dark", showBackground = true, backgroundColor = 0xFF1C2124)
@Composable
private fun MascotDarkPreview() {
    KalbukasTheme(ThemeMode.DARK) {
        KalbukasMascot(setOf("acc.scarf_amber", "acc.hat_straw"), size = 96.dp)
    }
}
