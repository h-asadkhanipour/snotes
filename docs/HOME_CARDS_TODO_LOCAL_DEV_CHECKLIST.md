# Local development docs, add button, cards tile, home tiles and todo checklists

Current phase: Phase 4 (not started)

Goal: document local development and fix four UI issues in the Android app.

The task, in the owner's words: "i want to have a docs for local development of app, and also there is several issue that i want to refine, first there is inconsistancy in adding new note icon placement, next i had special king of notes that where related to savin credit card but in v0.8.3 it's not in home page tiles of cards, next issue i want to refine home page ui ux, icons of each tile is stick to top right corener i want them to be in middle center, next issue i had special king of notes that where todo, i want them to be without title and have check box"

Saved in `docs/` because it has no area subfolders.

## Scope

In:
- A local development guide.
- The same add button placement on every list screen.
- Always-shown Cards and Todo tiles on the home screen (D4), movable with the existing pin (D11).
- Centered home tile content.
- Todo notes as checklists without a title field.

### Out of scope
- Any change to `notes-core`, `notes-android` or the vault format.
- Other home screen redesign (header, "New category" button, search, colors).
- Invoice search rebuilding the screen on every keystroke.
- A version bump or release.
- The conflict screen (it shows the stored text of a todo note).

## Decisions taken
- [x] D1: what is one todo note - chosen: a, one list with many items, each with its own checkbox.
- [x] D2: where can a checkbox be ticked - chosen: a, on the todo category screen and inside the note.
- [x] D3: existing todo notes with titles - chosen: a, the title becomes the first item and each non-empty body line another; a note is rewritten only when ticked or saved.
- [x] D6: how a todo note is stored - default (change if you disagree): title is the fixed hidden text `Todo list`, body is one line per item, `[ ] text` or `[x] text`.
- [x] D7: which categories are todo - default (change if you disagree): `todo`, `to-do`, `todos`, `tasks`, `کار`, `کارها`, `لیست کارها` (the names that already get the ✅ icon).
- [x] D8: what is centered on a tile - default (change if you disagree): icon, name and count together; pin and conflict marks stay at the top.
- [x] D9: which add button placement - default (change if you disagree): the round + at the bottom end, as on the other list screens; only Invoices differs.
- [x] D10: phase checks without a compiler - default (change if you disagree): run the local text checks before the commit; CI runs when the owner says to push.
- [x] D4: what should the home screen show for cards - chosen: b, always Cards and Todo tiles; "i want user can move main type of tiles".
- [x] D5: should home search find text inside todo items - chosen: a, yes.
- [x] D11: how the user moves the main tiles - default (change if you disagree): the existing long press pin and unpin; both the Cards and Todo tiles can be pinned like any tile and pinned tiles come first in pin order; no drag and drop.

## Open decisions
None

## Round rule

Work one phase per round. Complete the items of the current phase, run that phase's verification, commit, then stop. Do not start the next phase in the same round. Update the Current phase line when a phase is finished.

Commit rule: after the last item of a phase is done and that phase's verification passes, the agent commits the phase as ONE commit with `git add -A` and `git commit -m "Phase N: short title"`. In the five-part format this commit is the last command of Part 5 in the round that finishes the phase. Never commit a half-finished phase, never mix two phases in one commit, never push unless I say so. An agent that works directly in the repo (no five-part format) runs the commit itself.

## Plan

### Phase 1: Local development guide
- [x] [docs] New `docs/LOCAL_DEVELOPMENT.md`, for a PC only (not the phone, and not for coding agents). Requirements: stable Rust with targets `aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`; `cargo install cargo-ndk --locked`; Temurin JDK 17; SDK packages `platforms;android-34`, `build-tools;34.0.0`, `ndk;26.1.10909125`; Gradle 8.9 (the repo has no wrapper).
- [x] [docs] In the same file, the commands: `cargo test --workspace`; `cargo clippy --workspace --all-targets -- -D warnings`; `export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/26.1.10909125"`; `cargo ndk -t x86_64 -o android/app/src/main/jniLibs build --release -p notes-android`; in `android/`: `gradle testDebugUnitTest`, `gradle assembleDebug`, `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- [x] [docs] In the same file, warnings: emulator x86_64 with Android 11 or newer; fake data only; a local APK is signed with a debug key and cannot update a GitHub build; never uninstall the app on a phone that holds a vault.
- [x] [docs] Link the guide from `README.md` ("Build and test") and from `docs/DEVELOPER_GUIDE.md` (the PC bullet under the install rule).
- [x] Phase 1 verification: `git diff --check` prints nothing; `rg -n "LOCAL_DEVELOPMENT" README.md docs/DEVELOPER_GUIDE.md` shows both links.
- [x] Phase 1 commit: "Phase 1: local development guide"

### Phase 2: Add button and home tiles
- [x] [ui] `android/app/src/main/kotlin/app/snotes/InvoicesScreen.kt`, `renderList`: remove the `top` row and its "+" pill; add `header(...)` directly to `col`; end with `a.show(a.screen(col) { withShopName { showForm(null, rows) } })` instead of `a.scrolled(col)`, so the round + matches the other lists.
- [x] [ui] `android/app/src/main/kotlin/app/snotes/Tiles.kt`, `Ui.tile`: padding 10dp; a 24dp top row holding only the pin and conflict badge at the end; then a weight spacer, the 44dp icon centered horizontally, the name, the count, and a second weight spacer.
- [x] [ui] Same function: name and count use full width with centered text; name has `maxLines = 1` and ellipsize at the end.
- [x] [ui] `android/app/src/main/kotlin/app/snotes/NotesActivity.kt`, `fillHome`: tile height from `dp(132)` to `dp(148)`.
- [x] Phase 2 verification: `git diff --check` prints nothing; `rg -n 'pill\("\+"' android/app/src/main` prints nothing.
- [x] Phase 2 commit: "Phase 2: add button and centered tiles"

### Phase 3: Cards tile
- [x] [strings] Add `cards_title` to `android/app/src/main/res/values/strings.xml` ("Cards") and `values-fa/strings.xml` («کارت‌ها»).
- [x] [ui] `NotesActivity.kt`, `displayCategory`: a category equal to `cards` shows `cards_title`; in `fillHome` pass it as the tile's `displayName`. Stored names do not change.
- [x] [ui] `NotesActivity.kt`, `fillHome`: if no key in `groups` passes `isCardCategory` (in `CardNumber.kt`), add `groups["cards"] = emptyList()`.
- [x] [ui] `NotesActivity.kt`, `showBrowse`: also open the category when `isCardCategory(cat)`; without this the empty tile returns to home.
- [x] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md`: the Cards tile is always shown.
- [x] Phase 3 verification: `git diff --check` prints nothing; `diff <(grep -oE '<(string|plurals|string-array) name="[^"]+"' android/app/src/main/res/values/strings.xml | sort) <(grep -oE '<(string|plurals|string-array) name="[^"]+"' android/app/src/main/res/values-fa/strings.xml | sort)` prints nothing.
- [x] Phase 3 commit: "Phase 3: cards tile"

### Phase 4: Todo data and strings
- [ ] [logic] New `android/app/src/main/kotlin/app/snotes/TodoList.kt`: `TODO_TITLE = "Todo list"`; `isTodoCategory(name)` for the D7 names (trim, lowercase); `TodoItem(text, done)`.
- [ ] [logic] Same file, `parseTodo(title, body)`: a title that is not blank, `TODO_TITLE` or `Untitled draft` becomes the first unchecked item; each non-blank body line becomes an item, reading a leading `[ ] ` or `[x] `, otherwise unchecked.
- [ ] [logic] Same file, `todoBody(items)`: one `[ ] text` or `[x] text` line per non-blank item, newlines inside a text replaced by spaces.
- [ ] [test] New `android/app/src/test/kotlin/app/snotes/TodoListTest.kt` (JUnit 4): legacy title and lines, round trip, checked state, blank lines, Persian text, category names, `کارت` is not todo.
- [ ] [strings] Add to both `strings.xml` files: `todo_title` (Todo list / فهرست کارها), `todo_item_hint` (Task / کار), `todo_add_item` (Add item / افزودن مورد), `todo_remove_item` (Remove item / حذف مورد), `todo_err_empty` (Add at least one item / حداقل یک مورد بنویسید).
- [ ] Phase 4 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing.
- [ ] Phase 4 commit: "Phase 4: todo data"

### Phase 5: Todo editor
- [ ] [ui] `NotesActivity.kt`, `showEditor`: add a `todoBox` with one row per item (checkbox tinted `p.primary`, text field, ✕ with `todo_remove_item`) and an "Add item" button; start with one empty row when there are none.
- [ ] [ui] Same function: when `isTodoCategory(cat.text)`, show `todoBox` and hide the title label, title field, note label and note field. Toggle on every category change.
- [ ] [ui] Same function, mode switching: entering todo mode fills the rows with `parseTodo(title, body)`; leaving it writes the item texts to the note field only if the rows were edited. This matters because typing `کارت` passes through `کار`.
- [ ] [ui] Same function, `save()`: for todo, require at least one item (`todo_err_empty`), skip the title check, save `TODO_TITLE` and `todoBody(items)`.
- [ ] [ui] Same function, `sig()`, `changed()`, `flushDraft()`: include the items; a todo draft is named `UNTITLED` with `todoBody` after the draft header. `openDraft` needs no format change; check that it reopens the rows.
- [ ] [ui] `NotesActivity.kt`, `displayCategory`: a category equal to `todo` shows `todo_title`. `fillHome`: if no key in `groups` passes `isTodoCategory`, add `groups["todo"] = emptyList()` and pass `displayCategory` as `displayName` for `todo`. `showBrowse`: also open the category when `isTodoCategory(cat)`. Both tiles can be pinned (D4, D11).
- [ ] Phase 5 verification: `git diff --check` prints nothing.
- [ ] Phase 5 commit: "Phase 5: todo editor"

### Phase 6: Checkboxes on lists, export and docs
- [ ] [ui] `NotesActivity.kt`, `noteCard`: for a todo note that is not in conflict, read it with `NativeVault.show`, and show its items with checkboxes instead of the title. Tapping an item row toggles it; tapping elsewhere on the card opens the editor. A conflicted one shows `todo_title` and the conflict badge.
- [ ] [ui] Same file, ticking: save with `NativeVault.edit(id, category, TODO_TITLE, todoBody(next))` inside `inBackground`, then redraw the list; the checkbox itself is not clickable, so it changes only after a successful save.
- [ ] [ui] Same file, `fillCategory`: in a todo category, search matches item text.
- [ ] [ui] Same file, `fillHome` search: also match item text of todo notes (D5: yes).
- [ ] [export] Same file, `loadCategoryItems` and the "Export this note" button: a todo note exports with title `todo_title` and `☐ text` or `☑ text` lines.
- [ ] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md` (add `TodoList.kt`): describe todo checklists and the always-shown Todo tile.
- [ ] Phase 6 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing.
- [ ] Phase 6 commit: "Phase 6: todo checklists on lists"

## Final verification
- [ ] After the owner says to push: `git push`, then `gh run list --limit 4` and `gh run watch <run id> --exit-status`; both `CI` and `Android APK` are green.
- [ ] On a phone or emulator, in English and Persian: the round + is in the same place on home, category, debts, people, cheques and invoices.
- [ ] Tile content is centered in light and dark, with large font size, a long name, and a pinned conflicted tile.
- [ ] With no card notes, the Cards tile opens an empty list and + shows the card fields.
- [ ] An old todo note shows its title as the first item; ticking survives lock and unlock; a todo draft reopens; export shows the boxes.

## Risks and open questions
- [ ] Kotlin errors show only after a push, because phase commits are not compiled on the phone.
- [ ] Each tick adds a record to the vault file, and there is no compaction yet.
- [ ] An older app version shows a saved todo note with the title `Todo list` and `[ ]` lines.
- [ ] A very long list makes a tall card on the category screen.
