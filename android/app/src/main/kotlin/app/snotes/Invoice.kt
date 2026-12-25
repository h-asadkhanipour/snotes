package app.snotes

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

const val INVOICE_CATEGORY = "invoices"

fun isInvoiceCategory(category: String): Boolean =
    category.trim().lowercase() == INVOICE_CATEGORY

data class InvoiceParty(
    val name: String,
    val economicCode: String = "",
    val nationalId: String = "",
    val province: String = "",
    val city: String = "",
    val postalCode: String = "",
    val address: String = "",
    val phone: String = "",
) {
    fun serialFields(): String = listOf(name, economicCode, nationalId, province, city, postalCode, address, phone)
        .joinToString("|") { escape(it) }

    fun toLine(prefix: String): String = "$prefix${serialFields()}"

    companion object {
        fun parse(line: String, prefix: String): InvoiceParty? {
            if (!line.startsWith(prefix)) return null
            val values = line.substring(prefix.length).split("|").map { unescape(it) }
            if (values.size != 8) return null
            return InvoiceParty(values[0], values[1], values[2], values[3], values[4], values[5], values[6], values[7])
        }
    }
}

data class InvoiceItem(
    val description: String,
    val quantity: BigDecimal,
    val unitPrice: BigDecimal,
    val productCode: String = "",
    val unit: String = "",
    val discountRate: BigDecimal = BigDecimal.ZERO,
    val taxRate: BigDecimal = BigDecimal.ZERO,
) {
    fun lineTotal(): BigDecimal =
        roundRial(quantity.multiply(unitPrice))

    fun discountAmount(): BigDecimal =
        roundRial(lineTotal().multiply(discountRate).divide(BigDecimal("100"), 6, RoundingMode.HALF_UP))

    fun afterDiscount(): BigDecimal = roundRial(lineTotal().subtract(discountAmount()))
    fun taxAmount(): BigDecimal =
        roundRial(afterDiscount().multiply(taxRate).divide(BigDecimal("100"), 6, RoundingMode.HALF_UP))

    fun grandTotal(): BigDecimal = roundRial(afterDiscount().add(taxAmount()))

    fun toLine(): String = listOf(
        description, quantity.toPlainString(), unitPrice.toPlainString(), productCode, unit,
        discountRate.toPlainString(), taxRate.toPlainString(),
    ).joinToString("|") { escape(it) }

    companion object {
        fun parse(line: String): InvoiceItem? {
            val values = line.split("|").map { unescape(it) }
            if (values.size != 7) return null
            val quantity = parseAmount(values[1]) ?: return null
            val price = parseAmount(values[2]) ?: return null
            val discount = parseAmount(values[5]) ?: BigDecimal.ZERO
            val tax = parseAmount(values[6]) ?: BigDecimal.ZERO
            if (quantity.signum() <= 0 || price.signum() < 0) return null
            if (discount.signum() < 0 || tax.signum() < 0) return null
            return InvoiceItem(values[0], quantity, price, values[3], values[4], discount, tax)
        }
    }
}

enum class InvoicePayment(val key: String) {
    CASH("cash"),
    NON_CASH("non_cash");

    companion object {
        fun fromKey(key: String): InvoicePayment? =
            values().firstOrNull { it.key == key.lowercase() }
    }
}

data class InvoiceTotals(
    val lineTotal: BigDecimal,
    val discount: BigDecimal,
    val afterDiscount: BigDecimal,
    val tax: BigDecimal,
    val grandTotal: BigDecimal,
)

fun calculateInvoiceTotals(items: List<InvoiceItem>): InvoiceTotals {
    var line = BigDecimal.ZERO
    var discount = BigDecimal.ZERO
    var after = BigDecimal.ZERO
    var tax = BigDecimal.ZERO
    var grand = BigDecimal.ZERO
    for (item in items) {
        line = line.add(item.lineTotal())
        discount = discount.add(item.discountAmount())
        after = after.add(item.afterDiscount())
        tax = tax.add(item.taxAmount())
        grand = grand.add(item.grandTotal())
    }
    return InvoiceTotals(roundRial(line), roundRial(discount), roundRial(after), roundRial(tax), roundRial(grand))
}

fun roundRial(value: BigDecimal): BigDecimal =
    value.setScale(0, RoundingMode.HALF_UP)

data class Invoice(
    val serial: String,
    val date: CalDate,
    val calendar: CalKind,
    val seller: InvoiceParty,
    val buyer: InvoiceParty,
    val items: List<InvoiceItem>,
    val payment: InvoicePayment,
    val notes: String = "",
    val manager: String = "",
) {
    fun totals(): InvoiceTotals = calculateInvoiceTotals(items)

    fun dateLocal(): LocalDate = JalaliDate.toLocal(date, calendar)

    fun toBody(): String {
        val lines = ArrayList<String>()
        lines.add("Invoice: 1")
        lines.add("Serial: ${escape(serial)}")
        lines.add("Calendar: ${calendar.key}")
        lines.add("Date: ${JalaliDate.format(date)}")
        lines.add("Payment: ${payment.key}")
        lines.add("Notes: ${escape(notes)}")
        if (manager.isNotBlank()) lines.add("Manager: ${escape(manager)}")
        lines.add(seller.toLine("Seller: "))
        lines.add(buyer.toLine("Buyer: "))
        lines.add("ItemCount: ${items.size}")
        items.forEach { lines.add("Item: ${it.toLine()}") }
        return lines.joinToString("\n")
    }

    companion object {
        fun parse(title: String, body: String): Invoice? {
            val values = mutableMapOf<String, String>()
            val items = ArrayList<InvoiceItem>()
            var seller: InvoiceParty? = null
            var buyer: InvoiceParty? = null
            var count: Int? = null
            for (line in body.lines()) {
                val colon = line.indexOf(':')
                if (colon < 0) continue
                val key = line.substring(0, colon).trim()
                val value = line.substring(colon + 1).trimStart()
                when (key) {
                    "Seller" -> seller = InvoiceParty.parse(line, "Seller: ")
                    "Buyer" -> buyer = InvoiceParty.parse(line, "Buyer: ")
                    "Item" -> InvoiceItem.parse(value)?.let(items::add)
                    "ItemCount" -> count = value.toIntOrNull()
                    else -> values[key.lowercase()] = unescape(value)
                }
            }
            if (values["invoice"] != "1") return null
            val serial = values["serial"]?.ifBlank { title } ?: title
            val calendar = CalKind.fromKey(values["calendar"] ?: "") ?: return null
            val date = JalaliDate.parse(values["date"] ?: "", calendar) ?: return null
            val payment = InvoicePayment.fromKey(values["payment"] ?: "") ?: return null
            val partySeller = seller ?: return null
            val partyBuyer = buyer ?: return null
            if (partyBuyer.name.isBlank()) return null
            if (count == null || count != items.size || items.isEmpty()) return null
            return Invoice(
                serial, date, calendar, partySeller, partyBuyer, items, payment,
                values["notes"].orEmpty(), values["manager"].orEmpty(),
            )
        }
    }
}

private fun escape(value: String): String =
    value.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n").replace("\r", "\\r")

private fun unescape(value: String): String {
    val out = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
        if (value[i] == '\\' && i + 1 < value.length) {
            when (value[i + 1]) {
                '\\' -> out.append('\\')
                'p' -> out.append('|')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> out.append(value[i]).append(value[i + 1])
            }
            i += 2
        } else {
            out.append(value[i])
            i++
        }
    }
    return out.toString()
}
