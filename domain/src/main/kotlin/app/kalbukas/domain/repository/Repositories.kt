package app.kalbukas.domain.repository

import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.ContentSyncReport
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonContent
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.Mistake
import app.kalbukas.domain.model.NewMistake
import app.kalbukas.domain.model.StorySummary
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import java.time.Instant

interface CurriculumRepository {
    fun observeUnits(): Flow<List<LearningUnit>>

    fun observeLessons(): Flow<List<LessonSummary>>

    fun observeStories(): Flow<List<StorySummary>>

    fun observeCases(): Flow<List<CaseInfo>>

    fun observeLeagueTiers(): Flow<List<LeagueTier>>
}

interface ProgressRepository {
    fun observeLessonProgress(): Flow<Map<String, LessonProgress>>

    /**
     * Saves a finished session in one transaction: lesson progress (lesson mode), the XP event, Gintarai and the
     * activity day. [lessonId] is null for "Fix mistakes".
     */
    suspend fun recordSession(
        lessonId: String?,
        summary: SessionSummary,
        at: Instant,
    )
}

/** Lesson content as the lesson engine needs it. */
interface LessonRepository {
    suspend fun getLesson(lessonId: String): LessonContent?

    /** Exercises by id, in the given order; unknown ids are skipped. */
    suspend fun getExercises(ids: List<String>): List<Exercise>

    /** Stress marks for every vocabulary item: plain form → stressed form. */
    suspend fun stressMarks(): Map<String, String>

    suspend fun getCheatSheet(unitId: String): CheatSheet?
}

/** Weak spots (SPEC.md §1, "Работа над ошибками"). */
interface MistakeRepository {
    fun observeOpenCount(): Flow<Int>

    /** Open mistakes, newest first. */
    suspend fun openMistakes(): List<Mistake>

    /** Logs a wrong answer unless the same exercise already has an open mistake. */
    suspend fun log(
        mistake: NewMistake,
        at: Instant,
    )

    /** Closes every open mistake of these exercises. */
    suspend fun markFixed(
        exerciseIds: Set<String>,
        at: Instant,
    )
}

interface HeartsRepository {
    suspend fun load(): HeartsState?

    suspend fun save(state: HeartsState)
}

/** Imports bundled curriculum JSON into the local database (SPEC.md ADR-6). */
interface ContentSync {
    suspend fun sync(): ContentSyncReport
}

interface SettingsRepository {
    val settings: Flow<UserSettings>

    suspend fun update(transform: (UserSettings) -> UserSettings)
}

interface StreakRepository {
    val streak: Flow<StreakState>

    suspend fun update(transform: (StreakState) -> StreakState)
}
