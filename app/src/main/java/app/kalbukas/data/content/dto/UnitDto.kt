package app.kalbukas.data.content.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class UnitDto(
    val id: String,
    val version: Int,
    val order: Int,
    val level: String,
    val title: String,
    val titleRu: String,
    val icon: String,
    val standalone: Boolean = false,
    val cheatSheet: CheatSheetDto,
    val vocabulary: List<VocabDto> = emptyList(),
    val lessons: List<LessonDto> = emptyList(),
)

@Serializable
data class CheatSheetDto(
    val id: String,
    val pages: List<CheatSheetPageDto> = emptyList(),
)

/** Blocks stay as raw JSON objects until the cheat-sheet screen (Phase 2) renders them. */
@Serializable
data class CheatSheetPageDto(
    val title: String,
    val blocks: List<JsonObject> = emptyList(),
    val lessonIds: List<String> = emptyList(),
)

@Serializable
data class VocabDto(
    val id: String,
    val lt: String,
    val ru: String,
    val ltStress: String? = null,
    val pos: String? = null,
    val gender: String? = null,
    val forms: Map<String, String> = emptyMap(),
    val example: ExampleDto? = null,
)

@Serializable
data class ExampleDto(
    val lt: String,
    val ru: String,
    val highlight: List<String> = emptyList(),
)

@Serializable
data class LessonDto(
    val id: String,
    val order: Int,
    val title: String,
    val titleRu: String,
    val newVocab: List<String> = emptyList(),
    val exercises: List<ExerciseDto> = emptyList(),
)
