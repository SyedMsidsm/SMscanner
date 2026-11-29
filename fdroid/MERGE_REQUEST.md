# F-Droid Submission Guide (Owner Items O14.1 – O14.3)

This guide gives exact click-by-click steps to submit **SMscanner** to F-Droid (free, open-source Android app store).

## Step 1 — Create a GitLab account (O14.1)
1. Go to https://gitlab.com/users/sign_up and create a free account.
2. Turn on two-factor authentication (2FA): click your avatar → **Edit profile** → **Account** → **Enable two-factor authentication**.

## Step 2 — Fork `fdroiddata` and open the Merge Request (O14.2)
1. Open https://gitlab.com/fdroid/fdroiddata and click **Fork** (top-right) into your own namespace.
2. In your fork, navigate to the `metadata/` folder.
3. Click **+** → **New file**.
4. Set **File name** to: `io.github.syedmsidsm.smscanner.yml`
5. Copy the entire contents of `fdroid/io.github.syedmsidsm.smscanner.yml` from this repository and paste it in.
6. Set **Commit message** to: `New App: io.github.syedmsidsm.smscanner`
7. Set **Target branch** to: `smscanner` (with *"Start a new merge request with these changes"* ticked) and click **Commit changes**.

## Step 3 — Paste this Merge Request description
**Title:** `New App: SMscanner (io.github.syedmsidsm.smscanner)`

**Description:**
```markdown
### Summary
Adds **SMscanner** (`io.github.syedmsidsm.smscanner`), a free and open-source (AGPL-3.0-only) offline document scanner for Android with page-edge detection, perspective crop, 7 filters, offline OCR (English, Arabic, Urdu, Kannada via Tesseract 5), searchable PDF export, encrypted backups, and App lock.

### F-Droid compliance checklist
- **Licence:** GNU AGPL-3.0-only (`LICENSE` in repo root).
- **Clean `fdroid` flavor:** Zero Google Play Services / ML Kit / Firebase dependencies (`fdroidReleaseRuntimeClasspath` verified clean, DEX verified clean).
- **Zero self-updater / zero internet permission:** The `fdroid` flavor omits `INTERNET` and `REQUEST_INSTALL_PACKAGES` entirely and uses a no-op stub for update checks.
- **Fastlane metadata:** Included in `fastlane/metadata/android/en-US/` (title, short & full descriptions, screenshots, changelogs).
- **Reproducible builds:** `dependenciesInfo` disabled in `app/build.gradle.kts`, deterministic archive ordering enabled, and verified byte-for-byte identical across clean builds.
```

## Step 4 — Answering reviewer questions (O14.3)
F-Droid review usually takes 1–4 weeks. If a reviewer posts any question or CI error on your merge request, paste their comment here and we will draft the exact reply or fix right away. Meanwhile, we can continue building Block 15+!
