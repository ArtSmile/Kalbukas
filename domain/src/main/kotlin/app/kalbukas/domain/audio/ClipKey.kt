package app.kalbukas.domain.audio

import java.security.MessageDigest
import java.text.Normalizer

/**
 * Key of a pre-rendered Ingutė clip (SPEC.md ADR-3): the first 16 hex digits of SHA-1 over the NFC text with
 * trimmed and collapsed whitespace. `tools/audio/render.py` computes exactly the same key.
 */
object ClipKey {
    private const val KEY_LENGTH = 16
    private val SPACES = Regex("(?U)\\s+")

    fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).trim().replace(SPACES, " ")

    fun of(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(normalize(text).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(KEY_LENGTH)
    }

    /** Asset path of the clip, relative to `assets/audio/`. */
    fun path(key: String): String = "clips/${key.take(2)}/$key.ogg"
}
