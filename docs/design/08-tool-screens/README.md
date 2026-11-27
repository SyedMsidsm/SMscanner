# 08 Tool screens

Design for SMscanner, used in block 18–25, 27 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

> Designed 27 November 2026: every tool’s own screen and Workflows. **Waiting for the owner’s approval**: approve this canvas (or each block’s boards) before building from it.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/LWVtBSkW3miZkPRcfxAtNx

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Split | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Remove pages | [RemovePages.png](boards/RemovePages.png) | [RemovePages.html](boards/RemovePages.html) |
| 3 | 3 · Extract pages | [ExtractPages.png](boards/ExtractPages.png) | [ExtractPages.html](boards/ExtractPages.html) |
| 4 | 4 · Organize pages | [OrganizePages.png](boards/OrganizePages.png) | [OrganizePages.html](boards/OrganizePages.html) |
| 5 | 5 · Rotate | [Rotate.png](boards/Rotate.png) | [Rotate.html](boards/Rotate.html) |
| 6 | 6 · QR code: a link | [QrResult.png](boards/QrResult.png) | [QrResult.html](boards/QrResult.html) |
| 7 | 7 · QR code: Wi-Fi | [QrWifi.png](boards/QrWifi.png) | [QrWifi.html](boards/QrWifi.html) |
| 8 | 8 · QR history | [QrHistory.png](boards/QrHistory.png) | [QrHistory.html](boards/QrHistory.html) |
| 9 | 9 · ID card result | [IdCardResult.png](boards/IdCardResult.png) | [IdCardResult.html](boards/IdCardResult.html) |
| 10 | 10 · Book: split at the fold | [BookSplit.png](boards/BookSplit.png) | [BookSplit.html](boards/BookSplit.html) |
| 11 | 11 · Collage | [Collage.png](boards/Collage.png) | [Collage.html](boards/Collage.html) |
| 12 | 12 · Translate to | [TranslateTo.png](boards/TranslateTo.png) | [TranslateTo.html](boards/TranslateTo.html) |
| 13 | 13 · Translating | [Translating.png](boards/Translating.png) | [Translating.html](boards/Translating.html) |
| 14 | 14 · Translation in the Text view | [TranslationResult.png](boards/TranslationResult.png) | [TranslationResult.html](boards/TranslationResult.html) |
| 15 | 15 · Pictures to PDF | [PicturesToPdf.png](boards/PicturesToPdf.png) | [PicturesToPdf.html](boards/PicturesToPdf.html) |
| 16 | 16 · Word / Excel / PowerPoint to PDF | [OfficeToPdf.png](boards/OfficeToPdf.png) | [OfficeToPdf.html](boards/OfficeToPdf.html) |
| 17 | 17 · Web page to PDF | [WebToPdf.png](boards/WebToPdf.png) | [WebToPdf.html](boards/WebToPdf.html) |
| 18 | 18 · PDF to JPG | [PdfToJpg.png](boards/PdfToJpg.png) | [PdfToJpg.html](boards/PdfToJpg.html) |
| 19 | 19 · PDF to Word | [PdfToWord.png](boards/PdfToWord.png) | [PdfToWord.html](boards/PdfToWord.html) |
| 20 | 20 · PDF to Excel | [PdfToExcel.png](boards/PdfToExcel.png) | [PdfToExcel.html](boards/PdfToExcel.html) |
| 21 | 21 · PDF to PowerPoint | [PdfToPpt.png](boards/PdfToPpt.png) | [PdfToPpt.html](boards/PdfToPpt.html) |
| 22 | 22 · PDF to Markdown | [PdfToMarkdown.png](boards/PdfToMarkdown.png) | [PdfToMarkdown.html](boards/PdfToMarkdown.html) |
| 23 | 23 · PDF to PDF/A | [PdfToPdfa.png](boards/PdfToPdfa.png) | [PdfToPdfa.html](boards/PdfToPdfa.html) |
| 24 | 24 · Page numbers | [PageNumbers.png](boards/PageNumbers.png) | [PageNumbers.html](boards/PageNumbers.html) |
| 25 | 25 · Watermark (tool) | [WatermarkTool.png](boards/WatermarkTool.png) | [WatermarkTool.html](boards/WatermarkTool.html) |
| 26 | 26 · Crop pages | [CropPages.png](boards/CropPages.png) | [CropPages.html](boards/CropPages.html) |
| 27 | 27 · Fill a form | [Forms.png](boards/Forms.png) | [Forms.html](boards/Forms.html) |
| 28 | 28 · Compress | [Compress.png](boards/Compress.png) | [Compress.html](boards/Compress.html) |
| 29 | 29 · Repair | [Repair.png](boards/Repair.png) | [Repair.html](boards/Repair.html) |
| 30 | 30 · Repaired | [RepairDone.png](boards/RepairDone.png) | [RepairDone.html](boards/RepairDone.html) |
| 31 | 31 · Make searchable | [MakeSearchable.png](boards/MakeSearchable.png) | [MakeSearchable.html](boards/MakeSearchable.html) |
| 32 | 32 · Protect | [Protect.png](boards/Protect.png) | [Protect.html](boards/Protect.html) |
| 33 | 33 · Unlock | [Unlock.png](boards/Unlock.png) | [Unlock.html](boards/Unlock.html) |
| 34 | 34 · Redact | [Redact.png](boards/Redact.png) | [Redact.html](boards/Redact.html) |
| 35 | 35 · Redact: confirm | [RedactConfirm.png](boards/RedactConfirm.png) | [RedactConfirm.html](boards/RedactConfirm.html) |
| 36 | 36 · Compare | [Compare.png](boards/Compare.png) | [Compare.html](boards/Compare.html) |
| 37 | 37 · Workflows | [Workflows.png](boards/Workflows.png) | [Workflows.html](boards/Workflows.html) |
| 38 | 38 · Edit a workflow | [WorkflowEdit.png](boards/WorkflowEdit.png) | [WorkflowEdit.html](boards/WorkflowEdit.html) |
| 39 | 39 · Add a step | [WorkflowAddStep.png](boards/WorkflowAddStep.png) | [WorkflowAddStep.html](boards/WorkflowAddStep.html) |
| 40 | 40 · A step’s options | [WorkflowStepOptions.png](boards/WorkflowStepOptions.png) | [WorkflowStepOptions.html](boards/WorkflowStepOptions.html) |
| 41 | 41 · Running a workflow | [WorkflowRunning.png](boards/WorkflowRunning.png) | [WorkflowRunning.html](boards/WorkflowRunning.html) |
| 42 | 42 · Workflow done | [WorkflowDone.png](boards/WorkflowDone.png) | [WorkflowDone.html](boards/WorkflowDone.html) |
| 43 | 43 · A step couldn’t finish | [WorkflowFailed.png](boards/WorkflowFailed.png) | [WorkflowFailed.html](boards/WorkflowFailed.html) |

### 1 · Split

<img src="boards/Main.png" alt="1 · Split" width="300">

### 2 · Remove pages

<img src="boards/RemovePages.png" alt="2 · Remove pages" width="300">

### 3 · Extract pages

<img src="boards/ExtractPages.png" alt="3 · Extract pages" width="300">

### 4 · Organize pages

<img src="boards/OrganizePages.png" alt="4 · Organize pages" width="300">

### 5 · Rotate

<img src="boards/Rotate.png" alt="5 · Rotate" width="300">

### 6 · QR code: a link

<img src="boards/QrResult.png" alt="6 · QR code: a link" width="300">

### 7 · QR code: Wi-Fi

<img src="boards/QrWifi.png" alt="7 · QR code: Wi-Fi" width="300">

### 8 · QR history

<img src="boards/QrHistory.png" alt="8 · QR history" width="300">

### 9 · ID card result

<img src="boards/IdCardResult.png" alt="9 · ID card result" width="300">

### 10 · Book: split at the fold

<img src="boards/BookSplit.png" alt="10 · Book: split at the fold" width="300">

### 11 · Collage

<img src="boards/Collage.png" alt="11 · Collage" width="300">

### 12 · Translate to

<img src="boards/TranslateTo.png" alt="12 · Translate to" width="300">

### 13 · Translating

<img src="boards/Translating.png" alt="13 · Translating" width="300">

### 14 · Translation in the Text view

<img src="boards/TranslationResult.png" alt="14 · Translation in the Text view" width="300">

### 15 · Pictures to PDF

<img src="boards/PicturesToPdf.png" alt="15 · Pictures to PDF" width="300">

### 16 · Word / Excel / PowerPoint to PDF

<img src="boards/OfficeToPdf.png" alt="16 · Word / Excel / PowerPoint to PDF" width="300">

### 17 · Web page to PDF

<img src="boards/WebToPdf.png" alt="17 · Web page to PDF" width="300">

### 18 · PDF to JPG

<img src="boards/PdfToJpg.png" alt="18 · PDF to JPG" width="300">

### 19 · PDF to Word

<img src="boards/PdfToWord.png" alt="19 · PDF to Word" width="300">

### 20 · PDF to Excel

<img src="boards/PdfToExcel.png" alt="20 · PDF to Excel" width="300">

### 21 · PDF to PowerPoint

<img src="boards/PdfToPpt.png" alt="21 · PDF to PowerPoint" width="300">

### 22 · PDF to Markdown

<img src="boards/PdfToMarkdown.png" alt="22 · PDF to Markdown" width="300">

### 23 · PDF to PDF/A

<img src="boards/PdfToPdfa.png" alt="23 · PDF to PDF/A" width="300">

### 24 · Page numbers

<img src="boards/PageNumbers.png" alt="24 · Page numbers" width="300">

### 25 · Watermark (tool)

<img src="boards/WatermarkTool.png" alt="25 · Watermark (tool)" width="300">

### 26 · Crop pages

<img src="boards/CropPages.png" alt="26 · Crop pages" width="300">

### 27 · Fill a form

<img src="boards/Forms.png" alt="27 · Fill a form" width="300">

### 28 · Compress

<img src="boards/Compress.png" alt="28 · Compress" width="300">

### 29 · Repair

<img src="boards/Repair.png" alt="29 · Repair" width="300">

### 30 · Repaired

<img src="boards/RepairDone.png" alt="30 · Repaired" width="300">

### 31 · Make searchable

<img src="boards/MakeSearchable.png" alt="31 · Make searchable" width="300">

### 32 · Protect

<img src="boards/Protect.png" alt="32 · Protect" width="300">

### 33 · Unlock

<img src="boards/Unlock.png" alt="33 · Unlock" width="300">

### 34 · Redact

<img src="boards/Redact.png" alt="34 · Redact" width="300">

### 35 · Redact: confirm

<img src="boards/RedactConfirm.png" alt="35 · Redact: confirm" width="300">

### 36 · Compare

<img src="boards/Compare.png" alt="36 · Compare" width="300">

### 37 · Workflows

<img src="boards/Workflows.png" alt="37 · Workflows" width="300">

### 38 · Edit a workflow

<img src="boards/WorkflowEdit.png" alt="38 · Edit a workflow" width="300">

### 39 · Add a step

<img src="boards/WorkflowAddStep.png" alt="39 · Add a step" width="300">

### 40 · A step’s options

<img src="boards/WorkflowStepOptions.png" alt="40 · A step’s options" width="300">

### 41 · Running a workflow

<img src="boards/WorkflowRunning.png" alt="41 · Running a workflow" width="300">

### 42 · Workflow done

<img src="boards/WorkflowDone.png" alt="42 · Workflow done" width="300">

### 43 · A step couldn’t finish

<img src="boards/WorkflowFailed.png" alt="43 · A step couldn’t finish" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Organize (block 18)

#### Organize tools

All of them start with the common flow on the Tools canvas (where the files come from › pick › this screen › progress › done). The result is a new document; the original stays unless "Keep the original" is unticked (Split) or the result screen says otherwise.

• Split: by page ranges ("1-3, 4-10"; a wrong range turns the field red: "Pages go from 1 to 10"), every N pages (a number field appears), or every page. The RESULT list updates as you type; the button names how many documents.
• Remove pages and Extract pages open the same 3-column grid as Organize, in select mode. The button counts the ticked pages and is off at 0. Removing every page is refused: "A document needs at least one page."
• Organize pages: long-press and drag to move; tap to select; Rotate (90° right per tap), Blank page (white page after the selection, same size), Duplicate, Delete. SAVE writes it; CANCEL asks "Discard your changes?" if anything changed.
• Rotate: all pages or the ticked ones; LEFT 90°, RIGHT 90°, 180°. Phone PDFs are rotated without re-encoding (page rotation setting), so quality never drops.

### Section: Scan tools (block 19)

#### Scan tools

• QR code: opens by itself when the camera's QR Code mode reads a code (or Import reads one from a picture). The card shows the kind and the full content. Links never open without a tap, and the full address is shown. Actions by kind: link (OPEN LINK, COPY, SHARE), Wi-Fi (JOIN NETWORK through Android, COPY PASSWORD, password hidden until SHOW), phone (CALL, COPY), email (WRITE EMAIL, COPY), SMS (SEND SMS), location (OPEN MAP), contact (ADD CONTACT), text (COPY, SHARE).
• QR history: newest first, kept on the phone, included in backups. Swipe a row away to delete it; the bin clears all ("Clear all 7 codes?" CANCEL | CLEAR).
• ID card: after front and back are taken (camera boards 11), this result: one A4 page with both sides at 85.6 × 54 mm, or two pages. Retake the back or front from here. Saved with the tag ID Card.
• Book: each photo of an open book shows this screen when the fold is found with low confidence (otherwise it is split automatically and the screen is skipped, like the crop screen). Drag the dashed line; A/B shows the page order; RIGHT TO LEFT swaps it.
• To text: no screen of its own; the camera's To Text mode opens the Text view after Done.
• Collage: from Tools or the Document screen (pages chosen). Layouts 2, 4, 6 or 1 big + 2 small; spacing; page size A4 / Letter. Tap a picture to swap it; drag to reorder. The result is a one-page document.

### Section: Translate (block 20, GitHub version)

#### Translate

• Starts from Tools › Translate (pick a document) or the Text view ⋮ › Translate.
• "Translate to" lists the four languages with their own names; the document's own language is greyed out. The first time a language is needed, the "Download Urdu?" dialog from the Tools canvas appears first (about 30 MB, once, Wi-Fi only by default).
• Progress goes page by page with CANCEL; it runs on the phone.
• The result opens in the Text view as a new text document linked to the original: green banner "Translated from Urdu on this phone. It may contain mistakes." ORIGINAL switches to the original text. COPY ALL, SHARE and SAVE AS (.txt or .docx) work as in the Text view. Between two non-English languages it goes through English, and the banner says so.

### Section: Convert to PDF (block 21)

#### Convert to PDF

• Pictures to PDF: pick pictures with Android's photo picker (no permission needed). Drag to reorder; long-press removes one. Page size: A4, Letter, or "Same as the picture". Margins: None, Small, Big. "Read the text" makes the result searchable (on by default when reading is on in Settings).
• Word, Excel and PowerPoint to PDF share one screen; the title and options follow the file type. Word: page size only. Excel: orientation, fit to width, which sheets. PowerPoint: one slide per page, notes not included. The note lists honestly what is kept and what isn't.
• Web page to PDF: http and https only; the preview loads as you type the address (after you stop typing for a second). The one tool that loads a web page; it uses the internet only for that page.

### Section: Convert from PDF (block 22)

#### Convert from PDF

• Results are files (not documents): saved through Android's save screen or shared; JPGs go to the gallery (Pictures/SMscanner) or are shared.
• PDF to JPG: all or chosen pages (the page grid), Standard or High quality.
• PDF to Word: Editable text (paragraphs, headings, simple tables) or Text over the page picture (looks identical, text still copyable). Right-to-left kept.
• PDF to Excel: shows the tables it found before making the file. If none are found: "No tables were found in this PDF." and the button is off.
• PDF to PowerPoint: one slide per page with the page picture; optional editable text boxes; 16:9 or 4:3.
• PDF to Markdown: a preview of the text with headings and lists; saved as .md (UTF-8).
• PDF to PDF/A: lists the checks before converting; a password-protected PDF must be unlocked first. Each result is checked against PDF/A-2b in CI on sample files.

### Section: Edit tools (block 23)

#### Edit tools

• Page numbers: 6 positions, 3 formats, start number, skip the first page, Arabic-Indic digits, size 8–20 pt. The preview updates at once.
• Watermark (tool): the page editor's watermark for several documents or phone PDFs at once. TEXT or PICTURE (pick an image; its strength and size can change), strength 5–60%, diagonal or straight, all pages or chosen pages.
• Crop pages: drag the box or its 8 handles; outside is darkened. ALL PAGES applies the same box to every page; THIS PAGE only to the one shown. RESET returns to the full page. For phone PDFs this sets the crop box; nothing is re-encoded.
• Fill a form: works on PDFs with form fields. Fields are highlighted on the page; tap one to fill it below (text, date, tick box, choice list). ‹ › on the keyboard move between fields. "Flatten when saving" makes the answers part of the page. PDFs without fields: "This PDF has no form fields. To write on it, use Edit PDF › Text."

### Section: Optimize (block 24)

#### Optimize

• Compress: four choices with the estimated size for this document (worked out from its pictures). The target sizes try lower quality, then lower resolution, until the file is small enough; if it can't reach the target: "The smallest it could get was 5.6 MB." with the result kept.
• Repair: for PDFs that won't open. The result says how many pages were recovered; pages that couldn't be are listed. The damaged file is never changed.
• Make searchable: tick the languages on the pages (defaults from Settings). Progress per page; pages that already have text are skipped and counted ("2 pages already had text").

### Section: Security (block 25)

#### Security tools

• Sign has no screen of its own: Tools › Sign picks a phone PDF and opens the page editor's Sign tool (page editor boards 5 and 6); the signed copy is saved next to the original.
• Protect: password at least 6 characters, typed twice; the eye shows it. Optional: block printing, block copying text. AES-256. The password is never stored.
• Unlock: needs the current password; wrong: "That password didn't open the PDF." The copy has no password.
• Redact: MARK TEXT (drag over words; snaps to whole words using the text) or DRAW BOX (any rectangle, also over pictures). Tap a box to select, move, resize or delete it (✕). Swipe between pages. REDACT asks first, then works on a copy: scanned pages get the box burned into the picture and the words removed from the read text; text PDFs have those pages turned into pictures so nothing can be copied back.
• Compare: pick two documents. Pages side by side; amber = changed, red = removed, green = added. The list shows this page's changes; Previous / Next change move through all of them.

### Section: Workflows (block 27)

#### Workflows

• List: four ready-made workflows and your own. ▶ runs one: pick documents (the common pick screen), then it runs with progress and CANCEL. Tap a row to see or edit its steps; ready-made ones can be copied and changed, not deleted.
• Edit: name, up to 5 steps, drag to reorder, ⋮ per step: Options, Remove. "Add a step" lists only tools that are built (Translate only in the GitHub version). A step's options are set once here (for example Compress › Under 2 MB); Protect asks for its password each time the workflow runs, never stored.
• Run: one step after another per document; the result is a new document, originals kept. Cancel leaves no half-made files.
• If a step fails, everything stops, nothing is saved, and the dialog names the step and the reason in plain words.
• No timers, no watched folders: a workflow runs only when you tap ▶.
