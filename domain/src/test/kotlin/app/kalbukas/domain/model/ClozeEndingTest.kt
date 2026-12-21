package app.kalbukas.domain.model

import app.kalbukas.domain.engine.answer.AnswerChecker
import app.kalbukas.domain.engine.answer.VerdictKind
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ClozeEndingTest {
    @Test
    fun `detects ending gaps and extracts stem`() {
        val ending =
            ClozeExercise(
                id = "u02.l01.e04",
                lt = "Aš geriu arbat___.",
                ru = "Я пью чай.",
                accepted = listOf("ą"),
                options = listOf("a", "ą", "os", "ai"),
            )
        assertThat(ending.isEndingGap).isTrue()
        assertThat(ending.stem).isEqualTo("arbat")
        assertThat(ending.solved).isEqualTo("Aš geriu arbatą.")
        assertThat(ending.acceptedForCheck).containsExactly("ą", "arbatą").inOrder()

        val sentenceStart =
            ClozeExercise(
                id = "u08.l01.e03",
                lt = "Vaikyst___ vaikai dažnai žaisdavo parke.",
                ru = "В детстве дети часто играли в парке.",
                accepted = listOf("ėje"),
            )
        assertThat(sentenceStart.isEndingGap).isTrue()
        assertThat(sentenceStart.stem).isEqualTo("Vaikyst")
        assertThat(sentenceStart.formatExpected("ėje")).isEqualTo("-ėje (Vaikystėje)")
        assertThat(sentenceStart.formatExpected("Vaikystėje")).isEqualTo("-ėje (Vaikystėje)")

        val wholeWord =
            ClozeExercise(
                id = "u01.l01.e04",
                lt = "___ diena!",
                ru = "Добрый день!",
                accepted = listOf("Laba"),
            )
        val wholeWordMid =
            ClozeExercise(
                id = "u02.l01.e05",
                lt = "Aš geriu ___.",
                ru = "Я пью чай.",
                accepted = listOf("arbatą"),
            )
        assertThat(wholeWord.isEndingGap).isFalse()
        assertThat(wholeWord.stem).isEmpty()
        assertThat(wholeWord.formatExpected("Laba")).isEqualTo("Laba")
        assertThat(wholeWordMid.isEndingGap).isFalse()
        assertThat(wholeWordMid.acceptedForCheck).containsExactly("arbatą")
    }

    @Test
    fun `accepts bare ending, hyphenated ending, and full word with strict diacritics`() {
        val ex =
            ClozeExercise(
                id = "u02.l01.e04",
                lt = "Aš geriu arbat___.",
                ru = "Я пью чай.",
                accepted = listOf("ą"),
            )

        assertThat(AnswerChecker.check("ą", ex.acceptedForCheck, AnswerStrictness.STRICT, false).kind)
            .isEqualTo(VerdictKind.CORRECT)
        assertThat(AnswerChecker.check("-ą", ex.acceptedForCheck, AnswerStrictness.STRICT, false).kind)
            .isEqualTo(VerdictKind.CORRECT)
        assertThat(AnswerChecker.check("arbatą", ex.acceptedForCheck, AnswerStrictness.STRICT, false).kind)
            .isEqualTo(VerdictKind.CORRECT)

        val strictMissingDiacritic = AnswerChecker.check("a", ex.acceptedForCheck, AnswerStrictness.STRICT, false)
        assertThat(strictMissingDiacritic.accepted).isFalse()
        assertThat(strictMissingDiacritic.diacriticsOnly).isTrue()
        assertThat(ex.formatExpected(strictMissingDiacritic.expected)).isEqualTo("-ą (arbatą)")

        val softMissingDiacritic = AnswerChecker.check("a", ex.acceptedForCheck, AnswerStrictness.SOFT, false)
        assertThat(softMissingDiacritic.kind).isEqualTo(VerdictKind.CORRECT_DIACRITICS)
        assertThat(ex.formatExpected(softMissingDiacritic.expected)).isEqualTo("-ą (arbatą)")
    }

    @Test
    fun `case drill prepends lemma to hint only for ending gaps`() {
        val endingDrill =
            CaseDrill(
                id = "cd.test.1",
                case = GrammaticalCase.LOCATIVE,
                lemma = "butas",
                lt = "Mes gyvename jaukiame but___.",
                ru = "Мы живём в уютной квартире.",
                accepted = listOf("e"),
                options = emptyList(),
                level = CefrLevel.A2,
                noteRu = "Где? — Vietininkas ед. ч.",
            )
        val endingDrillNoNote = endingDrill.copy(id = "cd.test.2", noteRu = null)
        val wholeWordDrill =
            endingDrill.copy(
                id = "cd.test.3",
                lt = "Mes gyvename jaukiame ___.",
                accepted = listOf("bute"),
                options = listOf("butas", "buto", "bute"),
            )

        assertThat(endingDrill.toExercise().hint).isEqualTo("butas · Где? — Vietininkas ед. ч.")
        assertThat(endingDrillNoNote.toExercise().hint).isEqualTo("butas")
        assertThat(wholeWordDrill.toExercise().hint).isEqualTo("Где? — Vietininkas ед. ч.")
    }
}
