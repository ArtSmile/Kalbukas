package app.kalbukas.platform.audio

import kotlinx.coroutines.flow.StateFlow

/** Where the voice for a phrase comes from (SPEC.md ADR-3 cascade). */
enum class VoiceSource { INGUTE_CLIP, SYSTEM_TTS, NONE }

/** State of the Android system TTS for Lithuanian, the second step of the cascade. */
enum class SystemTtsStatus { UNKNOWN, READY, LANGUAGE_MISSING, NO_ENGINE }

/**
 * Speaks Lithuanian text: a bundled Ingutė clip → the system TTS (lt-LT) → nothing (the screen shows the text and a
 * "no voice" hint). An on-device Piper source can be added behind this interface later without UI changes.
 */
interface SpeechOutput {
    /** The text being spoken right now, if any. */
    val speaking: StateFlow<String?>

    val systemTtsStatus: StateFlow<SystemTtsStatus>

    /** Number of bundled Ingutė clips. */
    val bundledClipCount: Int

    fun sourceFor(text: String): VoiceSource

    /** @param speed playback rate, 0.5–1.5; pitch is kept. */
    fun speak(
        text: String,
        speed: Float = 1f,
    )

    fun stop()

    /** Starts the system TTS so [systemTtsStatus] becomes known (the settings screen shows it). */
    fun probeSystemTts()
}
