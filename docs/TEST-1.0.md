# SMscanner 1.0 — Full Owner Test List

Combined plain-English test checklist covering every block (Blocks 0–28), grouped by area.
Run the full list on your main phone (**Samsung Galaxy S24 Ultra**), then run the core sections (**1, 2, 3, 4, 8**) on a low-RAM Android phone (**3 GB RAM or less**, O28.1) if available.

---

## 1. Opening, Settings, Theme & F-Droid Cleanliness
1. **Fresh start & opening animation:** Opening SMscanner shows the splash animation cleanly and reaches **Home** in under 1.5 s.
2. **Dark & Light themes:** Open **Settings › Theme**, switch to **Light**, check Home, Document, Text view, Tools, and Settings, then switch back to **Dark** (Camera & Crop stay black; pages stay white).
3. **Settings & About:** Check **Settings › About** shows the right version (`1.0.0`), GPL/AGPL-3.0 licence, honest App lock note, and GitHub link opens cleanly.
4. **F-Droid build check:** Verify the F-Droid APK hides **Online & updates**, **Copy to Google Drive**, **Translate**, **Web page to PDF**, and **Google scanner**, and has zero `INTERNET` or `REQUEST_INSTALL_PACKAGES` permissions.

---

## 2. Camera, Page Edges, Crop & Review
5. **Live edge detection & auto-shutter:** Point the camera at a sheet of paper on a dark table, white table, and patterned table — confirm the green outline tracks the page and auto-shutter captures when held still (and stops when turned off). Point at an empty room — confirm it does **not** capture on its own.
6. **Orientations & menus:** Take photos in portrait and landscape; test Flash, HD, Filter, Grid, and Camera settings panel.
7. **Crop screen:** Scan a page on a busy background so Crop opens automatically. Drag a corner and an edge middle (magnifier appears away from your finger). Cross two corners — outline turns red and **Continue** disables. Turn **Auto Crop** off/on, test **Retake**, and **Continue**.
8. **Review & 7 filters:** Scan 3 pages, rename the document, test all 7 filters, toggle **Apply to all pages**, rotate with **Left**, re-crop with **Crop**, delete a page with the corner bin then tap **UNDO**, tap **Add** to scan a 4th page, and tap **Done**.
9. **Unfinished scan recovery:** Take 2 photos, swipe the app away from recents, reopen — confirm SMscanner offers to resume or discard the unfinished scan.
10. **Screenshot card:** Enable **Settings › Camera & scanning › Offer new screenshots**, take a screenshot, return to Home — confirm the floating **New screenshot** card appears and opens Review cleanly.

---

## 3. Home, Document Screen, Tags, Search & Recycle Bin
11. **Document screen:** Open a multi-page scan, drag pages to reorder, test **Select** mode, **Share** (PDF, Pictures, Long image), **Print**, and **More** menu.
12. **Home views & sorting:** Switch between **List** and **Grid** views, change sort order, filter with **`ALL DOCS (n) ▾`** by tag, and manage tags in **Manage tags**.
13. **Recycle bin:** Delete a document from Home, confirm the 5 s **UNDO** bar, delete again, open **Recycle bin**, restore one document, and permanently delete another.
14. **Opening & importing external files:** Open a PDF and an image from another app (Files / WhatsApp) with SMscanner — pinch-to-zoom, swipe pages, use **Find**, tap **+ ADD TO SMSCANNER**, and confirm it appears in Docs. Open a damaged file — confirm it shows **"This file couldn't be opened"** without crashing.

---

## 4. Reading Text (OCR), Text View & Translate
15. **Multilingual OCR:** Scan printed pages in **English**, **Arabic**, **Urdu**, and **Kannada** — open **Text view** and verify clean reading order and right-to-left rendering for Arabic/Urdu.
16. **Text view features:** Test **Find** (`‹ ›`), unsure-word fix popup, **EDIT**, **COPY ALL**, **SHARE**, and **SAVE AS** (`.txt` and `.docx`).
17. **Full-text search:** On Home, search for a word that appears only inside page 2 of a scan — confirm the document appears with a snippet.
18. **Translate (GitHub version):** Open **Text view › TRANSLATE** (or **Tools › More › Translate**), translate an English or Arabic/Urdu scan, verify the green translated banner and **ORIGINAL** button, and verify the language pack appears in **Settings › Online & updates › TRANSLATE**.

---

## 5. Page Editor (Edit PDF) & Saved Signatures
19. **Edit PDF core:** Open **Document › Edit PDF** — test **Crop**, **Rotate**, **Filter**, **Adjust** (Brightness/Contrast/Saturation/Warmth + `AUTO`/`RESET`), **Pages** grid (reorder, duplicate, extract, delete), **Text**, **Draw** (Pen/Highlighter/Eraser + full colour bar), and **Watermark**, then **SAVE** and confirm edits persist.
20. **Sign & delete saved signatures:** Open **Edit PDF › Sign** (and **Tools › Security › Sign**):
    - Draw a new signature with **Save for next time** checked and try the full ink colour bar.
    - Place it, resize/move it, and save.
    - Tap the red **`✕`** badge on a saved signature tile → confirm **Delete saved signature?** → tap **DELETE** and verify it disappears from the saved list while previously signed documents stay intact.

---

## 6. Tools Tab — Scan, Organize, Convert, Edit, Optimize & Security
21. **Tool search:** Tap Search on the **Tools** tab and type `combine` → confirm **Merge** appears; type `automate` → confirm **Workflows** appears.
22. **Scan tools:** Test **To text**, **QR code** (live camera + from picture + QR history), **ID card** (front + back on one A4 page, tagged `ID Card`), **Book** (landscape fold split), and **Collage**.
23. **Organize tools:** Test **Merge** (2+ docs), **Split** (ranges + invalid-range red error), **Remove pages**, **Extract pages**, **Organize pages**, and **Rotate**.
24. **Convert to PDF:** Test **Pictures to PDF**, **Word to PDF** (`.docx`), **Excel to PDF** (`.xlsx`), **PowerPoint to PDF** (`.pptx`), and **Web page to PDF** (GitHub version).
25. **Convert from PDF:** Test **PDF to JPG**, **PDF to Word**, **PDF to Excel**, **PDF to PowerPoint**, **PDF to Markdown**, and **PDF to PDF/A** — confirm exported files appear in Docs with colour-coded badges (`DOC`, `XLS`, `PPT`, `MD`, `PDF/A`).
26. **Edit tools:** Test **Page numbers** (including Arabic-Indic digits), **Watermark** (batch 2 docs, Text & Picture), **Crop pages**, and **Forms** (fill fields + flatten).
27. **Optimize tools:** Test **Compress** (`Under 5 MB` / `Under 2 MB` — output never larger than original), **Repair**, and **Make searchable** (verify invisible text can be searched).
28. **Security tools:** Test **Sign** on a phone PDF, **Protect** (AES-256 + Block printing/copying, listed in Docs), **Unlock** (wrong password rejected, right password creates unlocked copy), **Redact** (confirm redacted text cannot be searched or copied back), and **Compare** (two versions side by side).

---

## 7. Workflows
29. **Ready-made workflow:** Open **Tools › AUTOMATE › Workflows**, tap **`▶`** on **Email-ready** for a large scan — confirm the result is under 5 MB, searchable, and the original stays in Docs.
30. **Custom workflow:** Tap **`+ NEW WORKFLOW`**, create a 3-step workflow, save it, run it on 2 documents, edit it to add a 4th step, then delete it (`DELETE WORKFLOW`).
31. **Protect in a workflow:** Run **Office copy** (`Page numbers → Watermark "COPY" → Protect`), confirm it asks for the password at run time (never stored), and cancelling the password dialog shows **"Step 3 couldn't finish"** with nothing saved.

---

## 8. App Lock, Backup & Restore, Updates & Google Drive
32. **App lock:** Set a 4–8 digit PIN (confirm easy-PIN warning on `1234`), enable fingerprint unlock, lock one document (confirm lock badge on Home and hidden from Home search), enable **Hide in recent apps** (`FLAG_SECURE`), test wrong-PIN lockout, and verify recovery code works.
33. **Local backup & restore:** Create a password-protected `.smbackup`, delete a test document, restore from the `.smbackup`, and confirm the document returns without duplicating existing ones. Verify **Automatic backup** shows date, time, and Success/Failed.
34. **Copy to Google Drive (GitHub version):** Open **Settings › Backup & restore › GOOGLE DRIVE**, tap **BACK UP NOW**, verify **Last Drive backup** updates to green **`Success · <date, time> · <size>`**, and verify the `.smbackup` file is in Google Drive's `SMscanner` folder. Turn **Copy to Google Drive** **OFF** → **STOP** and verify access is revoked.
35. **In-app update check (GitHub version):** Open **Settings › Online & updates › Check for updates now** and confirm it checks cleanly.

---

## 9. Low-RAM Phone Checks (O28.1 — 3 GB RAM or less)
36. Install the release APK on a phone with ≤ 3 GB RAM (or Android Studio low-RAM profile).
37. Scan a 10-page document, run OCR, merge two documents, run **Email-ready** workflow, and scroll Docs smoothly with **zero out-of-memory crashes**.
