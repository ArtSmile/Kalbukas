package app.kalbukas.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.repository.MistakeRepository
import app.kalbukas.domain.usecase.ObserveLearningPathUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class LearnUiState(
    val loading: Boolean = true,
    val units: List<PathUnit> = emptyList(),
    val openMistakes: Int = 0,
)

@HiltViewModel
class LearnViewModel
    @Inject
    constructor(
        observePath: ObserveLearningPathUseCase,
        mistakes: MistakeRepository,
    ) : ViewModel() {
        val state: StateFlow<LearnUiState> =
            combine(observePath(), mistakes.observeOpenCount()) { units, open ->
                LearnUiState(loading = false, units = units, openMistakes = open)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LearnUiState())

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
