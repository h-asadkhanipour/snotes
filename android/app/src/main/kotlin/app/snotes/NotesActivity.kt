package app.snotes

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PersistableBundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.math.BigDecimal

private const val SOURCE_URL = "https://github.com/h-asadkhanipour/snotes"

// Unsaved new notes are kept as encrypted notes in this reserved category.
private const val DRAFT_CATEGORY = "Drafts"
private const val DRAFT_HEADER = "Draft category: "
private const val UNTITLED = "Untitled draft"
private const val DRAFT_DELAY_MS = 10_000L

// How long a shared receipt (or a scanned card) waits for the vault to be unlocked.
private const val SHARE_TTL_MS = 120_000L

private const val SCAN_REQUEST = 4711

/** The text read from a card photo, waiting for the vault to be unlocked. */
private class PendingScan(val result: ScanResult, val draftId: String?, val category: String, val at: Long)

/** Something another app shared into Secure Notes, for example a payment receipt. */
private class Shared(val text: String, val subject: String, val hasFile: Boolean)

private fun readShare(intent: Intent?): Shared? {
    if (intent == null || intent.action != Intent.ACTION_SEND) return null
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty().take(50_000)
    val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
    val hasFile = intent.hasExtra(Intent.EXTRA_STREAM)
    if (text.isBlank() && !hasFile) return null
    return Shared(text, subject, hasFile)
}

private fun EditText.onChanged(action: () -> Unit) {
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            action()
        }
    })
}

/**
 * The whole UI. It only shows what the Rust library returns and sends the user's
 * input back. Passphrases are never stored in plain text; the app locks itself
 * whenever it leaves the screen.
 *
 * Screens: unlock -> home (one tile per category) -> category (its notes, with a
 * total for money categories) -> editor. Settings and About are reachable from
 * the gear button, About also from the unlock screen.
 *
 * Drafts: while a new note is being written, its text is saved into the vault (so
 * encrypted) a few seconds after the last keystroke and again when the app leaves
 * the screen. Drafts show up as the "Drafts" tile after the next unlock.
 *
 * Export: one note, or a whole category, can be written as a text file or a PDF
 * into Downloads/SecureNotes. Those files are not encrypted, so the user confirms first.
 *
 * Sharing in: text shared from another app (a payment receipt, for example) waits in
 * memory until the vault is unlocked, then opens as a new receipt note.
 */
class NotesActivity : Activity() {

    internal lateinit var p: Palette
    internal lateinit var ui: Ui
    private lateinit var bio: Biometric
    private lateinit var host: LinearLayout

    internal val handler = Handler(Looper.getMainLooper())

    internal val debts by lazy { DebtsScreen(this) }
    internal val people by lazy { PeopleScreen(this) }
    internal val cheques by lazy { ChequesScreen(this) }
    internal val invoices by lazy { InvoicesScreen(this) }

    private var busy = false
    internal var onBack: (() -> Unit)? = null
    private var autoPrompt: (() -> Unit)? = null

    // Saves the draft of the editor that is on screen (new notes only).
    internal var editorFlush: (() -> Unit)? = null

    // Parsed items of todo notes; null means conflict or unreadable. Cleared whenever the note list is replaced.
    private val todoCache = HashMap<String, List<TodoItem>?>()

    internal var notes: List<NoteRow> = emptyList()
        set(value) {
            todoCache.clear()
            val row = value.firstOrNull { isSettingsCategory(it.category) }
            settingsRow = row
            homeSettings = row?.let { r ->
                runCatching {
                    HomeSettings.parse(NativeVault.show(r.id).firstOrNull { !it.deleted }?.body ?: "")
                }.getOrNull()
            } ?: HomeSettings()
            field = value.filter { !isSettingsCategory(it.category) }
        }
    internal var settingsRow: NoteRow? = null
    internal var homeSettings: HomeSettings = HomeSettings()
    private var openCategory: String? = null
    private var query = ""

    // Amounts of the open money category, filled in by a background thread.
    private var amountInfo: AmountInfo? = null
    private var screenId = 0

    // The list of the Done screen of a todo category, while that screen is shown.
    private var doneHost: LinearLayout? = null

    // A receipt or text that another app shared in, waiting for the vault to be unlocked.
    private var pendingShare: Shared? = null
    private var sharedAt = 0L

    // A card scan: the camera is open, the text is being read, or the text waits for the unlock.
    private var pendingScan: PendingScan? = null
    private var scanReading = false
    private var scanDraft: String? = null
    private var scanCategory = ""
    private var scanBanner: View? = null
    private var unlocked = false

    private companion object {
        // Keeps a shared receipt alive across the recreate() that applies a new language.
        private var carriedShare: Shared? = null
        private var carriedAt = 0L
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Lang.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // No screenshots, and no preview in the recent-apps list.
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE,
        )
        p = Palette.of(this)
        ui = Ui(this, p)
        bio = Biometric(this)
        sweepScanFiles(this)
        window.setBackgroundDrawable(ColorDrawable(p.bg))
        if (savedInstanceState == null) {
            readShare(intent)?.let { share ->
                pendingShare = share
                sharedAt = SystemClock.elapsedRealtime()
            }
        } else {
            carriedShare?.let { share ->
                pendingShare = share
                sharedAt = carriedAt
            }
            carriedShare = null
        }
        showStart()
    }

    /** Another app shared something while this one was already running. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val share = readShare(intent) ?: return
        pendingShare = share
        sharedAt = SystemClock.elapsedRealtime()
        lockNow()
    }

    /** The camera app came back. The photo is read in the background and then deleted. */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != SCAN_REQUEST) return
        if (resultCode != RESULT_OK) {
            sweepScanFiles(this)
            return
        }
        val draftId = scanDraft
        val category = scanCategory
        scanReading = true
        // The camera hid the app, so the vault is locked: show the unlock screen with its banner.
        if (!unlocked) showStart()
        recognizeCard(this) { result ->
            scanReading = false
            scanBanner?.visibility = View.GONE
            if (result == null) {
                toast(getString(R.string.scan_none))
                return@recognizeCard
            }
            val scan = PendingScan(result, draftId, category, SystemClock.elapsedRealtime())
            if (unlocked) openScanned(scan) else pendingScan = scan
        }
    }

    override fun onResume() {
        super.onResume()
        // Ask for the fingerprint as soon as the unlock screen is in front.
        val go = autoPrompt
        autoPrompt = null
        go?.invoke()
    }

    override fun onStop() {
        super.onStop()
        // A phone call, another app, the screen turning off: keep what was typed,
        // still encrypted, and only then lock.
        editorFlush?.invoke()
        // Auto-lock: wipe the vault from memory and drop the note views.
        bio.cancel()
        lockNow()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        val handler = onBack
        if (handler != null) handler() else super.onBackPressed()
    }

    // ---------------------------------------------------------------- helpers

    private fun dp(value: Int): Int = ui.dp(value)


    /** A whole number for display: Persian digits when the app language is Persian. */
    private fun num(n: Int): String = Lang.localizeDigits(n.toString(), Lang.current(this))

    /** A category name for display. Stored names stay as typed; only the empty and the reserved Drafts name are translated. */
    private fun displayCategory(category: String): String = when {
        category.isEmpty() -> getString(R.string.uncategorized)
        category == DRAFT_CATEGORY -> getString(R.string.drafts)
        isFastCategory(category) -> getString(R.string.fast_category)
        category == "cards" -> getString(R.string.cards_title)
        category == "todo" -> getString(R.string.todo_title)
        isRentCategory(category) -> getString(R.string.rent_title)
        else -> category
    }

    private fun prefs() = getSharedPreferences("snotes", Context.MODE_PRIVATE)

    private fun currentDir(): String =
        prefs().getString("dir", null) ?: File(filesDir, "vault").absolutePath

    internal fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    // ------------------------------------------------------------------ money

    internal fun currency(): Currency = Currency.saved(this)

    internal fun unitName(): String = getString(currency().nameRes)

    /** A stored toman amount for display, in the chosen unit and with its name. */
    internal fun shownMoney(toman: BigDecimal): String =
        formatAmount(currency().fromToman(toman), Lang.current(this)) + " " + unitName()

    /** A typed amount in the chosen unit, as it is stored (toman). Text that is not a number is only trimmed. */
    internal fun tomanAmount(typed: String): String {
        val plain = normalizeAmount(typed)
        return parseAmount(plain)?.let { currency().toToman(it).toPlainString() } ?: plain
    }

    @Suppress("DEPRECATION")
    internal fun show(view: View) {
        screenId++
        doneHost = null
        handler.removeCallbacksAndMessages(null)
        editorFlush = null
        setContentView(view)
        window.statusBarColor = p.bg
        window.navigationBarColor = p.bg
        val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (p.dark) 0 else mask, mask)
    }

    internal fun scrolled(content: View): ScrollView = ScrollView(this).apply {
        setBackgroundColor(p.bg)
        isFillViewport = true
        addView(content, FrameLayout.LayoutParams(MATCH, WRAP))
    }

    /** A scrolling screen with the round "+" button in the corner. */
    internal fun screen(col: LinearLayout, fabAction: () -> Unit): FrameLayout {
        val root = FrameLayout(this).apply { setBackgroundColor(p.bg) }
        root.addView(
            ScrollView(this).apply { addView(col, FrameLayout.LayoutParams(MATCH, WRAP)) },
            FrameLayout.LayoutParams(MATCH, MATCH),
        )
        root.addView(
            ui.fab(fabAction),
            FrameLayout.LayoutParams(dp(58), dp(58), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(dp(20), dp(20), dp(20), dp(24))
            },
        )
        return root
    }

    private fun centered(view: TextView): TextView = view.apply {
        gravity = Gravity.CENTER
        textAlignment = View.TEXT_ALIGNMENT_CENTER
    }

    /** Runs slow work (key derivation takes a second or two) off the UI thread. */
    internal fun <T> inBackground(work: () -> T, onFail: () -> Unit = {}, done: (T) -> Unit) {
        if (busy) return
        busy = true
        Thread {
            val result = runCatching { work() }
            runOnUiThread {
                busy = false
                result.fold(
                    onSuccess = done,
                    onFailure = {
                        onFail()
                        toast(
                            it.message?.let { m -> friendlyMessage(this, m) }
                                ?: getString(R.string.something_went_wrong),
                        )
                    },
                )
            }
        }.start()
    }

    private fun lockNow() {
        unlocked = false
        try {
            NativeVault.lock()
        } catch (e: Throwable) {
            // Nothing is unlocked, or the library did not load; either way nothing to wipe.
        }
        notes = emptyList()
        query = ""
        openCategory = null
        amountInfo = null
        showStart()
    }

    /** The language gate: the first-run picker on a fresh install, the unlock screen otherwise. */
    private fun showStart() {
        if (Lang.needsPicker(this)) showLanguagePicker() else showUnlock()
    }

    private fun vaultExists(dir: String): Boolean =
        File(dir).listFiles()?.any { it.name.startsWith("vault-") && it.name.endsWith(".log") } == true

    private fun needsAllFilesAccess(dir: String): Boolean {
        val own = listOfNotNull(filesDir.absolutePath, getExternalFilesDir(null)?.absolutePath)
        val inside = own.any { dir == it || dir.startsWith("$it/") }
        return !inside && !Environment.isExternalStorageManager()
    }

    private fun openList(warnings: String) {
        try {
            notes = NativeVault.list()
        } catch (e: VaultException) {
            showUnlock(e.message?.let { m -> friendlyMessage(this, m) })
            return
        }
        unlocked = true
        val share = takeShare()
        if (share != null) {
            openShared(share)
            return
        }
        val scan = takeScan()
        if (scan != null) {
            openScanned(scan)
            return
        }
        showBrowse(warnings)
    }

    private fun takeScan(): PendingScan? {
        val scan = pendingScan ?: return null
        pendingScan = null
        val fresh = SystemClock.elapsedRealtime() - scan.at <= SHARE_TTL_MS
        return if (fresh) scan else null
    }

    /** Opens the card form with the scanned fields merged in; typed fields are kept. */
    private fun openScanned(scan: PendingScan) {
        toast(getString(R.string.scan_done))
        val draftId = scan.draftId
        if (draftId != null) {
            val versions = try {
                NativeVault.show(draftId)
            } catch (e: Exception) {
                emptyList()
            }
            if (versions.size == 1 && !versions[0].deleted) {
                openDraft(draftId, versions[0], scan.result)
                return
            }
        }
        val data = scan.result.mergeInto(CardData("", "", "", "", "", "", ""))
        showEditor(null, scan.category.ifEmpty { "cards" }, "", joinCardData(data, ""), null, true)
    }

    private fun takeShare(): Shared? {
        val share = pendingShare ?: return null
        pendingShare = null
        val fresh = SystemClock.elapsedRealtime() - sharedAt <= SHARE_TTL_MS
        return if (fresh) share else null
    }

    /** Shows what another app shared: text becomes a new receipt note, files are explained. */
    private fun openShared(share: Shared) {
        val category = notes.firstOrNull { isReceiptCategory(it.category) }?.category ?: "receipts"
        if (share.text.isBlank()) {
            showBrowse()
            AlertDialog.Builder(this)
                .setTitle(getString(R.string.shared_file_title))
                .setMessage(getString(R.string.shared_file_message))
                .setPositiveButton(getString(R.string.write_a_note)) { _, _ ->
                    showEditor(null, category, share.subject.take(120), "")
                }
                .setNegativeButton(getString(R.string.cancel), null)
                .show()
            return
        }
        if (share.hasFile) toast(getString(R.string.shared_text_only))
        showEditor(null, category, share.subject.take(120), share.text, null, true)
    }

    private fun showBrowse(warnings: String = "") {
        val cat = openCategory
        if (cat != null && (
            notes.any { it.category == cat } ||
            homeSettings.categories.any { it.equals(cat, ignoreCase = true) } ||
            isCardCategory(cat) ||
            isTodoCategory(cat) ||
            isRentCategory(cat) ||
            isFastCategory(cat)
        )) {
            showCategory(warnings)
        } else {
            openCategory = null
            showHome(warnings)
        }
    }

    internal fun goHome() {
        openCategory = null
        query = ""
        showHome("")
    }

    // ----------------------------------------------------------------- export

    /** One dialog: the warning, then the format. The export itself runs in the background. */
    private fun askExport(baseName: String, loader: () -> List<Line>) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.export))
            .setMessage(getString(R.string.export_warning))
            .setPositiveButton(getString(R.string.export_pdf)) { _, _ -> runExport(baseName, true, loader) }
            .setNegativeButton(getString(R.string.export_text)) { _, _ -> runExport(baseName, false, loader) }
            .setNeutralButton(getString(R.string.cancel), null)
            .show()
    }

    private fun runExport(baseName: String, pdf: Boolean, loader: () -> List<Line>) {
        inBackground(
            work = { exportToDownloads(this, baseName, pdf, loader()) },
            done = { folder -> toast(getString(R.string.saved_to, Lang.isolate(folder))) },
        )
    }

    /** Reads every current version of every note of a category. Runs off the UI thread. */
    private fun loadCategoryItems(category: String, inCat: List<NoteRow>): List<ExportItem> {
        val money = isMoneyCategory(category)
        val items = ArrayList<ExportItem>()
        for (n in inCat) {
            val versions = NativeVault.show(n.id)
            versions.forEachIndexed { index, v ->
                if (v.deleted) return@forEachIndexed
                // The export file is not encrypted, so a card's CVV2 is left out of it.
                val cardParts = splitCardData(v.body)
                val exportBody = if (cardParts.data.cvv.isEmpty()) {
                    v.body
                } else {
                    joinCardData(cardParts.data.copy(cvv = ""), cardParts.rest)
                }
                val split = if (money) splitAmount(exportBody) else AmountSplit("", exportBody)
                val label = if (versions.size > 1) {
                    getString(R.string.conflict_version, num(index + 1), num(versions.size))
                } else {
                    null
                }
                if (isTodoCategory(v.category)) {
                    items.add(
                        ExportItem(
                            v.category,
                            getString(R.string.todo_title),
                            "",
                            todoExportText(parseTodo(v.title, v.body)),
                            label,
                        ),
                    )
                } else {
                    items.add(ExportItem(v.category, v.title, currency().fromTomanText(split.amount), split.text, label))
                }
            }
        }
        return items
    }

    // ------------------------------------------------------------ new category

    private fun askNewCategory() {
        val field = ui.field("", getString(R.string.category_name))
        val holder = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.new_category))
            .setMessage(getString(R.string.new_category_message))
            .setView(holder)
            .setPositiveButton(getString(R.string.continue_button)) { _, _ ->
                val name = field.text.toString().trim()
                when {
                    name.isEmpty() -> toast(getString(R.string.give_category_name))
                    name.equals(DRAFT_CATEGORY, ignoreCase = true) ->
                        toast(getString(R.string.reserved_draft, Lang.isolate(DRAFT_CATEGORY)))
                    isDebtCategory(name) -> toast(getString(R.string.bd_reserved, Lang.isolate(DEBT_CATEGORY)))
                    isPeopleCategory(name) -> toast(getString(R.string.pd_reserved, Lang.isolate(PEOPLE_CATEGORY)))
                    isChequeCategory(name) -> toast(getString(R.string.ch_reserved, Lang.isolate(CHEQUE_CATEGORY)))
                    isInvoiceCategory(name) -> toast(getString(R.string.inv_reserved, Lang.isolate(INVOICE_CATEGORY)))
                    isSettingsCategory(name) -> toast(getString(R.string.reserved_settings, Lang.isolate(SETTINGS_CATEGORY)))
                    else -> {
                        val existing = notes.firstOrNull { it.category.equals(name, ignoreCase = true) }?.category
                        if (existing != null) {
                            openCategory = existing
                            query = ""
                            showBrowse()
                        } else {
                            showEditor(null, name, "", "")
                        }
                    }
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    // ------------------------------------------------------------ fingerprint

    private fun offerFingerprint(dir: String, pw: String) {
        val prefs = prefs()
        if (!bio.available() || bio.enabledFor(dir) || prefs.getBoolean("bio_declined", false)) return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.fingerprint_offer_title))
            .setMessage(getString(R.string.fingerprint_offer_message))
            .setPositiveButton(getString(R.string.turn_on)) { _, _ -> enableFingerprint(dir, pw) }
            .setNegativeButton(getString(R.string.not_now), null)
            .setNeutralButton(getString(R.string.dont_ask_again)) { _, _ ->
                prefs.edit().putBoolean("bio_declined", true).apply()
            }
            .show()
    }

    private fun enableFingerprint(dir: String, pw: String) {
        bio.enable(
            pw,
            dir,
            onSuccess = { toast(getString(R.string.fingerprint_on)) },
            onFail = { message -> if (message != null) toast(message) },
        )
    }

    private fun showSettings() {
        val dir = currentDir()
        val items = ArrayList<String>()
        val actions = ArrayList<() -> Unit>()
        if (bio.available()) {
            val enabled = bio.enabledFor(dir)
            items.add(
                getString(if (enabled) R.string.turn_off_fingerprint else R.string.turn_on_fingerprint),
            )
            actions.add {
                if (enabled) {
                    bio.disable()
                    toast(getString(R.string.fingerprint_off))
                } else {
                    askPassphraseThenEnable(dir)
                }
            }
        }
        items.add(getString(R.string.inv_seller_profile))
        actions.add { invoices.showSellerProfile { showBrowse() } }
        items.add(getString(R.string.currency))
        actions.add { askCurrency() }
        items.add(getString(R.string.language))
        actions.add { showLanguagePicker { showBrowse() } }
        items.add(getString(R.string.about))
        actions.add { showAbout { showBrowse() } }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.settings))
            .setItems(items.toTypedArray()) { _, which -> actions[which]() }
            .show()
    }

    private fun askCurrency() {
        val all = Currency.values()
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.currency))
            .setSingleChoiceItems(all.map { getString(it.nameRes) }.toTypedArray(), all.indexOf(currency())) { dialog, which ->
                Currency.save(this, all[which])
                dialog.dismiss()
                showBrowse()
            }
            .show()
    }

    private fun askPassphraseThenEnable(dir: String) {
        val field = ui.field("", getString(R.string.passphrase), password = true, ltr = true)
        val holder = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(field, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.confirm_passphrase))
            .setView(holder)
            .setPositiveButton(getString(R.string.continue_button)) { _, _ ->
                val pw = field.text.toString()
                val device = prefs().getString("device", null) ?: "phone"
                // Opening the vault again proves the passphrase is right before it is stored.
                inBackground(
                    work = { NativeVault.unlock(dir, device, pw) },
                    done = {
                        prefs().edit().putBoolean("bio_declined", false).apply()
                        enableFingerprint(dir, pw)
                    },
                )
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    // ----------------------------------------------------------------- unlock

    private fun showUnlock(
        message: String? = null,
        createMode: Boolean? = null,
        dirIn: String? = null,
        deviceIn: String? = null,
    ) {
        onBack = null
        autoPrompt = null
        val prefs = prefs()
        val dir0 = dirIn ?: currentDir()
        val dev0 = deviceIn ?: prefs.getString("device", null) ?: "phone"
        val create = createMode ?: !vaultExists(dir0)
        val bioReady = !create && bio.available() && bio.enabledFor(dir0)

        val folder = ui.field(dir0, getString(R.string.vault_folder), fill = p.bg, ltr = true)
        val device = ui.field(dev0, getString(R.string.device_name), fill = p.bg, ltr = true)
        val pass = ui.field("", getString(R.string.passphrase), password = true, fill = p.bg, ltr = true)
        val pass2 = ui.field("", getString(R.string.repeat_passphrase), password = true, fill = p.bg, ltr = true)
        val buttonLabel = getString(if (create) R.string.create_vault else R.string.unlock)
        var passButton: TextView? = null

        fun submit(pw: String, viaFingerprint: Boolean) {
            val dir = folder.text.toString().trim()
            val dev = device.text.toString().trim()
            if (dir.isEmpty() || dev.isEmpty() || pw.isEmpty()) {
                toast(getString(R.string.fields_required))
                return
            }
            if (needsAllFilesAccess(dir)) {
                toast(getString(R.string.allow_all_files))
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName"),
                    ),
                )
                return
            }
            prefs.edit().putString("dir", dir).putString("device", dev).apply()
            val button = passButton
            button?.text = getString(R.string.working)
            button?.alpha = 0.6f
            inBackground(
                work = {
                    if (create) NativeVault.create(dir, dev, pw) else NativeVault.unlock(dir, dev, pw)
                },
                onFail = {
                    button?.text = buttonLabel
                    button?.alpha = 1f
                },
                done = { warnings ->
                    pass.text.clear()
                    pass2.text.clear()
                    openList(warnings)
                    if (!viaFingerprint) offerFingerprint(dir, pw)
                },
            )
        }

        fun fingerprint() {
            val dir = folder.text.toString().trim()
            bio.unlock(
                dir,
                onSecret = { secret -> submit(secret, true) },
                onFail = { m -> if (m != null) showUnlock(m) },
            )
        }

        fun go() {
            val pw = pass.text.toString()
            if (create && pw != pass2.text.toString()) {
                toast(getString(R.string.passphrases_mismatch))
                return
            }
            submit(pw, false)
        }

        val col = ui.column().apply {
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }

        val badge = TextView(this).apply {
            text = "🔒"
            textSize = 34f
            gravity = Gravity.CENTER
            background = ui.shape(p.primary, 24)
        }
        col.addView(badge, LinearLayout.LayoutParams(dp(76), dp(76)))
        col.addView(centered(ui.label(getString(R.string.app_name), 28f, bold = true)), ui.lp(top = 16))
        col.addView(
            centered(ui.label(getString(R.string.tagline), 14f, p.muted)),
            ui.lp(top = 4, bottom = 16),
        )
        col.addView(ui.banner(getString(R.string.prerelease_fake)), ui.lp(bottom = 12))
        if (pendingShare != null) {
            col.addView(ui.banner(getString(R.string.unlock_to_save_receipt)), ui.lp(bottom = 12))
        }
        scanBanner = null
        if (scanReading) {
            val reading = ui.banner(getString(R.string.scan_reading))
            scanBanner = reading
            col.addView(reading, ui.lp(bottom = 12))
        }
        if (message != null) col.addView(ui.banner(message, danger = true), ui.lp(bottom = 12))

        val card = ui.card()
        card.addView(
            ui.label(getString(if (create) R.string.create_your_vault else R.string.welcome_back), 18f, bold = true),
        )
        card.addView(
            ui.label(
                when {
                    create -> getString(R.string.create_hint)
                    bioReady -> getString(R.string.bio_ready_hint)
                    else -> getString(R.string.unlock_hint)
                },
                14f,
                p.muted,
            ),
            ui.lp(top = 4, bottom = 12),
        )
        card.addView(pass, ui.lp())
        if (create) card.addView(pass2, ui.lp(top = 10))

        val advanced = ui.column().apply { visibility = View.GONE }
        advanced.addView(ui.label(getString(R.string.vault_folder), 13f, p.muted), ui.lp(top = 14, bottom = 4))
        advanced.addView(folder, ui.lp())
        advanced.addView(
            ui.label(getString(R.string.device_name_help), 13f, p.muted),
            ui.lp(top = 12, bottom = 4),
        )
        advanced.addView(device, ui.lp())
        card.addView(advanced, ui.lp())
        col.addView(card, ui.lp())

        if (bioReady) {
            col.addView(
                ui.primaryButton(getString(R.string.unlock_with_fingerprint)) { fingerprint() },
                ui.lp(top = 16),
            )
            val b = ui.outlineButton(buttonLabel) { go() }
            passButton = b
            col.addView(b, ui.lp(top = 10))
        } else {
            val b = ui.primaryButton(buttonLabel) { go() }
            passButton = b
            col.addView(b, ui.lp(top = 16))
        }
        col.addView(
            ui.textButton(getString(if (create) R.string.i_have_vault else R.string.create_new_vault)) {
                showUnlock(null, !create, folder.text.toString().trim(), device.text.toString().trim())
            },
            ui.lp(top = 4),
        )
        col.addView(
            ui.textButton(getString(R.string.vault_folder_device)) {
                advanced.visibility = if (advanced.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            },
            ui.lp(),
        )
        if (bioReady) {
            col.addView(
                ui.textButton(getString(R.string.turn_off_fingerprint)) {
                    bio.disable()
                    showUnlock()
                },
                ui.lp(),
            )
        }
        col.addView(ui.textButton(getString(R.string.language)) { showLanguagePicker { showUnlock() } }, ui.lp())
        col.addView(ui.textButton(getString(R.string.about)) { showAbout { showUnlock() } }, ui.lp())
        show(scrolled(col))

        autoPrompt = if (bioReady) {
            { fingerprint() }
        } else {
            null
        }
    }

    // --------------------------------------------------------------- language

    /**
     * The language picker. [back] is null on the first run (nothing to go back to) and
     * leads back to the previous screen when the picker is opened later.
     */
    private fun showLanguagePicker(back: (() -> Unit)? = null) {
        onBack = back
        autoPrompt = null

        fun choose(tag: String) {
            if (back != null && tag == Lang.current(this)) {
                back()
                return
            }
            carriedShare = pendingShare
            carriedAt = sharedAt
            Lang.save(this, tag)
            recreate()
        }

        val col = ui.column().apply {
            gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }
        if (back != null) {
            val top = ui.row()
            top.addView(
                ui.iconButton(R.drawable.ic_arrow_back, getString(R.string.back)) { back() },
                ui.lp(width = dp(44), height = dp(44)),
            )
            col.addView(top, ui.lp(bottom = 16))
        }
        col.addView(centered(ui.label(getString(R.string.choose_language), 24f, bold = true)))
        col.addView(
            centered(ui.label(getString(R.string.choose_language_hint), 14f, p.muted)),
            ui.lp(top = 4, bottom = 24),
        )
        val chosen = Lang.saved(this)
        for (tag in Lang.SUPPORTED) {
            val button = if (tag == chosen) {
                ui.primaryButton(Lang.nativeName(tag)) { choose(tag) }
            } else {
                ui.outlineButton(Lang.nativeName(tag)) { choose(tag) }
            }
            col.addView(button, ui.lp(top = 10))
        }
        show(scrolled(col))
    }

    // ------------------------------------------------------------------ about

    @Suppress("DEPRECATION")
    private fun appVersion(): String =
        (try {
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            null
        }) ?: getString(R.string.unknown)

    private fun showAbout(back: () -> Unit) {
        onBack = back
        autoPrompt = null
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }

        val header = ui.row()
        header.addView(
            ui.iconButton(R.drawable.ic_arrow_back, getString(R.string.back)) { back() },
            ui.lp(width = dp(44), height = dp(44), end = 12),
        )
        header.addView(ui.label(getString(R.string.about), 28f, bold = true), ui.lp(width = 0, weight = 1f))
        col.addView(header, ui.lp(bottom = 16))

        col.addView(ui.label(getString(R.string.app_name), 22f, bold = true))
        col.addView(
            ui.label(getString(R.string.version, Lang.isolate(appVersion())), 14f, p.muted),
            ui.lp(bottom = 16),
        )

        val open = ui.card()
        open.addView(ui.label(getString(R.string.about_open_title), 18f, bold = true))
        open.addView(
            ui.label(
                getString(R.string.about_open_text),
                15f,
            ),
            ui.lp(top = 6),
        )
        open.addView(
            ui.primaryButton(getString(R.string.view_source)) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SOURCE_URL)))
                } catch (e: ActivityNotFoundException) {
                    toast(SOURCE_URL)
                }
            },
            ui.lp(top = 14),
        )
        col.addView(open, ui.lp(bottom = 12))

        val author = ui.card()
        author.addView(ui.label(getString(R.string.about_author_title), 18f, bold = true))
        author.addView(ui.label(Lang.isolate("h-asadkhanipour"), 15f), ui.lp(top = 6))
        author.addView(
            ui.primaryButton(getString(R.string.about_author_github)) {
                val authorUrl = "https://github.com/h-asadkhanipour"
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(authorUrl)))
                } catch (e: ActivityNotFoundException) {
                    toast(authorUrl)
                }
            },
            ui.lp(top = 14),
        )
        col.addView(author, ui.lp(bottom = 12))

        val privacy = ui.card()
        privacy.addView(ui.label(getString(R.string.about_private_title), 18f, bold = true))
        privacy.addView(
            ui.label(
                getString(R.string.about_private_text),
                15f,
            ),
            ui.lp(top = 6),
        )
        col.addView(privacy, ui.lp(bottom = 12))

        col.addView(
            ui.banner(getString(R.string.about_prerelease)),
            ui.lp(),
        )
        show(scrolled(col))
    }

    // ------------------------------------------------------------------- home

    private fun header(
        title: String,
        subtitle: String,
        back: (() -> Unit)?,
        userTitle: Boolean = false,
        doneAction: (() -> Unit)? = null,
        showGlobalActions: Boolean = true,
    ): LinearLayout {
        // Physical order on every language: [back] [lock] [title ...] [settings].
        // Category screens can hide the lock/settings actions, while the home keeps them.
        val rtl = Lang.isRtl(Lang.current(this))
        val row = ui.row().apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        if (back != null) {
            val backButton = ui.iconButton(R.drawable.ic_arrow_back, getString(R.string.back)) { back() }
            backButton.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            row.addView(backButton, ui.lp(width = dp(44), height = dp(44), end = 8))
        }
        if (showGlobalActions) {
            row.addView(
                ui.iconButton(R.drawable.ic_lock, getString(R.string.lock_button)) { lockNow() },
                ui.lp(width = dp(44), height = dp(44), end = 12),
            )
        }
        val titles = ui.column()
        titles.addView(
            ui.label(title, 28f, bold = true, userText = userTitle).apply {
                textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            },
        )
        titles.addView(
            ui.label(subtitle, 14f, p.muted).apply { textAlignment = View.TEXT_ALIGNMENT_VIEW_START },
        )
        row.addView(titles, ui.lp(width = 0, weight = 1f))
        if (doneAction != null) {
            row.addView(
                ui.iconButton(R.drawable.ic_done, getString(R.string.todo_done_title)) { doneAction() },
                ui.lp(width = dp(44), height = dp(44), start = 8),
            )
        }
        if (showGlobalActions) {
            row.addView(
                ui.iconButton(R.drawable.ic_settings, getString(R.string.settings)) { showSettings() },
                ui.lp(width = dp(44), height = dp(44), start = 8),
            )
        }
        return row
    }

    private fun searchField(onChange: () -> Unit): View {
        val search = ui.field(query, getString(R.string.search_hint))
        search.onChanged {
            query = search.text.toString()
            onChange()
        }
        return search
    }

    private fun showHome(warnings: String) {
        onBack = null
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(110)) }

        val categories = notes.map { it.category }.distinct().size
        val notesText = resources.getQuantityString(R.plurals.notes_count, notes.size, num(notes.size))
        val catsText = resources.getQuantityString(R.plurals.categories_count, categories, num(categories))
        val subtitle = "$notesText · $catsText"
        col.addView(header(getString(R.string.notes_title), subtitle, null), ui.lp(bottom = 12))

        if (warnings.isNotEmpty()) {
            col.addView(
                ui.banner(getString(R.string.files_unreadable, Lang.isolate(warnings))),
                ui.lp(bottom = 12),
            )
        }
        val drafts = notes.count { it.category == DRAFT_CATEGORY }
        if (drafts > 0) {
            val text = resources.getQuantityString(R.plurals.drafts_banner, drafts, num(drafts))
            col.addView(ui.banner(text), ui.lp(bottom = 12))
        }
        if (notes.any { it.conflict }) {
            col.addView(
                ui.banner(getString(R.string.conflict_home_banner)),
                ui.lp(bottom = 12),
            )
        }

        val reminderBox = ui.column()
        col.addView(reminderBox, ui.lp())

        col.addView(
            ui.outlineButton(getString(R.string.new_category_button)) { askNewCategory() },
            ui.lp(bottom = 12),
        )
        if (notes.isNotEmpty()) col.addView(searchField { fillHome() }, ui.lp(bottom = 12))

        host = ui.column()
        col.addView(host, ui.lp())
        fillHome()
        show(
            screen(col) {
                val fast = notes.firstOrNull { isFastCategory(it.category) }?.category
                    ?: getString(R.string.fast_category)
                showEditor(null, fast, "", "")
            },
        )
        loadReminders(reminderBox, screenId)
    }

    private fun reminderText(r: Reminder): String {
        val amount = shownMoney(r.amount)
        val name = Lang.isolate(r.name)
        val n = Math.abs(r.days)
        val today = when (r.kind) {
            RemKind.BANK -> R.string.rem_bank_today
            RemKind.CHEQUE_PAY -> R.string.rem_pay_today
            RemKind.CHEQUE_GET -> R.string.rem_get_today
        }
        val inDays = when (r.kind) {
            RemKind.BANK -> R.plurals.rem_bank_in
            RemKind.CHEQUE_PAY -> R.plurals.rem_pay_in
            RemKind.CHEQUE_GET -> R.plurals.rem_get_in
        }
        val late = when (r.kind) {
            RemKind.BANK -> R.plurals.rem_bank_late
            RemKind.CHEQUE_PAY -> R.plurals.rem_pay_late
            RemKind.CHEQUE_GET -> R.plurals.rem_get_late
        }
        return when {
            r.days == 0 -> getString(today, name, amount)
            r.days > 0 -> resources.getQuantityString(inDays, n, name, amount, num(n))
            else -> resources.getQuantityString(late, n, name, amount, num(n))
        }
    }

    /** Reads bank debts and cheques off the UI thread and lists those due within 3 days. */
    private fun loadReminders(box: LinearLayout, token: Int) {
        val rows = notes.filter {
            !it.conflict && (isDebtCategory(it.category) || isChequeCategory(it.category))
        }
        if (rows.isEmpty()) return
        Thread {
            val debtList = ArrayList<Pair<String, BankDebt>>()
            val chequeList = ArrayList<Pair<String, Cheque>>()
            try {
                for (row in rows) {
                    val versions = NativeVault.show(row.id)
                    if (versions.size != 1 || versions[0].deleted) continue
                    val v = versions[0]
                    if (isChequeCategory(row.category)) {
                        Cheque.parse(v.title, v.body)?.let { chequeList.add(row.id to it) }
                    } else {
                        BankDebt.parse(v.title, v.body)?.let { debtList.add(row.id to it) }
                    }
                }
            } catch (e: Exception) {
                // The vault was locked while reading; the unlock screen is already showing.
                return@Thread
            }
            val found = findReminders(debtList, chequeList, java.time.LocalDate.now())
            runOnUiThread {
                if (token != screenId || found.isEmpty()) return@runOnUiThread
                box.removeAllViews()
                box.addView(ui.label(getString(R.string.rem_title), 13f, p.muted), ui.lp(bottom = 4))
                for (r in found) {
                    val banner = ui.banner(reminderText(r), danger = r.days < 0)
                    banner.setOnClickListener {
                        if (r.kind == RemKind.BANK) debts.openById(r.noteId) else cheques.openById(r.noteId)
                    }
                    box.addView(banner, ui.lp(bottom = 8))
                }
                box.addView(View(this), ui.lp(height = dp(4)))
            }
        }.start()
    }

    /** Writes the reserved settings note (creates it the first time). Call off the UI thread. */
    internal fun writeSettings(s: HomeSettings) {
        val row = settingsRow
        if (row == null) {
            val id = NativeVault.add(SETTINGS_CATEGORY, "settings", s.toBody())
            settingsRow = NoteRow(id, SETTINGS_CATEGORY, "settings", false)
        } else {
            NativeVault.edit(row.id, SETTINGS_CATEGORY, row.title, s.toBody())
        }
        homeSettings = s
    }

    private fun askPin(category: String) {
        val pinned = homeSettings.isPinned(category)
        val label = getString(if (pinned) R.string.unpin_tile else R.string.pin_tile)
        AlertDialog.Builder(this)
            .setItems(arrayOf(label)) { _, _ ->
                val s = homeSettings.withPin(category, !pinned)
                inBackground(
                    work = {
                        writeSettings(s)
                        Unit
                    },
                    onFail = { },
                    done = { showHome("") },
                )
            }
            .show()
    }

    private fun fillHome() {
        host.removeAllViews()
        val q = query.trim().lowercase()
        if (q.isNotEmpty()) {
            val hits = notes.filter {
                it.title.lowercase().contains(q) || it.category.lowercase().contains(q) || todoMatches(it, q)
            }
            if (hits.isEmpty()) {
                host.addView(
                    ui.emptyState(getString(R.string.no_match_title), getString(R.string.no_match_hint)),
                    ui.lp(top = 24),
                )
            } else {
                for (n in hits) host.addView(noteCard(n, true, null), ui.lp(bottom = 10))
            }
            return
        }

        // The Drafts tile comes first, then the categories in alphabetical order.
        val groups = LinkedHashMap<String, List<NoteRow>>()
        for ((k, v) in notes.groupBy { it.category }) {
            if (!isDebtCategory(k) && !isPeopleCategory(k) && !isChequeCategory(k) && !isInvoiceCategory(k)) groups[k] = v
        }
        for (c in homeSettings.categories) {
            if (groups.keys.none { it.equals(c, ignoreCase = true) }) groups[c] = emptyList()
        }
        if (groups.keys.none { isCardCategory(it) }) groups["cards"] = emptyList()
        if (groups.keys.none { isTodoCategory(it) }) groups["todo"] = emptyList()
        if (groups.keys.none { isRentCategory(it) }) groups["rent"] = emptyList()
        if (groups.keys.none { isFastCategory(it) }) groups[FAST_CATEGORY] = emptyList()
        groups[DEBT_CATEGORY] = notes.filter { isDebtCategory(it.category) }
        groups[PEOPLE_CATEGORY] = notes.filter { isPeopleCategory(it.category) }
        groups[CHEQUE_CATEGORY] = notes.filter { isChequeCategory(it.category) }
        groups[INVOICE_CATEGORY] = notes.filter { isInvoiceCategory(it.category) }
        val entries = groups.entries.sortedWith(
            compareBy(
                { homeSettings.pinIndex(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } },
                { it.key != DRAFT_CATEGORY },
                { it.key.lowercase() },
            ),
        )
        var i = 0
        while (i < entries.size) {
            val line = ui.row()
            for (j in 0..1) {
                val e = entries.getOrNull(i + j)
                val start = if (j == 1) 6 else 0
                val end = if (j == 0) 6 else 0
                val params = ui.lp(width = 0, height = dp(148), start = start, end = end, weight = 1f)
                if (e == null) {
                    line.addView(View(this), params)
                } else {
                    val category = e.key
                    val tileView = ui.tile(
                        category,
                        e.value.size,
                        e.value.count { it.conflict },
                        displayName = when {
                            category == DRAFT_CATEGORY -> displayCategory(category)
                            isFastCategory(category) -> displayCategory(category)
                            category == "cards" -> displayCategory(category)
                            category == "todo" -> displayCategory(category)
                            isRentCategory(category) -> displayCategory(category)
                            isDebtCategory(category) -> getString(R.string.bd_title)
                            isPeopleCategory(category) -> getString(R.string.pd_title)
                            isChequeCategory(category) -> getString(R.string.ch_title)
                            isInvoiceCategory(category) -> getString(R.string.inv_title)
                            else -> null
                        },
                        pinned = homeSettings.isPinned(category),
                    ) {
                        when {
                            isDebtCategory(category) -> debts.showList()
                            isPeopleCategory(category) -> people.showList()
                            isChequeCategory(category) -> cheques.showList()
                            isInvoiceCategory(category) -> invoices.showList()
                            else -> {
                                openCategory = category
                                query = ""
                                showBrowse()
                            }
                        }
                    }
                    tileView.setOnLongClickListener {
                        askPin(category)
                        true
                    }
                    line.addView(tileView, params)
                }
            }
            host.addView(line, ui.lp(bottom = 12))
            i += 2
        }
    }

    // --------------------------------------------------------------- category

    private fun showCategory(warnings: String) {
        val cat = openCategory
        if (cat == null) {
            showHome(warnings)
            return
        }
        onBack = { goHome() }
        amountInfo = null
        val inCat = notes.filter { it.category == cat }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(110)) }

        val subtitle = resources.getQuantityString(R.plurals.notes_count, inCat.size, num(inCat.size))
        col.addView(
            header(
                displayCategory(cat),
                subtitle,
                { goHome() },
                userTitle = cat != DRAFT_CATEGORY,
                doneAction = if (isTodoCategory(cat)) ({ showTodoDone(cat) }) else null,
                showGlobalActions = false,
            ),
            ui.lp(bottom = 12),
        )

        if (warnings.isNotEmpty()) {
            col.addView(
                ui.banner(getString(R.string.files_unreadable, Lang.isolate(warnings))),
                ui.lp(bottom = 12),
            )
        }
        if (cat == DRAFT_CATEGORY) {
            col.addView(
                ui.banner(getString(R.string.drafts_category_banner)),
                ui.lp(bottom = 12),
            )
        }
        if (inCat.any { it.conflict }) {
            col.addView(
                ui.banner(getString(R.string.conflict_category_banner)),
                ui.lp(bottom = 12),
            )
        }
        col.addView(
            ui.outlineButton(getString(R.string.export_category)) {
                askExport("category-" + safeName(cat, "category")) {
                    buildCategoryLines(this, cat, loadCategoryItems(cat, inCat), isMoneyCategory(cat))
                }
            },
            ui.lp(bottom = 12),
        )
        if (
            inCat.isEmpty() &&
            homeSettings.categories.any { it.equals(cat, ignoreCase = true) } &&
            cat != DRAFT_CATEGORY &&
            !isDebtCategory(cat) &&
            !isPeopleCategory(cat) &&
            !isChequeCategory(cat) &&
            !isSettingsCategory(cat)
        ) {
            col.addView(
                ui.dangerButton(getString(R.string.delete_empty_category)) {
                    AlertDialog.Builder(this)
                        .setMessage(getString(R.string.delete_empty_category_confirm))
                        .setPositiveButton(getString(R.string.delete)) { _, _ ->
                            val notEmptyMessage = getString(R.string.category_not_empty)
                            inBackground(
                                work = {
                                    if (NativeVault.list().any { it.category.equals(cat, ignoreCase = true) }) {
                                        throw VaultException(notEmptyMessage)
                                    }
                                    writeSettings(homeSettings.withoutCategory(cat))
                                    Unit
                                },
                                done = {
                                    openCategory = null
                                    showHome("")
                                },
                            )
                        }
                        .setNegativeButton(getString(R.string.cancel), null)
                        .show()
                },
                ui.lp(bottom = 12),
            )
        }
        col.addView(searchField { fillCategory(inCat) }, ui.lp(bottom = 12))

        host = ui.column()
        col.addView(host, ui.lp())
        fillCategory(inCat)
        show(screen(col) { showEditor(null, if (cat == DRAFT_CATEGORY) "" else cat, "", "") })
        if (isMoneyCategory(cat)) loadAmounts(inCat, screenId)
    }

    /** Reads the amount of every note of a money category, off the UI thread. */
    private fun loadAmounts(inCat: List<NoteRow>, token: Int) {
        val ids = inCat.filter { !it.conflict }.map { it.id }
        Thread {
            val found = HashMap<String, BigDecimal>()
            try {
                for (id in ids) {
                    val versions = NativeVault.show(id)
                    if (versions.size == 1 && !versions[0].deleted) {
                        val amount = parseAmount(splitAmount(splitCardData(versions[0].body).rest).amount)
                        if (amount != null) found[id] = amount
                    }
                }
            } catch (e: Exception) {
                // The vault was locked while reading; the unlock screen is already showing.
                return@Thread
            }
            runOnUiThread {
                if (token == screenId) {
                    amountInfo = AmountInfo(found)
                    fillCategory(inCat)
                }
            }
        }.start()
    }

    private fun fillCategory(inCat: List<NoteRow>) {
        host.removeAllViews()
        val q = query.trim().lowercase()
        val visible = inCat.filter { q.isEmpty() || it.title.lowercase().contains(q) || todoMatches(it, q) }
        val money = openCategory?.let { isMoneyCategory(it) } == true
        if (money) host.addView(totalCard(visible, q.isNotEmpty()), ui.lp(bottom = 12))
        if (visible.isEmpty()) {
            host.addView(
                ui.emptyState(getString(R.string.no_match_title), getString(R.string.no_match_hint)),
                ui.lp(top = 12),
            )
            return
        }
        for (n in visible) {
            val amount = if (money) amountInfo?.amounts?.get(n.id) else null
            host.addView(noteCard(n, false, amount), ui.lp(bottom = 10))
        }
    }

    private fun totalCard(visible: List<NoteRow>, filtered: Boolean): View {
        val card = ui.card()
        card.addView(
            ui.label(getString(if (filtered) R.string.total_matching else R.string.total), 13f, p.muted),
        )
        val info = amountInfo
        if (info == null) {
            card.addView(ui.label(getString(R.string.adding_up), 16f, p.muted), ui.lp(top = 4))
            return card
        }
        var total = BigDecimal.ZERO
        var counted = 0
        for (n in visible) {
            val amount = info.amounts[n.id]
            if (amount != null) {
                total = total.add(amount)
                counted++
            }
        }
        card.addView(
            ui.label(shownMoney(total), 30f, p.primary, bold = true),
            ui.lp(top = 4),
        )
        val without = visible.size - counted
        if (without > 0) {
            card.addView(
                ui.label(
                    getString(R.string.not_counted, num(without), num(visible.size)),
                    13f,
                    p.muted,
                ),
                ui.lp(top = 4),
            )
        }
        return card
    }

    /** The items of a todo note, or null when the note is not a readable todo note (other category, conflict). */
    private fun todoItemsOf(n: NoteRow): List<TodoItem>? {
        if (n.conflict || !isTodoCategory(n.category)) return null
        if (todoCache.containsKey(n.id)) return todoCache[n.id]
        val items = try {
            val versions = NativeVault.show(n.id)
            if (versions.size == 1 && !versions[0].deleted) parseTodo(versions[0].title, versions[0].body) else null
        } catch (e: Exception) {
            null
        }
        todoCache[n.id] = items
        return items
    }

    private fun todoMatches(n: NoteRow, q: String): Boolean =
        todoItemsOf(n)?.any { it.text.lowercase().contains(q) } == true

    /** Redraws the list that is on screen after a note changed in place. */
    private fun redrawList() {
        val cat = openCategory
        val done = doneHost
        if (cat != null && done != null) {
            fillDone(done, cat)
        } else if (cat != null) {
            fillCategory(notes.filter { it.category == cat })
        } else {
            fillHome()
        }
    }

    /** Flips one item of a todo note. The checkbox changes only after the save worked. */
    private fun tickTodo(n: NoteRow, items: List<TodoItem>, index: Int) {
        val next = items.mapIndexed { i, item -> if (i == index) item.copy(done = !item.done) else item }
        val token = screenId
        inBackground(
            work = {
                NativeVault.edit(n.id, n.category, TODO_TITLE, todoBody(next))
                Unit
            },
            done = {
                try {
                    notes = NativeVault.list()
                } catch (e: Exception) {
                    todoCache.remove(n.id)
                }
                if (token == screenId) redrawList()
            },
        )
    }

    /** The Done screen of a todo category: the ticked items of all its notes. Tapping one unticks it. */
    private fun showTodoDone(cat: String) {
        onBack = { showBrowse() }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        val top = ui.row()
        top.addView(
            ui.iconButton(R.drawable.ic_arrow_back, getString(R.string.back)) { showBrowse() },
            ui.lp(width = dp(44), height = dp(44), end = 12),
        )
        top.addView(
            ui.label(getString(R.string.todo_done_title), 28f, bold = true),
            ui.lp(width = 0, weight = 1f),
        )
        col.addView(top, ui.lp(bottom = 16))
        val box = ui.column()
        col.addView(box, ui.lp())
        show(scrolled(col))
        doneHost = box
        fillDone(box, cat)
    }

    private fun fillDone(box: LinearLayout, cat: String) {
        box.removeAllViews()
        var count = 0
        for (n in notes.filter { it.category == cat }) {
            val items = todoItemsOf(n) ?: continue
            val done = items.withIndex().filter { it.value.done }
            if (done.isEmpty()) continue
            val card = ui.card()
            for (entry in done) card.addView(todoRow(n, items, entry.index), ui.lp())
            box.addView(card, ui.lp(bottom = 10))
            count++
        }
        if (count == 0) {
            box.addView(
                ui.emptyState(getString(R.string.todo_done_empty_title), getString(R.string.todo_done_empty_hint)),
                ui.lp(top = 12),
            )
        }
    }

    private fun todoRow(n: NoteRow, items: List<TodoItem>, index: Int): View {
        val item = items[index]
        val row = ui.row().apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(0, dp(4), 0, dp(4))
        }
        val check = CheckBox(this).apply {
            isChecked = item.done
            isClickable = false
            isFocusable = false
            buttonTintList = ColorStateList.valueOf(p.primary)
        }
        val text = ui.label(item.text, 16f, if (item.done) p.muted else p.text, userText = true)
        if (item.done) text.paintFlags = text.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        row.addView(check, ui.lp(width = WRAP, end = 8))
        row.addView(text, ui.lp(width = 0, weight = 1f))
        row.setOnClickListener { tickTodo(n, items, index) }
        return row
    }

    private fun noteCard(n: NoteRow, withCategory: Boolean, amount: BigDecimal?): View {
        val card = ui.card()
        if (withCategory || n.conflict) {
            val top = ui.row()
            if (withCategory) {
                top.addView(
                    ui.badge(displayCategory(n.category), p.accentFor(n.category), userText = true),
                    ui.lp(width = WRAP),
                )
            }
            if (n.conflict) {
                top.addView(
                    ui.badge(getString(R.string.conflict), p.danger, p.danger),
                    ui.lp(width = WRAP, start = if (withCategory) 8 else 0),
                )
            }
            card.addView(top, ui.lp(bottom = 8))
        }
        val todo = todoItemsOf(n)
        val openItems = todo?.withIndex()?.filter { !it.value.done }.orEmpty()
        val line = ui.row()
        if (todo != null && openItems.isNotEmpty()) {
            val list = ui.column()
            for (entry in openItems) list.addView(todoRow(n, todo, entry.index), ui.lp())
            line.addView(list, ui.lp(width = 0, weight = 1f))
        } else {
            val shown = when {
                todo != null && todo.isNotEmpty() -> getString(R.string.todo_all_done)
                isTodoCategory(n.category) -> getString(R.string.todo_title)
                else -> n.title
            }
            line.addView(ui.label(shown, 17f, bold = true, userText = true), ui.lp(width = 0, weight = 1f))
        }
        if (amount != null) {
            line.addView(
                ui.label(shownMoney(amount), 17f, p.primary, bold = true),
                ui.lp(width = WRAP, start = 12),
            )
        }
        card.addView(line, ui.lp())
        card.setOnClickListener { showNote(n.id) }
        ui.ripple(card, 16)
        return card
    }

    private fun showNote(id: String) {
        val versions = try {
            NativeVault.show(id)
        } catch (e: VaultException) {
            toast(e.message?.let { m -> friendlyMessage(this, m) } ?: getString(R.string.could_not_read_note))
            return
        }
        if (versions.size == 1 && !versions[0].deleted) {
            val v = versions[0]
            if (isPeopleCategory(v.category)) {
                people.openById(id)
            } else if (isChequeCategory(v.category)) {
                cheques.openById(id)
            } else if (isDebtCategory(v.category)) {
                debts.openById(id)
            } else if (isInvoiceCategory(v.category)) {
                invoices.openById(id)
            } else if (v.category == DRAFT_CATEGORY) {
                openDraft(id, v)
            } else {
                showEditor(id, v.category, v.title, v.body)
            }
        } else {
            showConflict(id, versions)
        }
    }

    /** Opens a draft in the editor as a new note. Saving it removes the draft. */
    private fun openDraft(id: String, v: Version, scan: ScanResult? = null) {
        val nl = v.body.indexOf('\n')
        val first = if (nl < 0) v.body else v.body.substring(0, nl)
        val hasHeader = first.startsWith(DRAFT_HEADER)
        val category = if (hasHeader) first.substring(DRAFT_HEADER.length).trim() else ""
        val body = when {
            !hasHeader -> v.body
            nl < 0 -> ""
            else -> v.body.substring(nl + 1)
        }
        val title = if (v.title == UNTITLED) "" else v.title
        if (isDebtCategory(category)) {
            debts.openDraft(id, title, body)
            return
        }
        if (scan == null) {
            showEditor(null, category, title, body, id)
            return
        }
        val parts = splitCardData(body)
        val merged = joinCardData(scan.mergeInto(parts.data), parts.rest)
        showEditor(null, category, title, merged, id, true)
    }

    // ----------------------------------------------------------------- editor

    /**
     * [id] is the note being edited, or null for a new note. [draft] is the id of the
     * draft note this editor was opened from, if any.
     * [fromShare] is true when the text came from another app, so leaving the editor
     * without saving still keeps it as a draft.
     */
    private fun showEditor(
        id: String?,
        category: String,
        title: String,
        body: String,
        draft: String? = null,
        fromShare: Boolean = false,
    ) {
        val cardSplit = splitCardData(body)
        val split = splitAmount(cardSplit.rest)
        val shownAmount = currency().fromTomanText(split.amount)
        val cat = ui.field(category, getString(R.string.field_category))
        cat.isEnabled = id == null
        val ttl = ui.field(title, getString(R.string.field_title))
        val amt = ui.field(shownAmount, getString(R.string.hint_amount), ltr = true, groupAmount = true)
        val bod = ui.field(split.text, getString(R.string.hint_note), multiline = true)

        // Todo checklist: replaces the title and note fields in todo categories.
        class TodoRow(val check: CheckBox, val text: EditText, val view: View)
        val titleLabel = ui.label(getString(R.string.field_title), 13f, p.muted)
        val noteLabel = ui.label(getString(R.string.field_note), 13f, p.muted)
        val todoBox = ui.column().apply { visibility = View.GONE }
        val todoList = ui.column()
        val todoRows = ArrayList<TodoRow>()
        var todoOn = false
        var todoEdited = false
        var todoChanged: () -> Unit = {}
        fun addTodoRow(text: String, done: Boolean) {
            val check = CheckBox(this).apply {
                isChecked = done
                buttonTintList = ColorStateList.valueOf(p.primary)
            }
            val field = ui.field(text, getString(R.string.todo_item_hint))
            // Checkbox left, remove button right, in every language (D28).
            val row = ui.row().apply {
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LTR
            }
            val item = TodoRow(check, field, row)
            val remove = ui.iconButton(R.drawable.ic_close, getString(R.string.todo_remove_item)) {
                todoRows.remove(item)
                todoList.removeView(row)
                if (todoRows.isEmpty()) addTodoRow("", false)
                todoChanged()
            }
            remove.contentDescription = getString(R.string.todo_remove_item)
            check.setOnCheckedChangeListener { _, _ -> todoChanged() }
            field.onChanged { todoChanged() }
            row.addView(check, ui.lp(width = WRAP, end = 4))
            row.addView(field, ui.lp(width = 0, weight = 1f, end = 4))
            row.addView(remove, ui.lp(width = dp(40), height = dp(40)))
            todoRows.add(item)
            todoList.addView(row, ui.lp(bottom = 8))
        }
        fun todoItems(): List<TodoItem> =
            todoRows.map { TodoItem(it.text.text.toString(), it.check.isChecked) }
        fun fillTodoRows(items: List<TodoItem>) {
            todoRows.clear()
            todoList.removeAllViews()
            for (item in items) addTodoRow(item.text, item.done)
            if (todoRows.isEmpty()) addTodoRow("", false)
        }
        todoBox.addView(todoList, ui.lp())
        todoBox.addView(
            ui.outlineButton(getString(R.string.todo_add_item)) {
                addTodoRow("", false)
                todoChanged()
            },
            ui.lp(bottom = 16),
        )
        fun syncTodo() {
            val on = isTodoCategory(cat.text.toString())
            if (on == todoOn) return
            todoOn = on
            if (on) {
                fillTodoRows(parseTodo(ttl.text.toString(), bod.text.toString()))
                todoEdited = false
            } else if (todoEdited) {
                bod.setText(todoItems().map { it.text.trim() }.filter { it.isNotEmpty() }.joinToString("\n"))
                todoEdited = false
            }
            val shown = if (on) View.VISIBLE else View.GONE
            val hidden = if (on) View.GONE else View.VISIBLE
            todoBox.visibility = shown
            titleLabel.visibility = hidden
            ttl.visibility = hidden
            noteLabel.visibility = hidden
            bod.visibility = hidden
        }
        syncTodo()

        // Debit card details: only shown for the cards category. The number is always
        // ASCII digits in four boxes of four.
        val card0 = cardSplit.data
        val boxes = CardBoxes(ui, card0.number)
        val ownerF = ui.field(card0.owner, getString(R.string.field_owner))
        val expiryF = ui.field(card0.expiry, getString(R.string.field_expiry), ltr = true)
        val cvvF = ui.field(card0.cvv, getString(R.string.field_cvv2), ltr = true, numeric = true)
        val shebaF = ui.field(card0.sheba, getString(R.string.field_sheba), ltr = true)
        val accountF = ui.field(card0.account, getString(R.string.field_account), ltr = true)
        val bankF = ui.field(card0.bank, getString(R.string.field_bank))
        fun cardData(): CardData = CardData(
            boxes.digits,
            ownerF.text.toString().trim(),
            expiryF.text.toString().trim(),
            cvvF.text.toString().trim(),
            shebaF.text.toString().trim(),
            accountF.text.toString().trim(),
            bankF.text.toString().trim(),
        )
        val badNumber = ui.label(getString(R.string.card_bad_number), 12f, p.danger)
        val badSheba = ui.label(getString(R.string.card_bad_sheba), 12f, p.danger)
        val cardButtons = ui.row()
        val cardBox = ui.column()
        cardBox.addView(ui.label(getString(R.string.field_card_number), 13f, p.muted), ui.lp(bottom = 4))
        cardBox.addView(boxes.view, ui.lp(bottom = 4))
        cardBox.addView(badNumber, ui.lp(bottom = 8))
        cardBox.addView(ui.label(getString(R.string.field_owner), 13f, p.muted), ui.lp(bottom = 4))
        cardBox.addView(ownerF, ui.lp(bottom = 12))
        val twoCols = ui.row().apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
        val expiryCol = ui.column()
        expiryCol.addView(ui.label(getString(R.string.field_expiry), 13f, p.muted), ui.lp(bottom = 4))
        expiryCol.addView(expiryF, ui.lp())
        val cvvCol = ui.column()
        cvvCol.addView(ui.label(getString(R.string.field_cvv2), 13f, p.muted), ui.lp(bottom = 4))
        cvvCol.addView(cvvF, ui.lp())
        twoCols.addView(expiryCol, ui.lp(width = 0, weight = 1f, end = 8))
        twoCols.addView(cvvCol, ui.lp(width = 0, weight = 1f))
        cardBox.addView(twoCols, ui.lp(bottom = 12))
        cardBox.addView(ui.label(getString(R.string.field_sheba), 13f, p.muted), ui.lp(bottom = 4))
        cardBox.addView(shebaF, ui.lp(bottom = 4))
        cardBox.addView(badSheba, ui.lp(bottom = 8))
        cardBox.addView(ui.label(getString(R.string.field_account), 13f, p.muted), ui.lp(bottom = 4))
        cardBox.addView(accountF, ui.lp(bottom = 12))
        cardBox.addView(ui.label(getString(R.string.field_bank), 13f, p.muted), ui.lp(bottom = 4))
        cardBox.addView(bankF, ui.lp(bottom = 12))
        cardButtons.addView(
            ui.outlineButton(getString(R.string.card_copy)) {
                val clip = ClipData.newPlainText("card", boxes.digits)
                if (Build.VERSION.SDK_INT >= 33) {
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                    }
                }
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
                toast(getString(R.string.card_copied))
            },
            ui.lp(width = 0, weight = 1f, end = 6),
        )
        cardButtons.addView(
            ui.outlineButton(getString(R.string.card_share)) {
                val text = ownerF.text.toString().trim() + "\n" + formatCard(boxes.digits)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text.trim())
                }
                startActivity(Intent.createChooser(send, getString(R.string.card_share_title)))
            },
            ui.lp(width = 0, weight = 1f, start = 6),
        )
        cardBox.addView(cardButtons, ui.lp(bottom = 16))
        // Hints, buttons and the bank guess follow the number. Typed text is never overwritten.
        fun syncCard() {
            val d = boxes.digits
            badNumber.visibility = if (d.length == 16 && !isValidLuhn(d)) View.VISIBLE else View.GONE
            val s = shebaF.text.toString()
            badSheba.visibility = if (s.isNotBlank() && !isValidSheba(s)) View.VISIBLE else View.GONE
            cardButtons.visibility = if (d.isNotEmpty()) View.VISIBLE else View.GONE
            if (bankF.text.isEmpty() && d.length >= 6) {
                val index = bankIndexForCard(d)
                val names = resources.getStringArray(R.array.bank_names)
                if (index != null && index < names.size) bankF.setText(names[index])
            }
        }
        syncCard()

        // The amount field only appears for money categories such as expenses and rent.
        val amtBox = ui.column()
        amtBox.addView(ui.label(getString(R.string.field_amount) + " (" + unitName() + ")", 13f, p.muted), ui.lp(bottom = 4))
        amtBox.addView(amt, ui.lp(bottom = 16))

        // A new receipt can also be recorded in the account of a person.
        var personOn = false
        var personKind = 0
        val personName = ui.field("", getString(R.string.pd_person_name))
        val kindRow = ui.column()
        fun paintKinds() {
            kindRow.removeAllViews()
            kindRow.addView(
                ui.chip(getString(R.string.pd_kind_paid_to), personKind == 0, p.primary) {
                    personKind = 0
                    paintKinds()
                },
                ui.lp(width = WRAP, bottom = 8),
            )
            kindRow.addView(
                ui.chip(getString(R.string.pd_kind_paid_for), personKind == 1, p.primary) {
                    personKind = 1
                    paintKinds()
                },
                ui.lp(width = WRAP),
            )
        }
        paintKinds()
        val personDetails = ui.column().apply { visibility = View.GONE }
        personDetails.addView(personName, ui.lp(bottom = 12))
        personDetails.addView(kindRow, ui.lp())
        val personSwitch = android.widget.Switch(this).apply {
            text = getString(R.string.pd_switch)
            setTextColor(p.text)
            setOnCheckedChangeListener { _, on ->
                personOn = on
                personDetails.visibility = if (on) View.VISIBLE else View.GONE
            }
        }
        val personBox = ui.column()
        personBox.addView(personSwitch, ui.lp(bottom = 12))
        personBox.addView(personDetails, ui.lp(bottom = 8))
        amtBox.addView(personBox, ui.lp())
        fun syncPerson() {
            personBox.visibility =
                if (id == null && isReceiptCategory(cat.text.toString())) View.VISIBLE else View.GONE
        }
        syncPerson()
        cat.onChanged { syncPerson() }
        fun syncAmount() {
            amtBox.visibility = if (isMoneyCategory(cat.text.toString())) View.VISIBLE else View.GONE
            cardBox.visibility = if (isCardCategory(cat.text.toString())) View.VISIBLE else View.GONE
        }
        syncAmount()

        // Receipts of payments made for other people get hints that fit them.
        fun syncHints() {
            val receipt = isReceiptCategory(cat.text.toString())
            ttl.hint = getString(if (receipt) R.string.hint_title_receipt else R.string.field_title)
            bod.hint = getString(if (receipt) R.string.hint_note_receipt else R.string.hint_note)
        }
        syncHints()

        // ---- drafts (new notes only)
        var draftId: String? = draft
        var saved = false

        fun sig(): String = listOf(
            cat.text.toString(),
            ttl.text.toString(),
            amt.text.toString().trim(),
            bod.text.toString(),
            joinCardData(cardData(), ""),
            if (todoOn) todoBody(todoItems()) else "",
        ).joinToString("\u0000")

        // Text that came from another app counts as unsaved, so it is kept as a draft.
        var lastDraft = if (fromShare) "" else sig()

        fun flushDraft() {
            if (id != null || saved) return
            val now = sig()
            if (now == lastDraft) return
            val t = if (todoOn) "" else ttl.text.toString().trim()
            val a = tomanAmount(amt.text.toString())
            val b = if (todoOn) todoBody(todoItems()) else bod.text.toString()
            val cardNow = cardData()
            try {
                val current = draftId
                if (t.isEmpty() && a.isEmpty() && b.isBlank() && cardNow.isEmpty()) {
                    // Everything was erased: nothing is worth keeping.
                    if (current != null) NativeVault.delete(current)
                    draftId = null
                } else {
                    val text = DRAFT_HEADER + cat.text.toString().trim() + "\n" + joinCardData(cardNow, joinAmount(a, b))
                    val name = t.ifEmpty { UNTITLED }
                    if (current == null) {
                        draftId = NativeVault.add(DRAFT_CATEGORY, name, text)
                    } else {
                        NativeVault.edit(current, DRAFT_CATEGORY, name, text)
                    }
                }
                lastDraft = now
            } catch (e: Exception) {
                // The vault is locked, or the draft is in conflict: the draft is not updated.
            }
        }

        val tick = Runnable { flushDraft() }
        fun schedule() {
            if (id != null) return
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, DRAFT_DELAY_MS)
        }

        todoChanged = {
            todoEdited = true
            schedule()
        }
        cat.onChanged {
            syncTodo()
            syncAmount()
            syncHints()
            schedule()
        }
        ttl.onChanged { schedule() }
        amt.onChanged { schedule() }
        bod.onChanged { schedule() }
        boxes.onChanged = {
            syncCard()
            schedule()
        }
        ownerF.onChanged { schedule() }
        expiryF.onChanged { schedule() }
        cvvF.onChanged { schedule() }
        accountF.onChanged { schedule() }
        bankF.onChanged { schedule() }
        shebaF.onChanged {
            syncCard()
            schedule()
        }
        // The shared text is saved as a draft soon, even if nothing more is typed.
        if (fromShare) schedule()

        // Scan button: new card notes only. The draft is saved first, because the camera locks the app.
        if (id == null) {
            cardBox.addView(
                ui.outlineButton(getString(R.string.card_scan)) {
                    flushDraft()
                    scanDraft = draftId
                    scanCategory = cat.text.toString().trim()
                    startScan(this, SCAN_REQUEST)
                },
                0,
                ui.lp(bottom = 12),
            )
        }

        fun changed(): Boolean =
            fromShare ||
                cat.text.toString() != category ||
                ttl.text.toString() != title ||
                normalizeAmount(amt.text.toString()) != normalizeAmount(shownAmount) ||
                bod.text.toString() != split.text ||
                cardData() != card0 ||
                (todoOn && todoEdited)

        fun leave() {
            if (!changed()) {
                showBrowse()
                return
            }
            val dialog = AlertDialog.Builder(this)
            if (id == null) {
                dialog.setMessage(getString(R.string.keep_draft_message))
                dialog.setPositiveButton(getString(R.string.keep_draft)) { _, _ ->
                    flushDraft()
                    showBrowse()
                }
                dialog.setNegativeButton(getString(R.string.discard)) { _, _ ->
                    saved = true
                    draftId?.let { d -> runCatching { NativeVault.delete(d) } }
                    showBrowse()
                }
                dialog.setNeutralButton(getString(R.string.keep_editing), null)
            } else {
                dialog.setMessage(getString(R.string.discard_changes_message))
                dialog.setPositiveButton(getString(R.string.discard)) { _, _ -> showBrowse() }
                dialog.setNegativeButton(getString(R.string.keep_editing), null)
            }
            dialog.show()
        }

        fun save() {
            val c = cat.text.toString().trim()
            val isTodo = isTodoCategory(c)
            val todoNow = if (isTodo) todoItems().filter { it.text.isNotBlank() } else emptyList()
            val t = if (isTodo) TODO_TITLE else ttl.text.toString().trim()
            val a = tomanAmount(amt.text.toString())
            val b = if (isTodo) todoBody(todoNow) else joinCardData(cardData(), joinAmount(a, bod.text.toString()))
            if (c.isEmpty() || (!isTodo && t.isEmpty())) {
                toast(getString(R.string.category_title_required))
                return
            }
            if (isTodo && todoNow.isEmpty()) {
                toast(getString(R.string.todo_err_empty))
                return
            }
            if (c.equals(DRAFT_CATEGORY, ignoreCase = true)) {
                toast(getString(R.string.reserved_draft_choose, Lang.isolate(DRAFT_CATEGORY)))
                return
            }
            if (isDebtCategory(c)) {
                toast(getString(R.string.bd_reserved, Lang.isolate(DEBT_CATEGORY)))
                return
            }
            if (isChequeCategory(c)) {
                toast(getString(R.string.ch_reserved, Lang.isolate(CHEQUE_CATEGORY)))
                return
            }
            if (isPeopleCategory(c)) {
                toast(getString(R.string.pd_reserved, Lang.isolate(PEOPLE_CATEGORY)))
                return
            }
            if (isSettingsCategory(c)) {
                toast(getString(R.string.reserved_settings, Lang.isolate(SETTINGS_CATEGORY)))
                return
            }
            if (isMoneyCategory(c) && a.isNotEmpty() && parseAmount(a) == null) {
                toast(getString(R.string.amount_invalid, num(125000)))
                return
            }
            val usePerson = id == null && personOn && isReceiptCategory(c)
            val personAmount = if (usePerson) parseAmount(a) else null
            val personNameText = personName.text.toString().trim()
            val personWay = if (personKind == 0) Way.OWE else Way.OWED
            val personIsDebt = personKind != 0
            if (usePerson) {
                if (personNameText.isEmpty()) {
                    toast(getString(R.string.pd_err_name))
                    return
                }
                if (personAmount == null || personAmount.signum() <= 0) {
                    toast(getString(R.string.pd_err_person_amount))
                    return
                }
            }
            saved = true
            inBackground(
                work = {
                    if (id == null) NativeVault.add(c, t, b) else NativeVault.edit(id, c, t, b)
                    if (usePerson && personAmount != null) {
                        recordPersonEntry(personNameText, personWay, personIsDebt, personAmount, t)
                    }
                    if (homeSettings.categories.none { it.equals(c, ignoreCase = true) }) {
                        writeSettings(homeSettings.withCategory(c))
                    }
                    Unit
                },
                onFail = { saved = false },
                done = {
                    // The note is safe now, so its draft is no longer needed.
                    draftId?.let { d -> runCatching { NativeVault.delete(d) } }
                    openCategory = c
                    openList("")
                },
            )
        }

        onBack = { leave() }

        val heading = when {
            id != null -> getString(R.string.edit_note)
            draft != null -> getString(R.string.draft)
            else -> getString(R.string.new_note)
        }

        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        val header = ui.row()
        header.addView(ui.pill(getString(R.string.back), filled = false) { leave() }, ui.lp(width = WRAP))
        header.addView(View(this), ui.lp(width = 0, height = 1, weight = 1f))
        header.addView(ui.pill(getString(R.string.save), filled = true) { save() }, ui.lp(width = WRAP))
        col.addView(header, ui.lp(bottom = 16))
        col.addView(ui.label(heading, 28f, bold = true), ui.lp(bottom = 16))

        if (id == null) {
            col.addView(ui.label(getString(R.string.field_category), 13f, p.muted), ui.lp(bottom = 4))
            col.addView(cat, ui.lp(bottom = 16))
        }

        col.addView(titleLabel, ui.lp(bottom = 4))
        col.addView(ttl, ui.lp(bottom = 16))
        col.addView(todoBox, ui.lp())
        col.addView(cardBox, ui.lp())
        col.addView(amtBox, ui.lp())
        col.addView(noteLabel, ui.lp(bottom = 4))
        col.addView(bod, ui.lp())

        if (id != null) {
            col.addView(
                ui.outlineButton(getString(R.string.export_note)) {
                    // Exports what is on the screen now, including edits not saved yet.
                    val item = ExportItem(
                        cat.text.toString().trim(),
                        if (todoOn) getString(R.string.todo_title) else ttl.text.toString().trim(),
                        if (todoOn) "" else amt.text.toString().trim(),
                        if (todoOn) todoExportText(todoItems()) else bod.text.toString(),
                        null,
                    )
                    val lines = buildNoteLines(this, item)
                    askExport(safeName(item.title)) { lines }
                },
                ui.lp(top = 24),
            )
            col.addView(
                ui.dangerButton(getString(R.string.delete_note)) { confirmDelete(id) },
                ui.lp(top = 12),
            )
        }
        if (draft != null) {
            col.addView(
                ui.dangerButton(getString(R.string.delete_draft)) {
                    AlertDialog.Builder(this)
                        .setMessage(getString(R.string.delete_draft_confirm))
                        .setPositiveButton(getString(R.string.delete)) { _, _ ->
                            val d = draftId
                            saved = true
                            if (d != null) {
                                inBackground(
                                    work = { NativeVault.delete(d) },
                                    onFail = { saved = false },
                                    done = { openList("") },
                                )
                            } else {
                                openList("")
                            }
                        }
                        .setNegativeButton(getString(R.string.cancel), null)
                        .show()
                },
                ui.lp(top = 24),
            )
        }
        show(scrolled(col))
        // Set after show(), which clears it: leaving the screen saves the draft first.
        if (id == null) editorFlush = { flushDraft() }
    }

    private fun confirmDelete(id: String) {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.delete_note_confirm))
            .setPositiveButton(getString(R.string.delete)) { _, _ ->
                inBackground(work = { NativeVault.delete(id) }, done = { openList("") })
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    // --------------------------------------------------------------- conflict

    internal fun showConflict(id: String, versions: List<Version>) {
        onBack = { showBrowse() }
        val col = ui.column().apply { setPadding(dp(16), dp(20), dp(16), dp(32)) }
        val header = ui.row()
        header.addView(ui.pill(getString(R.string.back), filled = false) { showBrowse() }, ui.lp(width = WRAP))
        col.addView(header, ui.lp(bottom = 16))
        col.addView(ui.label(getString(R.string.conflict_title), 28f, bold = true))
        col.addView(
            ui.banner(
                getString(R.string.conflict_explain),
            ),
            ui.lp(top = 12, bottom = 12),
        )
        for (v in versions) {
            val card = ui.card()
            val counter = Lang.localizeDigits(v.counter.toString(), Lang.current(this))
            card.addView(
                ui.label(getString(R.string.version_edit, Lang.isolate(v.id.take(8)), counter), 13f, p.muted),
            )
            val content = if (v.deleted) getString(R.string.deleted_marker) else "${v.category} · ${v.title}\n\n${v.body}"
            card.addView(ui.label(content, 16f, userText = true), ui.lp(top = 8, bottom = 12))
            card.addView(
                ui.primaryButton(getString(R.string.keep_this_version)) {
                    inBackground(work = { NativeVault.resolve(id, v.id) }, done = { openList("") })
                },
            )
            col.addView(card, ui.lp(bottom = 12))
        }
        show(scrolled(col))
    }
}
