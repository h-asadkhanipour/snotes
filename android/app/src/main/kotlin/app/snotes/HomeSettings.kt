package app.snotes

/** Reserved category of the one encrypted note that keeps the home screen settings. */
const val SETTINGS_CATEGORY = "app settings"

/** Category of notes made with the plus button on the home screen. */
const val FAST_CATEGORY = "Fast notes"

/** True for the fast-note category in either language. */
fun isFastCategory(category: String): Boolean =
    category.trim().lowercase() in setOf(FAST_CATEGORY.lowercase(), "یادداشت سریع", "یادداشت‌های سریع")

fun isSettingsCategory(category: String): Boolean = category.trim().lowercase() == SETTINGS_CATEGORY

private const val KEY_PIN = "pin"
private const val KEY_CATEGORY = "category"
private const val KEY_SELLER_NAME = "seller name"
private const val KEY_SELLER_ECONOMIC = "seller economic code"
private const val KEY_SELLER_NATIONAL = "seller national id"
private const val KEY_SELLER_PROVINCE = "seller province"
private const val KEY_SELLER_CITY = "seller city"
private const val KEY_SELLER_POSTAL = "seller postal code"
private const val KEY_SELLER_ADDRESS = "seller address"
private const val KEY_SELLER_PHONE = "seller phone"
private const val KEY_SELLER_MANAGER = "seller manager"
private const val HEADER = "Home: 1"

/**
 * Pinned tiles and the categories that keep a tile while they have no notes.
 * Stored as the body of the reserved note:
 *
 *     Home: 1
 *     Pin: cards
 *     Category: todo
 */
data class HomeSettings(
    val pins: List<String> = emptyList(),
    val categories: List<String> = emptyList(),
    val sellerName: String = "",
    val sellerEconomicCode: String = "",
    val sellerNationalId: String = "",
    val sellerProvince: String = "",
    val sellerCity: String = "",
    val sellerPostalCode: String = "",
    val sellerAddress: String = "",
    val sellerPhone: String = "",
    val sellerManager: String = "",
) {
    fun isPinned(category: String): Boolean = pins.any { it.equals(category.trim(), ignoreCase = true) }

    fun pinIndex(category: String): Int = pins.indexOfFirst { it.equals(category.trim(), ignoreCase = true) }

    fun withPin(category: String, pinned: Boolean): HomeSettings {
        val key = category.trim()
        if (key.isEmpty()) return this
        val rest = pins.filterNot { it.equals(key, ignoreCase = true) }
        return copy(pins = if (pinned) rest + key else rest)
    }

    fun withCategory(category: String): HomeSettings {
        val key = category.trim()
        if (key.isEmpty() || isSettingsCategory(key)) return this
        if (categories.any { it.equals(key, ignoreCase = true) }) return this
        return copy(categories = categories + key)
    }

    fun withoutCategory(category: String): HomeSettings {
        val key = category.trim()
        return copy(
            pins = pins.filterNot { it.equals(key, ignoreCase = true) },
            categories = categories.filterNot { it.equals(key, ignoreCase = true) },
        )
    }

    fun toBody(): String {
        val sb = StringBuilder(HEADER)
        for (p in pins) sb.append("\nPin: ").append(p.replace('\n', ' ').trim())
        for (c in categories) sb.append("\nCategory: ").append(c.replace('\n', ' ').trim())
        fun line(key: String, value: String) {
            if (value.trim().isNotEmpty()) sb.append("\n").append(key).append(": ").append(value.replace('\n', ' ').trim())
        }
        line(KEY_SELLER_NAME, sellerName)
        line(KEY_SELLER_ECONOMIC, sellerEconomicCode)
        line(KEY_SELLER_NATIONAL, sellerNationalId)
        line(KEY_SELLER_PROVINCE, sellerProvince)
        line(KEY_SELLER_CITY, sellerCity)
        line(KEY_SELLER_POSTAL, sellerPostalCode)
        line(KEY_SELLER_ADDRESS, sellerAddress)
        line(KEY_SELLER_PHONE, sellerPhone)
        line(KEY_SELLER_MANAGER, sellerManager)
        return sb.toString()
    }

    fun invoiceSeller(): InvoiceParty = InvoiceParty(
        sellerName,
        sellerEconomicCode,
        sellerNationalId,
        sellerProvince,
        sellerCity,
        sellerPostalCode,
        sellerAddress,
        sellerPhone,
    )

    fun withInvoiceSeller(seller: InvoiceParty): HomeSettings = copy(
        sellerName = seller.name,
        sellerEconomicCode = seller.economicCode,
        sellerNationalId = seller.nationalId,
        sellerProvince = seller.province,
        sellerCity = seller.city,
        sellerPostalCode = seller.postalCode,
        sellerAddress = seller.address,
        sellerPhone = seller.phone,
    )

    companion object {
        /** Unknown or broken lines are ignored, so an older or newer app never fails on them. */
        fun parse(body: String): HomeSettings {
            var settings = HomeSettings()
            for (line in body.lines()) {
                val colon = line.indexOf(':')
                if (colon < 0) continue
                val key = line.substring(0, colon).trim().lowercase()
                val value = line.substring(colon + 1).trim()
                if (value.isEmpty()) continue
                settings = when (key) {
                    KEY_PIN -> settings.withPin(value, true)
                    KEY_CATEGORY -> settings.withCategory(value)
                    KEY_SELLER_NAME -> settings.copy(sellerName = value)
                    KEY_SELLER_ECONOMIC -> settings.copy(sellerEconomicCode = value)
                    KEY_SELLER_NATIONAL -> settings.copy(sellerNationalId = value)
                    KEY_SELLER_PROVINCE -> settings.copy(sellerProvince = value)
                    KEY_SELLER_CITY -> settings.copy(sellerCity = value)
                    KEY_SELLER_POSTAL -> settings.copy(sellerPostalCode = value)
                    KEY_SELLER_ADDRESS -> settings.copy(sellerAddress = value)
                    KEY_SELLER_PHONE -> settings.copy(sellerPhone = value)
                    KEY_SELLER_MANAGER -> settings.copy(sellerManager = value)
                    else -> settings
                }
            }
            return settings
        }
    }
}
