package app.kalbukas.domain.model

enum class LessonStatus { LOCKED, AVAILABLE, COMPLETED }

/** What the user has achieved in one lesson so far. */
data class LessonProgress(
    val lessonId: String,
    val completions: Int,
    val bestAccuracy: Float,
)

data class PathLesson(
    val lesson: LessonSummary,
    val status: LessonStatus,
    val bestAccuracy: Float?,
    val isFutureJump: Boolean = false,
)

data class PathUnit(
    val unit: LearningUnit,
    val lessons: List<PathLesson>,
) {
    val completedCount: Int get() = lessons.count { it.status == LessonStatus.COMPLETED }
}
