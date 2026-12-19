package app.kalbukas.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.usecase.ObserveLearningPathUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LearnUiState(
    val loading: Boolean = true,
    val units: List<PathUnit> = emptyList(),
)

@HiltViewModel
class LearnViewModel
    @Inject
    constructor(observePath: ObserveLearningPathUseCase) : ViewModel() {
        val state: StateFlow<LearnUiState> =
            observePath()
                .map { LearnUiState(loading = false, units = it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LearnUiState())

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
