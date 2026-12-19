package app.kalbukas.domain.repository

import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.ContentSyncReport
import app.kalbukas.domain.model.LeagueTier
import app.kalbukas.domain.model.LearningUnit
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.model.LessonSummary
import app.kalbukas.domain.model.StorySummary
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface CurriculumRepository {
    fun observeUnits(): Flow<List<LearningUnit>>

    fun observeLessons(): Flow<List<LessonSummary>>

    fun observeStories(): Flow<List<StorySummary>>

    fun observeCases(): Flow<List<CaseInfo>>

    fun observeLeagueTiers(): Flow<List<LeagueTier>>
}

interface ProgressRepository {
    fun observeLessonProgress(): Flow<Map<String, LessonProgress>>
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
