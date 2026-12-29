package app.snotes

import android.app.AlertDialog
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.math.BigDecimal
import java.time.LocalDate

private class ChequeRow(
    val id: String,
    val name: String,
    val cheque: Cheque?,
    val versions: List<Version>,
) {
    val conflict: Boolean get() = versions.size > 1
}

/** The Cheques screens: list with totals, detail, and the add/edit form. */
class ChequesScreen(private val a: NotesActivity) {

    private val ui get() = a.ui
    private val p get() = a.p

    private fun dp(v: Int): Int = ui.dp(v)
    private fun tag(): String = Lang.current(a)
    private fun view(): CalKind = if (tag() == Lang.FA) CalKind.JALALI else CalKind.GREGORIAN
    private fun num(v: Int): String = Lang.localizeDigits(v.toString(), tag())
    private fun money(v: BigDecimal): String = a.shownMoney(v)

    private fun dateText(c: Cheque): String {
        val shown = JalaliDate.convert(c.due, c.calendar, view())
        return Lang.localizeDigits(JalaliDate.display(shown), tag())
    }

    private fun wayText(w: Way): String =
        a.getString(if (w == Way.OWE) R.string.ch_way_pay else R.string.ch_way_get)

    private fun header(title: String, userText: Boolean = false, onBack: () -> Unit): LinearLayout {
        val row = ui.row()
        row.addView(
            ui.iconButton(R.drawable.ic_arrow_back, a.getString(R.string.back)) { onBack() },
            ui.lp(width = dp(44), height = dp(44), end = 12),
        )
        row.addView(ui.label(title, 28f, bold = true, userText = userText), ui.lp(width = 0, weight = 1f))
        return row
    }

    private fun load(done: (List<ChequeRow>) -> Unit) {
        val rows = a.notes.filter { isChequeCategory(it.category) }
        a.inBackground(
            work = {
                rows.map { r ->
                    val versions = NativeVault.show(r.id)
                    val single = versions.size == 1 && !versions[0].deleted
                    val cheque = if (single) Cheque.parse(r.title, versions[0].body) else null
                    ChequeRow(r.id, r.title, cheque, versions)
                }
            },
            done = done,
        )
    }

    private fun confirmDelete(id: String, messageRes: Int) {
        AlertDialog.Builder(a)
            .setMessage(a.getString(messageRes))
            .setPositiveButton(a.getString(R.string.delete)) { _, _ ->
                a.inBackground(
                    work = {
                        NativeVault.delete(id)
                        NativeVault.list()
                    },
                    done = {
                        a.notes = it
                        showList()
                    },
                )
            }
            .setNegativeButton(a.getString(R.string.cancel), null)
            .show()
    }

    // ------------------------------------------------------------------- list

    fun showList() {
        load { renderList(it) }
    }

    /** Opens one cheque (from a search result or a reminder). */
    fun openById(id: String) {
        load { rows ->
            val r = rows.firstOrNull { it.id == id }
            val c = r?.cheque
            when {
                r == null -> renderList(rows)
                r.conflict -> a.showConflict(r.id, r.versions)
                c != null -> showDetail(r.id, r.name, c)
                else -> renderList(rows)
            }
        }
    }

    private fun renderList(rows: List<ChequeRow>) {
        a.onBack = { a.goHome() }
        val today = LocalDate.now()
        val sorted = rows.sortedWith(
            compareBy<ChequeRow>(
                { it.cheque == null },
                { it.cheque?.done ?: false },
                { it.cheque?.dueLocal()?.toEpochDay() ?: Long.MAX_VALUE },
            ),
        )
        val totals = chequeTotals(rows.filter { !it.conflict }.mapNotNull { it.cheque })

        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(110)) }
        col.addView(header(a.getString(R.string.ch_title)) { a.goHome() }, ui.lp(bottom = 16))

        val card = ui.card()
        card.addView(ui.label(a.getString(R.string.ch_to_pay), 13f, p.muted))
        card.addView(ui.label(money(totals.toPay), 24f, p.danger, bold = true), ui.lp(top = 2, bottom = 10))
        card.addView(ui.label(a.getString(R.string.ch_to_receive), 13f, p.muted))
        card.addView(ui.label(money(totals.toReceive), 24f, p.primary, bold = true), ui.lp(top = 2, bottom = 10))
        card.addView(ui.label(a.getString(R.string.ch_pending_count), 13f, p.muted))
        card.addView(ui.label(num(totals.pending), 20f, bold = true), ui.lp(top = 2))
        col.addView(card, ui.lp(bottom = 12))

        if (sorted.isEmpty()) {
            col.addView(
                ui.emptyState(a.getString(R.string.ch_empty_title), a.getString(R.string.ch_empty_hint)),
                ui.lp(top = 12),
            )
        }
        for (r in sorted) col.addView(row(r, today), ui.lp(bottom = 10))
        a.show(a.screen(col) { showForm(null) })
    }

    private fun row(r: ChequeRow, today: LocalDate): View {
        val card = ui.card()
        val top = ui.row()
        top.addView(ui.label(r.name, 17f, bold = true, userText = true), ui.lp(width = 0, weight = 1f))
        val c = r.cheque
        when {
            r.conflict -> top.addView(
                ui.badge(a.getString(R.string.conflict), p.danger, p.danger),
                ui.lp(width = WRAP, start = 8),
            )
            c == null -> top.addView(
                ui.badge(a.getString(R.string.bd_unreadable), p.danger, p.danger),
                ui.lp(width = WRAP, start = 8),
            )
            c.done -> top.addView(
                ui.badge(a.getString(R.string.ch_done), p.primary),
                ui.lp(width = WRAP, start = 8),
            )
            c.isOverdue(today) -> top.addView(
                ui.badge(a.getString(R.string.ch_overdue), p.danger, p.danger),
                ui.lp(width = WRAP, start = 8),
            )
        }
        card.addView(top, ui.lp())
        if (c != null) {
            card.addView(ui.label(wayText(c.way), 14f, p.muted), ui.lp(top = 4))
            card.addView(ui.label(money(c.amount), 16f, bold = true), ui.lp(top = 2))
            card.addView(ui.label(a.getString(R.string.ch_due, dateText(c)), 14f, p.muted), ui.lp(top = 2))
        }
        ui.ripple(card, 16)
        card.setOnClickListener {
            when {
                r.conflict -> a.showConflict(r.id, r.versions)
                c == null -> confirmDelete(r.id, R.string.bd_unreadable_msg)
                else -> showDetail(r.id, r.name, c)
            }
        }
        return card
    }

    // ----------------------------------------------------------------- detail

    private fun showDetail(id: String, name: String, c: Cheque) {
        a.onBack = { showList() }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        col.addView(header(name, userText = true) { showList() }, ui.lp(bottom = 16))

        val summary = ui.card()
        summary.addView(ui.label(wayText(c.way), 14f, p.muted))
        summary.addView(ui.label(money(c.amount), 26f, p.primary, bold = true), ui.lp(top = 4))
        summary.addView(ui.label(a.getString(R.string.ch_due, dateText(c)), 15f), ui.lp(top = 8))
        if (c.done) {
            summary.addView(ui.label(a.getString(R.string.ch_done) + " ✓", 15f, p.primary, bold = true), ui.lp(top = 4))
        } else if (c.isOverdue(LocalDate.now())) {
            summary.addView(ui.label(a.getString(R.string.ch_overdue), 15f, p.danger, bold = true), ui.lp(top = 4))
        }
        fun extra(label: String, value: String) {
            if (value.isNotBlank()) {
                summary.addView(ui.label(label, 13f, p.muted), ui.lp(top = 10))
                summary.addView(ui.label(value, 15f, userText = true), ui.lp(top = 2))
            }
        }
        extra(a.getString(R.string.ch_number), c.number)
        extra(a.getString(R.string.ch_bank), c.bank)
        extra(a.getString(R.string.ch_note), c.note)
        col.addView(summary, ui.lp(bottom = 12))

        val toggleText = when {
            c.done -> R.string.ch_mark_pending
            c.way == Way.OWE -> R.string.ch_mark_paid
            else -> R.string.ch_mark_cashed
        }
        col.addView(
            ui.primaryButton(a.getString(toggleText)) {
                val next = c.copy(done = !c.done)
                a.inBackground(
                    work = { NativeVault.edit(id, CHEQUE_CATEGORY, name, next.toBody()) },
                    done = { showDetail(id, name, next) },
                )
            },
            ui.lp(bottom = 12),
        )

        val buttons = ui.row()
        buttons.addView(
            ui.outlineButton(a.getString(R.string.bd_edit)) { showForm(Triple(id, name, c)) },
            ui.lp(width = 0, weight = 1f, end = 6),
        )
        buttons.addView(
            ui.dangerButton(a.getString(R.string.ch_delete)) { confirmDelete(id, R.string.ch_delete_confirm) },
            ui.lp(width = 0, weight = 1f, start = 6),
        )
        col.addView(buttons, ui.lp())
        a.show(a.scrolled(col))
    }

    // ------------------------------------------------------------------- form

    private fun showForm(ex: Triple<String, String, Cheque>?) {
        val old = ex?.third
        val cal = old?.calendar ?: view()
        a.onBack = { if (ex != null) showDetail(ex.first, ex.second, ex.third) else showList() }
        var way = old?.way ?: Way.OWE

        val name = ui.field(ex?.second ?: "", a.getString(R.string.ch_name_pay))
        val amount = ui.field(
            old?.amount?.let { a.currency().fromToman(it).toPlainString() } ?: "",
            a.getString(R.string.ch_amount),
            ltr = true,
            groupAmount = true,
        )
        val picker = DatePickerRow(a, cal, old?.due ?: JalaliDate.today(cal))
        val number = ui.field(old?.number ?: "", a.getString(R.string.ch_number), ltr = true)
        val bank = ui.field(old?.bank ?: "", a.getString(R.string.ch_bank))
        val note = ui.field(old?.note ?: "", a.getString(R.string.ch_note))

        val nameLabel: TextView = ui.label("", 13f, p.muted)
        val wayRow = ui.column()
        fun paintWay() {
            val nameHint = if (way == Way.OWE) R.string.ch_name_pay else R.string.ch_name_get
            nameLabel.text = a.getString(nameHint)
            name.hint = a.getString(nameHint)
            wayRow.removeAllViews()
            wayRow.addView(
                ui.chip(a.getString(R.string.ch_way_pay), way == Way.OWE, p.primary) {
                    way = Way.OWE
                    paintWay()
                },
                ui.lp(width = WRAP, bottom = 8),
            )
            wayRow.addView(
                ui.chip(a.getString(R.string.ch_way_get), way == Way.OWED, p.primary) {
                    way = Way.OWED
                    paintWay()
                },
                ui.lp(width = WRAP),
            )
        }
        paintWay()

        fun save() {
            val n = name.text.toString().trim()
            val m = parseAmount(a.tomanAmount(amount.text.toString()))
            val date = picker.value()
            if (n.isEmpty()) {
                a.toast(a.getString(R.string.ch_err_name))
                return
            }
            if (m == null || m.signum() <= 0) {
                a.toast(a.getString(R.string.ch_err_amount))
                return
            }
            if (date == null) {
                a.toast(a.getString(R.string.ch_err_date))
                return
            }
            val cheque = Cheque(
                n, way, m, cal, date, old?.done ?: false,
                number.text.toString().trim(), bank.text.toString().trim(), note.text.toString().trim(),
            )
            a.inBackground(
                work = {
                    if (ex == null) {
                        NativeVault.add(CHEQUE_CATEGORY, n, cheque.toBody())
                    } else {
                        NativeVault.edit(ex.first, CHEQUE_CATEGORY, n, cheque.toBody())
                    }
                    NativeVault.list()
                },
                done = {
                    a.notes = it
                    if (ex == null) showList() else showDetail(ex.first, n, cheque)
                },
            )
        }

        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        val top = ui.row()
        top.addView(
            ui.pill(a.getString(R.string.back), filled = false) { a.onBack?.invoke() },
            ui.lp(width = WRAP),
        )
        top.addView(View(a), ui.lp(width = 0, height = 1, weight = 1f))
        top.addView(ui.pill(a.getString(R.string.save), filled = true) { save() }, ui.lp(width = WRAP))
        col.addView(top, ui.lp(bottom = 16))
        col.addView(
            ui.label(a.getString(if (ex == null) R.string.ch_form_new else R.string.ch_form_edit), 28f, bold = true),
            ui.lp(bottom = 16),
        )
        col.addView(wayRow, ui.lp(bottom = 16))
        col.addView(nameLabel, ui.lp(bottom = 4))
        col.addView(name, ui.lp(bottom = 16))
        col.addView(ui.label(a.getString(R.string.ch_amount) + " (" + a.unitName() + ")", 13f, p.muted), ui.lp(bottom = 4))
        col.addView(amount, ui.lp(bottom = 16))
        val calName = a.getString(if (cal == CalKind.JALALI) R.string.bd_cal_jalali else R.string.bd_cal_gregorian)
        col.addView(ui.label(a.getString(R.string.ch_due_date, calName), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(picker.view, ui.lp(bottom = 16))
        col.addView(ui.label(a.getString(R.string.ch_number), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(number, ui.lp(bottom = 16))
        col.addView(ui.label(a.getString(R.string.ch_bank), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(bank, ui.lp(bottom = 16))
        col.addView(ui.label(a.getString(R.string.ch_note), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(note, ui.lp())
        a.show(a.scrolled(col))
    }
}
