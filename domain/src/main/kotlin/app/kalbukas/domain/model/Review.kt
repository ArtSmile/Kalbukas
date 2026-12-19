package app.kalbukas.domain.model

import app.kalbukas.domain.engine.fsrs.FsrsCard

/**
 * A card of the personal deck with what the review screen shows (SPEC.md §5.1). Vocabulary cards have
 * [vocabId]; cards added from a story word that is not in the vocabulary have a `user.` id and no [vocabId].
 */
data class ReviewCard(
    val fsrs: FsrsCard,
    val vocabId: String?,
    /** The word or phrase being learned (dictionary form). */
    val word: String,
    /** [word] with stress marks, when the content has them. */
    val wordStressed: String?,
    val translation: String,
    val contextLt: String,
    val contextRu: String,
    /** Parts of [contextLt] to highlight. */
    val highlight: List<String>,
) {
    /** What to play for the word: the vocabulary form, or for story words the form met in the story (it has a clip). */
    val wordAudio: String get() = if (vocabId != null) word else highlight.firstOrNull() ?: word
}

/** A card to add to the deck; existing cards are never replaced. */
data class NewCard(
    val id: String,
    val vocabId: String?,
    val userLemma: String?,
    val userRu: String?,
    val contextLt: String,
    val contextRu: String,
    val highlight: List<String>,
)

data class DeckStats(
    /** Learning, relearning and review cards that are due now. */
    val due: Int,
    /** New cards that can still be started today (daily limit applied). */
    val newAvailable: Int,
    val total: Int,
) {
    val sessionSize: Int get() = due + newAvailable
}

enum class XpSource { LESSON, MISTAKES, REVIEW, STORY, DRILL, DUEL, QUEST, ACHIEVEMENT }
