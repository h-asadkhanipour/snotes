package app.snotes

import java.util.Locale

/** What could be read from the text of a card photo. Empty means not found. */
data class ScanResult(
    val number: String = "",
    val expiry: String = "",
    val cvv: String = "",
    val sheba: String = "",
    val owner: String = "",
) {
    fun isEmpty(): Boolean =
        number.isEmpty() && expiry.isEmpty() && cvv.isEmpty() && sheba.isEmpty() && owner.isEmpty()
}

private val SHEBA_RE = Regex("IR\\s*[0-9]{2}(?:\\s*[0-9]){22}", RegexOption.IGNORE_CASE)
private val NUMBER_RE = Regex("(?<![0-9])(?:[0-9][ -]?){15}[0-9](?![0-9])")
private val EXPIRY_RE = Regex("(?<![0-9])(0[1-9]|1[0-2])\\s*/\\s*([0-9]{4}|[0-9]{2})(?![0-9])")
private val CVV_RE = Regex("CVV2?\\D{0,4}?([0-9]{3,4})(?![0-9])", RegexOption.IGNORE_CASE)
private val OWNER_RE = Regex("[A-Z]{2,}(?: [A-Z.]{1,}){1,3}")
private val NOT_A_NAME = setOf(
    "BANK", "CARD", "DEBIT", "CREDIT", "VISA", "MASTERCARD", "VALID", "THRU", "EXPIRES",
    "GOOD", "FROM", "MEMBER", "SINCE", "SHETAB", "PLATINUM", "GOLD", "CLASSIC", "ELECTRON",
)

/** Reads number, expiry, CVV2, Sheba and owner from recognized text. Best effort only. */
fun parseCardText(text: String): ScanResult {
    var work = text

    val shebaMatch = SHEBA_RE.find(work)
    val sheba = shebaMatch?.let { shebaNormalized(it.value) }.orEmpty()
    if (shebaMatch != null) work = work.replace(shebaMatch.value, " ")

    val numbers = NUMBER_RE.findAll(work).map { it.value to it.value.filter { c -> c in '0'..'9' } }.toList()
    val chosen = numbers.firstOrNull { isValidLuhn(it.second) } ?: numbers.firstOrNull()
    val number = chosen?.second.orEmpty()
    if (chosen != null) work = work.replace(chosen.first, " ")

    val expiryMatch = EXPIRY_RE.find(work)
    val expiry = expiryMatch?.let { normalizeExpiry(it.value) }.orEmpty()

    val cvv = CVV_RE.find(work)?.groupValues?.get(1).orEmpty()

    val names = text.lines().map { it.trim() }.filter { line ->
        OWNER_RE.matches(line) && line.split(' ').none { it in NOT_A_NAME }
    }
    val owner = if (names.size == 1) names[0] else ""

    return ScanResult(number, expiry, cvv, sheba, owner.uppercase(Locale.ROOT))
}

/** Fills only the fields that are still empty; typed text is never overwritten. */
fun ScanResult.mergeInto(data: CardData): CardData = data.copy(
    number = data.number.ifEmpty { number },
    expiry = data.expiry.ifEmpty { expiry },
    cvv = data.cvv.ifEmpty { cvv },
    sheba = data.sheba.ifEmpty { sheba },
    owner = data.owner.ifEmpty { owner },
)
