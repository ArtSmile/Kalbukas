package app.kalbukas.domain.model

enum class AnswerStrictness { SOFT, STRICT }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppThemeStyle(val id: String) {
    CLASSIC("classic"),
    MODERN("modern"),
    ;

    companion object {
        fun fromId(raw: String?): AppThemeStyle =
            when (raw) {
                MODERN.id -> MODERN
                else -> CLASSIC
            }
    }
}

/** User preferences (SPEC.md §4, DataStore `settings`). Defaults are the first-launch values. */
data class UserSettings(
    val answerStrictness: AnswerStrictness = AnswerStrictness.SOFT,
    val showStress: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val slowSpeed: Float = 0.7f,
    val autoplayAudio: Boolean = true,
    val challengeMode: Boolean = false,
    val dailyGoalXp: Int = 20,
    val reminderMinuteOfDay: Int = 19 * 60,
    val notificationsEnabled: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: String = DEFAULT_COLOR_THEME,
    val speakingEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val autoCheckUpdates: Boolean = true,
) {
    companion object {
        const val DEFAULT_COLOR_THEME = "classic"
        const val MODERN_COLOR_THEME = "modern"
        val DAILY_GOAL_OPTIONS = listOf(10, 20, 30, 50)
    }
}

/** Streak counters (SPEC.md §5.5). Freezes live in the inventory, not here. */
data class StreakState(
    val current: Int = 0,
    val longest: Int = 0,
    val lastActiveDate: String? = null,
)
