# Security Review — Block 10 (Backup and restore)

Reviewed per SPEC Section 10.2 & 10.3 (S1, S2, S9, S11, S12, S14, S15).

## 1. Trust boundaries introduced or modified

1. **User-selected restore files (`.smbackup` / legacy `.zip`)** arriving via Android Storage Access Framework (`OpenDocument` URI) from phone storage, SD card, or Google Drive.
2. **User-typed backup passwords** entering `BackupSettingsScreen` and passed to `BackupCrypto`.
3. **Persisted SAF tree folder (`OpenDocumentTree`)** used by `AutoBackupWorker` to create and prune automatic backups.

## 2. Rule-by-rule audit

| Rule | Status | Verification |
| --- | --- | --- |
| **S1 — IDs & paths** | Pass | `BackupArchive.isAllowedEntryName` restricts ZIP entry names to exact regexes with `SafePaths.isValidUuidV4` on every `docId`, `pageId`, and `sigId`. `BackupArchive.inspectZip` validates every document, coverPage, page, documentTag, signature, and workflow ID before any file is extracted. All extraction targets go through `SafePaths.child` + `.restore.tmp` atomic rename. |
| **S2 — Archives** | Pass | `BackupArchive.inspectZip` and `extractFiles` count **actual decompressed bytes** (never trusting spoofed `ZipEntry.size`), enforcing `<= 100,000` entries, `<= 50 MB` per JSON entry, `<= 200 MB` per image entry, and total bytes `<= freeSpace - 200 MB`. Unknown entries and directory entries are rejected before writing. |
| **S9 — Backups encryption** | Pass | `BackupCrypto` wraps the ZIP in AES-256-GCM with `PBKDF2WithHmacSHA256` (`>= 310,000` iterations, capped at `2,000,000` against DoS), fresh 16-byte `SecureRandom` salt, fresh 12-byte GCM nonce, and the full 37-byte header authenticated as AAD. Any wrong password or 1-byte header/ciphertext tamper fails GCM authentication, deletes the temp file, and surfaces `"That password didn't open this backup."`. Passwords are never persisted and `CharArray` buffers are zeroed in `finally`. |
| **S11 — No secrets** | Pass | Zero hard-coded keys or passwords. |
| **S12 — Logs** | Pass | No document names, OCR text, or backup passwords are logged. |
| **S14 — Hostile files** | Pass | All parsing and crypto run on `Dispatchers.IO`; corrupted/non-ZIP/future-version files throw `InvalidBackupException` and show a clean Holo error dialog without crashing. |
| **Auto-backup pruning** | Pass | `AutoBackupWorker.pruneOldAutomaticBackups` only deletes files matching `^SMscanner-backup-\d{4}-\d{2}-\d{2}-\d{4}\.smbackup$`, never touching user files or manual backups. |

## 3. Findings & fixes during review

- **Finding 1 (Medium — DoS via malicious iteration count in encrypted header):** An attacker could craft an `SMBK` header with `iterations = 2,000,000,000` to hang the restore thread.
  - **Fix:** `BackupCrypto.decryptFile` enforces `iterations in 310_000..2_000_000` before running PBKDF2 (`BackupCrypto.kt`).
- **Finding 2 (Medium — Spoofed `ZipEntry.size` in zip bombs):** Checking `entry.size` alone can be bypassed by crafting a ZIP header claiming size 10 bytes while decompressing to gigabytes.
  - **Fix:** `BackupArchive.inspectZip` and `extractFiles` count actual bytes read from `ZipInputStream` on every chunk (`BackupArchive.kt`).

## 4. Regression tests

All scenarios are covered in `app/src/test/java/io/github/syedmsidsm/smscanner/Block10BackupSecurityTest.kt`:
- Plain round-trip write, verify, inspect, extract.
- AES-256-GCM round-trip, wrong password, 1-byte ciphertext tamper, 1-byte header AAD tamper.
- Crafted S1 document IDs (`..`, `../x`, `a/b`, empty, 300 chars) including `..` with old `deletedAt`.
- Crafted S2 traversal entry and decompressed-size zip bomb.
- Legacy `abdulsscanner-backup` v1 import + field mapping + crafted legacy backup refusal.
- Automatic backup filename regex boundary check.
