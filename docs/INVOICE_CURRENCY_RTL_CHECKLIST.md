# Invoice issuing (صدور فاکتور), toman/rial, Persian placeholders

Goal: a Persian invoice like the reference picture, one money unit chosen by the user, and right-aligned Persian placeholders, all checked in the emulator before release.

## The task in my words
- "change it and rename it in persion to be صدور فاکتور"
- "i want to view it in emulator so i can inspect it before release"
- "i want this invoices be in this picture format"
- "i want user give their company or their shop name in top of category so their invoices have this name"
- "i want users select that their app should be in toman or rial"
- "place holders be RTL in persian not some of them view in right and some of them viewed in left"

The reference picture (top to bottom): title "فاکتور فروش", shop name, a band with buyer and date, a table with columns ردیف، شرح کالا یا خدمات، تعداد، قیمت واحد، قیمت کل and 14 numbered rows, جمع کل به حروف and به عدد, امضاء خریدار and امضاء فروشنده, a footer with آدرس، تلفن، مدیریت.

## Scope
In: the Persian name, the invoice layout (PDF and on-screen preview), shop name card, manager name, total in words, toman/rial in the whole app, placeholder alignment, tests, docs.

Out of scope:
- A release before the tasks below are finished and checked (the release itself is G1).
- The vault format and `notes-core`.
- The raw text on the conflict screen (it shows stored numbers).
- Amounts typed inside free note text.
- The vacuum cleaner photo and the colors of the picture.
- Export of ordinary (non-invoice) PDFs, apart from converting amounts.

## Decisions taken
- [x] D1: where the layout appears - chosen: PDF and the same page as a preview on the invoice screen.
- [x] D2: columns - chosen: the 5 columns of the picture; code, unit, discount and tax stay in the form; discount and tax are shown under the table only when not zero; code and unit are not printed.
- [x] D3: design - chosen: black and white version of the same layout.
- [x] D4: shop name - chosen: a card at the top of صدور فاکتور, tap to edit, uses the seller profile, name required before the first invoice.
- [x] D5: manager name (مدیریت) - chosen: add the field.
- [x] D6: total in words - chosen: written automatically in Persian.
- [x] D7: where toman/rial applies - chosen: the whole app.
- [x] D8: switching unit - chosen: amounts are converted (1 toman = 10 rial).
- [x] D9: amounts saved so far without a unit - chosen: toman. Saved invoices are in rial.
- [x] D10: how values are stored - default (change if you disagree): no migration. Expense, debt, people and cheque amounts stay stored in toman, invoices stay stored in rial, and conversion happens only on screen, input and export.
- [x] D11: where the unit setting lives - default (change if you disagree): Settings (gear), saved per device in the "snotes" preferences, starting value toman.
- [x] D12: Persian wording - default (change if you disagree): the tile and list title are صدور فاکتور; other texts say فاکتور instead of صورتحساب. English stays "Invoices". The stored category stays `invoices`.
- [x] D13: parts of the picture without data - default (change if you disagree): no "توسط" blank and no digit sub-columns in the total column. Buyer address and codes stay in the form but are not printed. Payment type and notes are printed under the totals.
- [x] D14: English app language - default (change if you disagree): the total in words line is left out.
- [x] D15: placeholders - default (change if you disagree): in Persian every field is right-aligned, also after typing; numbers still read left to right. The card number boxes stay centered.
- [x] D16: docs folder - default: `docs/`, because it has no subfolders.
- [x] D17: building and releasing - chosen: with GitHub Actions (`release.yml`, signed with the key in the GitHub secrets), as in `RELEASING.md`. The laptop is used only for emulator builds. The earlier choice to release from the laptop was dropped because the laptop key file password is not known.
- [x] D18: release signing key - default (change if you disagree): the existing `~/snotes-release.jks`, so installed phones can update.
- [x] D19: passphrase fields - chosen: an eye icon shows what was typed.
- [x] D20: invoice item fields - chosen: no prefilled values. New lines start empty and show only the hint. When left empty at save, quantity counts as 1, unit price as 0, discount and tax as 0, in the totals, the preview and the PDF. A line without a description is still ignored.

## Open decisions
None

## Tasks

All Kotlin paths are under `android/app/src/main/kotlin/app/snotes/`. Every new or changed string goes into both `res/values/strings.xml` and `res/values-fa/strings.xml`.

### A. Placeholders
- [x] A1: `Ui.kt` `field()`: when `Lang.isRtl(Lang.current(context))`, set `textAlignment = TEXT_ALIGNMENT_VIEW_START`; set `textDirection` to RTL while the field is empty and back to LTR or FIRST_STRONG (by `ltr`) once it has text. Put this in a function `alignForLanguage(EditText, ltr)`. Why: empty fields resolve to different sides now. Check: passphrase fields, `CardBoxes.kt` (stays centered), the cheque name hint in `ChequesScreen.kt`.
- [x] A2: `InvoicesScreen.kt` `showForm()`: call the same function on the `buyerName` AutoCompleteTextView, which does not use `ui.field`.

- [x] A3: `Ui.kt` `field()`: eye icon on every passphrase field (D19), with `res/drawable/ic_eye.xml` and `ic_eye_off.xml`. Check in the emulator: unlock, create vault, fingerprint confirm dialog, both languages.

### B. Toman/rial core
- [x] B1: new `Currency.kt`: enum TOMAN/RIAL, `saved`/`save` in "snotes" preferences (default TOMAN), pure functions `fromToman`, `toToman`, `fromRial`, `toRial` on BigDecimal, and a text helper that converts a stored amount string and leaves non-numbers unchanged. Results use `stripTrailingZeros().toPlainString()`.
- [x] B2: strings `cur_toman`, `cur_rial`, `currency` (setting title); remove `inv_rial` and `inv_rial_fa`; change `inv_unit_price` to take the unit as `%1$s`. Callers: `InvoicesScreen.kt` `money()` and the unit price hint (do together with C1).
- [x] B4: new test `android/app/src/test/kotlin/app/snotes/CurrencyTest.kt`: both directions, fraction (5 rial = 0.5 toman), round trip, non-number unchanged.

### C. Convert at every screen (needs B1)
- [x] C1: `InvoicesScreen.kt`: `money()` uses `fromRial` and the unit name; unit price field shows `fromRial` and `readItem()` returns `toRial`; convert the table values in `showDetail()`. Check: `Invoice.kt` math stays in rial.
- [x] C2: `NotesActivity.kt` `showEditor()`: amount field shows `fromToman`; `save()`, `flushDraft()` and `recordPersonEntry` receive `toToman`; `changed()` compares against the converted start value; the amount label shows the unit. Check: `openDraft()` passes stored text through unchanged.
- [x] C3: `NotesActivity.kt` `loadAmounts()`, `totalCard()`, `noteCard()`, `reminderText()`: converted values with the unit name. `Reminders.kt` is unchanged.
- [x] C4: `NotesActivity.kt` `loadCategoryItems()` and `Export.kt` `buildNoteLines()`/`buildCategoryLines()`: exported amounts and totals are in the chosen unit and name it. The single-note export already takes the on-screen value.
- [x] C5: `DebtsScreen.kt`: `money()` converts and names the unit; the monthly field shows `fromToman`; `save()` and the draft `Monthly:` line store `toToman`; `openDraft()`/`showForm(draft)` convert back. Check: `BankDebt.kt` unchanged.
- [x] C6: `PeopleScreen.kt`: `money()`, `askEntry()` and `showForm()` convert. Check: `PersonDebt.kt` unchanged.
- [x] C7: `ChequesScreen.kt`: `money()`, the amount field and `save()` convert. Check: `Cheque.kt` unchanged.
- [x] B3 (only after C1-C7): `NotesActivity.kt` `showSettings()`: add a "currency" item with a two-choice dialog, then `showBrowse()`.

### D. Name, shop card, manager
- [x] D-1: `res/values-fa/strings.xml`: `inv_title` = صدور فاکتور; other `inv_*` texts use فاکتور; `inv_form_title` = فاکتور فروش.
- [x] D-2: `InvoicesScreen.kt` `renderList()`: card above the search field with the shop name (or a "set your shop name" text), tap opens `showSellerProfile { showList() }`. "+" and Duplicate open the profile first when `a.homeSettings.sellerName` is blank (check the stored name, not `invoiceSeller()`). Do together with D-5.
- [x] D-3: `Invoice.kt`: add `manager: String = ""`, written as its own `Manager:` line and read from the values map. Why: `InvoiceParty` needs exactly 8 fields, so a 9th would make new invoices unreadable in older versions. Add a round-trip and a missing-line case to `InvoiceTest.kt`.
- [x] D-4: `InvoicesScreen.kt` `showSellerProfile()` and `showForm()`: manager field; a new invoice copies it from the profile, an edited or duplicated one keeps its own.
- [x] D-5: `HomeSettings.kt`: (1) add `sellerManager` with key `seller manager` to the data class, `toBody()` and `parse()`; (2) in `invoiceSeller()` remove the built-in fallback name "شرکت دستپخت مادر بزرگ" and return `sellerName` as it is, because it would print someone else's company name and hide that no name was entered. Saved invoices keep the name they were saved with. Add tests to `HomeSettingsTest.kt`: manager round trip, old body without it, blank name stays blank.

### E. Invoice layout
- [x] E1: new `NumberWords.kt`: Persian words for whole numbers up to trillions; in toman a fraction is written as "و ... ریال". New test `NumberWordsTest.kt` (0, 15, 100, 1001, 2500000, one billion, fraction).
- [x] E2: new `InvoiceSheet.kt`: one function that draws an A4 (595x842) black and white page on a Canvas, used by PDF and preview. Right to left: title and shop name; buyer, serial, date; 5 columns with the unit in the قیمت کل header; 14 numbered rows per page, more items go to more pages; long descriptions wrap. Last page: discount and tax only when not zero, total in words and in figures, payment type, notes, both signatures. Footer: address, phone, manager.
- [x] E3: `Export.kt` `exportInvoicePdf()`: replace the drawing code with calls to `InvoiceSheet.kt`, one PDF page per invoice page.
- [x] E4: `InvoicesScreen.kt` `showDetail()`: replace the card and 11-column table with a view that shows the pages of `InvoiceSheet.kt` scaled to screen width. Keep the PDF, duplicate, edit and delete buttons.
- [x] E5: remove strings that nothing uses after E2-E4 (the unused `inv_col_*` and totals labels) from both files.

- [x] E6: D20 in `InvoicesScreen.kt` (`addItem`, `readItem`, first empty line). The Persian `inv_tax` hint is shortened to «مالیات (درصد)» because «مالیات و عوارض (درصد)» was cut off in the narrow field. Check in the emulator: a new line shows no 1 or 0, an empty quantity prints 1, editing an old invoice shows its values, and discount and tax show empty when they are 0.

### F. Docs
- [x] F1: `android/README.md`, section "Invoices": 5-column layout, manager, unit storage rule (D10), new files.
- [x] F2: `docs/USAGE.md` and `docs/USAGE.fa.md`: add sections for invoices and for toman/rial.

### G. Release (last)
- [x] G1: release 0.8.3 with GitHub (D17). Published by the owner on 2026-12-25 (`v0.8.3`, green `CI`, `Android APK` and `Release`). `v0.8.2` was already released on 2026-12-24, before the invoice work, so this release is 0.8.3: `Cargo.toml` and `Cargo.lock` say 0.8.3; commit and push; wait for green `CI` and `Android APK` (it checks that the APK has no INTERNET or CAMERA); tag `v0.8.3` and push the tag; wait for a green `release.yml` (it verifies the signature); the owner installs the APK from the release page over the old one. Needs the four `ANDROID_*` GitHub secrets (check with `gh secret list`). Done when the release is published.

## Verification
Per round, on the laptop: run the unit tests, build and install on the emulator with the commands in `docs/CHEQUES_CARDS_REMINDERS_CHECKLIST.md`, section "Local build and emulator". Both `strings.xml` files must have the same keys.

Manual checks, with fake data:
- Persian: the tile says صدور فاکتور; every placeholder is on the right, including unlock, search, dialogs, buyer name and phone.
- Without a shop name, "+" asks for it; the name and manager appear on the invoice.
- An invoice with 1 item and one with 15 items (2 pages); preview and exported PDF match.
- Discount and tax rows are hidden at 0 and shown otherwise.
- An expense saved as 1000 toman shows 10,000 in rial and 1,000 again in toman; same for a debt, a person entry, a cheque and an invoice.
- Editing and saving in rial without changes keeps the value.
- English still works, without the words line.

## Risks and open questions
- [x] R1: `class HomeSettings` has been read; it is in `android/app/src/main/kotlin/app/snotes/HomeSettings.kt`.
- [x] R2: a password field may ignore the text direction; check A1 on the unlock screen. Checked in the emulator by the owner, no problem found.
- [x] R4: the invoice search redraws the whole list on every letter, so the search box may lose focus while typing. Checked in the emulator by the owner, no problem found.
- [ ] R3: older app versions read new invoices but do not show the manager, and drop it if they edit one.
- [x] R5: checked by the owner in the emulator, no problem found. Check E2-E4 in the emulator, preview and exported PDF side by side: Persian shaping and right alignment, 1 item and 15 items (2 pages), discount and tax rows hidden at 0, words line only in Persian, footer with address, phone and manager. Built as: the sheet is always right to left (also in English); descriptions wrap to 2 lines and then end with "…"; empty rows are numbered on every page (14 per page); signatures, totals and words only on the last page; the footer and the page number "n / m" (only with 2 or more pages) on every page.
