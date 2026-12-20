package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankBinsTest {

    @Test
    fun knownPrefix() {
        assertEquals(0, bankIndexForCard("6037991234567890"))
        assertEquals(1, bankIndexForCard("6104 3312 3456 7890"))
    }

    @Test
    fun persianDigitsAreRead() {
        assertEquals(0, bankIndexForCard("\u06F6\u06F0\u06F3\u06F7\u06F9\u06F9"))
    }

    @Test
    fun unknownOrShortNumber() {
        assertNull(bankIndexForCard("4111111111111111"))
        assertNull(bankIndexForCard("60379"))
        assertNull(bankIndexForCard(""))
    }

    @Test
    fun everyIndexFitsTheNameList() {
        assertTrue(bankIndexesInTable().all { it in 0 until BANK_COUNT })
    }
}
