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
    "MELLI", "MELLAT", "SADERAT", "PASARGAD", "PARSIAN", "SAMAN", "TEJARAT", "REFAH",
    "KESHAVARZI", "SEPAH", "MASKAN", "SHAHR", "AYANDEH", "SINA", "KARAFARIN", "SARMAYEH",
    "NOVIN", "IRAN", "ISLAMIC", "REPUBLIC", "CVV", "CVV2", "EXP", "DATE", "SHABA",
)

// Four groups of four characters that may hold look-alike letters; at least 8 must be real digits.
private val LOOKALIKE_RE =
    Regex("(?<![0-9A-Za-z])[0-9OoIlSB]{4}(?:[ \\-\\r\\n]+[0-9OoIlSB]{4}){3}(?![0-9A-Za-z])")
private val SPACES_RE = Regex(" +")
private val EXPIRY_OK_RE = Regex("^(0[1-9]|1[0-2])/[0-9]{2}\$")

/** One line of recognized text with its box in the photo. */
data class OcrLine(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int)

/** Maps Persian and Arabic-Indic digits to 0-9; everything else stays. The text keeps its length. */
fun latinDigits(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        sb.append(
            when (ch) {
                in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                else -> ch
            },
        )
    }
    return sb.toString()
}

/** Joins lines into rows by position: lines whose vertical centers are close share a row, left to right. */
fun orderLines(lines: List<OcrLine>): String {
    val sorted = lines.sortedBy { it.top + it.bottom }
    val rows = ArrayList<ArrayList<OcrLine>>()
    var rowSum = 0.0
    for (line in sorted) {
        val center = (line.top + line.bottom) / 2.0
        val current = rows.lastOrNull()
        if (current != null) {
            val smaller = minOf(line.bottom - line.top, current.minOf { it.bottom - it.top })
            if (Math.abs(center - rowSum / current.size) < smaller / 2.0) {
                current.add(line)
                rowSum += center
                continue
            }
        }
        rows.add(arrayListOf(line))
        rowSum = center
    }
    return rows.joinToString("\n") { row -> row.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
}

private class NumberHit(val start: Int, val end: Int, val digits: String, val exact: Boolean)

private fun lookalikeDigit(c: Char): Char = when (c) {
    'O', 'o' -> '0'
    'I', 'l' -> '1'
    'S' -> '5'
    'B' -> '8'
    else -> c
}

/** Card number candidates in text order. Look-alike letters are mapped only inside a candidate. */
private fun numberHits(work: String): List<NumberHit> {
    val hits = ArrayList<NumberHit>()
    for (m in NUMBER_RE.findAll(work)) {
        hits.add(NumberHit(m.range.first, m.range.last + 1, m.value.filter { it in '0'..'9' }, true))
    }
    for (m in LOOKALIKE_RE.findAll(work)) {
        val raw = m.value.filter { it != ' ' && it != '-' && it != '\r' && it != '\n' }
        if (raw.count { it in '0'..'9' } < 8) continue
        hits.add(NumberHit(m.range.first, m.range.last + 1, raw.map { lookalikeDigit(it) }.joinToString(""), false))
    }
    return hits.sortedWith(compareBy({ it.start }, { !it.exact })).distinctBy { it.digits }
}

private fun cleanName(line: String): String {
    val sb = StringBuilder()
    for (c in line.uppercase(Locale.ROOT)) {
        if (c in 'A'..'Z' || c == ' ' || c == '.') sb.append(c)
    }
    return sb.toString().replace(SPACES_RE, " ").trim().trim('.').trim()
}

/** The best owner line, or "" when the best score is shared (the user types it then). */
private fun pickOwner(text: String, numberEnd: Int): String {
    val best = LinkedHashMap<String, Int>()
    var offset = 0
    for (raw in text.split('\n')) {
        val start = offset
        offset += raw.length + 1
        val line = cleanName(raw)
        if (!OWNER_RE.matches(line)) continue
        val words = line.split(' ')
        if (words.any { it in NOT_A_NAME }) continue
        var score = 0
        if (words.size in 2..3) score += 2
        if (numberEnd >= 0 && start >= numberEnd) score += 2
        if (words.all { w -> w.count { it in 'A'..'Z' } >= 2 }) score += 1
        val old = best[line]
        if (old == null || score > old) best[line] = score
    }
    if (best.isEmpty()) return ""
    val sorted = best.entries.sortedByDescending { it.value }
    if (sorted.size > 1 && sorted[1].value == sorted[0].value) return ""
    return sorted[0].key
}

/** Reads number, expiry, CVV2, Sheba and owner from recognized text. Best effort only. */
fun parseCardText(raw: String): ScanResult {
    val text = latinDigits(raw)
    var work = text

    val shebaMatch = SHEBA_RE.find(work)
    val sheba = shebaMatch?.let { shebaNormalized(it.value) }.orEmpty()
    if (shebaMatch != null) work = work.replaceRange(shebaMatch.range, " ".repeat(shebaMatch.value.length))

    val hits = numberHits(work)
    val chosen = hits.firstOrNull { isValidLuhn(it.digits) } ?: hits.firstOrNull { it.exact }
    val number = chosen?.digits.orEmpty()
    if (chosen != null) work = work.replaceRange(chosen.start, chosen.end, " ".repeat(chosen.end - chosen.start))

    val expiryMatch = EXPIRY_RE.find(work)
    val expiry = expiryMatch?.let { normalizeExpiry(it.value) }.orEmpty()

    val cvv = CVV_RE.find(work)?.groupValues?.get(1).orEmpty()

    val owner = pickOwner(text, chosen?.end ?: -1)

    return ScanResult(number, expiry, cvv, sheba, owner)
}

/** Fills only the fields that are still empty; typed text is never overwritten. */
fun ScanResult.mergeInto(data: CardData): CardData = data.copy(
    number = data.number.ifEmpty { number },
    expiry = data.expiry.ifEmpty { expiry },
    cvv = data.cvv.ifEmpty { cvv },
    sheba = data.sheba.ifEmpty { sheba },
    owner = data.owner.ifEmpty { owner },
)

private fun expiryOk(e: String): Boolean = EXPIRY_OK_RE.matches(e)

/** The most frequent value; on a tie the one seen first (the earlier pass). */
private fun mostFrequent(values: List<String>): String {
    val counts = LinkedHashMap<String, Int>()
    for (v in values) counts[v] = (counts[v] ?: 0) + 1
    return counts.entries.maxByOrNull { it.value }?.key.orEmpty()
}

private fun pickField(values: List<String>, valid: (String) -> Boolean): String {
    val filled = values.filter { it.isNotEmpty() }
    val good = filled.filter(valid)
    return mostFrequent(if (good.isNotEmpty()) good else filled)
}

/** Combines the passes: per field, valid values first, then the most frequent, ties to the earlier pass. */
fun pickBest(results: List<ScanResult>): ScanResult = ScanResult(
    number = pickField(results.map { it.number }) { isValidLuhn(it) },
    expiry = pickField(results.map { it.expiry }) { expiryOk(it) },
    cvv = pickField(results.map { it.cvv }) { true },
    sheba = pickField(results.map { it.sheba }) { isValidSheba(it) },
    owner = pickField(results.map { it.owner }) { true },
)

/** True when no further pass is needed: a Luhn-valid number, a valid expiry and an owner. */
fun scanComplete(r: ScanResult): Boolean =
    r.number.length == 16 && isValidLuhn(r.number) && expiryOk(r.expiry) && r.owner.isNotEmpty()
