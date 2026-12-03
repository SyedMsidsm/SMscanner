# Security Review — Block 26 (Copy to Google Drive)

Reviewed per SPEC Section 10.2 & 10.3 (S5, S10, S11, S12, S13, S14, S15).

## 1. Trust boundaries introduced or modified

1. **Google Identity Services OAuth consent handoff** (`app/src/github/.../FlavorDriveCopy.kt`) — requests authorization via Google Play services (`Identity.getAuthorizationClient`) and receives an in-memory short-lived access token + user consent `Intent`.
2. **Google Drive REST API v3 HTTPS endpoints** (`app/src/main/java/.../DriveRestClient.kt`) — folder search/create, chunked resumable upload (`upload/drive/v3/files`), keep-last-N pruning, user email lookup (`drive/v3/about`), and token revocation (`oauth2.googleapis.com/revoke`).
3. **Resumable session state file** (`cacheDir/drive_upload/resumable_session.json`) — temporarily stores only `{fileName, totalBytes, sessionUri}` while an upload is in flight so retries after a network drop resume at the server's exact byte offset.
4. **Settings DataStore** (`SettingsRepository.kt`) — stores `driveCopy`, `driveAccountEmail` (display label only), `driveWifiOnly`, `driveKeepLast`, `driveFailedCount`, `driveCopyFailed`, `driveLastUploadedAt`, `driveLastAttemptAt`, `driveLastSuccess`, `driveLastSizeBytes`, and `driveLastError` (sanitized generic plain-English categories only; never raw responses, tokens, or filenames).

## 2. Rule-by-rule audit

| Rule | Status | Verification |
| --- | --- | --- |
| **S10 — `drive.file` scope only** | Pass | `DriveCopy.DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"` is the sole scope passed to `AuthorizationRequest.builder().setRequestedScopes(...)` in `FlavorDriveCopy.kt`. No broad Drive, email, or profile scopes are requested. |
| **S10 — No stored tokens & no client secret** | Pass | Access tokens live only in local stack variables inside `FlavorDriveCopy` during a single call and are never written to DataStore, Room, SharedPreferences, or `resumable_session.json`. Android OAuth client relies on package name + signing cert SHA-1 — zero client secret exists in code or resources. |
| **S10 — HTTPS only & strict host allowlist** | Pass | `DriveRestClient.validateUrl` rejects any non-`https://` URL and any host other than `www.googleapis.com` or `oauth2.googleapis.com` (including on resumable `Location` headers). Redirect auto-following is disabled (`instanceFollowRedirects = false`). |
| **S10 — Stop copying signs out & revokes access** | Pass | Confirming **STOP** in `BackupScreens.kt` cancels `DriveCopyWorker`, revokes the token server-side at `https://oauth2.googleapis.com/revoke`, clears Google Play services token cache via `GoogleAuthUtil.clearToken(...)` + `Identity.getSignInClient(...).signOut()`, and clears `driveCopy`, `driveAccountEmail`, and Drive status fields. |
| **S5 / F-Droid isolation** | Pass | `com.google.android.gms:play-services-auth` is declared strictly in `githubImplementation`. `app/src/fdroid/.../FlavorDriveCopy.kt` is a zero-dependency stub (`isSupported = false`), hiding all Google Drive UI on F-Droid (`FDROID_CLEAN=PASS`). |
| **S11 / S12 — No secrets or user data in logs** | Pass | Zero OAuth tokens, emails, filenames, or document contents are logged anywhere in `FlavorDriveCopy`, `DriveRestClient`, or `DriveCopyWorker`. |
| **S13 — Supply chain** | Pass | `play-services-auth:21.3.0` and all transitive artifacts are pinned with SHA-256 checksums in `gradle/verification-metadata.xml`. |
| **S14 — Safe pruning & bounded I/O** | Pass | `DriveRestClient.pruneOldBackups` strictly filters remote files against `AutoBackupWorker.AUTO_BACKUP_NAME_REGEX` (`^SMscanner-backup-\d{4}-\d{2}-\d{2}-\d{4}\.smbackup$`) before calling `DELETE`, so non-backup files are never touched. Resumable upload streams in 2 MB chunks via `RandomAccessFile` with explicit connect/read timeouts. |

## 3. Regression tests

Covered in `app/src/test/java/io/github/syedmsidsm/smscanner/Block26GoogleDriveTest.kt`:
- Enforces `DriveCopy.DRIVE_FILE_SCOPE == "https://www.googleapis.com/auth/drive.file"`.
- Rejects `http://` and non-Google hosts in `DriveRestClient.validateUrl`.
- Verifies `"SMscanner"` folder creation and reuse against an in-process HTTP test server.
- Verifies chunked resumable upload recovers from a simulated mid-transfer network drop via `Content-Range: bytes */total` (`308 Resume Incomplete`) and delivers byte-for-byte identical backup data without re-uploading completed chunks.
- Verifies `pruneOldBackups` keeps only the newest `N` matching `.smbackup` files and leaves unrelated files untouched (note: `DriveCopyWorker` passes `keepLast = 0` per owner request so older Drive backups are preserved without deletion).
- Verifies HTTP `403` `storageQuotaExceeded` and `accessNotConfigured` responses map to clear non-retryable plain-English error messages (`DriveNonRetryableException`).

## 4. Items requiring owner verification (cannot be verified from code alone)

1. **O26.1 GitHub Pages:** Enable GitHub Pages (`Settings › Pages › Branch: main / docs`) and confirm `https://syedmsidsm.github.io/SMscanner/` and `https://syedmsidsm.github.io/SMscanner/privacy.html` load over HTTPS.
2. **O26.2 & O26.3 Google Cloud Console:** Create the `SMscanner` project, enable Google Drive API, configure the External OAuth consent screen with ONLY `https://www.googleapis.com/auth/drive.file`, add Android OAuth clients for both release (`io.github.syedmsidsm.smscanner` + release keystore SHA-1) and debug (`io.github.syedmsidsm.smscanner.debug` + debug keystore SHA-1), publish to production, and verify Google's consent screen wording shows ONLY *"See, edit, create, and delete only the specific Google Drive files you use with this app"*.
