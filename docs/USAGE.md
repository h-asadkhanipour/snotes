# Secure Notes: usage guide

[فارسی](USAGE.fa.md)

Secure Notes keeps your notes, cards, receipts and to-dos in an encrypted vault on your phone. Use fake data only for now: the security review is not finished.

## Installing and updating

- Install the signed APK from the GitHub releases page and open it from your file manager.
- To update, install the new APK over the old one and choose Update. Never uninstall the app to update it: uninstalling deletes the vault stored inside the app.
- Your vault, language and fingerprint setting stay after an update. A new version always opens vaults written by older versions.

## First start

1. Choose your language: English or فارسی. You can change it later.
2. Enter a passphrase twice and create the vault. There is no way to recover a forgotten passphrase, so choose one you will remember.
3. The folder and the device name are under "Vault folder & device". The default folder is private to the app.

## Language

- Change the language from the unlock screen, or from Settings (the gear button).
- Changing the language locks the app, so unlock again afterwards.
- The language never changes your notes. Persian shows Persian digits and a right-to-left layout.

## Home screen

- One tile per category (cards, expenses, receipts, rent, todo, or any name you choose), with the number of notes. A category you have used keeps its tile even when it has no notes.
- The Bank Debts, People debts, Cheques, Cards, Todo, Rent and Fast notes tiles are in the same grid and are always shown.
- After unlock, a "Due soon" list at the top shows bank payments and cheques due from 3 days before to 3 days after their due date (see Cheques and reminders).
- Long press a tile to pin it or unpin it. Pinned tiles come first, in the order you pinned them.
- The gear button opens Settings and the About page, which shows the author's GitHub profile.
- Tap a tile to see its notes. The search box searches titles and categories of all notes, and the items of todo lists.
- The round + button on the home screen starts a fast note in the category "Fast notes" (in Persian: «یادداشت‌های سریع»). Older notes stored under «یادداشت سریع» belong to the same tile and are shown with the new Persian name. You can change the category before you save. Inside a category the + button starts with that category filled in.
- The Rent tile is always shown. Stored Rent category names do not change; the tile is shown as "Rent" or «اجاره» in the app language and can be pinned.

## Notes and categories

- A category exists only through its notes. Tap "New category", type a name and write the first note.
- Names are case-sensitive, but "New category" reuses an existing category whose name differs only in case.
- "Drafts" and "app settings" are reserved.
- Deleting the last note of a category keeps its tile on the home screen. Pins and the list of such categories are kept in one hidden encrypted note.

## Todo lists

- The categories "todo", "to-do", "todos", "tasks" and their Persian names (کار, کارها, لیست کارها) hold checklists. The Todo tile is always shown, like the Cards tile, and you can pin it.
- A todo note has no title. It is one list of items, each with its own checkbox. In the editor, write an item in each row, tap "Add item" for another row, and tap ✕ to remove a row. You need at least one item to save.
- On the category screen each note shows its open items with checkboxes. Tap an item row to tick it; after the change is saved, the item leaves the list and goes to the Done screen. Tap anywhere else on the card to open the editor. A note whose items are all ticked shows "All done".
- The ✓ button in the header of the todo category opens the Done screen: the ticked items of all notes in that category. Tap an item there to bring it back to the open list.
- An old todo note that has a title keeps working: the title becomes the first item and each line of the text another item. The note is rewritten only when you tick an item or save it.
- Search finds the text of todo items, on the home screen and inside the category.
- "Export this note" and "Export this category" write unticked items as ☐ and ticked items as ☑.
- A note in conflict shows the conflict mark instead of its items. Open it to choose the version to keep.
- Each tick adds a small record to the vault file of your device.

## Money categories and totals

In money categories (expenses, receipts, rent and their Persian names) a note has an Amount field. The category screen shows the total of all notes, or of the notes that match the search. Notes without an amount, and notes in conflict, are not counted. Persian digits are understood. While you type an amount, the digits are grouped in threes (for example 1,250,000, or with the Persian separator when you type Persian digits). The vault keeps the plain number.

A card number is always saved with English digits, even if you type Persian digits (see "Card details, scan, copy and share").

For receipts of payments made for other people: write one note per receipt, put what you paid in Amount, and write who it was for in the note.

## Cheques and reminders

- The Cheques tile lists cheques you must pay and cheques others must pay you, with the total to pay, the total to receive and the number of pending cheques. Tap + to add one: direction, person, amount, due date (Jalali or Gregorian), and optionally the cheque number, bank and a note.
- Open a cheque to mark it paid (or cashed, for a cheque you receive), edit it or delete it. Late pending cheques are marked OVERDUE.
- "cheques" is a reserved category name. If you already have an ordinary category with that name, rename it before updating.
- Reminders are shown only inside the app, after you unlock: every unpaid bank debt month and every pending cheque due from 3 days before to 3 days after today is listed on the home screen. Tap one to open it. Paid or cashed items are not listed, and after 3 days late the reminder stops. The phone shows nothing while the app is closed.

## Card details, scan, copy and share

- In the category "cards" (in Persian: «کارت‌ها») a note has the card number in four boxes of four digits, the owner name, expiry (MM/YY), CVV2, Sheba, account number and bank. The bank is suggested from the first digits of the number, and you can change it.
- A wrong card number or Sheba shows a red hint, but you can still save.
- "Copy card number" copies the 16 digits. "Share card" sends the owner name and the number only. CVV2, Sheba and account number are never shared. The clipboard is not cleared by the app.
- "Scan card with camera" (new card notes only) opens the phone's camera. The app uses your phone's camera app, so it asks for no camera permission. The text is read on the phone, the photo is deleted at once, and nothing is stored but text. After you unlock again the form opens with the fields it could read; check every field. The app reads the photo several times (also with more contrast, inverted and cropped to the card) and keeps the values that pass the number checks and agree most. English digits are read best; Persian digits are understood only if the phone's reader returns them. The owner name and CVV2 are best guesses. If nothing is read, fill the fields by hand.
- "Export this category" leaves the CVV2 out of the exported file.

## Invoices

- The Invoices tile (in Persian «صدور فاکتور») lists your invoices. The card at the top holds your shop or company name and manager name: tap it to edit. The name is required before the first invoice. New invoices use both; old invoices keep the name they were saved with.
- Tap + to make an invoice: buyer name, date, serial number (the next number is filled in) and the items. The item fields start empty. If you leave one empty, the quantity counts as 1 and the price, discount and tax count as 0. A line without a description is ignored.
- Open an invoice to see the page as it will be printed. "Export PDF" writes it to `Downloads/SecureNotes`. You can also duplicate, edit or delete it.
- The page has 5 columns and 14 rows; more items go to a second page. Discount and tax lines appear only when they are not zero. The total in words is written in Persian only. Product code, unit and buyer address are kept but not printed. The exported PDF is not encrypted.

## Toman and rial

- Settings (the gear button) has a currency choice for the whole app: toman (the starting value) or rial.
- Switching converts the amounts you see (1 toman = 10 rial). The saved data does not change, so you can switch back at any time.
- Amounts you typed inside the free text of a note are not converted.

## Sharing a receipt into the app

Tap Share in a payment app and choose "Secure Notes". Shared text opens a new receipt note after you unlock. Pictures and PDFs cannot be stored yet: the app says so and offers a blank receipt note. The shared text is dropped if you do not unlock within two minutes.

## Drafts

If you leave a new note without saving it, the app keeps it as a draft, encrypted in the vault. Open the "Drafts" tile to continue. Pressing Back on an unsaved new note asks whether to keep it as a draft, discard it, or keep editing.

## Fingerprint unlock

After the first passphrase unlock the app offers fingerprint unlock. You can turn it on or off in Settings. The passphrase always keeps working. Adding a new fingerprint to the phone turns fingerprint unlock off, and then the passphrase is needed again.

## Locking

The app locks itself when it leaves the screen. Screenshots and the recent-apps preview are blocked.

## Syncing with Syncthing

1. Use a folder that Syncthing shares, for example `/storage/emulated/0/SecureNotes`. Android asks for "All files access"; allow it.
2. Give every device its own device name (for example `phone` and `desktop`). Two devices with the same name would write the same file.
3. To see notes that arrived meanwhile, lock and unlock the app.

If a note was edited on two devices it is marked `[CONFLICT]`. Open it and choose the version to keep.

## Export as PDF or text

- "Export this note" exports what is on the screen, including unsaved edits.
- "Export this category" exports all of its notes in one file. Money categories start with the total.
- Files go to `Downloads/SecureNotes`. Exported files are NOT encrypted: delete them when you no longer need them.
- A category export leaves out the CVV2 of card notes, but not the other card lines.

## Limits

- No attachments or photos yet.
- Search covers titles and categories, not note text. The exception is the items of todo lists.
- No clipboard clearing yet: a copied card number stays on the clipboard until you copy something else.
- Reminders appear only while the app is open and unlocked.
- Android 11 or newer, arm64 and 32-bit ARM phones only.
