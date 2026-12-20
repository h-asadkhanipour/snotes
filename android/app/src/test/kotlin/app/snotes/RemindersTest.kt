package app.snotes

import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {

    private val today = LocalDate.of(2027, 1, 15)

    private fun debt(first: CalDate, count: Int = 1, paid: Set<Int> = emptySet()) =
        BankDebt("Loan", BigDecimal("100"), CalKind.GREGORIAN, first, count, paid)

    private fun cheque(way: Way, due: CalDate, done: Boolean = false, cal: CalKind = CalKind.GREGORIAN) =
        Cheque("Ali", way, BigDecimal("500"), cal, due, done)

    private fun daysOf(first: CalDate): List<Int> =
        findReminders(listOf("d" to debt(first)), emptyList(), today).map { it.days }

    @Test
    fun windowIsThreeDaysEachSide() {
        assertEquals(listOf(3), daysOf(CalDate(2027, 1, 18)))
        assertEquals(listOf(0), daysOf(CalDate(2027, 1, 15)))
        assertEquals(listOf(-3), daysOf(CalDate(2027, 1, 12)))
        assertTrue(daysOf(CalDate(2027, 1, 19)).isEmpty())
        assertTrue(daysOf(CalDate(2027, 1, 11)).isEmpty())
    }

    @Test
    fun paidMonthIsNotListed() {
        val d = debt(CalDate(2027, 1, 15), paid = setOf(1))
        assertTrue(findReminders(listOf("d" to d), emptyList(), today).isEmpty())
    }

    @Test
    fun doneChequeIsNotListed() {
        val c = cheque(Way.OWE, CalDate(2027, 1, 15), done = true)
        assertTrue(findReminders(emptyList(), listOf("c" to c), today).isEmpty())
    }

    @Test
    fun monthEndIsClamped() {
        val d = debt(CalDate(2027, 1, 31), count = 3)
        val r = findReminders(listOf("d" to d), emptyList(), LocalDate.of(2027, 2, 28))
        assertEquals(1, r.size)
        assertEquals(0, r[0].days)
    }

    @Test
    fun chequeKindsAndSorting() {
        val pay = cheque(Way.OWE, CalDate(2027, 1, 17))
        val get = cheque(Way.OWED, CalDate(2027, 1, 13))
        val r = findReminders(listOf("d" to debt(CalDate(2027, 1, 15))), listOf("p" to pay, "g" to get), today)
        assertEquals(listOf(-2, 0, 2), r.map { it.days })
        assertEquals(listOf(RemKind.CHEQUE_GET, RemKind.BANK, RemKind.CHEQUE_PAY), r.map { it.kind })
        assertEquals("g", r[0].noteId)
    }

    @Test
    fun jalaliChequeUsesItsOwnCalendar() {
        // 1405-09-26 is 2026-12-17.
        val c = cheque(Way.OWE, CalDate(1405, 9, 26), cal = CalKind.JALALI)
        val r = findReminders(emptyList(), listOf("c" to c), LocalDate.of(2026, 12, 20))
        assertEquals(1, r.size)
        assertEquals(-3, r[0].days)
    }
}
