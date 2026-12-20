package app.snotes

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChequeTest {

    private fun sample(
        way: Way = Way.OWE,
        calendar: CalKind = CalKind.JALALI,
        due: CalDate = CalDate(1405, 9, 15),
        done: Boolean = false,
        amount: String = "5000000",
    ) = Cheque("Sara", way, BigDecimal(amount), calendar, due, done, "123456", "Melli", "rent: May")

    @Test
    fun roundTripBothWaysAndCalendars() {
        for (way in Way.values()) {
            for (cal in CalKind.values()) {
                val due = if (cal == CalKind.JALALI) CalDate(1405, 9, 15) else CalDate(2027, 1, 31)
                val c = sample(way, cal, due, done = true)
                assertEquals(c, Cheque.parse("Sara", c.toBody()))
            }
        }
    }

    @Test
    fun optionalLinesAreLeftOut() {
        val c = Cheque("A", Way.OWED, BigDecimal("100"), CalKind.GREGORIAN, CalDate(2027, 2, 1), false)
        val body = c.toBody()
        assertFalse(body.contains("Number:"))
        assertFalse(body.contains("Bank:"))
        assertFalse(body.contains("Note:"))
        assertEquals(c, Cheque.parse("A", body))
    }

    @Test
    fun noteKeepsColonsAndLosesLineBreaks() {
        val c = sample().copy(note = "line one\nline two: x")
        val back = Cheque.parse("Sara", c.toBody())
        assertNotNull(back)
        assertEquals("line one line two: x", back!!.note)
    }

    @Test
    fun unknownOrRepeatedLinesGiveNull() {
        val good = sample().toBody()
        assertNull(Cheque.parse("Sara", good + "\nColor: red"))
        assertNull(Cheque.parse("Sara", good + "\nDone: 1"))
        assertNull(Cheque.parse("Sara", "just text"))
        assertNull(Cheque.parse("Sara", good.replace("Done: 0", "Done: 2")))
    }

    @Test
    fun amountMustBeAboveZero() {
        val zero = sample().toBody().replace("Amount: 5000000", "Amount: 0")
        assertNull(Cheque.parse("Sara", zero))
    }

    @Test
    fun totalsCountPendingOnly() {
        val list = listOf(
            sample(Way.OWE, amount = "100"),
            sample(Way.OWE, amount = "50", done = true),
            sample(Way.OWED, amount = "30"),
            sample(Way.OWED, amount = "7"),
        )
        val t = chequeTotals(list)
        assertEquals(0, BigDecimal("100").compareTo(t.toPay))
        assertEquals(0, BigDecimal("37").compareTo(t.toReceive))
        assertEquals(3, t.pending)
    }

    @Test
    fun overdue() {
        val c = sample(calendar = CalKind.GREGORIAN, due = CalDate(2027, 1, 10))
        assertTrue(c.isOverdue(LocalDate.of(2027, 1, 11)))
        assertFalse(c.isOverdue(LocalDate.of(2027, 1, 10)))
        assertFalse(c.copy(done = true).isOverdue(LocalDate.of(2027, 1, 11)))
    }
}
