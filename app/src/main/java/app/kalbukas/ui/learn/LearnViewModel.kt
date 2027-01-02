package app.kalbukas.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.repository.GamificationRepository
import app.kalbukas.domain.repository.MistakeRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.domain.usecase.JumpToLessonUseCase
import app.kalbukas.domain.usecase.ObserveLearningPathUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LearnUiState(
    val loading: Boolean = true,
    val units: List<PathUnit> = emptyList(),
    val openMistakes: Int = 0,
    val unlockAllPending: Boolean = false,
    val todayXp: Int = 0,
    val dailyGoalXp: Int = 30,
    val streakDays: Int = 0,
)

sealed interface LearnEffect {
    data class OpenLesson(val lessonId: String) : LearnEffect
}

@HiltViewModel
class LearnViewModel
    @Inject
    constructor(
        observePath: ObserveLearningPathUseCase,
        mistakes: MistakeRepository,
        gamification: GamificationRepository,
        private val settings: SettingsRepository,
        private val jumpToLesson: JumpToLessonUseCase,
    ) : ViewModel() {
        val state: StateFlow<LearnUiState> =
            combine(
                observePath(),
                mistakes.observeOpenCount(),
                settings.settings.map { it.unlockAllPending }.distinctUntilChanged(),
                gamification.observeDailySummary(),
            ) { units, open, unlockPending, summary ->
                LearnUiState(
                    loading = false,
                    units = units,
                    openMistakes = open,
                    unlockAllPending = unlockPending,
                    todayXp = summary.todayXp,
                    dailyGoalXp = summary.dailyGoalXp,
                    streakDays = summary.streakDays,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LearnUiState())

        private val _effects = Channel<LearnEffect>(Channel.BUFFERED)
        val effects = _effects.receiveAsFlow()

        fun confirmJumpToLesson(lessonId: String) {
            viewModelScope.launch {
                jumpToLesson(lessonId)
                _effects.send(LearnEffect.OpenLesson(lessonId))
            }
        }

        fun cancelUnlockAll() {
            viewModelScope.launch {
                settings.update { it.copy(unlockAllPending = false) }
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
