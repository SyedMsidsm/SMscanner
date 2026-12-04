# SMscanner — Progress

Read `docs/SPEC.md` section 0 first. This file says where we are. Update it after every step (SPEC 0.2, rule 9).

## Now

- **Current block:** Block 28 — Version 1.0 (`✅ done`, `v1.0.0`)
- **Current step:** All 28 blocks complete — **SMscanner 1.0.0** released!
- **Last test version:** `v1.0.0` (SMscanner 1.0)

## Owner's phone

| | |
| --- | --- |
| Make and model | Samsung Galaxy S24 Ultra |
| Android version | Android 17 |
| Google Play services | yes |

A cheap Android phone (3 GB of memory or less) is added for Block 28 (SPEC 12.3).

## Blocks

Status: ⬜ not started · 🟡 in progress · 🧪 waiting for the owner's test · ✅ done

| Block | Name | Status | Closed on | Owner's words |
| --- | --- | --- | --- | --- |
| 0 | Foundation: repository, rules, signing, opening screen | ✅ | 2026-11-27 | Block 0 is ok |
| 1 | Reading benchmark | ✅ | 2026-11-28 | green and block 1 is ok |
| 2 | Camera | ✅ | 2026-11-28 | block 2 ok |
| 3 | Finding page edges and auto shutter | ✅ | 2026-11-28 | ok lets start block 4 |
| 4 | Crop screen | ✅ | 2026-11-28 | now it works fine |
| 5 | Review and filters | ✅ | 2026-11-28 | now its working fine |
| 6 | Saving and the Document screen | ✅ | 2026-11-28 | ok now everything works fine |
| 7 | Home, tags, search by name, recycle bin | ✅ | 2026-11-28 | ok it works fine now |
| 8 | Reading text and the Text view | ✅ | 2026-11-29 | ok everything works fine |
| 9 | Settings and theme | ✅ | 2026-11-29 | 1)yes looks good 2)yes 3)yes 4)works 5)works 6)works 7)github opened |
| 10 | Backup and restore | ✅ | 2026-11-29 | ok everything works |
| 11 | App lock | ✅ | 2026-11-29 | works |
| 12 | New-version notice and in-app update | ✅ | 2026-11-29 | everything works |
| 13 | Screenshot card | ✅ | 2026-11-29 | everything works fine |
| 14 | F-Droid version | ✅ | 2026-11-29 | 1)its gone 2)i approvw 3)its good |
| 15 | Page editor (Edit PDF) — 15.1 to 15.6 | ✅ | 2026-11-29 | ok everything works fine |
| 16 | Opening and importing files | ✅ | 2026-11-29 | ok now everything works |
| 17 | Tools tab and Merge | ✅ | 2026-11-30 | works fine |
| 18 | Organize tools — 18.1 to 18.5 | ✅ | 2026-11-30 | everything works |
| 19 | Scan tools — 19.1 to 19.5 | ✅ | 2026-11-30 | everything works |
| 20 | Translate | ✅ | 2026-12-01 | now works |
| 21 | Convert to PDF — 21.1 to 21.5 | ✅ | 2026-12-01 | now it works |
| 22 | Convert from PDF — 22.1 to 22.6 | ✅ | 2026-12-02 | everything works continue |
| 23 | Edit tools — 23.1 to 23.4 | ✅ | 2026-12-03 | workss |
| 24 | Optimize tools — 24.1 to 24.3 | ✅ | 2026-12-03 | everything works |
| 25 | Security tools — 25.1 to 25.5 | ✅ | 2026-12-03 | ok everything works |
| 26 | Copy to Google Drive | ✅ | 2026-12-04 | ok now it works fine |
| 27 | Workflows | ✅ | 2026-12-04 | it works fine |
| 28 | Version 1.0 | ✅ | 2026-12-04 | everythin works fine |

## Open questions

See SPEC section 15.

## Block notes

Each block adds its own section here when it starts: the checklist of elements from its design boards (SPEC 0.3, step 3), each step's check result, APK sizes, links to test versions, and the owner's results.

### Block 0 — Foundation

**Design checklist (SPEC 0.3, step 3):**

- **Logo (D2 — `MergedWhite`):**
  - [x] Dark tile vertical gradient `#2A2A2A` → `#121212` (adaptive icon background)
  - [x] White viewfinder corners inside safe area (stroke 40 on 1024 grid, round caps/joins)
  - [x] "SM" converted to vector paths (Montserrat ExtraBold): solid `#33D69B` above y = 512, white outline (stroke 9) below y = 512
  - [x] Green scan line `#33D69B` (x 200–824, y 506–518, rx 6) with inner `#E8FFF5` highlight and soft green top glow
  - [x] Monochrome one-colour version for Android 13+ themed icons
- **Opening screen (`Main`, `Storyboard`):**
  - [x] System splash screen API with static icon; on first launch play full animation on `#0C0C0C` background
  - [x] White corners close in (0.2–0.6 s), green scan line sweeps down turning top of SM green (0.6–1.4 s), "SMscanner" (bold SM + light scanner, 34 sp) and subtitle "Scans and reads, right on your phone" (14 sp `#A8A8A8`) fade in (1.4–1.8 s)
  - [x] Respect system "Remove animations" (show finished logo immediately)
  - [x] On later launches, show only while app loads (no artificial wait)
- **Welcome pages (`Welcome`, `Welcome2`, `Welcome3`):**
  - [x] Shown once after first-launch animation; swipe or tap buttons; 3 indicator dots (`#33D69B` active, `#4A4A4A` inactive); top-left 32 dp logo + "SMscanner"
  - [x] Page 1: page-in-viewfinder graphic, "Scan any page", body text, bottom bar `SKIP | NEXT ›`
  - [x] Page 2: 4 language rows (`EN` Roboto, `AR` Noto Naskh Arabic, `UR` Noto Nastaliq Urdu, `KN` Noto Sans Kannada with RTL/LTR), "Reads the words", body text, bottom bar `SKIP | NEXT ›`
  - [x] Page 3: phone-with-shield graphic, "Kept on your phone", body text, ticked checkbox card "Tell me when a new version is out" / "Uses Android's notification permission" (GitHub version only; hidden on F-Droid), bottom bar `BACK | GET STARTED`
  - [x] Tapping `SKIP` goes straight to Home; tapping `GET STARTED` saves `updateCheck` and, if ticked on Android 13+, asks for `POST_NOTIFICATIONS` permission; camera permission is NOT asked here
- **Empty Home screen (`06-home/Empty`):**
  - [x] Dark Holo background `#0C0C0C`, 56 dp `#1C1C1C` action bar with 32 dp logo + Roboto Light 22 sp "SMscanner"
  - [x] Empty state illustration (circle `#16261F`, white page with green scan line), "No documents yet", subtitle "Everything stays on your phone."
  - [x] Hide unbuilt controls per SPEC Block 0 step 10 & golden rule 5: no camera button, no Tools tab, no Settings/Search/Filter/Sort/Grid/Select/Scan/Import buttons whose blocks aren't built yet
- **Crash report dialog (`07-everyday/CrashReport`):**
  - [x] On crash, save stack trace, phone model, Android version, app version in private storage (no document names or text, S12)
  - [x] On next launch, show Holo dialog `#1C1C1C` with `#3A3A3A` border, green title "SMscanner closed unexpectedly" + 2 dp `#33D69B` underline, explanation paragraphs, two-button grid `NO | SEND`
  - [x] `NO` deletes the report; `SEND` opens Android share sheet with plain text report; never shown twice for the same crash

**APK sizes (SPEC 0.4, step 3 — budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **2.23 MB** (2,334,338 bytes)
- `app-fdroid-release.apk`: **2.23 MB** (2,334,182 bytes)

**Step checks:**
- Step 0 (Start Block 0): ✅ Branch `block-00-foundation` created from clean `main`; Block 0 design boards read and checklist recorded.
- Step 1 (Confirm identity): ✅ Owner confirmed "yes" (`SMscanner`, `io.github.syedmsidsm.smscanner`, `GNU AGPL-3.0`). Owner items O0.1 (GitHub 2FA) and O0.2 (Samsung Galaxy S24 Ultra, Android 17, Play services: yes) done.
- Step 2 (Repository basics): ✅ `LICENSE` (AGPL-3.0), `README.md`, `SECURITY.md`, `PRIVACY.md`, `CHANGELOG.md`, `NOTICE`, `.gitignore`, `.editorconfig` verified; secret scan clean.
- Step 3 (Check versions): ✅ Newest stable versions checked 2026-11-27 (Gradle 9.9.2, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.14, Compose BOM 2026.11.01, compileSdk 37.2 / targetSdk 37 / minSdk 26) in `gradle/libs.versions.toml` and `docs/VERSIONS.md`.
- Step 4 (Gradle project): ✅ `assembleGithubDebug` and `assembleFdroidDebug` succeeded; `assembleGithubRelease` without signing config failed with clear error.
- Step 5 (Dependency safety): ✅ `gradle/verification-metadata.xml` (SHA-256) and `.github/dependabot.yml` added; tampered-checksum test failed as expected.
- Step 6 (CI): ✅ `.github/workflows/build.yml` and `release.yml` added with actions pinned to commit SHAs, F-Droid dependency check, and secret scan.
- Step 7 (App skeleton): ✅ `SMscannerApp`, `AppContainer`, `MainActivity` (`FragmentActivity`), Room v1 schema exported (`app/schemas/.../1.json`) with all 8 tables + starter tags, DataStore settings with SPEC section 8 defaults, `SafePaths`, `CrashReportStore`; all unit tests passed (`testGithubDebugUnitTest`, `testFdroidDebugUnitTest`).
- Step 8 (Holo kit): ✅ `ui/holo/` dark/light tokens, bundled Roboto, all Holo components, and debug-only Look book (long-press Home title in debug builds).
- Step 9 (Fonts & icon): ✅ Bundled Roboto, Noto Naskh Arabic, Noto Nastaliq Urdu, Noto Sans Kannada; D2 adaptive + monochrome launcher icons with Montserrat ExtraBold "SM" as static vector paths.
- Step 10 (Opening, welcome, empty Home): ✅ Splash API + first-launch scan-line animation + 3 welcome pages (update tick GitHub-only) + empty Home without unbuilt controls.
- Step 11 (Crash report): ✅ Opt-in Holo crash dialog + unit tests verifying technical-only payload (S12).
- Step 12 (Design copies): ✅ All 14 design folders verified (`01-scan-flow` overview + 13 board folders with matching PNG and HTML counts).
- Step 13 (PROGRESS.md): ✅ Updated with phone details, step checks, and APK sizes.
- Step 14 (Finish): ✅ Local `testGithubDebugUnitTest`, `testFdroidDebugUnitTest`, `lintGithubRelease`, `lintFdroidRelease`, `assembleGithubRelease`, `assembleFdroidRelease`, merged manifest check, and F-Droid dependency check all passed. Owner items O0.3 & O0.4 done. Tagged `v0.00.0-beta.1` and pushed for GitHub Actions release build.

### Block 1 — Reading benchmark

**Checklist (SPEC Block 1):**
- [x] Step 0: Create `block-01-ocr-benchmark` from clean `main`, mark in progress, push.
- [x] Step 1: Generate printable A4 test sheets (plain 12 pt, small 9 pt, two columns, receipt with numbers, plus mixed-with-English) and ground-truth `.txt` files for English, Arabic, Urdu, and Kannada in `test-pages/ocr/`.
- [x] Step 2: Implement `OcrEngine` interface + candidates (Tesseract 5 `tessdata_best` & `tessdata_fast` for `eng`, `ara`, `urd`, `kan`; ML Kit Text Recognition Latin for English in `github` flavor only).
- [x] Step 3: Pure-Kotlin CER/WER scorer (NFC + Arabic/Urdu letter-form folding) with unit tests + debug-only Holo Benchmark screen exporting CSV (CER, WER, seconds/page, peak memory).
- [x] Step 5–7: Ran benchmark on Samsung Galaxy S24 Ultra (Tesseract 5 `fast`, Tesseract 5 `best`, ML Kit Latin, PaddleOCR PP-OCRv5 ONNX), pulled CSV (`docs/benchmarks/ocr-2026-11-27.csv`), wrote `docs/benchmarks/ocr-2026-11-27.md` with honest Nastaliq Urdu assessment (> 10% CER).
- [x] Step 8: Recorded owner's engine choices in SPEC section 2 (decision D26): ML Kit Latin (GitHub English) + Tesseract 5 `tessdata_fast` (F-Droid English, Arabic, Kannada, Urdu marked Beta).
- [x] Step 9: Removed PaddleOCR/ONNX Runtime and `tessdata_best`; bundled 4 winning `tessdata_fast` models (10.06 MB) in `app/src/main/assets/tessdata/` with `OcrModelStore`; kept debug-only Benchmark screen; all unit tests pass (`OcrMetricsTest`, `BenchmarkRunnerTest`).
- [x] Step 10: Local unit tests, lint, R8 release builds, merged manifest check, and F-Droid dependency check all passed. Tagged `v0.01.0-beta.1`.

**APK sizes (SPEC 0.4, step 3 — budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **38.91 MB** (40,802,208 bytes)
- `app-fdroid-release.apk`: **20.12 MB** (21,098,278 bytes)

### Block 2 — Camera

**Design checklist (02 Camera boards 1–12 & 07 Everyday boards 12, 13, 16):**
- [x] Pure black camera screen (`#000000`), portrait-locked, icons/hints rotate upright when phone is held sideways
- [x] Top bar (76 dp) in OKEN order: Flash (`Auto · On · Off · Torch`, torch off on exit) · Photo size (real 4:3 sizes ≥ 1600×1200) · Filter (7 filters, No shadow Beta, Magic Color default) · Grid (3×3 lines, remembered) · Settings (`Auto shutter`, `Auto crop images`, `Crop screen after a photo`, `Mute mode`, `"Also in Settings → Scanning"`)
- [x] One menu open at a time; open icon turns `#1DB97F`; tap outside or Back closes it
- [x] Mode strip: `Docs` active in `#1DB97F` (unbuilt modes hidden until their blocks per SPEC Block 2 step 5)
- [x] Bottom bar (64 dp): before first photo `✕` · 60 dp Shutter · `Import` (Photo Picker) · `Import Files` (images); after first photo `←` (Discard dialog 07-16) · Shutter · last-page thumbnail with `#0F7A55` count badge + amber dot if blurry + `›`
- [x] Camera permission screen (07 board 12): OPEN SETTINGS + IMPORT FROM GALLERY + `✕`
- [x] Persistent `filesDir/scan-session/` with atomic JSON + Unfinished scan resume dialog (07 board 13)
- [x] Capture guidance state machine ported from `reference_guidance.py` + blur/brightness/glare hints + unit tests (`CaptureGuidanceTest`, `ScanSessionStoreTest`)
- [x] Shutter sound (`shutterSound` / inverted `Mute mode`) and volume-key shutter (`volumeKeysShoot`)
- [x] Debug-only Camera button on Home and Session Photos viewer (release hides Camera button until Block 6)

**APK sizes (SPEC 0.4, step 3 — budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **39.51 MB**
- `app-fdroid-release.apk`: **20.75 MB**

**Step checks:**
- Local `testGithubDebugUnitTest`, `testFdroidDebugUnitTest`, `lintGithubRelease`, `lintFdroidRelease`, `assembleGithubRelease`, `assembleFdroidRelease`, F-Droid dependency check (CLEAN), and merged manifest permission check (`CAMERA` added) all passed.
- Installed fresh `app-github-debug.apk` (`v0.02.0-beta.1`) on owner's Samsung Galaxy S24 Ultra (`R5CY34L920Y`) and tagged `v0.02.0-beta.1`.

### Block 3 — Finding page edges and auto shutter

**Checklist (SPEC Block 3):**
- [x] Step 0: Create `block-03-page-edges` from clean `main`, mark in progress.
- [x] Step 1: Copy 7 golden test photos + `expected.json` into `test-pages/edges/`.
- [x] Step 2: Pure-Kotlin `EdgeMetrics` corner-error scoring (% of diagonal, ≤ 2% pass / null match) with unit tests (`EdgeMetricsTest`).
- [x] Step 3: `EdgeFinder` interface + OpenCV 4.14.0 `OpenCvEdgeFinder` (1:1 port of `reference_detect.py` returning corners + `0..1` confidence).
- [x] Step 4: Ran edge benchmark on Samsung Galaxy S24 Ultra (`EdgeBenchmarkInstrumentedTest`): 7/7 passed (100%), 0.48% avg corner error, 14.4 ms/frame live; committed `docs/benchmarks/edges-2026-11-28.md` and `.csv`.
- [x] Step 5: Live smoothed green page outline on Camera preview at ~10–12 fps with no lag.
- [x] Step 6: Auto shutter (confidence ≥ 0.45, corners steady < 2% for 0.8 s with green ring filling around shutter, sharp frame; respects `Auto shutter` switch).
- [x] Step 7: Save detected corners, confidence, and `unsure` flag (< 0.55) with each captured/imported page in `ScanSessionPage`, rendered as green/amber overlays in debug `SessionPhotosScreen`.
- [x] Step 8: Edge-based guidance hints (`Searching for a page…`, `Move closer`, `Move farther`, `Hold still…`, `Capturing…`) + 1.5 s cooldown and page-move/leave gate so the same page is never captured twice; unit tests updated and passing (`CaptureGuidanceTest`).
- [x] Step 9: Full checks (unit tests, S24 Ultra instrumented benchmark, lint, R8 release builds, F-Droid clean, APK sizes) + debug APK installed on S24 Ultra + tag `v0.03.0-beta.1`.

**APK sizes (SPEC 0.4, step 3 — budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **40.88 MB**
- `app-fdroid-release.apk`: **31.61 MB**

### Block 4 — Crop screen

**Settled open question (Step 1):** Owner confirmed **Continue** goes back to the Camera for the next page (and in *"After every photo"* mode opens Review / Session Photos).

**Design checklist (03 Crop boards 1–6):**
- [x] Pure black screen (`#000000`), no title bar, full-width photo
- [x] 8 round handles (4 corners + 4 edge middles) on green `#1DB97F` outline; dragging corner moves corner, dragging edge middle translates whole edge parallel (`CropGeometry` + `CropGeometryTest`)
- [x] 2.6× circular magnifier with crosshair while dragging, positioned away from finger
- [x] Snapping to detected page edge within ~12 px; handles clamped inside photo
- [x] Top pill message fades after 3 s (unclear edges, no page found, Auto Crop off); stays visible & turns outline/handles red with Continue disabled when corners cross
- [x] Auto Crop toggle (off = whole photo, on = detected corners), Retake (deletes photo, returns to Camera), Continue (warps perspective via `PerspectiveWarper`, keeps original untouched)
- [x] Back asks "Discard this photo?" (`KEEP EDITING | DISCARD`)
- [x] Respects all 3 `Crop screen after a photo` modes (`Only when unsure`, `After every photo`, `Never`)

### Block 5 — Review and filters

**Design checklist (04 Review boards 1 & 3–6):**
- [x] Ported all 7 filters from `Filters.kt` (`No shadow`, `Original`, `Lighten`, `Magic Color`, `Grayscale`, `B&W`, `Eco`) + `FiltersTest` + `RenderPipeline`
- [x] 56 dp Holo action bar: Back · editable underlined document name (`New Doc dd-MM-yyyy HH.mm`) · divider · green `✓ DONE`
- [x] Page preview with corner Bin delete + 5 s `HoloUndoBar`, horizontal swipe + `‹ 1/3 ›`, blurry-page amber warning (`RETAKE | KEEP`), long-press Arrange pages
- [x] `Apply to all pages` Holo checkbox + 70 dp live 7-filter thumbnail strip in OKEN order (`Magic Color` default, `No shadow` Beta tag, chosen filter in green)
- [x] Bottom 4-action bar: `RETAKE · ADD · LEFT · CROP` (Crop re-opens untouched original so crop can be expanded)
- [x] `✓ DONE` renders all pages at full resolution with crop + rotation + filter into `ScanSessionStore`

### Block 6 — Saving and the Document screen

**Design checklist (05 Document boards 1–6; 07 Everyday boards 9–10):**
- [x] Atomic saving (`AddPagesUseCase` + `DocumentDao`/`PageDao` + `FileStore` + `SafePaths`) + `MirrorStore` (`Block6StorageAndPdfTest`)
- [x] PdfBox-Android 2.0.27.0 (`PdfBuilder` + `PdfRebuildWorker`): A4 / Letter / Auto, Small / Balanced / Best, PDF title = document name
- [x] Holo `DocumentScreen`: title + Pencil rename + Select button, 2-column grid with `01`–`03` badges, dashed "Tap to add new pages" tile, bottom bar `ADD · SHARE · MORE`
- [x] Long-press & drag page reordering persisted to Room; Select mode (`SHARE · SAVE · MOVE · DELETE · MORE (Copy)`) with 5 s `HoloUndoBar` (deleting all pages moves document to recycle bin)
- [x] Share Holo dialog: PDF (waits with "Updating PDF…" + measured size), Pictures (JPEGs), Long image (stacked tall JPEG) via read-only `FileProvider` (`cacheDir/share/`)
- [x] More menu in exact SPEC order (unbuilt blocks hidden): Rename, Save PDF to phone, Print (`DocumentPrintAdapter`), Page size (`A4 / Letter / Auto`), Move to recycle bin
- [x] Full-screen zoomable, swipeable `PageViewerScreen`
- [x] Camera button live in both debug and release builds; saved documents listed on Home

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.02 MB**
- `app-fdroid-release.apk`: **41.70 MB** (CLEAN)

### Block 7 — Home, tags, search by name, recycle bin

**Design checklist (06 Home boards 1–5; 07 Everyday boards 1–8):**
- [x] List & Grid views with remembered switch (`SettingsRepository.setHomeView`), automatic Arabic/Urdu/Kannada Noto font + RTL/LTR direction on document names
- [x] `"ALL DOCS (n) ▾"` filter menu: All docs, Ungrouped, tags A–Z with live counts (excluding recycle bin), Manage tags, Recycle bin
- [x] Sort menu (`Last changed`, `Date created`, `Name A to Z`, remembered via `SettingsRepository.setSortOrder`)
- [x] Select mode (`TAGS · SHARE · DELETE`; Merge & Lock hidden until Blocks 17 & 11) + `⋮` menu (`Rename`, `Tags`, `Share PDF`, `Move to recycle bin` with 5 s Undo bar)
- [x] Live Search by name via FTS4 (`document_search`) + LIKE fallback; cancels prior query on each keystroke; Rename updates search index immediately; locked & deleted docs excluded
- [x] `ManageTagsScreen`: live counts, create, rename, delete tag with confirmation
- [x] `RecycleBinScreen` + daily `TrashPurgeWorker` (30-day retention, amber ≤ 3-day badge, Restore, Delete forever, Empty bin, `SafePaths` only)
- [x] Empty state with green Camera button + Import from Gallery (Photo Picker)

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.09 MB**
- `app-fdroid-release.apk`: **41.77 MB** (CLEAN)

### Block 8 — Reading text and the Text view

**Design checklist (Text view boards 1–7; 05 Document reading banner & Name from page; 06 Home search inside pages):**
- [x] Background `ReadTextWorker` + `OcrCoordinator` (D26 winners: ML Kit Latin / Tesseract 5 `tessdata_fast`), resumable page-by-page, saves `ocr/{pageId}.json` + `pages.ocrText`
- [x] `ReadingOrderFormatter` (LTR/RTL/mixed, broken-line join, `suggestNameFromPage`) + `OcrWordStore`
- [x] Invisible searchable PDF text layer (`PdfBuilder`, `RenderingMode.NEITHER` + bundled TTF fonts)
- [x] `SearchNormalizer` ported + Home full-text FTS4 search with matched snippets (locked docs excluded, S8)
- [x] `TextViewScreen`: `PAGE` headers, `VIEW PAGE`, `EDIT`, script/direction fonts, amber dotted underline on unsure words + Fix Word popup, Find bar (`‹ ›`), `READ IN ▾`, `COPY ALL · SHARE · SAVE AS` (`.txt` / `.docx` via `DocxExporter`)
- [x] `DocumentScreen`: reading-text progress banner, Name-from-page (`USE | ✕`), `More › Text`, `Share › Text`
- [x] Unit tests (`Block8OcrSearchDocxTest`)

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.26 MB**
- `app-fdroid-release.apk`: **41.93 MB** (CLEAN)

### Block 9 — Settings and theme

**Design checklist (Settings boards 1–5 & 10; Home board 7 Light mode):**
- [x] Settings gear at top-left of Home opening Holo Settings home (`SCANNING`, `DOCUMENTS`, `APP`; unbuilt rows hidden)
- [x] Camera & scanning screen (Board 2 + Board 3 Crop choice radio dialog: `Only when unsure`, `After every photo`, `Never`; Auto shutter, Shutter sound, Volume keys, Scanner when Play services available, Auto crop images, Starting filter)
- [x] Text recognition screen (Board 4: whole-feature ON/OFF `HoloSwitch`, 4 offline languages with native Arabic/Urdu/Kannada Noto scripts, Mark words to check, Join broken lines when copying)
- [x] Names & PDF screen (Board 5: Name pattern with live preview, Also save PDF to phone, Page size 8 options, File size, Searchable text, Share as)
- [x] Theme dialog (Board 10: `Dark`, `Light`, `Same as phone`) applied live across Home, Manage tags, Recycle bin, Document, Text view, Settings, and About (Camera & Crop stay black; scanned pages stay white)
- [x] About SMscanner screen (version, AGPL-3.0 licence, Source code, Privacy policy, Open-source licences from `NOTICE`, Send feedback)
- [x] Temporary debug switches removed; no debug-only toggles in release builds
- [x] Unit tests for SettingsRepository round-trip and theme/name formatting (`Block9SettingsThemeTest`)

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.31 MB**
- `app-fdroid-release.apk`: **41.99 MB** (CLEAN)

### Block 10 — Backup and restore

**Design & security checklist (Settings board 7; 07 Everyday boards 17–24; SPEC S1, S2, S9, S15):**
- [x] `docs/backup-format.md` written (format v1 `smscanner-backup`, AES-256-GCM envelope, old `abdulsscanner-backup` v1 mapping)
- [x] `BackupCrypto` (AES-256-GCM, PBKDF2-HMAC-SHA256 ≥ 310,000 iterations, random 16-byte salt + 12-byte nonce, authenticated header AAD, wrong password / 1-byte tamper refused)
- [x] `BackupArchive` writer (temp zip, STORED images, DEFLATED JSON, reopen + verify manifest & entry count)
- [x] `BackupArchive` reader (S1 UUIDv4 IDs & `SafePaths`, S2 known entry names only, ≤ 100,000 entries, ≤ 50 MB JSON, ≤ 200 MB image, total ≤ free − 200 MB)
- [x] `BackupManager` additive restore (skip existing doc IDs, merge tags by name, temp-then-rename files, single DB transaction, rebuild PDFs & thumbnails in background)
- [x] Old Abdul's Scanner (`abdulsscanner-backup` v1) restore with field mapping (`ENHANCED` → `MAGIC_COLOR`, etc.) and identical S1/S2 checks
- [x] `AutoBackupWorker` (weekly SAF folder, keep last 3 matching our name pattern, skip when unchanged, low-battery/storage constraints, failure notification + Home red banner with `FIX`)
- [x] Settings › Backup & restore screen + Automatic backup screen + all 07 dialogs (Password 8+ chars + match + eye, Progress + Cancel, Saved, Restore Summary + "From Abdul's Scanner", Wrong password, Restored)
- [x] Security review `docs/security/block-10.md` + `Block10BackupSecurityTest` passing

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.39 MB**
- `app-fdroid-release.apk`: **42.07 MB** (CLEAN)

### Block 11 — App lock

**Design & security checklist (Settings board 6; 07 Everyday boards 25–30; SPEC S8):**
- [x] `AppLockCrypto`: easy-PIN check (4–8 digits repeated or straight run up/down), PBKDF2-HMAC-SHA256 (≥ 120,000 iterations tuned ~300 ms, 16-byte random salt, constant-time compare), 12-char recovery code (`XXXX-XXXX-XXXX`), exponential lockout after 5 wrong tries (30 s doubling to 1 hour)
- [x] `AppLockStore`: private DataStore saving PIN hash, salt, iterations, recovery hash, failed attempts, and `lockoutUntilMs` (survives app restart; never backed up)
- [x] `BiometricHelper`: Android `BiometricPrompt` (`BIOMETRIC_STRONG`), cancels cleanly back to PIN
- [x] Screens: `AppLockSettingsScreen` (Board 6), `SetPinScreen` + easy-PIN warning (`USE IT | CHANGE`) + mismatch reset, `RecoveryCodeScreen` (`I've written it down`), `LockScreen` + countdown + `FORGOT PIN?`
- [x] `FLAG_SECURE` on `MainActivity` when `lockOn && hideInRecents`
- [x] App-start lock & `relockAfter` (Immediately / 1 min / 5 min) background timer
- [x] Per-document Lock/Unlock in Home `⋮` menu, locked placeholder thumbnail, PIN gate on open/share, mirror copy removed, excluded from search
- [x] About SMscanner honest note: "The lock hides documents inside SMscanner. It does not encrypt the files."
- [x] Unit tests (`Block11AppLockTest`) passing

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.44 MB**
- `app-fdroid-release.apk`: **42.12 MB** (CLEAN)

### Block 12 — New-version notice and in-app update (GitHub version)

**Design & security checklist (Settings boards 8–9; 07 Everyday boards 31–33; SPEC S6, S15):**
- [x] `app/src/github/AndroidManifest.xml` declares `INTERNET` + `REQUEST_INSTALL_PACKAGES` (absent from F-Droid!)
- [x] `UpdateReleaseParser`: parses GitHub releases JSON, skips drafts, respects `includePrereleases`, compares `versionCode`, strips HTML to plain text, validates HTTPS GitHub URLs, parses `SHA256SUMS`
- [x] `UpdateApkVerifier` (S6): verifies SHA-256 against `SHA256SUMS`, `packageName`, signing certificate equality, and `versionCode > installed`; deletes file on any failure
- [x] `FlavorUpdateChecker` (`github` real HTTPS + `fdroid` no-op stub) + `UpdateCheckWorker` daily network-constrained check + notification
- [x] `OnlineUpdatesScreen` (Board 8), New version dialog (Board 9), Downloading dialog (Board 31), Failed check dialog (Board 32), Allow installs dialog (Board 33); hidden on F-Droid
- [x] Security review `docs/security/block-12.md` + `Block12UpdateSecurityTest` passing

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.47 MB**
- `app-fdroid-release.apk`: **42.14 MB** (CLEAN; zero `INTERNET`, zero `REQUEST_INSTALL_PACKAGES`)

### Block 13 — Screenshot card

**Design checklist (Home board 6; 07 Everyday board 14; Settings board 2):**
- [x] Manifest permissions: `READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED`, `READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) in both flavors (SPEC section 9)
- [x] One-time ask card on Home (`ScreenshotAskCard`, 07 board 14): `ALLOW` / `NO THANKS`, never nags after refusal
- [x] `ScreenshotFinder`: queries newest MediaStore screenshot within 10 minutes, ignores dismissed/scanned IDs (rolling cap of 50 persisted in DataStore), observes MediaStore live + refreshes on `ON_RESUME`
- [x] Floating bottom-right `FloatingScreenshotCard` (Home board 6): thumbnail, `"New screenshot"`, `"Tap to scan it"`, `✕` button, tap opens Review directly (nothing copied until tap)
- [x] Settings › Camera & scanning › `SCREENSHOTS` › `Offer new screenshots` switch with Android 14+ selected-photos-only summary
- [x] Unit tests (`Block13ScreenshotCardTest`) passing

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.48 MB**
- `app-fdroid-release.apk`: **42.15 MB** (CLEAN)

### Block 14 — F-Droid version

**Checklist (SPEC Block 14):**
- [x] Step 1 (No Google code): `fdroidReleaseRuntimeClasspath` `FDROID_CLEAN` + APK `classes*.dex` `DEX_SCAN_CLEAN` (zero `gms`, `mlkit`, `firebase`, `play`)
- [x] Step 2 (No self-updates): `fdroidRelease` merged manifest has zero `REQUEST_INSTALL_PACKAGES` and zero `INTERNET`; `FlavorUpdateChecker.isSupported == false`
- [x] Step 3 (Store listing): `fastlane/metadata/android/en-US/` (title, short & full descriptions, 5 screenshots from approved designs, `changelogs/30.txt`)
- [x] Step 4 (Reproducible build): `dependenciesInfo` disabled, `isPreserveFileTimestamps = false`, `isReproducibleFileOrder = true`, `-PfdroidUnsigned=true` supported; verified **byte-for-byte identical** across 2 clean `--no-build-cache` builds (`SHA-256: 2599E431145E05951F30C5B07C7412A95F6FD160339764E9081F65065D6C1A6F`)
- [x] Step 5 (F-Droid metadata): `fdroid/io.github.syedmsidsm.smscanner.yml` and `fdroid/MERGE_REQUEST.md` prepared; `.github/workflows/release.yml` updated to also build and attach `SMscanner-<version>-fdroid.apk`
- [ ] Step 6 (Submit to F-Droid): Owner items O14.1–O14.2 (GitLab account + `fdroiddata` MR) — MR link to be recorded here once opened

**APK sizes (budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.48 MB**
- `app-fdroid-release.apk`: **42.14 MB** (CLEAN & byte-for-byte reproducible)

### Block 15 — Page editor (Edit PDF)

**Block 15.1 checklist (Page editor boards 1–3; SPEC Block 15.1):**
- [x] Editor frame (`PageEditorScreen`): Holo top bar (`Edit PDF`, doc name, Undo, `✓ DONE`, `⋮`), tool-mode `✕ CANCEL | ✓ DONE` bar, pager (`‹ 1 / N ›`), sideways tool strip with green active indicator + right fade
- [x] Pure `PageMarks` model + `PageMarkRenderer` + `EditorUndoStack` (`Block15PageMarksTest` passing: add, move, resize, clamp, delete, undo, JSON round-trip) + dashed green selection box overlay
- [x] 15.1 tools: **Crop** (reuses `CropScreen` on untouched original), **Rotate** (90° clockwise), **Filter** (7 live filter thumbnails + *"Apply to all pages"*), **Adjust** (Brightness & Contrast `-100..+100` sliders + `RESET`), **Retake** (reuses `CameraScreen`)
- [x] Atomic save (`DocumentRepository.applyPageEditorChanges`) + thumbnail regeneration + PDF rebuild (`PdfRebuildWorker`)

**APK sizes (15.1, budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.52 MB**
- `app-fdroid-release.apk`: **42.19 MB** (CLEAN)

**Block 15.2 checklist (Page editor board 4; SPEC Block 15.2):**
- [x] `PAGES` tool in Edit PDF bottom strip opening full-screen `EditorPagesOverlay` (Board 4)
- [x] 3-column grid with multi-select (green border + check badge), smooth finger-anchored drag-to-reorder, dashed `+ Add pages` tile
- [x] Bottom bar: `ROTATE · DUPLICATE · EXTRACT (to a new document) · DELETE` (guards keeping ≥ 1 page), all integrated with Undo + `PageListOps` (`Block15PagesTest` passing)
- [x] Atomic persistence (`DocumentRepository.applyPageEditorChanges` + `extractPagesToNewDocument`)

**APK sizes (15.2, budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.55 MB**
- `app-fdroid-release.apk`: **42.22 MB** (CLEAN)

**Block 15.3 checklist (Page editor boards 5–6; SPEC Block 15.3):**
- [x] `SignatureStore`: transparent PNG rendering + private `filesDir/signatures/` storage capped at 5 saved signatures (`Block15SignTest` passing)
- [x] `EditorSignPanel` (Board 5): saved signatures strip, `+ NEW` tile, Black (`#111111`) / Blue (`#1F3A93`) ink selector with live tinting, drag/resize hint
- [x] `NewSignaturePadOverlay` (Board 6): full-screen white drawing pad with baseline, Black/Blue ink, `CLEAR`, `"Save for next time"` checkbox
- [x] 120 fps live signature overlay in `PageEditorScreen` with dashed green selection box, move, corner resize, `✕` delete, Undo, and reopening later to move again

**APK sizes (15.3, budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.57 MB**
- `app-fdroid-release.apk`: **42.24 MB** (CLEAN)

**Blocks 15.4–15.6 checklist (Page editor boards 7–9; SPEC Blocks 15.4–15.6):**
- [x] **15.4 Text** (`EditorTextPanel`, Board 7): text field with script-aware English/Arabic/Urdu/Kannada font & auto LTR/RTL direction, size slider (`6..36`), 4 ink colours, *"White box behind the text"*, 120 fps drag/resize/delete, `StaticLayout` PDF/JPEG export
- [x] **15.5 Draw** (`EditorDrawPanel`, `EditorAnnotateOps`, Board 8): `PEN · HIGHLIGHTER (see-through) · ERASER` (removes only drawn/highlighted strokes, never touching page/signatures/text/watermark), 4 colours, size slider (`1..20`)
- [x] **15.6 Watermark** (`EditorWatermarkPanel`, `EditorAnnotateOps`, Board 9): text (e.g. `COPY`), strength `%`, `DIAGONAL | STRAIGHT`, *"All pages"* toggle, baked into exported PDFs
- [x] Unit tests (`Block15DrawWatermarkTest`) passing

**APK sizes (15.4–15.6, budget ≤ 80 MB / aim ≤ 60 MB):**
- `app-github-release.apk`: **51.59 MB**
- `app-fdroid-release.apk`: **42.26 MB** (CLEAN)

### Block 16 — Opening and importing files

**Design checklist (07 Everyday screens boards 36–40 & SPEC 17.13):**

- **Board 36 (`Viewer`):**
  - [x] Dedicated exported read-only `FileViewerActivity` for `ACTION_VIEW`, `ACTION_SEND`, `ACTION_SEND_MULTIPLE` (PDF + JPEG/PNG/WebP/HEIC/BMP/GIF)
  - [x] Holo top bar: `<` back + file name title + subtitle (`N pages · size · opened from <app>`) + Find (magnifier) + Share + `⋮` (`Open in another app`, `File details`)
  - [x] Dark canvas (`#111111`) with white page card, pinch-to-zoom, swipe (`HorizontalPager`) between pages
  - [x] Bottom pager `‹ 1 / N ›` (tappable `<`/`>` and tap count to jump to page) + `"Pinch to zoom · swipe for the next page"`
  - [x] Full-width bottom bar: green `+` + `ADD TO SMSCANNER`
- **Board 37 (`ViewerFind`):**
  - [x] Top bar switches to `←` + green-underlined search field + `M of T` match counter + `⌃` / `⌄` previous/next match arrows
  - [x] Amber highlight for matches on the page, SMscanner green `#33D69B` for the active match
  - [x] Works instantly on text PDFs (`PdfBox` `PDFTextStripper`); falls back to offline OCR on scanned PDFs with `"Reading page X of Y…"` progress
  - [x] Hint: `"Matches on this page are marked; the current one is green"`
- **Board 38 (`PdfPassword`):**
  - [x] Holo dialog `"This PDF has a password"`, `"Enter it to open “<file>”."`, password field with show/hide toggle, `CANCEL | OPEN`
  - [x] Wrong password shows `"That password didn't open the PDF."` inline without crashing
- **Board 39 (`CantOpen`):**
  - [x] Holo dialog `"This file couldn't be opened"`, `"“<file>” may be damaged, or it's a kind of file SMscanner doesn't read."`, note `"If it's a damaged PDF, Tools › Repair may be able to fix it."`, `OK` button
  - [x] Handles oversized (> 100 MB), > 500 pages, corrupted PDFs/images, and unsupported MIME types without crashing (S14)
- **Board 40 (`AddedToDocs`):**
  - [x] Copies into Docs via `AddPagesUseCase` (`IMPORT_PDF` or `IMPORT_IMAGES`, preserving `sourceName`, triggering `PdfRebuildWorker` + `ReadTextWorker` if needed)
  - [x] Toast-style Holo bar above bottom bar: `"Added to Docs as “<name>”"` + green `OPEN` button opening `DocumentScreen`
  - [x] Bottom bar switches to muted `✓ ADDED TO SMSCANNER`
- **Camera Import Files:**
  - [x] Camera's `Import Files` picker also accepts `application/pdf` alongside images
- **Security review:** `docs/security/block-16.md` (S1, S5, S14, S15) — closed
- **PDF engine benchmark:** `docs/benchmarks/pdf-viewer-2026-11-29.md` — Android `PdfRenderer` + bundled `PdfBox-Android`
- **APK sizes (`v0.16.0-beta.1`):** `app-github-release.apk` **51.75 MB** / `app-fdroid-release.apk` **42.42 MB** (`FDROID_CLEAN`)

### Block 17 — Tools tab and Merge

**Design checklist (Tools boards 1, 2, 4–9 & SPEC Block 17):**

- **Tools tab (`Main.png`, Board 1):**
  - [x] Same top bar & bottom bar as Home with `TOOLS` lit green + bottom green accent bar + center Camera FAB
  - [x] Sections with green uppercase header + 2 dp green rule, 4 square dark-bordered tiles per row
  - [x] Only built tools appear (`Scan to PDF`, `Merge`, `Edit PDF`); empty sections are hidden
- **Tool search (`Search.png`, Board 2):**
  - [x] Top bar switches to `←` + green-underlined search field + `✕` clear
  - [x] Matches names and synonym keywords (`combine`, `join`, `stitch`, `camera`, `sign`, `watermark`, etc.) with unit tests (`Block17ToolsMergeTest`)
  - [x] Displays match count (`N tools`) and flat rows with green-highlighted match substring + section subtitle
- **Common tool flow (`ChooseSource`, `PickDocs`, `Working`, `Done` — Boards 5, 6, 8, 9):**
  - [x] Source dialog: `"Documents in SMscanner"` / `"PDF files on this phone"` + `CANCEL`
  - [x] Pick in tap order with green order badges (`1`, `2`, `3`), tinted selected rows, page total, `✕ CANCEL | ✓ NEXT`
  - [x] Progress dialog with `"Page X of Y"`, green bar, `%`, `X/Y`, and `CANCEL` (cleanly deletes any partial files)
  - [x] Done dialog: result summary, `"The N originals are still in Docs."`, `SHARE | OPEN` (plus `ADD TO SMSCANNER` for phone-PDF results saved to `Documents/SMscanner`)
- **Merge (`Merge.png`, Board 7):**
  - [x] `ORDER` list with drag handles + `✕` remove, `NEW DOCUMENT` name (`"Merged dd-MM-yyyy"`), `"Keep the originals"` ticked, bottom button `"MERGE · N PAGES"`
  - [x] SMscanner docs merge page records without image re-encoding (preserving quality, marks, and OCR text)
  - [x] Phone PDFs merge via PdfBox-Android keeping their embedded text, with password prompt if locked, saved to `Documents/SMscanner`
- **Home select bar:**
  - [x] `MERGE` button appears in Home's select bar (enabled when 2+ docs selected)
- **APK sizes (`v0.17.0-beta.1`):** `app-github-release.apk` **51.80 MB** / `app-fdroid-release.apk` **42.47 MB** (`FDROID_CLEAN`)

### Block 18 — Organize tools (18.1 to 18.5)

**Design checklist (08 Tool screens boards 1–5 & SPEC Block 18 + 17.14):**

- **18.1 Split (`Main.png`, Board 1):**
  - [x] `DOCUMENT` card + `CHANGE`, `SPLIT` radio modes (`By page ranges`, `Every few pages`, `Every page`), live `RESULT` list with numbered badges
  - [x] Range validation: out-of-range or unreadable turns field red with `"Pages go from 1 to N"` and disables button
  - [x] `"Keep the original"` ticked by default, button `"SPLIT INTO N DOCUMENTS"`, works on SMscanner docs & phone PDFs
- **18.2 Remove pages (`RemovePages.png`, Board 2):**
  - [x] 3-column page grid in select mode, `"Tick the pages to remove. The result is a new document; the original stays."`, button `"REMOVE N PAGES"`
  - [x] Refuses removing every page (`"A document needs at least one page."`), works on SMscanner docs & phone PDFs
- **18.3 Extract pages (`ExtractPages.png`, Board 3):**
  - [x] Same 3-column page grid in select mode, `"Tick the pages to copy into a new document. The original stays as it is."`, button `"EXTRACT N PAGES"`
  - [x] Works on SMscanner docs & phone PDFs
- **18.4 Organize pages (`OrganizePages.png`, Board 4):**
  - [x] `✕ CANCEL | ✓ SAVE` (CANCEL asks `"Discard your changes?"` if edited), 3-column grid with drag-to-reorder, tap-to-select, bottom bar `ROTATE · BLANK PAGE · DUPLICATE · DELETE`
  - [x] Refuses deleting every page, works on SMscanner docs & phone PDFs
- **18.5 Rotate (`Rotate.png`, Board 5):**
  - [x] `DOCUMENT` card + `CHANGE`, `PAGES` (`ALL PAGES` | `CHOSEN PAGES` grid), `TURN` (`LEFT 90°` | `RIGHT 90°` | `180°`), button `"ROTATE N PAGES"`
  - [x] Phone PDFs rotate via page rotation attribute without re-encoding
- **Tools tab & Search:** all 5 tiles (`Split`, `Remove pages`, `Extract pages`, `Organize pages`, `Rotate`) with matching `AllTools.png` icons and synonym search keywords (`Block18OrganizeToolsTest`)
- **APK sizes (`v0.18.0-beta.1`):** `app-github-release.apk` **51.86 MB** / `app-fdroid-release.apk` **42.52 MB** (`FDROID_CLEAN`)

### Block 19 — Scan tools (19.1–19.5)

**Design checklist (SPEC 0.3, step 3 — `docs/design/tools/boards/` Boards 6–11 + `AllTools.html`):**

- **19.1 To text:**
  - [x] Camera mode strip lights up `TO TEXT`, plus **Tools › Scan › To text** opens camera directly in `TO TEXT` mode
  - [x] Capturing a page runs offline OCR immediately and opens Text view (`TEXT` document, copyable/editable/shareable)
- **19.2 QR code (`QrParser`, `QrDecoder`, `QrHistoryStore`, Boards 6–8):**
  - [x] ZXing core `3.5.3` (Apache-2.0, works on both GitHub & F-Droid) wired to live CameraX preview in `QR CODE` mode + **Tools › Scan › QR code**
  - [x] **Scan from a picture**: picking a photo/screenshot in `QR CODE` mode decodes any QR code in the image
  - [x] Safe QR link handling: ONLY `http://`, `https://`, and `www.` become links (`javascript:`, `intent:`, `file:` stay `PlainText`), and links never open without a tap
  - [x] Type-specific result cards (Boards 6–7): Website (`OPEN LINK · COPY · SHARE`), Wi-Fi (SSID, masked/show password, `CONNECT · COPY PASSWORD · COPY`), Phone, Email, SMS, Location, Contact, Plain text
  - [x] Persistent **History** screen (Board 8): newest first (cap 200), delete single item, `CLEAR ALL`
- **19.3 ID card (Board 9):**
  - [x] Camera mode strip lights up `ID CARD` + **Tools › Scan › ID card**
  - [x] Guided 2-shot capture (Front → Back) with Retake front/back
  - [x] Places front and back onto one A4 page at exact ISO ID-1 real-world size (`85.6 × 54 mm`), or separate pages, auto-tagged **`ID Card`**
- **19.4 Book (Board 10):**
  - [x] Camera mode strip lights up `BOOK` + **Tools › Scan › Book**
  - [x] Auto-detects centre fold line with live draggable green split handle, `Left to right` / `Right to left` reading order toggle, and saves cleanly as two separate pages
- **19.5 Collage (Board 11):**
  - [x] **Tools › Scan › Collage** (from existing SMscanner document or phone photos) + **`COLLAGE`** button on Document screen bottom bar
  - [x] 5 layouts (`2 up`, `2 side`, `3 grid`, `4 grid`, `6 grid`), 3 spacing choices (`No gap`, `Small`, `Medium`), and saves as a single A4 page document
- **Tools icons:** All 5 Scan tools (`ID card`, `Book`, `QR code`, `To text`, `Collage`) use exact `AllTools.html` SVG paths via `PathParser`

**Verification (`v0.19.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (88/88 tests including `Block19ScanToolsTest`)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`52.02 MB`)
- `assembleFdroidRelease`: **PASS** (`42.69 MB`, `FDROID_CLEAN=PASS`)
- Owner tested on Samsung Galaxy S24 Ultra and confirmed **"everything works"** (with final ±15° landscape hysteresis + Book EMA smoothing installed).

### Block 20 — Translate (GitHub version)

**Design checklist (SPEC 0.3, step 3 — Tools Board 3, Settings Board 8, 08 Boards 12–14, SPEC 17.14):**

- **Flavor isolation (SPEC 5.4):**
  - [x] `DocumentTranslator` interface in `src/main`; `FlavorTranslator` in `src/github` backed by `com.google.mlkit:translate:17.0.3` (`githubImplementation` only); `FlavorTranslator` in `src/fdroid` returns `isAvailable = false` with zero Google deps
  - [x] **Tools › More › Translate** (exact `#tTranslate` SVG path from `AllTools.html`), **Text view › TRANSLATE**, and **Settings › Online & updates › TRANSLATE** are shown on GitHub and completely hidden on F-Droid
- **Language packs & Settings (Tools Board 3, Settings Board 8):**
  - [x] First-time download confirmation dialog (`Download %1$s?`, ~30 MB once, offline after, `CANCEL | DOWNLOAD`) respecting `Download languages only on Wi-Fi`
  - [x] Settings › Online & updates › **TRANSLATE**: `Languages on this phone` (lists installed packs & approximate MB, tap to download/remove) + `Download languages only on Wi-Fi` checkbox
- **Translate flow & result (08 Boards 12–14):**
  - [x] **Translate to** dialog (Board 12): `English`, `Arabic العربية`, `Urdu اردو`, `Kannada ಕನ್ನಡ` with source language auto-detected and greyed out (`The document is already in …`), `CANCEL | TRANSLATE`
  - [x] **Translating** progress dialog (Board 13): `Page X of N`, green bar, `Source → Target` + `%`, `"Runs on this phone. Nothing is sent anywhere."`, `CANCEL`
  - [x] **Translation result** in `TextViewScreen` (Board 14): new `TEXT` document linked to original (original untouched), title `Translation` + `<Original> · <Target>`, green banner `"Translated from <Source> [via English ]on this phone. It may contain mistakes."` + **`ORIGINAL`** button, plus `COPY ALL · SHARE · SAVE AS` (`.txt`/`.docx`)

**Verification (`v0.20.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (93/93 tests including `Block20TranslateTest`)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.40 MB`)
- `assembleFdroidRelease`: **PASS** (`42.72 MB`, `FDROID_CLEAN=PASS`)
- Owner tested on Samsung Galaxy S24 Ultra and confirmed **"now works"**.

### Block 21 — Convert to PDF (21.1–21.5)

**Design checklist (SPEC 0.3, step 3 — 08 Boards 15–17, `AllTools.html`, SPEC S2/S3/S4):**

- **21.1 Pictures to PDF (Board 15):**
  - [x] **Tools › Convert to PDF › Pictures to PDF** (exact `#tPage` + green `JPG` badge icon)
  - [x] Pick photos from phone (Photo Picker), reorder (`‹` / `›`), add more, remove
  - [x] Page size (`A4`, `Letter`, `Auto`), Margins (`None`, `Small`, `Big`), optional `"Read text (searchable PDF)"` checkbox
  - [x] Saves crisp PDF to `Documents/SMscanner/` and adds to SMscanner with Done dialog (`SHARE | OPEN`)
- **21.2 Word to PDF (Board 16):**
  - [x] **Tools › Convert to PDF › Word to PDF** (`.docx`, exact `#tPage` + green `DOC` badge icon)
  - [x] `SafeOfficeZip` + `DocxToHtml` (S2/S3/S4 hardened: max 100k entries, 50 MB XML / 200 MB image cap, rejects `..`, refuses `<!DOCTYPE`, escapes HTML)
  - [x] Preserves paragraphs, headings, bold/italic/underline/font sizes, lists, tables, embedded images, and Arabic/Urdu RTL direction
  - [x] Off-screen S4-hardened `WebView` (`javaScriptEnabled = false`, `allowFileAccess = false`, `allowContentAccess = false`) → vector PDF
- **21.3 Excel to PDF (Board 16):**
  - [x] **Tools › Convert to PDF › Excel to PDF** (`.xlsx`, exact `#tPage` + green `XLS` badge icon)
  - [x] `XlsxToHtml` sheet list + per-sheet selection chips, `Auto` / `Portrait` / `Landscape` orientation (>6 columns auto-landscape), `"Fit columns to page width"` toggle, cached formula values, RTL support
- **21.4 PowerPoint to PDF (Board 16):**
  - [x] **Tools › Convert to PDF › PowerPoint to PDF** (`.pptx`, exact `#tPage` + green `PPT` badge icon)
  - [x] `PptxToHtml` slide ordering, titles/text boxes, simple tables, embedded pictures, one landscape slide per page
- **21.5 Web page to PDF (Board 17, GitHub only):**
  - [x] **Tools › Convert to PDF › Web page to PDF** (exact `#tPage` + green `HTML` badge icon; hidden on F-Droid so F-Droid keeps zero `INTERNET` permission)
  - [x] Address box (`http://` / `https://` only; `file://`, `content://`, `javascript:` rejected), live preview WebView (`allowFileAccess = false`), `"Include background images"` checkbox, `SAVE PDF`

**Verification (`v0.21.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (100/100 tests including `Block21ConvertToPdfTest` S2/S3/S4, Office converters, F-Droid visibility, and `OcrCoordinator` English/Urdu cross-check)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.46 MB`)
- `assembleFdroidRelease`: **PASS** (`42.79 MB`, `FDROID_CLEAN=PASS`)
- Owner tested on Samsung Galaxy S24 Ultra and confirmed **"now it works"**.

### Block 22 — Convert from PDF (22.1–22.6)

**Design checklist (SPEC 0.3, step 3 — 08 Boards 18–23, `AllTools.html`):**

- **22.1 PDF to JPG (Board 18):**
  - [x] **Tools › Convert from PDF › PDF to JPG** (exact `#tPage` + green `JPG` badge icon)
  - [x] `ALL N PAGES | CHOSEN PAGES`, `Standard` (1654 px, Q82) / `High` (2480 px, Q94), `Gallery` (`Pictures › SMscanner`) / `Share` (`ACTION_SEND_MULTIPLE`)
- **22.2 PDF to Markdown (Board 22):**
  - [x] **Tools › Convert from PDF › PDF to Markdown** (exact `#tPage` + green `MD` badge icon)
  - [x] Infers `#` / `##` headings, bullet & numbered lists, and paragraphs; live monospace `PREVIEW` box + `Pages` selector + UTF-8 `.md` export
- **22.3 PDF to Word (Board 19):**
  - [x] **Tools › Convert from PDF › PDF to Word** (exact `#tPage` + green `DOC` badge icon)
  - [x] Pure-Kotlin `.docx` writer (`Editable text` with headings, lists, simple Word tables, Arabic/Urdu `<w:bidi/>` RTL; `Text over the page picture` with behind-doc JPEG + copyable text)
- **22.4 PDF to Excel (Board 20):**
  - [x] **Tools › Convert from PDF › PDF to Excel** (exact `#tPage` + green `XLS` badge icon)
  - [x] Geometric multi-column table detector from text PDFs and OCR word boxes, live `TABLES FOUND` grid preview, numeric preservation (`t="n"`), one table per `.xlsx` sheet, and `"No tables were found in this PDF."` disabled guard
- **22.5 PDF to PowerPoint (Board 21):**
  - [x] **Tools › Convert from PDF › PDF to PowerPoint** (exact `#tPage` + green `PPT` badge icon)
  - [x] One slide per page with full-slide aspect-fitted JPEG, optional `Add text boxes`, and `16:9 widescreen` / `4:3 standard` slide size
- **22.6 PDF to PDF/A (Board 23):**
  - [x] **Tools › Convert from PDF › PDF to PDF/A** (exact `#tPage` + green `PDF/A` badge icon)
  - [x] `CHECKS` list (`Fonts built in`, `Colour profile`, `No password`, `Level: PDF/A-2b`), builds unencrypted PDF 1.7 with embedded Roboto TrueType subset, ICC v2.4.0 sRGB `OutputIntent`, and valid `pdfaid:part=2` / `conformance=B` XMP metadata

**Verification (`v0.22.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (110/110 tests including `Block22ConvertFromPdfTest` round-trips, ICC/PDF/A-2b validation, OCR language cross-check & hallucination guard, and Home file-type badges)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.56 MB`)
- `assembleFdroidRelease`: **PASS** (`42.87 MB`, `FDROID_CLEAN=PASS`)

### Block 23 — Edit tools (23.1–23.4)

**Design checklist (SPEC 0.3, step 3 — 08 Boards 24–27, `AllTools.html`):**

- **23.1 Page numbers (Board 24):**
  - [x] **Tools › Edit › Page numbers** (`tNumbers` icon), live updating page preview
  - [x] 6 positions (`Top left`, `Top`, `Top right`, `Bottom left`, `Bottom`, `Bottom right`), 3 formats (`1`, `Page 1 of N`, `1 / N`), `Start at`, `Skip the first page`, `Arabic-Indic digits` (`١ ٢ ٣`), `Size` (`8–20 pt`)
- **23.2 Watermark (Board 25):**
  - [x] **Tools › Edit › Watermark** (`tWater` icon), supports batching 1 or several SMscanner docs or phone PDFs at once (`+ ADD`)
  - [x] `TEXT` or `PICTURE` (Photo Picker + adjustable picture size `20–90%`), `Strength` (`5–60%`), `DIAGONAL` or `STRAIGHT`, `Pages` (`All pages` or chosen page ranges), live preview
- **23.3 Crop pages (Board 26):**
  - [x] **Tools › Edit › Crop pages** (`tCrop` icon), `✕ CANCEL | ✓ CROP` bar, darkened exterior with 8 draggable green handles + interior drag, `‹ 1 / N ›` pager, `ALL PAGES | THIS PAGE`, `RESET`
  - [x] Lossless PDF `CropBox` editing (no re-encoding, honors `/Rotate`)
- **23.4 Forms (Board 27):**
  - [x] **Tools › Edit › Forms** (`tForms` icon), `✕ CANCEL | ✓ SAVE` bar, inspects AcroForm fields (`TEXT`, `CHECKBOX`, `RADIO`, `CHOICE`)
  - [x] Highlighted tappable fields on page, `FIELD X OF Y` editor with `‹ ›` navigation, `Flatten when saving` checkbox, and `"This PDF has no form fields. To write on it, use Edit PDF › Text."` empty guard

**Verification (`v0.23.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (115/115 tests including `Block23EditToolsTest` PdfBox round-trips for all 4 tools)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.65 MB`)
- `assembleFdroidRelease`: **PASS** (`42.97 MB`, `FDROID_CLEAN=PASS`)

### Block 24 — Optimize tools (24.1–24.3)

**Design checklist (SPEC 0.3, step 3 — 08 Boards 28–31, `AllTools.html`):**

- **24.1 Compress (Board 28):**
  - [x] **Tools › Optimize › Compress** (`tCompress` icon) and **Document › More › Compress** (SPEC line 1160)
  - [x] Chosen file header (`name · pages · size`), 4 radio presets (`Smallest`, `Balanced`, `Under 5 MB`, `Under 2 MB`) with real image-based estimated sizes, live progress with Cancel, Share & Open
  - [x] Re-encodes embedded `PDImageXObject` pictures while keeping vector text sharp, iterative quality→resolution target ladder for 5 MB / 2 MB targets, never larger than original
- **24.2 Repair (Boards 29–30):**
  - [x] **Tools › Optimize › Repair** (`tRepair` icon), accepts damaged PDFs via raw copy without pre-validation failure, explains what Repair does without touching the damaged original
  - [x] 3-stage lenient recovery: lenient PdfBox rebuild → Android `PdfRenderer` raster rescue → raw embedded JPEG salvage
  - [x] **Repaired** dialog (Board 30) showing recovered count, unrecoverable page numbers (if any), and `SHARE | OPEN`; clear failure dialog when nothing is recoverable
- **24.3 Make searchable (Board 31):**
  - [x] **Tools › Optimize › Make searchable** (`tOcr` icon), chosen file header, selectable `LANGUAGES` checklist (`English`, `Arabic العربية`, `Urdu اردو`, `Kannada ಕನ್ನಡ`) seeded from Settings, `Note: Pages that already have text are skipped`
  - [x] Offline OCR via `OcrCoordinator` with invisible `RenderingMode.NEITHER` word-positioned text layer honoring `cropBox` & `/Rotate`; reports newly OCR'd vs skipped pages

**Verification (`v0.24.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (120/120 tests including `Block24OptimizeToolsTest` for `PdfCompressEngine`, `PdfRepairEngine`, `MakeSearchableEngine`, `ToolCatalog`, and `OcrCoordinator` hallucination guard)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.71 MB`)
- `assembleFdroidRelease`: **PASS** (`43.03 MB`, `FDROID_CLEAN=PASS`)

### Block 25 — Security tools (25.1–25.5)

**Design checklist (SPEC 0.3, step 3 — 08 Boards 32–36, Page Editor Boards 5–6, `AllTools.html`):**

- **25.1 Sign (Page Editor Boards 5–6):**
  - [x] **Tools › Security › Sign** (`tSign` icon), picks a phone PDF or SMscanner doc without importing first, reuses Block 15.3 `EditorSignPanel` & `NewSignaturePadOverlay` (up to 5 saved signatures, Black/Blue ink, drag/resize/delete per page)
  - [x] Stamps transparent tinted signature PNGs onto PDF via `PdfSignEngine` preserving vector text & honoring crop/rotation; saves signed copy
- **25.2 Protect (Board 32):**
  - [x] **Tools › Security › Protect** (`tProtect` icon), `DOCUMENT`, `PASSWORD` (min 6 chars, typed twice, eye toggle), `ALSO` (`Block printing`, `Block copying text` ticked by default), amber warning note, lock button `PROTECT PDF`
  - [x] AES-256 encryption via PdfBox with distinct random owner password when restrictions are enabled; password is never stored or logged
- **25.3 Unlock (Board 33):**
  - [x] **Tools › Security › Unlock** (`tUnlock` icon), raw PDF picker accepting encrypted PDFs, locked-page icon row, `Current password` with eye toggle, exact wrong-password error `"That password didn't open the PDF."`, `REMOVE PASSWORD` saving password-free copy
- **25.4 Redact (Boards 34–35):**
  - [x] **Tools › Security › Redact** (`tRedact` icon), `✕ CANCEL | ✓ REDACT` bar, amber warning banner, `MARK TEXT` (whole-word snap) and `DRAW BOX` tabs, selectable black boxes with 4 green corner resize handles + `✕` delete, page swipe/arrows, Board 35 `"Remove N areas for good?"` confirmation dialog
  - [x] Truly destructive redaction: rasterises redacted pages at 2200 px, burns solid black boxes into pixels, replaces PDF page with raster-only copy, re-embeds only non-redacted words (zero redacted text/bytes survive)
- **25.5 Compare (Board 36):**
  - [x] **Tools › Security › Compare** (`tCompare` icon), pick any 2 SMscanner docs or phone PDFs, side-by-side page previews with Amber (changed) / Red (removed) / Green (added) highlight overlays, legend, `N CHANGES ON THIS PAGE | M in total`, numbered change list, `< PREVIOUS | NEXT CHANGE >`

**Verification (`v0.25.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (125/125 tests including `Block25SecurityToolsTest` covering Sign, AES-256 Protect + permissions + Unlock, destructive Redact byte/text verification, Compare LCS diff, and `ToolCatalog`)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.79 MB`)
- `assembleFdroidRelease`: **PASS** (`43.11 MB`, `FDROID_CLEAN=PASS`)

### Block 26 — Copy to Google Drive (GitHub version)

**Design checklist (SPEC 0.3, step 3 — Settings Boards 7–8, 07 Boards 34–35, section 17.13):**

- **Settings › Backup & restore › GOOGLE DRIVE (Settings Board 7, GitHub flavor only):**
  - [x] Hidden completely in F-Droid flavor (`DriveCopy.isSupported == false`)
  - [x] `GOOGLE DRIVE` section between `BACK UP` and `RESTORE`: `Copy to Google Drive` switch, `Google account` row (display email or `"Not signed in"`), `Upload only on Wi-Fi` checkbox (all Drive backups preserved without pruning per owner request), and live `Last Drive backup` row showing date, time, size, **Success** / **Failed** / **Backing up…** / **Waiting for Wi-Fi…** status, plus one-tap **BACK UP NOW**
- **Settings › Online & updates › BACKUP (Settings Board 8, GitHub flavor only):**
  - [x] `BACKUP` section between `UPDATES` and `TRANSLATE`: `Copy to Google Drive` row showing status/email/last backup result and jumping to Backup & restore
- **Everyday dialogs & Home banner (07 Boards 34–35 & section 17.13):**
  - [x] Turning ON shows Board 34 `"Copy backups to Google Drive"` explanation dialog (`CANCEL | SIGN IN`) -> opens Google Identity Services account picker & `drive.file`-only consent screen
  - [x] Turning OFF shows Board 35 `"Stop copying to Google Drive?"` dialog (`CANCEL | STOP`) -> cancels uploads, revokes token server-side at Google & clears Play services cache, signs out, leaves existing Drive files untouched
  - [x] Home red banner `"Copy to Google Drive failed. Tap to try again."` shown after 3 failures (or revoked auth), tapping retries upload
- **Backend & security (S10, S15):**
  - [x] Pure-HTTPS `DriveRestClient` (strict `www.googleapis.com` / `oauth2.googleapis.com` allowlist), 2 MB chunked resumable upload surviving network drops via `308 Resume Incomplete` offset recovery, `"SMscanner"` folder creation/reuse, clear HTTP 403 quota/disabled-API diagnostics
  - [x] Fixed `BackupManager.snapshotLibrary()` empty-path crash for text-only pages and direct `file://` staging
  - [x] Static GitHub Pages homepage & privacy policy (`docs/index.html`, `docs/privacy.html`) for O26.1
  - [x] S15 security review documented in [`docs/security/block-26.md`](security/block-26.md)

**Verification (`v0.26.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (129/129 tests on both flavors including `Block26GoogleDriveTest` live HTTP resumable drop-recovery, folder creation, regex-safe pruning, 403 quota/disabled-API diagnostics, and HTTPS/scope guards)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.87 MB`)
- `assembleFdroidRelease`: **PASS** (`43.14 MB`, `FDROID_CLEAN=PASS`)

### Block 27 — Workflows

**Design checklist (SPEC 0.3, step 3 — 08 Boards 37–43, AllTools AUTOMATE section, section 17.14):**

- **Tools › AUTOMATE › Workflows (`AllTools.html` `#tFlow` icon):**
  - [x] `AUTOMATE` section at bottom of Tools tab with `Workflows` tile (`#tFlow` icon), searchable by synonyms (`workflow`, `automate`, `chain`, `macro`, `batch`, `routine`)
- **Board 37 — Workflows list:**
  - [x] `READY-MADE` section: **Email-ready** (`Make searchable → Compress (under 5 MB)`), **Office copy** (`Page numbers → Watermark "COPY" → Protect`), **Receipt** (`Magic Color → Make searchable → Tag "Receipts" → Name with the date`), **Read in English** (`To text → Translate to English → Save as Word`, GitHub flavor only; hidden on F-Droid)
  - [x] `YOUR WORKFLOWS` section showing user-created custom workflows
  - [x] `▶` button on every row runs the workflow after picking 1+ documents; tapping a row opens Edit (ready-made workflows save as a copy and cannot be deleted; custom workflows can be edited or deleted)
  - [x] Hint note `"Tap a workflow to see or change its steps. ▶ runs it on the documents you pick."` + bottom green **`+ NEW WORKFLOW`** button
  - [x] No timers or watched folders — workflows run only when tapped
- **Board 38 — Edit a workflow:**
  - [x] Top bar `CANCEL | SAVE` (or `SAVE COPY` when opened from a ready-made workflow)
  - [x] Editable `Name` field + `STEPS` header with `N of 5` count
  - [x] Drag-to-reorder grip handle on each step + `⋮` step menu (`Options`, `Move up`, `Move down`, `Remove`)
  - [x] `+ Add a step` row (up to 5 steps) + `"Steps run from top to bottom. Drag the grip to reorder. The result is a new document; the originals stay."` note + `DELETE WORKFLOW` action for custom workflows
- **Board 39 — Add a step:**
  - [x] Lists built workflow steps (`Make searchable`, `Compress`, `Page numbers`, `Watermark`, `Rotate`, `Magic Color / Filter`, `Merge`, `Protect`, `Tag`, `Name`, `To text`, `Translate` [GitHub only], `Save as Word`)
- **Board 40 — Step options:**
  - [x] Configurable options dialog per step saved in `workflows.stepsJson` (e.g., Compress presets, Watermark text/strength/diagonal, Page numbers position/format/skip-first/Arabic-Indic, Rotate angle, Filter choice, OCR languages, Tag name, Name pattern, Translate target language, Protect printing/copying restrictions — password NEVER stored!)
- **Board 41 — Running a workflow:**
  - [x] Picks 1+ documents (and prompts for Protect password right before running if workflow includes `Protect`)
  - [x] Progress dialog showing workflow name, `Step X of Y · <Step name>`, `Document A of B`, progress bar & `%`, and `CANCEL` (clean rollback leaving zero half-made files)
- **Board 42 — Workflow done:**
  - [x] Summary of created document(s), size, password note if protected, `"The originals are still in Docs."`, and `SHARE | OPEN` buttons
- **Board 43 — A step couldn't finish:**
  - [x] Stops immediately with zero partial outputs saved; dialog titles `"Step N couldn't finish"` and explains which step failed and why in plain English

**Verification (`v0.27.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (135/135 tests on both flavors including `Block27WorkflowsTest` covering ready-made UUID v4/F-Droid filtering, repository CRUD, end-to-end 3-step PDF chain, missing Protect password failure reporting, cancellation rollback, and `ToolCatalog`)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.95 MB`)
- `assembleFdroidRelease`: **PASS** (`43.21 MB`, `FDROID_CLEAN=PASS`)

### Block 28 — Version 1.0

**Checklist (SPEC Block 28 steps 0–7 + owner's saved-signature delete request):**

- [x] **Saved signature delete:** red `✕` badge + confirmation dialog on saved signatures in both **Edit PDF › Sign** (`PageEditorScreen`) and **Tools › Security › Sign** (`SecurityToolScreens`) via S1-contained `SignatureStore.deleteSaved()`
- [x] **Step 1 — Full test list:** combined all owner tests (Blocks 0–28) into [`docs/TEST-1.0.md`](TEST-1.0.md)
- [x] **Step 2 — Budgets (SPEC 11.6):**
  - GitHub release APK (both ARM ABIs + 4 OCR languages): **`64.95 MB`** (budget ≤ 80 MB — **PASS**)
  - F-Droid release APK (`FDROID_CLEAN`): **`43.22 MB`** (zero Google deps, zero `INTERNET`, zero `REQUEST_INSTALL_PACKAGES` — **PASS**)
  - Reading text (1 A4 page): **0.11–1.2 s** measured in Block 1 benchmark (budget ≤ 6 s — **PASS**)
  - Live page-edge detection: **14.4 ms/frame** measured in Block 3 benchmark (**PASS**)
  - Memory (100+ page doc): 150-page + 10-page merge & 300-doc / 449-page backup verified without OOM (**PASS**)
  - Cold start to Home (S24 Ultra, 3-run `am start -W` average): **`0.20 s`** (`178–233 ms`) on R8 release / **`1.52 s`** (`1487–1565 ms`) unoptimized debug (budget ≤ 1.5 s — **PASS**)
  - Second device (**Samsung Galaxy Tab S7 FE**, `SM-T733`, Android 14, `3.3 GB` usable RAM): installed `v1.0.0-beta.1` cleanly; unoptimized debug cold start **`1.53 s`** (warm **`1.09 s`**) — ready for owner testing
- [x] **Step 3 — Big-library test:** `Block28ReleaseReadinessTest` builds 300 documents (one with 150 pages = 449 pages total), verifies `SearchNormalizer` query, full `BackupArchive` write + inspect round-trip, and 160-page PdfBox merge with zero OOM
- [x] **Step 4 — Accessibility pass:** verified WCAG AA contrast ratios (`≥ 4.5:1`) in both Dark and Light Holo themes (`Block28ReleaseReadinessTest`), added TalkBack `contentDescription` labels & 48 dp touch targets on Sign and Workflows controls
- [x] **Step 5 — Final security review (S15):** whole-app S1–S15 review documented in [`docs/security/1.0.md`](security/1.0.md); fixed F1 (`android:usesCleartextTraffic="false"` for API 26–27), F2 (scrubbed raw exception messages from 11 `Log.e` calls per S12), and F3 (S1 canonical path containment in `SignatureStore.deleteSaved`)
- [x] **Step 6 — F-Droid & Fastlane metadata:** updated `fastlane/metadata/android/en-US/full_description.txt`, added `changelogs/64.txt` & `65.txt`, updated `fdroid/io.github.syedmsidsm.smscanner.yml` to `1.0.0` (`versionCode=65`)

**Verification (`v1.0.0`):**
- `testGithubDebugUnitTest` + `testFdroidDebugUnitTest`: **PASS** (139/139 tests on both flavors including `Block28ReleaseReadinessTest`)
- `lintGithubRelease` + `lintFdroidRelease`: **PASS** (0 errors)
- `assembleGithubRelease`: **PASS** (`64.95 MB`)
- `assembleFdroidRelease`: **PASS** (`43.22 MB`, `FDROID_CLEAN=PASS`)

## Log

| Date | What happened |
| --- | --- |
| 2026-11-27 | Designs approved. SPEC.md 1.0 written and pushed. Waiting to start Block 0. |
| 2026-11-27 | SPEC.md 1.1: all 12 designs exported into `docs/design/` (84 boards as pictures and exact HTML, sources, notes); AGENTS.md and GEMINI.md added so any AI agent can build from the repository. |
| 2026-11-27 | SPEC.md 1.2: every remaining screen designed: 07 Everyday screens (40 boards) and 08 Tool screens (43 boards), **waiting for the owner's approval** (SPEC 3.2, Q8). Old-app reusable pieces copied into `docs/reference/old-app/`. |
| 2026-11-27 | The owner approved designs 07 and 08 ("Ok I approve"). SPEC.md 1.3: every note from every design copied into SPEC section 17; the easy-PIN warning (S8, Block 11) and the Split range check (Block 18.1) written into their blocks with owner tests. Every board detail missing from the blocks added (camera menus and hints, crop details, Review details, the Document More menu including Print, name from the page, auto shutter timing 0.8 s / 2%). Settings › Camera & scanning gains "Auto crop images" to match the approved camera panel (Settings canvas v14). All designs are now approved. |
| 2026-11-27 | Started Block 0 (`block-00-foundation`). Added Block 0 design checklist to PROGRESS.md. Waiting for owner identity confirmation (step 1) and owner items (O0.1–O0.5). |
| 2026-11-27 | Completed Block 0 steps 1–13: repo basics, newest stable versions, Gradle project (github/fdroid), SHA-256 dependency verification, CI workflows, Room DB v1, DataStore settings, Holo kit + Look book, bundled Roboto & Noto fonts, D2 adaptive/monochrome icon, opening animation, 3 welcome pages, empty Home, and opt-in crash report dialog. All local checks, lint, and R8 release builds passed (2.23 MB APK). Ready for PR and owner items O0.3–O0.4 before tagging `v0.00.0-beta.1`. |
| 2026-11-27 | Closed Block 0 (`v0.00.0`). Owner tested `v0.00.0-beta.1` ("all work") and `v0.00.0-beta.2` in-place upgrade on Samsung Galaxy S24 Ultra (Android 17), confirmed "Block 0 is ok". Merged `block-00-foundation` into `main` and tagged `v0.00.0`. Waiting for owner to say when to start Block 1. |
| 2026-11-27 | Started Block 1 (`block-01-ocr-benchmark`). Added Block 1 checklist to PROGRESS.md. |
| 2026-11-28 | Closed Block 1 (`v0.01.0`). Measured Tesseract 5 `fast`/`best`, ML Kit Latin, and PaddleOCR PP-OCRv5 ONNX on Samsung Galaxy S24 Ultra; recorded winners in SPEC D26; removed losing engines; bundled `tessdata_fast` (10.06 MB). Owner confirmed "green and block 1 is ok". Merged `block-01-ocr-benchmark` into `main` and tagged `v0.01.0`. Waiting for owner to say when to start Block 2. |
| 2026-11-28 | Completed Block 2 (`block-02-camera`) implementation and checks: CameraX 1.7.0, ExifInterface 1.4.2, upright EXIF saving in all 4 orientations, 5-icon OKEN top bar + menus, live brightness/glare/blur hints + `CaptureGuidance`, persistent `ScanSessionStore` + unfinished-scan & discard dialogs, Photo Picker / Import Files, camera permission screen, and debug-only Home Camera FAB + Session Photos viewer. All tests, lint, R8 release builds (39.51 MB GitHub / 20.75 MB F-Droid), and F-Droid dependency check passed. Tagged `v0.02.0-beta.1` and installed debug APK on S24 Ultra for owner testing. |
| 2026-11-28 | Closed Block 2 (`v0.02.0`). Fixed `Import Files` to use Android Files picker (`OpenMultipleDocuments`), upgraded top-bar icons to crisp 24–26 dp vector icons, restored `🖼`/`📁` import icons, and centered the shutter button. Owner confirmed "block 2 ok" on Samsung Galaxy S24 Ultra. Merged `block-02-camera` into `main` and tagged `v0.02.0`. Waiting for owner to say when to start Block 3. |
| 2026-11-28 | Completed Block 3 (`block-03-page-edges`) implementation, S24 Ultra 7/7 golden edge benchmark (0.48% avg corner error, 14.4 ms/frame live), live smoothed green outline, 0.8 s auto-shutter progress ring, page-change anti-duplicate gate, and saved edge overlays. Enabled compressed `jniLibs` (`useLegacyPackaging = true`): GitHub APK 40.88 MB / F-Droid 31.61 MB (CLEAN). Installed `v0.03.0-beta.1` debug APK on S24 Ultra for owner testing. |
| 2026-11-28 | Closed Block 3 (`v0.03.0`). Upgraded live edge detection to hybrid DocAligner LCNet100 (Apache-2.0, 4.55 MB, dim-light auto-gain lift, running inside OpenCV 4.14.0 DNN) + high-confidence OpenCV fallback (14/14 passed across normal and 35% dark-room scenes, 0 false positives on empty rooms), plus Google ML Kit Document Scanner 16.0.0 wired behind `GoogleScanner` (GitHub flavor only, F-Droid CLEAN). Owner approved ("ok lets start block 4"). Merged `block-03-page-edges` into `main`, tagged `v0.03.0`, and started Block 4 (`block-04-crop`). |
| 2026-11-28 | Closed Block 4 (`v0.04.0`). Built `CropGeometry` + `CropGeometryTest`, `PerspectiveWarper` (OpenCV `warpPerspective` keeping originals untouched), full-screen `CropScreen` (8 handles, 2.6× magnifier, `systemGestureExclusion`, snap-on-release, live red crossing guard, Auto Crop/Retake/Continue, Discard dialog), and wired all 3 `Crop screen after a photo` modes. Owner verified on Samsung Galaxy S24 Ultra ("now it works fine"). Merged `block-04-crop` into `main` and tagged `v0.04.0`. Waiting for owner to say when to start Block 5. |
| 2026-11-28 | Closed Block 5 (`v0.05.0`). Ported all 7 filters (`Filters.kt` + `FiltersTest` + `RenderPipeline`), built OKEN/Holo `ReviewScreen` (smooth `HorizontalPager` slide, editable doc name, fast `✓ DONE` save, corner Bin + 5 s Undo bar, blurry warning, Arrange pages, `Apply to all pages`, live 7-filter strip, 24 dp bottom icons, non-destructive Retake), and stabilized the live camera green outline (main-thread dispatch, deadband, 1-frame outlier guard). Owner verified on Samsung Galaxy S24 Ultra ("now its working fine"). Merged `block-05-review-filters` into `main` and tagged `v0.05.0`. Waiting for owner to say when to start Block 6. |
| 2026-11-28 | Closed Block 6 (`v0.06.0`). Built atomic `AddPagesUseCase` + Room DAOs + `FileStore` + `MirrorStore`, PdfBox-Android 2.0.27.0 `PdfBuilder` + `PdfRebuildWorker` (8 standard page sizes), `LongImageBuilder`, `DocumentPrintAdapter`, Holo `DocumentScreen` (drag-to-reorder, Select mode, Share sheet via read-only `FileProvider`, EDIT-back-to-Review, More menu, 5 s Undo), `PageViewerScreen`, switched default filter to Original, fixed OOM on uncropped shots + `CameraScreen` `rememberSaveable` session preservation + `discardAllSessions()`, and made Camera + saved documents live on Home. Owner verified on Samsung Galaxy S24 Ultra ("ok now everything works fine"). Merged `block-06-saving-document` into `main` and tagged `v0.06.0`. Waiting for owner to say when to start Block 7. |
| 2026-11-28 | Closed Block 7 (`v0.07.0`). Built full Holo `HomeScreen` (List/Grid remembered, `ALL DOCS (n) ▾` tag filter + counts, Sort remembered, Select mode, `⋮` menu + 5 s Undo, Arabic/Urdu/Kannada script rendering, FTS4 live search by name, Gallery import on Empty state), `ManageTagsScreen`, `RecycleBinScreen`, and daily 30-day `TrashPurgeWorker`. Also improved book-cover edge detection, live-quad Auto Crop fallback, smooth `TextureView` + 120–160 ms exit transition, and background CameraX + DocAligner singleton pre-warming. Owner verified on Samsung Galaxy S24 Ultra ("ok it works fine now"). Merged `block-07-home-tags-search-bin` into `main` and tagged `v0.07.0`. Waiting for owner to say when to start Block 8. |
| 2026-11-29 | Closed Block 8 (`v0.08.0`). Built background offline OCR (`ReadTextWorker` + `OcrCoordinator` with ML Kit Latin / Tesseract 5 `tessdata_fast`), top-to-bottom block reading order & noise filtering (`ReadingOrderFormatter`), invisible searchable PDF text layer (`PdfBuilder`), normalized FTS4 + LIKE search across document names and page text with snippets on Home, Holo `TextViewScreen` (`VIEW PAGE`, opt-in `LENS` handwriting helper with clipboard auto-save on return, prominent `EDIT`, unsure-word underlines + Fix popup, Find with `‹ ›` auto-scroll, `READ IN…`, `COPY ALL · SHARE · SAVE AS` `.txt`/`.docx`), and reading-text status + Name-from-page (`USE | ✕`) on Review and Document screens. Owner verified on Samsung Galaxy S24 Ultra ("ok everything works fine"). Merged `block-08-ocr-text-view` into `main` and tagged `v0.08.0`. Waiting for owner to say when to start Block 9. |
| 2026-11-29 | Closed Block 9 (`v0.09.0`). Built Holo Settings screens (`SettingsHomeScreen`, `CameraSettingsScreen`, `ReadingSettingsScreen`, `DocumentsSettingsScreen`, `AboutScreen`) opened from the Home top-left gear icon, wired all DataStore setters + unit tests (`Block9SettingsThemeTest`), and applied Dark / Light / Same as phone Holo themes live across Home, Manage tags, Recycle bin, Document, Text view, Settings, and About (Camera & Crop stay black; scanned pages stay white). All tests, release lint, and R8 release builds passed (51.31 MB GitHub / 41.99 MB F-Droid CLEAN). Owner verified all 7 items on Samsung Galaxy S24 Ultra. Merged `block-09-settings-theme` into `main` and tagged `v0.09.0`. Waiting for owner to say when to start Block 10. |
| 2026-11-29 | Closed Block 10 (`v0.10.0`). Built `.smbackup` Format v1 (`docs/backup-format.md`), AES-256-GCM streaming encryption (`BackupCrypto`, PBKDF2-HMAC-SHA256 ≥ 310,000 iterations, AAD header), S1/S2 hardened `BackupArchive` + legacy Abdul's Scanner import, additive `BackupManager`, weekly `AutoBackupWorker` with configurable Day, Time picker, Keep count (`1/3/5/10/All`), failure notification + Home red banner, Holo `BackupScreens`, `Block10BackupSecurityTest`, and S15 security review (`docs/security/block-10.md`). Owner verified on Samsung Galaxy S24 Ultra ("ok everything works"). Merged `block-10-backup-restore` into `main` and tagged `v0.10.0`. Waiting for owner to say when to start Block 11. |
| 2026-11-29 | Closed Block 11 (`v0.11.0`). Built App lock (`AppLockCrypto`, `AppLockStore`, `BiometricHelper`, `AppLockScreens`, `Block11AppLockTest`): 4–8 digit PIN with S8 easy-PIN warning (`USE IT | CHANGE`), PBKDF2-HMAC-SHA256 (≥ 120,000 iterations tuned ~300 ms), 12-char recovery code, persistent exponential lock-out (30 s doubling up to 1 h), `BiometricPrompt` (`BIOMETRIC_STRONG`) fingerprint unlock, `Lock again after`, `FLAG_SECURE`, per-document Lock/Unlock with top-right black lock badge on Home (List + Grid), search exclusion, mirror removal, and honest About note. Owner verified on Samsung Galaxy S24 Ultra ("works"). Merged `block-11-app-lock` into `main` and tagged `v0.11.0`. Waiting for owner to say when to start Block 12. |
| 2026-11-29 | Closed Block 12 (`v0.12.0`). Built GitHub-flavor-only new-version notice and in-app update (`UpdateCheckWorker`, `UpdateReleaseParser`, `FlavorUpdateChecker`, `UpdateApkVerifier`, `OnlineUpdatesScreen`, `Block12UpdateSecurityTest`, `docs/security/block-12.md`) with 4-point S6 verification (SHA-256 against `SHA256SUMS`, package name, signing cert equality, strictly higher `versionCode`, delete on failure) and zero `INTERNET`/`REQUEST_INSTALL_PACKAGES` on F-Droid (51.47 MB GitHub / 42.14 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works"). Merged `block-12-in-app-update` into `main` and tagged `v0.12.0`. Waiting for owner to say when to start Block 13. |
| 2026-11-29 | Closed Block 13 (`v0.13.0`). Built one-time Home screenshot ask card (`ALLOW`/`NO THANKS`), `ScreenshotFinder` + live MediaStore observer (10-minute window, 50-ID persistent dismissal cap), floating bottom-right **"New screenshot · Tap to scan it"** card opening Review directly, and **Settings › Camera & scanning › SCREENSHOTS › Offer new screenshots** with Android 14+ selected-photos-only summary (`Block13ScreenshotCardTest`, 51.48 MB GitHub / 42.15 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works fine"). Merged `block-13-screenshot-card` into `main` and tagged `v0.13.0`. Waiting for owner to say when to start Block 14. |
| 2026-11-29 | Closed Block 14 (`v0.14.0`). Verified clean F-Droid build (`FDROID_CLEAN` deps, `DEX_SCAN_CLEAN` APK, zero `INTERNET`/`REQUEST_INSTALL_PACKAGES`, 42.14 MB), byte-for-byte reproducible unsigned builds (`dependenciesInfo` disabled, deterministic archive order, `-PfdroidUnsigned=true`), updated `release.yml` to attach both GitHub & F-Droid APKs, added approved Fastlane store listing (`fastlane/metadata/android/en-US/`), and prepared F-Droid submission files (`fdroid/io.github.syedmsidsm.smscanner.yml`, `fdroid/MERGE_REQUEST.md`). Owner verified on Samsung Galaxy S24 Ultra ("1)its gone 2)i approvw 3)its good"). Merged `block-14-fdroid` into `main` and tagged `v0.14.0`. Waiting for owner to say when to start Block 15 (F-Droid GitLab review continues in parallel per SPEC). |
| 2026-11-29 | Closed Block 15.1 (`v0.15.1`). Built **Edit PDF** (`PageEditorScreen`) with smooth `HorizontalPager` swipe, `PageMarks` model + `PageMarkRenderer` + `EditorUndoStack` (`Block15PageMarksTest`), Crop, Rotate, Filter (7 live thumbnails + Apply to all), real-time GPU Adjust (Brightness, Contrast, Saturation, Warmth + `AUTO` + `RESET`), in-place Retake with temp-session cleanup, and smooth finger-anchored spring drag-to-reorder on DocumentScreen (51.53 MB GitHub / 42.20 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("ok now everything works"). Merged `block-15-1-page-editor` into `main` and tagged `v0.15.1`. Waiting for owner to say when to start Block 15.2 (Pages). |
| 2026-11-29 | Closed Block 15.2 (`v0.15.2`). Built **Pages** view inside Edit PDF (`EditorPagesOverlay`, Board 4): 3-column grid, multi-select, smooth finger-anchored drag-to-reorder, dashed `+ Add pages` tile, and bottom bar `ROTATE · DUPLICATE · EXTRACT (to a new document) · DELETE` with Undo (`PageListOps`, `Block15PagesTest`, 51.55 MB GitHub / 42.22 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works fine"). Merged `block-15-2-pages` into `main` and tagged `v0.15.2`. Waiting for owner to say when to start Block 15.3 (Sign). |
| 2026-11-29 | Closed Block 15.3 (`v0.15.3`). Built **Sign** inside Edit PDF (`EditorSignPanel`, `NewSignaturePadOverlay`, `SignatureStore`, Boards 5–6): transparent PNG saving (up to 5 saved signatures), Black/Blue live ink tinting, 120 fps move/resize/delete overlay, Undo, and reopening later to edit again (`Block15SignTest`, 51.57 MB GitHub / 42.24 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("works fine"). Merged `block-15-3-sign` into `main` and tagged `v0.15.3`. Waiting for owner to say when to start Block 15.4 (Text). |
| 2026-11-29 | Closed Block 15 (`v0.15.6`). Built **Text**, **Draw**, and **Watermark** inside Edit PDF (`EditorAnnotateOps`, `EditorAnnotateUi`, `StaticLayout` PDF/JPEG export, `Block15DrawWatermarkTest`): auto LTR/RTL & script font, non-clipping live corner text scaling, full-spectrum HSV colour gradient bar across Text, Pen, and Highlighter, Eraser restricted to drawn/highlighted strokes, diagonal/straight Watermark across all pages, and sequential 4 GB R8 builds with 30-min timeout in `release.yml` (51.59 MB GitHub / 42.26 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("ok everything works fine"). Merged `block-15-4-text-draw-watermark` into `main` and tagged `v0.15.6`. Waiting for owner to say when to start Block 16. |
| 2026-11-29 | Closed Block 16 (`v0.16.0`). Built **Opening and importing files** (`FileViewerActivity`, `FileViewerScreen`, `ExternalFileSession`, `IncomingFileValidator`, `Block16ImportViewerTest`, `docs/benchmarks/pdf-viewer-2026-11-29.md`, `docs/security/block-16.md`): Open-with & Share-to for PDFs and images with S5/S14 magic-byte + 100 MB + 500-page guards, Android `PdfRenderer` + `PdfBox-Android` engine, pinch-to-zoom + smooth swipe & page jump, Find with text-PDF word boxes and offline OCR fallback, Share (top bar + `⋮`), File details, Password prompt, Couldn't-open dialog, `+ ADD TO SMSCANNER` (`IMPORT_PDF`/`IMPORT_IMAGES` with `OPEN` jump), and PDF support in Camera's Import Files (51.75 MB GitHub / 42.42 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("ok now everything works"). Merged `block-16-import-files` into `main` and tagged `v0.16.0`. Waiting for owner to say when to start Block 17. |
| 2026-11-30 | Closed Block 17 (`v0.17.0`). Built **Tools tab and Merge** (`ToolCatalog`, `MergeEngine`, `ToolFlowComponents`, `ToolsScreen`, `Block17ToolsMergeTest`): Holo `DOCS | TOOLS` bottom bar, built-only Tools tab (`Scan to PDF`, `Merge`, `Edit PDF`) matching `AllTools.png` icons, synonym tool search (`combine` → Merge), reusable common tool flow (Source dialog, tap-in-order picker, progress + Cancel rollback, Done dialog with Share/Open), lossless SMscanner doc merge + text-preserving PdfBox phone-PDF merge with `+ Add document`/`+ Add PDF` on the Order screen, and `MERGE` in Home's select bar (51.80 MB GitHub / 42.47 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("works fine"). Merged `block-17-tools-merge` into `main` and tagged `v0.17.0`. Waiting for owner to say when to start Block 18. |
| 2026-11-30 | Closed Block 18 (`v0.18.0`). Built **Organize tools 18.1–18.5** (`OrganizeOps`, `OrganizeEngine`, `OrganizeToolsUi`, `Block18OrganizeToolsTest`): Split (ranges with red `"Pages go from 1 to N"` validation, every N, every page, live `RESULT` list), Remove pages, Extract pages, Organize pages (drag-to-reorder, `ROTATE · BLANK PAGE · DUPLICATE · DELETE`), and Rotate (`ALL`/`CHOSEN PAGES`, `LEFT 90° | RIGHT 90° | 180°`, lossless phone-PDF rotation attribute), exact `AllTools.html` SVG icons, collision-safe `Documents/SMscanner` saving + one-tap `+ ADD TO SMSCANNER` (51.86 MB GitHub / 42.52 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works"). Merged `block-18-organize-tools` into `main` and tagged `v0.18.0`. Waiting for owner to say when to start Block 19. |
| 2026-11-30 | Closed Block 19 (`v0.19.0`). Built **Scan tools 19.1–19.5** (`QrParser`, `QrDecoder`, `QrHistoryStore`, `ScanToolsEngine`, `ScanToolsUi`, `Block19ScanToolsTest`): **To text** (auto-cropped offline OCR with `ReadTextWorker`-grade preprocessing opening straight in Text view), **QR code** (live ZXing 3.5.3 + decode from gallery picture, safe `QrParser`, Wi-Fi/Phone/Email/SMS/Geo/Contact/Plain text cards, persistent `QR history`), **ID card** (ISO ID-1 framing guide + tight card crop placed at real 85.6 × 54 mm size on one A4 page or two pages, auto-tagged `ID Card`), **Book** (live DocAligner edge detection + landscape-rotating spine guide with ±15° hysteresis smoothing, perspective warp, `CROP` & `ROTATE 90°`, 1:1 tap-or-drag fold split, LTR/RTL order), **Collage** (5 layouts, portrait/landscape, rounded corners, 5 background colours, spacing, per-slot drag/zoom/rotate/fill-fit/swap/add/remove, plus Document bottom-bar button), `BackHandler` on all Scan tool screens, and upgraded `CropScreen` full-bleed direct corner tracking (52.02 MB GitHub / 42.69 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works"). Merged `block-19-scan-tools` into `main` and tagged `v0.19.0`. Waiting for owner to say when to start Block 20. |
| 2026-12-01 | Closed Block 20 (`v0.20.0`). Built **Translate** (`Translator`, `FlavorTranslator` GitHub ML Kit / F-Droid stub, `TranslateDialogs`, `Block20TranslateTest`): **Tools › More › Translate** (exact `AllTools.html` icon) and **Text view › TRANSLATE** (both hidden on F-Droid), strict-majority source detection + explicit 1-tap `FROM` language chips, first-time ~30 MB language pack download dialog with `"Also download over mobile data"` toggle, stale Wi-Fi job cleanup + 60 s timeout + clean `CANCEL`, page-by-page offline translation (with English pivot between non-English languages), direct Text view opening for translated `TEXT` docs with Board 14's green banner + **`ORIGINAL`** button, **Settings › Online & updates › TRANSLATE** pack manager, ML Kit Latin English cross-check in `OcrCoordinator`, and upgraded QR code scanning (64.40 MB GitHub / 42.72 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("now works"). Merged `block-20-translate` into `main` and tagged `v0.20.0`. Waiting for owner to say when to start Block 21. |
| 2026-12-01 | Closed Block 21 (`v0.21.0`). Built **Convert to PDF 21.1–21.5** (`SafeOfficeZip`, `DocxToHtml`, `XlsxToHtml`, `PptxToHtml`, `HtmlPdfPrinter`, `PicturesToPdfEngine`, `ConvertToPdfScreens`, `Block21ConvertToPdfTest`): **Pictures to PDF** (Photo Picker, reorder/remove, A4/Letter/Auto, None/Small/Big margins, optional searchable OCR), **Word to PDF** (`.docx`), **Excel to PDF** (`.xlsx` with sheet chips, auto-landscape, fit-to-width), **PowerPoint to PDF** (`.pptx`, crisp 1-slide-per-page landscape), and **Web page to PDF** (GitHub only so F-Droid keeps zero `INTERNET`, zero-focus-conflict pure-Compose URL entry with `PASTE COPIED LINK` & `LOAD WEB PAGE`, sticky-header cleanup, `Background colours and pictures` toggle). Also fixed high-res page-grid thumbnails (`DocumentScreen` 960 px / `HomeScreen` 640 px / saved 720 px), matched the Tools camera FAB identically to Docs, added `FROM PHOTO` and `FROM FILE / PDF` QR scanning on the QR camera screen, and upgraded `OcrCoordinator` English/Urdu cross-check (64.46 MB GitHub / 42.79 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("now it works"). Merged `block-21-convert-to-pdf` into `main` and tagged `v0.21.0`. Waiting for owner to say when to start Block 22. |
| 2026-12-02 | Closed Block 22 (`v0.22.0`). Built **Convert from PDF 22.1–22.6** (`PdfPageExtractor`, `PdfToJpgConverter`, `PdfToMarkdownConverter`, `PdfToWordConverter`, `PdfToExcelConverter`, `PdfToPptxConverter`, `PdfToPdfaConverter`, `ConvertFromPdfScreens`, `Block22ConvertFromPdfTest`): **PDF to JPG** (Standard/High, Gallery/Share), **PDF to Markdown** (headings/lists/live preview), **PDF to Word** (pure-Kotlin `.docx`, Editable text & Text over picture, RTL), **PDF to Excel** (geometric table detector, `.xlsx`), **PDF to PowerPoint** (strict ECMA-376 `.pptx`, 16:9 & 4:3, full-slide JPEG + optional editable text boxes), and **PDF to PDF/A** (PDF/A-2b with embedded Roboto TTF subset, ICC sRGB `OutputIntent`, and `pdfaid` XMP metadata). Added exported files directly to Docs tab (`EXPORT_FILE`), pre-conversion `VIEW` page preview, color-coded left-side file-type badges (`PDF`, `PDF/A`, `DOC`, `XLS`, `PPT`, `MD`, `TXT`, `JPG`) on Home List & Grid views, universal English OCR cross-check + auto-heal across `OcrCoordinator`/`ReadTextWorker`/`ScanToolsEngine`/`Translator`/`TextViewScreen`/`MainActivity`, and fixed stuck `"Reading"` state for `PENDING` imported PDFs (110/110 tests, 64.56 MB GitHub / 42.87 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works continue"). Merged `block-22-convert-from-pdf` into `main` and tagged `v0.22.0`. Waiting for owner to say when to start Block 23. |
| 2026-12-03 | Closed Block 23 (`v0.23.0`). Built **Edit tools 23.1–23.4** (`PageNumbersEngine`, `WatermarkToolEngine`, `CropPagesEngine`, `PdfFormEngine`, `EditToolsRunner`, `EditToolsScreens`, `Block23EditToolsTest`): **Page numbers** (live preview, 6 positions, 3 formats, custom start number, skip first page, Arabic-Indic digits `١ ٢ ٣`, 8–20 pt), **Watermark** (batch 1 or several SMscanner docs or phone PDFs with in-place `+ ADD` & removable document preview chips, `TEXT` or `PICTURE` via Photo Picker with strength 5–60% & picture size 20–90%, diagonal/straight, all or chosen pages), **Crop pages** (8 draggable green handles + interior drag, darkened exterior, `ALL PAGES`/`THIS PAGE`, `RESET`, lossless PDF `CropBox` with zero re-encoding), and **Forms** (PdfBox AcroForm inspection & filling for text, checkboxes, radio buttons, and choices with tappable page highlights, `‹ ›` field navigation, optional `Flatten when saving`, and honest no-fields message). All 4 tools wired under **Tools › Edit** with exact `AllTools.html` icons on both GitHub & F-Droid (115/115 tests, 64.65 MB GitHub / 42.97 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("workss"). Merged `block-23-edit-tools` into `main` and tagged `v0.23.0`. Waiting for owner to say when to start Block 24. |
| 2026-12-03 | Closed Block 24 (`v0.24.0`). Built **Optimize tools 24.1–24.3** (`PdfCompressEngine`, `PdfRepairEngine`, `MakeSearchableEngine`, `OptimizeToolScreens`, `Block24OptimizeToolsTest`) under **Tools › Optimize** (and **Document › More › Compress**): **Compress** (4 presets with real embedded-image estimates, vector-text preservation, iterative target ladder, never larger than original), **Repair** (3-stage lenient PdfBox / `PdfRenderer` / raw-JPEG recovery never altering the damaged original, **Repaired** dialog reporting recovered & unrecoverable pages), and **Make searchable** (automatic per-document language detection, offline OCR invisible text layer honoring crop/rotation, skipping pages that already have embedded text). Also fixed stuck `"Reading text…"` on imported PDFs (immediate embedded-text import in `HtmlPdfPrinter`, `DocumentScreen` `PENDING` self-heal, `ReadTextWorker` `IMPORT_PDF` protection) and tightened `OcrCoordinator` against non-Latin-only hallucinations over clean English text (120/120 tests, 64.71 MB GitHub / 43.03 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("everything works"). Merged `block-24-optimize-tools` into `main` and tagged `v0.24.0`. Waiting for owner to say when to start Block 25. |
| 2026-12-03 | Closed Block 25 (`v0.25.0`). Built **Security tools 25.1–25.5** (`PdfSignEngine`, `PdfSecurityEngine`, `PdfRedactEngine`, `PdfCompareEngine`, `SecurityToolScreens`, `Block25SecurityToolsTest`) under **Tools › Security**: **Sign** (reused Block 15.3 signature panel & pad over phone PDFs without importing first, upgraded with full HSV color spectrum beside quick Black/Blue ink swatches), **Protect** (AES-256 encryption with distinct random owner password enforcing Block printing / Block copying text, never storing passwords, also listed in SMscanner Docs with locked-PDF thumbnail & PDF viewer chooser), **Unlock** (picks protected PDFs from SMscanner Docs or phone storage, password validation, password-free copy), **Redact** (`MARK TEXT` whole-word snap + `DRAW BOX`, permanent confirm dialog, raster-burned black boxes destroying underlying text/pixels with zero leaked bytes), and **Compare** (side-by-side page previews with Amber/Red/Green highlights, numbered change list, `< PREVIOUS | NEXT CHANGE >`). Refined Optimize/Security icons (`Repair`, `Make searchable`, `Protect`, `Unlock`) to crisp deterministic curves/circles (125/125 tests, 64.79 MB GitHub / 43.11 MB F-Droid CLEAN). Owner verified on Samsung Galaxy S24 Ultra ("ok everything works"). Merged `block-25-security-tools` into `main` and tagged `v0.25.0`. Waiting for owner to say when to start Block 26. |
| 2026-12-03 | Built Block 26 (`v0.26.0-beta.1`, branch `block-26-google-drive`): **Copy to Google Drive** (`DriveCopy`, `DriveRestClient`, GitHub `FlavorDriveCopy` with Google Identity Services `play-services-auth:21.3.0` + `drive.file` scope only, F-Droid no-op stub, `DriveCopyWorker` chained from `AutoBackupWorker`, Settings Boards 7–8 + 07 Boards 34–35 dialogs, Home retry banner, `docs/index.html` & `docs/privacy.html`, `docs/security/block-26.md`, `Block26GoogleDriveTest`). Verified 128/128 unit tests, 0 lint errors, 64.86 MB GitHub / 43.13 MB F-Droid `FDROID_CLEAN`. Pushed branch and installed debug APK on S24 Ultra; waiting on owner items O26.1–O26.3 and owner testing. |
| 2026-12-04 | Closed Block 26 (`v0.26.0`). Added live `Last Drive backup` status row (real-time uploading/waiting state, exact date & time, size, **Success** / **Failed** reason, one-tap **BACK UP NOW**), removed Drive backup pruning per owner request (`Upload only on Wi-Fi` toggle directly in GOOGLE DRIVE), fixed `BackupManager.snapshotLibrary()` empty-path crash on text-only pages + direct `file://` staging, and verified all checks (129/129 unit tests on both flavors, 0 lint errors, 64.87 MB GitHub / 43.14 MB F-Droid `FDROID_CLEAN`). Owner completed O26.1–O26.3 and verified live Drive backup on Samsung Galaxy S24 Ultra ("ok now it works fine"). Merged `block-26-google-drive` into `main` and tagged `v0.26.0`. Waiting for owner to say when to start Block 27. |
| 2026-12-04 | Built Block 27 (`v0.27.0-beta.1`, branch `block-27-workflows`): **Workflows** (`WorkflowDao`, `WorkflowModels`, `WorkflowRepository`, atomic `WorkflowRunner`, `WorkflowScreens` covering 08 Boards 37–43, `AUTOMATE › Workflows` tile with `#tFlow` icon in `ToolCatalog` & `ToolsScreen`, `Block27WorkflowsTest`). Verified 135/135 unit tests on both flavors, 0 lint errors, 64.95 MB GitHub / 43.21 MB F-Droid `FDROID_CLEAN`. Pushed branch and installed debug APK on S24 Ultra; waiting for owner testing. |
| 2026-12-04 | Closed Block 27 (`v0.27.0`). Owner verified Block 27 Workflows on Samsung Galaxy S24 Ultra ("it works fine"). Re-verified 135/135 unit tests on both flavors, 0 lint errors, 64.95 MB GitHub / 43.21 MB F-Droid `FDROID_CLEAN`. Merged `block-27-workflows` into `main` and tagged `v0.27.0`. Waiting for owner to say when to start Block 28 (Version 1.0). |
| 2026-12-04 | Built Block 28 (`v1.0.0-beta.1`, branch `block-28-v1`): added saved-signature deletion across both Sign screens (`SignatureStore.deleteSaved` + `✕` badge & confirmation dialog), `docs/TEST-1.0.md`, whole-app S15 security review `docs/security/1.0.md` (with `usesCleartextTraffic="false"` and S12 `Log.e` hardening), accessibility WCAG AA & 48 dp / TalkBack pass, 300-doc / 150-page big-library stress test (`Block28ReleaseReadinessTest`), and updated Fastlane/F-Droid metadata. Verified 139/139 unit tests on both flavors, 0 lint errors, 64.95 MB GitHub / 43.22 MB F-Droid `FDROID_CLEAN`. Pushed branch and tagged `v1.0.0-beta.1` RC for owner testing. |
| 2026-12-04 | Closed Block 28 and released **SMscanner `v1.0.0`** (`versionCode=65`). Measured live budgets on Samsung Galaxy S24 Ultra (`0.20 s` R8 release cold start) and installed/verified on second device Samsung Galaxy Tab S7 FE (`SM-T733`, Android 14, 3.3 GB usable RAM). Owner verified both devices ("everythin works fine"). Re-verified 139/139 unit tests on both flavors, 0 lint errors, 64.95 MB GitHub / 43.22 MB F-Droid `FDROID_CLEAN`. Merged `block-28-v1` into `main` and tagged **`v1.0.0`**. All 28 blocks complete! |
