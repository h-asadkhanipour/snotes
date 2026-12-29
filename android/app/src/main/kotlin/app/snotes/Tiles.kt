package app.snotes

import android.content.res.ColorStateList
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import java.util.Locale

/** The vector icon of the usual categories. Any other category gets a folder. */
fun categoryIcon(category: String): Int = when (category.trim().lowercase(Locale.ROOT)) {
    "drafts" -> R.drawable.ic_cat_draft
    "fast notes", "یادداشت سریع", "یادداشت‌های سریع" -> R.drawable.ic_cat_bolt
    "cheques" -> R.drawable.ic_cat_cheque
    "invoices" -> R.drawable.ic_cat_receipt
    "bank debts" -> R.drawable.ic_cat_bank
    "people debts" -> R.drawable.ic_cat_people
    "cards", "card", "credit cards", "credit card", "کارت", "کارت\u200cها", "کارتها" -> R.drawable.ic_cat_card
    "receipts", "receipt", "رسید", "رسیدها" -> R.drawable.ic_cat_receipt
    "expenses", "expense", "household", "household expenses", "هزینه", "هزینه\u200cها", "هزینهها" -> R.drawable.ic_cat_money
    "rent", "landlord", "payments", "landlord payments", "اجاره" -> R.drawable.ic_cat_home
    "todo", "to-do", "todos", "tasks", "کار", "کارها", "لیست کارها" -> R.drawable.ic_cat_check
    else -> R.drawable.ic_cat_folder
}

/** One tile of the home screen: a category with its icon, name and note count. */
fun Ui.tile(
    category: String,
    count: Int,
    conflicts: Int,
    displayName: String? = null,
    pinned: Boolean = false,
    onClick: () -> Unit,
): LinearLayout {
    val accent = p.accentFor(category)
    val tile = column()
    tile.background = shape(tint(accent, if (p.dark) 70 else 44), 20, tint(accent, 130))
    tile.setPadding(dp(10), dp(10), dp(10), dp(10))
    tile.gravity = Gravity.CENTER_HORIZONTAL

    val top = row()
    top.addView(View(tile.context), lp(width = 0, height = 1, weight = 1f))
    if (pinned) {
        val pin = ImageView(tile.context)
        pin.setImageResource(R.drawable.ic_pin)
        pin.contentDescription = tile.context.getString(R.string.pinned_tile_description)
        pin.imageTintList = ColorStateList.valueOf(p.text)
        top.addView(pin, lp(width = dp(18), height = dp(18), end = 6))
    }
    if (conflicts > 0) {
        top.addView(
            badge(tile.context.getString(R.string.conflict), p.danger, p.danger, userText = false),
            lp(width = WRAP),
        )
    }
    tile.addView(top, lp(width = MATCH, height = dp(24)))

    tile.addView(View(tile.context), lp(height = 0, weight = 1f))
    val icon = ImageView(tile.context)
    icon.setImageResource(categoryIcon(category))
    icon.imageTintList = ColorStateList.valueOf(p.primary)
    icon.setPadding(dp(8), dp(8), dp(8), dp(8))
    icon.background = shape(tint(accent, 80), 14)
    tile.addView(icon, lp(width = dp(48), height = dp(48)))
    // The icon and accent always use the stored category; only the shown name may differ.
    val shownName = displayName ?: category.ifEmpty { tile.context.getString(R.string.uncategorized) }
    val name = label(shownName, 17f, bold = true, userText = displayName == null && category.isNotEmpty())
    name.maxLines = 1
    name.ellipsize = TextUtils.TruncateAt.END
    name.gravity = Gravity.CENTER
    name.textAlignment = View.TEXT_ALIGNMENT_CENTER
    tile.addView(name, lp(width = MATCH, top = 6))
    val countText = tile.context.resources.getQuantityString(
        R.plurals.notes_count,
        count,
        Lang.localizeDigits(count.toString(), Lang.current(tile.context)),
    )
    val countView = label(countText, 13f, p.muted, userText = false)
    countView.gravity = Gravity.CENTER
    countView.textAlignment = View.TEXT_ALIGNMENT_CENTER
    tile.addView(countView, lp(width = MATCH, top = 2))
    tile.addView(View(tile.context), lp(height = 0, weight = 1f))

    ripple(tile, 20)
    tile.setOnClickListener { onClick() }
    return tile
}
