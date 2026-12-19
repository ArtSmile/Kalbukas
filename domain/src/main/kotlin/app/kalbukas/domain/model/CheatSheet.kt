package app.kalbukas.domain.model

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
