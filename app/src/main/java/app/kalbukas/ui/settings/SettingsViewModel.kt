package app.kalbukas.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.LeagueRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.update.AppUpdateManager
import app.kalbukas.domain.update.ReleaseInfo
import app.kalbukas.domain.update.UpdateState
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.audio.SystemTtsStatus
import app.kalbukas.platform.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val clipCount: Int = 0,
    val ttsStatus: SystemTtsStatus = SystemTtsStatus.UNKNOWN,
    val currentVersion: String = "",
    val updateState: UpdateState = UpdateState.Idle,
)

sealed interface SettingsEffect {
    data class UpdateInstallError(val message: String) : SettingsEffect

    data object ProgressReset : SettingsEffect

    data object ModulesUnlocked : SettingsEffect
}

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
        private val gamification: GamificationRepository,
        private val league: LeagueRepository,
        private val speech: SpeechOutput,
        private val reminders: ReminderScheduler,
        private val appUpdateManager: AppUpdateManager,
        private val clock: Clock,
    ) : ViewModel() {
        val state: StateFlow<SettingsUiState> =
            combine(
                repository.settings,
                speech.systemTtsStatus,
                appUpdateManager.state,
            ) { settings, tts, update ->
                SettingsUiState(
                    settings = settings,
                    clipCount = speech.bundledClipCount,
                    ttsStatus = tts,
                    currentVersion = appUpdateManager.currentVersionName,
                    updateState = update,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

        val speaking: StateFlow<String?> = speech.speaking

        private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
        val effects = _effects.receiveAsFlow()

        init {
            speech.probeSystemTts()
        }

        fun update(transform: (UserSettings) -> UserSettings) {
            viewModelScope.launch {
                repository.update(transform)
                val updated = repository.settings.first()
                reminders.schedule(updated.notificationsEnabled, updated.reminderMinuteOfDay)
            }
        }

        fun playSample(
            text: String,
            slow: Boolean,
        ) {
            val s = state.value.settings
            speech.speak(text, if (slow) s.slowSpeed else s.ttsSpeed)
        }

        fun checkForUpdates() {
            viewModelScope.launch { appUpdateManager.checkForUpdates(manual = true) }
        }

        fun downloadUpdate(release: ReleaseInfo) {
            viewModelScope.launch { appUpdateManager.downloadUpdate(release) }
        }

        fun notifyInstallError(message: String) {
            viewModelScope.launch { _effects.send(SettingsEffect.UpdateInstallError(message)) }
        }

        fun unlockAllModules() {
            viewModelScope.launch {
                repository.update { it.copy(unlockAllPending = true) }
                _effects.send(SettingsEffect.ModulesUnlocked)
            }
        }

        fun resetProgress() {
            viewModelScope.launch {
                val now = clock.instant()
                gamification.resetProgress(now)
                league.sync(now)
                repository.update {
                    it.copy(
                        onboardingDone = false,
                        onboardingVersion = 0,
                        unlockAllPending = false,
                    )
                }
                _effects.send(SettingsEffect.ProgressReset)
            }
        }

        override fun onCleared() = speech.stop()

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
