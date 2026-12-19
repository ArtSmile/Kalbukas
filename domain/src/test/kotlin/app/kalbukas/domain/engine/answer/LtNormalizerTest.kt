package app.kalbukas.domain.engine.answer

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class LtNormalizerTest {
    @Test
    fun `lowercases, drops punctuation and collapses spaces`() {
        assertThat(LtNormalizer.normalize("  Labas,   RYTAS! ")).isEqualTo("labas rytas")
        assertThat(LtNormalizer.normalize("„Ačiū“ — labai.")).isEqualTo("ačiū labai")
    }

    @Test
    fun `removes stress marks but keeps Lithuanian letters`() {
        // a + combining acute, e + combining tilde, ū + combining grave
        val stressed = "Kava\u0301 se\u0303ka ačiū\u0300"
        assertThat(LtNormalizer.normalize(stressed)).isEqualTo("kava seka ačiū")
        assertThat(LtNormalizer.normalize("ĄČĘĖĮŠŲŪŽ")).isEqualTo("ąčęėįšųūž")
    }

    @Test
    fun `decomposed input is composed`() {
        val decomposed = "s\u030Ca" // s + combining caron
        assertThat(LtNormalizer.normalize(decomposed)).isEqualTo("ša")
    }

    @Test
    fun `folds diacritics and Russian yo`() {
        assertThat(LtNormalizer.foldDiacritics("ąčęėįšųūž")).isEqualTo("aceeisuuz")
        assertThat(LtNormalizer.normalize("Ёлка")).isEqualTo("елка")
    }

    @Test
    fun `collapses unicode whitespace and punctuation`() {
        assertThat(LtNormalizer.normalize("\u00A0Labas,\u00A0\t\nrytas!\u202F")).isEqualTo("labas rytas")
        assertThat(LtNormalizer.normalize("  — , !  ")).isEmpty()
    }
}
