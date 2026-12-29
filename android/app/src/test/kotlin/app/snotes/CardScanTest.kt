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
        assertTrue(parseCardText("x 12 y 7").isEmpty())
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

    private fun persian(s: String) = s.map { if (it in '0'..'9') '\u06F0' + (it - '0') else it }.joinToString("")

    private fun arabicIndic(s: String) = s.map { if (it in '0'..'9') '\u0660' + (it - '0') else it }.joinToString("")

    @Test
    fun latinDigitsMapsBothScripts() {
        assertEquals("0123456789", latinDigits(persian("0123456789")))
        assertEquals("0123456789", latinDigits(arabicIndic("0123456789")))
        assertEquals("AB 12", latinDigits("AB 12"))
    }

    @Test
    fun persianDigitsAreRead() {
        val r = parseCardText(persian("4111 1111 1111 1111\n05/28\nIR06 2960 0000 0010 0324 2000 01\nCVV2: 123"))
        assertEquals("4111111111111111", r.number)
        assertEquals("05/28", r.expiry)
        assertEquals("IR062960000000100324200001", r.sheba)
        assertEquals("123", r.cvv)
    }

    @Test
    fun arabicIndicDigitsAreRead() {
        val r = parseCardText(arabicIndic("4111 1111 1111 1111\n12/2030"))
        assertEquals("4111111111111111", r.number)
        assertEquals("12/30", r.expiry)
    }

    @Test
    fun mixedDigitScriptsInOneNumber() {
        val text = "4111 " + persian("1111") + " 1111 " + arabicIndic("1111")
        assertEquals("4111111111111111", parseCardText(text).number)
    }

    @Test
    fun lookAlikeLettersInsideTheNumberAreMapped() {
        assertEquals("4111111111111111", parseCardText("4I11 1111 1111 111l").number)
    }

    @Test
    fun lookAlikeLettersInANameAreNotChanged() {
        val r = parseCardText("BOSS ALI\n4111 1111 1111 1111")
        assertEquals("4111111111111111", r.number)
        assertEquals("BOSS ALI", r.owner)
    }

    @Test
    fun groupsOfFourOnSeparateLines() {
        assertEquals("4111111111111111", parseCardText("4111\n1111\n1111\n1111").number)
    }

    @Test
    fun firstOfTwoValidNumbersWins() {
        assertEquals("5500000000000004", parseCardText("5500 0000 0000 0004\n4111 1111 1111 1111").number)
    }

    @Test
    fun invalidNumberIsStillUsedWhenNothingElseExists() {
        assertEquals("1234567890123456", parseCardText("1234 5678 9012 3456").number)
    }

    @Test
    fun orderLinesJoinsRowsLeftToRight() {
        val lines = listOf(
            OcrLine("5678", 120, 10, 200, 30),
            OcrLine("1234", 10, 12, 100, 32),
            OcrLine("ALI", 10, 60, 100, 80),
        )
        assertEquals("1234 5678\nALI", orderLines(lines))
    }

    @Test
    fun orderLinesOfNothingIsEmpty() {
        assertEquals("", orderLines(emptyList()))
    }

    @Test
    fun ownerWithPunctuationAndDoubleSpaces() {
        assertEquals("ALI REZAEI", parseCardText("ALI  REZAEI,").owner)
        assertEquals("ALI REZAEI", parseCardText("Ali Rezaei.").owner)
    }

    @Test
    fun ownerAfterTheNumberBeatsANameBefore() {
        assertEquals("ALI REZAEI", parseCardText("SARA KARIMI\n4111 1111 1111 1111\nALI REZAEI").owner)
    }

    @Test
    fun equalOwnerCandidatesGiveNoOwner() {
        assertEquals("", parseCardText("4111 1111 1111 1111\nALI REZAEI\nSARA KARIMI").owner)
    }

    @Test
    fun bankNamesAreNotOwners() {
        assertEquals("", parseCardText("TEJARAT SHAHR\nKESHAVARZI SEPAH\nISLAMIC REPUBLIC").owner)
    }

    @Test
    fun pickBestPrefersAValidNumber() {
        val invalid = ScanResult(number = "1234567890123456")
        val valid = ScanResult(number = "4111111111111111")
        assertEquals("4111111111111111", pickBest(listOf(invalid, invalid, valid)).number)
    }

    @Test
    fun pickBestTakesTheMostFrequentValidValue() {
        val a = ScanResult(number = "4111111111111111")
        val b = ScanResult(number = "5500000000000004")
        assertEquals("5500000000000004", pickBest(listOf(a, b, b)).number)
        assertEquals("4111111111111111", pickBest(listOf(a, b)).number)
    }

    @Test
    fun pickBestChecksTheExpiryMonth() {
        assertEquals("05/28", pickBest(listOf(ScanResult(expiry = "13/28"), ScanResult(expiry = "05/28"))).expiry)
        assertEquals("13/28", pickBest(listOf(ScanResult(expiry = "13/28"))).expiry)
    }

    @Test
    fun pickBestFallsBackToNonEmptyValues() {
        val best = pickBest(listOf(ScanResult(owner = "A B"), ScanResult(cvv = "123"), ScanResult(owner = "C D"), ScanResult(owner = "C D")))
        assertEquals("C D", best.owner)
        assertEquals("123", best.cvv)
        assertTrue(pickBest(emptyList()).isEmpty())
    }

    @Test
    fun scanCompleteNeedsNumberExpiryAndOwner() {
        assertTrue(scanComplete(ScanResult("4111111111111111", "05/28", "", "", "ALI REZAEI")))
        assertEquals(false, scanComplete(ScanResult("4111111111111111", "05/28")))
        assertEquals(false, scanComplete(ScanResult("1234567890123456", "05/28", owner = "ALI REZAEI")))
    }
}
