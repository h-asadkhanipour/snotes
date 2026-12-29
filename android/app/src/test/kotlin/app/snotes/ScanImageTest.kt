package app.snotes

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanImageTest {

    @Test
    fun grayscaleOfBlackWhiteAndGray() {
        val out = grayscale(intArrayOf(0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFF808080.toInt()))
        assertArrayEquals(intArrayOf(0, 255, 128), out)
    }

    @Test
    fun grayscaleWeightsGreenMoreThanRed() {
        val red = grayscale(intArrayOf(0xFFFF0000.toInt()))[0]
        val green = grayscale(intArrayOf(0xFF00FF00.toInt()))[0]
        assertEquals(true, green > red)
    }

    @Test
    fun stretchContrastUsesTheWholeRange() {
        val gray = IntArray(200) { if (it < 100) 100 else 200 }
        val out = stretchContrast(gray)
        assertEquals(0, out.min())
        assertEquals(255, out.max())
        assertEquals(0, out[0])
        assertEquals(255, out[199])
    }

    @Test
    fun stretchContrastKeepsAFlatImage() {
        val flat = IntArray(10) { 50 }
        assertArrayEquals(flat, stretchContrast(flat))
    }

    @Test
    fun invertFlipsValues() {
        assertArrayEquals(intArrayOf(255, 155, 0), invert(intArrayOf(0, 100, 255)))
    }

    @Test
    fun adaptiveThresholdFindsADarkDigitOnALightCard() {
        val gray = IntArray(81) { 200 }
        gray[4 * 9 + 4] = 20
        val out = adaptiveThreshold(gray, 9, 9, 3, 10)
        for (i in out.indices) assertEquals(if (i == 40) 0 else 255, out[i])
    }

    @Test
    fun adaptiveThresholdNeedsAnInvertedImageForLightOnDark() {
        val gray = IntArray(81) { 30 }
        gray[40] = 230
        val plain = adaptiveThreshold(gray, 9, 9, 3, 10)
        assertEquals(255, plain[40])
        val flipped = adaptiveThreshold(invert(gray), 9, 9, 3, 10)
        assertEquals(0, flipped[40])
        assertEquals(255, flipped[0])
    }

    @Test
    fun unionBoxAddsAMargin() {
        val lines = listOf(OcrLine("a", 100, 50, 300, 80), OcrLine("b", 120, 200, 400, 230))
        assertArrayEquals(intArrayOf(70, 32, 430, 248), unionBox(lines, 1000, 500, 0.1))
    }

    @Test
    fun unionBoxIsClampedToTheImage() {
        val lines = listOf(OcrLine("a", 5, 3, 100, 40))
        assertArrayEquals(intArrayOf(0, 0, 109, 43), unionBox(lines, 1000, 500, 0.1))
        assertArrayEquals(intArrayOf(0, 0, 100, 40), unionBox(lines, 100, 40, 0.1))
    }

    @Test
    fun unionBoxOfNoLinesIsNull() {
        assertNull(unionBox(emptyList(), 100, 100, 0.05))
    }
}
