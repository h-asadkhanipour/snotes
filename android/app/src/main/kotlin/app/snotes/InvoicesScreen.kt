package app.snotes

import android.app.AlertDialog
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.AutoCompleteTextView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.math.BigDecimal

private class InvoiceRow(
    val id: String,
    val invoice: Invoice?,
    val versions: List<Version>,
) {
    val conflict: Boolean get() = versions.size > 1
}

class InvoicesScreen(private val a: NotesActivity) {
    private val ui get() = a.ui
    private val p get() = a.p
    private var query = ""
    private var dateFilter = 0

    private fun tag(): String = Lang.current(a)
    private fun back(): String = if (Lang.isRtl(tag())) "›" else "‹"
    private fun currency(): Currency = Currency.saved(a)

    /** Invoice values are stored in rial; this shows one in the chosen unit. */
    private fun amount(rial: BigDecimal): String = formatAmount(currency().fromRial(rial), tag())

    private fun money(value: BigDecimal): String =
        "${amount(roundRial(value))} ${a.getString(currency().nameRes)}"

    private fun dateText(invoice: Invoice): String =
        Lang.localizeDigits(JalaliDate.display(invoice.date), tag())

    private fun header(title: String, onBack: () -> Unit): LinearLayout {
        val row = ui.row()
        row.addView(ui.pill(back(), filled = false, onClick = onBack), ui.lp(width = WRAP, end = 12))
        row.addView(ui.label(title, 28f, bold = true, userText = true), ui.lp(width = 0, weight = 1f))
        return row
    }

    private fun load(done: (List<InvoiceRow>) -> Unit) {
        val rows = a.notes.filter { isInvoiceCategory(it.category) }
        a.inBackground(
            work = {
                rows.map { row ->
                    val versions = NativeVault.show(row.id)
                    val single = versions.size == 1 && !versions[0].deleted
                    InvoiceRow(row.id, if (single) Invoice.parse(row.title, versions[0].body) else null, versions)
                }
            },
            done = done,
        )
    }

    fun showList() {
        val loading = ui.column().apply {
            setPadding(dp(16), dp(20), dp(16), dp(32))
            addView(header(a.getString(R.string.inv_title)) { a.goHome() }, ui.lp(bottom = 16))
            addView(ui.banner(a.getString(R.string.working)), ui.lp())
        }
        a.onBack = { a.goHome() }
        a.show(a.scrolled(loading))
        load { renderList(it) }
    }

    private fun nextSerial(rows: List<InvoiceRow>): String {
        val max = rows.mapNotNull { it.invoice?.serial?.filter { c -> c.isDigit() }?.toLongOrNull() }.maxOrNull() ?: 1000L
        return Lang.localizeDigits((max + 1).toString(), Lang.EN)
    }

    private fun dp(value: Int): Int = ui.dp(value)

    /** An invoice needs the shop name first; without one the seller profile opens. */
    private fun withShopName(action: () -> Unit) {
        if (a.homeSettings.sellerName.isBlank()) {
            a.toast(a.getString(R.string.inv_err_seller_name))
            showSellerProfile { showList() }
        } else {
            action()
        }
    }

    private fun renderList(rows: List<InvoiceRow>) {
        a.onBack = { a.goHome() }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(110)) }
        val top = ui.row()
        top.addView(header(a.getString(R.string.inv_title)) { a.goHome() }, ui.lp(width = 0, weight = 1f))
        top.addView(ui.pill("+", filled = true) { withShopName { showForm(null, rows) } }, ui.lp(width = WRAP, start = 8))
        col.addView(top, ui.lp(bottom = 12))

        val shop = ui.card()
        val shopName = a.homeSettings.sellerName
        if (shopName.isBlank()) {
            shop.addView(ui.label(a.getString(R.string.inv_set_shop_name), 17f, p.primary, bold = true))
        } else {
            shop.addView(ui.label(shopName, 20f, bold = true, userText = true))
            shop.addView(ui.label(a.getString(R.string.inv_shop_edit), 13f, p.muted), ui.lp(top = 4))
        }
        ui.ripple(shop, 16)
        shop.setOnClickListener { showSellerProfile { showList() } }
        col.addView(shop, ui.lp(bottom = 12))

        val search = ui.field(query, a.getString(R.string.inv_search_hint))
        watch(search) { query = search.text.toString(); renderList(rows) }
        col.addView(search, ui.lp(bottom = 10))

        val filters = ui.row()
        val names = listOf(R.string.inv_filter_all, R.string.inv_filter_today, R.string.inv_filter_month)
        names.forEachIndexed { index, res ->
            filters.addView(
                ui.chip(a.getString(res), dateFilter == index, p.primary) {
                    dateFilter = index
                    renderList(rows)
                },
                ui.lp(width = WRAP, end = 8),
            )
        }
        val filterScroll = HorizontalScrollView(a).apply {
            isHorizontalScrollBarEnabled = false
            addView(filters)
        }
        col.addView(filterScroll, ui.lp(bottom = 12))

        val filtered = rows.filter { row ->
            val invoice = row.invoice
            val matchesText = invoice == null ||
                invoice.buyer.name.contains(query.trim(), ignoreCase = true) ||
                invoice.serial.contains(query.trim(), ignoreCase = true)
            val matchesDate = if (invoice == null) true else when (dateFilter) {
                1 -> invoice.dateLocal() == java.time.LocalDate.now()
                2 -> {
                    val now = java.time.LocalDate.now()
                    val d = invoice.dateLocal()
                    d.year == now.year && d.month == now.month
                }
                else -> true
            }
            matchesText && matchesDate
        }.sortedWith(compareBy<InvoiceRow> { it.invoice?.dateLocal()?.toEpochDay() ?: 0 }.reversed())

        if (filtered.isEmpty()) {
            col.addView(ui.emptyState(a.getString(R.string.inv_empty_title), a.getString(R.string.inv_empty_hint)))
        } else {
            for (row in filtered) {
                val card = ui.card()
                if (row.conflict) {
                    card.addView(ui.badge(a.getString(R.string.conflict), p.danger, p.danger))
                } else if (row.invoice == null) {
                    card.addView(ui.badge(a.getString(R.string.bd_unreadable), p.danger, p.danger))
                } else {
                    val invoice = row.invoice
                    card.addView(ui.label(invoice.buyer.name, 17f, bold = true, userText = true))
                    card.addView(ui.label(a.getString(R.string.inv_serial_date, Lang.isolate(invoice.serial), dateText(invoice)), 13f, p.muted), ui.lp(top = 4))
                    card.addView(ui.label(money(invoice.totals().grandTotal), 18f, p.primary, bold = true), ui.lp(top = 6))
                    card.setOnClickListener {
                        if (row.conflict) a.showConflict(row.id, row.versions) else showDetail(row.id, invoice)
                    }
                }
                ui.ripple(card, 16)
                col.addView(card, ui.lp(bottom = 10))
            }
        }
        a.show(a.scrolled(col))
    }

    fun openById(id: String) {
        load { rows ->
            val row = rows.firstOrNull { it.id == id }
            when {
                row?.invoice != null -> showDetail(id, row.invoice)
                row?.conflict == true -> a.showConflict(id, row.versions)
                else -> renderList(rows)
            }
        }
    }

    fun showSellerProfile(back: (() -> Unit)? = null) {
        val old = a.homeSettings.invoiceSeller()
        val name = ui.field(old.name, a.getString(R.string.inv_seller_name))
        val economic = ui.field(old.economicCode, a.getString(R.string.inv_economic_code), ltr = true)
        val national = ui.field(old.nationalId, a.getString(R.string.inv_national_id), ltr = true)
        val province = ui.field(old.province, a.getString(R.string.inv_province))
        val city = ui.field(old.city, a.getString(R.string.inv_city))
        val postal = ui.field(old.postalCode, a.getString(R.string.inv_postal_code), ltr = true)
        val address = ui.field(old.address, a.getString(R.string.inv_address), multiline = true).apply { minLines = 3 }
        val phone = ui.field(old.phone, a.getString(R.string.inv_phone), ltr = true)
        val manager = ui.field(a.homeSettings.sellerManager, a.getString(R.string.inv_manager))

        fun save() {
            if (name.text.toString().trim().isEmpty()) {
                name.error = a.getString(R.string.inv_err_seller_name)
                return
            }
            val seller = InvoiceParty(
                name.text.toString().trim(), economic.text.toString().trim(), national.text.toString().trim(),
                province.text.toString().trim(), city.text.toString().trim(), postal.text.toString().trim(),
                address.text.toString().trim(), phone.text.toString().trim(),
            )
            val next = a.homeSettings.withInvoiceSeller(seller).copy(sellerManager = manager.text.toString().trim())
            a.inBackground(
                work = { a.writeSettings(next) },
                done = { back?.invoke() ?: showList() },
            )
        }

        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        col.addView(header(a.getString(R.string.inv_seller_profile)) { back?.invoke() ?: showList() }, ui.lp(bottom = 16))
        listOf(name, manager, economic, national, province, city, postal, address, phone).forEach {
            col.addView(it, ui.lp(bottom = 12))
        }
        col.addView(ui.primaryButton(a.getString(R.string.save)) { save() }, ui.lp(top = 4))
        a.onBack = { back?.invoke() ?: showList() }
        a.show(a.scrolled(col))
    }

    private fun watch(field: EditText, action: () -> Unit) {
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { action() }
        })
    }

    private data class ItemFields(
        val description: EditText,
        val quantity: EditText,
        val price: EditText,
        val code: EditText,
        val unit: EditText,
        val discount: EditText,
        val tax: EditText,
        val row: LinearLayout,
    )

    private fun showForm(existing: Triple<String, String, Invoice>?, rows: List<InvoiceRow>, duplicate: Invoice? = null) {
        val old = duplicate ?: existing?.third
        val cal = old?.calendar ?: if (tag() == Lang.FA) CalKind.JALALI else CalKind.GREGORIAN
        val serial = old?.serial ?: nextSerial(rows)
        val date = old?.date ?: JalaliDate.today(cal)
        val seller = old?.seller ?: a.homeSettings.invoiceSeller()
        val buyer = old?.buyer ?: InvoiceParty("")
        val items = old?.items ?: listOf(InvoiceItem("", BigDecimal.ONE, BigDecimal.ZERO))

        val buyerName = AutoCompleteTextView(a).apply {
            setText(buyer.name)
            setHint(a.getString(R.string.inv_buyer_name))
            setTextColor(p.text)
            setHintTextColor(p.muted)
            textSize = 16f
            background = ui.shape(p.surface, 12, p.outline)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            val names = rows.mapNotNull { it.invoice?.buyer?.name }.distinct()
            setAdapter(ArrayAdapter(a, android.R.layout.simple_dropdown_item_1line, names))
            textDirection = View.TEXT_DIRECTION_FIRST_STRONG
            ui.alignForLanguage(this, false)
        }

        val buyerEconomic = ui.field(buyer.economicCode, a.getString(R.string.inv_economic_code), ltr = true)
        val buyerNational = ui.field(buyer.nationalId, a.getString(R.string.inv_national_id), ltr = true)
        val buyerProvince = ui.field(buyer.province, a.getString(R.string.inv_province))
        val buyerCity = ui.field(buyer.city, a.getString(R.string.inv_city))
        val buyerPostal = ui.field(buyer.postalCode, a.getString(R.string.inv_postal_code), ltr = true)
        val buyerAddress = ui.field(buyer.address, a.getString(R.string.inv_address), multiline = true).apply { minLines = 3 }
        val buyerPhone = ui.field(buyer.phone, a.getString(R.string.inv_phone), ltr = true)
        val serialField = ui.field(serial, a.getString(R.string.inv_serial), ltr = true)
        val picker = DatePickerRow(a, cal, date)
        val payment = old?.payment ?: InvoicePayment.CASH
        var selectedPayment = payment
        val paymentRow = ui.row()
        fun paintPayment() {
            paymentRow.removeAllViews()
            paymentRow.addView(ui.chip(a.getString(R.string.inv_payment_cash), selectedPayment == InvoicePayment.CASH, p.primary) {
                selectedPayment = InvoicePayment.CASH
                paintPayment()
            }, ui.lp(width = WRAP, end = 8))
            paymentRow.addView(ui.chip(a.getString(R.string.inv_payment_non_cash), selectedPayment == InvoicePayment.NON_CASH, p.primary) {
                selectedPayment = InvoicePayment.NON_CASH
                paintPayment()
            }, ui.lp(width = WRAP))
        }
        paintPayment()
        val notes = ui.field(old?.notes ?: "", a.getString(R.string.inv_notes), multiline = true).apply { minLines = 3 }

        val itemContainer = ui.column()
        val itemFields = ArrayList<ItemFields>()
        fun readItem(field: ItemFields): InvoiceItem? {
            val description = field.description.text.toString().trim()
            val quantity = parseAmount(field.quantity.text.toString())
            val price = parseAmount(field.price.text.toString())
            val discount = parseAmount(field.discount.text.toString()) ?: BigDecimal.ZERO
            val tax = parseAmount(field.tax.text.toString()) ?: BigDecimal.ZERO
            if (description.isEmpty() || quantity == null || quantity.signum() <= 0 || price == null || price.signum() < 0) return null
            if (discount.signum() < 0 || discount > BigDecimal("100") || tax.signum() < 0) return null
            return InvoiceItem(description, quantity, currency().toRial(price), field.code.text.toString().trim(), field.unit.text.toString().trim(), discount, tax)
        }

        val totalLabel = ui.label(money(BigDecimal.ZERO), 22f, p.primary, bold = true)
        fun refreshTotal() {
            val valid = itemFields.mapNotNull(::readItem)
            totalLabel.text = money(calculateInvoiceTotals(valid).grandTotal)
        }

        fun removeItem(field: ItemFields) {
            if (itemFields.size <= 1) {
                a.toast(a.getString(R.string.inv_err_item))
                return
            }
            itemFields.remove(field)
            itemContainer.removeView(field.row)
            refreshTotal()
        }

        fun addItem(item: InvoiceItem = InvoiceItem("", BigDecimal.ONE, BigDecimal.ZERO)) {
            val card = ui.card()
            val desc = ui.field(item.description, a.getString(R.string.inv_description), multiline = true).apply { minLines = 2 }
            val quantity = ui.field(item.quantity.stripTrailingZeros().toPlainString(), a.getString(R.string.inv_quantity), ltr = true)
            val price = ui.field(currency().fromRial(item.unitPrice).toPlainString(), a.getString(R.string.inv_unit_price, a.getString(currency().nameRes)), ltr = true, groupAmount = true)
            val code = ui.field(item.productCode, a.getString(R.string.inv_product_code), ltr = true)
            val unit = ui.field(item.unit, a.getString(R.string.inv_unit))
            val discount = ui.field(item.discountRate.stripTrailingZeros().toPlainString(), a.getString(R.string.inv_discount), ltr = true)
            val tax = ui.field(item.taxRate.stripTrailingZeros().toPlainString(), a.getString(R.string.inv_tax), ltr = true)
            val row = ItemFields(desc, quantity, price, code, unit, discount, tax, card)
            listOf(desc, quantity, price, code, unit, discount, tax).forEach { watch(it) { refreshTotal() } }
            card.addView(ui.label(a.getString(R.string.inv_line_item), 16f, bold = true), ui.lp(bottom = 8))
            card.addView(desc, ui.lp(bottom = 8))
            val nums = ui.row()
            nums.addView(quantity, ui.lp(width = 0, weight = 1f, end = 6))
            nums.addView(price, ui.lp(width = 0, weight = 1f, start = 6))
            card.addView(nums, ui.lp(bottom = 8))
            val more = ui.row()
            more.addView(code, ui.lp(width = 0, weight = 1f, end = 6))
            more.addView(unit, ui.lp(width = 0, weight = 1f, start = 6))
            card.addView(more, ui.lp(bottom = 8))
            val rates = ui.row()
            rates.addView(discount, ui.lp(width = 0, weight = 1f, end = 6))
            rates.addView(tax, ui.lp(width = 0, weight = 1f, start = 6))
            card.addView(rates, ui.lp(bottom = 8))
            card.addView(ui.dangerButton(a.getString(R.string.inv_remove)) { removeItem(row) })
            itemFields.add(row)
            itemContainer.addView(card, ui.lp(bottom = 10))
        }
        items.forEach(::addItem)
        refreshTotal()

        var moreVisible = false
        val moreContainer = ui.column()
        val moreButton = ui.outlineButton(a.getString(R.string.inv_more_details)) {
            moreVisible = !moreVisible
            moreContainer.visibility = if (moreVisible) View.VISIBLE else View.GONE
        }
        moreContainer.visibility = View.GONE
        moreContainer.addView(ui.label(a.getString(R.string.inv_buyer_details), 16f, bold = true), ui.lp(bottom = 8))
        listOf(buyerEconomic, buyerNational, buyerProvince, buyerCity, buyerPostal, buyerAddress, buyerPhone).forEach {
            moreContainer.addView(it, ui.lp(bottom = 10))
        }
        moreContainer.addView(ui.label(a.getString(R.string.inv_payment), 16f, bold = true), ui.lp(top = 4, bottom = 8))
        moreContainer.addView(paymentRow, ui.lp(bottom = 10))
        moreContainer.addView(ui.label(a.getString(R.string.inv_notes), 13f, p.muted), ui.lp(bottom = 4))
        moreContainer.addView(notes, ui.lp())

        fun save() {
            val name = buyerName.text.toString().trim()
            if (name.isEmpty()) {
                buyerName.error = a.getString(R.string.inv_err_buyer)
                return
            }
            val dateValue = picker.value()
            if (dateValue == null) {
                a.toast(a.getString(R.string.inv_err_date))
                return
            }
            val savedItems = itemFields.mapNotNull(::readItem)
            if (savedItems.isEmpty()) {
                a.toast(a.getString(R.string.inv_err_item))
                return
            }
            val party = InvoiceParty(
                name, buyerEconomic.text.toString().trim(), buyerNational.text.toString().trim(),
                buyerProvince.text.toString().trim(), buyerCity.text.toString().trim(),
                buyerPostal.text.toString().trim(), buyerAddress.text.toString().trim(),
                buyerPhone.text.toString().trim(),
            )
            val serialValue = serialField.text.toString().trim()
            val invoice = Invoice(
                serialValue, dateValue, cal, seller, party, savedItems, selectedPayment,
                notes.text.toString().trim(), old?.manager ?: a.homeSettings.sellerManager,
            )
            a.inBackground(
                work = {
                    if (existing == null) NativeVault.add(INVOICE_CATEGORY, party.name, invoice.toBody())
                    else NativeVault.edit(existing.first, INVOICE_CATEGORY, party.name, invoice.toBody())
                    NativeVault.list()
                },
                done = { a.notes = it; showList() },
            )
        }

        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(150)) }
        val top = ui.row()
        top.addView(ui.pill(back(), filled = false) { a.onBack?.invoke() }, ui.lp(width = WRAP))
        top.addView(ui.label(a.getString(if (existing == null) R.string.inv_form_new else R.string.inv_form_edit), 24f, bold = true), ui.lp(width = 0, weight = 1f, start = 12))
        col.addView(top, ui.lp(bottom = 16))
        col.addView(ui.label(a.getString(R.string.inv_serial), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(serialField, ui.lp(bottom = 12))
        col.addView(ui.label(a.getString(R.string.inv_date), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(picker.view, ui.lp(bottom = 12))
        col.addView(ui.label(a.getString(R.string.inv_seller), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(ui.card().apply { addView(ui.label(seller.name, 16f, bold = true, userText = true)) }, ui.lp(bottom = 12))
        col.addView(ui.label(a.getString(R.string.inv_buyer_name), 13f, p.muted), ui.lp(bottom = 4))
        col.addView(buyerName, ui.lp(bottom = 12))
        col.addView(ui.label(a.getString(R.string.inv_items), 17f, bold = true), ui.lp(bottom = 8))
        col.addView(itemContainer)
        col.addView(ui.outlineButton(a.getString(R.string.inv_add_item)) { addItem(); refreshTotal() }, ui.lp(top = 4, bottom = 12))
        col.addView(moreButton, ui.lp(bottom = 10))
        col.addView(moreContainer)

        val frame = FrameLayout(a)
        val scroll = ScrollView(a).apply { addView(col) }
        frame.addView(scroll)
        val bar = ui.card().apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
            elevation = dp(6).toFloat()
            addView(ui.label(a.getString(R.string.inv_grand_total), 12f, p.muted))
            addView(totalLabel, ui.lp(top = 2))
        }
        val params = FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM)
        frame.addView(bar, params)
        val saveButton = ui.primaryButton(a.getString(R.string.save)) { save() }
        bar.addView(saveButton, ui.lp(top = 8))
        a.onBack = { if (existing != null) showDetail(existing.first, existing.third) else showList() }
        a.show(frame)
    }

    private fun showDetail(id: String, invoice: Invoice) {
        a.onBack = { showList() }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        col.addView(header(a.getString(R.string.inv_detail_title)) { showList() }, ui.lp(bottom = 12))

        val sheet = ui.card().apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(ui.label(a.getString(R.string.inv_form_title), 20f, bold = true, userText = true).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            })
            addView(ui.label(a.getString(R.string.inv_serial_date, Lang.isolate(invoice.serial), dateText(invoice)), 14f), ui.lp(top = 8))
        }
        val boxes = ui.row()
        val seller = ui.card()
        seller.addView(ui.label(a.getString(R.string.inv_seller), 13f, p.muted))
        seller.addView(ui.label(invoice.seller.name, 16f, bold = true, userText = true), ui.lp(top = 4))
        if (invoice.seller.nationalId.isNotEmpty()) seller.addView(ui.label(invoice.seller.nationalId, 13f), ui.lp(top = 4))
        val buyer = ui.card()
        buyer.addView(ui.label(a.getString(R.string.inv_buyer), 13f, p.muted))
        buyer.addView(ui.label(invoice.buyer.name, 16f, bold = true, userText = true), ui.lp(top = 4))
        if (invoice.buyer.nationalId.isNotEmpty()) buyer.addView(ui.label(invoice.buyer.nationalId, 13f), ui.lp(top = 4))
        boxes.addView(seller, ui.lp(width = 0, weight = 1f, end = 6))
        boxes.addView(buyer, ui.lp(width = 0, weight = 1f, start = 6))
        sheet.addView(boxes, ui.lp(top = 10))

        val table = ui.row()
        table.layoutDirection = View.LAYOUT_DIRECTION_RTL
        val headers = listOf(
            R.string.inv_col_row, R.string.inv_col_code, R.string.inv_col_description,
            R.string.inv_col_quantity, R.string.inv_col_unit, R.string.inv_col_price,
            R.string.inv_col_total, R.string.inv_col_discount, R.string.inv_col_after,
            R.string.inv_col_tax, R.string.inv_col_grand,
        )
        headers.forEach { res ->
            table.addView(ui.label(a.getString(res), 12f, p.muted, bold = true).apply {
                setPadding(dp(8), dp(8), dp(8), dp(8))
                minimumWidth = dp(if (res == R.string.inv_col_description) 180 else 70)
            })
        }
        val tableCard = ui.card().apply { addView(table) }
        val tableScroll = HorizontalScrollView(a).apply {
            isHorizontalScrollBarEnabled = true
            addView(tableCard)
        }
        sheet.addView(tableScroll, ui.lp(top = 10))

        invoice.items.forEachIndexed { index, item ->
            val row = ui.row()
            row.layoutDirection = View.LAYOUT_DIRECTION_RTL
            listOf(
                (index + 1).toString(), item.productCode, item.description,
                item.quantity.stripTrailingZeros().toPlainString(), item.unit,
                amount(item.unitPrice), amount(item.lineTotal()),
                amount(item.discountAmount()), amount(item.afterDiscount()),
                amount(item.taxAmount()), amount(item.grandTotal()),
            ).forEach { value ->
                row.addView(ui.label(Lang.localizeDigits(value, tag()), 12f, userText = true).apply {
                    setPadding(dp(8), dp(6), dp(8), dp(6))
                    minimumWidth = dp(70)
                })
            }
            tableCard.addView(row)
        }

        val totals = invoice.totals()
        fun totalLine(label: Int, value: BigDecimal) {
            val line = ui.row()
            line.addView(ui.label(a.getString(label), 13f, p.muted), ui.lp(width = 0, weight = 1f))
            line.addView(ui.label(money(value), 14f, bold = true), ui.lp(width = WRAP))
            sheet.addView(line, ui.lp(top = 6))
        }
        totalLine(R.string.inv_line_total, totals.lineTotal)
        totalLine(R.string.inv_discount_total, totals.discount)
        totalLine(R.string.inv_after_discount, totals.afterDiscount)
        totalLine(R.string.inv_tax_total, totals.tax)
        totalLine(R.string.inv_grand_total, totals.grandTotal)

        val paymentLabel = if (invoice.payment == InvoicePayment.CASH) R.string.inv_payment_cash else R.string.inv_payment_non_cash
        sheet.addView(ui.label(a.getString(R.string.inv_payment_terms, a.getString(paymentLabel)), 14f), ui.lp(top = 10))
        if (invoice.notes.isNotBlank()) sheet.addView(ui.label(a.getString(R.string.inv_notes) + ": " + invoice.notes, 14f, userText = true), ui.lp(top = 8))
        val signatures = ui.row()
        signatures.addView(ui.label(a.getString(R.string.inv_buyer_signature), 13f), ui.lp(width = 0, weight = 1f, end = 12))
        signatures.addView(ui.label(a.getString(R.string.inv_seller_signature), 13f), ui.lp(width = 0, weight = 1f, start = 12))
        sheet.addView(signatures, ui.lp(top = 24))
        col.addView(sheet, ui.lp(bottom = 12))

        val actions = ui.row()
        actions.addView(ui.primaryButton(a.getString(R.string.inv_pdf)) {
            a.inBackground(
                work = { exportInvoicePdf(a, safeName("invoice-${invoice.serial}", "invoice"), invoice) },
                done = { folder -> a.toast(a.getString(R.string.saved_to, Lang.isolate(folder))) },
            )
        }, ui.lp(width = 0, weight = 1f, end = 6))
        actions.addView(ui.outlineButton(a.getString(R.string.inv_duplicate)) {
            load { rows ->
                val copy = invoice.copy(serial = nextSerial(rows), date = JalaliDate.today(invoice.calendar))
                withShopName { showForm(null, rows, copy) }
            }
        }, ui.lp(width = 0, weight = 1f, start = 6))
        col.addView(actions, ui.lp(bottom = 10))

        val editDelete = ui.row()
        editDelete.addView(ui.outlineButton(a.getString(R.string.bd_edit)) {
            load { rows -> showForm(Triple(id, invoice.buyer.name, invoice), rows) }
        }, ui.lp(width = 0, weight = 1f, end = 6))
        editDelete.addView(ui.dangerButton(a.getString(R.string.inv_delete)) {
            AlertDialog.Builder(a)
                .setMessage(a.getString(R.string.inv_delete_confirm))
                .setPositiveButton(a.getString(R.string.delete)) { _, _ ->
                    a.inBackground(
                        work = { NativeVault.delete(id); NativeVault.list() },
                        done = { a.notes = it; showList() },
                    )
                }
                .setNegativeButton(a.getString(R.string.cancel), null)
                .show()
        }, ui.lp(width = 0, weight = 1f, start = 6))
        col.addView(editDelete)
        a.show(a.scrolled(col))
    }
}
