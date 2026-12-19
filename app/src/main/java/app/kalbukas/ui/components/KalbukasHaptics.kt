package app.kalbukas.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Semantic haptic feedback wrapper over [LocalHapticFeedback] (project-rules.md §3, SPEC.md §6.2).
 */
@Immutable
class KalbukasHaptics(
    private val feedback: HapticFeedback,
) {
    /** Soft tactile tick for tiles, options, diacritic keys, and navigation buttons. */
    fun tap() {
        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Crisp confirmation for a correct answer, matched pair, or completed lesson. */
    fun confirm() {
        feedback.performHapticFeedback(HapticFeedbackType.Confirm)
    }

    /** Subtle negative pulse for a wrong answer, mismatched pair, or locked lesson tap. */
    fun reject() {
        feedback.performHapticFeedback(HapticFeedbackType.Reject)
    }

    /** Distinct tactile cue for uppercase diacritic long-press or combo milestone. */
    fun longPress() {
        feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberKalbukasHaptics(): KalbukasHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { KalbukasHaptics(feedback) }
}
