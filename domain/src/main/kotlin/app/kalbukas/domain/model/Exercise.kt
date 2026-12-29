package app.kalbukas.domain.model

/** Which way a translation exercise goes. */
enum class Direction { LT_RU, RU_LT }

enum class ListenMode { ASSEMBLE, TYPE }

enum class MatchKind { LT_RU }

/** One lesson exercise (SPEC.md §3.4). The data layer maps the JSON payloads onto these types. */
sealed interface Exercise {
    val id: String
    val vocabRefs: List<String>
    val grammarTag: String?
}

data class WordBankExercise(
    override val id: String,
    val direction: Direction,
    val prompt: String,
    val answer: List<String>,
    val alternatives: List<List<String>> = emptyList(),
    val distractors: List<String> = emptyList(),
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

data class TranslateExercise(
    override val id: String,
    val direction: Direction,
    val prompt: String,
    val accepted: List<String>,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

/** `lt` contains exactly one `___` gap. With [options] the gap is a choice, otherwise it is typed. */
data class ClozeExercise(
    override val id: String,
    val lt: String,
    val ru: String,
    val accepted: List<String>,
    val hint: String? = null,
    val options: List<String>? = null,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise {
    val before: String get() = lt.substringBefore(GAP)
    val after: String get() = lt.substringAfter(GAP, "")

    /** The full sentence with the first accepted answer in the gap (what the audio says). */
    val solved: String get() = lt.replaceFirst(GAP, accepted.first())

    /** True when `___` attaches directly to a word stem (e.g. `arbat___`), so the learner completes a case ending. */
    val isEndingGap: Boolean
        get() = before.isNotEmpty() && before.last().isLetter()

    /** The word stem immediately before `___` when [isEndingGap] is true (e.g. `"arbat"`). */
    val stem: String
        get() = if (isEndingGap) before.takeLastWhile { it.isLetter() } else ""

    /** Accepted answers for grading: for ending gaps accept both the bare ending (`"ą"`) and full word (`"arbatą"`). */
    val acceptedForCheck: List<String>
        get() = if (isEndingGap) (accepted + accepted.map { stem + it }).distinct() else accepted

    /** Formats an expected answer for feedback: `"-ą (arbatą)"` for ending gaps, or [rawExpected] otherwise. */
    fun formatExpected(rawExpected: String): String {
        if (!isEndingGap) return rawExpected
        val ending =
            if (rawExpected.startsWith(stem, ignoreCase = true) && rawExpected.length > stem.length) {
                rawExpected.substring(stem.length)
            } else {
                rawExpected.trimStart('-')
            }
        return "-$ending ($stem$ending)"
    }

    companion object {
        const val GAP = "___"
    }
}

data class ListenExercise(
    override val id: String,
    val mode: ListenMode,
    val lt: String,
    val ru: String,
    val accepted: List<String>,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

data class MatchPairsExercise(
    override val id: String,
    val kind: MatchKind,
    val pairs: List<Pair<String, String>>,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

enum class Situation { CAFE, SHOP, TRANSPORT, DOCTOR, MEETING, CITY, HOME }

data class DialogueLine(
    val speaker: String?,
    val lt: String,
    val ru: String,
)

data class DialogueOption(
    val lt: String,
    val ru: String,
    val correct: Boolean,
    val why: String? = null,
)

data class DialogueChoiceExercise(
    override val id: String,
    val situation: Situation,
    val context: List<DialogueLine>,
    val options: List<DialogueOption>,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

data class ShadowingExercise(
    override val id: String,
    val lt: String,
    val ru: String,
    val ltStress: String? = null,
    override val vocabRefs: List<String> = emptyList(),
    override val grammarTag: String? = null,
) : Exercise

/** One vocabulary item introduced before a lesson's exercises. */
data class LessonVocab(
    val id: String,
    val lt: String,
    val ltStress: String? = null,
    val ru: String,
    val pos: String? = null,
    val gender: String? = null,
    val forms: Map<String, String> = emptyMap(),
    val exampleLt: String? = null,
    val exampleRu: String? = null,
    val exampleHighlight: List<String> = emptyList(),
)

/** Everything the lesson screen needs to run one lesson. */
data class LessonContent(
    val id: String,
    val unitId: String,
    val title: String,
    val titleRu: String,
    val exercises: List<Exercise>,
    /** Plain Lithuanian form → form with stress marks, for the "show stress" setting. */
    val stressMarks: Map<String, String> = emptyMap(),
    val order: Int = 1,
    val newVocab: List<LessonVocab> = emptyList(),
    val cheatSheet: CheatSheet? = null,
    val standalone: Boolean = false,
)
