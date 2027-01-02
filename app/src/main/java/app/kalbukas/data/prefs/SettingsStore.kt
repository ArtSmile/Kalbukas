package app.kalbukas.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import app.kalbukas.di.SettingsPrefs
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** DataStore `settings` (SPEC.md §4). Missing keys fall back to the defaults of [UserSettings]. */
@Singleton
class SettingsStore
    @Inject
    constructor(
        @param:SettingsPrefs private val store: DataStore<Preferences>,
    ) : SettingsRepository {
        override val settings: Flow<UserSettings> = store.data.map { it.toSettings() }

        override suspend fun update(transform: (UserSettings) -> UserSettings) {
            store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
        }

        private fun Preferences.toSettings(): UserSettings {
            val d = UserSettings()
            return UserSettings(
                answerStrictness = enumOr(this[Keys.STRICTNESS], d.answerStrictness),
                showStress = this[Keys.SHOW_STRESS] ?: d.showStress,
                ttsSpeed = this[Keys.TTS_SPEED] ?: d.ttsSpeed,
                slowSpeed = this[Keys.SLOW_SPEED] ?: d.slowSpeed,
                autoplayAudio = this[Keys.AUTOPLAY] ?: d.autoplayAudio,
                challengeMode = this[Keys.CHALLENGE] ?: d.challengeMode,
                dailyGoalXp = this[Keys.DAILY_GOAL] ?: d.dailyGoalXp,
                reminderMinuteOfDay = this[Keys.REMINDER] ?: d.reminderMinuteOfDay,
                notificationsEnabled = this[Keys.NOTIFICATIONS] ?: d.notificationsEnabled,
                themeMode = enumOr(this[Keys.THEME_MODE], d.themeMode),
                speakingEnabled = this[Keys.SPEAKING] ?: d.speakingEnabled,
                onboardingDone = this[Keys.ONBOARDING] ?: d.onboardingDone,
                onboardingVersion = this[Keys.ONBOARDING_VERSION] ?: d.onboardingVersion,
                unlockAllPending = this[Keys.UNLOCK_ALL_PENDING] ?: d.unlockAllPending,
                autoCheckUpdates = this[Keys.AUTO_CHECK_UPDATES] ?: d.autoCheckUpdates,
            )
        }

        private fun MutablePreferences.write(s: UserSettings) {
            this[Keys.STRICTNESS] = s.answerStrictness.name
            this[Keys.SHOW_STRESS] = s.showStress
            this[Keys.TTS_SPEED] = s.ttsSpeed
            this[Keys.SLOW_SPEED] = s.slowSpeed
            this[Keys.AUTOPLAY] = s.autoplayAudio
            this[Keys.CHALLENGE] = s.challengeMode
            this[Keys.DAILY_GOAL] = s.dailyGoalXp
            this[Keys.REMINDER] = s.reminderMinuteOfDay
            this[Keys.NOTIFICATIONS] = s.notificationsEnabled
            this[Keys.THEME_MODE] = s.themeMode.name
            this[Keys.SPEAKING] = s.speakingEnabled
            this[Keys.ONBOARDING] = s.onboardingDone
            this[Keys.ONBOARDING_VERSION] = s.onboardingVersion
            this[Keys.UNLOCK_ALL_PENDING] = s.unlockAllPending
            this[Keys.AUTO_CHECK_UPDATES] = s.autoCheckUpdates
        }

        private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
            enumValues<E>().firstOrNull { it.name == name } ?: default

        private object Keys {
            val STRICTNESS = stringPreferencesKey("answer_strictness")
            val SHOW_STRESS = booleanPreferencesKey("show_stress")
            val TTS_SPEED = floatPreferencesKey("tts_speed")
            val SLOW_SPEED = floatPreferencesKey("slow_speed")
            val AUTOPLAY = booleanPreferencesKey("autoplay_audio")
            val CHALLENGE = booleanPreferencesKey("challenge_mode")
            val DAILY_GOAL = intPreferencesKey("daily_goal_xp")
            val REMINDER = intPreferencesKey("reminder_minute_of_day")
            val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
            val THEME_MODE = stringPreferencesKey("theme_mode")
            val SPEAKING = booleanPreferencesKey("speaking_enabled")
            val ONBOARDING = booleanPreferencesKey("onboarding_done")
            val ONBOARDING_VERSION = intPreferencesKey("onboarding_version")
            val UNLOCK_ALL_PENDING = booleanPreferencesKey("unlock_all_pending")
            val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        }
    }
