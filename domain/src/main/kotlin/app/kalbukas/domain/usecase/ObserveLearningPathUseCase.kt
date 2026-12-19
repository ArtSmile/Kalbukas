package app.kalbukas.domain.usecase

import app.kalbukas.domain.engine.path.LearningPathBuilder
import app.kalbukas.domain.model.PathUnit
import app.kalbukas.domain.repository.CurriculumRepository
import app.kalbukas.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

class ObserveLearningPathUseCase
    @Inject
    constructor(
        private val curriculum: CurriculumRepository,
        private val progress: ProgressRepository,
    ) {
        operator fun invoke(): Flow<List<PathUnit>> =
            combine(
                curriculum.observeUnits(),
                curriculum.observeLessons(),
                progress.observeLessonProgress(),
            ) { units, lessons, progressMap ->
                LearningPathBuilder.build(units, lessons, progressMap)
            }
    }
