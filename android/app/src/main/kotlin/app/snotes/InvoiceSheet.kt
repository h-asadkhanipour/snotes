package app.snotes

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import java.math.BigDecimal

/**
 * Draws one A4 page (595 x 842) of an invoice in black and white, right to left.
 * The PDF export and the preview on the invoice screen both use it, so they match.
 * Amounts come in rial and are shown in the unit the user chose.
 */
object InvoiceSheet {
    const val WIDTH = 595
    const val HEIGHT = 842
    const val ROWS_PER_PAGE = 14

    private const val MARGIN = 30f
    private const val HEAD_H = 24f
    private const val ROW_H = 34f
    private const val TABLE_TOP = 110f

    /** Column widths from the right: row, description, quantity, unit price, total. */
    private val widths = floatArrayOf(30f, 215f, 60f, 110f, 120f)

    fun pageCount(invoice: Invoice): Int =
        maxOf(1, (invoice.items.size + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE)

    private fun paint(size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = size
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun text(
        canvas: Canvas,
        s: String,
        left: Float,
        right: Float,
        top: Float,
        paint: TextPaint,
        align: Layout.Alignment,
        maxLines: Int = Int.MAX_VALUE,
        boxHeight: Float = 0f,
    ): Float {
        if (s.isEmpty()) return 0f
        val width = (right - left).toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(s, 0, s.length, paint, width)
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        val y = if (boxHeight > 0f) top + (boxHeight - layout.height) / 2f else top
        canvas.save()
        canvas.translate(left, y)
        layout.draw(canvas)
        canvas.restore()
        return layout.height.toFloat()
    }

    fun draw(context: Context, canvas: Canvas, invoice: Invoice, page: Int) {
        val tag = Lang.current(context)
        val currency = Currency.saved(context)
        val unit = context.getString(currency.nameRes)
        fun digits(s: String) = Lang.localizeDigits(s, tag)
        fun money(rial: BigDecimal) = digits(formatAmount(currency.fromRial(rial), tag))
        val totals = invoice.totals()
        val pages = pageCount(invoice)

        val left = MARGIN
        val right = WIDTH - MARGIN
        val line = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val normal = paint(10f)
        val bold = paint(10f, true)
        val small = paint(9f)
        val smallBold = paint(9f, true)
        val centre = Layout.Alignment.ALIGN_CENTER
        val start = Layout.Alignment.ALIGN_NORMAL
        val end = Layout.Alignment.ALIGN_OPPOSITE

        canvas.drawColor(Color.WHITE)

        text(canvas, context.getString(R.string.inv_form_title), left, right, 22f, paint(18f, true), centre)
        text(canvas, invoice.seller.name, left, right, 48f, paint(14f, true), centre, 1)

        val bandTop = 74f
        val bandH = 26f
        canvas.drawRect(left, bandTop, right, bandTop + bandH, line)
        text(
            canvas, context.getString(R.string.inv_buyer) + ": " + invoice.buyer.name,
            left + 290f, right - 6f, bandTop, smallBold, start, 1, bandH,
        )
        text(
            canvas, context.getString(R.string.inv_serial) + ": " + digits(invoice.serial),
            left + 150f, left + 285f, bandTop, small, centre, 1, bandH,
        )
        text(
            canvas, context.getString(R.string.inv_date) + ": " + digits(JalaliDate.display(invoice.date)),
            left + 6f, left + 145f, bandTop, small, end, 1, bandH,
        )

        val bodyTop = TABLE_TOP + HEAD_H
        val bottom = bodyTop + ROWS_PER_PAGE * ROW_H
        canvas.drawRect(left, TABLE_TOP, right, bottom, line)
        canvas.drawLine(left, bodyTop, right, bodyTop, line)
        for (r in 1 until ROWS_PER_PAGE) {
            val y = bodyTop + r * ROW_H
            canvas.drawLine(left, y, right, y, line)
        }
        val edges = FloatArray(widths.size + 1)
        edges[0] = right
        for (i in widths.indices) edges[i + 1] = edges[i] - widths[i]
        for (i in 1 until widths.size) canvas.drawLine(edges[i], TABLE_TOP, edges[i], bottom, line)

        val headers = listOf(
            context.getString(R.string.inv_col_row),
            context.getString(R.string.inv_col_description),
            context.getString(R.string.inv_col_quantity),
            context.getString(R.string.inv_col_price),
            context.getString(R.string.inv_col_total) + " (" + unit + ")",
        )
        for (i in headers.indices) {
            text(canvas, headers[i], edges[i + 1] + 3f, edges[i] - 3f, TABLE_TOP, smallBold, centre, 2, HEAD_H)
        }

        for (r in 0 until ROWS_PER_PAGE) {
            val index = page * ROWS_PER_PAGE + r
            val top = bodyTop + r * ROW_H
            text(canvas, digits((index + 1).toString()), edges[1] + 2f, edges[0] - 2f, top, small, centre, 1, ROW_H)
            val item = invoice.items.getOrNull(index) ?: continue
            text(canvas, item.description, edges[2] + 5f, edges[1] - 5f, top, normal, start, 2, ROW_H)
            text(
                canvas, digits(item.quantity.stripTrailingZeros().toPlainString()),
                edges[3] + 3f, edges[2] - 3f, top, small, centre, 1, ROW_H,
            )
            text(canvas, money(item.unitPrice), edges[4] + 3f, edges[3] - 3f, top, small, centre, 1, ROW_H)
            text(canvas, money(item.lineTotal()), edges[5] + 3f, edges[4] - 3f, top, small, centre, 1, ROW_H)
        }

        if (page == pages - 1) {
            var y = bottom + 10f
            if (totals.discount.signum() != 0) {
                y += text(
                    canvas, context.getString(R.string.inv_discount_total) + ": " + money(totals.discount) + " " + unit,
                    left, right, y, normal, start, 1,
                ) + 4f
            }
            if (totals.tax.signum() != 0) {
                y += text(
                    canvas, context.getString(R.string.inv_tax_total) + ": " + money(totals.tax) + " " + unit,
                    left, right, y, normal, start, 1,
                ) + 4f
            }
            y += text(
                canvas, context.getString(R.string.inv_total_figures) + ": " + money(totals.grandTotal) + " " + unit,
                left, right, y, paint(11f, true), start, 1,
            ) + 5f
            if (tag == Lang.FA) {
                val words = NumberWords.totalInWords(currency.fromRial(totals.grandTotal), currency == Currency.TOMAN)
                y += text(
                    canvas, context.getString(R.string.inv_total_words) + ": " + words,
                    left, right, y, normal, start, 2,
                ) + 4f
            }
            val paymentName = context.getString(
                if (invoice.payment == InvoicePayment.CASH) R.string.inv_payment_cash else R.string.inv_payment_non_cash,
            )
            y += text(canvas, context.getString(R.string.inv_payment_terms, paymentName), left, right, y, normal, start, 1) + 4f
            if (invoice.notes.isNotBlank()) {
                y += text(
                    canvas, context.getString(R.string.inv_notes) + ": " + invoice.notes,
                    left, right, y, normal, start, 2,
                ) + 4f
            }
            val signY = maxOf(y + 8f, 764f)
            val half = (right - left) / 2f
            text(canvas, context.getString(R.string.inv_buyer_signature), left + half + 10f, right - 6f, signY, bold, start, 1)
            text(canvas, context.getString(R.string.inv_seller_signature), left + 6f, left + half - 10f, signY, bold, start, 1)
        }

        canvas.drawLine(left, 796f, right, 796f, line)
        val parts = ArrayList<String>()
        if (invoice.seller.address.isNotBlank()) {
            parts.add(context.getString(R.string.inv_footer_address) + ": " + invoice.seller.address)
        }
        if (invoice.seller.phone.isNotBlank()) {
            parts.add(context.getString(R.string.inv_footer_phone) + ": " + digits(invoice.seller.phone))
        }
        if (invoice.manager.isNotBlank()) {
            parts.add(context.getString(R.string.inv_footer_manager) + ": " + invoice.manager)
        }
        text(canvas, parts.joinToString("   |   "), left, right, 800f, small, start, 2)
        if (pages > 1) {
            text(canvas, digits("${page + 1} / $pages"), left, right, 826f, paint(8f), centre, 1)
        }
    }
}
