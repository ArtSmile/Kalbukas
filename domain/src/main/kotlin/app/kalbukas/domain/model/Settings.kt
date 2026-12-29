package app.kalbukas.domain.model

enum class AnswerStrictness { SOFT, STRICT }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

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
    val speakingEnabled: Boolean = true,
    val onboardingDone: Boolean = false,
    val onboardingVersion: Int = 0,
    val unlockAllPending: Boolean = false,
    val autoCheckUpdates: Boolean = true,
) {
    val needsOnboarding: Boolean
        get() = onboardingVersion < CURRENT_ONBOARDING_VERSION

    companion object {
        val DAILY_GOAL_OPTIONS = listOf(10, 20, 30, 50)
        const val CURRENT_ONBOARDING_VERSION = 2
    }
}

/** Streak counters (SPEC.md §5.5). Freezes live in the inventory, not here. */
data class StreakState(
    val current: Int = 0,
    val longest: Int = 0,
    val lastActiveDate: String? = null,
)
