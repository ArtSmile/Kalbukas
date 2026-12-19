package app.kalbukas.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared Look & Feel helpers for Kalbukas's unified CV-inspired design system. */
object ModernUi {
    fun cardElevation(
        @Suppress("UNUSED_PARAMETER") default: Dp = 0.dp,
    ): Dp = 0.dp

    fun pillButtonShape(): Shape = CircleShape

    @Composable
    fun primaryPillColors(): ButtonColors =
        ButtonDefaults.buttonColors(
            containerColor = KalbukasTheme.colors.pillInkBg,
            contentColor = KalbukasTheme.colors.pillInkFg,
        )

    /** Subtle layered corner wave ribbons echoing ArtSmile/CV's `.pl-waves` / `.liquid-waves`. */
    fun Modifier.drawCvWaveAccents(
        color1: Color,
        color2: Color,
        color3: Color,
    ): Modifier =
        drawBehind {
            val w = size.width
            val h = size.height
            val wave1 =
                Path().apply {
                    moveTo(0f, h * 0.78f)
                    cubicTo(w * 0.25f, h * 0.56f, w * 0.58f, h * 0.92f, w, h * 0.64f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
            val wave2 =
                Path().apply {
                    moveTo(w * 0.15f, h)
                    cubicTo(w * 0.42f, h * 0.70f, w * 0.76f, h * 0.88f, w, h * 0.54f)
                    lineTo(w, h)
                    close()
                }
            val wave3 =
                Path().apply {
                    moveTo(w * 0.45f, h)
                    cubicTo(w * 0.68f, h * 0.76f, w * 0.86f, h * 0.84f, w, h * 0.66f)
                    lineTo(w, h)
                    close()
                }
            drawPath(wave1, color = color1)
            drawPath(wave2, color = color2)
            drawPath(wave3, color = color3)
        }
}
