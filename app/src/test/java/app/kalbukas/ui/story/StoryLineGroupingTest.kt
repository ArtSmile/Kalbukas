package app.kalbukas.ui.story

import app.kalbukas.domain.model.StoryLine
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StoryLineGroupingTest {
    private fun line(
        id: String,
        speaker: String,
    ) = StoryLine(id = id, speaker = speaker, lt = id, ru = id, tokens = emptyList())

    @Test
    fun `empty list returns empty list`() {
        assertThat(groupStoryLines(emptyList())).isEmpty()
    }

    @Test
    fun `consecutive narrator lines merge across start middle and end`() {
        val lines =
            listOf(
                line("l1", "Pasakotojas"),
                line("l2", "Pasakotojas"),
                line("l3", "Rūta"),
                line("l4", "Rūta"),
                line("l5", "Pasakotojas"),
                line("l6", "Pasakotojas"),
                line("l7", "Jonas"),
                line("l8", "Pasakotojas"),
                line("l9", "Pasakotojas"),
            )

        val grouped = groupStoryLines(lines)

        assertThat(grouped).hasSize(6)

        val firstBlock = grouped[0] as StoryDisplayItem.NarratorBlock
        assertThat(firstBlock.lines.map { it.index }).containsExactly(0, 1).inOrder()
        assertThat(firstBlock.lines.map { it.value.id }).containsExactly("l1", "l2").inOrder()
        assertThat(firstBlock.key).isEqualTo("narrator-l1")

        val rutaFirst = grouped[1] as StoryDisplayItem.DialogueLine
        assertThat(rutaFirst.index).isEqualTo(2)
        assertThat(rutaFirst.showSpeaker).isTrue()

        val rutaSecond = grouped[2] as StoryDisplayItem.DialogueLine
        assertThat(rutaSecond.index).isEqualTo(3)
        assertThat(rutaSecond.showSpeaker).isFalse()

        val middleBlock = grouped[3] as StoryDisplayItem.NarratorBlock
        assertThat(middleBlock.lines.map { it.index }).containsExactly(4, 5).inOrder()

        val jonas = grouped[4] as StoryDisplayItem.DialogueLine
        assertThat(jonas.index).isEqualTo(6)
        assertThat(jonas.showSpeaker).isTrue()

        val endBlock = grouped[5] as StoryDisplayItem.NarratorBlock
        assertThat(endBlock.lines.map { it.index }).containsExactly(7, 8).inOrder()
    }

    @Test
    fun `single narrator line becomes one-line block and next speaker header shows`() {
        val lines =
            listOf(
                line("l1", "Rūta"),
                line("l2", "Pasakotojas"),
                line("l3", "Rūta"),
            )

        val grouped = groupStoryLines(lines)

        assertThat(grouped).hasSize(3)
        assertThat((grouped[0] as StoryDisplayItem.DialogueLine).showSpeaker).isTrue()
        val narrator = grouped[1] as StoryDisplayItem.NarratorBlock
        assertThat(narrator.lines).hasSize(1)
        assertThat(narrator.lines.single().index).isEqualTo(1)
        assertThat((grouped[2] as StoryDisplayItem.DialogueLine).showSpeaker).isTrue()
    }
}
