package app.kalbukas.domain.repository

import app.kalbukas.domain.engine.fsrs.FsrsCard
import app.kalbukas.domain.engine.fsrs.ReviewLog
import app.kalbukas.domain.engine.lesson.HeartsState
import app.kalbukas.domain.engine.lesson.SessionSummary
import app.kalbukas.domain.model.CaseDrill
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.model.ContentSyncReport
import app.kalbukas.domain.model.DeckStats
import app.kalbukas.domain.model.Exercise
import app.kalbukas.domain.model.GrammaticalCase
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonContent
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.Mistake
import app.kalbukas.domain.model.NewCard
import app.kalbukas.domain.model.NewMistake
import app.kalbukas.domain.model.ReviewCard
import app.kalbukas.domain.model.Story
import app.kalbukas.domain.model.StoryProgress
import app.kalbukas.domain.model.StorySummary
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.model.XpSource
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

    /** Saves XP that is not a lesson (review, story, …) and counts the activity day; [reviews] cards reviewed. */
    suspend fun recordXp(
        source: XpSource,
        amount: Int,
        at: Instant,
        reviews: Int = 0,
    )
}

/** The personal FSRS deck (SPEC.md §5.1). */
interface ReviewRepository {
    fun observeDeckIds(): Flow<Set<String>>

    suspend fun stats(now: Instant): DeckStats

    /** Cards for one session: due learning/review cards first, then new cards within today's limit. */
    suspend fun sessionCards(now: Instant): List<ReviewCard>

    suspend fun saveReview(
        card: FsrsCard,
        log: ReviewLog,
        durationMs: Long,
    )

    /** Adds cards that are not in the deck yet; returns how many were added. */
    suspend fun addCards(
        cards: List<NewCard>,
        at: Instant,
    ): Int

    /** Adds the lesson's new words as NEW cards with their example as context. */
    suspend fun addLessonVocab(
        lessonId: String,
        at: Instant,
    ): Int

    /** A mistake on these words makes their seen cards due now (S and D unchanged). */
    suspend fun resurface(
        vocabIds: Collection<String>,
        at: Instant,
    )
}

interface StoryRepository {
    suspend fun getStory(storyId: String): Story?

    fun observeProgress(): Flow<Map<String, StoryProgress>>

    /** Saves a finished story; returns the XP given (once per story per local day). */
    suspend fun recordCompletion(
        storyId: String,
        correct: Int,
        at: Instant,
    ): Int
}

/** Case lab: reference cards and drills (SPEC.md §3.6). */
interface CaseLabRepository {
    suspend fun getCase(case: GrammaticalCase): CaseInfo?

    /** Drills of one case, or all of them for [case] = null. */
    suspend fun drills(case: GrammaticalCase?): List<CaseDrill>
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
