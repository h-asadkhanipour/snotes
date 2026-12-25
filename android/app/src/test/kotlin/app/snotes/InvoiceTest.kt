package app.snotes

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class InvoiceTest {
    @Test
    fun discountTaxAndRoundingAreCalculatedPerLine() {
        val item = InvoiceItem(
            description = "Food",
            quantity = BigDecimal("2"),
            unitPrice = BigDecimal("123456"),
            discountRate = BigDecimal("10"),
            taxRate = BigDecimal("9"),
        )

        assertEquals(BigDecimal("246912"), item.lineTotal())
        assertEquals(BigDecimal("24691"), item.discountAmount())
        assertEquals(BigDecimal("222221"), item.afterDiscount())
        assertEquals(BigDecimal("20000"), item.taxAmount())
        assertEquals(BigDecimal("242221"), item.grandTotal())
    }

    @Test
    fun totalsSumRoundedLines() {
        val first = InvoiceItem("A", BigDecimal("1.5"), BigDecimal("100.49"), taxRate = BigDecimal("10"))
        val second = InvoiceItem("B", BigDecimal("2"), BigDecimal("50"), discountRate = BigDecimal("20"), taxRate = BigDecimal("5"))

        val totals = calculateInvoiceTotals(listOf(first, second))

        assertEquals(BigDecimal("251"), totals.lineTotal)
        assertEquals(BigDecimal("20"), totals.discount)
        assertEquals(BigDecimal("231"), totals.afterDiscount)
        assertEquals(BigDecimal("19"), totals.tax)
        assertEquals(BigDecimal("250"), totals.grandTotal)
    }

    @Test
    fun invoiceRoundTripsThroughVaultBody() {
        val invoice = Invoice(
            serial = "1001",
            date = CalDate(1405, 10, 3),
            calendar = CalKind.JALALI,
            seller = InvoiceParty("شرکت دستپخت مادر بزرگ", postalCode = "1234567890"),
            buyer = InvoiceParty("Buyer", address = "Tehran|test"),
            items = listOf(InvoiceItem("Tea\npackage", BigDecimal("2"), BigDecimal("50000"), discountRate = BigDecimal("5"), taxRate = BigDecimal("9"))),
            payment = InvoicePayment.CASH,
            notes = "Pay in 7 days",
        )

        val parsed = Invoice.parse("Buyer", invoice.toBody())

        assertEquals(invoice.serial, parsed?.serial)
        assertEquals(invoice.seller.name, parsed?.seller?.name)
        assertEquals(invoice.buyer.address, parsed?.buyer?.address)
        assertEquals(invoice.items[0].description, parsed?.items?.get(0)?.description)
        assertEquals(invoice.totals().grandTotal, parsed?.totals()?.grandTotal)
        assertEquals("", parsed?.manager)
        assertEquals("Sara", Invoice.parse("Buyer", invoice.copy(manager = "Sara").toBody())?.manager)
    }
}
