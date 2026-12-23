# Cheques, card details and scan, reminders, Persian fast note checklist

**Status: IN PROGRESS. Round 1 done (config, build, workflow, Persian fast note). Round 2 done (pure card logic `CardFields.kt`, `CardScan.kt` and their tests). Round 3 done (pure logic: `BankBins.kt`, `Cheque.kt`, `Reminders.kt`, their tests, `bank_names` strings). Round 4 done (all new strings in both languages, `numeric` in `Ui.field`, `CardBoxes.kt` and its test `CardBoxesTest.kt`). Round 5 done (Cheques: `DatePickerRow.kt`, `ChequesScreen.kt`, wiring in `NotesActivity.kt`). Round 6 done (card editor fields in four boxes, copy, share, CVV2 left out of category export, `loadAmounts`). Round 7 done (scan: `CardOcr.kt`, manifest provider, scan button, `onActivityResult`, `takeScan` in `openList`; written but not built or tested yet). Round 8 done (reminders on the home screen: `reminderBox`, `loadReminders`, `reminderText`; written but not built or tested yet). Round 9 done (docs: `android/README.md`, `docs/USAGE.md`, `docs/USAGE.fa.md`). Round 10 done (docs: `README.md`, `docs/DEVELOPER_GUIDE.md`, `secure-notes-plan.md`). Build state: commit `6a4aa92` (rounds 1 to 10) is green on GitHub (`CI` and `Android APK`, including string keys, unit tests and the permission check). It was also built locally on Fedora (unit tests pass) and installed and launched on the emulator `snotes_api34`. Status: 0.8.1 released (D17, D18). `v0.8.0` was published first, the owner's review found two problems (card fields and scan missing in the Persian app, fast note tile not Persian), and both are fixed and confirmed working in `v0.8.1`. Development is paused by the owner for now. Still open for later: the rest of the manual checks (see Verification, only the scan and the fast note were confirmed) and the open risks, which stay unticked until really checked (D18); fixes found then ship as 0.8.2 or later. Status once 0.8.0 is out: "0.8.0 released, manual review pending" (D18). No decision is open.**

**Goal:** a Cheques section (cheques I must pay and cheques others must pay me), in-app reminders for bank loans and cheques (3 days before to 3 days after the due date), full debit card details with a card-number scan and copy/share, and the Persian name «یادداشت سریع» for the fast note.

**Task (my words):** "i want to run the apk locally, i have android studio and android emulator, i want to refine uiux of app and also add new features to it, i want have a category named cheques, to save cheques that i have to pay and cheques that other people should pay me, also i want notification for bank loans 3 days before and after their due date, also notification for cheques due date, next feature that i want for debit card storing, i want to have camera scan feature that saves card 16 digit number, cvv2 and sheba number and account number and name of card owner and bank that card assigned to, and also option of copying card number to clipboard and share card that shares card number and owner name, also i want card notes don't be simple text be 4 digit separated boxes, next feature that i want is that fast notes in persian language be یادداشت سریع"

Saved in `docs/` (no subfolder exists there).

## Scope

In:
- Run the app on the Android Studio emulator (dev APK also built for x86_64, install steps documented).
- Cheques: reserved category `cheques`, home tile, list, detail, form, totals.
- Reminders: in-app banner on the home screen for bank debt months and cheques (3 days before to 3 days after the due date).
- Debit card notes in the category `cards`: four 4-digit boxes for the number, owner name, expiry, CVV2, Sheba, account number, bank; bank suggested from the card number; copy and share buttons.
- Card scan: system camera, text recognition on the phone, fields filled for you to check, photo deleted at once.
- Persian name «یادداشت سریع» for the fast note.
- New strings in both languages, tests, docs, release 0.8.0.

Out of scope (deliberately not touched):
- `notes-core`, `notes-android` (Rust), `FORMAT.md`, the vault format. Only new body lines of ordinary notes.
- System notifications, alarms, `POST_NOTIFICATIONS`, background work (see D1).
- General UI/UX refinement of existing screens: handled later, one page at a time with the UI/UX audit prompt (D13). Only the screens made new or changed by this task are designed here.
- Showing CVV2 only after a second passphrase prompt, clipboard auto-clear, compaction, attachments, storing any photo.
- Merging old notes of the category `Fast notes` into the Persian tile.
- Moving the date selectors of `DebtsScreen.kt` into a shared helper (the new helper is used by cheques only).
- `release.yml` (not reviewed in this task).
- Jalali/Persian digit recognition in the scan (the recognizer reads Latin digits only).

## Decisions taken

- [x] D1: how notifications work while the vault is locked - chosen: "only in app notification". Default detail (change if you disagree): reminders are a banner list on the home screen after unlock, computed from the vault each time; nothing is stored outside the vault, no system notification, no new permission. The phone shows nothing while the app is closed.
- [x] D2: when reminders fire - chosen: "2 b", a daily reminder from 3 days before the due date until the item is paid or cashed, ending 3 days after. In the app: an unpaid bank debt month or a pending cheque is listed on every unlock while today is from due-3 to due+3 days. After due+3 the reminder stops (the overdue marks on the lists stay).
- [x] D3: card scan engine and photo - chosen: "3 c", no image is saved in the vault, only text; the recognizer gathers information and, if it fails, the user fills the empty fields by hand; "if google ml kit is better use it instead of ocrs". Default (change if you disagree): ML Kit text recognition, the bundled offline variant, instead of `ocrs`, because it needs no model files and no extra Rust code and is far more accurate. It is the app's first library and it is closed source.
- [x] D4: auto-lock during the scan - chosen: "1 b", the app locks as usual while the camera is in front; the read text is kept in memory for 2 minutes and the card form opens with the fields filled after the next unlock.
- [x] D5: what a Cheques section is - default (change if you disagree): a dedicated screen like Bank Debts, not a plain category. Reserved category `cheques` (encrypted notes, syncs, no Rust or format change), always shown as a tile, hidden from the ordinary tile list and rejected as a typed category.
- [x] D6: cheque fields - default (change if you disagree): the note title is the other person (payee or payer); the body holds amount, direction (`owe` = I pay, `owed` = I receive, same `Way` as People debts), calendar, due date, done flag, and optional cheque number, bank and note. Dates follow the calendar used when entered, as for Bank Debts.
- [x] D7: card note fields - default (change if you disagree): number, owner name, expiry (MM/YY, printed on the card and named in the plan), CVV2, Sheba, account number, bank, stored as lines at the top of the body of a note in `cards`, in this order, after which the free note text follows. Old notes with only `Card: ...` still open.
- [x] D8: scan scope - default (change if you disagree): the Scan button is shown for new card notes only; it fills empty fields only and never overwrites typed text. It can read number, expiry, Sheba and, when labelled, CVV2; owner name is a best guess; account number and bank are never on the card (bank is guessed from the first 6 digits).
- [x] D9: the number input - chosen: "4 digit separated boxes". Four boxes, each 4 digits, always left to right, English digits, automatic jump to the next box, paste of a whole number spread over the boxes. Stored as `Card: dddd dddd dddd dddd`, unchanged.
- [x] D10: copy and share - default (change if you disagree): Copy puts the 16 digits without spaces on the clipboard and marks the clip as sensitive on Android 13 and newer. Share sends text only: owner name, new line, number in 4 groups. CVV2, Sheba and account are never shared.
- [x] D11: Persian fast note - default (change if you disagree): the stored category name follows the app language when the plus is pressed: `Fast notes` in English, «یادداشت سریع» in Persian. Old notes in `Fast notes` keep their own tile.
- [x] D12: emulator - default (change if you disagree): the dev APK (`android-apk.yml`) also gets the x86_64 library, so it runs on a normal PC emulator (Android 11 or newer image). Releases stay ARM only.
- [x] D13: UI/UX refinement - default (change if you disagree): not part of this checklist; it becomes its own task, audited page by page after this one.
- [x] D14: checks on typed card data - default (change if you disagree): a wrong card number checksum (Luhn) or a wrong Sheba (length or checksum) shows a red hint under the field, but never blocks saving.
- [x] D15: cheque form drafts - default (change if you disagree): no draft for the cheque form (bank debts and ordinary notes keep theirs).
- [x] D16: version - default (change if you disagree): release `0.8.0` (new features). Timing changed by D17.
- [x] D17: release order - chosen: "1 a", publish `0.8.0` now, do the manual emulator and phone checks on the published build, and ship fixes as `0.8.1`.
- [x] D18: items only the owner can verify - chosen: "2 a", the manual checks and the open risks stay unticked until they are really checked; after publishing, the status line says "0.8.0 released, manual review pending".

- [x] D19: fast note category - default (change if you disagree): the tile and header show «یادداشت سریع» in Persian (and "Fast notes" in English) for both stored names; the plus reuses the existing fast-note category if one exists, so no second tile appears. Old notes are not renamed or merged.

## Open decisions

None

## Tasks

All Kotlin paths are under `android/app/src/main/kotlin/app/snotes/`, tests under `android/app/src/test/kotlin/app/snotes/`, resources under `android/app/src/main/res/`.

### Config and build

- [x] `android/gradle.properties`: add the line `android.useAndroidX=true`. Why: ML Kit brings AndroidX libraries, and the Android Gradle plugin fails without this switch. Related: `android/app/build.gradle.kts`.
- [x] `android/app/build.gradle.kts`: in `dependencies` add `implementation("com.google.mlkit:text-recognition:16.0.1")` (bundled, offline; if CI cannot resolve that version, use the newest 16.x). Rewrite the comment above the block: ML Kit is the only app dependency and why (card scan), JUnit is test only. Related: `docs/DEVELOPER_GUIDE.md`, `android/README.md`.
- [x] (round 1: tools namespace and INTERNET removal done; round 7: the `<provider>` line is added now that `CardOcr.kt` exists) `android/app/src/main/AndroidManifest.xml`: add `xmlns:tools="http://schemas.android.com/tools"` to `<manifest>`; add `<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />` (keeps the "no internet permission" promise even if a library merges it); add inside `<application>` `<provider android:name=".ScanPhotoProvider" android:authorities="app.snotes.scan" android:exported="false" android:grantUriPermissions="true" />`. Do NOT declare the CAMERA permission: the system camera app takes the photo, so none is needed. Related: `CardOcr.kt` (new).
- [x] `.github/workflows/android-apk.yml`: add `x86_64-linux-android` to the `targets:` of `dtolnay/rust-toolchain` and `-t x86_64` to the `cargo ndk` line (D12). Add a step after "Build the debug APK" that fails the run if the APK asks for a forbidden permission: `"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions "$APK" | tee "$RUNNER_TEMP/perms.txt"` then `! grep -E 'INTERNET|CAMERA' "$RUNNER_TEMP/perms.txt"`. Related: `RELEASING.md` says to wait for a green `android-apk.yml` run before tagging, so this check also guards the release.

### Card details (pure logic first)

- [x] (round 2, `BankBins.kt` is still open, see the next item) New `CardFields.kt`: `class CardData(number, owner, expiry, cvv, sheba, account, bank)` (all strings, number as 16 ASCII digits or fewer); `class CardDataSplit(data, rest)`; `splitCardData(body)` reads the block of leading lines `Card:`, `Owner:`, `Expiry:`, `CVV2:`, `Sheba:`, `Account:`, `Bank:` (any order, each once, the block must start with the `Card:` line, stops at the first other line, so ordinary text is never swallowed); `joinCardData(data, rest)` writes them in the fixed order, always starting with `Card: <digits grouped by 4>` (even empty), and returns `rest` unchanged when every field is empty. Reuse `formatCard` and `cardDigits` from `CardNumber.kt` (keep `splitCard` and `joinCard` and their tests as they are). Also: `isValidLuhn(digits)`, `shebaNormalized(text)` (upper case, `IR` plus 24 ASCII digits, spaces and Persian digits removed), `isValidSheba(text)` (length and mod 97 check), `normalizeExpiry(text)` (`MM/YY`, accepts `MM/YYYY` and Persian digits). Related: tests below, `NotesActivity.kt` editor.
- [x] (round 3: the prefixes were written from memory, 40 rows, no network check; compare them with a public BIN list when a phone check shows a wrong bank. `BANK_COUNT` is 31 and must equal the length of `bank_names`) New `BankBins.kt`: a table of the first 6 digits of Iranian cards to an index into the string-array `bank_names`, and `bankIndexForCard(number): Int?`. The table content is taken from a public BIN list in the round that writes it (the guess is only a suggestion, the field stays editable). Related: both `strings.xml` (`bank_names`).
- [x] (round 2) New `CardScan.kt` (pure, no Android classes): `class ScanResult(number, expiry, cvv, sheba, owner)` and `parseCardText(text): ScanResult`. Number: a run of 16 digits (spaces or dashes between groups allowed), preferring one that passes Luhn. Expiry: `MM/YY` or `MM/YYYY`, month 01 to 12. CVV2: 3 or 4 digits only when a label `CVV2` or `CVV` stands before it. Sheba: `IR` plus 24 digits with optional spaces. Owner: a line of two or more upper case Latin words without digits, only if exactly one such line exists. `fun ScanResult.mergeInto(data: CardData): CardData` fills only fields that are empty. Related: `CardOcr.kt`, tests.
- [x] (round 3: all three test files are written) Tests: new `CardFieldsTest.kt` (split/join round trip, old `Card:`-only body, free text starting with `Owner:` untouched, empty data leaves body unchanged, Luhn with 4111 1111 1111 1111, Sheba good and bad checksum, expiry forms), `CardScanTest.kt` (sample OCR texts: normal card, spaced digits, no number, two candidate numbers, CVV with and without label, merge keeps typed fields), `BankBinsTest.kt` (known prefix, unknown prefix, short number). Use the imports of `CardNumberTest.kt`.

### Card details (screens)

- [x] (round 4) `Ui.kt` `field(...)`: add `numeric: Boolean = false` (input type number, used for CVV2). Related: `NotesActivity.kt`.
- [x] (round 4; the tests are in the new `CardBoxesTest.kt`, an overflow typed into a full box spreads over this and the later boxes and overwrites them) New `CardBoxes.kt`: a helper that builds one row of four boxes with `ui.field(...)` (forced left to right via `layoutDirection`, center text, number keyboard, `ltr = true`) and exposes `digits` (get/set, 16 ASCII digits max) and `onChanged`. Behaviour: Persian and Arabic digits typed are converted; a full box moves the focus to the next; backspace in an empty box moves to the previous box and deletes its last digit; text longer than 4 digits (paste) is spread over this and the next boxes. A pure function `splitIntoBoxes(digits): List<String>` carries the spread logic so it can be tested. Related: `CardFieldsTest.kt` gets one test for `splitIntoBoxes`.
- [x] (round 6) `NotesActivity.kt` `showEditor`: replace `splitCard` and the single `cardField` (and `attachCardFormatting`) with `splitCardData`, the four boxes and new fields owner, expiry, CVV2 (numeric), Sheba (`ltr`), account (`ltr`), bank. All of them live in `cardBox`, which stays visible only for the category `cards` (`syncAmount`). Show the red hints of D14 under number and Sheba. When the number reaches 6 digits and the bank field is empty, fill it from `bankIndexForCard` using `resources.getStringArray(R.array.bank_names)` (never overwrite typed text). Related: `loadAmounts`, `loadCategoryItems` (below).
- [x] (round 6) Same function, `sig()`, `flushDraft()`, `changed()`, `save()`: store and compare `joinCardData(data, joinAmount(a, body))` instead of `joinCard(...)`; the draft keeps all card fields (the draft empty-check must count every card field). The first lines of the vault stay English (`Card:`, `Owner:`, ...), only labels are translated.
- [x] (round 6) Same function, buttons under the card fields: "Copy card number" (D10: clipboard, 16 digits, `ClipDescription.EXTRA_IS_SENSITIVE` extra on API 33 and newer, toast "Copied") and "Share card" (D10: `Intent.ACTION_SEND`, `text/plain`, chooser). Both read the values on screen and are shown only when the number is not empty. Related: `onStop` locks the vault when the share sheet opens (accepted).
- [x] (round 6) `NotesActivity.kt` `loadAmounts`: read the amount from `splitCardData(...).rest` instead of `splitCard(...).rest`. Why: a note body can now begin with several card lines.
- [x] (round 6) `NotesActivity.kt` `loadCategoryItems` (category export): for a card note, leave the CVV2 line out of the exported text (default, the export file is not encrypted); keep the other lines. Related: `Export.kt` unchanged, `docs/USAGE.md` mentions it.

### Card scan

- [x] (round 7: `CardOcr.kt` is written, with a hand-made `ScanPhotoProvider`; it assumes the `ScanResult` fields are `String` and uses `isNullOrEmpty`, the first build compiled with it. The manifest `<provider>` line is added. Not tested on the emulator or the phone yet.) New `CardOcr.kt`: `class ScanPhotoProvider : ContentProvider` (plain Android, no AndroidX) that serves only the file `cacheDir/scan/card.jpg` through `openFile` for the Uri `content://app.snotes.scan/card.jpg`; every other path fails. `fun startScan(activity, requestCode)`: creates the folder, builds `Intent(MediaStore.ACTION_IMAGE_CAPTURE)` with `EXTRA_OUTPUT` the Uri and `FLAG_GRANT_WRITE_URI_PERMISSION`, catches `ActivityNotFoundException`. `fun recognizeCard(context, onDone: (ScanResult?) -> Unit)`: decodes the file with `BitmapFactory` (downsampled to at most about 2000 px), applies the EXIF rotation (`android.media.ExifInterface`), runs the ML Kit Latin recognizer (`TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)`), calls `parseCardText`, ALWAYS deletes the file and closes the recognizer, even on failure, and returns null when nothing usable was read. `fun sweepScanFiles(context)` deletes leftovers. No image is ever written to the vault or anywhere else.
- [x] (round 7: also a `scanBanner` on the unlock screen that hides when reading ends, and an `unlocked` flag) `NotesActivity.kt`: state `pendingScan` (ScanResult, draft id, category, time) with the 2-minute limit of `SHARE_TTL_MS`, a flag for "reading still running" and one for "vault unlocked"; call `sweepScanFiles(this)` in `onCreate`; override `onActivityResult` (with `@Suppress("DEPRECATION")`) to start `recognizeCard`; on success store the result, on failure toast "Nothing was read, fill the fields by hand". Because the camera app hides this one, `onStop` locks the vault (D4): when the text arrives after the unlock, apply it at once.
- [x] (round 7) `NotesActivity.kt` `showEditor`: a "Scan card" button inside `cardBox`, shown only when `id == null` (D8). On tap: call `flushDraft()` first, then start the scan with the current draft id (may be null) and category. Related: `editorFlush` already saves the draft in `onStop`.
- [x] (round 7: the draft path also passes `fromShare = true`, so leaving without saving keeps the scanned fields as a draft; the helper is `openScanned`) `NotesActivity.kt` `openList`: after `takeShare()` add `takeScan()`; if a fresh scan exists open the card form with the fields merged through `mergeInto`: with a draft id, `openDraft(id, v, scan)` (new optional parameter) merges before `showEditor(null, category, title, body, id)`; with no draft, `showEditor(null, "cards", "", mergedBody, null, true)` (`fromShare = true` so leaving without saving still keeps a draft). Toast: "Scan done, check every field". Related: the unlock screen shows a small banner "Reading the card photo..." while the reading runs.

### Reminders

- [x] (round 3) New `Reminders.kt` (pure): `const val REMIND_DAYS = 3`, `enum RemKind { BANK, CHEQUE_PAY, CHEQUE_GET }`, `data class Reminder(kind, noteId, name, amount, days)` with `days = due - today` (positive: in N days, 0: today, negative: late), and `findReminders(debts, cheques, today)`: every unpaid month of a bank debt (`BankDebt.unpaidMonths()`, `dueLocal(k)`) and every pending cheque whose due date is within -3 to +3 days; conflicted or unreadable notes are skipped (as in the totals); sorted by due date. Related: `BankDebt.kt`, `Cheque.kt`.
- [x] (round 8: overdue reminders use the danger banner colour; the box sits above the New category button) `NotesActivity.kt` `showHome`: add a `reminderBox` column under the banners and a `loadReminders(token)` thread (same pattern as `loadAmounts`: read the bodies of the debt and cheque notes with `NativeVault.show`, parse, call `findReminders`, update the box only if `token == screenId`). Each reminder is a tappable banner that opens `debts.openById(id)` or `cheques.openById(id)`. Nothing is shown when there is no reminder. Related: `DebtsScreen.openById`, `ChequesScreen.openById`.
- [x] (round 3; the "several months" case became a month-end clamp case, because monthly dues are never within one 7-day window) Tests: new `RemindersTest.kt`: day -4 and +4 are not listed, -3, 0 and +3 are; a paid month and a done cheque are not listed; several unpaid months of one debt; month end clamping through `dueLocal`.

### Cheques

- [x] (round 3: data class, parser, writer, totals; the screens are still open) New `Cheque.kt`: `const val CHEQUE_CATEGORY = "cheques"`, `isChequeCategory`, `data class Cheque(name, way: Way, amount, calendar: CalKind, due: CalDate, done, number, bank, note)` with `parse(name, body)` (unknown or repeated lines make it null, as in `BankDebt.parse`) and `toBody()`. Body format (D6):

        Amount: 5000000
        Way: owe
        Calendar: jalali
        Due: 1405-09-15
        Done: 0
        Number: 123456
        Bank: Melli
        Note: text

  `Number`, `Bank` and `Note` are left out when empty; a note has no line breaks. Helpers: `dueLocal()`, `isOverdue(today)`, and `chequeTotals(list)` (pending to pay, pending to receive, pending count). Reuse `splitAmount`, `joinAmount`, `parseAmount`, `JalaliDate`, `Way`.
- [x] (round 3) Test: new `ChequeTest.kt`: round trip for both ways and both calendars, optional lines, unknown line returns null, totals, overdue.
- [x] (round 5) New `DatePickerRow.kt`: the year / month / day selectors (year left, month middle, day right, forced left to right, month names from `bd_months_*`, day list follows the month length) as a small class used by the cheque form; a copy of the logic inline in `DebtsScreen.showForm`, which stays untouched. Related: strings `bd_year`, `bd_month`, `bd_day` are reused.
- [x] (round 5) New `ChequesScreen.kt`, list: top card (I must pay, I will receive, pending count), rows sorted pending first by due date then done ones, each row with person, amount, direction badge, due date, OVERDUE / DONE marks; `+` opens the form; conflicted rows open the conflict screen, unreadable rows ask to delete (same pattern as `DebtsScreen.kt`). Needs `a.notes`, `a.inBackground`, `a.show`, `a.screen`, `a.scrolled`, `a.showConflict`, which are already `internal`.
- [x] (round 5) Same file, detail: all fields, a button "Mark as paid" / "Mark as cashed" (and back to pending) that saves with `NativeVault.edit`, Edit, Delete (with confirmation). `openById(id)` for search results and reminders.
- [x] (round 5) Same file, form: direction chips (I pay / I receive), person, amount (`groupAmount = true`, `ltr = true`), date selectors, cheque number, bank, note; validation with toasts (name, amount above zero, valid date); saves with `NativeVault.add` / `edit` and refreshes `a.notes` like `DebtsScreen.kt`. No draft (D15).
- [x] (round 5) `NotesActivity.kt`: `internal val cheques by lazy { ChequesScreen(this) }`; `fillHome`: leave `isChequeCategory` out of the normal groups, add `groups[CHEQUE_CATEGORY]`, a `displayName` (`ch_title`) and `onClick` to `cheques.showList()`; `showNote`: route `isChequeCategory` to `cheques.openById(id)`; `askNewCategory` and editor `save()`: reject `cheques` (new string `ch_reserved`); the suggestion chips filter also leaves `cheques` out. Related: long press pin already works for any tile key.
- [x] `Tiles.kt` `categoryIcon`: add `"cheques" -> "📃"` and `"یادداشت سریع" -> "⚡"` (and keep `fast notes`).

### Persian fast note

- [x] Both `strings.xml`: new key `fast_category` = `Fast notes` in `values/`, `یادداشت سریع` in `values-fa/`. `NotesActivity.kt` `showHome`: the plus calls `showEditor(null, getString(R.string.fast_category), "", "")` instead of `FAST_CATEGORY`. Keep the constant `FAST_CATEGORY` in `HomeSettings.kt` (tests and old notes). Related: `Tiles.kt` icon above, `docs/USAGE.fa.md`.

### Strings (both `values/strings.xml` and `values-fa/strings.xml`, same keys, CI checks them)

- [x] (round 4, with `bank_names` from round 3) Card: `field_owner`, `field_expiry`, `field_cvv2`, `field_sheba`, `field_account`, `field_bank`, `card_copy`, `card_share`, `card_copied`, `card_share_title`, `card_scan`, `card_bad_number`, `card_bad_sheba`, and `<string-array name="bank_names">` (same length and order in both files).
- [x] (round 4) Scan: `scan_reading`, `scan_done`, `scan_none`, `scan_no_camera`.
- [x] (round 4) Reminders: `rem_title`, plurals `rem_bank_in`, `rem_bank_late`, string `rem_bank_today`, and the same three for paying a cheque (`rem_pay_*`) and for a cheque to receive (`rem_get_*`); each takes name, amount and the number of days.
- [x] (round 4) Cheques: `ch_title` (Persian «چک‌ها» with the zero-width non-joiner), `ch_to_pay`, `ch_to_receive`, `ch_pending_count`, `ch_empty_title`, `ch_empty_hint`, `ch_way_pay`, `ch_way_get`, `ch_name_pay`, `ch_name_get`, `ch_amount`, `ch_number`, `ch_bank`, `ch_note`, `ch_mark_paid`, `ch_mark_cashed`, `ch_mark_pending`, `ch_done`, `ch_overdue`, `ch_form_new`, `ch_form_edit`, `ch_delete`, `ch_delete_confirm`, `ch_err_name`, `ch_err_amount`, `ch_err_date`, `ch_reserved`.
- [x] `fast_category` (see above).

### Docs (both languages in the same round as the feature)

- [x] (round 9) `android/README.md`: new sections "Cheques", "Reminders", "Card details and scan" (what is stored, that no photo is kept, that the app has no CAMERA and no internet permission, ML Kit is the one library); replace "plain Android views, no libraries" and "Only arm64 and 32-bit ARM phones are built" with the new facts (ML Kit; dev builds also x86_64); add "Run on the Android Studio emulator": `gh run download <run id> -n snotes-apk`, then `adb install -r app-debug.apk`, system image Android 11 or newer (x86_64), the emulator vault is separate from the phone, fake data only.
- [x] (round 9: the Persian text needs a native reader, see Risks) `docs/USAGE.md` and `docs/USAGE.fa.md`: cheques tile, reminders (only inside the app, shown after unlock), card fields, scan, copy and share, category export leaves CVV2 out, «یادداشت سریع». Update "Limits" (no clipboard clearing still true).
- [x] (round 10) `README.md`: remove "OCR of card photos" from "Not implemented yet", mention cheques and card scan under Status. `docs/DEVELOPER_GUIDE.md`: change "Keep the Android app free of libraries" to say ML Kit is the one exception. `secure-notes-plan.md`: in the OCR part and Stage 9 note that ML Kit (bundled, offline) was chosen over `ocrs` and why.

### Release

- [x] (done: `v0.8.0` published 2026-12-23, green `release.yml`) Release 0.8.0 before the manual checks (D17): set `version = "0.8.0"` in `Cargo.toml`, run `cargo update --workspace --offline`, commit and push, wait for green `CI` and `Android APK`, tag `v0.8.0`, watch `release.yml` (see `RELEASING.md`). The owner installs the APK himself.
- [x] (fixed in 0.8.1, owner confirmed the camera scan works in the app) Review of 0.8.0 found: the card fields, copy, share and Scan button never appeared in the Persian app, because `isCardCategory` only matched `cards` while the Persian suggestion is «کارت‌ها». Fixed in `CardNumber.kt` (English and Persian names, same list as the tile icon). Test added in `CardNumberTest.kt`. The first 0.8.1 CI run failed the string-key check because `ch_unreadable_msg` existed only in `values/strings.xml`; it is now in `values-fa/strings.xml` too. Waiting for a green run.
- [x] (fixed in 0.8.1, owner confirmed it is resolved) Review of 0.8.0 found: an existing "Fast notes" tile stayed English in the Persian app. Fixed with `isFastCategory` in `HomeSettings.kt` and the display name in `NotesActivity.kt` (D19). Written, not yet built or tested.
- [x] (fixed in 0.8.1) Also in 0.8.1: cheque screens used the Bank Debts strings for the due date; they now use `ch_due` and `ch_due_date`, and the name field hint follows the direction.
- [ ] Later (development paused by the owner): finish the manual checks listed in Verification (cheques, reminders, card fields, copy and share, update over an older build) and release any fixes as 0.8.2 or later the same way.
- [x] (`v0.8.1` released 2026-12-23; its first CI run failed the string-key check because `ch_unreadable_msg` was missing in Persian, fixed and green) After the manual checks: fix every problem they find and release it as `0.8.1` the same way (D17). Version bumped to 0.8.1 in `Cargo.toml`; tag `v0.8.1` only after green `CI` and `Android APK`.

## Local build and emulator (Fedora PC)

The rule in `docs/DEVELOPER_GUIDE.md` against local builds is about the phone (Termux); on the PC a local build works (the guide now says so). Set up once (done): Rust via rustup with target `x86_64-linux-android`, `cargo-ndk`, SDK platform 34, build-tools 34.0.0, NDK 26.1.10909125 under `~/Android/Sdk`, Gradle 8.9 in `~/gradle/gradle-8.9`, Temurin JDK 17 in `~/jdk17` (the system Java is 25, which Gradle 8.9 cannot run, so `JAVA_HOME=$HOME/jdk17` is required), system image `system-images;android-34;google_apis;x86_64`, and the emulator `snotes_api34` (the old `Pixel_API36` has no system image).

- Rust library, only when Rust files change: `env ANDROID_HOME=$HOME/Android/Sdk ANDROID_NDK_HOME=$HOME/Android/Sdk/ndk/26.1.10909125 PATH=$HOME/.cargo/bin:$PATH cargo ndk -t x86_64 -o android/app/src/main/jniLibs build --release -p notes-android` (run in `~/snotes`).
- APK: `cd ~/snotes/android && env JAVA_HOME=$HOME/jdk17 ANDROID_HOME=$HOME/Android/Sdk ~/gradle/gradle-8.9/bin/gradle -PversionName=0.8.0-local -PversionCode=8000 assembleDebug` (add `testDebugUnitTest` to run the tests; the first build took about 5 minutes).
- Emulator: `setsid nohup ~/Android/Sdk/emulator/emulator -avd snotes_api34 -no-snapshot > /tmp/emulator.log 2>&1 < /dev/null &`, wait until `adb shell getprop sys.boot_completed` prints 1, then `adb install -r ~/snotes/android/app/build/outputs/apk/debug/app-debug.apk`.
- The local APK is not signed with the release key, so it cannot update over an APK from GitHub or a phone install: uninstall first. Only the emulator vault is lost, which is fake data.
- The local `jniLibs` folder holds only x86_64 and must not be committed. It is now in `.gitignore` together with the Gradle build folders. The earlier commit `6a4aa92` was made with `git add -A` before the local build existed, so it did not include them; if `git status` ever shows `jniLibs` as tracked, run `git rm -r --cached android/app/src/main/jniLibs`.

## Verification

After 0.8.0 is published (D17): do the manual checks below on the emulator, then on the phone, and report what looks wrong. Fixes ship as 0.8.1.

- Push, then `gh run list --workflow android-apk.yml --limit 2` and `gh run watch <run id> --exit-status`: green, including the string-key check, `testDebugUnitTest` (all new tests) and the new permission check (no INTERNET, no CAMERA).
- `CI` run green too (no Rust change, so it must stay green).
- Emulator (Android Studio, x86_64, Android 11 or newer): `gh run download <run id> -n snotes-apk`, `adb install -r app-debug.apk`; the app starts and unlocks (this proves the x86_64 library works).
- By hand on the emulator and the phone:
  - Cheques: add one to pay and one to receive; totals and pending count are right; mark one paid, lock, unlock, it stays paid; the Jalali date shows in Persian; pin the tile and restart.
  - Reminders: a bank debt month and a cheque due in 3 days, due today and 3 days ago each show a banner after unlock; 4 days away or after 4 days late show none; a paid or cashed item shows none; tapping opens it.
  - Card: type 16 digits and the boxes jump on; paste a 16 digit number into the first box and it spreads; Persian digits become English; the bank is suggested; a bad Luhn or Sheba shows a red hint but saves; Copy then paste elsewhere gives 16 digits; Share shows owner name and number only; reopen the note after lock, all fields are back; an old `Card:`-only note still opens.
  - Scan: photograph a test card; after unlock the form has the number (and expiry); the fields you typed before are kept; cancelling the camera or an unreadable photo says to fill by hand; after the scan no photo is left in the gallery or in the app cache folder.
  - Persian: the plus makes a note in «یادداشت سریع» with the lightning tile.
  - Update over the older build without uninstalling: the vault, language and fingerprint still work.
- `git grep -n "CAMERA\|INTERNET" -- android/app/src/main/AndroidManifest.xml`: only the `tools:node="remove"` line for INTERNET.

## Risks

- [ ] ML Kit is closed source, is the first app library, and makes the APK noticeably bigger. The decision is D3; if the size is a problem, `ocrs` is the fallback and a new round.
- [x] (round 10: the CI permission check passed on `6a4aa92`, so the merged manifest has no INTERNET or CAMERA) A merged manifest of a library could add INTERNET: the `tools:node="remove"` line and the CI permission check cover it. If the check fails, read the merged manifest from the failing run.
- [x] (round 10: CI and the local build both succeeded) `android.useAndroidX=true` and the new dependency can fail the Gradle build in ways seen only in CI; fix from the run log.
- [ ] Some camera apps may not write to the Uri of `ScanPhotoProvider`, or may also keep their own copy in the gallery. Test on the emulator and on the real phone.
- [ ] Scan accuracy: the recognizer reads Latin digits only (not Persian digits), owner name and CVV2 are best guesses, embossed or glittery cards read badly. The user always checks the fields (D14, D8).
- [ ] If Android kills the app while the camera is open, `onCreate` sweeps the photo before the result arrives, so the scan says nothing was read and the fields are filled by hand. Accepted.
- [ ] A scan result lives in memory (a normal Java string, cannot be wiped) for at most 2 minutes. Accepted, like the passphrase.
- [ ] CVV2, Sheba and account number are stored in the encrypted vault in plain note lines. A separate "reveal with passphrase" step for CVV2 is planned in `secure-notes-plan.md` and not part of this task. The category export file leaves CVV2 out but not the other card lines, and is not encrypted.
- [ ] Copy puts the card number on the clipboard and nothing clears it; other apps may read it on older Android versions.
- [ ] If an ordinary category named `cheques` already exists on the phone, its notes will show as UNREADABLE in the Cheques list. Rename that category before installing the update.
- [ ] Reminders only appear while the app is open and unlocked. If the app is never opened, nothing warns the user (D1). The next step, if wanted, is a new decision about system notifications.
- [ ] The bank table of first 6 digits must be checked against a public list when it is written; a wrong row only gives a wrong suggestion.
- [ ] `NotesActivity.kt` is about 1,600 lines: patches need unique FIND text with 2-4 surrounding lines, `showEditor` changes should be split over several rounds (fields, save and draft, buttons, scan).
- [ ] The two `bank_names` arrays must have the same length: CI compares only the names of the resources, not the item counts.
- [ ] `release.yml` was not reviewed here: `android-apk.yml` holds the permission check and always runs before a tag.
- [ ] The new date selector code duplicates the one in `DebtsScreen.kt`. Merging them is a later cleanup, not part of this task.
- [ ] The answers to the question about notifications contained a stray "4" after the scan answer; there was no question 4. Tell me if it meant something (non-blocking).
- [ ] A native reader should review the new Persian strings together with the earlier translations.
