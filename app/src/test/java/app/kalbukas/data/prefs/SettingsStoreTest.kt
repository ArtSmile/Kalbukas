package app.kalbukas.data.prefs

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.kalbukas.domain.model.AnswerStrictness
import app.kalbukas.domain.model.StreakState
import app.kalbukas.domain.model.ThemeMode
import app.kalbukas.domain.model.UserSettings
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun `fresh store returns defaults and persists updates`() =
        runTest {
            val file = tmp.newFile("settings.preferences_pb").also { it.delete() }
            val store = SettingsStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })

            assertThat(store.settings.first()).isEqualTo(UserSettings())

            store.update {
                it.copy(
                    answerStrictness = AnswerStrictness.STRICT,
                    themeMode = ThemeMode.DARK,
                    dailyGoalXp = 50,
                    onboardingVersion = UserSettings.CURRENT_ONBOARDING_VERSION,
                    unlockAllPending = true,
                    autoCheckUpdates = false,
                )
            }

            val saved = store.settings.first()
            assertThat(saved.answerStrictness).isEqualTo(AnswerStrictness.STRICT)
            assertThat(saved.themeMode).isEqualTo(ThemeMode.DARK)
            assertThat(saved.dailyGoalXp).isEqualTo(50)
            assertThat(saved.onboardingVersion).isEqualTo(UserSettings.CURRENT_ONBOARDING_VERSION)
            assertThat(saved.needsOnboarding).isFalse()
            assertThat(saved.unlockAllPending).isTrue()
            assertThat(saved.autoCheckUpdates).isFalse()
            assertThat(saved.showStress).isFalse()
        }

    @Test
    fun `streak store keeps counters and clears the last active date`() =
        runTest {
            val file = tmp.newFile("streak.preferences_pb").also { it.delete() }
            val store = StreakStore(PreferenceDataStoreFactory.create(scope = backgroundScope) { file })

            store.update { StreakState(current = 3, longest = 7, lastActiveDate = "2026-12-20") }
            assertThat(store.streak.first()).isEqualTo(StreakState(3, 7, "2026-12-20"))

            store.update { it.copy(current = 0, lastActiveDate = null) }
            assertThat(store.streak.first()).isEqualTo(StreakState(0, 7, null))
        }
}
