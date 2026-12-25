package app.snotes

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

object NumberWords {
    private val ones = arrayOf(
        "", "یک", "دو", "سه", "چهار", "پنج", "شش", "هفت", "هشت", "نه", "ده",
        "یازده", "دوازده", "سیزده", "چهارده", "پانزده", "شانزده", "هفده", "هجده", "نوزده",
    )
    private val tens = arrayOf("", "", "بیست", "سی", "چهل", "پنجاه", "شصت", "هفتاد", "هشتاد", "نود")
    private val hundreds = arrayOf(
        "", "صد", "دویست", "سیصد", "چهارصد", "پانصد", "ششصد", "هفتصد", "هشتصد", "نهصد",
    )
    private val scales = arrayOf("", "هزار", "میلیون", "میلیارد", "تریلیون")
    private val thousand = BigInteger.valueOf(1000)

    private fun underThousand(n: Int): String {
        val parts = ArrayList<String>()
        val h = n / 100
        val t = n % 100
        if (h > 0) parts.add(hundreds[h])
        if (t in 1..19) {
            parts.add(ones[t])
        } else if (t >= 20) {
            parts.add(tens[t / 10])
            if (t % 10 > 0) parts.add(ones[t % 10])
        }
        return parts.joinToString(" و ")
    }

    fun words(value: BigInteger): String {
        if (value.signum() == 0) return "صفر"
        if (value.signum() < 0) return "منفی " + words(value.negate())
        val groups = ArrayList<Int>()
        var rest = value
        while (rest.signum() > 0) {
            val qr = rest.divideAndRemainder(thousand)
            groups.add(qr[1].toInt())
            rest = qr[0]
        }
        if (groups.size > scales.size) return value.toString()
        val parts = ArrayList<String>()
        for (i in groups.indices.reversed()) {
            val g = groups[i]
            if (g == 0) continue
            parts.add(
                when {
                    i == 0 -> underThousand(g)
                    i == 1 && g == 1 -> scales[1]
                    else -> underThousand(g) + " " + scales[i]
                },
            )
        }
        return parts.joinToString(" و ")
    }

    fun totalInWords(amount: BigDecimal, toman: Boolean): String {
        val negative = amount.signum() < 0
        val rial = (if (toman) amount.abs().multiply(BigDecimal.TEN) else amount.abs())
            .setScale(0, RoundingMode.HALF_UP).toBigInteger()
        val text = if (!toman) {
            words(rial) + " ریال"
        } else {
            val qr = rial.divideAndRemainder(BigInteger.TEN)
            val whole = qr[0]
            val rem = qr[1]
            when {
                rem.signum() == 0 -> words(whole) + " تومان"
                whole.signum() == 0 -> words(rem) + " ریال"
                else -> words(whole) + " تومان و " + words(rem) + " ریال"
            }
        }
        return if (negative && rial.signum() != 0) "منفی $text" else text
    }
}
