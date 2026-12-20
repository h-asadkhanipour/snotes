package app.snotes

import java.math.BigInteger
import java.util.Locale

/** All details of one debit card. The number is up to 16 ASCII digits, without spaces. */
data class CardData(
    val number: String = "",
    val owner: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val sheba: String = "",
    val account: String = "",
    val bank: String = "",
) {
    fun isEmpty(): Boolean =
        number.isBlank() && owner.isBlank() && expiry.isBlank() && cvv.isBlank() &&
            sheba.isBlank() && account.isBlank() && bank.isBlank()
}

class CardDataSplit(val data: CardData, val rest: String)

private val CARD_KEYS = listOf("card", "owner", "expiry", "cvv2", "sheba", "account", "bank")

private fun oneLine(text: String): String = text.replace('\r', ' ').replace('\n', ' ').trim()

/**
 * Reads the block of card lines at the top of a note body. The block must start with the
 * `Card:` line and ends at the first line that is not one of the known keys, so ordinary
 * text is never swallowed.
 */
fun splitCardData(body: String): CardDataSplit {
    val lines = body.split("\n")
    if (!lines[0].trimStart().lowercase(Locale.ROOT).startsWith("card:")) {
        return CardDataSplit(CardData(), body)
    }
    val values = HashMap<String, String>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val colon = line.indexOf(':')
        if (colon < 0) break
        val key = line.substring(0, colon).trim().lowercase(Locale.ROOT)
        if (key !in CARD_KEYS || key in values) break
        values[key] = line.substring(colon + 1).trim()
        i++
    }
    val data = CardData(
        number = cardDigits(values["card"].orEmpty()),
        owner = values["owner"].orEmpty(),
        expiry = values["expiry"].orEmpty(),
        cvv = values["cvv2"].orEmpty(),
        sheba = values["sheba"].orEmpty(),
        account = values["account"].orEmpty(),
        bank = values["bank"].orEmpty(),
    )
    return CardDataSplit(data, lines.drop(i).joinToString("\n"))
}

/** Puts the card lines in front of [rest]. Empty data leaves [rest] unchanged. */
fun joinCardData(data: CardData, rest: String): String {
    if (data.isEmpty()) return rest
    val sb = StringBuilder("Card:")
    val formatted = formatCard(data.number)
    if (formatted.isNotEmpty()) sb.append(' ').append(formatted)
    fun add(key: String, value: String) {
        val v = oneLine(value)
        if (v.isNotEmpty()) sb.append('\n').append(key).append(": ").append(v)
    }
    add("Owner", data.owner)
    add("Expiry", data.expiry)
    add("CVV2", data.cvv)
    add("Sheba", data.sheba)
    add("Account", data.account)
    add("Bank", data.bank)
    sb.append('\n').append(rest)
    return sb.toString()
}

/** The Luhn checksum of a card number given as ASCII digits. */
fun isValidLuhn(digits: String): Boolean {
    if (digits.length < 12 || digits.any { it !in '0'..'9' }) return false
    var sum = 0
    var double = false
    for (i in digits.indices.reversed()) {
        var d = digits[i] - '0'
        if (double) {
            d *= 2
            if (d > 9) d -= 9
        }
        sum += d
        double = !double
    }
    return sum % 10 == 0
}

/** Upper case, ASCII digits, no spaces or dashes. 24 bare digits get the `IR` prefix. */
fun shebaNormalized(text: String): String {
    val cleaned = JalaliDate.asciiDigits(text).filter { !it.isWhitespace() && it != '-' }
        .uppercase(Locale.ROOT)
    return if (cleaned.length == 24 && cleaned.all { it in '0'..'9' }) "IR$cleaned" else cleaned
}

/** `IR` plus 24 digits with a correct mod 97 check. */
fun isValidSheba(text: String): Boolean {
    val n = shebaNormalized(text)
    if (!Regex("IR[0-9]{24}").matches(n)) return false
    val rearranged = n.substring(4) + "1827" + n.substring(2, 4)
    return BigInteger(rearranged).mod(BigInteger.valueOf(97)) == BigInteger.ONE
}

/** `MM/YY` from `MM/YY` or `MM/YYYY` (Persian digits accepted), or null if it is not a date. */
fun normalizeExpiry(text: String): String? {
    val m = Regex("^([0-9]{1,2})\\s*/\\s*([0-9]{2}|[0-9]{4})$")
        .matchEntire(JalaliDate.asciiDigits(text.trim())) ?: return null
    val month = m.groupValues[1].toInt()
    if (month !in 1..12) return null
    val year = m.groupValues[2].takeLast(2)
    return "%02d/%s".format(Locale.US, month, year)
}
