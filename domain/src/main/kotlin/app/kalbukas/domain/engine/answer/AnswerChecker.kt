package app.kalbukas.domain.engine.answer

import app.kalbukas.domain.model.AnswerStrictness

enum class VerdictKind {
    /** Matches an accepted answer. */
    CORRECT,

    /** Right except for Lithuanian diacritics; accepted in the soft mode only. */
    CORRECT_DIACRITICS,

    /** One-letter typo outside the ending zone of a long word. */
    CORRECT_TYPO,
    WRONG,
}

/**
 * Result of checking one answer.
 *
 * @property expected the accepted answer closest to the input, as written in the content (for display).
 * @property diacriticsOnly the answer differs from [expected] only in diacritics. With [VerdictKind.WRONG]
 *   this means the strict mode rejected it, so the screen can say why.
 */
data class AnswerVerdict(
    val kind: VerdictKind,
    val expected: String,
    val diacriticsOnly: Boolean = false,
) {
    val accepted: Boolean get() = kind != VerdictKind.WRONG
}

/** Flexible answer checking (SPEC.md §5.2). Stateless and pure. */
object AnswerChecker {
    private const val MIN_TYPO_WORD = 6
    private const val ENDING_ZONE = 3

    /**
     * Checks a typed answer.
     *
     * @param allowTypo tolerate one typo outside the ending zone. Only `translate` and `listen` use it; cloze and
     *   case drills train exactly those endings, so they never do.
     */
    fun check(
        input: String,
        accepted: List<String>,
        strictness: AnswerStrictness,
        allowTypo: Boolean,
    ): AnswerVerdict {
        require(accepted.isNotEmpty()) { "accepted answers must not be empty" }
        val typed = LtNormalizer.normalize(input)
        val candidates = accepted.map { it to LtNormalizer.normalize(it) }

        candidates.firstOrNull { it.second == typed }?.let { return AnswerVerdict(VerdictKind.CORRECT, it.first) }

        val typedFolded = LtNormalizer.foldDiacritics(typed)
        candidates.firstOrNull { LtNormalizer.foldDiacritics(it.second) == typedFolded }?.let {
            val kind = if (strictness == AnswerStrictness.SOFT) VerdictKind.CORRECT_DIACRITICS else VerdictKind.WRONG
            return AnswerVerdict(kind, it.first, diacriticsOnly = true)
        }

        if (allowTypo) {
            candidates.firstOrNull { isTolerableTypo(typed, it.second) }?.let {
                return AnswerVerdict(VerdictKind.CORRECT_TYPO, it.first)
            }
            if (strictness == AnswerStrictness.SOFT) {
                candidates
                    .firstOrNull { isTolerableTypo(typedFolded, LtNormalizer.foldDiacritics(it.second)) }
                    ?.let { return AnswerVerdict(VerdictKind.CORRECT_TYPO, it.first) }
            }
        }

        val closest = candidates.minBy { levenshtein(typed, it.second) }
        return AnswerVerdict(VerdictKind.WRONG, closest.first)
    }

    /** Word-bank answers: the order of tiles matters, spelling cannot be wrong. */
    fun checkTiles(
        tiles: List<String>,
        answers: List<List<String>>,
    ): AnswerVerdict {
        require(answers.isNotEmpty()) { "answers must not be empty" }
        val typed = LtNormalizer.normalize(tiles.joinToString(" "))
        val joined = answers.map { it.joinToString(" ") }
        joined.firstOrNull { LtNormalizer.normalize(it) == typed }?.let {
            return AnswerVerdict(VerdictKind.CORRECT, it)
        }
        return AnswerVerdict(VerdictKind.WRONG, joined.first())
    }

    /**
     * Exactly one word differs, by one edit, the word has at least 6 letters and the edit is not in its last
     * three letters (the ending zone, SPEC.md §5.2).
     */
    internal fun isTolerableTypo(
        typed: String,
        expected: String,
    ): Boolean {
        val a = LtNormalizer.tokens(typed)
        val b = LtNormalizer.tokens(expected)
        if (a.size != b.size) return false
        val diffs = a.indices.filter { a[it] != b[it] }
        if (diffs.size != 1) return false
        val word = b[diffs.single()]
        val input = a[diffs.single()]
        if (word.length < MIN_TYPO_WORD || levenshtein(input, word) != 1) return false
        // For a single edit the common prefix ends where the edit is (or, for an ambiguous insertion or
        // deletion, at its latest possible place), so this is conservative about the ending zone.
        return input.commonPrefixWith(word).length < word.length - ENDING_ZONE
    }

    internal fun levenshtein(
        a: String,
        b: String,
    ): Int {
        if (a == b) return 0
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in 1..a.length) {
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }
}
