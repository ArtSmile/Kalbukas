package app.kalbukas.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.data.backup.BackupImportResult
import app.kalbukas.data.backup.BackupManager
import app.kalbukas.domain.model.UserSettings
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
    data object ExportSuccess : SettingsEffect

    data object ImportSuccess : SettingsEffect

    data object ImportInvalid : SettingsEffect

    data class BackupError(val message: String) : SettingsEffect

    data class UpdateInstallError(val message: String) : SettingsEffect
}

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
        private val speech: SpeechOutput,
        private val reminders: ReminderScheduler,
        private val backupManager: BackupManager,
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

        fun suggestedBackupFileName(): String = BackupManager.suggestedFileName(clock.instant(), clock.zone)

        suspend fun exportBackupJson(): String = backupManager.exportJson(clock.instant())

        fun notifyExportSuccess() {
            viewModelScope.launch { _effects.send(SettingsEffect.ExportSuccess) }
        }

        fun notifyBackupError(message: String) {
            viewModelScope.launch { _effects.send(SettingsEffect.BackupError(message)) }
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

        fun importBackupJson(raw: String) {
            viewModelScope.launch {
                when (val result = backupManager.importJson(raw)) {
                    BackupImportResult.Success -> {
                        val s = repository.settings.first()
                        reminders.schedule(s.notificationsEnabled, s.reminderMinuteOfDay)
                        _effects.send(SettingsEffect.ImportSuccess)
                    }

                    is BackupImportResult.Invalid -> {
                        _effects.send(SettingsEffect.ImportInvalid)
                    }
                }
            }
        }

        override fun onCleared() = speech.stop()

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
