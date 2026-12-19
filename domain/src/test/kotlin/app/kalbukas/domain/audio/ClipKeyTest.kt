package app.kalbukas.domain.audio

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class ClipKeyTest {
    @Test
    fun `key is 16 lowercase hex digits and ignores outer and repeated spaces`() {
        val key = ClipKey.of("Labas rytas!")
        assertThat(key).matches("[0-9a-f]{16}")
        assertThat(ClipKey.of("  Labas \t rytas!\n")).isEqualTo(key)
        assertThat(ClipKey.of("labas rytas!")).isNotEqualTo(key)
    }

    @Test
    fun `matches the keys written by tools audio render py`() {
        assertThat(ClipKey.of("Labas rytas!")).isEqualTo("7ec518ca7cca242c")
        assertThat(ClipKey.of("A\u0063\u030Ciu\u0304")).isEqualTo("c6f56c4a51c5f528")
    }

    @Test
    fun `decomposed and composed text give the same key`() {
        assertThat(ClipKey.of("Ac\u030Ciu\u0304")).isEqualTo(ClipKey.of("Ačiū"))
    }

    @Test
    fun `path is sharded by the first two digits`() {
        assertThat(ClipKey.path("ab12cd34ef567890")).isEqualTo("clips/ab/ab12cd34ef567890.ogg")
    }

    @Test
    fun `collapses unicode whitespace identically to spaces`() {
        val expected = ClipKey.of("Labas rytas!")
        assertThat(ClipKey.of("\u00A0Labas\u00A0\u2007\u202F\t\n\rrytas!\u00A0")).isEqualTo(expected)
        assertThat(ClipKey.normalize("   \u00A0\t ")).isEmpty()
    }

    @Test
    fun `non-default voice hashes separately from default voice`() {
        val ingute = ClipKey.of("Labas rytas!")
        val reginute = ClipKey.of("Labas rytas!", StoryVoices.REGINUTE)
        val narrator = ClipKey.of("Labas rytas!", StoryVoices.NARRATOR)
        assertThat(ClipKey.of("Labas rytas!", StoryVoices.DEFAULT)).isEqualTo(ingute)
        assertThat(reginute).isNotEqualTo(ingute)
        assertThat(narrator).isNotEqualTo(ingute)
        assertThat(narrator).isNotEqualTo(reginute)
        assertThat(reginute).matches("[0-9a-f]{16}")
    }

    @Test
    fun `story speaker roles map to distinct voices`() {
        assertThat(StoryVoices.voiceForSpeaker("Pasakotojas")).isEqualTo(StoryVoices.NARRATOR)
        assertThat(StoryVoices.voiceForSpeaker("Padavėja")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Pardavėja")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Praeivė")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Mama")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Vadovė")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Gydytoja")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Mokytoja")).isEqualTo(StoryVoices.REGINUTE)
        assertThat(StoryVoices.voiceForSpeaker("Turistas")).isEqualTo(StoryVoices.MALE_YOUNG)
        assertThat(StoryVoices.voiceForSpeaker("Brolis")).isEqualTo(StoryVoices.MALE_YOUNG)
        assertThat(StoryVoices.voiceForSpeaker("Tomas")).isEqualTo(StoryVoices.MALE_YOUNG)
        assertThat(StoryVoices.voiceForSpeaker("Rūta")).isEqualTo(StoryVoices.DEFAULT)
    }
}
