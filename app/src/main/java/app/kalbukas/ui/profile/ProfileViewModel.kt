package app.kalbukas.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.AchievementStatus
import app.kalbukas.domain.model.ProfileStats
import app.kalbukas.domain.model.QuestBoard
import app.kalbukas.domain.repository.GamificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel
    @Inject
    constructor(
        private val gamification: GamificationRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val stats: StateFlow<ProfileStats?> =
            gamification
                .observeProfileStats()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val questBoard: StateFlow<QuestBoard?> =
            gamification
                .observeQuestBoard()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        val achievements: StateFlow<List<AchievementStatus>> =
            gamification
                .observeAchievements()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        fun refresh() {
            viewModelScope.launch {
                val now = clock.instant()
                gamification.refreshDaily(now)
                gamification.evaluateAchievements(now)
            }
        }

        fun claimQuest(slot: Int) {
            viewModelScope.launch { gamification.claimQuest(slot, clock.instant()) }
        }
    }
