package app.kalbukas.domain.usecase

import app.kalbukas.domain.repository.ProgressRepository
import app.kalbukas.domain.repository.ReviewRepository
import app.kalbukas.domain.repository.SettingsRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Consumes the one-shot "Unlock all modules" mode: marks every regular lesson before [targetLessonId]
 * as completed (non-perfect), seeds NEW FSRS cards for those lessons, and turns the unlock mode off.
 */
class JumpToLessonUseCase
    @Inject
    constructor(
        private val progress: ProgressRepository,
        private val review: ReviewRepository,
        private val settings: SettingsRepository,
        private val clock: Clock,
    ) {
        suspend operator fun invoke(targetLessonId: String) {
            val now = clock.instant()
            val newlyCompleted = progress.fastForwardToLesson(targetLessonId, now)
            newlyCompleted.forEach { review.addLessonVocab(it, now) }
            settings.update { it.copy(unlockAllPending = false) }
        }
    }
