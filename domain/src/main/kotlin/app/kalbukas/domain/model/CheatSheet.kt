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
    val lessonIds: List<String> = emptyList(),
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
 * Returns the focused theory pages intended to be studied right before a given lesson.
 *
 * When a cheat sheet maps pages explicitly via [CheatSheetPage.lessonIds], only the pages tagged for [lessonId]
 * are returned (preserving module order). Untagged legacy cheat sheets return all pages.
 */
fun CheatSheet.pagesForLesson(
    lessonId: String,
    lessonOrder: Int,
    exercises: List<Exercise>,
): List<CheatSheetPage> {
    if (pages.isEmpty()) return emptyList()
    val matched = pages.filter { lessonId in it.lessonIds }
    if (matched.isNotEmpty()) return matched
    if (pages.any { it.lessonIds.isNotEmpty() }) {
        return listOf(pages[selectRelevantCheatSheetPage(lessonOrder, exercises, this, lessonId)])
    }
    return pages
}

/**
 * Picks the most relevant cheat-sheet page index for a lesson: prefers pages explicitly mapped to [lessonId] via
 * [CheatSheetPage.lessonIds], scores by grammatical cases tagged in [exercises], and falls back to `(lessonOrder - 1)`
 * clamped to the available pages.
 */
fun selectRelevantCheatSheetPage(
    lessonOrder: Int,
    exercises: List<Exercise>,
    sheet: CheatSheet,
    lessonId: String? = null,
): Int {
    if (sheet.pages.isEmpty()) return 0
    val taggedIndices =
        if (lessonId != null) {
            sheet.pages.indices.filter { index -> lessonId in sheet.pages[index].lessonIds }
        } else {
            emptyList()
        }
    if (taggedIndices.size == 1) return taggedIndices.first()

    val fallback =
        taggedIndices.firstOrNull()
            ?: (lessonOrder - 1).coerceIn(0, sheet.pages.lastIndex)
    val candidateIndices = taggedIndices.ifEmpty { sheet.pages.indices.toList() }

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
        candidateIndices.map { index ->
            val pageCases =
                sheet.pages[index]
                    .blocks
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
