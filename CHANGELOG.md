# Changelog

All user-visible changes to SMscanner are listed here in plain English.

## 1.0.0 (SMscanner 1.0 — Complete Release)

- Closed Block 28 and released **SMscanner 1.0.0** after end-to-end owner verification on both **Samsung Galaxy S24 Ultra** (Android 17, `0.20 s` release cold start) and **Samsung Galaxy Tab S7 FE** (Android 14, 3.3 GB usable RAM):
  - Complete offline document scanner & PDF toolkit across all 28 blocks: smart edge detection + 8-handle crop + 7 filters, multilingual offline OCR (English, Arabic, Urdu, Kannada) & searchable PDFs, full-text search, Tags, Recycle bin, Page editor (with saved & deletable signatures and full ink spectrum), Scan / Organize / Convert / Edit / Optimize / Security tools, one-tap Workflows, encrypted `.smbackup` backups, App lock (PIN + fingerprint), optional Copy to Google Drive & in-app verified updates (GitHub version), and 100% offline zero-Google F-Droid build (`FDROID_CLEAN`).
  - Whole-app security review (`docs/security/1.0.md`), full 1.0 owner test checklist (`docs/TEST-1.0.md`), accessibility WCAG AA & TalkBack/48 dp pass, 300-document / 150-page stress verification, and updated F-Droid/Fastlane store metadata.

## 1.0.0-beta.1 (Block 28 — Version 1.0 Release Candidate)

- **Saved signature deletion:** added a red `✕` delete badge with confirmation dialog (`Delete saved signature?`) on every saved signature tile in both **Edit PDF › Sign** and **Tools › Security › Sign** (strictly S1-contained inside `filesDir/signatures/`).
- **Full 1.0 release test checklist (`docs/TEST-1.0.md`):** consolidated every block's owner test (Blocks 0–28, 37 checks grouped by area + low-RAM phone checks).
- **Final whole-app security review (`docs/security/1.0.md`, SPEC S15):** audited every trust boundary across S1–S15; added explicit `android:usesCleartextTraffic="false"` for API 26–27 hardening and scrubbed raw `Throwable` messages from 11 `Log.e` calls (S12).
- **Accessibility & big-library readiness (`Block28ReleaseReadinessTest`):** verified WCAG AA contrast ratios (`≥ 4.5:1`) across both Dark and Light Holo themes, 48 dp touch targets & TalkBack labels, and 300-document / 150-page search, backup/inspect, and 160-page merge without OOM.
- **F-Droid store listing & metadata:** updated `fastlane/metadata/android/en-US/` and `fdroid/io.github.syedmsidsm.smscanner.yml` (`FDROID_CLEAN=PASS`, zero `INTERNET`, zero `REQUEST_INSTALL_PACKAGES`).

## 0.27.0 (Block 27 — Workflows)

- Closed Block 27 after owner verification on Samsung Galaxy S24 Ultra: **Tools › AUTOMATE › Workflows** (free in both GitHub & F-Droid builds, exact `#tFlow` icon, 08 Boards 37–43) with 4 ready-made workflows (**Email-ready**, **Office copy**, **Receipt**, and **Read in English** on GitHub), custom up-to-5-step workflow builder (name, drag-to-reorder grip, `⋮` step options/remove, copy ready-made templates, delete custom workflows), atomic multi-document pipeline execution preserving originals, runtime-only `Protect` password prompt (never stored), clean cancel rollback, and plain-English failing-step dialog.

## 0.27.0-beta.1 (Block 27 — Workflows)

- Added **Tools › AUTOMATE › Workflows** (free in both GitHub and F-Droid builds; exact `#tFlow` icon, Boards 37–43) for one-tap chains of up to 5 tools — run only when tapped (no timers or watched folders):
- **Ready-made workflows (`READY-MADE`):** **Email-ready** (`Make searchable → Compress (under 5 MB)`), **Office copy** (`Page numbers → Watermark "COPY" → Protect`), **Receipt** (`Magic Color → Make searchable → Tag "Receipts" → Name with the date`), and **Read in English** (`To text → Translate to English → Save as Word`, GitHub version only; hidden on F-Droid).
- **Make your own (`YOUR WORKFLOWS`):** create, name, edit, copy ready-made templates, reorder steps with drag grip or `⋮` menu, configure per-step options saved in `workflows.stepsJson`, and delete custom workflows.
- **Atomic runner & security (`WorkflowRunner`):** runs on 1 or more picked documents (originals always kept untouched), asks for `Protect` passwords at run time without ever storing them, cancels cleanly with zero half-made files, and stops on any step error with a plain-English explanation naming the exact step.

## 0.26.0 (Block 26 — Copy to Google Drive, GitHub version)

- Closed Block 26 after owner setup (O26.1–O26.3) and live verification on Samsung Galaxy S24 Ultra: **Copy to Google Drive** (GitHub version only; zero Google code/permissions on F-Droid `FDROID_CLEAN`) using Google Identity Services (`drive.file` scope only, zero stored tokens, server-side revocation on `STOP`), 2 MB chunked resumable HTTPS uploads into the `"SMscanner"` folder, direct **Upload only on Wi-Fi** toggle (keeping all Drive backups without pruning per owner request), and a live **Last Drive backup** status row showing real-time progress, exact date & time, **Success** / **Failed** status with plain-English reason, and one-tap **BACK UP NOW**.
- Fixed `BackupManager.snapshotLibrary()` crashing on text-only pages with empty image paths (`""`), direct `file://` staging, and immediate status feedback for manual Drive backups.

## 0.26.0-beta.1 (Block 26 — Copy to Google Drive, GitHub version)

- Added **Copy to Google Drive** behind the flavor-isolated `DriveCopy` interface (GitHub version only; completely hidden and zero-Google on F-Droid `FDROID_CLEAN`):
- **Authorization (`drive.file` scope only, S10):** Google Identity Services (`play-services-auth:21.3.0`) asks only for `https://www.googleapis.com/auth/drive.file` so SMscanner sees only its own files in Drive; Google Play services manages the sign-in (zero stored tokens, zero client secret in the app).
- **Resumable HTTPS uploads (`DriveCopyWorker` + `DriveRestClient`):** after each automatic backup, uploads the `.smbackup` file in 2 MB resumable chunks into an app-created `"SMscanner"` folder over HTTPS (surviving network drops via `308 Resume Incomplete` offset recovery), Wi-Fi only by default, keeping the last 3 backups (configurable `1/3/5/10/All`), and showing the Home red retry banner after 3 failures.
- **Settings & Everyday UI:** Settings › Backup & restore › **GOOGLE DRIVE** section (`Copy to Google Drive` switch, `Google account`, `Upload` options + `UPLOAD NOW`), explanation dialog (`DriveExplain`) and stop/revoke dialog (`DriveStop`), plus Settings › Online & updates › **BACKUP** summary row.
- Added static GitHub Pages site (`docs/index.html`, `docs/privacy.html`) for O26.1, S15 security review (`docs/security/block-26.md`), and `Block26GoogleDriveTest`.

## 0.25.0 (Block 25 — Security tools: Sign, Protect, Unlock, Redact, Compare)

- Closed Block 25 (25.1–25.5) after owner verification on Samsung Galaxy S24 Ultra: **Sign** (reuses Block 15.3 signature panel & pad over phone PDFs without importing first, upgraded with full HSV color spectrum beside quick Black/Blue ink swatches), **Protect** (AES-256 PDF password protection with Block printing & Block copying text enforced via a distinct random owner password, registered directly in SMscanner's Docs list with a locked-PDF cover thumbnail and PDF chooser), **Unlock** (picks protected PDFs from SMscanner Docs or phone storage, validates password, saves password-free copy), **Redact** (`MARK TEXT` whole-word snap + `DRAW BOX` with permanent confirm dialog and pixel-burned rasterization destroying underlying text & pixels), and **Compare** (side-by-side Amber/Red/Green highlights, numbered change list, `< PREVIOUS | NEXT CHANGE >`).
- Refined **Tools › OPTIMIZE** and **SECURITY** icons (**Repair** wrench, **Make searchable** magnifier, **Protect**, **Unlock**) to crisp deterministic curves/circles.

## 0.25.0-beta.1 (Block 25 — Security tools: Sign, Protect, Unlock, Redact, Compare)

- Added all 5 Block 25 Security tools under **SECURITY** in Tools (works offline in both GitHub and F-Droid builds) with exact `AllTools.html` icons (`tSign`, `tProtect`, `tUnlock`, `tRedact`, `tCompare`):
- **25.1 Sign:** sign any phone PDF or SMscanner document using the reused Block 15.3 signature panel and transparent-PNG signature pad (up to 5 saved signatures, Black/Blue ink, drag/resize/delete on any page) and save a signed copy without importing first.
- **25.2 Protect:** AES-256 PDF password protection (min 6 characters, typed twice with eye toggle) with optional **Block printing** and **Block copying text** enforced via a distinct random owner password; password is never stored or logged.
- **25.3 Unlock:** accepts encrypted phone PDFs directly, verifies the current password (showing `"That password didn't open the PDF."` if wrong), and saves a password-free copy.
- **25.4 Redact:** `MARK TEXT` (drags snap tightly to whole words) and `DRAW BOX` (opaque black boxes over text or pictures, selectable/movable/resizable/deletable across pages) with permanent confirmation dialog; rasterises redacted pages with black boxes burned into pixels so redacted text and pixels are physically destroyed and cannot be found or copied back.
- **25.5 Compare:** compares any two SMscanner documents or phone PDFs side by side with page-by-page LCS diff highlights (Amber = changed, Red = removed, Green = added), numbered change list, and `< PREVIOUS | NEXT CHANGE >` stepping (`Block25SecurityToolsTest`).

## 0.24.0 (Block 24 — Optimize tools: Compress, Repair, Make searchable)

- Closed Block 24 (24.1–24.3) after owner verification on Samsung Galaxy S24 Ultra: **Compress** (also reachable from **Document › More › Compress**, real image-based size estimates across `Smallest`, `Balanced`, `Under 5 MB`, `Under 2 MB`, crisp vector text preservation, iterative quality/resolution ladder, never larger than original), **Repair** (3-stage lenient PdfBox → `PdfRenderer` → raw JPEG recovery never touching the damaged original, **Repaired** dialog reporting recovered & unrecoverable pages), and **Make searchable** (automatic per-document language detection, skips pages that already have embedded text, embeds invisible word-positioned OCR text layer honoring crop and rotation).
- Hardened imported PDF text handling and OCR language accuracy: `HtmlPdfPrinter.importGeneratedPdfAsDocument` populates embedded PDF text immediately as `DONE` and enqueues `ReadTextWorker` for image-only pages; `DocumentScreen` self-heals stuck `PENDING` pages; `ReadTextWorker` preserves `IMPORT_PDF` files without overwriting them; and `OcrCoordinator` rejects non-Latin-only hallucinations over clean English text.

## 0.24.0-beta.1 (Block 24 — Optimize tools: Compress, Repair, Make searchable)

- Added all 3 Block 24 Optimize tools under **OPTIMIZE** in Tools (works offline in both GitHub and F-Droid builds) with exact `AllTools.html` icons (`tCompress`, `tRepair`, `tOcr`):
- **24.1 Compress:** also reachable from **Document › More › Compress**; analyzes embedded PDF images to show real estimated sizes across 4 presets (`Smallest`, `Balanced`, `Under 5 MB`, `Under 2 MB`), re-encodes embedded pictures while keeping vector text sharp, uses an iterative quality/resolution ladder for size targets, and guarantees the output is never larger than the original.
- **24.2 Repair:** 3-stage lenient PDF recovery (lenient PdfBox rebuild → Android `PdfRenderer` page rescue → raw embedded JPEG stream salvage) that never modifies the damaged original, reports recovered and unrecoverable page numbers in the **Repaired** dialog, and shows a clear failure dialog if nothing can be saved.
- **24.3 Make searchable:** runs offline OCR on image-only PDFs using the selected reading languages, automatically skips pages that already have embedded text (reporting how many were skipped), and writes an invisible word-positioned text layer honoring page crop and rotation so text is searchable and copyable in any PDF viewer (`Block24OptimizeToolsTest`).

## 0.23.0 (Block 23 — Edit tools: Page numbers, Watermark, Crop pages, Forms)

- Closed Block 23 (23.1–23.4) after owner verification on Samsung Galaxy S24 Ultra: **Page numbers** (6 positions, 3 formats, start number, skip first page, Arabic-Indic digits, 8–20 pt, live preview), **Watermark** (batch 1 or several SMscanner docs & phone PDFs with in-place `+ ADD` & removable document preview chips, `TEXT` or `PICTURE` with strength 5–60% & picture size 20–90%, diagonal/straight, all or chosen pages), **Crop pages** (8 draggable handles, darkened exterior, `ALL PAGES`/`THIS PAGE`, `RESET`, lossless PDF `CropBox` with zero re-encoding), and **Forms** (PdfBox AcroForm inspection & filling for text, checkboxes, radio buttons, and choices with tappable page highlights, `‹ ›` field stepping, optional `Flatten when saving`, and honest no-fields message).

## 0.23.0-beta.1 (Block 23 — Edit tools: Page numbers, Watermark, Crop pages, Forms)

- Added all 4 Block 23 Edit tools under **EDIT** in Tools (works offline in both GitHub and F-Droid builds) with exact `AllTools.html` icons:
- **23.1 Page numbers:** live page preview, 6 positions (`Top left`, `Top`, `Top right`, `Bottom left`, `Bottom`, `Bottom right`), 3 formats (`1`, `Page 1 of N`, `1 / N`), custom `Start at` number, `Skip the first page`, `Arabic-Indic digits` (`١ ٢ ٣`), and `8–20 pt` font size.
- **23.2 Watermark:** batch watermark 1 or several SMscanner documents or phone PDFs at once (`+ ADD` to batch more), `TEXT` or `PICTURE` (via Photo Picker with adjustable picture size `20–90%`), `Strength` (`5–60%`), `DIAGONAL` or `STRAIGHT`, and `All pages` or chosen page ranges.
- **23.3 Crop pages:** interactive page preview with darkened exterior and 8 draggable green handles + interior drag, `< 1 / N >` pager, `ALL PAGES` or `THIS PAGE`, `RESET`, and lossless PDF `CropBox` editing with zero re-encoding.
- **23.4 Forms:** inspects PDF AcroForm fields (`TEXT`, `CHECKBOX`, `RADIO`, `CHOICE`), highlights tappable fields right on the page, provides `FIELD X OF Y` editor with `‹ ›` field stepping and optional `Flatten when saving`, and shows a clear message when a PDF has no form fields (`Block23EditToolsTest`).

## 0.22.0 (Block 22 — Convert from PDF: JPG, Word, Excel, PowerPoint, Markdown, PDF/A)

- Closed Block 22 (22.1–22.6) after owner verification on Samsung Galaxy S24 Ultra: **PDF to JPG** (Standard/High quality, Gallery or Share), **PDF to Markdown** (headings, lists, monospace preview, `.md`), **PDF to Word** (pure-Kotlin `.docx`, Editable text or Text over picture, RTL support), **PDF to Excel** (geometric table detector, numeric preservation, one table per `.xlsx` sheet), **PDF to PowerPoint** (strict ECMA-376 `.pptx`, 16:9 or 4:3, full-slide image + optional editable text boxes), and **PDF to PDF/A** (unencrypted PDF/A-2b with embedded Roboto TrueType subset, ICC sRGB `OutputIntent`, and `pdfaid:part=2`/`conformance=B` XMP metadata).
- Added converted files directly to the **Docs** tab (with tap-to-open and `OPEN FILE` on the done dialog), added a pre-conversion **`VIEW`** document preview across Convert-from-PDF and Office-to-PDF screens, and added color-coded left-side file-type badges (`PDF`, `PDF/A`, `DOC`, `XLS`, `PPT`, `MD`, `TXT`, `JPG`) on every document in List and Grid views.
- Hardened offline OCR language detection across `OcrCoordinator`, `ReadTextWorker`, `ScanToolsEngine`, `Translator`, `TextViewScreen`, and `MainActivity` so English pages are never misread as Urdu/Arabic (even when English is unticked in Settings or multiple languages are enabled), previously garbled pages self-heal automatically, and imported/converted PDFs never get stuck on `"Reading"`.

## 0.22.0-beta.1 (Block 22 — Convert from PDF: JPG, Word, Excel, PowerPoint, Markdown, PDF/A)

- Added **CONVERT FROM PDF** section in Tools (works offline in both GitHub and F-Droid builds) with exact `AllTools.html` page-badge icons (`DOC`, `XLS`, `PPT`, `JPG`, `MD`, `PDF/A`).
- **22.1 PDF to JPG:** export all or chosen pages at `Standard` or `High` quality directly to Gallery (`Pictures › SMscanner`) or Share.
- **22.2 PDF to Markdown:** infers headings (`#`, `##`), bullet/numbered lists, and paragraphs with live monospace preview and UTF-8 `.md` export.
- **22.3 PDF to Word:** pure-Kotlin `.docx` writer with **Editable text** (headings, lists, simple Word tables, Arabic/Urdu RTL) or **Text over the page picture**.
- **22.4 PDF to Excel:** geometric table detector with live `TABLES FOUND` preview, numeric preservation (`t="n"`), one table per `.xlsx` sheet, and honest `"No tables were found in this PDF."` guard.
- **22.5 PDF to PowerPoint:** one slide per page (16:9 widescreen or 4:3 standard) with full-slide page image and optional editable text boxes.
- **22.6 PDF to PDF/A:** builds unencrypted PDF 1.7 **PDF/A-2b** archives with embedded Roboto TrueType font subset, ICC v2.4.0 sRGB `OutputIntent`, and valid `pdfaid:part=2` / `conformance=B` XMP metadata (`Block22ConvertFromPdfTest`).

## 0.21.0 (Block 21 — Convert to PDF: Pictures, Word, Excel, PowerPoint, Web page)

- Closed Block 21 (21.1–21.5) after owner verification on Samsung Galaxy S24 Ultra: **Pictures to PDF** (Photo Picker, reorder/remove, A4/Letter/Auto, None/Small/Big margins, optional searchable OCR), **Word to PDF** (`.docx`), **Excel to PDF** (`.xlsx` with sheet selector, auto-landscape, fit-to-width), **PowerPoint to PDF** (`.pptx`, crisp 1-slide-per-page landscape), and **Web page to PDF** (GitHub flavor only so F-Droid stays zero-`INTERNET`, zero-focus-conflict URL entry with `PASTE COPIED LINK` & `LOAD WEB PAGE`, sticky-header cleanup, and `Background colours and pictures` toggle).
- Also fixed sharp page-grid thumbnails across Document & Home screens (`960 px` / `640 px` / `720 px`), matched the Tools camera FAB icon identically to Docs, added **`FROM PHOTO`** & **`FROM FILE / PDF`** QR scanning directly on the QR camera screen, and upgraded `OcrCoordinator` so English pages aren't misread as Urdu when multiple OCR languages are enabled.

## 0.21.0-beta.1 (Block 21 — Convert to PDF: Pictures, Word, Excel, PowerPoint, Web page)

- Added **CONVERT TO PDF** section in Tools with exact `AllTools.html` page-badge icons (`JPG`, `DOC`, `XLS`, `PPT`, `HTML`; `Web page to PDF` is GitHub-only so F-Droid keeps zero `INTERNET` permission).
- **21.1 Pictures to PDF:** Photo Picker (no permission needed), numbered 3-column grid (tap-to-swap, long-press to remove, `+ ADD`), A4 / Letter / Same-as-picture, None / Small / Big margins, optional `Read the text` searchable PDF.
- **21.2 Word to PDF (`.docx`), 21.3 Excel to PDF (`.xlsx`), 21.4 PowerPoint to PDF (`.pptx`):** Our own S2/S3/S4-hardened parsers (`SafeOfficeZip`, `DocxToHtml`, `XlsxToHtml`, `PptxToHtml` — zero Apache POI, refuses zip bombs & `<!DOCTYPE` entity bombs, escapes HTML) rendered via off-screen JavaScript-off WebView to crisp vector PDF.
- **21.5 Web page to PDF:** `http`/`https`-only debounced live preview (S4 hardened: file/content access off) saved directly to PDF (`Block21ConvertToPdfTest`).

## 0.20.0 (Block 20 — Translate, GitHub version)

- Closed Block 20 after owner verification on Samsung Galaxy S24 Ultra: **Translate** behind the flavor-isolated `DocumentTranslator` interface (ML Kit on-device translation in the GitHub build, completely hidden in the F-Droid build `FDROID_CLEAN`), strict-majority source language detection + explicit `FROM` language chips, first-time ~30 MB pack download dialog with `"Also download over mobile data"` toggle, 60 s timeout + stale Wi-Fi job cleanup + clean `CANCEL`, page-by-page offline translation (with English pivot between non-English languages), direct Text view opening for translated `TEXT` docs with Board 14's green banner + **`ORIGINAL`** button, **Settings › Online & updates › TRANSLATE** pack manager, ML Kit Latin English OCR cross-check in `OcrCoordinator`, and upgraded QR code scanning (inverted/global binarizer, center-crop retry, shutter fallback).

## 0.20.0-beta.1 (Block 20 — Translate, GitHub version)

- Added **Translate** behind the flavor-isolated `DocumentTranslator` interface (SPEC 5.4): ML Kit on-device translation (`com.google.mlkit:translate:17.0.3`) in the GitHub build, completely hidden in the F-Droid build (`FDROID_CLEAN`).
- **Tools › More › Translate** (with exact `AllTools.html` icon) and **Text view › TRANSLATE**: picks target language (`English`, `Arabic العربية`, `Urdu اردو`, `Kannada ಕನ್ನಡ` with source language greyed out), asks before first-time ~30 MB language pack download (respecting Wi-Fi-only setting), translates page by page offline with Cancel, and opens the new linked `TEXT` document with Board 14's green banner and **`ORIGINAL`** button.
- **Settings › Online & updates › TRANSLATE** (GitHub build only): manage downloaded language packs (`Languages on this phone` with Add/Remove) and toggle `Download languages only on Wi-Fi`.

## 0.19.0 (Block 19 — Scan Tools: To Text, QR Code, ID Card, Book, Collage)

- Closed Block 19 (19.1–19.5) after owner verification on Samsung Galaxy S24 Ultra: **To text** (auto-cropped offline OCR with `ReadTextWorker`-grade preprocessing opening straight in Text view), **QR code** (live ZXing + decode from gallery picture, safe `QrParser`, Wi-Fi/Phone/Email/SMS/Geo/Contact/Plain text cards, persistent `QR history`), **ID card** (ISO ID-1 framing guide + tight card crop placed at real 85.6 × 54 mm size on one A4 page or two pages, auto-tagged `ID Card`), **Book** (live DocAligner edge detection + landscape-rotating spine guide with hysteresis smoothing, perspective warp, `CROP` & `ROTATE 90°`, 1:1 tap-or-drag fold split, LTR/RTL order), **Collage** (5 layouts, portrait/landscape, rounded corners, 5 background colours, spacing, and per-slot drag/zoom/rotate/fill-fit/swap/add/remove), `BackHandler` on all Scan tool screens, and upgraded `CropScreen` full-bleed direct corner tracking.

## 0.19.0-beta.1 (Block 19 — Scan Tools: To Text, QR Code, ID Card, Book, Collage)

- Enabled all 5 camera modes (`Book · To Text · Docs · ID Card · QR Code`) and added all 5 Scan tiles (`ID card`, `Book`, `QR code`, `To text`, `Collage`) in Tools with exact `AllTools.html` SVG icons.
- **19.1 To text:** captures a photo, reads text offline with `OcrCoordinator`, saves a `TEXT` document, and opens `TextViewScreen` directly.
- **19.2 QR code:** live ZXing (`com.google.zxing:core:3.5.3`, Apache-2.0, works on both GitHub & F-Droid) decoding + read from gallery picture; safe `QrParser` (only `http://`, `https://`, `www.` become links), full-address link warning, hidden Wi-Fi password with `SHOW`, and persistent `QR history`.
- **19.3 ID card:** front & back capture rendered at real ISO ID-1 size (**85.6 × 54 mm**) on one A4 page (or two pages), auto-tagged **`ID Card`**.
- **19.4 Book:** automatic vertical fold detection with draggable green fold line and `LEFT TO RIGHT | RIGHT TO LEFT` page ordering.
- **19.5 Collage:** 5 layouts (`2 stacked`, `2 side by side`, `4`, `6`, `1 big, 2 small`), `NONE | THIN | WIDE` spacing, tap-to-swap, page size picker — available in Tools and on `DocumentScreen`'s bottom bar (`Block19ScanToolsTest`).

## 0.18.0 (Block 18 — Organize Tools: Split, Remove, Extract, Organize, Rotate)

- Closed Block 18 (18.1–18.5) after owner verification on Samsung Galaxy S24 Ultra: **Split** (ranges with red `"Pages go from 1 to N"` validation, every N pages, every page, live numbered `RESULT` list, *"Keep the original"*), **Remove pages** & **Extract pages** (3-column selectable grid with select-all and last-page guard), **Organize pages** (drag-to-reorder, `ROTATE · BLANK PAGE · DUPLICATE · DELETE`, discard guard), and **Rotate** (`ALL PAGES` / `CHOSEN PAGES` with clipped 90°/270° preview, `LEFT 90° | RIGHT 90° | 180°`, lossless phone-PDF rotation attribute), exact `AllTools.html` SVG icons, collision-safe `Documents/SMscanner` saving + one-tap **`+ ADD TO SMSCANNER`**, and `Block18OrganizeToolsTest`.

## 0.18.0-beta.1 (Block 18 — Organize Tools: Split, Remove, Extract, Organize, Rotate)

- Added **18.1 Split** (Board 1): split by page ranges (`1-3, 4-10`) with live red out-of-range validation (`"Pages go from 1 to N"`), every N pages, or every page, live numbered `RESULT` list, *"Keep the original"*, working on both SMscanner docs and phone PDFs.
- Added **18.2 Remove pages** (Board 2) and **18.3 Extract pages** (Board 3): 3-column selectable page grid with select-all toggle and last-page guard (`"A document needs at least one page."`).
- Added **18.4 Organize pages** (Board 4): 3-column grid with long-press drag-to-reorder, `ROTATE · BLANK PAGE · DUPLICATE · DELETE`, and `"Discard your changes?"` confirmation.
- Added **18.5 Rotate** (Board 5): `ALL PAGES` or `CHOSEN PAGES` grid with `LEFT 90° | RIGHT 90° | 180°`; rotates phone PDFs losslessly via PDF page rotation attribute without re-encoding.
- Added all 5 tiles with matching `AllTools.png` icons and synonym search keywords (`Block18OrganizeToolsTest`).

## 0.17.0 (Block 17 — Tools Tab and Merge)

- Closed Block 17 after owner verification on Samsung Galaxy S24 Ultra: **Tools** tab (`DOCS | [Camera] | TOOLS` bottom bar, built-only sections & tiles matching `AllTools.png`), synonym **Tool search** (`combine` → Merge, `camera` → Scan to PDF, `watermark`/`sign` → Edit PDF), reusable **common tool flow** (Source dialog, tap-in-order picker with order badges, progress dialog with **CANCEL** & rollback, Done dialog with **SHARE | OPEN**), **Merge** (drag-to-reorder `ORDER` list with **`+ Add document` / `+ Add PDF`**, lossless SMscanner doc merge preserving marks & OCR, text-preserving PdfBox phone-PDF merge with password prompt, saved to `Documents/SMscanner`), **MERGE** in Home's select bar, and `Block17ToolsMergeTest`.

## 0.17.0-beta.1 (Block 17 — Tools Tab and Merge)

- Added the **Tools** tab (Board 1) and **Tool search** (Board 2) with synonym matching (`combine` → Merge, `camera` → Scan to PDF, `watermark`/`sign` → Edit PDF) showing only built tools (`Scan to PDF`, `Merge`, `Edit PDF`).
- Built the reusable **common tool flow** (Boards 5–9): Source chooser (*Documents in SMscanner* / *PDF files on this phone*), tap-in-order document picker with green order badges, progress dialog with **CANCEL** (zero partial files left behind), and Done dialog with **SHARE | OPEN**.
- Added **Merge** (Board 7): drag-to-reorder `ORDER` list, default `"Merged dd-MM-yyyy"` name, *"Keep the originals"* toggle, lossless SMscanner document merging (preserving quality, marks, and OCR text), and text-preserving PdfBox merging for phone PDFs (saved to `Documents/SMscanner` with password prompt support).
- Added **MERGE** to Home's select bar when 2+ documents are selected, plus `Block17ToolsMergeTest`.

## 0.16.0 (Block 16 — Opening and Importing Files)

- Closed Block 16 after owner verification on Samsung Galaxy S24 Ultra: dedicated exported read-only **File viewer** (`FileViewerActivity`, Boards 36–40) for **Open with** and **Share to** (PDF + JPEG/PNG/WebP/HEIC/BMP/GIF), pinch-to-zoom + smooth swipe & page jump, **Find** (instant word-box search on text PDFs via `PdfBox-Android` + automatic offline OCR fallback on scanned PDFs), **Share** (top bar + `⋮` menu), **Open in another app**, **File details**, password-protected PDF prompt, safe *"This file couldn't be opened"* dialog, **+ ADD TO SMSCANNER** (`IMPORT_PDF` / `IMPORT_IMAGES` with *"Added to Docs … | OPEN"*), PDF support in Camera's **Import Files**, `Block16ImportViewerTest`, and S15 security review (`docs/security/block-16.md`).

## 0.16.0-beta.1 (Block 16 — Opening and Importing Files)

- Added **Open with** and **Share to** support (`FileViewerActivity`, Boards 36–40) for PDFs and pictures (JPEG, PNG, WebP, HEIC/HEIF, BMP, GIF) with strict S5/S14 magic-byte, 100 MB, and 500-page safety limits.
- Built the **File viewer**: pinch-to-zoom, swipe & jump between pages, **Find** (instant word-box search on text PDFs via `PdfBox-Android`, automatic offline OCR fallback `"Reading page X of Y…"` on scanned PDFs), **Share**, **Open in another app**, **File details**, password-protected PDF prompt, safe *"This file couldn't be opened"* dialog, and **+ ADD TO SMSCANNER** (`IMPORT_PDF` / `IMPORT_IMAGES` via `AddPagesUseCase`, with *"Added to Docs … | OPEN"* bar).
- Enabled picking PDFs directly from Camera's **Import Files** button, and completed the Block 16 security review (`docs/security/block-16.md`) and PDF viewer benchmark (`docs/benchmarks/pdf-viewer-2026-11-29.md`).

## 0.15.6 (Block 15 — Page Editor: Text, Draw, Watermark)

- Closed Block 15 (15.1–15.6) after owner verification on Samsung Galaxy S24 Ultra: **TEXT** (auto LTR/RTL & script font, size slider + non-clipping live corner scaling, full-spectrum colour gradient bar + quick Black chip, *"White box behind the text"*, `StaticLayout` PDF/JPEG export), **DRAW** (`PEN · HIGHLIGHTER · ERASER` erasing only drawn/highlighted strokes, full-spectrum colour gradient bar, size `1..20`), and **WATERMARK** (text, strength `%`, `DIAGONAL | STRAIGHT`, *"All pages"* toggle, `Block15DrawWatermarkTest`).
- Hardened `.github/workflows/release.yml` to run GitHub and F-Droid R8 release builds sequentially with 4 GB heap and a 30-minute timeout.

## 0.15.6-beta.1 (Blocks 15.4–15.6 — Page Editor: Text, Draw, and Watermark)

- Added **TEXT** (Board 7): text field with script-aware English/Arabic/Urdu/Kannada font & auto LTR/RTL direction, size slider (`6..36`), 4 ink colours, *"White box behind the text"*, 120 fps drag/resize/delete, and `StaticLayout` PDF/JPEG export.
- Added **DRAW** (Board 8): `PEN · HIGHLIGHTER (see-through) · ERASER` (removes only drawn/highlighted strokes, never touching the page, signatures, text, or watermark), 4 colours, and size slider (`1..20`).
- Added **WATERMARK** (Board 9): watermark text (e.g. `COPY`), strength `%`, `DIAGONAL | STRAIGHT`, and *"All pages"* toggle, baked cleanly into exported PDFs (`Block15DrawWatermarkTest`).

## 0.15.3 (Block 15.3 — Page Editor: Sign)

- Closed Block 15.3 after owner verification on Samsung Galaxy S24 Ultra: **SIGN** inside **Edit PDF** (`EditorSignPanel`, `NewSignaturePadOverlay`, `SignatureStore`, Boards 5–6) with transparent PNG saving (capped at 5 saved signatures), Black/Blue live ink tinting, 120 fps move/resize/delete, Undo, and reopening later to move/resize again (`Block15SignTest`).

## 0.15.3-beta.1 (Block 15.3 — Page Editor: Sign)

- Added **SIGN** inside **Edit PDF** (`EditorSignPanel`, `NewSignaturePadOverlay`, `SignatureStore`, Boards 5–6): draw a signature above the line with Black or Blue ink, `CLEAR`, optional *"Save for next time"* (transparent PNGs capped at 5 in private storage), tap saved signatures to place, drag to move, pull corner to resize, recolor live, delete with `✕`, and reopen later to move/resize again (`Block15SignTest`).

## 0.15.2 (Block 15.2 — Page Editor: Pages Grid)

- Closed Block 15.2 after owner verification on Samsung Galaxy S24 Ultra: **Pages** view inside **Edit PDF** (`EditorPagesOverlay`, Board 4) with 3-column grid, multi-select, smooth finger-anchored drag-to-reorder, dashed **"+ Add pages"** tile, and bottom bar **ROTATE · DUPLICATE · EXTRACT (to a new document) · DELETE**, all integrated with **Undo** and `Block15PagesTest`.

## 0.15.2-beta.1 (Block 15.2 — Page Editor: Pages Grid)

- Added the **Pages** view inside **Edit PDF** (`EditorPagesOverlay`, Page editor board 4): 3-column grid with multi-select, smooth finger-anchored drag-to-reorder, dashed **"+ Add pages"** tile, and bottom bar **ROTATE · DUPLICATE · EXTRACT (to a new document) · DELETE**, all integrated with the editor's **Undo** stack and `Block15PagesTest`.

## 0.15.1 (Block 15.1 — Page Editor: Frame, Marks Model, Crop · Rotate · Filter · Adjust · Retake)

- Closed Block 15.1 after owner verification on Samsung Galaxy S24 Ultra: **Edit PDF** (`PageEditorScreen`) with smooth `HorizontalPager` swipe-to-slide, pure `PageMarks` model + `PageMarkRenderer` + `EditorUndoStack` (`Block15PageMarksTest`), **Crop** (reusing `CropScreen` on untouched original), **Rotate** (clockwise 90°), **Filter** (7 live filter thumbnails + *"Apply to all pages"*), real-time GPU-accelerated **Adjust** (Brightness, Contrast, Saturation, Warmth + `AUTO` boost + `RESET`), in-place **Retake** (cleaning up temp sessions on exit), and smooth finger-anchored spring drag-to-reorder on the Document screen.

## 0.15.1-beta.1 (Block 15.1 — Page Editor: Frame, Marks Model, Crop · Rotate · Filter · Adjust · Retake)

- Added the **Edit PDF** page editor (`PageEditorScreen`), opened from the Document screen's **Edit** button, with Holo top bar, Undo stack covering every edit since opening, page pager (`‹ 1 / N ›`), sideways tool strip, and full-width `✕ CANCEL | ✓ DONE` tool mode bar.
- Added the pure `PageMarks` model + `PageMarkRenderer` + `EditorUndoStack` (`Block15PageMarksTest`) with dashed green selection boxes, drag-to-move, resize, and `✕` delete handles, keeping original page images untouched.
- Wired Block 15.1 tools: **Crop** (reusing `CropScreen` on the untouched original), **Rotate** (90° clockwise), **Filter** (7 live filter thumbnails + *"Apply to all pages"*), **Adjust** (Brightness & Contrast `-100..+100` sliders + `RESET`), and **Retake** (reusing `CameraScreen`), saving changes atomically and rebuilding the PDF.

## 0.14.0 (Block 14 — F-Droid Version)

- Closed Block 14 after owner verification on Samsung Galaxy S24 Ultra: byte-for-byte reproducible `fdroid` build (`dependenciesInfo` disabled, deterministic archive order, `-PfdroidUnsigned=true`), `FDROID_CLEAN` classpath + `DEX_SCAN_CLEAN` APK + zero `INTERNET`/`REQUEST_INSTALL_PACKAGES` in merged manifest, `.github/workflows/release.yml` attaching both `SMscanner-<version>.apk` and `SMscanner-<version>-fdroid.apk` with `SHA256SUMS`, approved Fastlane store listing (`fastlane/metadata/android/en-US/`), and F-Droid submission files (`fdroid/io.github.syedmsidsm.smscanner.yml`, `fdroid/MERGE_REQUEST.md`).

## 0.14.0-beta.1 (Block 14 — F-Droid Version)

- Disabled Google `dependenciesInfo` signing-block metadata and enabled deterministic archive ordering in `app/build.gradle.kts` for reproducible F-Droid builds, plus `-PfdroidUnsigned=true` support for F-Droid's build server.
- Updated `.github/workflows/release.yml` to also build and attach `SMscanner-<version>-fdroid.apk` alongside the GitHub APK and `SHA256SUMS`.
- Added Fastlane store listing (`fastlane/metadata/android/en-US/`: title, short/full descriptions, 5 screenshots, changelog) and F-Droid submission files (`fdroid/io.github.syedmsidsm.smscanner.yml`, `fdroid/MERGE_REQUEST.md`).

## 0.13.0 (Block 13 — Screenshot Card)

- Closed Block 13 after owner verification on Samsung Galaxy S24 Ultra: one-time **"Show new screenshots here?"** card on Home (`ALLOW` / `NO THANKS`), `ScreenshotFinder` + live MediaStore observer for the single newest screenshot from the last 10 minutes, floating **"New screenshot · Tap to scan it"** card above the camera button with persistent `✕` dismissal (last 50 IDs) and direct handoff to Review & filters, and **Settings › Camera & scanning › SCREENSHOTS › Offer new screenshots** with Android 14+ selected-photos-only summary.

## 0.13.0-beta.1 (Block 13 — Screenshot Card)

- Added the one-time **"Show new screenshots here?"** card on Home (`ALLOW` / `NO THANKS`), never nagging after refusal.
- Added `ScreenshotFinder` and live MediaStore observer to detect the single newest screenshot from the last 10 minutes, plus the floating **"New screenshot · Tap to scan it"** card above the camera button with persistent `✕` dismissal (last 50 IDs) and direct handoff to Review & filters.
- Added **Settings › Camera & scanning › SCREENSHOTS › Offer new screenshots** with Android 14+ selected-photos-only explanation.

## 0.12.0 (Block 12 — New-Version Notice and In-App Update)

- Closed Block 12 after owner verification on Samsung Galaxy S24 Ultra and S15 security review (`docs/security/block-12.md`): GitHub-flavor-only daily update checker (`UpdateCheckWorker`, `UpdateReleaseParser`, `FlavorUpdateChecker`), 4-point S6 APK verifier (`UpdateApkVerifier`: SHA-256 against `SHA256SUMS`, package name, signing certificate equality, strictly higher `versionCode`, delete on failure), **Settings › Online & updates** (`OnlineUpdatesScreen`) with *"Tell me when a new version is out"*, *"Include test versions"*, *"Check now"*, and Holo dialogs, while keeping the F-Droid flavor completely free of `INTERNET`, `REQUEST_INSTALL_PACKAGES`, and update UI.

## 0.12.0-beta.1 (Block 12 — New-Version Notice and In-App Update)

- Added daily GitHub release update checker (`UpdateCheckWorker`, `UpdateReleaseParser`, `FlavorUpdateChecker`) for the GitHub flavor only (F-Droid stays completely free of update permissions and UI).
- Added 4-point S6 APK verification (`UpdateApkVerifier`): SHA-256 against `SHA256SUMS`, package name, signing certificate equality, and strictly higher `versionCode`, deleting any rejected file immediately.
- Added **Settings › Online & updates** (`OnlineUpdatesScreen`) with *"Tell me when a new version is out"*, *"Include test versions"*, *"Check now"*, and Holo dialogs for New version, Downloading, Allow installs once, and Verification failed, plus S15 security review (`docs/security/block-12.md`) and `Block12UpdateSecurityTest`.

## 0.11.0 (Block 11 — App Lock)

- Closed Block 11 after owner verification on Samsung Galaxy S24 Ultra: **App lock** (`AppLockCrypto`, `AppLockStore`, `BiometricHelper`, `AppLockScreens`) with 4–8 digit PIN, S8 easy-PIN warning (`USE IT | CHANGE`), PBKDF2-HMAC-SHA256 hashing (≥ 120,000 iterations tuned ~300 ms, 16-byte random salt, constant-time compare), 12-char recovery code (`XXXX-XXXX-XXXX`), persistent exponential lock-out after 5 wrong tries (30 s doubling up to 1 hour, surviving restarts), Android `BiometricPrompt` (`BIOMETRIC_STRONG`) fingerprint unlock, configurable `Lock again after` (`Immediately` / `1 minute` / `5 minutes`), `FLAG_SECURE` (`Hide in recent apps`), per-document Lock/Unlock with top-right black lock badge on Home (List + Grid), search exclusion, mirror copy removal, and the honest S8 note in **About SMscanner**.

## 0.11.0-beta.1 (Block 11 — App Lock)

- Added **App lock** (`AppLockCrypto`, `AppLockStore`, `BiometricHelper`, `AppLockScreens`): 4–8 digit PIN with S8 easy-PIN warning (`USE IT | CHANGE`), PBKDF2-HMAC-SHA256 hashing (≥ 120,000 iterations tuned ~300 ms, 16-byte random salt, constant-time compare), 12-character recovery code (`XXXX-XXXX-XXXX`), persistent exponential lock-out after 5 wrong tries (30 s doubling up to 1 hour, surviving app restarts), Android `BiometricPrompt` (`BIOMETRIC_STRONG`) fingerprint unlock, configurable `Lock again after` (`Immediately` / `1 minute` / `5 minutes`), and `FLAG_SECURE` (`Hide in recent apps`).
- Added **per-document locking** (Lock / Unlock in Home `⋮` menu, locked placeholder thumbnail, PIN/fingerprint unlock prompt on open/share, Documents-folder mirror removal, excluded from search) and the honest S8 note on **About SMscanner**.

## 0.10.0 (Block 10 — Backup and Restore)

- Closed Block 10 after owner verification on Samsung Galaxy S24 Ultra and S15 security review (`docs/security/block-10.md`): one-file `.smbackup` Format v1 (`docs/backup-format.md`) backup & additive restore (`BackupManager`, `BackupArchive`, `BackupDtos`) with S1/S2 hardened validation and legacy Abdul's Scanner `.zip` import, optional AES-256-GCM password encryption (`BackupCrypto`, PBKDF2-HMAC-SHA256 ≥ 310,000 iterations, authenticated header AAD), weekly **Automatic backup** (`AutoBackupWorker`, SAF folder picker, configurable Day, Time picker, Keep count `1/3/5/10/All`, failure notification + Home red banner with `FIX`), and Holo **Settings › Backup & restore** + **Automatic backup** screens (`BackupScreens.kt`).

## 0.10.0-beta.1 (Block 10 — Backup and Restore)

- Added one-file `.smbackup` backup and additive restore (`BackupManager`, `BackupArchive`, `BackupDtos`) supporting SMscanner Format v1 (`docs/backup-format.md`) and legacy Abdul's Scanner v1 `.zip` import with strict S1/S2 validation.
- Added optional AES-256-GCM backup encryption (`BackupCrypto`, PBKDF2-HMAC-SHA256 ≥ 310,000 iterations, authenticated header AAD) with password creation and unlock dialogs.
- Added weekly **Automatic backup** (`AutoBackupWorker`, SAF folder picker, keep last 3 matching our pattern, skip when unchanged, battery/storage constraints, failure notification, and red Home banner with `FIX`).
- Added **Settings › Backup & restore** and **Automatic backup** screens (`BackupScreens.kt`) plus security review (`docs/security/block-10.md`) and `Block10BackupSecurityTest`.

## 0.09.0 (Block 9 — Settings and Theme)

- Closed Block 9 after owner verification on Samsung Galaxy S24 Ultra: full Holo **Settings** screens (`SettingsHomeScreen`, `CameraSettingsScreen`, `ReadingSettingsScreen`, `DocumentsSettingsScreen`, and `AboutScreen`) opened from the Home gear icon, instant DataStore persistence with live row summaries, **Dark / Light / Same as phone** Holo theme across Home, Manage tags, Recycle bin, Document, Text view, Settings, and About (keeping Camera & Crop black and scanned pages white), and **About SMscanner** with AGPL-3.0 licence, Source code, Privacy policy, Open-source licences (`NOTICE`), and Send feedback links.

## 0.09.0-beta.1 (Block 9 — Settings and Theme)

- Added the Holo **Settings** screens (`SettingsHomeScreen`, `CameraSettingsScreen`, `ReadingSettingsScreen`, `DocumentsSettingsScreen`, and `AboutScreen`) opened from the gear icon at the top-left of Home, with instant DataStore persistence and live current-value summaries under every row.
- Added the **Theme** picker (**Dark**, **Light**, **Same as phone**) applying Holo Light and Dark tokens live across Home, Manage tags, Recycle bin, Document, Text view, Settings, and About (while keeping Camera & Crop black and scanned pages white) and matching Android status/navigation bar icon contrast.
- Added **About SMscanner** with version, AGPL-3.0 licence, Source code, Privacy policy, Open-source licences (`NOTICE`), and Send feedback links.

## 0.08.0 (Block 8 — Reading Text and the Text View)

- Closed Block 8 after owner verification on Samsung Galaxy S24 Ultra: background offline OCR (`ReadTextWorker` + `OcrCoordinator` with ML Kit Latin on GitHub English and Tesseract 5 `tessdata_fast` on F-Droid/Arabic/Urdu/Kannada/mixed pages), top-to-bottom block reading order & low-confidence noise filtering (`ReadingOrderFormatter`), full-resolution smart-contrast OCR, invisible searchable PDF text layer (`PdfBuilder`), normalized FTS4 + LIKE search across document names and page text with matched snippets on Home, Holo **Text view** (`TextViewScreen` with `VIEW PAGE`, opt-in **`LENS`** handwriting helper with auto-save on return, prominent **`EDIT`**, unsure-word amber underlines + Fix Word popup, Find bar with `‹ ›` auto-scroll, `READ IN…` language & Lens re-read, and `COPY ALL · SHARE · SAVE AS` `.txt`/`.docx`), plus reading-text status and **Name from this page** (`USE | ✕`) on both Review and Document screens.

## 0.08.0-beta.1 (Block 8 — Reading Text and the Text View)

- Added background offline OCR (`ReadTextWorker` + `OcrCoordinator` using D26 winners: ML Kit Latin on GitHub English and Tesseract 5 `tessdata_fast` for F-Droid/Arabic/Urdu/Kannada/mixed pages), resumable page-by-page with per-page word boxes saved in `ocr/{pageId}.json`.
- Added an invisible searchable PDF text layer (`RenderingMode.NEITHER`) in `PdfBuilder` using bundled Unicode TTF fonts positioned word-by-word at each OCR box.
- Ported `SearchNormalizer` (Arabic/Urdu letter variants, diacritics, Arabic-Indic/Persian digits) and upgraded Home search to search across both document names and page text with matched snippets (never returning locked/deleted documents).
- Added the Holo **Text view** (`TextViewScreen`): green `PAGE` headers with `VIEW PAGE` & `EDIT`, automatic RTL/LTR + Noto font rendering, dotted amber underline on uncertain words with tap-to-fix popup (updates text, search index, and PDF), Find bar with match count + `‹ ›`, `READ IN ▾` language re-read, and `COPY ALL · SHARE · SAVE AS` (`.txt` UTF-8 or `.docx` via `DocxExporter` with page breaks and RTL `<w:bidi/>` paragraphs).
- Added reading-text progress banner, **Name from this page** suggestion bar (`USE | ✕`), **More › Text**, and **Share › Text** on `DocumentScreen`.

## 0.07.0 (Block 7 — Home, Tags, Search by Name, Recycle Bin)

- Closed Block 7 after owner verification on Samsung Galaxy S24 Ultra: full Holo **Home screen** (List & Grid views remembered, `ALL DOCS (n) ▾` filter with tags & live counts, Sort remembered, Select mode `TAGS · SHARE · DELETE`, `⋮` menu with Rename / Tags / Share PDF / Move to recycle bin + 5 s Undo bar, Arabic/Urdu/Kannada script rendering with bundled Noto fonts, FTS4 live Search by name, Empty state with Camera + Import from Gallery), **Manage tags**, **Recycle bin** + daily 30-day `TrashPurgeWorker`, plus scanner polish (improved book-cover edge detection, live-quad Auto Crop fallback, smooth `TextureView` + 120–160 ms exit transition, and background pre-warming of CameraX + shared DocAligner singleton for fast startup).

## 0.07.0-beta.1 (Block 7 — Home, Tags, Search by Name, Recycle Bin)

- Built the full Holo **Home screen** (`HomeScreen`): List and Grid views (remembered), `"ALL DOCS (n) ▾"` tag filter menu (`All docs`, `Ungrouped`, tags A–Z with live counts, `Manage tags`, `Recycle bin`), Sort menu (`Last changed`, `Date created`, `Name A to Z`, remembered), Select mode (`TAGS · SHARE · DELETE`), and per-document `⋮` menu (`Rename`, `Tags`, `Share PDF`, `Move to recycle bin` with 5 s Undo bar).
- Added automatic script/direction rendering on document names for English, Arabic, Urdu, and Kannada using the bundled Noto fonts.
- Added live **Search by name** using the FTS4 search index (cancelling prior queries on every keystroke, updating index on rename, and excluding locked/deleted docs).
- Added **Manage tags** (`ManageTagsScreen`: create, rename, delete tags with document counts) and **Recycle bin** (`RecycleBinScreen`: 30-day retention with amber ≤ 3-day badge, Restore, Delete forever, Empty bin, and daily `TrashPurgeWorker` using `SafePaths`).
- Updated Empty Home state with the **Import from Gallery** button alongside the green Camera button.

## 0.06.0 (Block 6 — Saving and the Document Screen)

- Closed Block 6 after owner verification on Samsung Galaxy S24 Ultra: atomic document saving (`AddPagesUseCase`, Room `DocumentDao`/`PageDao`, `FileStore`, `MirrorStore`), PdfBox-Android 2.0.27.0 PDF builder + `PdfRebuildWorker` with 8 standard page sizes (`Auto`, `A4`, `A3`, `A5`, `B5`, `Letter`, `Legal`, `Business Card`), Holo **Document screen** (Pencil rename, long-press & drag reorder, Select mode with Share / Save to Gallery / Move / Delete + 5 s Undo / Copy, Share sheet for PDF / Pictures / Long image via read-only `FileProvider`, **EDIT** button to reopen saved documents in Review, More menu with Save PDF to phone / Print / Page size / Move to recycle bin), zoomable/swipeable **Page viewer**, **Original** as default filter, strict downscaling in `decodeThumbnail` (no OOM on full uncropped shots), clean `discardAllSessions()`, and live Camera button + saved documents list on Home.

## 0.06.0-beta.1 (Block 6 — Saving and the Document Screen)

- Added atomic document saving (`AddPagesUseCase`, Room `DocumentDao`/`PageDao`, `FileStore`, `MirrorStore`) storing untouched originals, cropped sources, rendered pages, and 360 px thumbnails inside private storage (`SafePaths`).
- Added real PDF generation (`PdfBuilder` with PdfBox-Android 2.0.27.0 + `PdfRebuildWorker` via WorkManager) supporting A4 / Letter / Auto page sizes and Small / Balanced / Best quality presets.
- Added the Holo **Document screen** (`DocumentScreen`): document title with Pencil rename, Select mode (`Share · Save to Gallery · Move · Delete · Copy` with 5 s Undo bar), 2-column page grid with `01`–`03` badges, long-press & drag page reordering, dashed "Tap to add new pages" tile, **Share sheet** (PDF, Pictures, Long image via read-only `FileProvider`), **More menu** (Rename, Save PDF to phone, Print via Android system Print, Page size, Move to recycle bin), and full-screen zoomable/swipeable **Page viewer** (`PageViewerScreen`).
- Made the green **Camera button live** in both debug and release builds, with saved documents listed on Home.

## 0.05.0 (Block 5 — Review and Filters)

- Closed Block 5 after owner verification on Samsung Galaxy S24 Ultra: all 7 document filters (`No shadow` Beta, `Original`, `Lighten`, `Magic Color`, `Grayscale`, `B&W`, `Eco`) + `FiltersTest` + `RenderPipeline`; OKEN/Holo **Review screen** with smooth `HorizontalPager` sliding transitions, editable document name, fast `✓ DONE` saving (2400 px ~300 DPI A4 with `SAVING…` indicator), corner Bin delete + 5 s Undo bar, blurry-page warning, long-press Arrange pages, `Apply to all pages`, live 7-filter strip, crisp 24 dp bottom icons (`RETAKE · ADD · LEFT · CROP`), non-destructive Retake (pressing Back midway keeps the original photo), and stabilized live camera green outline.

## 0.05.0-beta.1 (Block 5 — Review and Filters)

- Ported all 7 document filters in OKEN order (`No shadow` Beta, `Original`, `Lighten`, `Magic Color` default, `Grayscale`, `B&W`, `Eco`) with unit tests (`FiltersTest`) and the full `RenderPipeline`.
- Added the OKEN/Holo **Review screen** (`ReviewScreen`): editable document name (`New Doc dd-MM-yyyy HH.mm`), green `✓ DONE`, swipe or `‹ 1/3 ›` page switcher, corner bin delete with 5-second Gmail-style **UNDO** bar, blurry-page amber warning (`RETAKE | KEEP`), long-press **Arrange pages**, **Apply to all pages**, live 7-filter thumbnail strip, and bottom actions (**RETAKE · ADD · LEFT · CROP**).
- Wired Camera thumbnail → Review, Crop Continue (`After every photo`) → Review, and Review `✓ DONE` → renders all pages with chosen crop, rotation, and filter.

## 0.04.0 (Block 4 — Crop Screen)

- Closed Block 4 after owner verification on Samsung Galaxy S24 Ultra: full-screen OKEN/Holo Crop screen with 8 smooth 120 Hz handles (corners + parallel-moving edges), `systemGestureExclusion()` side clearance, 2.6× magnifier away from your finger, snap-on-release, live red crossing guard, Auto Crop / Retake / Continue, Back Discard dialog, OpenCV perspective straightening keeping untouched originals, and all 3 `Crop screen after a photo` modes.

## 0.04.0-beta.1 (Block 4 — Crop Screen)

- Added the full-screen OKEN/Holo **Crop screen** (`CropScreen`) with 8 draggable handles (4 corners + 4 parallel-moving edge middles), 2.6× circular magnifier with crosshair positioned away from your finger, and edge snapping.
- Added perspective correction (`PerspectiveWarper`, OpenCV `warpPerspective`) that flattens and straightens every scanned page while keeping the untouched original photo so you can always re-crop later.
- Added all 6 board states: unclear-edge banner (fades after 3 s), no-page banner, Auto Crop toggle (off = whole photo, on = detected corners), red outline + disabled Continue when corners cross, Retake (deletes photo and returns to Camera), and Back → "Discard this photo?" confirmation.
- Wired all 3 `Crop screen after a photo` modes (`Only when unsure` default, `After every photo`, `Never`); clear pages auto-crop & straighten immediately when Auto Crop is on.

## 0.03.0 (Block 3 — Finding Page Edges & Auto Shutter)

- Closed Block 3 after owner verification on Samsung Galaxy S24 Ultra: hybrid **DocAligner LCNet100** (Apache-2.0, 4.55 MB, running natively inside OpenCV 4.14.0 DNN with dim-light auto-gain lift) + high-confidence OpenCV fallback inside the OKEN/Holo camera UI (14/14 passed across normal and 35% dark-room scenes, 0 false positives on empty rooms).
- Wired **Google ML Kit Document Scanner 16.0.0** behind the flavor-specific `GoogleScanner` interface (GitHub flavor only, ready as a Settings backup choice; F-Droid remains 100% Google-free).
- Added 120 Hz corner-animated green outline, 0.8 s auto-shutter progress ring, anti-duplicate page-change gate, and saved normalized corners + confidence + `unsure` flag on every captured page.

## 0.03.0-beta.1 (Block 3 — Finding Page Edges & Auto Shutter)

- Added real-time page-edge detection (`OpenCvEdgeFinder`, OpenCV 4.14.0 Apache-2.0) running at ~10–12 fps on the camera preview with smooth corner interpolation and a live green page outline.
- Added hands-free **Auto shutter**: when a page is steady (< 2% corner movement for ~0.8 s) and sharp, a green progress ring fills around the shutter button and takes the photo automatically; waits 1.5 s and for the page to move or leave so the same page is never captured twice.
- Added edge-based live hints (`Searching for a page…`, `Move closer`, `Move farther`, `Hold still…`, `Capturing…`) alongside dark/glare/blur warnings.
- Saved detected corners, confidence, and the `unsure` flag with every captured/imported photo (shown as green/amber outlines in the debug Session Photos list).
- Benchmarked on Samsung Galaxy S24 Ultra (`docs/benchmarks/edges-2026-11-28.md`): 7/7 golden scenes passed (0.48% average corner error, 14.4 ms/frame live).
- Enabled compressed native library packaging (`useLegacyPackaging = true`), keeping release APKs compact (**40.88 MB** GitHub / **31.61 MB** F-Droid).

## 0.02.0 (Block 2 — Camera)

- Closed Block 2 after owner verification on Samsung Galaxy S24 Ultra: full-screen CameraX 1.7.0 camera with portrait lock, 4-way upright EXIF saving, 24 dp top bar icons in OKEN order, Android Files picker for `Import Files`, Gallery picker for `Import`, centered shutter button, live quality hints & `CaptureGuidance`, persistent `ScanSessionStore` with unfinished-scan recovery and discard confirmation, and camera permission screen.

## 0.02.0-beta.1 (Block 2 — Camera)

- Added the full-screen Camera screen (CameraX 1.7.0) with portrait lock, smooth 4-way icon/hint rotation, tap-to-focus, and upright EXIF photo saving in all 4 orientations.
- Added the 5-icon top bar in OKEN order: Flash (Auto · On · Off · Torch, turning Torch off on exit), Photo size (real 4:3 resolutions from your camera), Filter (7 filters with Magic Color default and No shadow Beta), Grid (3×3 overlay), and Camera Settings panel (`Auto shutter`, `Auto crop images`, `Crop screen after a photo`, `Mute mode`).
- Added live brightness, glare, and steadiness hints plus the pure-Kotlin capture guidance state machine (`CaptureGuidance`) and unit tests.
- Added persistent scan sessions (`filesDir/scan-session/` with atomic JSON) so captured pages survive app restarts, with the "Continue your unfinished scan?" dialog on Home and "Discard N pages?" dialog on exit.
- Added `Import` (Android Photo Picker) and `Import Files` (images), shutter sound / mute mode, hardware volume-key shutter, and the "Camera access is off" permission screen.
- Debug builds include the green Camera button on Home and the Session Photos viewer so you can test Block 2; release builds keep the Camera button hidden until saving is ready in Block 6.

## 0.01.0 (Block 1 — Reading Benchmark)

- Finalized offline OCR engine selection on Samsung Galaxy S24 Ultra (decision D26): ML Kit Latin for English (GitHub version) and Tesseract 5 `tessdata_fast` (10.06 MB total) for English (F-Droid & mixed pages), Arabic, Kannada, and Urdu (Beta).

## 0.01.0-beta.1 (Block 1 — Reading Benchmark)

- Measured OCR engines on Samsung Galaxy S24 Ultra across English, Arabic, Urdu, and Kannada (full results in `docs/benchmarks/ocr-2026-11-27.md`).
- Bundled the winning offline readers: **ML Kit Latin** for English (GitHub version) and **Tesseract 5 (`tessdata_fast`, 10.06 MB total)** for English (F-Droid & mixed pages), Arabic, Kannada, and Urdu (marked Beta).
- Removed losing candidates (PaddleOCR ONNX and `tessdata_best`) to keep the app fast and compact.
- Kept the debug-only Holo OCR Benchmark screen and CER/WER scoring tests for future re-runs.

## 0.00.0 (Block 0 — Foundation)

- First signed foundation release of SMscanner: approved D2 adaptive + monochrome icon, first-launch opening animation, three welcome pages, dark Holo empty Home screen, bundled Roboto & Noto fonts (Arabic, Urdu, Kannada), opt-in crash report dialog, Room database v1, DataStore settings, AGPL-3.0 licence, privacy & security policies, SHA-256 dependency verification, and GitHub/F-Droid CI builds.

## 0.00.0-beta.2 (Block 0 — Upgrade Test)

- Version bump (`versionCode` 2) to verify installing an update over `0.00.0-beta.1` keeps your first-run choices without showing the welcome pages again.

## 0.00.0-beta.1 (Block 0 — Foundation)

- First installable build of SMscanner with the approved D2 app icon (white viewfinder corners, green/white SM, and Android 13+ monochrome themed icon).
- Opening scan-line animation on first launch (and straight to Home on later launches).
- Three first-run welcome pages introducing scanning, four-language reading (English, Arabic, Urdu, Kannada), and offline privacy — with the optional "Tell me when a new version is out" tick on the GitHub version.
- Empty Home screen ("No documents yet") in the dark Android 2012 Holo look, with bundled Roboto and Noto fonts.
- Opt-in crash report dialog: if SMscanner ever closes unexpectedly, the next launch lets you review and share a technical-only report (never any document names or text).
- Full open-source repository setup: AGPL-3.0 licence, plain-English privacy policy, security policy, Gradle SHA-256 dependency verification, and automated GitHub Actions builds for both GitHub and F-Droid versions.
