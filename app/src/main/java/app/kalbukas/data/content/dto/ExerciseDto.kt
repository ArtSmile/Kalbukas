package app.kalbukas.data.content.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Exercise payloads (SPEC.md §3.4). The JSON discriminator is the `type` field. */
@Serializable
sealed interface ExerciseDto {
    val id: String
    val vocabRefs: List<String>
    val grammarTag: String?

    @Serializable
    @SerialName("word_bank")
    data class WordBank(
        override val id: String,
        val direction: String,
        val prompt: String,
        val answer: List<String>,
        val acceptedAlternatives: List<List<String>> = emptyList(),
        val distractors: List<String> = emptyList(),
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("translate")
    data class Translate(
        override val id: String,
        val direction: String,
        val prompt: String,
        val accepted: List<String>,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("cloze")
    data class Cloze(
        override val id: String,
        val lt: String,
        val ru: String,
        val accepted: List<String>,
        val hint: String? = null,
        val options: List<String>? = null,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("listen")
    data class Listen(
        override val id: String,
        val mode: String,
        val lt: String,
        val ru: String,
        val accepted: List<String>,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("match_pairs")
    data class MatchPairs(
        override val id: String,
        val kind: String,
        val pairs: List<List<String>>,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("dialogue_choice")
    data class DialogueChoice(
        override val id: String,
        val situation: String,
        val context: List<DialogueLineDto> = emptyList(),
        val options: List<DialogueOptionDto>,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto

    @Serializable
    @SerialName("shadowing")
    data class Shadowing(
        override val id: String,
        val lt: String,
        val ru: String,
        val ltStress: String? = null,
        override val vocabRefs: List<String> = emptyList(),
        override val grammarTag: String? = null,
    ) : ExerciseDto
}

@Serializable
data class DialogueLineDto(
    val speaker: String? = null,
    val lt: String,
    val ru: String,
)

@Serializable
data class DialogueOptionDto(
    val lt: String,
    val ru: String,
    val correct: Boolean = false,
    val why: String? = null,
)
