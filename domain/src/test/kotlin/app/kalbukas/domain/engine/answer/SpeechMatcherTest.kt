package app.kalbukas.domain.engine.answer

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SpeechMatcherTest {
    @Test
    fun `exact and diacritic-folded matches pass and preserve display text`() {
        val stressed = "Lãbas rýtas, Líetuva!"
        val result = SpeechMatcher.evaluate(stressed, listOf("labas rytas lietuva"))

        assertThat(result.accepted).isTrue()
        assertThat(result.matchedCount).isEqualTo(3)
        assertThat(result.totalWords).isEqualTo(3)
        assertThat(result.score).isEqualTo(1f)
        assertThat(result.words.map { it.display }).containsExactly("Lãbas", "rýtas,", "Líetuva!").inOrder()
        assertThat(result.words.all { it.matched }).isTrue()
    }

    @Test
    fun `lithuanian numbers and inflected numerals match digits`() {
        val age = SpeechMatcher.evaluate("Man dvidešimt penkeri metai", listOf("man 25 metai"))
        assertThat(age.accepted).isTrue()
        assertThat(age.matchedCount).isEqualTo(4)
        assertThat(age.totalWords).isEqualTo(4)

        val genitive = SpeechMatcher.evaluate("Iki dviejų", listOf("iki 2"))
        assertThat(genitive.accepted).isTrue()
        assertThat(genitive.matchedCount).isEqualTo(2)
        assertThat(genitive.totalWords).isEqualTo(2)
    }

    @Test
    fun `clock times match spoken lithuanian hours and minutes`() {
        val exactHour = SpeechMatcher.evaluate("Susitiksime aštuonios", listOf("susitiksime 8:00"))
        assertThat(exactHour.accepted).isTrue()
        assertThat(exactHour.matchedCount).isEqualTo(2)

        val withMinutes = SpeechMatcher.evaluate("Keliuosi septynios trisdešimt", listOf("keliuosi 7:30"))
        assertThat(withMinutes.accepted).isTrue()
        assertThat(withMinutes.matchedCount).isEqualTo(3)
        assertThat(withMinutes.totalWords).isEqualTo(3)
    }

    @Test
    fun `split and merged compound words align correctly`() {
        val split = SpeechMatcher.evaluate("Aš nežinau", listOf("aš ne žinau"))
        assertThat(split.accepted).isTrue()
        assertThat(split.words.all { it.matched }).isTrue()

        val merged = SpeechMatcher.evaluate("Aš ne žinau", listOf("aš nežinau"))
        assertThat(merged.accepted).isTrue()
        assertThat(merged.words.all { it.matched }).isTrue()
    }

    @Test
    fun `fuzzy tolerance applies to longer words but rejects mismatched short words`() {
        // 1 edit on 5+ letter word allowed
        val medium = SpeechMatcher.evaluate("Labas rytas", listOf("labos rytas"))
        assertThat(medium.accepted).isTrue()

        // 2 edits on 8+ letter word allowed
        val long = SpeechMatcher.evaluate("Atsiprašau", listOf("atspirasau"))
        assertThat(long.accepted).isTrue()

        // Short words must match strictly
        val shortMismatch1 = SpeechMatcher.evaluate("Aš einu", listOf("iš einu"))
        assertThat(shortMismatch1.accepted).isFalse()
        assertThat(shortMismatch1.words.map { it.matched }).containsExactly(false, true).inOrder()

        val shortMismatch2 = SpeechMatcher.evaluate("Mano namas", listOf("mama namas"))
        assertThat(shortMismatch2.accepted).isFalse()
        assertThat(shortMismatch2.words.map { it.matched }).containsExactly(false, true).inOrder()
    }

    @Test
    fun `75 percent threshold boundaries`() {
        assertThat(SpeechMatcher.evaluate("Vienas", listOf("vienas")).accepted).isTrue()
        assertThat(SpeechMatcher.evaluate("Vienas", listOf("kita")).accepted).isFalse()

        assertThat(SpeechMatcher.evaluate("Aš einu", listOf("aš einu")).accepted).isTrue()
        assertThat(SpeechMatcher.evaluate("Aš einu", listOf("aš kita")).accepted).isFalse()

        assertThat(SpeechMatcher.evaluate("Aš einu namo", listOf("aš einu namo")).accepted).isTrue()
        assertThat(SpeechMatcher.evaluate("Aš einu namo", listOf("aš einu kita")).accepted).isFalse()

        val threeOfFour = SpeechMatcher.evaluate("Aš šiandien einu namo", listOf("aš šiandien einu kažkur"))
        assertThat(threeOfFour.matchedCount).isEqualTo(3)
        assertThat(threeOfFour.totalWords).isEqualTo(4)
        assertThat(threeOfFour.accepted).isTrue()

        val twoOfFour = SpeechMatcher.evaluate("Aš šiandien einu namo", listOf("aš šiandien kažkas kita"))
        assertThat(twoOfFour.matchedCount).isEqualTo(2)
        assertThat(twoOfFour.totalWords).isEqualTo(4)
        assertThat(twoOfFour.accepted).isFalse()
    }

    @Test
    fun `picks highest scoring alternative and flags exact unmatched words`() {
        val result =
            SpeechMatcher.evaluate(
                "Aš noriu kavos su pienu",
                listOf(
                    "aš kažkas arbatos su vandeniu",
                    "aš noriu kavos be pieno",
                ),
            )

        assertThat(result.bestAlternative).isEqualTo("aš noriu kavos be pieno")
        assertThat(result.matchedCount).isEqualTo(3)
        assertThat(result.totalWords).isEqualTo(5)
        assertThat(result.accepted).isFalse()
        assertThat(result.words.map { it.matched })
            .containsExactly(true, true, true, false, false)
            .inOrder()
    }

    @Test
    fun `handles empty alternatives and pure punctuation chunks`() {
        val empty = SpeechMatcher.evaluate("Labas — drauge", emptyList())
        assertThat(empty.accepted).isFalse()
        assertThat(empty.totalWords).isEqualTo(2)
        assertThat(empty.matchedCount).isEqualTo(0)
        assertThat(empty.words.map { it.scorable }).containsExactly(true, false, true).inOrder()
        assertThat(empty.words[1].matched).isTrue()

        val blank = SpeechMatcher.evaluate("Labas — drauge", listOf("   "))
        assertThat(blank.accepted).isFalse()
        assertThat(blank.matchedCount).isEqualTo(0)
        assertThat(blank.words[1].scorable).isFalse()

        val matchedWithDash = SpeechMatcher.evaluate("Labas — drauge", listOf("labas drauge"))
        assertThat(matchedWithDash.accepted).isTrue()
        assertThat(matchedWithDash.totalWords).isEqualTo(2)
        assertThat(matchedWithDash.matchedCount).isEqualTo(2)
    }
}
