# Security Review — Block 12 (New-version notice and in-app update)

Reviewed per SPEC Section 10.2 & 10.3 (S5, S6, S11, S12, S14, S15).

## 1. Trust boundaries introduced or modified

1. **GitHub Releases API JSON** (`https://api.github.com/repos/SyedMsidsm/SMscanner/releases`).
2. **Downloaded `SHA256SUMS` and APK assets** fetched over HTTPS from GitHub release asset hosts.
3. **Android package installer handoff** via `FileProvider` read-only URI (`REQUEST_INSTALL_PACKAGES` in `github` flavor only).

## 2. Rule-by-rule audit

| Rule | Status | Verification |
| --- | --- | --- |
| **S6 — Allowed hosts & HTTPS** | Pass | `UpdateReleaseParser.isAllowedHttpsUrl` allows only `https://` on `api.github.com`, `github.com`, `objects.githubusercontent.com`, `release-assets.githubusercontent.com`, and `github-releases.githubusercontent.com`. `FlavorUpdateChecker.openHttpsFollowingRedirects` manually inspects every 30x redirect target against this allowlist (never following redirects to arbitrary hosts or HTTP). |
| **S6 — 4-point APK verification** | Pass | `UpdateApkVerifier.verifyDownloadedApk` verifies (a) constant-time SHA-256 against `SHA256SUMS`, (b) `packageName == context.packageName`, (c) signing certificate SHA-256 equality with the installed app (`GET_SIGNING_CERTIFICATES`), and (d) `longVersionCode > installedVersionCode`. Any failure immediately deletes the downloaded file and returns `"This update couldn't be checked, so it wasn't installed."`. |
| **S5 — Manifest & F-Droid isolation** | Pass | `INTERNET` and `REQUEST_INSTALL_PACKAGES` are declared only in `app/src/github/AndroidManifest.xml`; the `fdroid` flavor uses a no-op `FlavorUpdateChecker` (`isSupported = false`) and hides the Online & updates UI completely. All notification `PendingIntent`s use `FLAG_IMMUTABLE`. |
| **S11 / S12 — No secrets or user data** | Pass | Unauthenticated public GitHub API request; zero tokens, zero document/user data sent or logged. |
| **S14 — Malformed API / HTML notes** | Pass | All network I/O runs on `Dispatchers.IO` with strict response size caps (2 MB JSON, 256 KB `SHA256SUMS`), timeouts, and HTML tag stripping (`stripHtmlToPlainText`) so release notes render strictly as plain text. |

## 3. Regression tests

Covered in `app/src/test/java/io/github/syedmsidsm/smscanner/Block12UpdateSecurityTest.kt`:
- Draft/prerelease/versionCode filtering and malformed JSON safety.
- HTML stripping from release notes.
- HTTPS host allowlist rejection of HTTP and non-GitHub hosts.
- `SHA256SUMS` parsing.
- All 4 S6 checks: wrong SHA-256, wrong package name, mismatched signing certificate, and same/older `versionCode`.
