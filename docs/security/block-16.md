# Security Review — Block 16: Opening and Importing Files (SPEC S15)

**Date:** 2026-11-29  
**Scope:** `FileViewerActivity`, `FileViewerScreen`, `ExternalFileSession`, `IncomingFileValidator`, `AndroidManifest.xml`, `AddPagesUseCase`

## Threat Model & Mitigations

| Rule | Risk | Control Implemented | Verification |
| --- | --- | --- | --- |
| **S1** | Path traversal or control-character injection via untrusted `OpenableColumns.DISPLAY_NAME` or `Uri.lastPathSegment` | `IncomingFileValidator.sanitizeDisplayName()` strips `/` and `\`, control characters (`< 0x20`, `0x7F`), replaces `..` with `_`, and caps length at 120 chars. Staged files always use fixed internal names (`in_0`, `unlocked.pdf`) inside a fresh UUID directory under `cacheDir/viewer_tmp/`. | `Block16ImportViewerTest.sanitizesUntrustedFileNames` |
| **S5** | Exported component exposure & unsafe file sharing | `FileViewerActivity` is read-only and accepts only `ACTION_VIEW` (`content`/`file` for `application/pdf`, `image/*`), `ACTION_SEND` (`application/pdf`, `image/*`), and `ACTION_SEND_MULTIPLE` (`image/*`). It performs no destructive actions without explicit user tap (`ADD TO SMSCANNER`). Sharing copies the file into `cacheDir/share/` via non-exported `FileProvider` with `FLAG_GRANT_READ_URI_PERMISSION`. | Merged manifest inspection (`githubRelease` & `fdroidRelease`) |
| **S14** | Memory exhaustion / zip-bomb / malformed PDF or disguised executable crash | Stream copy enforces a hard byte cap (`MAX_FILE_BYTES = 100 MB`) while reading — never trusting `OpenableColumns.SIZE`. Magic-byte inspection (`%PDF-`, JPEG, PNG, WebP, BMP, GIF, HEIC/HEIF) rejects renamed executables/APKs/archives before any parser touches them. PDF page count is capped at `500`; bitmap dimensions are capped at `4096 px`; all I/O, parsing, and rendering run off the main thread (`Dispatchers.IO`) inside `runCatching` and surface the Board 39 `"This file couldn't be opened"` dialog without crashing. | `Block16ImportViewerTest.rejectsEmptyOversizedAndDisguisedFiles` + owner damaged-file test |
| **Temp file hygiene** | Leftover unlocked PDF copies from password-protected PDFs | Unlocked copies are written only inside `cacheDir/viewer_tmp/<uuid>/`, deleted in `ExternalFileSession.close()` (`DisposableEffect`), and swept on every app startup in `SMscannerApp.onCreate()`. | Code review + `DisposableEffect` cleanup |

## Verdict

**Closed — no open HIGH or MEDIUM findings.**
