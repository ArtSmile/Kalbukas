package app.kalbukas.domain.engine.answer

import java.text.Normalizer
import java.util.Locale

/**
 * Text normalization for answer checking (SPEC.md §5.2).
 *
 * Uses character predicates instead of `Regex("(?U)\\s+")` because Android's ICU4C regex engine rejects the Java
 * `(?U)` inline flag with `PatternSyntaxException`.
 */
object LtNormalizer {
    private val LITHUANIAN = Locale.forLanguageTag("lt")

    /** Stress marks only: grave, acute, tilde. Ogonek, caron, dot above and macron stay — they are letters. */
    private val STRESS_MARKS = setOf('\u0300', '\u0301', '\u0303')
    private val PUNCTUATION = ".,!?;:\"'«»„“”‘’…—–-()".toSet()

    private val DIACRITIC_FOLD =
        mapOf(
            'ą' to 'a',
            'č' to 'c',
            'ę' to 'e',
            'ė' to 'e',
            'į' to 'i',
            'š' to 's',
            'ų' to 'u',
            'ū' to 'u',
            'ž' to 'z',
        )

    /**
     * NFC → lowercase (lt) → drop stress marks → punctuation becomes spaces → collapse spaces.
     * Russian «ё» is folded to «е», which is how most people type it.
     */
    fun normalize(text: String): String {
        val lower = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase(LITHUANIAN)
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD).filterNot { it in STRESS_MARKS }
        val composed = Normalizer.normalize(decomposed, Normalizer.Form.NFC).replace('ё', 'е')
        return buildString(composed.length) {
            var inSpace = true
            for (ch in composed) {
                if (ch in PUNCTUATION || ch.isWhitespace()) {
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

    /** Lithuanian letters without their diacritics: `ačiū` → `aciu`. Expects [normalize]d text. */
    fun foldDiacritics(normalized: String): String =
        buildString(normalized.length) {
            normalized.forEach { append(DIACRITIC_FOLD[it] ?: it) }
        }

    fun tokens(normalized: String): List<String> = if (normalized.isEmpty()) emptyList() else normalized.split(' ')
}
