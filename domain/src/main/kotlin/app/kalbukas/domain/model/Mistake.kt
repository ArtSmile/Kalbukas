package app.kalbukas.domain.model

import java.time.Instant

/** A wrong answer kept for the "Fix mistakes" mode (SPEC.md §4, table `mistake`). */
data class Mistake(
    val id: Long,
    val exerciseId: String?,
    val grammarTag: String?,
    val vocabRefs: List<String>,
    val userAnswer: String,
    val expected: String,
    val createdAt: Instant,
)

data class NewMistake(
    val exerciseId: String,
    val grammarTag: String?,
    val vocabRefs: List<String>,
    val userAnswer: String,
    val expected: String,
)
