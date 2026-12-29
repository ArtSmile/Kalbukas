package app.kalbukas.ui.learn

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LearnStickyHeaderTest {
    private val headerIndices = intArrayOf(1, 6, 11)
    private val compactHeight = 76

    @Test
    fun `returns null while top section is still visible above the first unit`() {
        assertThat(
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 0,
                visibleItems = listOf(VisibleItemSnapshot(index = 0, offset = 0, size = 180)),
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
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = 0, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(start).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0f, translationYPx = 0f))

        val quarter =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = -34, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(quarter).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0.25f, translationYPx = 0f))

        val half =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = -68, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(half).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0.5f, translationYPx = 0f))

        val full =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 1,
                visibleItems = listOf(VisibleItemSnapshot(index = 1, offset = -136, size = headerSize)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(full).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = 0f))

        val offscreen =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 3,
                visibleItems = listOf(VisibleItemSnapshot(index = 3, offset = -20, size = 120)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(offscreen).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = 0f))
    }

    @Test
    fun `pushes upward when next unit arrives and hands off cleanly using unit-specific height`() {
        val pushing =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 4,
                visibleItems =
                    listOf(
                        VisibleItemSnapshot(index = 4, offset = -80, size = 120),
                        VisibleItemSnapshot(index = 6, offset = 40, size = 200),
                    ),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(pushing).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 1f, translationYPx = -36f))

        val unit2Start =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 6,
                visibleItems = listOf(VisibleItemSnapshot(index = 6, offset = 0, size = 220)),
                compactHeightForUnit = { idx -> if (idx == 1) 92 else 76 },
            )
        assertThat(unit2Start).isEqualTo(StickyUnitPlacement(unitIndex = 1, collapseFraction = 0f, translationYPx = 0f))

        // Unit 2 collapse range = 220 - 92 = 128; offset = -64 -> 0.5f.
        val unit2Half =
            resolveStickyUnitHeader(
                unitHeaderIndices = headerIndices,
                firstVisibleItemIndex = 6,
                visibleItems = listOf(VisibleItemSnapshot(index = 6, offset = -64, size = 220)),
                compactHeightForUnit = { idx -> if (idx == 1) 92 else 76 },
            )
        assertThat(
            unit2Half,
        ).isEqualTo(StickyUnitPlacement(unitIndex = 1, collapseFraction = 0.5f, translationYPx = 0f))
    }

    @Test
    fun `empty units or non-positive height returns null`() {
        assertThat(resolveStickyUnitHeader(intArrayOf(), 0, emptyList()) { compactHeight }).isNull()
        assertThat(resolveStickyUnitHeader(headerIndices, 2, emptyList()) { 0 }).isNull()
    }

    @Test
    fun `first unit at index zero engages immediately at full expanded stage`() {
        val indices = intArrayOf(0, 6, 12)
        val placement =
            resolveStickyUnitHeader(
                unitHeaderIndices = indices,
                firstVisibleItemIndex = 0,
                visibleItems = listOf(VisibleItemSnapshot(index = 0, offset = 0, size = 210)),
                compactHeightForUnit = { compactHeight },
            )
        assertThat(placement).isEqualTo(StickyUnitPlacement(unitIndex = 0, collapseFraction = 0f, translationYPx = 0f))
    }
}
