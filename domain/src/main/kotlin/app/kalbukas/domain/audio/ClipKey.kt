package app.kalbukas.domain.audio

import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/**
 * Key of a pre-rendered Ingutė clip (SPEC.md ADR-3): the first 16 hex digits of SHA-1 over the NFC text with
 * trimmed and collapsed whitespace. `tools/audio/render.py` computes exactly the same key.
 *
 * Whitespace collapsing avoids `Regex("(?U)\\s+")` because Android's ICU4C regex engine does not support the
 * Java `(?U)` inline flag and throws `PatternSyntaxException` at runtime.
 */
object ClipKey {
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

    fun of(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(normalize(text).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.ROOT, "%02x", it) }.take(KEY_LENGTH)
    }

    /** Asset path of the clip, relative to `assets/audio/`. */
    fun path(key: String): String = "clips/${key.take(2)}/$key.ogg"
}
