package app.kalbukas.domain.model

enum class CefrLevel { A1, A2, B1 }

/** A module of the learning path (SPEC.md §3.3). */
data class LearningUnit(
    val id: String,
    val order: Int,
    val level: CefrLevel,
    val title: String,
    val titleRu: String,
    val icon: String,
    val standalone: Boolean = false,
)

data class LessonSummary(
    val id: String,
    val unitId: String,
    val order: Int,
    val title: String,
    val titleRu: String,
    val exerciseCount: Int,
)

data class StorySummary(
    val id: String,
    val order: Int,
    val level: CefrLevel,
    val title: String,
    val titleRu: String,
    val requiresUnit: String?,
    val lineCount: Int,
)
