package app.kalbukas.domain.usecase

import app.kalbukas.domain.model.ContentSyncReport
import app.kalbukas.domain.repository.ContentSync
import javax.inject.Inject

class SyncContentUseCase
    @Inject
    constructor(private val contentSync: ContentSync) {
        suspend operator fun invoke(): ContentSyncReport = contentSync.sync()
    }
