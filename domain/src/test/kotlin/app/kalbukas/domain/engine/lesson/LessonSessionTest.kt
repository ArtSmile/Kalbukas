package app.kalbukas.domain.engine.lesson

import app.kalbukas.domain.model.ShadowingExercise
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class LessonSessionTest {
    private fun exercises(n: Int) = (1..n).map { ShadowingExercise("e$it", "lt$it", "ru$it") }

    private fun LessonSession.answer(vararg grades: Grade): SessionState {
        grades.forEach {
            grade(it)
            advance()
        }
        return state
    }

    private fun LessonSession.currentId() = (state as SessionState.Active).item.exercise.id

    @Test
    fun `perfect lesson gives base, perfect bonus and combo XP`() {
        val session = LessonSession(exercises(10))
        val state = session.answer(*Array(10) { Grade.CORRECT })
        val summary = (state as SessionState.Finished).summary
        assertThat(summary.perfect).isTrue()
        assertThat(summary.accuracy).isEqualTo(1f)
        assertThat(summary.maxCombo).isEqualTo(10)
        // combo from the 3rd answer: 8 answers, capped at 5
        assertThat(summary.xp.combo).isEqualTo(5)
        assertThat(summary.xp.total).isEqualTo(15 + 5 + 5)
        assertThat(summary.gintarai).isEqualTo(10)
    }

    @Test
    fun `a wrong exercise is repeated once at the end`() {
        val session = LessonSession(exercises(3))
        session.grade(Grade.WRONG)
        assertThat((session.state as SessionState.Active).queueSize).isEqualTo(4)
        session.advance()
        session.answer(Grade.CORRECT, Grade.CORRECT)
        assertThat(session.currentId()).isEqualTo("e1")
        assertThat((session.state as SessionState.Active).item.attempt).isEqualTo(1)
        // wrong again: no third show
        val end = session.answer(Grade.WRONG)
        val summary = (end as SessionState.Finished).summary
        assertThat(summary.perfect).isFalse()
        assertThat(summary.graded).isEqualTo(3)
        assertThat(summary.firstTryCorrect).isEqualTo(2)
        assertThat(summary.wrongExerciseIds).containsExactly("e1")
        assertThat(summary.fixedExerciseIds).containsExactly("e2", "e3")
        assertThat(summary.xp.total).isEqualTo(15)
        assertThat(summary.gintarai).isEqualTo(5)
    }

    @Test
    fun `a corrected repeat counts as fixed but not as first-try correct`() {
        val session = LessonSession(exercises(2))
        val summary = (session.answer(Grade.WRONG, Grade.CORRECT, Grade.CORRECT) as SessionState.Finished).summary
        assertThat(summary.fixedExerciseIds).containsExactly("e1", "e2")
        assertThat(summary.accuracy).isEqualTo(0.5f)
    }

    @Test
    fun `a mistake resets the combo`() {
        val session = LessonSession(exercises(6))
        session.answer(Grade.CORRECT, Grade.CORRECT, Grade.CORRECT, Grade.WRONG)
        assertThat((session.state as SessionState.Active).combo).isEqualTo(0)
        val summary =
            (session.answer(Grade.CORRECT, Grade.CORRECT, Grade.CORRECT) as SessionState.Finished).summary
        // combo XP: 3rd answer (1) + after the reset, the 3rd in a row (1)
        assertThat(summary.xp.combo).isEqualTo(2)
        assertThat(summary.maxCombo).isEqualTo(3)
    }

    @Test
    fun `neutral grades neither break the combo nor count for accuracy`() {
        val session = LessonSession(exercises(4))
        val summary =
            (session.answer(Grade.CORRECT, Grade.NEUTRAL, Grade.CORRECT, Grade.CORRECT) as SessionState.Finished)
                .summary
        assertThat(summary.graded).isEqualTo(3)
        assertThat(summary.maxCombo).isEqualTo(3)
        assertThat(summary.perfect).isTrue()
    }

    @Test
    fun `challenge mode multiplies XP and ends at zero hearts`() {
        val config = SessionConfig(challengeMode = true, startHearts = 2)
        val win = LessonSession(exercises(3), config).answer(Grade.CORRECT, Grade.CORRECT, Grade.CORRECT)
        // (15 + 5 + 1) * 1.25 = 26.25
        assertThat((win as SessionState.Finished).summary.xp.total).isEqualTo(26)

        val lose = LessonSession(exercises(3), config)
        lose.answer(Grade.WRONG)
        assertThat((lose.state as SessionState.Active).hearts).isEqualTo(1)
        assertThat(lose.answer(Grade.WRONG)).isInstanceOf(SessionState.OutOfHearts::class.java)
    }

    @Test
    fun `progress grows and advancing needs a grade first`() {
        val session = LessonSession(exercises(4))
        assertThat((session.state as SessionState.Active).progress).isEqualTo(0f)
        session.answer(Grade.CORRECT, Grade.CORRECT)
        assertThat((session.state as SessionState.Active).progress).isEqualTo(0.5f)
        val failure = runCatching { session.advance() }
        assertThat(failure.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
    }

    @Test
    fun `mistakes mode gives one XP per fixed exercise and no Gintarai`() {
        val session = LessonSession(exercises(3), SessionConfig(mode = SessionMode.MISTAKES))
        val summary =
            (session.answer(Grade.CORRECT, Grade.WRONG, Grade.CORRECT, Grade.WRONG) as SessionState.Finished)
                .summary
        assertThat(summary.fixedExerciseIds).containsExactly("e1", "e3")
        assertThat(summary.xp.total).isEqualTo(2)
        assertThat(summary.gintarai).isEqualTo(0)
    }

    @Test
    fun `shadowing count tracks only correct shadowing exercises`() {
        val session = LessonSession(exercises(3))
        val summary = (session.answer(Grade.CORRECT, Grade.NEUTRAL, Grade.CORRECT) as SessionState.Finished).summary
        assertThat(summary.shadowingCount).isEqualTo(2)
    }
}
