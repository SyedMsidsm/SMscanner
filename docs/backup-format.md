# SMscanner Backup Format v1

This document specifies SMscanner's `.smbackup` file format (SPEC Block 10, rules S1, S2, and S9).

## 1. File naming

- Manual backup: `SMscanner-backup-yyyy-MM-dd.smbackup`
- Automatic backup: `SMscanner-backup-yyyy-MM-dd-HHmm.smbackup` (only files matching `^SMscanner-backup-\d{4}-\d{2}-\d{2}-\d{4}\.smbackup$` are ever pruned by the keep-last-3 cleaner).

## 2. Unencrypted container (ZIP)

An unencrypted `.smbackup` file is a standard ZIP archive containing only the following known entry names:

```
manifest.json                                    (DEFLATED)
data.json                                        (DEFLATED)
files/docs/{docId}/src/{pageId}.jpg              (STORED)
files/docs/{docId}/orig/{pageId}.jpg             (STORED, optional)
files/docs/{docId}/pages/{pageId}.jpg            (STORED)
files/docs/{docId}/ocr/{pageId}.json             (DEFLATED, optional)
files/signatures/{sigId}.png                     (STORED, optional)
```

- `{docId}`, `{pageId}`, and `{sigId}` **must** be valid lowercase/canonical UUID v4 strings (`SafePaths.isValidUuidV4`).
- Any other entry name, path traversal (`..`), or non-UUID ID causes the entire backup to be rejected before writing anything to disk (S1, S2).
- Thumbnails (`thumbs/`), exported PDFs (`pdf.pdf`), app settings, PIN hash, and recovery code are **never** included. Thumbnails and PDFs are rebuilt after restore.

### `manifest.json`

```json
{
  "format": "smscanner-backup",
  "formatVersion": 1,
  "appVersionName": "0.10.0",
  "appVersionCode": 22,
  "createdAt": 1764374400000,
  "documentCount": 12,
  "pageCount": 38,
  "fileCount": 114
}
```

- `format` must be `"smscanner-backup"` (or `"abdulsscanner-backup"` for legacy v1 import).
- `formatVersion` must be `1`. Newer versions are refused with a clear message.

### `data.json`

Serialized via dedicated `@Serializable` DTOs (never Room entities):
- `documents`: `id`, `name`, `kind`, `createdAt`, `updatedAt`, `pageCount`, `coverPageId`, `pageSize`, `locked`, `deletedAt`, `sourceName`
- `pages`: `id`, `documentId`, `position`, `widthPx`, `heightPx`, `cropQuad`, `rotation`, `filter`, `brightness`, `contrast`, `marks`, `ocrText`, `ocrLangs`, `ocrStatus`, `hasOriginal`, `hasOcrWords`, `createdAt`
- `tags`: `id`, `name`, `createdAt`
- `documentTags`: `documentId`, `tagId`
- `qrHistory`: `rawValue`, `format`, `valueType`, `source`, `scannedAt`
- `signatures`: `id`, `createdAt`
- `workflows`: `id`, `name`, `stepsJson`, `builtIn`, `sortOrder`, `createdAt`

## 3. Password-protected container (AES-256-GCM, S9)

When protected with a password (8+ characters, never stored), the raw ZIP bytes are wrapped in a binary envelope:

| Offset | Size | Field |
| --- | --- | --- |
| 0 | 4 bytes | ASCII magic `"SMBK"` |
| 4 | 1 byte | Envelope version (`1`) |
| 5 | 4 bytes | Big-endian `Int` PBKDF2 iteration count (`>= 310,000`, default `310,000`) |
| 9 | 16 bytes | Cryptographically random salt (`SecureRandom`) |
| 25 | 12 bytes | Cryptographically random GCM nonce (`SecureRandom`) |
| 37 | rest | AES-256-GCM ciphertext + 16-byte authentication tag |

- Key derivation: `PBKDF2WithHmacSHA256` producing a 256-bit AES key.
- Associated Authenticated Data (AAD): bytes `0..36` (the entire header), so modifying any header byte or ciphertext byte fails GCM authentication and aborts restore with `"That password didn't open this backup."`.

## 4. Security limits on read (S1, S2)

- At most **100,000** zip entries.
- At most **50 MB** for any JSON entry (`manifest.json`, `data.json`, `ocr/*.json`).
- At most **200 MB** for any single image entry.
- Total uncompressed bytes must not exceed `freeSpace - 200 MB`.
- Every file is extracted to a temp file inside `SafePaths.child` first, then atomically renamed; database rows are inserted in a single transaction only after all files succeed.

## 5. Legacy Abdul's Scanner v1 import

Accepts unencrypted ZIPs with `manifest.json` having `"format": "abdulsscanner-backup"` and `"formatVersion": 1` under the exact same S1/S2 checks:
- Filter mapping: `ENHANCED` → `MAGIC_COLOR`, `BLACK_WHITE` → `BW`, `GREYSCALE` → `GRAYSCALE`, unknown → `ORIGINAL`.
- `ocrLang` → `ocrLangs`; `overlays` → `marks`; `isLocked` → `locked` (`1`/`0`).
- Restored documents are additive (existing document IDs skipped; tags merged by case-insensitive name).
