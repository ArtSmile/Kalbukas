package app.kalbukas.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.model.CaseInfo
import app.kalbukas.domain.model.DeckStats
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class ReviewViewModel
    @Inject
    constructor(
        curriculum: CurriculumRepository,
        private val review: ReviewRepository,
        private val clock: Clock,
    ) : ViewModel() {
        val cases: StateFlow<List<CaseInfo>> =
            curriculum
                .observeCases()
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

        private val mutableStats = MutableStateFlow<DeckStats?>(null)
        val stats: StateFlow<DeckStats?> = mutableStats.asStateFlow()

        /** Due counts depend on the time, so the tab refreshes them every time it is shown. */
        fun refresh() {
            viewModelScope.launch { mutableStats.value = review.stats(clock.instant()) }
        }
    }
