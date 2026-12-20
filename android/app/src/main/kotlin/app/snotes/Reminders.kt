package app.snotes

import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A reminder is shown from this many days before the due date until this many days after. */
const val REMIND_DAYS = 3

enum class RemKind { BANK, CHEQUE_PAY, CHEQUE_GET }

/** [days] is due date minus today: positive means in N days, 0 today, negative means late. */
data class Reminder(
    val kind: RemKind,
    val noteId: String,
    val name: String,
    val amount: BigDecimal,
    val days: Int,
)

/**
 * Unpaid bank debt months and pending cheques whose due date is within [REMIND_DAYS]
 * days of [today]. The inputs are (note id, parsed item); the caller leaves out conflicted
 * and unreadable notes. Sorted by due date.
 */
fun findReminders(
    debts: List<Pair<String, BankDebt>>,
    cheques: List<Pair<String, Cheque>>,
    today: LocalDate,
): List<Reminder> {
    val out = ArrayList<Reminder>()
    for ((id, debt) in debts) {
        for (k in debt.unpaidMonths()) {
            val days = ChronoUnit.DAYS.between(today, debt.dueLocal(k)).toInt()
            if (days in -REMIND_DAYS..REMIND_DAYS) {
                out.add(Reminder(RemKind.BANK, id, debt.name, debt.monthly, days))
            }
        }
    }
    for ((id, cheque) in cheques) {
        if (cheque.done) continue
        val days = ChronoUnit.DAYS.between(today, cheque.dueLocal()).toInt()
        if (days in -REMIND_DAYS..REMIND_DAYS) {
            val kind = if (cheque.way == Way.OWE) RemKind.CHEQUE_PAY else RemKind.CHEQUE_GET
            out.add(Reminder(kind, id, cheque.name, cheque.amount, days))
        }
    }
    return out.sortedWith(compareBy({ it.days }, { it.name.lowercase() }))
}
