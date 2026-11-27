# Settings

Design for SMscanner, used in block 9–13, 26 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/W6EibFCYAWbNimZ5wWL1ne

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Settings | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Camera & scanning | [Camera.png](boards/Camera.png) | [Camera.html](boards/Camera.html) |
| 3 | 3 · When to show the crop screen | [CropChoice.png](boards/CropChoice.png) | [CropChoice.html](boards/CropChoice.html) |
| 4 | 4 · Text recognition | [Reading.png](boards/Reading.png) | [Reading.html](boards/Reading.html) |
| 5 | 5 · Names & PDF | [Documents.png](boards/Documents.png) | [Documents.html](boards/Documents.html) |
| 6 | 6 · App lock | [AppLock.png](boards/AppLock.png) | [AppLock.html](boards/AppLock.html) |
| 7 | 7 · Backup & restore | [Backup.png](boards/Backup.png) | [Backup.html](boards/Backup.html) |
| 8 | 8 · Online & updates | [Online.png](boards/Online.png) | [Online.html](boards/Online.html) |
| 9 | 9 · A new version is out | [NewVersion.png](boards/NewVersion.png) | [NewVersion.html](boards/NewVersion.html) |
| 10 | 10 · Dark or light | [Theme.png](boards/Theme.png) | [Theme.html](boards/Theme.html) |

### 1 · Settings

<img src="boards/Main.png" alt="1 · Settings" width="300">

### 2 · Camera & scanning

<img src="boards/Camera.png" alt="2 · Camera & scanning" width="300">

### 3 · When to show the crop screen

<img src="boards/CropChoice.png" alt="3 · When to show the crop screen" width="300">

### 4 · Text recognition

<img src="boards/Reading.png" alt="4 · Text recognition" width="300">

### 5 · Names & PDF

<img src="boards/Documents.png" alt="5 · Names & PDF" width="300">

### 6 · App lock

<img src="boards/AppLock.png" alt="6 · App lock" width="300">

### 7 · Backup & restore

<img src="boards/Backup.png" alt="7 · Backup & restore" width="300">

### 8 · Online & updates

<img src="boards/Online.png" alt="8 · Online & updates" width="300">

### 9 · A new version is out

<img src="boards/NewVersion.png" alt="9 · A new version is out" width="300">

### 10 · Dark or light

<img src="boards/Theme.png" alt="10 · Dark or light" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Settings

### Section: Documents, privacy, updates and theme

#### How Settings works

• Opens from the gear at the top left of Home.
• Holo preference screens: green section headers, each setting's current value under its name, square tick boxes. ON/OFF switches only for whole features (reading text, app lock, Google Drive copy).
• Changes save at once. There is no Save button.
• Auto shutter here and the switch in the camera panel are the same setting.
• Crop screen has three choices. The default is only when unsure.
• Scanner: Google's scanner is offered only on phones that have Google Play services.
• The four languages are built into the app, so nothing is downloaded. Fewer ticked languages read faster. Unticking one keeps the text already read.

#### Privacy, backup, updates and theme

• App lock: after 5 wrong PINs the app waits 30 seconds, doubling each time. Fingerprint uses Android's own fingerprint prompt. Locked documents never show in search.
• Recovery code: shown once when the PIN is set, for when the PIN is forgotten.
• Backup is one .smbackup file holding the pages, their text and the documents list. Restore only adds; nothing on the phone is deleted.
• Back up now opens Android's save screen, so the file can go to the phone, an SD card or Google Drive. Restore can open a file from any of them. Neither needs a sign-in inside SMscanner.
• Copy to Google Drive (off until you turn it on): sign in with Google once, then each automatic backup is uploaded to an SMscanner folder in your Drive, on Wi-Fi only by default, keeping the last 3. SMscanner asks Google only for the files it made itself, so it can't see anything else in your Drive. It uses the internet, so it is also listed in Online & updates.
• Theme: Dark (the default), Light, or Same as phone. The camera and crop screens stay black, and scanned pages stay white, in every theme.
• Online & updates is the one screen for everything that uses the internet. The update check follows the tick on the last welcome page and only reads the newest release on GitHub.
• Translate runs on the phone. Each language downloads once from Google (about 30 MB), then translating works offline and the text never leaves the phone. Downloaded languages are listed here and can be removed. GitHub version only: F-Droid doesn't allow Google's translator. There is no AI summary.
• New version: a phone notification opens this dialog. DOWNLOAD gets the APK from the GitHub release and hands it to Android's installer, which asks once to allow installs from SMscanner.
