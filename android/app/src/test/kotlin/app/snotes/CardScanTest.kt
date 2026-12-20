package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardScanTest {

    @Test
    fun normalCard() {
        val r = parseCardText("BANK MELLI\n4111 1111 1111 1111\n05/28\nALI REZAEI\nCVV2: 123")
        assertEquals("4111111111111111", r.number)
        assertEquals("05/28", r.expiry)
        assertEquals("123", r.cvv)
        assertEquals("ALI REZAEI", r.owner)
    }

    @Test
    fun dashedDigitsAreRead() {
        assertEquals("4111111111111111", parseCardText("4111-1111-1111-1111").number)
    }

    @Test
    fun nothingUsefulGivesEmptyResult() {
        assertTrue(parseCardText("hello world 12").isEmpty())
        assertTrue(parseCardText("").isEmpty())
    }

    @Test
    fun theNumberThatPassesLuhnIsPreferred() {
        val r = parseCardText("1234 5678 9012 3456\n4111 1111 1111 1111")
        assertEquals("4111111111111111", r.number)
    }

    @Test
    fun cvvNeedsALabel() {
        assertEquals("", parseCardText("4111 1111 1111 1111\n123").cvv)
        assertEquals("4567", parseCardText("CVV 4567").cvv)
        assertEquals("321", parseCardText("cvv2 321").cvv)
    }

    @Test
    fun expiryWithFourDigitYear() {
        assertEquals("12/30", parseCardText("VALID THRU 12/2030").expiry)
    }

    @Test
    fun shebaIsReadAndNotMistakenForTheNumber() {
        val r = parseCardText("IR06 2960 0000 0010 0324 2000 01")
        assertEquals("IR062960000000100324200001", r.sheba)
        assertEquals("", r.number)
    }

    @Test
    fun ownerOnlyWhenExactlyOneNameLine() {
        assertEquals("", parseCardText("ALI REZAEI\nSARA KARIMI").owner)
        assertEquals("", parseCardText("BANK MELLI\nVISA CLASSIC").owner)
    }

    @Test
    fun mergeKeepsTypedFields() {
        val scan = ScanResult(number = "4111111111111111", expiry = "05/28", cvv = "123", owner = "SCAN NAME")
        val merged = scan.mergeInto(CardData(owner = "TYPED NAME", expiry = "01/30"))
        assertEquals("4111111111111111", merged.number)
        assertEquals("TYPED NAME", merged.owner)
        assertEquals("01/30", merged.expiry)
        assertEquals("123", merged.cvv)
    }
}
