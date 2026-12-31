package app.kalbukas.ui.lesson.exercises

import org.junit.Assert.assertEquals
import org.junit.Test

class TilesFormattingTest {
    @Test
    fun bankTilesAreAlwaysLowercaseForLithuanianAndRussian() {
        assertEquals("aš", formatBankTile("Aš"))
        assertEquals("į", formatBankTile("Į"))
        assertEquals("lietuvoje", formatBankTile("Lietuvoje"))
        assertEquals("šiandien", formatBankTile("Šiandien"))
        assertEquals("ūkininkas", formatBankTile("Ūkininkas"))
        assertEquals("привет", formatBankTile("Привет"))
        assertEquals("я", formatBankTile("Я"))
        assertEquals("добрый", formatBankTile("Добрый"))
        assertEquals("", formatBankTile(""))
    }

    @Test
    fun firstPlacedTileIsCapitalizedRegardlessOfOriginalCase() {
        assertEquals("Aš", formatPlacedTile("Aš", isFirst = true))
        assertEquals("Į", formatPlacedTile("į", isFirst = true))
        assertEquals("Lietuvoje", formatPlacedTile("lietuvoje", isFirst = true))
        assertEquals("Šiandien", formatPlacedTile("šiandien", isFirst = true))
        assertEquals("Ūkininkas", formatPlacedTile("ūkininkas", isFirst = true))
        assertEquals("Привет", formatPlacedTile("привет", isFirst = true))
        assertEquals("Я", formatPlacedTile("я", isFirst = true))
        assertEquals("Добрый", formatPlacedTile("Добрый", isFirst = true))
        assertEquals("", formatPlacedTile("", isFirst = true))
    }

    @Test
    fun nonFirstPlacedTilesStayLowercase() {
        assertEquals("aš", formatPlacedTile("Aš", isFirst = false))
        assertEquals("į", formatPlacedTile("Į", isFirst = false))
        assertEquals("lietuvoje", formatPlacedTile("Lietuvoje", isFirst = false))
        assertEquals("šiandien", formatPlacedTile("Šiandien", isFirst = false))
        assertEquals("ūkininkas", formatPlacedTile("Ūkininkas", isFirst = false))
        assertEquals("привет", formatPlacedTile("Привет", isFirst = false))
        assertEquals("я", formatPlacedTile("Я", isFirst = false))
        assertEquals("добрый", formatPlacedTile("Добрый", isFirst = false))
        assertEquals("", formatPlacedTile("", isFirst = false))
    }
}
