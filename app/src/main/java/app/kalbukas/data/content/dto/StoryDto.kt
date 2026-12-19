package app.kalbukas.data.content.dto

import kotlinx.serialization.Serializable

@Serializable
data class StoryDto(
    val id: String,
    val version: Int,
    val level: String,
    val title: String,
    val titleRu: String,
    val requiresUnit: String? = null,
    val lines: List<StoryLineDto> = emptyList(),
    val questions: List<StoryQuestionDto> = emptyList(),
)

@Serializable
data class StoryLineDto(
    val id: String,
    val speaker: String,
    val lt: String,
    val ru: String,
    val tokens: List<TokenDto> = emptyList(),
)

@Serializable
data class TokenDto(
    val t: String,
    val pos: String,
    val lemma: String? = null,
    val ru: String? = null,
    val case: String? = null,
    val num: String? = null,
    val gender: String? = null,
    val tense: String? = null,
    val person: String? = null,
    val mood: String? = null,
    val vocabRef: String? = null,
    val glue: Boolean? = null,
)

@Serializable
data class StoryQuestionDto(
    val id: String,
    val ru: String,
    val options: List<String>,
    val correctIndex: Int,
)
