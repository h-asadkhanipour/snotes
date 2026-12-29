# Secure Notes for Android

A thin Kotlin app around the Rust core. The app holds no rules and no secrets of its own: it shows what the Rust library returns and passes the user's input back.

    Kotlin UI (plain Android views; ML Kit is the only library, for the card scan)
            |  JNI
    notes-android   (Rust, cdylib, only translates calls)
            |
    notes-core      (Rust: encryption, file format, merge)
            |
    vault-<device>.log files in a folder  <--- Syncthing copies the folder

Kotlin files in `app/src/main/kotlin/app/snotes/`:

- `NativeVault.kt`: the bridge to Rust.
- `NotesActivity.kt`: the screens (unlock, home tiles, category, editor, conflict, about).
- `Ui.kt`, `Tiles.kt`, `Theme.kt`: styled views and colors (light and dark).
- `Biometric.kt`: fingerprint unlock.
- `Money.kt`: amounts and totals for money categories.
- `Export.kt`: export of notes and categories as text and PDF.
- `Lang.kt`: the app language (saved choice, first-run decision, locale wrapper, Persian digits, Unicode isolates).
- `CardFields.kt`, `CardBoxes.kt`, `BankBins.kt`: card lines, the four number boxes, Luhn and Sheba checks, the bank guess.
- `CardScan.kt`, `CardOcr.kt`: reading card text from a photo (parser, camera, ML Kit, photo deletion).
- `ScanImage.kt`: pixel code for the scan passes (grayscale, contrast, invert, adaptive black and white, text box), on plain `IntArray`s.
- `Cheque.kt`, `ChequesScreen.kt`, `DatePickerRow.kt`: the Cheques section.
- `Reminders.kt`: which bank months and cheques are due within 3 days.
- `TodoList.kt`: todo category names, `TodoItem`, reading and writing the checklist lines of a todo note.

The Rust bridge is in `../notes-android`.

## Status

Early and only partly tested on a real phone. Use fake data only (see the plan, Stage 10).

## Languages

English and Persian (fa) are supported. On a fresh install the first screen asks for the language, before any vault exists. Later it can be changed from the unlock screen or under the gear button (changing it locks the app, so unlock again). The choice is saved in the plain app preferences, outside the vault, and never touches the vault. Installs that already have a vault keep English until the user changes it.

Mechanism: no library. `Lang.wrap` (called from `attachBaseContext`) gives the activity a context with the saved locale and layout direction, and the activity is recreated after a change.

Adding a language:

1. Create `app/src/main/res/values-xx/strings.xml` with every key of `values/strings.xml`. The CI step "Check that both languages have the same string keys" compares the keys of `values` and `values-fa`; extend it for the new folder.
2. Add the tag to `Lang.SUPPORTED` and give it a name in `Lang.nativeName` (written in its own language). If it is right to left, add it to `Lang.isRtl`. If it has its own digits, extend `Lang.localizeDigits`.
3. Add the unit tests for its digits to `app/src/test`, and have a native reader review the translation.

Translation rules:

- Every user-visible string is a resource. Nothing is hardcoded in Kotlin.
- Strings built from parts are format strings with numbered placeholders (`%1$s`), so the word order can change. Counts are plurals, not concatenation.
- Values that must not reorder inside a sentence (ids, folder paths, numbers, user text) are wrapped with `Lang.isolate`.
- Data stored in the vault is never translated: the `Amount: ` first line, the `Drafts` category, the `Draft category: ` header and the `Untitled draft` title. Only the shown name is translated, through `displayCategory`.
- Use the zero-width non-joiner (`&#8204;`) where Persian spelling needs it.

Right-to-left rules:

- Use start and end, never left and right (`marginStart`, `Gravity.START`).
- `Ui.label` and `Ui.badge` follow the app language by default. Text the user typed (titles, categories, note bodies) passes `userText = true` and follows its first strong character.
- Passphrase, folder, device name and amount fields pass `ltr = true` in `Ui.field`.
- The back arrow comes from `backGlyph()`, which flips in right-to-left languages.
- Amounts are shown with `formatAmount(value, tag)`. Stored amounts stay ASCII, and `parseAmount` reads Persian digits.
- The unit tests run with `gradle testDebugUnitTest` in `android/` and in CI.

## Build with GitHub Actions

You do not build locally. In Termux, in the project folder:

    cargo test --workspace
    git add -A
    git commit -m "android app"
    git push

The workflow `.github/workflows/android-apk.yml` runs on every push that touches `android/`, `notes-core/`, `notes-android/` or the Cargo files, and by hand with `gh workflow run android-apk.yml`.

Download and install the debug APK:

    gh run list --workflow android-apk.yml --limit 2
    gh run download -n snotes-apk
    mv app-debug.apk ~/storage/downloads/snotes.apk

Then open `snotes.apk` from your file manager and choose Update. Never uninstall the app to update it: uninstalling deletes the vault stored inside the app.

Updates keep the vault when three things hold:

- Same signing key: development builds and releases are signed with the release key (the ANDROID_KEYSTORE_* secrets). The workflow fails when the key is missing instead of building with a random debug key.
- The version code never goes down. It is computed from the version in `Cargo.toml` (major * 1000000 + minor * 1000 + patch), so raise that version for every release.
- The vault format stays readable: every new version must open vaults written by all older versions, and a format change needs a migration that does not destroy the old data.

A build made with a random debug key (before this rule) cannot be updated; do not install it.

## Sharing a receipt into the app

When you pay in an online payment app or gateway and tap its Share button, "Secure Notes" now appears in the list of apps.

- Text (for example a receipt shared as text): the app asks you to unlock, then opens a new note in the receipts category with the shared text filled in. Add the title, the amount and who it was for, then save. If you leave without saving, the text is kept as a draft.
- Pictures, screenshots and PDF files: the app appears in the list too, but it cannot store them yet, because the vault has no attachments. It says so and offers a blank receipt note, so you can type the details. If the gateway lets you share the receipt as text, choose that.
- The shared text is held only in memory until you unlock. If you do not unlock within two minutes, it is dropped.
- Nothing is sent anywhere: the app has no internet permission.

## Using the app

- Home screen: one tile per category (cards, expenses, receipts, rent, todo, or any name you choose), with the number of notes. Tap a tile to see its notes. The search box on the home screen searches all notes. The Bank Debts, People debts, Cheques, Cards and Todo tiles are in the same grid and are always shown. Long press a tile to pin or unpin it; pinned tiles come first.
- The round + button on the home screen starts a fast note in the category "Fast notes" (in Persian «یادداشت سریع»; the name follows the app language when the button is pressed, and old notes keep their own tile), and you can choose its category before saving. Inside a category it starts with that category filled in. Saved notes keep their category when edited.
- First start: enter a passphrase twice and tap "Create vault". Folder and device name are under "Vault folder & device".
- The default folder is private to the app, so nothing else can read it, and Syncthing cannot see it either.
- To sync with Syncthing, use a folder that Syncthing shares, for example `/storage/emulated/0/SecureNotes`. Android then asks for "All files access" for this app; allow it and tap the button again.
- Every device needs its own device name (for example `phone` and `desktop`). Two devices with the same name would write the same file.
- The app locks itself when it leaves the screen. To see notes that Syncthing delivered meanwhile, lock and unlock; unlocking reads all device files again.
- If a note was edited on two devices, it is marked `[CONFLICT]`. Open it and choose the version to keep.
- Screenshots and the recent-apps preview are blocked.
- The gear button opens Settings (fingerprint on or off, language) and the About page, which says the app is open source and free to use and shows the author's GitHub profile (`h-asadkhanipour`).

## New categories

Tap "New category" on the home screen, type a name, and write the first note. A category appears on the home screen when you save its first note, and its tile stays when its last note is deleted; open the empty category to remove it. Pins and the list of such categories are kept in one reserved encrypted note in the category `app settings`, which is hidden from the screens, so category names stay inside the encrypted vault and the vault format does not change. You can also type any new name into the Category field when creating a note. Names are case-sensitive in the vault, but "New category" reuses an existing category whose name differs only in case. "Drafts" and "app settings" are reserved.

## Receipts for payments made for other people

"receipts" (and the Persian "رسید", "رسیدها") is a money category. Write a note for each receipt: the title says what it was (for example "pharmacy, for Sara"), the Amount field holds what you paid, and the note says who it was for and the date. The category screen adds the amounts up, so you can see what others owe you.

Photos of receipts cannot be stored yet. The vault format has no attachments, which is planned for version 3 of the plan.

## Totals for money categories

In money categories (expenses, household expenses, receipts, rent, landlord payments, and their Persian names) a note has an Amount field. The amount is stored as the first line of the note body (`Amount: 125000`), so the vault format does not change. The category screen shows the total of all notes, or of the notes that match the search. Notes without an amount, and notes in conflict, are not counted. Persian digits and thousands separators are understood. While you type, the amount fields group the digits in threes (`,` for English digits, `٬` for Persian digits); the vault keeps the plain ASCII number.

## Card numbers

In the category `cards` the note editor shows the card number as four boxes of four digits. Persian and Arabic-Indic digits are converted, so the number is always saved with English digits, as the first line of the note body (`Card: 1234 5678 9012 3456`). A full box moves the focus to the next one, and a pasted number is spread over the boxes. Files: CardNumber.kt, CardNumberTest.kt, CardBoxes.kt.

## Card details and scan

A card note keeps these lines at the top of the body, in this order, followed by the free note text: `Card:`, `Owner:`, `Expiry:` (MM/YY), `CVV2:`, `Sheba:`, `Account:`, `Bank:`. The lines stay English in the vault; only the labels on screen are translated. Old notes with only a `Card:` line still open.

- A wrong card number (Luhn) or a wrong Sheba (length or checksum) shows a red hint but never blocks saving.
- When the number reaches 6 digits and the bank field is empty, the bank is suggested from a table of first digits (`BankBins.kt`). The table was written from memory: compare it with a public BIN list when a wrong bank shows up. Typed text is never overwritten.
- "Copy card number" puts the 16 digits on the clipboard (marked sensitive on Android 13 and newer). "Share card" sends the owner name and the number in 4 groups as text. CVV2, Sheba and account number are never shared. Nothing clears the clipboard.
- The category export leaves the CVV2 line out, because the export file is not encrypted.
- "Scan card with camera" (new card notes only): the system camera app takes the photo into one private cache file, the text is read on the phone by the bundled ML Kit recognizer, and the photo is deleted at once, even when reading fails. No image is ever stored in the vault. Only empty fields are filled, and you check every field. The photo is read up to five times, on a bitmap of up to 3000 px (as taken, cropped to the text, contrast stretched, inverted, adaptive black and white). It stops early when one pass gives a Luhn-valid number, a valid expiry and an owner; otherwise `pickBest` keeps per field the valid values that agree most. Persian and Arabic-Indic digits are converted by `latinDigits`, if the bundled Latin recognizer returns them at all. Owner name and CVV2 are best guesses; account number and bank are never on the card. The camera hides the app, so the app locks as usual: the read text waits in memory for at most two minutes and fills the form after the next unlock.
- The app declares no CAMERA permission (the system camera app does the photo) and no INTERNET permission. ML Kit is the only library and it is closed source. CI fails if the APK asks for INTERNET or CAMERA.
- Files: CardFields.kt, CardScan.kt, CardOcr.kt, ScanImage.kt, BankBins.kt, with their tests.

## Export as PDF or text

- Open a note and tap "Export this note" to export it. It exports what is on the screen, including edits you have not saved yet.
- Open a category and tap "Export this category" to export all of its notes in one file. For money categories the file starts with the total.
- Choose PDF or Text. The file is written to `Downloads/SecureNotes`, where any file manager can open it. No storage permission is needed.
- The PDF is A4. Persian and English paragraphs each run in their own direction. It uses the phone's own fonts, so Persian text needs a phone font that supports it, which Android phones normally have.
- Exported files are not encrypted. Anyone who can open your Downloads folder can read them, and so can apps that have access to it. The app asks you to confirm every time. Delete exported files when you no longer need them, and do not export real card numbers until the security review in the plan is finished.
- A note in conflict is exported with all of its versions, each marked.

## Drafts

If you leave a new note without saving it (a phone call, another app, the screen turning off), the app keeps what you wrote as a draft:

- The draft is saved a few seconds after your last keystroke, and again when the app leaves the screen, before it locks. It is stored in the vault, so it is encrypted like every other note.
- After the next unlock, the home screen shows a "Drafts" tile and a banner. Open a draft to continue it. Saving it creates the real note and removes the draft.
- Pressing Back on an unsaved new note asks: keep as draft, discard, or keep editing. "Delete draft" removes a draft for good.
- "Drafts" is a reserved category name.
- Only new notes get drafts. Unsaved changes to an existing note are not kept.
- Each autosave adds a small record to your device's vault file, and old versions of a draft stay in the file (encrypted). There is no compaction yet.
- A draft is not saved while the vault is locked, so nothing typed after the app locks is kept.

## Fingerprint unlock

After you unlock with the passphrase, the app offers to turn on fingerprint unlock. It can also be turned on or off later under the gear button.

How it works: the passphrase is encrypted with an AES key that lives in the Android Keystore and can be used only right after a fingerprint check (a new check for every use). The app stores only the encrypted passphrase. Adding a new fingerprint to the phone destroys the key, so fingerprint unlock turns itself off and the passphrase is needed again.

What this means:

- The passphrase always keeps working, and it is the only way to unlock on a new phone or after the fingerprint key is lost.
- Anyone who can make your finger touch the sensor can open the vault. Without fingerprint unlock, they would also need the passphrase.
- A device with a compromised operating system can attack the Keystore. Leave fingerprint unlock off if your threat model includes that.
- Fingerprint unlock is tied to one vault folder. If you switch folders, set it up again.

## Limits of this version

- No clipboard clearing or separate CVV2 prompt yet (planned in Stage 8 of the plan).
- No import in the app, and the app searches titles and categories only, not note text (todo items are the exception).
- No attachments or photos.
- The passphrase passes through a Java string, which cannot be wiped from memory. The Rust copy is wiped. This is a known weakness of a Kotlin front end.
- Releases are built for arm64 and 32-bit ARM phones only. The development APK (`android-apk.yml`) also contains x86_64, so it runs on a PC emulator. Android 11 or newer is required (minSdk 30).
- Reminders appear only while the app is open and unlocked. There are no system notifications.

## Todo lists

The categories listed in `isTodoCategory` (`todo`, `to-do`, `todos`, `tasks`, `کار`, `کارها`, `لیست کارها`) are checklists. A todo note has no title field: the editor shows one row per item (checkbox, text, remove button) and an "Add item" button. The vault format does not change. The note is stored with the fixed title `Todo list` (`TODO_TITLE`) and one body line per item, `[ ] text` or `[x] text`. An older app version shows such a note with that title and those lines.

- An old todo note with a title is read by `parseTodo`: the title becomes the first unchecked item and every non-blank body line another. The note is rewritten only when an item is ticked or the note is saved.
- The Todo tile is always shown, like the Cards tile, and can be pinned. An empty tile opens an empty category.
- On the category screen a note that is not in conflict shows its open (not ticked) items with checkboxes. Tapping an item row saves the change with `NativeVault.edit` in the background and redraws the list; the item leaves the open list only after a successful save. Each tick adds a record to the device's vault file, and there is no compaction yet.
- The ✓ button (`ic_done`) in the header of a todo category opens the Done screen (`showTodoDone`, `fillDone`): the ticked items of all notes of the category. Tapping one unticks it with the same save and it returns to the open list. A note whose items are all ticked shows "All done". The stored `[x]` lines do not change.
- Home and category search match the text of the items.
- Exports write `☐ text` and `☑ text` lines under the title `Todo list` (translated on screen).
- A todo draft is kept as the `Untitled draft` title with the item lines after the draft header.
- Files: TodoList.kt, TodoListTest.kt.

## Cheques

The Cheques tile opens a list of cheques you must pay and cheques others must pay you. The top card shows the total to pay, the total to receive and the number of pending cheques. Rows show the person, amount, direction, due date and an OVERDUE or DONE mark. Open a cheque to mark it paid (or cashed, for a cheque you receive), change it or delete it. The form has the direction, person, amount, Jalali or Gregorian due date, and optional cheque number, bank and note. A cheque form keeps no draft.

Cheques are encrypted notes in the reserved category `cheques`: the title is the person and the body holds `Amount:`, `Way:` (`owe` = I pay, `owed` = I receive), `Calendar:`, `Due:`, `Done:` and the optional `Number:`, `Bank:`, `Note:`. The vault format does not change. An ordinary category named `cheques` that already exists would show as UNREADABLE here: rename it before updating. Files: Cheque.kt, ChequesScreen.kt, DatePickerRow.kt.

## Reminders

After unlock the home screen lists every unpaid bank debt month and every pending cheque whose due date is from 3 days before to 3 days after today, sorted by due date. Late items use the red banner. Tap a banner to open the debt or cheque. Paid or cashed items and conflicted or unreadable notes are skipped. After 3 days late the reminder stops, but the OVERDUE marks on the lists stay. The list is computed from the vault each time; nothing is stored outside it. File: Reminders.kt.

## Run on the Android Studio emulator

1. Push, wait for a green `Android APK` run, then `gh run download <run id> -n snotes-apk`.
2. Start an x86_64 emulator image with Android 11 or newer.
3. `adb install -r app-debug.apk`.

The emulator has its own vault, separate from the phone: use fake data only. The camera scan works with the emulator's virtual camera.

## Bank Debts

The Bank Debts tile on the home screen opens a list of your bank debts with the monthly payment, due dates, the amount due this month, the total left and the number of remaining debts. Open a debt to mark months paid. Persian uses the Jalali calendar. Debts are encrypted notes in the reserved category bank debts. Files: JalaliDate.kt, BankDebt.kt, DebtsScreen.kt.

## People debts

The People debts tile on the home screen keeps an account for each person: money you owe them and money they owe you. A receipt can be recorded in a person account with the switch in the receipt editor. Accounts are encrypted notes in the reserved category people debts. A new bank debt is also kept as a draft while you fill the form. Files: PersonDebt.kt, PeopleScreen.kt.

## Invoices

The Invoices tile creates and opens Persian sales invoices. The invoice form requires a buyer name and at least one line item; serial numbers are sequential and the Jalali or Gregorian date is editable. Seller details are snapshotted on each saved invoice, so later seller-profile changes do not alter old invoices. Optional buyer and seller details, line discounts, tax or levy rates, payment type and notes are in a collapsed section.

Invoices are encrypted notes in the reserved `invoices` category. No vault format change or extra dependency is used. The list supports buyer/serial search and date filters. In Persian the tile and the list are called «صدور فاکتور». A card at the top of the list holds the shop or company name and the manager name (seller profile); a name is required before the first invoice, and a new invoice copies both. Saved invoices keep the name they were saved with.

Details show the same A4 page as the PDF, drawn by `InvoiceSheet.kt` on a Canvas in black and white, right to left: title, shop name, a band with buyer, serial and date, a table with 5 columns (row, description, quantity, unit price, total) and 14 rows per page (more items go to more pages), then discount and tax lines only when they are not zero, the total in figures, the total in words (Persian only, `NumberWords.kt`), payment type, notes and both signatures. The footer has address, phone and manager. Product code, unit and buyer address stay in the form but are not printed. The item fields of the form start empty: an empty quantity counts as 1, and an empty price, discount or tax as 0.

Unit storage rule: Settings has a toman or rial choice for the whole app (`Currency.kt`, default toman). Invoices are stored in rial; expense, debt, people and cheque amounts are stored in toman. Conversion happens only on screen, in inputs and in exports, so switching the unit never changes saved data. The manager is stored as its own `Manager:` line, so an older app version reads the invoice but drops the manager if it edits it.

Files: Invoice.kt, InvoicesScreen.kt, InvoiceSheet.kt, NumberWords.kt, Currency.kt, and `exportInvoicePdf` in Export.kt.
