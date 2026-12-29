package app.kalbukas.domain.usecase

import app.kalbukas.domain.engine.path.LearningPathBuilder
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.ProgressRepository
import app.kalbukas.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ObserveLearningPathUseCase
    @Inject
    constructor(
        private val curriculum: CurriculumRepository,
        private val progress: ProgressRepository,
        private val settings: SettingsRepository,
    ) {
        operator fun invoke(): Flow<List<PathUnit>> =
            combine(
                curriculum.observeUnits(),
                curriculum.observeLessons(),
                progress.observeLessonProgress(),
                settings.settings.map { it.unlockAllPending }.distinctUntilChanged(),
            ) { units, lessons, progressMap, unlockAllPending ->
                LearningPathBuilder.build(units, lessons, progressMap, unlockAllPending)
            }
    }
