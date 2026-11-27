# Privacy Policy — SMscanner

**Plain-English summary:** SMscanner keeps your scans and documents on your phone. It has **no ads**, **no analytics**, **no tracking**, **no crash-reporting SDK**, and **no SMscanner account**.

## What stays on your phone

- All scanned pages, rendered images, PDFs, tags, extracted text, signatures, and workflows are stored in SMscanner's private app storage on your phone.
- Your PIN and recovery code (when App lock is enabled) are hashed on the phone and never leave the phone or enter backups.
- If you tap **SEND** on the opt-in crash report dialog after a crash, Android's share sheet opens with a plain-text technical report (stack trace, phone model, Android version, app version — never document names, page text, PINs, or account names). You see the full text and choose whether to send it.

## What uses the internet (the complete list)

SMscanner works offline by default. Nothing goes over the internet except these six features, only when enabled or triggered by you:

| Feature | What is sent / fetched | When | Version |
| --- | --- | --- | --- |
| **New-version check** | A request to GitHub's public releases list (`api.github.com/repos/SyedMsidsm/SMscanner/releases`). No personal data. | Once a day, if switched on | GitHub only |
| **Downloading an update** | Downloads the new APK and `SHA256SUMS` from GitHub Releases. | Only when you tap **DOWNLOAD** | GitHub only |
| **Copy to Google Drive** | Uploads your `.smbackup` file to your own Google Drive (`drive.file` scope — SMscanner only sees files it created). | After automatic backup, if switched on | GitHub only |
| **Translate language packs** | One-time download of the language model from Google for on-device translation. | First time you translate a language | GitHub only |
| **Web page to PDF** | Fetches the web address you typed in. | Only when you use that tool | Both |
| **Sharing** | Sends whatever file or text you chose, through the app you pick. | Only when you tap **Share** | Both |

Nothing else in SMscanner connects to the internet.

## Contact

Questions or privacy concerns can be raised on the GitHub repository: https://github.com/SyedMsidsm/SMscanner
