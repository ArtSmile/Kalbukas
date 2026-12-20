package app.kalbukas.domain.model

import kotlin.math.abs

/** Grammar cheat sheet shown before a unit (SPEC.md §3.3). */
data class CheatSheet(
    val unitId: String,
    val unitTitle: String,
    val pages: List<CheatSheetPage>,
)

data class CheatSheetPage(
    val title: String,
    val blocks: List<CheatSheetBlock>,
)

sealed interface CheatSheetBlock {
    data class Text(val ru: String) : CheatSheetBlock

    data class Table(
        val header: List<String>,
        val rows: List<List<String>>,
        val case: GrammaticalCase? = null,
    ) : CheatSheetBlock

    data class Example(
        val lt: String,
        val ru: String,
        val highlight: List<String>,
    ) : CheatSheetBlock

    data class Tip(val ru: String) : CheatSheetBlock
}

/**
 * Picks the most relevant cheat-sheet page index for a lesson based on grammatical cases tagged in its exercises,
 * falling back to `(lessonOrder - 1)` clamped to the available pages.
 */
fun selectRelevantCheatSheetPage(
    lessonOrder: Int,
    exercises: List<Exercise>,
    sheet: CheatSheet,
): Int {
    if (sheet.pages.isEmpty()) return 0
    val fallback = (lessonOrder - 1).coerceIn(0, sheet.pages.lastIndex)
    val caseCounts = mutableMapOf<GrammaticalCase, Int>()
    for (exercise in exercises) {
        val tag = exercise.grammarTag?.trim()?.takeIf { it.isNotEmpty() } ?: continue
        val case =
            GrammaticalCase.fromCode(tag)
                ?: tag
                    .split('.', '+', ' ', '_', '/')
                    .firstNotNullOfOrNull { token -> GrammaticalCase.fromCode(token.trim()) }
        if (case != null) {
            caseCounts[case] = (caseCounts[case] ?: 0) + 1
        }
    }
    if (caseCounts.isEmpty()) return fallback

    val scored =
        sheet.pages.mapIndexed { index, page ->
            val pageCases =
                page.blocks
                    .filterIsInstance<CheatSheetBlock.Table>()
                    .mapNotNull { it.case }
                    .toSet()
            val score = pageCases.sumOf { caseCounts[it] ?: 0 }
            Triple(index, score, abs(index - fallback))
        }
    val maxScore = scored.maxOfOrNull { it.second } ?: 0
    if (maxScore <= 0) return fallback
    return scored
        .filter { it.second == maxScore }
        .minBy { it.third }
        .first
}
