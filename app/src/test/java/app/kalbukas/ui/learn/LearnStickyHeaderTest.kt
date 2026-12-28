package app.kalbukas.ui.learn

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LearnStickyHeaderTest {
    private val headerIndices = intArrayOf(1, 6, 11)
    private val compactHeight = 72
    private val headerPad = 14
    private val fadeRange = 32

    @Test
    fun `returns null while top section or full unit header covers the top`() {
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 0,
                visibleItems = listOf(VisibleItemSnapshot(index = 0, offset = 0, size = 180)),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            ),
        ).isNull()

        // Full unit header bottom is 200 - 14 = 186 >= 72 + 32 = 104 -> stay hidden.
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = 0, size = 200)),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            ),
        ).isNull()
    }

    @Test
    fun `fades in smoothly and pins at top across lessons of the active unit`() {
        // cardBottom = -98 + 200 - 14 = 88 -> halfway between enterStart (104) and compactHeight (72)
        val fading =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = -98, size = 200)),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            )
        assertThat(fading).isEqualTo(StickyUnitPlacement(unitIndex = 0, translationYPx = 0f, alpha = 0.5f))

        // Scrolled into lesson 3 of unit 1; unit 1 header is off-screen, unit 2 header not visible yet.
        val pinned =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 3,
                visibleItems = listOf(VisibleItemSnapshot(index = 3, offset = -20, size = 120)),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            )
        assertThat(pinned).isEqualTo(StickyUnitPlacement(unitIndex = 0, translationYPx = 0f, alpha = 1f))
    }

    @Test
    fun `pushes upward when next unit header approaches and hands off cleanly`() {
        // Next unit header (index 6) is at offset 50 < 72 -> push current sticky header up by -22px.
        val pushing =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 4,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 4, offset = -80, size = 120),
                        VisibleItemSnapshot(index = 6, offset = 50, size = 200),
                    ),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            )
        assertThat(pushing).isEqualTo(StickyUnitPlacement(unitIndex = 0, translationYPx = -22f, alpha = 1f))

        // Once unit 2 becomes the first visible item and scrolls past its full header, it pins cleanly.
        val unit2Pinned =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 7,
                visibleItems = listOf(VisibleItemSnapshot(index = 7, offset = -10, size = 120)),
                compactHeightPx = compactHeight,
                headerVerticalPadPx = headerPad,
                crossfadeRangePx = fadeRange,
            )
        assertThat(unit2Pinned).isEqualTo(StickyUnitPlacement(unitIndex = 1, translationYPx = 0f, alpha = 1f))
    }

    @Test
    fun `empty units or non-positive height returns null`() {
        assertThat(resolveStickyUnitHeader(intArrayOf(), 0, emptyList(), compactHeight, headerPad, fadeRange)).isNull()
        assertThat(resolveStickyUnitHeader(headerIndices, 2, emptyList(), 0, headerPad, fadeRange)).isNull()
    }
}
