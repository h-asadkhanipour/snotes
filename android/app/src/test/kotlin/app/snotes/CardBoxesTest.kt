package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Test

class CardBoxesTest {

    @Test
    fun splitIntoBoxesPadsToFour() {
        assertEquals(listOf("1234", "5678", "9012", "3456"), splitIntoBoxes("1234567890123456"))
        assertEquals(listOf("1234", "56", "", ""), splitIntoBoxes("123456"))
        assertEquals(listOf("", "", "", ""), splitIntoBoxes(""))
    }

    @Test
    fun splitIntoBoxesConvertsPersianDigitsAndCuts() {
        assertEquals(
            listOf("1234", "5678", "9012", "3456"),
            splitIntoBoxes("\u06F1\u06F2\u06F3\u06F4 5678 9012 3456 99"),
        )
    }

    @Test
    fun pasteIntoTheFirstBoxSpreads() {
        val r = spreadFrom(listOf("", "", "", ""), 0, "1234567890123456")
        assertEquals(listOf("1234", "5678", "9012", "3456"), r)
    }

    @Test
    fun overflowKeepsEarlierBoxes() {
        val r = spreadFrom(listOf("1111", "22", "", ""), 1, "22345")
        assertEquals(listOf("1111", "2234", "5", ""), r)
    }

    @Test
    fun spreadCannotPassTheLastBox() {
        val r = spreadFrom(listOf("1111", "2222", "3333", ""), 3, "123456")
        assertEquals(listOf("1111", "2222", "3333", "1234"), r)
    }
}
