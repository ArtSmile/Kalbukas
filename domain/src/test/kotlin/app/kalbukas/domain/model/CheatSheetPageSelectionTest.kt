package app.kalbukas.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CheatSheetPageSelectionTest {
    private fun cloze(
        id: String,
        tag: String?,
    ) = ClozeExercise(
        id = id,
        lt = "Aš ___ namo.",
        ru = "Я иду домой.",
        accepted = listOf("einu"),
        grammarTag = tag,
    )

    private val sheet =
        CheatSheet(
            unitId = "u02",
            unitTitle = "В кафе",
            pages =
                listOf(
                    CheatSheetPage(
                        "Galininkas",
                        listOf(CheatSheetBlock.Table(listOf("V", "G"), emptyList(), GrammaticalCase.ACCUSATIVE)),
                    ),
                    CheatSheetPage(
                        "Kilmininkas",
                        listOf(CheatSheetBlock.Table(listOf("V", "K"), emptyList(), GrammaticalCase.GENITIVE)),
                    ),
                    CheatSheetPage(
                        "Числа",
                        listOf(CheatSheetBlock.Table(listOf("N", "V"), emptyList(), null)),
                    ),
                ),
        )

    @Test
    fun `selects page whose table case appears most often in exercises`() {
        val exercises =
            listOf(
                cloze("e1", "GEN"),
                cloze("e2", "po+GEN"),
                cloze("e3", "ACC.SG"),
            )
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 1, exercises = exercises, sheet = sheet)).isEqualTo(1)
    }

    @Test
    fun `breaks ties using closeness to lesson order fallback`() {
        val exercises = listOf(cloze("e1", "ACC"), cloze("e2", "GEN"))
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 1, exercises = exercises, sheet = sheet)).isEqualTo(0)
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 2, exercises = exercises, sheet = sheet)).isEqualTo(1)
    }

    @Test
    fun `falls back to lesson order minus one when no case matches and clamps bounds`() {
        val exercises = listOf(cloze("e1", null), cloze("e2", "VERB"))
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 3, exercises = exercises, sheet = sheet)).isEqualTo(2)
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 10, exercises = exercises, sheet = sheet)).isEqualTo(2)
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 0, exercises = exercises, sheet = sheet)).isEqualTo(0)
    }

    @Test
    fun `empty cheat sheet returns zero`() {
        val empty = CheatSheet("u01", "Test", emptyList())
        assertThat(selectRelevantCheatSheetPage(lessonOrder = 2, exercises = emptyList(), sheet = empty)).isEqualTo(0)
    }
}
