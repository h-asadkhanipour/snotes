package app.snotes

import java.math.BigInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardFieldsTest {

    private fun shebaWithCheck(bban: String): String {
        val n = BigInteger(bban + "182700").mod(BigInteger.valueOf(97)).toInt()
        return "IR%02d%s".format(98 - n, bban)
    }

    @Test
    fun joinThenSplitRoundTrips() {
        val data = CardData("1234567890123456", "ALI REZAEI", "05/28", "123", "IR062960000000100324200001", "0123456789", "Melli")
        val body = joinCardData(data, "my note\nsecond line")
        assertTrue(body.startsWith("Card: 1234 5678 9012 3456\nOwner: ALI REZAEI\nExpiry: 05/28\nCVV2: 123\n"))
        val s = splitCardData(body)
        assertEquals(data, s.data)
        assertEquals("my note\nsecond line", s.rest)
    }

    @Test
    fun oldBodyWithOnlyCardLineStillOpens() {
        val s = splitCardData("Card: 1234 5678 9012 3456\nhello")
        assertEquals("1234567890123456", s.data.number)
        assertEquals("", s.data.owner)
        assertEquals("hello", s.rest)
    }

    @Test
    fun textWithoutCardLineIsUntouched() {
        val body = "Owner: not a card\nsome text"
        val s = splitCardData(body)
        assertTrue(s.data.isEmpty())
        assertEquals(body, s.rest)
    }

    @Test
    fun blockEndsAtTheFirstOtherLine() {
        val s = splitCardData("Card: 1111\nOwner: A B\nfree text\nBank: not part of the block")
        assertEquals("A B", s.data.owner)
        assertEquals("", s.data.bank)
        assertEquals("free text\nBank: not part of the block", s.rest)
    }

    @Test
    fun emptyDataLeavesBodyUnchanged() {
        assertEquals("note", joinCardData(CardData(), "note"))
    }

    @Test
    fun onlyOwnerStillWritesTheCardLine() {
        val body = joinCardData(CardData(owner = "ALI"), "x")
        assertEquals("Card:\nOwner: ALI\nx", body)
        assertEquals("ALI", splitCardData(body).data.owner)
    }

    @Test
    fun luhn() {
        assertTrue(isValidLuhn("4111111111111111"))
        assertFalse(isValidLuhn("4111111111111112"))
        assertFalse(isValidLuhn("abc"))
        assertFalse(isValidLuhn(""))
    }

    @Test
    fun shebaChecksum() {
        val good = shebaWithCheck("2960000000100324200001")
        assertTrue(isValidSheba(good))
        assertTrue(isValidSheba(good.substring(0, 4) + " " + good.substring(4)))
        assertTrue(isValidSheba(good.removePrefix("IR")))
        val bad = good.substring(0, good.length - 1) + (if (good.last() == '9') '0' else good.last() + 1)
        assertFalse(isValidSheba(bad))
        assertFalse(isValidSheba("IR12"))
    }

    @Test
    fun shebaNormalizing() {
        assertEquals("IR062960000000100324200001", shebaNormalized("ir06 2960 0000 0010 0324 2000 01"))
        assertEquals("IR12", shebaNormalized("\u06F1\u06F2").let { "IR$it" })
    }

    @Test
    fun expiryForms() {
        assertEquals("05/28", normalizeExpiry("05/28"))
        assertEquals("05/28", normalizeExpiry("5/2028"))
        assertEquals("05/28", normalizeExpiry("\u06F0\u06F5/\u06F2\u06F8"))
        assertNull(normalizeExpiry("13/28"))
        assertNull(normalizeExpiry("0528"))
    }
}
