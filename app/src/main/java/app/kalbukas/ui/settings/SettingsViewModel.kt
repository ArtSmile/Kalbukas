package app.kalbukas.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.UserSettings
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.platform.audio.SpeechOutput
import app.kalbukas.platform.audio.SystemTtsStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val clipCount: Int = 0,
    val ttsStatus: SystemTtsStatus = SystemTtsStatus.UNKNOWN,
)

@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val repository: SettingsRepository,
        private val speech: SpeechOutput,
    ) : ViewModel() {
        val state: StateFlow<SettingsUiState> =
            combine(repository.settings, speech.systemTtsStatus) { settings, tts ->
                SettingsUiState(settings, speech.bundledClipCount, tts)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

        val speaking: StateFlow<String?> = speech.speaking

        init {
            speech.probeSystemTts()
        }

        fun update(transform: (UserSettings) -> UserSettings) {
            viewModelScope.launch { repository.update(transform) }
        }

        fun playSample(
            text: String,
            slow: Boolean,
        ) {
            val s = state.value.settings
            speech.speak(text, if (slow) s.slowSpeed else s.ttsSpeed)
        }

        override fun onCleared() = speech.stop()

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
