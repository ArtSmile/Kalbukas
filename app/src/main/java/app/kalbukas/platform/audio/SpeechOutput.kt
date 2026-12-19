package app.kalbukas.platform.audio

import app.kalbukas.domain.audio.ClipKey
import kotlinx.coroutines.flow.StateFlow

/** Where the voice for a phrase comes from (SPEC.md ADR-3 cascade). */
enum class VoiceSource { INGUTE_CLIP, SYSTEM_TTS, NONE }

/** State of the Android system TTS for Lithuanian, the second step of the cascade. */
enum class SystemTtsStatus { UNKNOWN, READY, LANGUAGE_MISSING, NO_ENGINE }

/**
 * Speaks Lithuanian text: a bundled pre-rendered clip (Ingutė by default, or a story role voice) → the system TTS
 * (lt-LT) → nothing (the screen shows the text and a "no voice" hint).
 */
interface SpeechOutput {
    /** The text being spoken right now, if any. */
    val speaking: StateFlow<String?>

    val systemTtsStatus: StateFlow<SystemTtsStatus>

    /** Number of bundled clips. */
    val bundledClipCount: Int

    fun sourceFor(
        text: String,
        voice: String = ClipKey.DEFAULT_VOICE,
    ): VoiceSource

    /** @param speed playback rate, 0.5–1.5; pitch is kept. */
    fun speak(
        text: String,
        speed: Float = 1f,
        voice: String = ClipKey.DEFAULT_VOICE,
    )

    fun stop()

    /** Starts the system TTS so [systemTtsStatus] becomes known (the settings screen shows it). */
    fun probeSystemTts()
}
