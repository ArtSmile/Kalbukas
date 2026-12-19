package app.kalbukas.ui.theme

import androidx.compose.animation.core.CubicBezierEasing

/** Shared animation timings so every screen moves the same way. */
object KalbukasMotion {
    const val SHORT_MS = 150
    const val MEDIUM_MS = 300
    const val LONG_MS = 500
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}
