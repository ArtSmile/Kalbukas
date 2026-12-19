package app.kalbukas.ui.navigation

import kotlinx.serialization.Serializable

// Top-level tabs (SPEC.md §6.1).
@Serializable data object LearnRoute

@Serializable data object ReviewRoute

@Serializable data object StoriesRoute

@Serializable data object LeagueRoute

@Serializable data object ProfileRoute

// Full-screen routes without the bottom bar. Most are stubs until their phase.
@Serializable data class LessonRoute(val lessonId: String)

@Serializable data class CheatSheetRoute(val unitId: String)

@Serializable data object MistakesRoute

@Serializable data class StoryRoute(val storyId: String)

@Serializable data class CaseRoute(val caseCode: String)

/** Drills of one case, or of all cases for [MIXED]. */
@Serializable data class CaseDrillRoute(val caseCode: String) {
    companion object {
        const val MIXED = "MIX"
    }
}

@Serializable data object ReviewSessionRoute

@Serializable data object DuelRoute

@Serializable data object AchievementsRoute

@Serializable data object ShopRoute

@Serializable data object SettingsRoute

@Serializable data object AboutRoute
