package app.kalbukas.ui.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kalbukas.domain.engine.fsrs.FsrsScheduler
import app.kalbukas.domain.engine.fsrs.Rating
import app.kalbukas.domain.engine.fsrs.ReviewSession
import app.kalbukas.domain.engine.lesson.Rewards
import app.kalbukas.domain.model.ReviewCard
import app.kalbukas.domain.model.XpSource
import app.kalbukas.domain.repository.ProgressRepository
import app.kalbukas.domain.repository.ReviewRepository
import app.kalbukas.domain.repository.SettingsRepository
import app.kalbukas.platform.audio.SpeechOutput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class ReviewSessionUiState(
    val loading: Boolean = true,
    val empty: Boolean = false,
    val card: ReviewCard? = null,
    val revealed: Boolean = false,
    /** Interval each rating would give, for the button labels. */
    val intervals: Map<Rating, Duration> = emptyMap(),
    val remaining: Int = 0,
    val total: Int = 0,
    val showStress: Boolean = false,
    val finished: ReviewResult? = null,
)

data class ReviewResult(val cards: Int, val xp: Int)

/** Runs one "smart review" session (SPEC.md §5.1) and saves every rating as it happens. */
@HiltViewModel
class ReviewSessionViewModel
    @Inject
    constructor(
        private val review: ReviewRepository,
        private val progress: ProgressRepository,
        private val settingsRepository: SettingsRepository,
        private val speech: SpeechOutput,
        private val clock: Clock,
    ) : ViewModel() {
        private val mutableState = MutableStateFlow(ReviewSessionUiState())
        val state: StateFlow<ReviewSessionUiState> = mutableState.asStateFlow()
        val speaking: StateFlow<String?> = speech.speaking

        private var session: ReviewSession? = null
        private var content: Map<String, ReviewCard> = emptyMap()
        private var shownAt: Instant = clock.instant()
        private var speed = 1f
        private var autoplay = true
        private var xpSaved = false

        init {
            viewModelScope.launch { load() }
        }

        private suspend fun load() {
            val settings = settingsRepository.settings.first()
            speed = settings.ttsSpeed
            autoplay = settings.autoplayAudio
            val cards = review.sessionCards(clock.instant())
            if (cards.isEmpty()) {
                mutableState.update { it.copy(loading = false, empty = true) }
                return
            }
            content = cards.associateBy { it.fsrs.id }
            session = ReviewSession(cards.map { it.fsrs }, FsrsScheduler())
            mutableState.update { it.copy(showStress = settings.showStress, total = cards.size) }
            showCurrent()
        }

        fun reveal() {
            if (state.value.revealed) return
            mutableState.update { it.copy(revealed = true) }
            state.value.card?.let { if (autoplay) speak(it.wordAudio) }
        }

        fun rate(rating: Rating) {
            val engine = session ?: return
            if (!state.value.revealed) return
            val now = clock.instant()
            val (card, log) = engine.rate(rating, now)
            val duration = Duration.between(shownAt, now).toMillis().coerceAtLeast(0)
            viewModelScope.launch { review.saveReview(card, log, duration) }
            if (engine.finished) finish() else showCurrent()
        }

        fun speak(text: String) = speech.speak(text, speed)

        /** Leaving early still counts the cards rated so far. */
        fun close() {
            if (session?.cardsReviewed ?: 0 > 0) saveXp()
        }

        private fun showCurrent() {
            val engine = session ?: return
            val fsrs = engine.current ?: return
            val now = clock.instant()
            shownAt = now
            val card = content.getValue(fsrs.id).copy(fsrs = fsrs)
            mutableState.update {
                it.copy(
                    loading = false,
                    card = card,
                    revealed = false,
                    intervals = engine.preview(now).mapValues { (_, preview) -> preview.interval },
                    remaining = engine.remaining,
                )
            }
            if (autoplay) speak(card.contextLt)
        }

        private fun finish() {
            val engine = session ?: return
            val xp = saveXp()
            mutableState.update {
                it.copy(
                    card = null,
                    remaining = 0,
                    finished = ReviewResult(engine.cardsReviewed, xp),
                )
            }
        }

        private fun saveXp(): Int {
            val cards = session?.cardsReviewed ?: 0
            val xp = Rewards.reviewXp(cards)
            if (xpSaved) return xp
            xpSaved = true
            val now = clock.instant()
            viewModelScope.launch {
                withContext(NonCancellable) { progress.recordXp(XpSource.REVIEW, xp, now, reviews = cards) }
            }
            return xp
        }

        override fun onCleared() {
            speech.stop()
        }
    }
