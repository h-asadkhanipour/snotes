package app.snotes

/** Number of items in the string-array `bank_names`. Every index below must be smaller. */
const val BANK_COUNT = 31

/**
 * First 6 digits of Iranian cards, mapped to the index in `bank_names`. The guess is only a
 * suggestion: the bank field stays editable.
 *
 * 0 Melli, 1 Mellat, 2 Tejarat, 3 Saderat, 4 Sepah, 5 Refah, 6 Keshavarzi, 7 Maskan,
 * 8 Parsian, 9 Pasargad, 10 Saman, 11 Eghtesad Novin, 12 Karafarin, 13 Sina, 14 Shahr,
 * 15 Ayandeh, 16 Dey, 17 Post Bank, 18 Sanat o Madan, 19 Tosee Saderat, 20 Tosee Taavon,
 * 21 Sarmayeh, 22 Ghavamin, 23 Ansar, 24 Iran Zamin, 25 Mehr Iran, 26 Gardeshgari,
 * 27 Hekmat, 28 Kosar, 29 Noor, 30 Mehr Eqtesad.
 */
private val BANK_PREFIXES: Map<String, Int> = mapOf(
    "603799" to 0,
    "610433" to 1, "991975" to 1,
    "585983" to 2, "627353" to 2,
    "603769" to 3,
    "589210" to 4,
    "589463" to 5,
    "603770" to 6, "639217" to 6,
    "628023" to 7,
    "622106" to 8, "627884" to 8, "639194" to 8,
    "502229" to 9, "639347" to 9,
    "621986" to 10,
    "627412" to 11,
    "627488" to 12,
    "639346" to 13,
    "502806" to 14, "504706" to 14,
    "636214" to 15,
    "502938" to 16,
    "627760" to 17,
    "627961" to 18,
    "627648" to 19,
    "502908" to 20,
    "639607" to 21,
    "639599" to 22,
    "627381" to 23,
    "505785" to 24,
    "606373" to 25,
    "505416" to 26,
    "636949" to 27,
    "505801" to 28,
    "507677" to 29,
    "639370" to 30,
)

/** Index into `bank_names` for a card number, or null when the bank is not known. */
fun bankIndexForCard(number: String): Int? {
    val digits = cardDigits(number)
    if (digits.length < 6) return null
    return BANK_PREFIXES[digits.substring(0, 6)]
}

/** For tests: every index the table uses. */
internal fun bankIndexesInTable(): Collection<Int> = BANK_PREFIXES.values
