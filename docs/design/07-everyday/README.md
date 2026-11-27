# 07 Everyday screens

Design for SMscanner, used in block 0, 2, 6, 7, 10, 11, 12, 13, 16, 26 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

> Designed 27 November 2026 to fill every gap in SPEC 3.2. **Waiting for the owner’s approval**: approve this canvas (or each block’s boards) before building from it.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/Em1EFCTCdqnzEzKRRyFEep

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Home: filter menu | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Home: sort menu | [SortMenu.png](boards/SortMenu.png) | [SortMenu.html](boards/SortMenu.html) |
| 3 | 3 · Home: a document’s ⋮ menu | [DocMenu.png](boards/DocMenu.png) | [DocMenu.html](boards/DocMenu.html) |
| 4 | 4 · Rename | [Rename.png](boards/Rename.png) | [Rename.html](boards/Rename.html) |
| 5 | 5 · Tags for one document | [TagSheet.png](boards/TagSheet.png) | [TagSheet.html](boards/TagSheet.html) |
| 6 | 6 · Manage tags (⋮ open) | [TagManager.png](boards/TagManager.png) | [TagManager.html](boards/TagManager.html) |
| 7 | 7 · Recycle bin | [RecycleBin.png](boards/RecycleBin.png) | [RecycleBin.html](boards/RecycleBin.html) |
| 8 | 8 · Empty the bin? | [EmptyBin.png](boards/EmptyBin.png) | [EmptyBin.html](boards/EmptyBin.html) |
| 9 | 9 · Page viewer | [PageViewer.png](boards/PageViewer.png) | [PageViewer.html](boards/PageViewer.html) |
| 10 | 10 · Move pages to… | [MovePages.png](boards/MovePages.png) | [MovePages.html](boards/MovePages.html) |
| 11 | 11 · Crash report (opt-in) | [CrashReport.png](boards/CrashReport.png) | [CrashReport.html](boards/CrashReport.html) |
| 12 | 12 · Camera access is off | [CameraPermission.png](boards/CameraPermission.png) | [CameraPermission.html](boards/CameraPermission.html) |
| 13 | 13 · Unfinished scan | [UnfinishedScan.png](boards/UnfinishedScan.png) | [UnfinishedScan.html](boards/UnfinishedScan.html) |
| 14 | 14 · Screenshot card: asking once | [ScreenshotAsk.png](boards/ScreenshotAsk.png) | [ScreenshotAsk.html](boards/ScreenshotAsk.html) |
| 15 | 15 · Phone almost full | [LowStorage.png](boards/LowStorage.png) | [LowStorage.html](boards/LowStorage.html) |
| 16 | 16 · Leaving the camera with pages | [DiscardScan.png](boards/DiscardScan.png) | [DiscardScan.html](boards/DiscardScan.html) |
| 17 | 17 · Backing up | [BackupProgress.png](boards/BackupProgress.png) | [BackupProgress.html](boards/BackupProgress.html) |
| 18 | 18 · Backup password | [BackupPassword.png](boards/BackupPassword.png) | [BackupPassword.html](boards/BackupPassword.html) |
| 19 | 19 · Backup saved | [BackupDone.png](boards/BackupDone.png) | [BackupDone.html](boards/BackupDone.html) |
| 20 | 20 · Restore this backup? | [RestoreSummary.png](boards/RestoreSummary.png) | [RestoreSummary.html](boards/RestoreSummary.html) |
| 21 | 21 · Wrong backup password | [RestorePassword.png](boards/RestorePassword.png) | [RestorePassword.html](boards/RestorePassword.html) |
| 22 | 22 · Restored | [RestoreResult.png](boards/RestoreResult.png) | [RestoreResult.html](boards/RestoreResult.html) |
| 23 | 23 · Automatic backup | [AutoBackup.png](boards/AutoBackup.png) | [AutoBackup.html](boards/AutoBackup.html) |
| 24 | 24 · Automatic backup failed | [BackupFailed.png](boards/BackupFailed.png) | [BackupFailed.html](boards/BackupFailed.html) |
| 25 | 25 · Lock screen | [LockScreen.png](boards/LockScreen.png) | [LockScreen.html](boards/LockScreen.html) |
| 26 | 26 · Too many wrong PINs | [LockWait.png](boards/LockWait.png) | [LockWait.html](boards/LockWait.html) |
| 27 | 27 · Set a PIN | [SetPin.png](boards/SetPin.png) | [SetPin.html](boards/SetPin.html) |
| 28 | 28 · PINs didn’t match | [ConfirmPin.png](boards/ConfirmPin.png) | [ConfirmPin.html](boards/ConfirmPin.html) |
| 29 | 29 · Recovery code | [RecoveryCode.png](boards/RecoveryCode.png) | [RecoveryCode.html](boards/RecoveryCode.html) |
| 30 | 30 · Forgot PIN | [ForgotPin.png](boards/ForgotPin.png) | [ForgotPin.html](boards/ForgotPin.html) |
| 31 | 31 · Downloading an update | [UpdateDownloading.png](boards/UpdateDownloading.png) | [UpdateDownloading.html](boards/UpdateDownloading.html) |
| 32 | 32 · Update couldn’t be checked | [UpdateFailed.png](boards/UpdateFailed.png) | [UpdateFailed.html](boards/UpdateFailed.html) |
| 33 | 33 · Allow updates once | [AllowInstalls.png](boards/AllowInstalls.png) | [AllowInstalls.html](boards/AllowInstalls.html) |
| 34 | 34 · Copy to Google Drive | [DriveExplain.png](boards/DriveExplain.png) | [DriveExplain.html](boards/DriveExplain.html) |
| 35 | 35 · Stop copying to Drive | [DriveStop.png](boards/DriveStop.png) | [DriveStop.html](boards/DriveStop.html) |
| 36 | 36 · File opened from another app | [Viewer.png](boards/Viewer.png) | [Viewer.html](boards/Viewer.html) |
| 37 | 37 · Find in the file | [ViewerFind.png](boards/ViewerFind.png) | [ViewerFind.html](boards/ViewerFind.html) |
| 38 | 38 · PDF with a password | [PdfPassword.png](boards/PdfPassword.png) | [PdfPassword.html](boards/PdfPassword.html) |
| 39 | 39 · File couldn’t be opened | [CantOpen.png](boards/CantOpen.png) | [CantOpen.html](boards/CantOpen.html) |
| 40 | 40 · Added to Docs | [AddedToDocs.png](boards/AddedToDocs.png) | [AddedToDocs.html](boards/AddedToDocs.html) |

### 1 · Home: filter menu

<img src="boards/Main.png" alt="1 · Home: filter menu" width="300">

### 2 · Home: sort menu

<img src="boards/SortMenu.png" alt="2 · Home: sort menu" width="300">

### 3 · Home: a document’s ⋮ menu

<img src="boards/DocMenu.png" alt="3 · Home: a document’s ⋮ menu" width="300">

### 4 · Rename

<img src="boards/Rename.png" alt="4 · Rename" width="300">

### 5 · Tags for one document

<img src="boards/TagSheet.png" alt="5 · Tags for one document" width="300">

### 6 · Manage tags (⋮ open)

<img src="boards/TagManager.png" alt="6 · Manage tags (⋮ open)" width="300">

### 7 · Recycle bin

<img src="boards/RecycleBin.png" alt="7 · Recycle bin" width="300">

### 8 · Empty the bin?

<img src="boards/EmptyBin.png" alt="8 · Empty the bin?" width="300">

### 9 · Page viewer

<img src="boards/PageViewer.png" alt="9 · Page viewer" width="300">

### 10 · Move pages to…

<img src="boards/MovePages.png" alt="10 · Move pages to…" width="300">

### 11 · Crash report (opt-in)

<img src="boards/CrashReport.png" alt="11 · Crash report (opt-in)" width="300">

### 12 · Camera access is off

<img src="boards/CameraPermission.png" alt="12 · Camera access is off" width="300">

### 13 · Unfinished scan

<img src="boards/UnfinishedScan.png" alt="13 · Unfinished scan" width="300">

### 14 · Screenshot card: asking once

<img src="boards/ScreenshotAsk.png" alt="14 · Screenshot card: asking once" width="300">

### 15 · Phone almost full

<img src="boards/LowStorage.png" alt="15 · Phone almost full" width="300">

### 16 · Leaving the camera with pages

<img src="boards/DiscardScan.png" alt="16 · Leaving the camera with pages" width="300">

### 17 · Backing up

<img src="boards/BackupProgress.png" alt="17 · Backing up" width="300">

### 18 · Backup password

<img src="boards/BackupPassword.png" alt="18 · Backup password" width="300">

### 19 · Backup saved

<img src="boards/BackupDone.png" alt="19 · Backup saved" width="300">

### 20 · Restore this backup?

<img src="boards/RestoreSummary.png" alt="20 · Restore this backup?" width="300">

### 21 · Wrong backup password

<img src="boards/RestorePassword.png" alt="21 · Wrong backup password" width="300">

### 22 · Restored

<img src="boards/RestoreResult.png" alt="22 · Restored" width="300">

### 23 · Automatic backup

<img src="boards/AutoBackup.png" alt="23 · Automatic backup" width="300">

### 24 · Automatic backup failed

<img src="boards/BackupFailed.png" alt="24 · Automatic backup failed" width="300">

### 25 · Lock screen

<img src="boards/LockScreen.png" alt="25 · Lock screen" width="300">

### 26 · Too many wrong PINs

<img src="boards/LockWait.png" alt="26 · Too many wrong PINs" width="300">

### 27 · Set a PIN

<img src="boards/SetPin.png" alt="27 · Set a PIN" width="300">

### 28 · PINs didn’t match

<img src="boards/ConfirmPin.png" alt="28 · PINs didn’t match" width="300">

### 29 · Recovery code

<img src="boards/RecoveryCode.png" alt="29 · Recovery code" width="300">

### 30 · Forgot PIN

<img src="boards/ForgotPin.png" alt="30 · Forgot PIN" width="300">

### 31 · Downloading an update

<img src="boards/UpdateDownloading.png" alt="31 · Downloading an update" width="300">

### 32 · Update couldn’t be checked

<img src="boards/UpdateFailed.png" alt="32 · Update couldn’t be checked" width="300">

### 33 · Allow updates once

<img src="boards/AllowInstalls.png" alt="33 · Allow updates once" width="300">

### 34 · Copy to Google Drive

<img src="boards/DriveExplain.png" alt="34 · Copy to Google Drive" width="300">

### 35 · Stop copying to Drive

<img src="boards/DriveStop.png" alt="35 · Stop copying to Drive" width="300">

### 36 · File opened from another app

<img src="boards/Viewer.png" alt="36 · File opened from another app" width="300">

### 37 · Find in the file

<img src="boards/ViewerFind.png" alt="37 · Find in the file" width="300">

### 38 · PDF with a password

<img src="boards/PdfPassword.png" alt="38 · PDF with a password" width="300">

### 39 · File couldn’t be opened

<img src="boards/CantOpen.png" alt="39 · File couldn’t be opened" width="300">

### 40 · Added to Docs

<img src="boards/AddedToDocs.png" alt="40 · Added to Docs" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Home and documents (blocks 6 and 7)

#### Home menus and dialogs

• Filter (tap "ALL DOCS (8) ▾"): All docs, Ungrouped (no tags), then every tag A to Z with its count, then Manage tags. The chosen one has the green tick and is remembered. Counts never include documents in the recycle bin.
• Sort (sort icon): Last changed (default), Date created, Name A to Z. Remembered.
• ⋮ on a row: Rename, Tags, Share, Lock (Unlock on a locked one; only once App lock is set up, otherwise it opens App lock set-up), Move to recycle bin (shows "Moved to recycle bin · UNDO" for 5 s).
• Rename: the whole name is selected, so typing replaces it. RENAME is off while the name is empty. Names can be up to 120 characters in any script; the search index and the Documents-folder copy follow at once.
• Tags: tick any number. "New tag…" adds a field; the new tag is ticked straight away. Tag names are unique, ignoring capital letters.
• All menus: Holo pop-up, square corners, closes on a tap outside or Back.

### Section: Tags, recycle bin, viewing and moving pages (blocks 6 and 7)

#### Tags, recycle bin, pages

• Manage tags (from the filter menu): every tag with its count. ⋮: Rename (same dialog as Rename) or Delete tag ("Delete the tag Bills? The 2 documents keep everything else." CANCEL | DELETE). NEW TAG adds one. The ID Card tag is added to ID-card scans automatically; if it is deleted, the next ID card scan creates it again.
• Recycle bin (Settings or the filter menu when it has documents): newest first, days left in amber when 3 or fewer. RESTORE puts it back exactly as it was, tags included. Long-press selects several (RESTORE · DELETE FOREVER). Tapping a document opens it read-only.
• EMPTY BIN asks first; "DELETE FOREVER" removes files and search rows at once. The daily clean-up does the same for documents past 30 days. Paths go through SafePaths only (SPEC S1).
• Page viewer (tap a page on the Document screen): black background, pinch or double-tap to zoom, swipe between pages. T shows that page's read text; Share sends this page as a picture or PDF; ⋮: Rotate, Retake, Edit, Delete page.
• Move (select pages › Move): to a new document or the end of another. The pages leave this document; Undo bar for 5 s.

### Section: Starting up, camera and storage (blocks 0, 2, 13)

#### Safety dialogs

• Crash report: shown once on the next start after a crash. SEND opens Android's share sheet with the report as plain text (nothing is sent by the app). NO deletes the report. Never shown twice for the same crash.
• Camera access: the first time, Android's own dialog asks. If refused, the camera shows this screen instead of the preview: OPEN SETTINGS opens SMscanner's Android settings; IMPORT FROM GALLERY still works without the camera. ✕ goes back.
• Unfinished scan: on start, if a scan session has photos that were never saved (app killed or phone restarted). CONTINUE opens the camera with them; DISCARD deletes the session folder.
• Screenshot card, asking once (block 13): the first time Home shows after that block, this card sits at the top of the list (not a blocking dialog). ALLOW asks Android for photo access; NO THANKS hides it for good. Settings › Camera & scanning › Offer new screenshots can turn it on later.
• Phone almost full: before saving a scan, backup or tool result. Under 200 MB: this warning, once a day. Under 50 MB: "Not enough space to save. Free up at least 50 MB and try again." with OK, and nothing is saved.
• Back in the camera with pages taken: KEEP SCANNING or DISCARD (deletes this scan's photos).

### Section: Backup and restore (block 10)

#### Backup and restore flow

• Back up now: if "Protect backups with a password" is ticked, the password dialog comes first (8+ characters; both fields must match; BACK UP stays off until they do; the eye shows the text). Then Android's save screen (name SMscanner-backup-yyyy-MM-dd.smbackup). Then progress with CANCEL (cancel deletes the half-made file), then "Backup saved" with size and place.
• Restore from a backup file: Android's file picker (phone, SD card or Drive). The file is checked first (SPEC S1, S2, S9). Then the summary. A protected backup asks for its password; a wrong one shows the red message and stays open. Then progress ("Restoring · 120 of 212 pages") and the result.
• Old Abdul's Scanner backups (.zip) restore the same way; the summary says "From Abdul's Scanner".
• Automatic backup screen (from the Automatic backup row): switch, folder (Android's folder picker, permission kept), day (radio dialog Monday…Sunday), keep last 3, status. Turning it on asks for notifications on Android 13+.
• Failed: a red banner on Home (FIX opens the folder picker) plus a notification. The banner disappears after the next good backup. Copy to Google Drive failures (block 26) use the same banner: "Copy to Google Drive failed. Tap to try again."

### Section: App lock (block 11)

#### App lock

• Lock screen: when the app opens, and after "Lock again after" away. Dots show how many digits were typed (4 to 8; the length is not revealed). The PIN is checked as soon as it is the right length. The fingerprint key opens Android's fingerprint prompt (also shown by itself when the screen appears, if fingerprint is on). Wrong PIN: the dots shake and clear.
• After 5 wrong PINs: "Too many wrong tries", a countdown, keypad dimmed; 30 s, doubling each time up to 1 hour; survives closing the app (SPEC S8).
• Set a PIN (turning on Lock SMscanner, or Change PIN): 4 to 8 digits, NEXT, then enter it again. No match: red message and start again. Weak PINs like 1111 or 1234 get "That PIN is easy to guess. Use it anyway?" USE IT | CHANGE.
• Recovery code: shown once right after the first PIN, 12 characters in 3 groups. DONE stays off until the box is ticked. Settings › App lock › Recovery code shows it again only after a fingerprint check.
• Forgot PIN: enter the recovery code, then set a new PIN. A wrong code counts toward the same wait as wrong PINs.
• Opening a locked document while the app is unlocked shows the same lock screen with the subtitle "Unlock Passport copy".

### Section: Updates and Google Drive (blocks 12 and 26)

#### Updates (GitHub version) and Drive

• After DOWNLOAD in the new-version dialog: progress with CANCEL. The download continues if the app is closed, with a notification. When done the file is checked (SPEC S6); if it passes, Android's installer opens.
• The first time, Android needs permission to install from SMscanner: the "Allow" dialog explains it, CONTINUE opens the Android setting.
• Any failed check: "This update couldn't be checked", the file is deleted. TRY AGAIN downloads again.
• Copy to Google Drive (switch in Backup & restore): this explanation, then SIGN IN opens Google's own account chooser and consent screen (Google's design, not ours). Back in SMscanner the switch is ON with the account shown.
• Turning the switch off: the Stop dialog. STOP signs out and revokes access; files already in Drive stay.

### Section: Opening files from other apps (block 16)

#### File viewer

• Opens when another app sends SMscanner a PDF or picture ("Open with" or Share). Title: the file name; subtitle: pages, size and where it came from. Pages scroll up and down; pinch to zoom.
• Find (magnifier): works on text PDFs straight away; for scanned PDFs it reads the text first ("Reading page 3 of 12…"). Count and ‹ › move between matches.
• Share sends the original file unchanged. ⋮: Open in another app, File details (name, size, pages, created by, has text or not).
• ADD TO SMSCANNER copies it into Docs as a new document (named from the file name). The bar then reads "ADDED TO SMSCANNER" and a bar offers OPEN.
• Password-protected PDFs ask first; wrong password: "That password didn't open the PDF." Damaged or unsupported files show the "couldn't be opened" dialog and never crash the app (SPEC S14).
• Pictures open the same way, one picture per page.
