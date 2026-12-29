package app.kalbukas.domain.engine.path

import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.domain.model.PathUnit

/**
 * Builds the vertical learning path. Regular lessons are sequential across units:
 * completed lessons stay open, the first uncompleted one is available, and the rest are locked
 * (or temporarily jump-selectable when [unlockAllPending] is true). Standalone units stay open independently.
 */
object LearningPathBuilder {
    fun build(
        units: List<LearningUnit>,
        lessons: List<LessonSummary>,
        progress: Map<String, LessonProgress>,
        unlockAllPending: Boolean = false,
    ): List<PathUnit> {
        val lessonsByUnit = lessons.groupBy { it.unitId }
        var frontierReached = false
        return units.sortedBy { it.order }.map { unit ->
            val pathLessons =
                lessonsByUnit[unit.id].orEmpty().sortedBy { it.order }.map { lesson ->
                    val done = progress[lesson.id]?.takeIf { it.completions > 0 }
                    if (unit.standalone) {
                        val status = if (done != null) LessonStatus.COMPLETED else LessonStatus.AVAILABLE
                        PathLesson(lesson, status, done?.bestAccuracy, isFutureJump = false)
                    } else {
                        val (status, isFutureJump) =
                            when {
                                done != null -> {
                                    LessonStatus.COMPLETED to false
                                }

                                !frontierReached -> {
                                    frontierReached = true
                                    LessonStatus.AVAILABLE to false
                                }

                                unlockAllPending -> {
                                    LessonStatus.AVAILABLE to true
                                }

                                else -> {
                                    LessonStatus.LOCKED to false
                                }
                            }
                        PathLesson(lesson, status, done?.bestAccuracy, isFutureJump = isFutureJump)
                    }
                }
            PathUnit(unit, pathLessons)
        }
    }
}
