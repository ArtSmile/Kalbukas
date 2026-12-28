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
    fun `consecutive lines merge for both narrator and dialogue characters`() {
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

        assertThat(grouped).hasSize(5)

        val firstBlock = grouped[0]
        assertThat(firstBlock.speaker).isEqualTo("Pasakotojas")
        assertThat(firstBlock.isNarrator).isTrue()
        assertThat(firstBlock.lines.map { it.index }).containsExactly(0, 1).inOrder()
        assertThat(firstBlock.lines.map { it.value.id }).containsExactly("l1", "l2").inOrder()
        assertThat(firstBlock.key).isEqualTo("block-l1")

        val rutaBlock = grouped[1]
        assertThat(rutaBlock.speaker).isEqualTo("Rūta")
        assertThat(rutaBlock.isNarrator).isFalse()
        assertThat(rutaBlock.lines.map { it.index }).containsExactly(2, 3).inOrder()
        assertThat(rutaBlock.lines.map { it.value.id }).containsExactly("l3", "l4").inOrder()
        assertThat(rutaBlock.key).isEqualTo("block-l3")

        val middleBlock = grouped[2]
        assertThat(middleBlock.isNarrator).isTrue()
        assertThat(middleBlock.lines.map { it.index }).containsExactly(4, 5).inOrder()

        val jonasBlock = grouped[3]
        assertThat(jonasBlock.speaker).isEqualTo("Jonas")
        assertThat(jonasBlock.isNarrator).isFalse()
        assertThat(jonasBlock.lines.map { it.index }).containsExactly(6).inOrder()

        val endBlock = grouped[4]
        assertThat(endBlock.isNarrator).isTrue()
        assertThat(endBlock.lines.map { it.index }).containsExactly(7, 8).inOrder()
    }

    @Test
    fun `alternating speakers stay in separate blocks`() {
        val lines =
            listOf(
                line("l1", "Rūta"),
                line("l2", "Pasakotojas"),
                line("l3", "Rūta"),
            )

        val grouped = groupStoryLines(lines)

        assertThat(grouped).hasSize(3)
        assertThat(grouped[0].speaker).isEqualTo("Rūta")
        assertThat(grouped[0].isNarrator).isFalse()
        assertThat(grouped[0].lines).hasSize(1)

        assertThat(grouped[1].speaker).isEqualTo("Pasakotojas")
        assertThat(grouped[1].isNarrator).isTrue()
        assertThat(grouped[1].lines.single().index).isEqualTo(1)

        assertThat(grouped[2].speaker).isEqualTo("Rūta")
        assertThat(grouped[2].isNarrator).isFalse()
        assertThat(grouped[2].lines.single().index).isEqualTo(2)
    }
}
