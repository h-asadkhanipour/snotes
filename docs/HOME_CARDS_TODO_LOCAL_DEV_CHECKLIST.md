# Local development docs, add button, cards tile, home tiles and todo checklists

Current phase: Phase 17 (Phases 1-16 done)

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
- Better card scanning from a photo (Phase 7).

### Out of scope
- Any change to `notes-core`, `notes-android` or the vault format.
- Other home screen redesign ("New category" button, search, colors). The header is in scope only for moving the settings icon (D21) and the vector icons (D24).
- Invoice search rebuilding the screen on every keystroke.
- A version bump or release.
- The conflict screen (it shows the stored text of a todo note).
- Live camera scanning, CameraX and the CAMERA permission (D14).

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
- [x] D12: where the card scan phase goes - chosen: a, Phase 7 after Phase 6, so Phase 4 stays next.
- [x] D13: which scan improvements - chosen: b, tolerant parsing, several passes over the photo, full resolution with a crop to the card, and Persian digits, all in Phase 7.
- [x] D14: live camera scanning - chosen: a, no; the APK keeps no CAMERA permission and CI still fails if it appears.
- [x] D15: which fields fail most - chosen: a and c, the card number and the owner name.
- [x] D16: scan files - chosen: a, the owner pastes `CardOcr.kt`, `CardScan.kt` and their tests; the Phase 7 items get exact names after that. Done: all three were pasted and the items below use their real names.
- [x] D17: ties in the owner name and the card number - default (change if you disagree): if two owner candidates score the same, the owner stays empty (the user types it); if two numbers pass Luhn, the one higher on the card wins.
- [x] D18: when to stop extra passes - default (change if you disagree): stop as soon as one pass gives a Luhn-valid number, a valid expiry and an owner; otherwise run all passes.
- [x] D19: how the guide covers Gradle and the emulator - chosen by the owner: Gradle 8.9 from the official zip in `~/tools/gradle-8.9` with a PATH line in `~/.bashrc`; the emulator and SDK come from Android Studio (SDK Manager and Device Manager), which the owner already has.
- [x] D20: where JDK 17 comes from - chosen: b, the Temurin 17 tarball from adoptium.net unpacked into `~/tools/jdk-17`, with `JAVA_HOME="$HOME/tools/jdk-17"` in `~/.bashrc`; Fedora 45 dnf only has JDK 25 and 27, so the Phase 9 `java-17-openjdk-devel` step does not work there.

- [x] D21: where the settings icon goes - chosen: a, physically top right on every language; the title and the lock button go to the left side of the header. This replaces the old "header is out of scope" line for this item only.
- [x] D22: RTL problems - chosen: a and b, audit the code of every screen (header order, back arrow, button order) and the todo editor row (checkbox, field, ✕ order, text alignment). The owner did not name screens, so all screens are checked.
- [x] D23: how a ticked todo item behaves - chosen: a, it leaves the open list and goes to a Done screen opened by a ✓ icon in the header of the todo category screen; unticking it there brings it back. Stored `[x]` lines do not change.
- [x] D24: icons - chosen: a, real vector icons (back, settings, lock, add, tile icons), larger and in the app color; vector arrows flip in RTL.
- [x] D25: Persian name of the todo category - chosen: a, «لیست کارها» everywhere (tile, category screen, editor, export title), replacing «فهرست کارها».
- [x] D26: rent tile - default (change if you disagree): the `rent` category gets an always-shown tile like Cards and Todo (stored name does not change, shown as «اجاره» / "Rent"), pinnable with the existing pin (D11); search and export work as for any category.
- [x] D27: Fast notes tile - default (change if you disagree): the Fast notes category gets an always-shown tile like Cards, Todo and Rent (D4, D26), pinnable (D11). Its Persian name is «یادداشت‌های سریع» everywhere (tile, category screen, editor, export, docs); old notes stored under «یادداشت سریع» still belong to it.

- [x] D28: todo row order - default (change if you disagree): the todo editor row and the todo rows on lists are laid out physically the same in English and Persian: checkbox on the left, text in the middle, ✕ on the right; the text itself follows its language.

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
- [x] [logic] New `android/app/src/main/kotlin/app/snotes/TodoList.kt`: `TODO_TITLE = "Todo list"`; `isTodoCategory(name)` for the D7 names (trim, lowercase); `TodoItem(text, done)`.
- [x] [logic] Same file, `parseTodo(title, body)`: a title that is not blank, `TODO_TITLE` or `Untitled draft` becomes the first unchecked item; each non-blank body line becomes an item, reading a leading `[ ] ` or `[x] `, otherwise unchecked.
- [x] [logic] Same file, `todoBody(items)`: one `[ ] text` or `[x] text` line per non-blank item, newlines inside a text replaced by spaces.
- [x] [test] New `android/app/src/test/kotlin/app/snotes/TodoListTest.kt` (JUnit 4): legacy title and lines, round trip, checked state, blank lines, Persian text, category names, `کارت` is not todo.
- [x] [strings] Add to both `strings.xml` files: `todo_title` (Todo list / فهرست کارها), `todo_item_hint` (Task / کار), `todo_add_item` (Add item / افزودن مورد), `todo_remove_item` (Remove item / حذف مورد), `todo_err_empty` (Add at least one item / حداقل یک مورد بنویسید).
- [x] Phase 4 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing.
- [x] Phase 4 commit: "Phase 4: todo data"

### Phase 5: Todo editor
- [x] [ui] `NotesActivity.kt`, `showEditor`: add a `todoBox` with one row per item (checkbox tinted `p.primary`, text field, ✕ with `todo_remove_item`) and an "Add item" button; start with one empty row when there are none.
- [x] [ui] Same function: when `isTodoCategory(cat.text)`, show `todoBox` and hide the title label, title field, note label and note field. Toggle on every category change.
- [x] [ui] Same function, mode switching: entering todo mode fills the rows with `parseTodo(title, body)`; leaving it writes the item texts to the note field only if the rows were edited. This matters because typing `کارت` passes through `کار`.
- [x] [ui] Same function, `save()`: for todo, require at least one item (`todo_err_empty`), skip the title check, save `TODO_TITLE` and `todoBody(items)`.
- [x] [ui] Same function, `sig()`, `changed()`, `flushDraft()`: include the items; a todo draft is named `UNTITLED` with `todoBody` after the draft header. `openDraft` needs no format change; check that it reopens the rows.
- [x] [ui] `NotesActivity.kt`, `displayCategory`: a category equal to `todo` shows `todo_title`. `fillHome`: if no key in `groups` passes `isTodoCategory`, add `groups["todo"] = emptyList()` and pass `displayCategory` as `displayName` for `todo`. `showBrowse`: also open the category when `isTodoCategory(cat)`. Both tiles can be pinned (D4, D11).
- [x] Phase 5 verification: `git diff --check` prints nothing.
- [x] Phase 5 commit: "Phase 5: todo editor"

### Phase 6: Checkboxes on lists, export and docs
- [x] [ui] `NotesActivity.kt`, `noteCard`: for a todo note that is not in conflict, read it with `NativeVault.show`, and show its items with checkboxes instead of the title. Tapping an item row toggles it; tapping elsewhere on the card opens the editor. A conflicted one shows `todo_title` and the conflict badge.
- [x] [ui] Same file, ticking: save with `NativeVault.edit(id, category, TODO_TITLE, todoBody(next))` inside `inBackground`, then redraw the list; the checkbox itself is not clickable, so it changes only after a successful save.
- [x] [ui] Same file, `fillCategory`: in a todo category, search matches item text.
- [x] [ui] Same file, `fillHome` search: also match item text of todo notes (D5: yes).
- [x] [export] Same file, `loadCategoryItems` and the "Export this note" button: a todo note exports with title `todo_title` and `☐ text` or `☑ text` lines.
- [x] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md` (add `TodoList.kt`): describe todo checklists and the always-shown Todo tile.
- [x] Phase 6 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing.
- [x] Phase 6 commit: "Phase 6: todo checklists on lists"

### Phase 7: Card scan accuracy
Files: `CardScan.kt` (`parseCardText`, pure text parsing), `CardOcr.kt` (`recognizeCard`, `decodeScaled`, runs ML Kit on a worker thread), `CardScanTest.kt` (JUnit 4). The existing tests must keep passing, including `ownerOnlyWhenExactlyOneNameLine` (two equal candidates give an empty owner). Image code that needs `Bitmap` is not unit tested on the JVM, so its pixel logic is written on `IntArray` in a new `ScanImage.kt` and tested there; the thin `Bitmap` wrappers are checked on a phone.
- [x] [scan] `CardScan.kt`, new `latinDigits(s)`: maps Persian `۰`-`۹` and Arabic-Indic `٠`-`٩` to `0`-`9`; `parseCardText` calls it first on the whole text, so number, expiry, CVV and Sheba all accept those digits, also mixed with Latin ones. The bundled Latin recognizer may not return Persian digits at all; this item only converts what it returns (see Risks).
- [x] [scan] `CardScan.kt`, `parseCardText`: besides `NUMBER_RE`, build number candidates from four groups of four characters from `[0-9OoIlSB]` separated by spaces, dashes or line breaks, and map the look-alikes (O and o to 0, I and l to 1, S to 5, B to 8) only inside these candidates, never in the rest of the text, so names are not damaged. Candidates that pass Luhn win; among several, the one that appears first in the text (D17); if none passes, the current fallback stays.
- [x] [scan] `CardScan.kt`, new `data class OcrLine(text, left, top, right, bottom)` and `orderLines(lines): String`: sort lines into rows (two lines are one row when their vertical centers differ by less than half the smaller line height), order each row by `left`, join a row with a space and rows with a line break. `recognizeCard` builds the text for `parseCardText` from ML Kit lines through this function instead of `text.text`, so groups of four in separate blocks are joined by position.
- [x] [scan] New `android/app/src/main/kotlin/app/snotes/ScanImage.kt`: `grayscale(argb: IntArray): IntArray`, `stretchContrast(gray: IntArray): IntArray` (min-max stretch after cutting 1% at each end), `invert(gray)`, and `adaptiveThreshold(gray, width, height, radius, offset): IntArray` using an integral image (local mean). Thin wrappers turn a `Bitmap` into these arrays and back; the `Bitmap` is recycled after use.
- [x] [scan] `CardOcr.kt`, `recognizeCard`: run the recognizer on the variants original, contrast-stretched grayscale, inverted, adaptive black-and-white, one after another on the worker thread with `Tasks.await`; each variant bitmap is recycled right after its pass; one failed pass does not stop the others. Stop early under D18.
- [x] [scan] `CardScan.kt`, new `pickBest(results: List<ScanResult>): ScanResult`: per field, prefer values that validate (number: Luhn; expiry: month 01-12; Sheba: the checksum from `CardNumber.kt`, or a new `isValidSheba` there if none exists); among valid values take the most frequent, ties go to the earlier pass; fields that never validate fall back to the most frequent non-empty value. `usable` in `CardOcr.kt` stays as the final check.
- [x] [scan] `CardOcr.kt`, `decodeScaled`: raise the limit from `MAX_SIDE = 2000` to a new `MAX_SIDE_FULL = 3000` for the working bitmap. Pass 1 runs on a copy scaled to 2000 px (as today). From its lines compute the union box of all text, add a 5% margin, map it to the 3000 px bitmap, and if the box covers less than 70% of the image, crop to it; the later passes run on the crop variants. If decoding or cropping throws, including `OutOfMemoryError`, fall back to the 2000 px bitmap without a crop. The photo file is still deleted in the `finally` as now.
- [x] [scan] `ScanImage.kt`, new `unionBox(lines: List<OcrLine>, width, height, margin): IntArray?` (left, top, right, bottom, clamped, null for no lines), pure and tested.
- [x] [scan] (checked: `cardDigits` in `CardNumber.kt` also drops other characters and cuts at 16 digits, so it cannot be reused) Persian digits: see `latinDigits` above; also check `CardNumber.kt` for the same mapping and reuse it instead of a second copy if one exists.
- [x] [scan] `CardScan.kt`, owner: clean each line first (uppercase, drop every character except `A-Z`, space and `.`, collapse spaces, trim), then test `OWNER_RE`, so `Ali  Rezaei,` or `ALI REZAEI.` is found. A cleaned line with a word from `NOT_A_NAME` is rejected.
- [x] [scan] Same place: extend `NOT_A_NAME` with `MELLI`, `MELLAT`, `SADERAT`, `PASARGAD`, `PARSIAN`, `SAMAN`, `TEJARAT`, `REFAH`, `KESHAVARZI`, `SEPAH`, `MASKAN`, `SHAHR`, `AYANDEH`, `SINA`, `KARAFARIN`, `SARMAYEH`, `NOVIN`, `IRAN`, `ISLAMIC`, `REPUBLIC`, `CVV`, `CVV2`, `EXP`, `DATE`, `SHABA`.
- [x] [scan] Same place: replace "exactly one name line" with scoring. Score = 2 for exactly 2 or 3 words, +2 when the line comes after the card number line in the text, +1 when every word has at least 2 letters. The best line is the owner only when its score is higher than every other candidate (D17); equal top scores give an empty owner. `pickBest` also takes the most frequent owner across passes.
- [x] [test] `CardScanTest.kt`: Persian digits and Arabic-Indic digits in the number, expiry and Sheba; mixed Persian and Latin digits; look-alike letters inside number candidates (`4I11 1111 1111 111l`) while a name like `BOSS ALI` is not changed; groups of four on separate lines; two Luhn-valid numbers (the first wins); one valid and one invalid number.
- [x] [test] `CardScanTest.kt`: `orderLines` joins two boxes on the same row left to right and keeps rows apart; owner with punctuation and double spaces; owner after the number beats a name line before it; two equal owner candidates give an empty owner; bank names are rejected; `pickBest` prefers a valid number over a more frequent invalid one, takes the most frequent valid value, and falls back to non-empty values.
- [x] [test] New `ScanImageTest.kt`: `grayscale`, `stretchContrast`, `invert`, `adaptiveThreshold` on small `IntArray` images (a dark digit on a light card and the reverse), and `unionBox` with margin and clamping.
- [x] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md`: mention the improved scan, if the text there describes it.
- [x] Phase 7 verification: `git diff --check` prints nothing; `rg -n "CAMERA" android/app/src/main/AndroidManifest.xml` prints nothing.
- [x] Phase 7 commit: "Phase 7: card scan accuracy"

### Phase 8: Local guide fixes
Finding: following the Phase 1 guide on a Fedora laptop failed with `gradle: command not found` (the guide never said how to get Gradle 8.9) and `adb: no devices/emulators found` (the guide never said how to create and start an emulator, and the failed Gradle build left no APK).
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`: how to install Gradle 8.9 (D19): `curl -LO https://services.gradle.org/distributions/gradle-8.9-bin.zip` into `~/tools`, `unzip`, PATH line in `~/.bashrc`, check with `gradle --version`; JDK 17 must be the active `java`.
- [x] [docs] Same file: Android Studio steps: SDK Manager for the packages from Phase 1, `ANDROID_HOME` (Android Studio default `~/Android/Sdk`) and `platform-tools` on PATH; Device Manager to create an x86_64 emulator with Android 11 or newer (API 34 image) and start it; `adb devices` must list it before `adb install`.
- [x] [docs] Same file: state the order: native library with `cargo ndk` first, then `gradle testDebugUnitTest`, `gradle assembleDebug`, then `adb devices` and `adb install`; add a short "Common errors" list for `gradle: command not found` and `no devices/emulators found`.
- [x] Phase 8 verification: `git diff --check` prints nothing; `rg -n "gradle-8.9-bin|adb devices" docs/LOCAL_DEVELOPMENT.md` shows both.
- [x] Phase 8 commit: "Phase 8: local guide fixes"

### Phase 9: Local guide, folder and JDK
Finding: on the owner's laptop `gradle` was first run in the repo root (`does not contain a Gradle build`), then in `android/` it failed with only `25.0.5.1` under "What went wrong": the active `java` is JDK 25 and Gradle 8.9 cannot parse it. The guide did not say to `cd android` in the command block and did not cover the JDK 17 setup.
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`: `cd android` inside the Gradle command block and in the order list.
- [x] [docs] Same file: JDK 17 steps on Fedora (`java-17-openjdk-devel`, `JAVA_HOME` in `~/.bashrc`, `gradle --stop`, `gradle --version`), with the JDK 25 symptom explained.
- [x] [docs] Same file, "Common errors": entries for `does not contain a Gradle build` and the bare version message.
- [x] Phase 9 verification: `git diff --check` prints nothing; `rg -n "JAVA_HOME|cd android" docs/LOCAL_DEVELOPMENT.md` shows the new lines.
- [x] Phase 9 commit: "Phase 9: local guide folder and JDK"

### Phase 10: Local guide, JDK 17 without dnf
Finding: on the owner's Fedora 45 laptop `sudo dnf install java-17-openjdk-devel` fails (`No match for argument`; only JDK 25 and 27 exist), and the `JAVA_HOME` line from the Phase 9 guide then pointed to a folder that does not exist, so Gradle refused to start.
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`, "Install Gradle 8.9": replace the dnf step with the Temurin 17 tarball into `~/tools/jdk-17` and `JAVA_HOME="$HOME/tools/jdk-17"` (D20).
- [x] [docs] Same file, "Common errors": entry for `JAVA_HOME is set to an invalid directory`.
- [x] Phase 10 verification: `git diff --check` prints nothing; `rg -n "jdk-17|api.adoptium" docs/LOCAL_DEVELOPMENT.md` shows the new lines; `gradle --version` prints Gradle 8.9 and a JVM of version 17.
- [x] Phase 10 commit: "Phase 10: local guide JDK 17 tarball"

### Phase 11: Local guide, first local build
Finding: on the owner's laptop, with JDK 17 from `~/tools/jdk-17`, `gradle -p android testDebugUnitTest` and `gradle -p android assembleDebug` both end with `BUILD SUCCESSFUL`, so the Kotlin code of Phases 2 to 7 compiles and the unit tests pass. The first try failed with `25.0.5.1` because the command ran in a shell that still had the old Java, and the guide did not say to reload `~/.bashrc`. The build prints one warning: `onBackPressed` is deprecated (`NotesActivity.kt`, line 248).
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`, "Common errors": the `25.0.5.1` entry says to run `source ~/.bashrc` or open a new terminal, then `gradle --stop`.
- [x] [docs] Same file: what a successful build looks like, the harmless `onBackPressed` warning, and `gradle -p android` from the repo root.
- [x] Phase 11 verification: `git diff --check` prints nothing; `rg -n "source ~/.bashrc|BUILD SUCCESSFUL" docs/LOCAL_DEVELOPMENT.md` shows the new lines.
- [x] Phase 11 commit: "Phase 11: local guide first build"

### Phase 12: Local guide, SDK setup and running the app
Finding: the owner could not run the app by following the guide. The guide stopped at `adb install`: it did not mention the SDK command-line tools and licenses, KVM for the emulator, opening the app, reading `adb logcat`, or the common install errors.
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`: requirements list `cmdline-tools;latest` and `platform-tools`; SDK Manager steps name each package; `sdkmanager --licenses` step.
- [x] [docs] Same file: KVM check (`/dev/kvm`, `kvm` group, BIOS) before creating the emulator, and waiting for the home screen.
- [x] [docs] Same file: new "Run the app" section (open the app icon, rebuild cycle with `adb install -r`, `adb logcat -b crash -d`).
- [x] [docs] Same file, "Common errors": SDK location, licenses, emulator not starting, offline device, `INSTALL_FAILED_NO_MATCHING_ABIS`, `INSTALL_FAILED_UPDATE_INCOMPATIBLE`.
- [x] Phase 12 verification: `git diff --check` prints nothing; `rg -n "sdkmanager --licenses|/dev/kvm|logcat" docs/LOCAL_DEVELOPMENT.md` shows the new lines.
- [x] Phase 12 commit: "Phase 12: local guide SDK setup and running the app"

### Phase 13: Local guide, starting the emulator from a terminal
Finding: on the owner's laptop both Gradle commands end with `BUILD SUCCESSFUL`, but `adb install` printed `adb: no devices/emulators found` because no emulator was running. The guide only said to start it in Device Manager. The terminal commands (`emulator -list-avds`, `emulator -avd <name>`, a second terminal), the note that a build does not start an emulator, and the answer about vendor phones were given in chat only. The owner has the devices `snotes_api34` and `Pixel_API36`.
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`: start the emulator from a terminal (`-list-avds`, `-avd`), keep that terminal open, use a second one; prefer API 34.
- [x] [docs] Same file: "Order of the steps" and the `no devices/emulators found` error mention starting the emulator; "Warnings" explain that there are no vendor images and how to use a custom hardware profile.
- [x] Phase 13 verification: `git diff --check` prints nothing; `rg -n "emulator -avd|list-avds|hardware profile" docs/LOCAL_DEVELOPMENT.md` shows the new lines.
- [x] Phase 13 commit: "Phase 13: local guide emulator from terminal"

### Phase 14: Local guide, first install on the emulator
Finding: the emulator `snotes_api34` was started from a terminal and `adb devices` listed it. The first `adb install -r` failed with `INSTALL_FAILED_VERSION_DOWNGRADE` (installed version code 8100, local build version code 1) because the emulator already held a released app. After `adb uninstall app.snotes` the install succeeded, `dumpsys` shows `versionName=0.0.0-dev` and `versionCode=1`, and `adb logcat -b crash -d` shows no crash.
- [x] [docs] `docs/LOCAL_DEVELOPMENT.md`, "Common errors": entry for `INSTALL_FAILED_VERSION_DOWNGRADE` (emulator only, `adb uninstall app.snotes`).
- [x] [docs] Same file, "Warnings": a local build always reports `0.0.0-dev`.
- [x] Phase 14 verification: `git diff --check` prints nothing; `rg -n "VERSION_DOWNGRADE|0.0.0-dev" docs/LOCAL_DEVELOPMENT.md` shows the new lines.
- [x] Phase 14 commit: "Phase 14: local guide first emulator install"

### Phase 15: Header, RTL and vector icons
Finding: on the emulator (Persian) the settings icon sits next to the title, the back arrow "‹" is tiny, the tile icons are small emoji in boxes, and the todo editor row has the checkbox on the right and ✕ on the left. Exact file items are written after the files are pasted.
- [x] [ui] Back arrow as a vector (D24): new `res/drawable/ic_arrow_back.xml` (autoMirrored, flips in RTL), new `Ui.iconButton(icon, description, onClick)` (44dp round button, tinted with `p.text`); the `header(...)` of `DebtsScreen.kt`, `PeopleScreen.kt` and `ChequesScreen.kt` uses it, and the unused `back()` text arrows are removed there. Built and installed on the emulator.
- [x] [ui] RTL audit, part 1 (D22): the three screens above had inconsistent title direction (Cheques forced first-strong on interface titles; Debts and People used the app language for names the user typed). `header(title, userText = false)` now takes a flag; list titles are interface text, detail titles are user text; the Debts list row name is user text. Export.kt, Lang.kt, Money.kt, HomeSettings.kt, Theme.kt checked, no change needed.
- [x] [ui] Header (D21): `NotesActivity.kt` `header(...)` is a forced left-to-right row: [back] [lock] [title and subtitle, left aligned] [settings]; settings is physically top right in both languages; only the back arrow flips in Persian. Built and installed on the emulator, not yet checked by eye.
- [x] [ui] Vector icons (D24): new `ic_settings`, `ic_lock`, `ic_add`, `ic_close`; the round + (`Ui.fab`) is an `ImageView`; the About and language picker back buttons, the Invoices back buttons and the todo ✕ use icons. No text arrows remain in the Kotlin code.
- [x] [ui] RTL audit, part 2 (D22): header order, back arrows, todo row order (D28), Invoices list titles are interface text (were forced first-strong).
- [x] [ui] Tile icons as vectors (D24): `categoryIcon` in `Tiles.kt` returns vector drawables `ic_cat_*` (folder, card, check, home, receipt, bank, people, cheque, bolt, draft, money) in the app color; the 📌 mark is now `ic_pin`.
- [x] [ui] RTL audit, part 3 (D22): `DatePickerRow.kt` and `CardBoxes.kt` checked, no change needed: both rows are forced left to right (year, month, day; the four card boxes) and the card boxes use English digits.
- [x] Phase 15 verification: `git diff --check` prints nothing.
- [x] Phase 15 commit: "Phase 15: header, RTL and vector icons"

### Phase 16: Todo Done screen and name
- [x] [ui] Ticked items leave the open list; ✓ icon in the todo category header opens the Done screen (D23). `NotesActivity.kt`: `noteCard` shows only open items (original indices kept for `tickTodo`); `header(..., doneAction)` adds the ✓ button (new `ic_done.xml`) before the settings icon; `showTodoDone` and `fillDone` list the ticked items of all notes of the category, tapping one unticks it (`redrawList` knows the Done screen through `doneHost`); a note with only ticked items shows `todo_all_done`.
- [x] [strings] «لیست کارها» everywhere (D25): `values-fa` `todo_title` changed; new `todo_done_title`, `todo_all_done`, `todo_done_empty_title`, `todo_done_empty_hint` in both files.
- [x] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md`: the Done screen (D23); `USAGE.fa.md` now says «لیست کارها» (D25).
- [x] [test] `TodoListTest.kt`: no new pure helper this phase, so no new test.
- [x] Phase 16 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing; `gradle -p android testDebugUnitTest assembleDebug` builds.
- [x] Phase 16 commit: "Phase 16: todo done screen"

### Phase 17: Rent and Fast notes tiles
- [x] [ui] Always-shown Rent tile (D26), as for Cards and Todo.
- [x] [ui] Always-shown Fast notes tile (D27): `fillHome` adds it when no category passes `isFastCategory`; `showBrowse` opens it when empty; `categoryIcon` knows the new Persian name; `isFastCategory` accepts «یادداشت‌های سریع» and the old «یادداشت سریع».
- [x] [strings] `values-fa/strings.xml` `fast_category` becomes «یادداشت‌های سریع»; check docs and tests for the old name (D27).
- [x] [strings] `rent_title` in both `strings.xml` files.
- [x] [ui] Spoken description for the tile pin icon (`ic_pin` has none): new string in both `strings.xml` files, set as `contentDescription` in `Tiles.kt`.
- [x] [docs] `docs/USAGE.md`, `docs/USAGE.fa.md`, `android/README.md`.
- [x] Phase 17 verification: `git diff --check` prints nothing; the string key `diff` from Phase 3 prints nothing.
- [x] Phase 17 commit: "Phase 17: rent and fast notes tiles"

## Final verification
- [ ] After the owner says to push: `git push`, then `gh run list --limit 4` and `gh run watch <run id> --exit-status`; both `CI` and `Android APK` are green.
- [ ] On a phone or emulator, in English and Persian: the round + is in the same place on home, category, debts, people, cheques and invoices.
- [ ] Tile content is centered in light and dark, with large font size, a long name, and a pinned conflicted tile.
- [ ] With no card notes, the Cards tile opens an empty list and + shows the card fields.
- [ ] An old todo note shows its title as the first item; ticking survives lock and unlock; a todo draft reopens; export shows the boxes.
- [ ] A card that failed to scan before is now read; the manifest still has no CAMERA permission.
- [x] On the laptop, JDK 17 is active and Gradle builds in `android/` (`testDebugUnitTest` and `assembleDebug` succeed, Phase 11).
- [x] On the laptop, the emulator `snotes_api34` is listed by `adb devices` and `adb install` installs the APK without a crash at install (Phase 14).
- [ ] On the laptop, the checks above are done on the emulator (open the app, home tiles, todo, cards).
- [ ] On the emulator, in English and Persian: header order, back arrow direction, todo row order and the vector tile and pin icons look right (Phase 15).
- [ ] On the emulator, in English and Persian: ticking an item moves it to the Done screen, unticking there brings it back, a fully ticked note shows "All done", and the ✓ icon is in the todo category header (Phase 16).

## Risks and open questions
- [x] Kotlin errors show only after a push, because phase commits are not compiled on the phone. Compiled locally in Phase 11: build and unit tests succeed; CI is still to be seen after the push.
- [ ] `NotesActivity.kt`, line 248: `onBackPressed` is deprecated (a warning only; not in scope, fix later if wanted).
- [x] Phase 15: the first build failed because Part 2 of my reply had only one `=== END ===`, so all the icon files were written into `ic_cat_folder.xml`. Fixed: every file now has its own end line.
- [ ] Each tick adds a record to the vault file, and there is no compaction yet.
- [ ] An older app version shows a saved todo note with the title `Todo list` and `[ ]` lines.
- [ ] A very long list makes a tall card on the category screen.
- [ ] A tick that is tapped while another save is still running is ignored (the checkbox does not change); the user taps again.
- [ ] Phase 16: the Done screen lists only readable todo notes (conflicted or unreadable ones are skipped), and the open list and home search show open items only, although search also matches ticked item text.
- [x] Phase 4 commit missed `TodoListTest.kt` and `TodoList.kt` may have held a copy of it (a missing `=== END ===` in my reply). Fixed in Phase 5: both files are written again and the Phase 5 verification greps for stray `=== FILE` lines.
- [ ] Phase 7: the owner has not said which kinds of cards fail, so the passes are chosen for the usual causes (low contrast, colored plates, small digits); if one kind stays unread after Phase 7, add an item for it.
- [ ] Phase 7: the offline Latin recognizer may not read Persian digits at all; `latinDigits` only converts what it returns. Check on a real card with Persian digits in the final verification.
- [ ] Phase 7: the `Bitmap` wrappers (`pixelsOf`, `grayBitmap`, `variant`) are in `CardOcr.kt`, not in `ScanImage.kt`, so the tested pixel code has no Android classes; they are checked on a phone. A cropped photo adds a fifth pass (the original on the crop).
- [ ] Phase 7: owner lines are matched after uppercasing, so any two-word text line can become an owner guess (the user checks every field). The old test input `hello world 12` was changed to `x 12 y 7` for this reason.
- [ ] Phase 7: up to four recognizer passes plus a 3000 px bitmap make a scan slower and use more memory; the crop and the early stop (D18) limit this, and `OutOfMemoryError` falls back to the 2000 px path.
