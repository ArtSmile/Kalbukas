package app.kalbukas.domain.model

/** A graded story with word-level annotations (SPEC.md §3.5). */
data class Story(
    val id: String,
    val level: CefrLevel,
    val title: String,
    val titleRu: String,
    val lines: List<StoryLine>,
    val questions: List<StoryQuestion>,
)

data class StoryLine(
    val id: String,
    val speaker: String,
    val lt: String,
    val ru: String,
    val tokens: List<StoryToken>,
)

/** One token of a line. [spaceBefore] reproduces the original spacing, so joined tokens give the line text. */
data class StoryToken(
    val text: String,
    val pos: String,
    val lemma: String?,
    val ru: String?,
    val case: GrammaticalCase?,
    val number: String?,
    val gender: String?,
    val tense: String?,
    val person: String?,
    val mood: String?,
    val vocabRef: String?,
    val spaceBefore: Boolean,
) {
    val isWord: Boolean get() = pos != PUNCT

    /** Deck id this word gets when added to the review deck. */
    val cardId: String? get() = vocabRef ?: lemma?.let { USER_CARD_PREFIX + it }

    companion object {
        const val PUNCT = "PUNCT"
        const val USER_CARD_PREFIX = "user."
    }
}

data class StoryQuestion(
    val id: String,
    val ru: String,
    val options: List<String>,
    val correctIndex: Int,
)

data class StoryProgress(
    val storyId: String,
    val completions: Int,
    val bestCorrect: Int,
)

/** A case drill: a sentence with a gap for one form of [lemma] (SPEC.md §3.6). */
data class CaseDrill(
    val id: String,
    val case: GrammaticalCase,
    val lemma: String,
    val lt: String,
    val ru: String,
    val accepted: List<String>,
    val options: List<String>,
    val level: CefrLevel,
    val noteRu: String?,
)

/** A drill runs in the lesson engine as a cloze with choices; its grammar tag is the case code. */
fun CaseDrill.toExercise(): ClozeExercise {
    val endingGap = lt.substringBefore(ClozeExercise.GAP).lastOrNull()?.isLetter() == true
    val hint =
        if (endingGap) {
            listOfNotNull(lemma.takeIf { it.isNotBlank() }, noteRu?.takeIf { it.isNotBlank() })
                .joinToString(" · ")
                .ifEmpty { null }
        } else {
            noteRu
        }
    return ClozeExercise(
        id = id,
        lt = lt,
        ru = ru,
        accepted = accepted,
        hint = hint,
        options = options.ifEmpty { null },
        grammarTag = case.code,
    )
}

/** Drill ids start with `cd.` (SPEC.md §3.6); "Fix mistakes" uses this to find them. */
fun isDrillId(id: String): Boolean = id.startsWith("cd.")
