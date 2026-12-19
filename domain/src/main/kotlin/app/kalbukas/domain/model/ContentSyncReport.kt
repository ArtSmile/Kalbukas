package app.kalbukas.domain.model

/** Result of comparing bundled curriculum files with what is already in the database. */
data class ContentSyncReport(
    val contentVersion: Int,
    val importedFiles: List<String>,
    val upToDateFiles: List<String>,
    val skippedFiles: List<String>,
) {
    val changed: Boolean get() = importedFiles.isNotEmpty()
}
