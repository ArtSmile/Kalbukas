package app.kalbukas.domain.engine.path

import app.kalbukas.domain.model.CefrLevel
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonStatus
import app.kalbukas.domain.model.LessonSummary
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class LearningPathBuilderTest {
    private val units = listOf(unit("u02", 2), unit("u01", 1))
    private val lessons =
        listOf(
            lesson("u01.l02", "u01", 2),
            lesson("u01.l01", "u01", 1),
            lesson("u02.l01", "u02", 1),
            lesson("u02.l02", "u02", 2),
        )

    @Test
    fun `fresh user can open only the very first lesson`() {
        val path = LearningPathBuilder.build(units, lessons, emptyMap())

        assertThat(path.map { it.unit.id }).containsExactly("u01", "u02").inOrder()
        assertThat(path.flatMap { it.lessons }.map { it.lesson.id to it.status })
            .containsExactly(
                "u01.l01" to LessonStatus.AVAILABLE,
                "u01.l02" to LessonStatus.LOCKED,
                "u02.l01" to LessonStatus.LOCKED,
                "u02.l02" to LessonStatus.LOCKED,
            ).inOrder()
    }

    @Test
    fun `completing a unit opens the first lesson of the next unit`() {
        val progress =
            mapOf(
                "u01.l01" to LessonProgress("u01.l01", completions = 1, bestAccuracy = 0.9f),
                "u01.l02" to LessonProgress("u01.l02", completions = 2, bestAccuracy = 1f),
            )

        val path = LearningPathBuilder.build(units, lessons, progress)

        assertThat(path[0].completedCount).isEqualTo(2)
        assertThat(path[0].lessons[1].bestAccuracy).isEqualTo(1f)
        assertThat(path[1].lessons.map { it.status })
            .containsExactly(LessonStatus.AVAILABLE, LessonStatus.LOCKED)
            .inOrder()
    }

    @Test
    fun `progress rows with zero completions do not count as completed`() {
        val progress = mapOf("u01.l01" to LessonProgress("u01.l01", completions = 0, bestAccuracy = 0f))

        val path = LearningPathBuilder.build(units, lessons, progress)

        assertThat(path[0].lessons[0].status).isEqualTo(LessonStatus.AVAILABLE)
        assertThat(path[0].lessons[0].bestAccuracy).isNull()
    }

    @Test
    fun `units without lessons are kept and do not block the path`() {
        val path = LearningPathBuilder.build(units + unit("u00", 0), lessons, emptyMap())

        assertThat(path.first().unit.id).isEqualTo("u00")
        assertThat(path.first().lessons).isEmpty()
        assertThat(path[1].lessons.first().status).isEqualTo(LessonStatus.AVAILABLE)
    }

    private fun unit(id: String, order: Int) = LearningUnit(id, order, CefrLevel.A1, "t$id", "ru$id", "icon")

    private fun lesson(id: String, unitId: String, order: Int) =
        LessonSummary(id, unitId, order, "t$id", "ru$id", exerciseCount = 10)
}
