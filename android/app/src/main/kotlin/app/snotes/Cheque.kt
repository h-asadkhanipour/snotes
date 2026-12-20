package app.snotes

import java.math.BigDecimal
import java.time.LocalDate

/** Each cheque is an encrypted note in this reserved category. */
const val CHEQUE_CATEGORY = "cheques"

fun isChequeCategory(category: String): Boolean = category.trim().lowercase() == CHEQUE_CATEGORY

private const val KEY_WAY = "way"
private const val KEY_CALENDAR = "calendar"
private const val KEY_DUE = "due"
private const val KEY_DONE = "done"
private const val KEY_NUMBER = "number"
private const val KEY_BANK = "bank"
private const val KEY_NOTE = "note"

private fun oneLine(text: String): String = text.replace('\r', ' ').replace('\n', ' ').trim()

/**
 * A cheque. The note title is the other person. [way] is OWE when I must pay the cheque
 * and OWED when the person must pay me. [done] means paid (OWE) or cashed (OWED).
 *
 *     Amount: 5000000
 *     Way: owe
 *     Calendar: jalali
 *     Due: 1405-09-15
 *     Done: 0
 *     Number: 123456
 *     Bank: Melli
 *     Note: text
 */
data class Cheque(
    val name: String,
    val way: Way,
    val amount: BigDecimal,
    val calendar: CalKind,
    val due: CalDate,
    val done: Boolean,
    val number: String = "",
    val bank: String = "",
    val note: String = "",
) {
    fun dueLocal(): LocalDate = JalaliDate.toLocal(due, calendar)

    fun isOverdue(today: LocalDate): Boolean = !done && dueLocal().isBefore(today)

    fun toBody(): String {
        val sb = StringBuilder()
        sb.append("Way: ").append(way.key)
        sb.append("\nCalendar: ").append(calendar.key)
        sb.append("\nDue: ").append(JalaliDate.format(due))
        sb.append("\nDone: ").append(if (done) "1" else "0")
        if (oneLine(number).isNotEmpty()) sb.append("\nNumber: ").append(oneLine(number))
        if (oneLine(bank).isNotEmpty()) sb.append("\nBank: ").append(oneLine(bank))
        if (oneLine(note).isNotEmpty()) sb.append("\nNote: ").append(oneLine(note))
        return joinAmount(amount.toPlainString(), sb.toString())
    }

    companion object {
        /** Returns null if the body is not a readable cheque. */
        fun parse(name: String, body: String): Cheque? {
            val split = splitAmount(body)
            val amount = parseAmount(split.amount) ?: return null
            if (amount.signum() <= 0) return null

            val known = setOf(KEY_WAY, KEY_CALENDAR, KEY_DUE, KEY_DONE, KEY_NUMBER, KEY_BANK, KEY_NOTE)
            val values = mutableMapOf<String, String>()
            for (line in split.text.lines()) {
                if (line.isBlank()) continue
                val colon = line.indexOf(':')
                if (colon < 0) return null
                val key = line.substring(0, colon).trim().lowercase()
                if (key !in known || key in values) return null
                values[key] = line.substring(colon + 1).trim()
            }

            val way = Way.fromKey(values[KEY_WAY]?.lowercase() ?: return null) ?: return null
            val calendar = CalKind.fromKey(values[KEY_CALENDAR]?.lowercase() ?: return null)
                ?: return null
            val due = JalaliDate.parse(values[KEY_DUE] ?: return null, calendar) ?: return null
            val done = when (values[KEY_DONE] ?: return null) {
                "1" -> true
                "0" -> false
                else -> return null
            }
            return Cheque(
                name, way, amount, calendar, due, done,
                values[KEY_NUMBER].orEmpty(), values[KEY_BANK].orEmpty(), values[KEY_NOTE].orEmpty(),
            )
        }
    }
}

/** The sums shown on top of the cheques list. Only pending cheques count. */
data class ChequeTotals(val toPay: BigDecimal, val toReceive: BigDecimal, val pending: Int)

fun chequeTotals(cheques: List<Cheque>): ChequeTotals {
    var pay = BigDecimal.ZERO
    var get = BigDecimal.ZERO
    var pending = 0
    for (c in cheques) {
        if (c.done) continue
        pending++
        if (c.way == Way.OWE) pay = pay.add(c.amount) else get = get.add(c.amount)
    }
    return ChequeTotals(pay, get, pending)
}
