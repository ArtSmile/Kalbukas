package app.kalbukas.domain.engine.lesson

import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.ShadowingExercise

enum class SessionMode {
    /** A lesson from the learning path. */
    LESSON,

    /** "Fix mistakes": exercises answered wrongly before. */
    MISTAKES,

    /** Case lab drills (one case or mixed). */
    DRILL,
}

/** How an answer counts. Speaking exercises that were skipped or self-rated low are [NEUTRAL]. */
enum class Grade { CORRECT, WRONG, NEUTRAL }

data class SessionConfig(
    val mode: SessionMode = SessionMode.LESSON,
    val challengeMode: Boolean = false,
    val startHearts: Int = HeartsPolicy.MAX_HEARTS,
    val boosterActive: Boolean = false,
)

/** One position in the queue; [attempt] is 0 for the first show and 1 for the repeat at the end. */
data class QueueItem(
    val exercise: Exercise,
    val attempt: Int,
)

sealed interface SessionState {
    data class Active(
        val item: QueueItem,
        val position: Int,
        val queueSize: Int,
        val progress: Float,
        val hearts: Int?,
        val combo: Int,
        val lastGrade: Grade?,
    ) : SessionState

    data class Finished(val summary: SessionSummary) : SessionState

    /** Challenge mode ran out of hearts: no XP (SPEC.md §5.3). */
    data class OutOfHearts(val position: Int, val queueSize: Int) : SessionState
}

data class SessionSummary(
    val mode: SessionMode,
    val xp: XpBreakdown,
    val gintarai: Int,
    val accuracy: Float,
    val perfect: Boolean,
    val firstTryCorrect: Int,
    val graded: Int,
    val maxCombo: Int,
    val heartsLeft: Int?,
    /** Exercises answered correctly on their last try (the ones "Fix mistakes" marks as fixed). */
    val fixedExerciseIds: Set<String>,
    val wrongExerciseIds: Set<String>,
    val shadowingCount: Int = 0,
)

/**
 * Lesson state machine (SPEC.md §5.3): `Exercise(i) → graded → Exercise(i+1) … → Finished`.
 *
 * A wrong exercise is shown once more at the end of the queue. Three or more correct answers in a row start a
 * combo that gives +1 XP per answer, at most [Rewards.COMBO_MAX_XP] per session. In the challenge mode each
 * mistake costs a heart; at zero the session ends without XP. Not thread-safe: the owner serializes calls.
 */
class LessonSession(
    exercises: List<Exercise>,
    private val config: SessionConfig = SessionConfig(),
) {
    private val queue = exercises.map { QueueItem(it, attempt = 0) }.toMutableList()
    private var position = 0
    private var hearts: Int? = if (config.challengeMode) config.startHearts else null
    private var combo = 0
    private var maxCombo = 0
    private var comboXp = 0
    private var firstTryCorrect = 0
    private var graded = 0
    private var shadowingCorrect = 0
    private var anyWrong = false
    private var lastGrade: Grade? = null
    private val lastGrades = LinkedHashMap<String, Grade>()
    private val wrongIds = linkedSetOf<String>()

    var state: SessionState = initialState()
        private set

    init {
        require(exercises.isNotEmpty()) { "a session needs at least one exercise" }
        require(exercises.map { it.id }.toSet().size == exercises.size) { "exercise ids must be unique" }
    }

    /** Records the grade of the current exercise. The state stays on it until [advance]. */
    fun grade(grade: Grade): SessionState {
        val active = state as? SessionState.Active ?: return state
        val item = active.item
        lastGrade = grade
        when (grade) {
            Grade.CORRECT -> {
                combo++
                maxCombo = maxOf(maxCombo, combo)
                if (combo >= Rewards.COMBO_MIN_STREAK) comboXp++
                if (item.attempt == 0) {
                    firstTryCorrect++
                    graded++
                    if (item.exercise is ShadowingExercise) shadowingCorrect++
                }
                lastGrades[item.exercise.id] = grade
            }

            Grade.WRONG -> {
                combo = 0
                anyWrong = true
                wrongIds += item.exercise.id
                if (item.attempt == 0) {
                    graded++
                    queue += item.copy(attempt = 1)
                }
                lastGrades[item.exercise.id] = grade
                hearts = hearts?.minus(1)
            }

            Grade.NEUTRAL -> {}
        }
        state = active.copy(queueSize = queue.size, hearts = hearts, combo = combo, lastGrade = grade)
        return state
    }

    /** Moves past a graded exercise: to the next one, to the summary, or to [SessionState.OutOfHearts]. */
    fun advance(): SessionState {
        val active = state as? SessionState.Active ?: return state
        check(active.lastGrade != null) { "grade the exercise before advancing" }
        if (hearts == 0) {
            state = SessionState.OutOfHearts(position + 1, queue.size)
            return state
        }
        position++
        lastGrade = null
        state = if (position < queue.size) activeState() else SessionState.Finished(summary())
        return state
    }

    private fun initialState(): SessionState = activeState()

    private fun activeState(): SessionState.Active =
        SessionState.Active(
            item = queue[position],
            position = position,
            queueSize = queue.size,
            progress = position.toFloat() / queue.size,
            hearts = hearts,
            combo = combo,
            lastGrade = lastGrade,
        )

    private fun summary(): SessionSummary {
        val multiplier = Rewards.multiplier(config.challengeMode, config.boosterActive)
        val perfect = !anyWrong
        val fixed = lastGrades.filterValues { it == Grade.CORRECT }.keys
        val (xp, gintarai) =
            when (config.mode) {
                SessionMode.LESSON -> {
                    Rewards.lessonXp(perfect, comboXp, multiplier) to Rewards.lessonGintarai(perfect)
                }

                SessionMode.MISTAKES -> {
                    Rewards.mistakesXp(fixed.size, multiplier) to 0
                }

                SessionMode.DRILL -> {
                    Rewards.drillXp(firstTryCorrect, multiplier) to 0
                }
            }
        return SessionSummary(
            mode = config.mode,
            xp = xp,
            gintarai = gintarai,
            accuracy = if (graded == 0) 1f else firstTryCorrect.toFloat() / graded,
            perfect = perfect,
            firstTryCorrect = firstTryCorrect,
            graded = graded,
            maxCombo = maxCombo,
            heartsLeft = hearts,
            fixedExerciseIds = fixed.toSet(),
            wrongExerciseIds = wrongIds.toSet(),
            shadowingCount = shadowingCorrect,
        )
    }
}
