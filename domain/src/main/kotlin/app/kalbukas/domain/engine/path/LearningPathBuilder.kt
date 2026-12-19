package app.kalbukas.domain.engine.path

import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.PathLesson
import app.kalbukas.domain.model.PathUnit

/**
 * Builds the vertical learning path. Lessons are strictly sequential across units:
 * every completed lesson stays open, the first uncompleted one is available, the rest are locked.
 */
object LearningPathBuilder {
    fun build(
        units: List<LearningUnit>,
        lessons: List<LessonSummary>,
        progress: Map<String, LessonProgress>,
    ): List<PathUnit> {
        val lessonsByUnit = lessons.groupBy { it.unitId }
        var frontierReached = false
        return units.sortedBy { it.order }.map { unit ->
            val pathLessons =
                lessonsByUnit[unit.id].orEmpty().sortedBy { it.order }.map { lesson ->
                    val done = progress[lesson.id]?.takeIf { it.completions > 0 }
                    val status =
                        when {
                            done != null -> {
                                LessonStatus.COMPLETED
                            }

                            !frontierReached -> {
                                frontierReached = true
                                LessonStatus.AVAILABLE
                            }

                            else -> {
                                LessonStatus.LOCKED
                            }
                        }
                    PathLesson(lesson, status, done?.bestAccuracy)
                }
            PathUnit(unit, pathLessons)
        }
    }
}
