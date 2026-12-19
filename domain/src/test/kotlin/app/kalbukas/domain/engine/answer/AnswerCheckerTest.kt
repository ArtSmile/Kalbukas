package app.kalbukas.domain.engine.answer

import app.kalbukas.domain.model.AnswerStrictness.SOFT
import app.kalbukas.domain.model.AnswerStrictness.STRICT
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class AnswerCheckerTest {
    private fun check(
        input: String,
        vararg accepted: String,
        strict: Boolean = false,
        typo: Boolean = true,
    ) = AnswerChecker.check(input, accepted.toList(), if (strict) STRICT else SOFT, typo)

    @Test
    fun `exact answer ignoring case and punctuation is correct`() {
        val verdict = check("ačiū", "Ačiū!")
        assertThat(verdict.kind).isEqualTo(VerdictKind.CORRECT)
        assertThat(verdict.expected).isEqualTo("Ačiū!")
    }

    @Test
    fun `any accepted variant counts`() {
        assertThat(check("Labai ačiū", "Ačiū!", "Labai ačiū!").kind).isEqualTo(VerdictKind.CORRECT)
    }

    @Test
    fun `missing diacritics pass softly and fail strictly`() {
        val soft = check("aciu", "Ačiū!")
        assertThat(soft.kind).isEqualTo(VerdictKind.CORRECT_DIACRITICS)
        assertThat(soft.expected).isEqualTo("Ačiū!")
        val strict = check("aciu", "Ačiū!", strict = true)
        assertThat(strict.kind).isEqualTo(VerdictKind.WRONG)
        assertThat(strict.diacriticsOnly).isTrue()
    }

    @Test
    fun `stress marks typed by the user are ignored`() {
        assertThat(check("Ka\u0303va", "kava").kind).isEqualTo(VerdictKind.CORRECT)
    }

    @Test
    fun `one typo in the stem of a long word is tolerated`() {
        assertThat(check("Aš esu stdentas", "Aš esu studentas").kind).isEqualTo(VerdictKind.CORRECT_TYPO)
        assertThat(check("Aš esu stjudentas", "Aš esu studentas").kind).isEqualTo(VerdictKind.CORRECT_TYPO)
    }

    @Test
    fun `a typo in the last three letters is an ending mistake`() {
        assertThat(check("Aš esu studentos", "Aš esu studentas").kind).isEqualTo(VerdictKind.WRONG)
        assertThat(check("Aš esu studentass", "Aš esu studentas").kind).isEqualTo(VerdictKind.WRONG)
        assertThat(check("Vilniuja", "Vilniuje").kind).isEqualTo(VerdictKind.WRONG)
    }

    @Test
    fun `short words and two typos are not tolerated`() {
        assertThat(check("kova", "kava").kind).isEqualTo(VerdictKind.WRONG)
        assertThat(check("stdentos", "studentas").kind).isEqualTo(VerdictKind.WRONG)
        assertThat(check("Aš esa stdentas", "Aš esu studentas").kind).isEqualTo(VerdictKind.WRONG)
    }

    @Test
    fun `typos are off for cloze and drills`() {
        assertThat(check("stdentas", "studentas", typo = false).kind).isEqualTo(VerdictKind.WRONG)
    }

    @Test
    fun `soft mode tolerates a typo together with missing diacritics`() {
        assertThat(check("susipazynti", "susipažinti").kind).isEqualTo(VerdictKind.CORRECT_TYPO)
        assertThat(check("susipazynti", "susipažinti", strict = true).kind).isEqualTo(VerdictKind.WRONG)
        assertThat(check("susipažynti", "susipažinti", strict = true).kind).isEqualTo(VerdictKind.CORRECT_TYPO)
        // "senamiestyje": the y is inside the ending zone "yje", so it stays a mistake
        assertThat(check("senamiestije", "senamiestyje").kind).isEqualTo(VerdictKind.WRONG)
    }

    @Test
    fun `wrong answers report the closest accepted form`() {
        val verdict = check("Penki eura", "Penkis eurus.", "Penki eurai.")
        assertThat(verdict.kind).isEqualTo(VerdictKind.WRONG)
        assertThat(verdict.expected).isEqualTo("Penki eurai.")
    }

    @Test
    fun `russian answers fold yo`() {
        assertThat(check("Еще чаю", "Ещё чаю").kind).isEqualTo(VerdictKind.CORRECT)
    }

    @Test
    fun `tiles must be in order`() {
        val answers = listOf(listOf("Aš", "geriu", "kavą"), listOf("Geriu", "kavą"))
        assertThat(AnswerChecker.checkTiles(listOf("Aš", "geriu", "kavą"), answers).kind)
            .isEqualTo(VerdictKind.CORRECT)
        assertThat(AnswerChecker.checkTiles(listOf("Geriu", "kavą"), answers).kind).isEqualTo(VerdictKind.CORRECT)
        val wrong = AnswerChecker.checkTiles(listOf("kavą", "geriu", "Aš"), answers)
        assertThat(wrong.kind).isEqualTo(VerdictKind.WRONG)
        assertThat(wrong.expected).isEqualTo("Aš geriu kavą")
    }

    @Test
    fun `levenshtein distance`() {
        assertThat(AnswerChecker.levenshtein("kava", "kavą")).isEqualTo(1)
        assertThat(AnswerChecker.levenshtein("", "abc")).isEqualTo(3)
        assertThat(AnswerChecker.levenshtein("kitten", "sitting")).isEqualTo(3)
    }
}
