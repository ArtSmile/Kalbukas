package app.kalbukas.domain.audio

import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/**
 * Key of a pre-rendered Lithuanian clip (SPEC.md ADR-3): the first 16 hex digits of SHA-1 over the NFC text with
 * trimmed and collapsed whitespace. Non-default voices prefix `"$voice|"` before hashing so dialogue roles never
 * collide with the default Ingutė voice. `tools/audio/render.py` computes the exact same key.
 *
 * Whitespace collapsing avoids `Regex("(?U)\\s+")` because Android's ICU4C regex engine does not support the
 * Java `(?U)` inline flag and throws `PatternSyntaxException` at runtime.
 */
object ClipKey {
    const val DEFAULT_VOICE = "ingute"
    private const val KEY_LENGTH = 16
    private const val NEL = '\u0085'

    fun normalize(text: String): String {
        val nfc = Normalizer.normalize(text, Normalizer.Form.NFC)
        return buildString(nfc.length) {
            var inSpace = true
            for (ch in nfc) {
                if (ch.isWhitespace() || ch == NEL) {
                    if (!inSpace) {
                        append(' ')
                        inSpace = true
                    }
                } else {
                    append(ch)
                    inSpace = false
                }
            }
            if (isNotEmpty() && last() == ' ') deleteCharAt(lastIndex)
        }
    }

    fun of(
        text: String,
        voice: String = DEFAULT_VOICE,
    ): String {
        val normalized = normalize(text)
        val payload = if (voice == DEFAULT_VOICE || voice.isBlank()) normalized else "$voice|$normalized"
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.ROOT, "%02x", it) }.take(KEY_LENGTH)
    }

    /** Asset path of the clip, relative to `assets/audio/`. */
    fun path(key: String): String = "clips/${key.take(2)}/$key.ogg"
}

/**
 * Deterministic voice cast for story dialogues so every speaker sounds distinct from adjacent lines.
 * Kept in sync with `SPEAKER_VOICES` in `tools/audio/render.py`.
 */
object StoryVoices {
    const val DEFAULT = ClipKey.DEFAULT_VOICE
    const val REGINUTE = "reginute"
    const val NARRATOR = "narrator"
    const val MALE_YOUNG = "male_young"

    fun voiceForSpeaker(speaker: String?): String =
        when (speaker?.trim()) {
            "Pasakotojas" -> NARRATOR
            "Padavėja", "Pardavėja", "Praeivė", "Mama", "Vadovė", "Gydytoja", "Mokytoja" -> REGINUTE
            "Turistas", "Brolis", "Tomas" -> MALE_YOUNG
            else -> DEFAULT
        }
}
