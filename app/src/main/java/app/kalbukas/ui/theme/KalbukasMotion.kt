package app.kalbukas.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Shared animation timings and springs so every screen moves in the same calm Baltic rhythm. */
object KalbukasMotion {
    const val FAST_MS = 120
    const val SHORT_MS = 180
    const val MEDIUM_MS = 320
    const val LONG_MS = 520
    const val STAGGER_MS = 70
    const val COUNT_UP_MS = 850
    const val CONFETTI_MS = 2_600
    const val PULSE_MS = 1_600

    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccel = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    fun <T> snappySpring(): SpringSpec<T> =
        spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)

    fun <T> gentleSpring(): SpringSpec<T> =
        spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
}
