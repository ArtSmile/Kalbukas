package app.kalbukas.data.repository

import app.kalbukas.data.db.dao.LessonProgressDao
import app.kalbukas.domain.model.LessonProgress
import app.kalbukas.domain.repository.ProgressRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProgressRepositoryImpl
    @Inject
    constructor(private val dao: LessonProgressDao) : ProgressRepository {
        override fun observeLessonProgress(): Flow<Map<String, LessonProgress>> =
            dao.observeAll().map { rows ->
                rows.associate { it.lessonId to LessonProgress(it.lessonId, it.completions, it.bestAccuracy) }
            }
    }
