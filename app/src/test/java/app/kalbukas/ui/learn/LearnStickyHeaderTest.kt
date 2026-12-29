package app.kalbukas.ui.learn

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LearnStickyHeaderTest {
    private val headerIndices = intArrayOf(2, 7, 12)
    private val compactHeight = 76

    @Test
    fun `returns null while top hero and banners are still visible above the first unit`() {
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 0,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 0, offset = 0, size = 280),
                        VisibleItemSnapshot(index = 1, offset = 280, size = 80),
                        VisibleItemSnapshot(index = 2, offset = 360, size = 212),
                    ),
                compactHeightForUnit = { compactHeight },
            ),
        ).isNull()
    }

    @Test
    fun `engages immediately at zero collapse fraction and compacts 1 to 1 with scroll`() {
        val headerSize = 212 // collapse range = 212 - 76 = 136

        val start =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = 0, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(start).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0f, translationYPx = 0f))

        val quarter =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = -34, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(quarter).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0.25f, translationYPx = 0f))

        val half =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = -68, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(half).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0.5f, translationYPx = 0f))

        val full =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = -136, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(full).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = 0f))

        val offscreen =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 4,
                visibleItems = listOf(VisibleItemSnapshot(index = 4, offset = -20, size = 120)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(offscreen).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = 0f))
    }

    @Test
    fun `respects status bar anchor and caps collapse range`() {
        val anchorTop = 40
        val maxRange = 100
        val headerSize = 240

        val beforeAnchor =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 1, offset = -10, size = 60),
                        VisibleItemSnapshot(index = 2, offset = 50, size = headerSize),
                    ),
                compactHeightForUnit = { compactHeight },
                anchorTopPx = anchorTop,
                maxCollapseRangePx = maxRange,
            )
        assertThat(beforeAnchor).isNull()

        val atAnchor =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 1, offset = -20, size = 60),
                        VisibleItemSnapshot(index = 2, offset = 40, size = headerSize),
                    ),
                compactHeightForUnit = { compactHeight },
                anchorTopPx = anchorTop,
                maxCollapseRangePx = maxRange,
            )
        assertThat(atAnchor).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0f, translationYPx = 40f))

        val half =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = -10, size = headerSize)),
                compactHeightForUnit = { compactHeight },
                anchorTopPx = anchorTop,
                maxCollapseRangePx = maxRange,
            )
        assertThat(half).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0.5f, translationYPx = 20f))

        val full =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 2,
                visibleItems = listOf(VisibleItemSnapshot(index = 2, offset = -60, size = headerSize)),
                compactHeightForUnit = { compactHeight },
                anchorTopPx = anchorTop,
                maxCollapseRangePx = maxRange,
            )
        assertThat(full).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = 0f))
    }

    @Test
    fun `pushes upward when next unit arrives and hands off cleanly using unit-specific height`() {
        val pushing =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 5,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 5, offset = -80, size = 120),
                        VisibleItemSnapshot(index = 7, offset = 40, size = 200),
                    ),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(pushing).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = -36f))

        val unit2Start =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 7,
                visibleItems = listOf(VisibleItemSnapshot(index = 7, offset = 0, size = 220)),
                compactHeightForUnit = { idx -> if (idx == 1) 92 else 76 },
            )
        assertThat(unit2Start).isEqualTo(StickyUnitPlacement(unitIndex = 1, collapseFraction = 0f, translationYPx = 0f))

        // Unit 2 collapse range = 220 - 92 = 128; offset = -64 -> 0.5f.
        val unit2Half =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 7,
                visibleItems = listOf(VisibleItemSnapshot(index = 7, offset = -64, size = 220)),
                compactHeightForUnit = { idx -> if (idx == 1) 92 else 76 },
            )
        assertThat(
            unit2Half,
        ).isEqualTo(StickyUnitPlacement(unitIndex = 1, collapseFraction = 0.5f, translationYPx = 0f))
    }

    @Test
    fun `empty units or non-positive height returns null`() {
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = intArrayOf(),
                firstVisibleItemIndex = 0,
                visibleItems = emptyList(),
                compactHeightForUnit = { compactHeight },
            ),
        ).isNull()
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 3,
                visibleItems = emptyList(),
                compactHeightForUnit = { 0 },
            ),
        ).isNull()
    }
}
