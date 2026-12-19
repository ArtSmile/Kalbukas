package app.kalbukas.ui.cheatsheet

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.CheatSheet
import app.kalbukas.domain.repository.LessonRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.platform.audio.SpeechOutput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CheatSheetUiState(
    val loading: Boolean = true,
    val sheet: CheatSheet? = null,
)

@HiltViewModel
class CheatSheetViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        lessons: LessonRepository,
        private val settings: SettingsRepository,
        private val speech: SpeechOutput,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(CheatSheetUiState())
        val state: StateFlow<CheatSheetUiState> = mutableState.asStateFlow()
        val speaking: StateFlow<String?> = speech.speaking

        init {
            val unitId = savedStateHandle.get<String>(UNIT_ID_ARG)
            viewModelScope.launch {
                mutableState.value = CheatSheetUiState(false, unitId?.let { lessons.getCheatSheet(it) })
            }
        }

        fun speak(text: String) {
            viewModelScope.launch { speech.speak(text, settings.settings.first().ttsSpeed) }
        }

        override fun onCleared() = speech.stop()

        private companion object {
            const val UNIT_ID_ARG = "unitId"
        }
    }
