package app.snotes

import android.content.Context
import java.math.BigDecimal

/**
 * The money unit shown to the user. 1 toman is 10 rial. Stored amounts never change:
 * notes, debts, cheques and accounts are in toman, invoices are in rial.
 */
enum class Currency(val key: String) {
    TOMAN("toman"),
    RIAL("rial");

    val nameRes: Int get() = if (this == TOMAN) R.string.cur_toman else R.string.cur_rial

    fun fromToman(value: BigDecimal): BigDecimal = plain(if (this == RIAL) value.movePointRight(1) else value)

    fun toToman(value: BigDecimal): BigDecimal = plain(if (this == RIAL) value.movePointLeft(1) else value)

    fun fromRial(value: BigDecimal): BigDecimal = plain(if (this == TOMAN) value.movePointLeft(1) else value)

    fun toRial(value: BigDecimal): BigDecimal = plain(if (this == TOMAN) value.movePointRight(1) else value)

    /** A stored toman amount as text in this unit. Text that is not a number is left alone. */
    fun fromTomanText(stored: String): String = parseAmount(stored)?.let { fromToman(it).toPlainString() } ?: stored

    companion object {
        private const val PREFS = "snotes"
        private const val KEY = "currency"

        fun fromKey(key: String?): Currency = values().firstOrNull { it.key == key } ?: TOMAN

        fun saved(context: Context): Currency =
            fromKey(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

        fun save(context: Context, currency: Currency) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, currency.key).apply()
        }

        private fun plain(value: BigDecimal): BigDecimal = BigDecimal(value.stripTrailingZeros().toPlainString())
    }
}
