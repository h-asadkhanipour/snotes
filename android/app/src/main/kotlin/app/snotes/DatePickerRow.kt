package app.snotes

import android.app.AlertDialog
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Year, month and day selectors in one row: year left, month middle, day right, also in
 * Persian. Month names follow the calendar; the day list follows the month length.
 */
class DatePickerRow(
    private val a: NotesActivity,
    private val cal: CalKind,
    initial: CalDate,
    private val onChange: () -> Unit = {},
) {
    private var year = initial.year
    private var month = initial.month
    private var day = initial.day

    private fun tag(): String = Lang.current(a)

    private val years: List<Int> =
        if (cal == CalKind.JALALI) (1380..1450).toList() else (2001..2072).toList()
    private val monthNames: List<String> = a.resources.getStringArray(
        if (cal == CalKind.JALALI) R.array.bd_months_jalali else R.array.bd_months_gregorian,
    ).toList()

    private val yearBtn: TextView = a.ui.outlineButton("") {
        choose(a.getString(R.string.bd_year), years.map { Lang.localizeDigits(it.toString(), tag()) }) {
            year = years[it]
        }
    }
    private val monthBtn: TextView = a.ui.outlineButton("") {
        choose(a.getString(R.string.bd_month), monthNames) { month = it + 1 }
    }
    private val dayBtn: TextView = a.ui.outlineButton("") {
        val days = (1..JalaliDate.monthLength(year, month, cal)).toList()
        choose(a.getString(R.string.bd_day), days.map { Lang.localizeDigits(it.toString(), tag()) }) {
            day = days[it]
        }
    }

    val view: LinearLayout = a.ui.row().apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }

    init {
        fun cell(label: String, btn: TextView): LinearLayout {
            val c = a.ui.column()
            c.addView(a.ui.label(label, 12f, a.p.muted), a.ui.lp(bottom = 4))
            c.addView(btn, a.ui.lp())
            return c
        }
        view.addView(cell(a.getString(R.string.bd_year), yearBtn), a.ui.lp(width = 0, weight = 1.2f, end = 8))
        view.addView(cell(a.getString(R.string.bd_month), monthBtn), a.ui.lp(width = 0, weight = 1.5f, end = 8))
        view.addView(cell(a.getString(R.string.bd_day), dayBtn), a.ui.lp(width = 0, weight = 0.9f))
        refresh(false)
    }

    private fun refresh(notify: Boolean) {
        day = minOf(day, JalaliDate.monthLength(year, month, cal))
        yearBtn.text = Lang.localizeDigits(year.toString(), tag())
        monthBtn.text = monthNames[month - 1]
        dayBtn.text = Lang.localizeDigits(day.toString(), tag())
        if (notify) onChange()
    }

    private fun choose(title: String, items: List<String>, onPick: (Int) -> Unit) {
        AlertDialog.Builder(a)
            .setTitle(title)
            .setItems(items.toTypedArray()) { _, index ->
                onPick(index)
                refresh(true)
            }
            .show()
    }

    /** The chosen date, or null if it is not valid or outside the accepted years. */
    fun value(): CalDate? = JalaliDate.validDate(year, month, day, cal)
}
