## 12. Backup, restore and data safety

### 12.1 Backup file format (version 1)

File name: `AbdulsScanner-backup-yyyyMMdd-HHmm.zip`

```
manifest.json
data.json
files/docs/{docId}/src/{pageId}.jpg
files/docs/{docId}/orig/{pageId}.jpg        (phase 8, if present)
files/docs/{docId}/pages/{pageId}.jpg
files/signatures/{id}.png
```

`manifest.json`:

```json
{
  "format": "abdulsscanner-backup",
  "formatVersion": 1,
  "appVersionCode": 200,
  "createdAt": 1762770000000,
  "documentCount": 42,
  "pageCount": 131,
  "fileCount": 280
}
```

`data.json`: `{ "documents": [...], "pages": [...], "tags": [...], "documentTags": [...], "qrHistory": [...], "signatures": [...] }` using dedicated `@Serializable` DTOs in `BackupDtos.kt` (never serialise Room entities directly, so database changes don't break old backups). Thumbnails and export PDFs are not included (they are rebuilt). Settings, PIN and the Documents-folder mirror are not included.

### 12.2 Writing a backup (`BackupWriter`)

1. Snapshot the database inside a read transaction into DTOs.
2. Write the zip to `cacheDir/tmp/backup.zip` (store JPEG/PNG entries with `ZipEntry.STORED`, JSON with DEFLATED).
3. Verify: reopen the zip, check `manifest.json` parses and the entry count equals `fileCount + 2`.
4. Copy to the destination (SAF tree folder for automatic backups; `CreateDocument` location for manual), then verify the destination file size equals the temp file size.
5. Only after success: update `lastBackupAt`, and delete older automatic backups in that folder beyond `backupKeepCount` (only files matching the name pattern).
6. Show progress with page counts; backups of large libraries can take a while.

### 12.3 Restoring (`BackupReader`)

1. Owner picks a `.zip` (`OpenDocument`). Validate `format` and `formatVersion` (refuse newer versions with a clear message).
2. Show a summary: "42 documents, 131 pages, made 10 Nov 2026 13:25. Restore?"
3. Restore is **additive**: documents whose `id` already exists are skipped (reported as "already on this phone"); others are inserted with their files. Tags merge by name. QR history and signatures merge by id.
4. Write files first (to temp, then move), then insert rows in one transaction.
5. Enqueue `PdfRebuildWorker` for each restored document (rebuilds PDFs, thumbnails and mirror copies). OCR text comes from the backup; no re-reading needed.
6. Final message: "Restored 40 documents. 2 were already on this phone."

### 12.4 Automatic backup (`AutoBackupWorker`)

- Settings → Backup → Automatic backup: choose folder (`OpenDocumentTree`, `takePersistableUriPermission` read+write), interval (1/3/7/14 days, default 7), keep last 3.
- `PeriodicWorkRequest` (unique `auto-backup`, policy UPDATE), constraints: `storageNotLow`, `batteryNotLow`.
- Skip if nothing changed since `lastBackupAt` (compare max `updatedAt` and counts).
- If folder permission is lost or writing fails: post a notification (requires `POST_NOTIFICATIONS` on API 33+, asked when enabling automatic backup) and show the Home banner "Automatic backup failed — choose the folder again".
- Note in the UI: Google Drive folders usually cannot be chosen here (Drive doesn't expose folders to this picker); use a phone folder or SD card.

### 12.5 Reminders (Home banner)

| Condition | Banner | Action |
| --- | --- | --- |
| Documents exist and no backup ever, or last backup > 7 days ago | "Last backup 9 days ago" / "You haven't backed up yet" | Back up now |
| Automatic backup failed | "Automatic backup failed" | Fix |
| A backup exists and `lastOffPhoneReminderAt` > 30 days ago | "Copy your newest backup off this phone (USB stick or another device) so a lost phone doesn't mean lost scans." | Got it (sets `lastOffPhoneReminderAt`) |

At most one banner at a time, in the order above.

### 12.6 Recycle bin (`TrashPurgeWorker`)

- Delete = set `deletedAt`, delete mirror copy, snackbar with Undo.
- Daily periodic worker removes documents with `deletedAt` older than 30 days: delete files (`docs/{docId}/`), rows (cascade), FTS row.
- "Delete forever" / "Empty bin" do the same immediately after confirmation.

### 12.7 Other data-safety rules

- Room: `exportSchema = true`; migrations only; `MigrationTestHelper` test for every version step.
- File writes: temp file + rename everywhere.
- App updates never clear data. Never call `clearApplicationUserData`.
- Low storage: before saving a scan or backup, check free space (`StatFs`); if < 200 MB show a warning; if < 50 MB refuse with a clear message.
- `android:allowBackup="false"` (Android's own cloud backup would ignore our size and privacy rules; our own backup is the supported path). Also set `dataExtractionRules` to exclude everything.

---

