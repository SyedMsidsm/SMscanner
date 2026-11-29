# SMscanner — Build Specification

**Spec version:** 1.3 · 27 November 2026 (1.1: designs exported into `docs/design/`; builder-neutral wording. 1.2: every remaining screen designed (3.2); old-app pieces copied into `docs/reference/old-app/`. 1.3: designs 07 and 08 approved; every design note brought into this spec (section 17); easy-PIN warning and Split range check written into their blocks)
**Repository:** https://github.com/SyedMsidsm/SMscanner
**Licence:** GNU AGPL-3.0
**Readers:** the builder (an AI coding agent such as Claude or Gemini, or a person, working with the owner) and the owner, who tests every block on their phone. The owner does not write code. Everything a builder needs is in this repository: this spec, `docs/PROGRESS.md`, and the designs in `docs/design/`.

> **Start every working session by reading section 0 of this file and `docs/PROGRESS.md`.** Section 0 says how we work. PROGRESS.md says where we are.

## Contents

0. [How we work (read first)](#0-how-we-work-read-first)
1. [What SMscanner is](#1-what-smscanner-is)
2. [Decisions the owner has made](#2-decisions-the-owner-has-made)
3. [Designs and look](#3-designs-and-look)
4. [Technology](#4-technology)
5. [Architecture](#5-architecture)
6. [Data model](#6-data-model)
7. [Files on the phone](#7-files-on-the-phone)
8. [Settings](#8-settings)
9. [Permissions](#9-permissions)
10. [Security rules](#10-security-rules)
11. [Builds, signing, versions and releases](#11-builds-signing-versions-and-releases)
12. [Testing](#12-testing)
13. [The blocks (the build plan)](#13-the-blocks-the-build-plan)
14. [Reusing pieces of the old app](#14-reusing-pieces-of-the-old-app)
15. [Open questions](#15-open-questions)
16. [Glossary](#16-glossary)
17. [Behaviour notes from the designs](#17-behaviour-notes-from-the-designs)

---

## 0. How we work (read first)

### 0.1 One block at a time

The app is built in **blocks** (section 13). A block is one feature, or a few features that cannot work without each other. When a block contains several tools, **each tool is its own sub-block** (for example 18.1, 18.2) and goes through the whole rhythm below on its own.

Every block and sub-block follows the same rhythm:

1. **Start** the block (0.3).
2. **Do the steps in order.** Every step ends with a **Check**. Do not start the next step until the check passes. If a check fails and you cannot fix it, stop and tell the owner (0.6).
3. **Finish** the block (0.4): build a test version and publish it as a GitHub pre-release.
4. **The owner tests** it on their phone, following the block's **Owner test** list.
5. **Wait.** Stop and wait for the owner's results. Do not start other work in the meantime.
6. **Fix** what the owner reports, publish a new test version, and go back to step 4.
7. **Close** the block (0.5) only when the owner says it is OK. Only then start the next block.

```
Start ─▶ Step 1 ─check─▶ Step 2 ─check─▶ … ─▶ Finish (test version)
                                                    │
                     ┌──────── fix ◀── not OK ──── Owner tests on phone
                     ▼                                │
              new test version ─────────────────────▶ │
                                                     OK
                                                      ▼
                                          Close ─▶ next block
```

### 0.2 Golden rules

1. **Never skip ahead.** Never start a block, sub-block or step before the one before it is closed or checked.
2. **Design before code.** A screen is built only from an approved design board (section 3). If a block needs a screen that has no approved board, the block's first step is to design it and stop for the owner's approval.
3. **Never lose the owner's data.**
   - Never use destructive database migrations. Every schema change gets a written migration and a migration test.
   - Never change the application ID after the first release, and never change the release signing key.
   - Write files to a temporary name, then rename. A crash must never leave a half-written page, PDF or backup.
   - Delete a document's files only through the recycle bin (after 30 days or "Delete forever"), or when the owner deletes a single page.
   - Restoring a backup only adds documents. It never deletes or overwrites what is already on the phone.
4. **The internet only for the uses listed in 1.4.** No analytics, no crash-reporting services, no ads, no accounts other than the optional Google Drive copy.
5. **No gimmicks.** A feature appears in the app only when it works well on the owner's phone. No "coming soon" tiles, buttons or menu items: anything not built yet is hidden.
6. **Ask before adding.** Ask the owner before adding a permission, a library, or any feature that is not in this spec, and explain why in plain English.
7. **Plain English with the owner.** Say what was done, what to test and what is not done or not checked. No jargon.
8. **Never handle the owner's passwords.** The owner types every password themselves (signing key, GitHub, Google, F-Droid). Never put a password in a file, a commit, a chat message or a command line.
9. **Keep the documents true.** Update `docs/PROGRESS.md` after every step, `CHANGELOG.md` with every test version, and this spec in the same commit whenever a decision changes.
10. **Keep `main` working.** Every commit on `main` builds and passes its tests.
11. **Security rules are part of every block** (section 10). A block is not finished while one of them is broken.
12. **Never block the screen.** Image, PDF, OCR, zip and database work runs off the main thread. Never swallow `CancellationException`; never leave an empty `catch`.
13. **All text the user sees lives in `strings.xml`.** The app's menus are in English (owner's decision), but no text is hard-coded in code.

### 0.3 Starting a block

1. Read section 0, `docs/PROGRESS.md` and the block's text in section 13.
   **Check:** you can say in one sentence what the block delivers.
2. Update `main` and create the block branch: `git switch main`, `git pull`, `git switch -c block-NN-short-name` (sub-blocks: `block-NN-M-short-name`).
   **Check:** `git status` shows a clean tree on the new branch.
3. Open every design board listed for the block and read its notes in section 17. Write the list of elements and behaviours to build into `docs/PROGRESS.md` under the block, one line each, as a checklist.
   **Check:** every element on the boards and every behaviour in their notes is in the list. Anything unclear is asked before writing code.
4. Check the block's **Needs before starting** list (earlier blocks closed, owner items done).
   **Check:** all met. If not, stop and ask the owner.
5. Mark the block **In progress** in `docs/PROGRESS.md` and commit.
   **Check:** the commit is pushed to the block branch.

### 0.4 Finishing a block (making a test version)

1. Run all checks: unit tests, lint and release builds of **both** versions (the exact Gradle tasks are in 11.5).
   **Check:** everything passes, with no new lint errors.
2. Inspect the merged manifest of both versions.
   **Check:** only the permissions in section 9 are present, each in the right version.
3. Record the APK sizes in `docs/PROGRESS.md`.
   **Check:** within the budget in 11.6, or the overrun is explained to the owner.
4. Update `CHANGELOG.md` with a plain-English "What's new" for this test version, and update `docs/PROGRESS.md`.
5. Push the branch and open a pull request into `main` titled `Block NN: name`.
   **Check:** CI is green.
6. Tag the branch `vX.Y.Z-beta.N` (11.3) and push the tag. The release workflow builds the GitHub version and publishes a **pre-release** with `SMscanner-X.Y.Z-beta.N.apk` and `SHA256SUMS`.
   **Check:** the release page shows both files and is marked pre-release.
7. Send the owner one message with: (a) what's new, in plain English; (b) the install link; (c) the block's **Owner test** list, numbered; (d) anything not done or not checked. Then **stop and wait**.

### 0.5 Closing a block

Only when the owner says the block is OK, in their own words:

1. Merge the pull request into `main`.
2. Tag `main` with `vX.Y.0` and publish it as a normal release (not a pre-release).
3. In `docs/PROGRESS.md`, mark the block **Done**, with the date and the owner's words.
4. Start the next block only when the owner says to go on.

### 0.6 When something goes wrong

- **A check fails and you can't fix it:** stop. Tell the owner in plain English what failed, why it matters and the options, with your recommendation.
- **The owner finds a bug in a block that is already closed:** fix it on the current block's branch as its own commit, note it in `CHANGELOG.md`, and add it to the current Owner test list so the owner can re-check it.
- **A library or tool behaves differently from what this spec assumes:** stop, explain, and propose the smallest change. Update this spec once the owner agrees.
- **A feature can't be done well on a phone:** say so plainly. Never fake it.

### 0.7 What the owner does

- Installs each test version from the GitHub link, goes through the Owner test list and replies with what worked and what didn't. Screenshots help.
- Does the owner-only items (two-step login, signing-key passwords, GitHub secrets, Google Cloud, F-Droid account). Each one comes with click-by-click steps in its block.
- Says **OK** to close a block, and says when to start the next one.

---

## 1. What SMscanner is

### 1.1 In one sentence

A free, open-source Android app that turns paper into clean, searchable PDFs, reads text in **English, Arabic, Urdu and Kannada**, and has a full set of PDF tools, all working offline, with no ads, no account and no tracking.

### 1.2 Who it is for

People who scan papers in those four languages: shop owners with receipts and invoices, students with notes and books, office workers sending documents, families keeping their papers in order.

### 1.3 Principles

- **Scanning and reading as good as Samsung's built-in scanner.** Quality comes first.
- **Offline by default.** Everything works without the internet, except the few things listed in 1.4.
- **Private.** Nothing leaves the phone unless the user does something that clearly sends it.
- **Real features only.** Every feature works well, or it isn't shown.
- **Familiar flow.** The scan flow follows OKEN's screens; the look is Android 2012 "Holo" with SMscanner green (section 3).
- **Open source.** AGPL-3.0, built in the open on GitHub.

### 1.4 What uses the internet (the complete list)

| Feature | What goes over the internet | When | Version |
| --- | --- | --- | --- |
| New-version check | A request to GitHub's public releases list. No personal data. | Once a day, if switched on | GitHub |
| Downloading an update | The new APK from the GitHub release | When the user taps DOWNLOAD | GitHub |
| Copy to Google Drive | The backup file, to the user's own Google Drive | After each automatic backup, if switched on | GitHub |
| Translate language packs | A one-time download of each language from Google | The first time a language is used | GitHub |
| Web page to PDF | The web page the user typed in | When that tool is used | Both |
| Sharing | Whatever the user shares, through the app they choose | When the user shares | Both |

Nothing else. No analytics, crash-reporting service or ads in either version.

### 1.5 Two versions from one codebase

| | GitHub version | F-Droid version |
| --- | --- | --- |
| Where people get it | GitHub Releases | F-Droid app store |
| New-version notice and in-app update | Yes | No (F-Droid updates it) |
| "Google's scanner" as a backup choice | Yes, on phones with Google Play services | No |
| Copy to Google Drive (automatic) | Yes | No ("Back up now → save to Drive" still works) |
| Translate | Yes (Google's on-device translator) | No |
| Everything else | Yes | Yes |

F-Droid does not allow Google's code inside apps, so the Google pieces live only in the GitHub version (5.4). Both versions share the same application ID. Someone can switch from one to the other without reinstalling only if F-Droid publishes our own signed APK (reproducible builds, Block 14); otherwise they must back up, reinstall and restore.

### 1.6 Everything the app does

Every item becomes a block or sub-block in section 13.

- **Start:** opening animation, three welcome pages.
- **Scan:** own camera with 5 modes (Docs, ID Card, Book, QR Code, To Text), page edges found automatically, auto shutter, crop screen when unsure, 7 filters, import from gallery, "Google's scanner" as a backup choice (GitHub version).
- **Documents:** Home list and grid, tags, sort, search inside the text of every page, select mode, recycle bin, Document screen with page grid, sharing as PDF / pictures / long image / text / Word, printing through Android's print screen.
- **Reading text:** in four languages, unsure words marked, fix a word, find, copy, share, save as .txt or .docx, searchable PDFs.
- **Settings:** camera and scanning, text recognition, names and PDF, backup and restore, app lock, online and updates, theme (Dark / Light / Same as phone), about.
- **Safety:** backup and restore (.smbackup, optional password, automatic backup to a folder, copy to Google Drive), app lock (PIN, fingerprint, recovery code), import of old Abdul's Scanner backups.
- **Updates:** new-version notice and in-app update from GitHub (GitHub version).
- **Screenshot card:** offers a screenshot you just took for scanning.
- **Page editor (Edit PDF):** crop, rotate, filter, adjust, sign, text, draw, watermark, pages, retake.
- **Opening files:** open PDFs and other files from other apps, view them, add them to SMscanner.
- **Tools (38):**
  - Scan: Scan to PDF, ID card, Book, QR code, To text, Translate, Collage
  - Convert to PDF: Pictures, Word, Excel, PowerPoint, Web page
  - Convert from PDF: Word, Excel, PowerPoint, JPG, Markdown, PDF/A
  - Organize: Merge, Split, Remove pages, Extract pages, Organize pages, Rotate
  - Edit: Edit PDF, Page numbers, Watermark, Crop pages, Forms
  - Optimize: Compress, Repair, Make searchable
  - Security: Sign, Protect, Unlock, Redact, Compare
  - Automate: Workflows
- **F-Droid version.**

---

## 2. Decisions the owner has made

All dated 2026-11-27 unless noted. Change a decision only when the owner changes it, and update this table in the same commit.

| # | Decision |
| --- | --- |
| D1 | SMscanner is a fresh rebuild, using only the idea of the old Abdul's Scanner app plus a few tested pieces of it (section 14). |
| D2 | Public, open-source repository. Licence AGPL-3.0, so AGPL libraries such as MuPDF may be used. |
| D3 | Text reading in English, Arabic, Urdu and Kannada. The engine for each language is chosen by measurement in Block 1. |
| D4 | Installed from GitHub Releases, with a new-version notice in the app. Also published on F-Droid (free). |
| D5 | Offline by default. The only internet uses are those in 1.4. |
| D6 | Scanning and reading "as good as Samsung's"; no gimmicks; every feature real. |
| D7 | Design first, then build one block at a time. The owner tests each feature on their phone right after it is built. |
| D8 | The scan flow matches OKEN screen for screen. Own camera (CameraX), with Google's scanner as a backup choice in Settings (GitHub version). |
| D9 | Crop screen: "only when unsure" by default, with a three-way setting (only when unsure / after every photo / never). |
| D10 | Auto shutter on by default, with a switch in the camera panel and in Settings (the same setting). |
| D11 | OKEN's 5 camera modes and 7 filters, Magic Color by default. |
| D12 | Look: Android 2012 Holo, dark by default, SMscanner green `#33D69B` where Holo used blue. Light mode and "Same as phone" offered in Settings › Theme. |
| D13 | Logo D2: white viewfinder corners on a dark tile, "SM" green above a scan line and white outline below. |
| D14 | Keep **every** feature in the plan; no cut-down version 1. |
| D15 | AI summary is dropped. Translate stays, running on the phone with Google's free on-device translator (GitHub version only). |
| D16 | The app's own menus stay in English (no UI translation). |
| D17 | Backup to the user's own Google Drive: by hand through Android's save screen (both versions) and automatically with "Copy to Google Drive" (GitHub version). |
| D18 | The screenshot card is wanted (Home card + Settings switch). |
| D19 | Measure the text readers first (Block 1) before building screens that depend on them. |
| D20 | Add a privacy policy page, a SECURITY.md, an optional "Send crash report" button, and a small group of testers using test versions. |
| D21 | Test on the owner's own phone first; later also on a cheap Android phone. |
| D22 | Workflows: ready-made workflows plus "make your own", at most about 5 steps, run only when tapped, built last. |
| D23 | Every block must be written step by step in this spec (start, steps with checks, owner test), and the builder stops for the owner's results after each block. |
| D24 | The designs 07 Everyday screens and 08 Tool screens are approved, including every behaviour in their notes. |
| D25 | No detail may live only on a design canvas: every note from every design is part of this spec (section 17), including the easy-PIN warning (Block 11) and the Split range check (Block 18.1). |
| D26 | Block 1 OCR winners (measured on Galaxy S24 Ultra, 2026-11-27): English uses ML Kit Latin (GitHub version) and Tesseract 5 `tessdata_fast` (F-Droid version & mixed pages); Arabic, Kannada, and Urdu use Tesseract 5 `tessdata_fast` (10.06 MB total), with Urdu marked "Beta" in Settings (Nastaliq CER ~18–24%). PaddleOCR ONNX and `tessdata_best` were dropped after benchmarking. |

---

## 3. Designs and look

### 3.1 The approved design boards

**Every approved board is in this repository under [`docs/design/`](design/README.md)**, so any builder can use them. Each board is one screen in one state. For each design folder: a picture of every board, the exact rendered screen as plain HTML (every size and colour), the design source, and the canvas notes that explain behaviour (3.6). The originals are Design canvases on claude.ai, private to the owner; the links below are for the owner.

| Design | Folder in the repository | What it covers | Used in block | Original (owner only) |
| --- | --- | --- | --- | --- |
| 01 Scan flow | [`docs/design/01-scan-flow/`](design/01-scan-flow/) | The whole scan flow at a glance, screen by screen compared with OKEN | 2–6 | [canvas](https://claude.ai/artifact/5rz1VgssovM375c9dRd56J) |
| Logo | [`docs/design/logo/`](design/logo/) | Logo concepts; **D2 (white corners)** approved | 0 | [canvas](https://claude.ai/artifact/TFt3Q1U3CHmytahN99bGAq) |
| Opening screen | [`docs/design/opening-screen/`](design/opening-screen/) | Logo animation, 4-frame storyboard, 3 welcome pages | 0 | [canvas](https://claude.ai/artifact/RZp8YM7aDT3hZrE7sFtmgE) |
| 02 Camera | [`docs/design/02-camera/`](design/02-camera/) | 12 camera states: modes, menus, page counter | 2, 3 | [canvas](https://claude.ai/artifact/1zyqyxR9CGj3HdtvopaE3s) |
| 03 Crop | [`docs/design/03-crop/`](design/03-crop/) | 6 crop states: 8 handles, helper line, Auto Crop, Retake, Continue | 4 | [canvas](https://claude.ai/artifact/SbrLYuJNGhZCFgvCEXhvjj) |
| 04 Review & filters | [`docs/design/04-review/`](design/04-review/) | 6 states: name, Done, pager, 7 filters, Retake · Add · Left · Crop | 5 | [canvas](https://claude.ai/artifact/N8o7K5kWRM9kVYeaxvFUND) |
| 05 Document | [`docs/design/05-document/`](design/05-document/) | 6 states: page grid, select mode, reading-text banner, Share sheet, More menu, Undo | 6, 8 | [canvas](https://claude.ai/artifact/3pUeJndfvA9uCXEmXNRzh4) |
| 06 Home | [`docs/design/06-home/`](design/06-home/) | List, grid, search, select, first launch, screenshot card, **light mode** (board 7), 2015 option (board 8, reference only) | 7, 9, 13 | [canvas](https://claude.ai/artifact/A6QGz81JJxCG3WbancnwrM) |
| Text view | [`docs/design/text-view/`](design/text-view/) | 7 boards: text, still reading, fix word, find, Arabic, Urdu + Kannada, Save as | 8, 20 | [canvas](https://claude.ai/artifact/EZNv3YsWQChF3FBzCqovsM) |
| Settings | [`docs/design/settings/`](design/settings/) | 10 boards: all Settings screens, crop dialog, new-version dialog, theme dialog | 9–13, 26 | [canvas](https://claude.ai/artifact/W6EibFCYAWbNimZ5wWL1ne) |
| Tools | [`docs/design/tools/`](design/tools/) | 9 boards: Tools tab, search, Translate first time, whole list, the common tool flow with Merge | 17–27 | [canvas](https://claude.ai/artifact/R9crnkUEQcf56qoC8rBZZ7) |
| Page editor | [`docs/design/page-editor/`](design/page-editor/) | 9 boards: Edit PDF, filter, adjust, pages, sign, new signature, text, draw, watermark | 15 | [canvas](https://claude.ai/artifact/AtgSHvzjmXXZ24cVrQJSg9) |
| 07 Everyday screens | [`docs/design/07-everyday/`](design/07-everyday/) | 40 boards: Home menus and dialogs, tag manager, recycle bin, page viewer, safety dialogs, backup and restore, app lock, updates, Google Drive, file viewer. Approved 27 Nov 2026 (3.2) | 0, 2, 6, 7, 10–13, 16, 26 | [canvas](https://claude.ai/artifact/Em1EFCTCdqnzEzKRRyFEep) |
| 08 Tool screens | [`docs/design/08-tool-screens/`](design/08-tool-screens/) | 43 boards: every tool's own screen, Translate, Workflows. Approved 27 Nov 2026 (3.2) | 18–25, 27 | [canvas](https://claude.ai/artifact/LWVtBSkW3miZkPRcfxAtNx) |

Rules:

- Where a board and this spec disagree, **this spec wins**. Tell the owner about the difference.
- Sample content on boards (names, amounts, dates) is made up.
- The notes on each canvas explain behaviour. They are part of the design and are copied word for word into section 17 (and each folder's `README.md`).
- When the owner approves a change to a design, export it again into `docs/design/` (3.6) in the same commit, so the repository copy never goes stale.

### 3.2 Screens designed and approved on 27 November 2026

Every screen that had no design now has one, in two more canvases: **07 Everyday screens** (40 boards) and **08 Tool screens** (43 boards). They use the same Holo kit and carry notes that explain behaviour, edge cases and wording. The owner approved both canvases on 27 November 2026, including every behaviour in their notes (section 17.13 and 17.14).

| Block | Boards |
| --- | --- |
| 0 | 07: 11 Crash report |
| 2 | 07: 12 Camera access is off, 13 Unfinished scan, 16 Leaving the camera with pages |
| 6 | 07: 9 Page viewer, 10 Move pages |
| 7 | 07: 1 Filter menu, 2 Sort menu, 3 ⋮ menu, 4 Rename, 5 Tags, 6 Manage tags, 7 Recycle bin, 8 Empty the bin; 15 Phone almost full (7.4) |
| 10 | 07: 17–24 (backing up, password, saved, restore summary, wrong password, restored, automatic backup, failed banner) |
| 11 | 07: 25–30 (lock screen, wait, set PIN, PINs didn't match, recovery code, forgot PIN) |
| 12 | 07: 31–33 (downloading, couldn't be checked, allow installs) |
| 13 | 07: 14 (asking once) |
| 16 | 07: 36–40 (viewer, find, password, couldn't be opened, added to Docs) |
| 18 | 08: 1–5 (split, remove, extract, organize, rotate) |
| 19 | 08: 6–11 (QR link, QR Wi-Fi, QR history, ID card, book split, collage) |
| 20 | 08: 12–14 (translate to, translating, translation) |
| 21 | 08: 15–17 (pictures, Word/Excel/PowerPoint, web page) |
| 22 | 08: 18–23 (JPG, Word, Excel, PowerPoint, Markdown, PDF/A) |
| 23 | 08: 24–27 (page numbers, watermark, crop pages, forms) |
| 24 | 08: 28–31 (compress, repair, repaired, make searchable) |
| 25 | 08: 32–36 (protect, unlock, redact, redact confirm, compare); Sign uses the page editor |
| 26 | 07: 34–35 (copy to Google Drive, stop copying) |
| 27 | 08: 37–43 (workflows, edit, add a step, step options, running, done, step failed) |

**Settings choice dialogs.** Every Settings row with a choice (page size, file size, share as, starting filter, scanner, relock time, automatic backup day, theme, crop screen) opens a Holo radio dialog exactly like Settings boards 3 and 10: the row's name as the title, the values from section 8 as options, the current one selected, CANCEL at the bottom; picking an option saves and closes. The name pattern row opens a dialog with a text field, a live example under it ("New Doc 27-11-2026 19.30") and the codes it understands (`dd`, `MM`, `yyyy`, `HH`, `mm`), with CANCEL | SAVE.

### 3.3 The Holo look

**Dark theme (default)**

| Token | Value | Used for |
| --- | --- | --- |
| Status strip | `#000000` | 28 dp strip at the top of every screen |
| Page | `#0C0C0C` | Screen background |
| Action bar | `#1C1C1C` | Top bar; title in Roboto Light, 20–22 sp, white |
| Panel | `#161616` | Panels, sheets, tool areas |
| Card / tile | `#141414` with 1 dp `#2A2A2A` border | Tiles, grid cards |
| Accent | `#33D69B` | Section headers, lines, ticks, selected states |
| Deep green | `#0F7A55` | Pressed states; green text on light surfaces |
| Text on green | `#06281C` | Text on green buttons and ON switches |
| Text | `#F2F2F2` / `#FFFFFF` | Main text |
| Secondary text | `#A8A8A8` | Summaries, metadata |
| Dividers | `#222222`, `#2A2A2A`, `#3A3A3A` | Rows, borders, dialog edges |
| Unsure word | `#F0B05C` dotted underline | Text view words the reader isn't sure about |
| Camera button | `#13A06F` | Round camera button on Home and Tools |

**Light theme** (Home board 7)

| Token | Value |
| --- | --- |
| Status strip | `#000000` |
| Page | `#F7F7F7` |
| Action bar and bottom bar | `#EDEDED`, with a 1 dp `#CFCFCF` / `#D0D0D0` edge |
| Card | `#FFFFFF` with 1 dp `#DADADA` border |
| Text / secondary text | `#1A1A1A` / `#5E5E5E` |
| Dividers | `#DADADA` |
| Green text and lines | `#0F7A55` (the bright green is too faint on light backgrounds) |
| Camera button | `#13A06F` |

In every theme, the **camera and crop screens stay black** and **scanned pages stay white**.

**Components** (build them once in `ui/holo/` and use them everywhere):

- **Section header:** 13 sp bold, uppercase, letter-spacing 0.08 em, green, with a 2 dp green line under it.
- **Tick box:** 22 dp square, 2 dp `#7A7A7A` border; the green tick overflows the box (Holo style).
- **ON/OFF switch:** 88 × 30 dp track, 42 dp thumb with the word ON or OFF. ON = green thumb with dark text; OFF = `#4A4A4A`. Used only for whole features.
- **Radio:** 24 dp circle, 2 dp `#7A7A7A` border, 12 dp green dot.
- **Dialog:** `#1C1C1C` with 1 dp `#3A3A3A` border; green title with a 2 dp green line; CANCEL at the bottom, or a two-button grid (e.g. LATER | DOWNLOAD).
- **Done bar:** `✕ CANCEL | ✓ DONE` replacing the action bar, with a 2 dp green bottom line.
- **Bottom bars:** 70 dp, icons with uppercase labels (10.5–11 sp, letter-spaced).
- **Preference row:** title 17 sp, current value under it in 13.5 sp secondary text, 56/72 dp high.
- **Slider:** thin track, green filled part, square-ish thumb.
- **Undo bar:** Gmail-style bar at the bottom with UNDO.

### 3.4 The logo (D2)

- Dark tile: vertical gradient `#2A2A2A` → `#121212`.
- White viewfinder corners: on a 1024 grid, path `M200 310 V200 H310 M714 200 H824 V310 M824 714 V824 H714 M310 824 H200 V714`, stroke 40, round caps and joins.
- "SM" in Montserrat ExtraBold (800), size 300, letter-spacing −8, centred at (512, 617). Above y = 512 it is solid `#33D69B`; below y = 512 it is a white outline (stroke 9) with no fill.
- Scan line: rectangle x 200–824, y 506–518, corner radius 6, `#33D69B`.
- For the app icon, convert the letters to paths (no font at run time). Make an adaptive icon (tile = background, rest = foreground) and a one-colour monochrome version for Android 13+ themed icons.

**Opening animation** (Opening screen board): the white corners close in from 0.2 to 0.6 s; the green scan line sweeps down and turns "SM" green from 0.6 to 1.4 s; the name "SMscanner" fades in from 1.4 to 1.8 s.

### 3.5 Fonts (bundled; all SIL Open Font Licence or Apache)

Roboto (all UI text, bundled so Samsung and other phones match the design), Montserrat ExtraBold (logo only, as paths), Noto Naskh Arabic, Noto Nastaliq Urdu, Noto Sans Kannada. List each in `NOTICE`.

### 3.6 Reading the design files

Each folder in `docs/design/` has:

- `README.md`: the boards in order with their pictures, and the canvas notes that explain behaviour.
- `boards/<Name>.png`: the look. Phone boards are 390 × 844; 1 px in a board = 1 dp on the phone.
- `boards/<Name>.html`: the same screen as plain HTML with final values. Take exact sizes, colours, fonts and wording from here.
- `source/`: the design source (`Main.dc.html` draws the screen; other files set its state; `canvas.json` lists boards and notes).

How to use them when building a screen: list every element from the pictures (0.3, step 3), take measurements and colours from the HTML, take behaviour from the notes and this spec, and build with the Holo kit (3.3) rather than copying HTML. `docs/design/README.md` explains how to re-export a design after the owner changes it.

---

## 4. Technology

### 4.1 Choices

| Area | Choice | Licence | Version |
| --- | --- | --- | --- |
| Language | Kotlin | Apache-2.0 | Both |
| UI | Jetpack Compose, with our own Holo components (not Material's look) | Apache-2.0 | Both |
| Navigation | Navigation Compose, single activity | Apache-2.0 | Both |
| Database | Room (with FTS4 for search) | Apache-2.0 | Both |
| Settings storage | DataStore Preferences | Apache-2.0 | Both |
| Background jobs | WorkManager | Apache-2.0 | Both |
| Camera | CameraX | Apache-2.0 | Both |
| JSON | kotlinx.serialization | Apache-2.0 | Both |
| Thumbnails | Coil | Apache-2.0 | Both |
| Fingerprint | androidx.biometric (stable release only) | Apache-2.0 | Both |
| PDF writing, merging, encryption, forms | PdfBox-Android | Apache-2.0 | Both |
| PDF viewing and text extraction | Android `PdfRenderer` or MuPDF, chosen in Block 16 | Platform / AGPL-3.0 | Both |
| QR codes | ZXing core | Apache-2.0 | Both |
| Text reading (OCR) | Chosen in Block 1 from Tesseract (Tesseract4Android), PaddleOCR models on ONNX Runtime, and ML Kit Latin (English only) | Apache-2.0 / MIT / Google terms | Tesseract and PaddleOCR: both versions; ML Kit: GitHub only |
| Page edge finding | Chosen in Block 3 (classic image processing with OpenCV, or a small open model on ONNX Runtime) | Apache-2.0 / MIT | Both |
| Google's scanner (backup choice) | ML Kit Document Scanner (Play services) | Google terms | GitHub only |
| Translate | ML Kit on-device Translation | Google terms | GitHub only |
| Google Drive | Google Identity Services (authorization) + Drive REST API v3 over HTTPS | Google terms | GitHub only |

### 4.2 Library versions

Use the **newest stable** version of every tool and library on the day Block 0 starts. Write them in `gradle/libs.versions.toml` and in `docs/VERSIONS.md` with that date. Never use alpha or beta releases unless no stable one exists, and then ask the owner first. For reference, the old app's spec listed Gradle 9.9.0, Android Gradle Plugin 9.5.1, Kotlin 2.4.21, compileSdk/targetSdk 37 and minSdk 26 as the newest on 2026-11-10; check, don't copy.

- **minSdk 26** (Android 8.0).
- **targetSdk** = the newest the toolchain supports.

### 4.3 Not used, on purpose

Firebase, any analytics or crash SDK, ads, Hilt/Dagger (manual dependency injection is simpler here), Apache POI (too heavy; we read and write .docx/.xlsx XML ourselves), `android:largeHeap` (fix memory use instead), alpha/beta libraries.

### 4.4 Licences

Every library must be compatible with AGPL-3.0 (for example Apache-2.0, MIT, BSD, LGPL, GPL-3.0, AGPL-3.0). Google's closed libraries (ML Kit, Play services) are allowed **only** in the GitHub version. `NOTICE` lists every library and font with its licence. The About screen shows the same list.

---

## 5. Architecture

### 5.1 Shape of the app

- **One activity** (`MainActivity`, a `FragmentActivity` so the fingerprint prompt works) hosting Compose with Navigation Compose.
- **MVVM:** every screen has a `ViewModel` that exposes one `StateFlow<UiState>`. Screens call ViewModel functions; they never touch the database or files.
- **Repositories** wrap Room, files and settings.
- **Manual dependency injection:** `AppContainer` is created in `SMscannerApp.onCreate()` and holds the singletons. ViewModels get their dependencies through a factory built from it.
- **Pure logic is separate** (geometry, filters on pixel arrays, parsers, backup format, PDF coordinates, OCR text handling) so it can be unit-tested without a phone.
- **WorkManager** runs background jobs: reading text, rebuilding PDFs, automatic backups, Drive uploads, recycle-bin clean-up, update checks, long tool jobs.

### 5.2 The core idea: a document is an ordered list of page images

Every document, however it was made (scan, import, ID card, book, collage, tool result), is:

- one `documents` row, and
- an ordered list of `pages`. Each page has:
  - a **source image**: exactly what the camera or import gave us, never changed;
  - **edit instructions**: crop corners, rotation, filter, brightness, contrast;
  - **marks**: signature, text, drawing and watermark layers from the page editor, stored separately so each can be moved, changed or removed later;
  - a **rendered image**: source + edit instructions + marks;
  - **read text**: the text and word boxes found by the reader.

The document's PDF is always built from the rendered images, with the read text as an invisible layer so it can be searched and copied. Every edit is reversible because the source image never changes.

### 5.3 One save path

There is exactly **one** way a new page enters the app: `AddPagesUseCase` (old-app lesson: five copies of the save logic drifted apart). It:

1. copies each image to `docs/{docId}/src/{pageId}.jpg`, upright and at most 3508 px on the long side (A4 at 300 dpi), JPEG quality 90;
2. inserts the document and page rows in one transaction;
3. renders each page and makes its thumbnail;
4. queues the background PDF rebuild and text reading.

### 5.4 GitHub and F-Droid versions in code

- Gradle product flavors `github` and `fdroid` in the dimension `store`.
- Shared code in `src/main` talks to small interfaces: `GoogleScanner`, `Translator`, `UpdateChecker`, `DriveCopy`, `LatinOcr`.
- `src/github` holds the real implementations. `src/fdroid` holds "not available" implementations.
- The UI hides any feature whose implementation says it isn't available. No greyed-out "not in this version" buttons.
- **Check in CI:** the `fdroid` dependency tree contains no `com.google.android.gms`, `com.google.mlkit`, `com.google.firebase` or other closed artifact.

### 5.5 Background PDF rebuilds

Old-app lesson: the PDF was rebuilt on every tap, making big documents slow. Here, every change marks the document "PDF out of date" and queues one rebuild (unique work per document, replacing any queued one). Sharing or exporting waits for the rebuild, with a short "Updating PDF…" progress.

### 5.6 Errors and memory

- No empty `catch`. `CancellationException` is always rethrown.
- Errors the user sees are in plain English and say what to do next.
- Decode bitmaps at the size needed (`inSampleSize`) and handle pages one at a time. Never hold a whole document's full-size bitmaps in memory.

### 5.7 Packages (suggested)

```
app/src/main/java/io/github/syedmsidsm/smscanner/
├── SMscannerApp.kt, MainActivity.kt
├── di/            AppContainer.kt
├── data/          db/ (entities, DAOs, migrations), files/ (FileStore, SafePaths, MirrorStore),
│                  settings/, repo/
├── domain/        scan/, imaging/ (filters, crop, render), pdf/, ocr/, search/, backup/,
│                  security/, office/, qr/, translate/, update/, drive/, tools/, workflows/
├── work/          ReadTextWorker, PdfRebuildWorker, AutoBackupWorker, DriveCopyWorker,
│                  TrashPurgeWorker, UpdateCheckWorker, ToolJobWorker
└── ui/            holo/ (components and theme), nav/, screens/<one folder per screen>
app/src/github/…   real Google-based implementations
app/src/fdroid/…   "not available" implementations
```

---

## 6. Data model

Database `smscanner.db`. `exportSchema = true`, with schema files committed in `app/schemas/`. Foreign keys on. Start at version 1. Every change: a written migration plus a migration test. Never destructive.

### 6.1 `documents`

| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | Random UUID v4, lower-case. Validated wherever it comes from outside (S1). |
| `searchRowId` | INTEGER UNIQUE | The row number of this document in the search index (fixes the old app's duplicate-rows bug). |
| `name` | TEXT | Default pattern from Settings, e.g. `New Doc 27-11-2026 19.30`. |
| `kind` | TEXT | `SCAN`, `ID_CARD`, `BOOK`, `COLLAGE`, `IMPORT_IMAGES`, `IMPORT_PDF`, `TOOL_RESULT`, `TEXT` |
| `createdAt`, `updatedAt` | INTEGER | Epoch ms. `updatedAt` changes on any change to the document or its pages. |
| `pageCount` | INTEGER | Kept in step with `pages`. |
| `coverPageId` | TEXT? | First page, for the thumbnail. |
| `pageSize` | TEXT | `A4`, `LETTER`, `AUTO`; copied from Settings at creation, changeable per document. |
| `locked` | INTEGER | 1 = behind the app lock. |
| `deletedAt` | INTEGER? | Not null = in the recycle bin. |
| `pdfBuiltAt` | INTEGER? | Rebuild needed when `< updatedAt`. |
| `mirrorUri` | TEXT? | The copy in `Documents/SMscanner`, if that setting is on. |
| `sourceName` | TEXT? | Original file name for imported files. |

Indexes: `deletedAt`, `updatedAt`, `name`.

### 6.2 `pages`

| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | UUID v4 |
| `documentId` | TEXT FK | `ON DELETE CASCADE`, indexed |
| `position` | INTEGER | 0-based order (plain index, not unique, so reordering works in one transaction) |
| `sourcePath` | TEXT | Relative, e.g. `docs/{docId}/src/{pageId}.jpg`. Never changed after creation. |
| `originalPath` | TEXT? | The full camera photo before cropping, so the crop can be redone. |
| `renderedPath`, `thumbPath` | TEXT | Relative paths |
| `widthPx`, `heightPx` | INTEGER | Of the rendered image |
| `cropQuad` | TEXT? | JSON `[x0,y0,…,x3,y3]`, 0..1 on the original photo, clockwise from top-left |
| `rotation` | INTEGER | 0, 90, 180, 270, applied after the crop |
| `filter` | TEXT | `NO_SHADOW`, `ORIGINAL`, `LIGHTEN`, `MAGIC_COLOR`, `GRAYSCALE`, `BW`, `ECO` |
| `brightness`, `contrast` | INTEGER | −100..100, default 0 |
| `marks` | TEXT | JSON list of mark layers (signature, text, drawing, watermark), default `[]` |
| `ocrText` | TEXT? | Read text in reading order |
| `ocrLangs` | TEXT? | Languages used, e.g. `ar,en` |
| `ocrStatus` | TEXT | `NONE`, `PENDING`, `DONE`, `FAILED` |
| `ocrWordsPath` | TEXT? | Relative path of the word-box file (7.1) |
| `createdAt` | INTEGER | |

### 6.3 Other tables

- **`tags`:** `id` INTEGER PK, `name` TEXT UNIQUE `COLLATE NOCASE`, `createdAt`. Starter tags on first launch: Receipts, Bills, ID Card, Notes, Agreements, Whiteboard.
- **`document_tags`:** (`documentId`, `tagId`), both foreign keys with cascade; composite primary key.
- **`document_search`:** FTS4 table (tokenizer `unicode61`), columns `name` and `body`, with `rowid = documents.searchRowId`. Text is normalised first (Arabic letter forms, diacritics, Urdu/Arabic variants; port `SearchNormalizer`). Written with insert-or-replace by `rowid`, so a document has exactly one row. The row is deleted when the document is purged.
- **`qr_history`:** `id`, `rawValue`, `format`, `valueType` (`URL`, `WIFI`, `TEXT`, `PHONE`, `EMAIL`, `SMS`, `CONTACT`, `GEO`, `OTHER`), `source` (`CAMERA`, `IMAGE`), `scannedAt`.
- **`signatures`:** `id` UUID, `path` (transparent PNG in `signatures/`), `createdAt`. At most 5.
- **`workflows`:** `id` UUID, `name`, `stepsJson`, `builtIn` (0/1), `sortOrder`, `createdAt`.

### 6.4 Key queries

- **Home:** documents with `deletedAt IS NULL`, optional tag or "Ungrouped" filter, sorted by the chosen order (last changed, date created, name).
- **Tag counts:** per tag, plus "All docs" and "Ungrouped", not counting deleted documents.
- **Search:** FTS `MATCH` on the normalised query, then join live documents. **Locked documents are never returned**, unlocked or not (S8). Each new keystroke cancels the previous search (old-app bug).
- **Recycle bin:** `deletedAt IS NOT NULL`, newest first.

---

## 7. Files on the phone

### 7.1 Layout (all inside the app's private storage)

```
filesDir/
├── docs/{docId}/
│   ├── orig/{pageId}.jpg      full camera photo (for re-cropping)
│   ├── src/{pageId}.jpg       source image, never changed
│   ├── pages/{pageId}.jpg     rendered image (JPEG 90)
│   ├── thumbs/{pageId}.jpg    360 px on the long side (JPEG 80)
│   ├── ocr/{pageId}.json      words with boxes and confidence
│   └── export/{docId}.pdf     the current PDF
├── signatures/{id}.png
├── scan-session/              unfinished scans (NOT in cache, which Android may clear)
└── ocr-models/                reader models copied from the APK on first use
cacheDir/tmp/                  scratch files; cleared at start-up
cacheDir/share/                copies made for sharing; cleared at start-up
```

Paths in the database are always **relative**, so restoring works on any phone.

### 7.2 Safe paths

- Every ID used in a path must match `^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`. Anything else is rejected before any file is touched.
- All paths are built through `SafePaths.child(base, vararg parts)`, which resolves the canonical path and throws if the result is not inside `base`.
- See S1 in section 10.

### 7.3 Copy in the Documents folder (optional)

Setting "Also save the PDF to the phone" (default **off**): a copy of each PDF goes to `Documents/SMscanner/` through MediaStore (Android 10+) or the public Documents folder with `WRITE_EXTERNAL_STORAGE` (Android 8–9). It is updated after each rebuild, renamed with the document, removed when the document goes to the recycle bin, and **never made for a locked document**. Safe file names: replace `/ \ : * ? " < > |` and control characters with `_`, trim, at most 100 characters.

### 7.4 Low storage

Before saving a scan, a backup or a tool result, check free space. Under 200 MB: show a warning. Under 50 MB: refuse with a clear message.

---

## 8. Settings

Stored in DataStore. Keys match the Settings boards (section 3.1).

| Screen | Key | Values (default in bold) | Notes |
| --- | --- | --- | --- |
| Camera & scanning | `autoShutter` | **on** / off | Same setting as the camera panel switch |
| | `shutterSound` | **on** / off | "Mute mode" in the camera's settings panel is the same setting, inverted |
| | `autoCrop` | **on** / off | "Auto crop images": crop each photo to the page edges found; off keeps the whole photo. Same switch in the camera's settings panel |
| | `volumeKeysShoot` | on / **off** | |
| | `scanner` | **SMscanner camera** / Google's scanner | Google's only in the GitHub version with Play services |
| | `cropScreen` | **only when unsure** / after every photo / never | Dialog with three radios |
| | `startFilter` | **Magic Color** / any of the 7 | |
| | `offerScreenshots` | on / **off** | Turns on only after photo permission is granted (Block 13) |
| Text recognition | `readText` | **on** / off | Whole-feature switch |
| | `ocrLanguages` | English, Arabic, Urdu, Kannada (tick boxes) | Default: English, plus the phone's language if it is Arabic, Urdu or Kannada |
| | `markUnsure` | **on** / off | Dotted amber underline |
| | `joinLines` | **on** / off | When copying |
| Names & PDF | `namePattern` | **`New Doc dd-MM-yyyy HH.mm`** | |
| | `mirrorPdf` | on / **off** | 7.3 |
| | `pageSize` | **A4** / Letter / Auto | |
| | `fileSize` | Small / **Balanced (about 300 KB a page)** / Best | |
| | `searchablePdf` | **on** / off | Invisible text layer |
| | `shareAs` | **Ask every time** / PDF / Pictures | |
| Backup & restore | `autoBackup` | on / **off**, day of week, folder | |
| | `protectBackups` | on / **off** | Password typed each time; never stored |
| | `driveCopy` | on / **off**, account, Wi-Fi only (**on**), keep last **3** | GitHub version |
| App lock | `lockOn` | on / **off** | Whole-feature switch |
| | `fingerprint` | **on** / off | Shown only when the phone has a fingerprint |
| | `relockAfter` | Immediately / **1 minute** / 5 minutes | |
| | `hideInRecents` | **on** / off | `FLAG_SECURE` |
| | (internal) | PIN hash, salt, iterations, recovery-code hash, failed attempts, lock-out time | Never shown, never backed up |
| Online & updates | `updateCheck` | Set by the tick on welcome page 3 (**ticked**) | GitHub version |
| | `testVersions` | on / **off** | Include pre-releases |
| | `translateWifiOnly` | **on** / off | GitHub version |
| App | `theme` | **Dark** / Light / Same as phone | |
| Internal | `firstRunDone`, `sortOrder`, `homeView` (list/grid), `dismissedScreenshotIds` (last 50), `lastBackupAt`, `pendingCrashReport` | | |

---

## 9. Permissions

| Permission | Why | When it is asked | Version |
| --- | --- | --- | --- |
| `CAMERA` | Our own camera | First time the camera opens | Both |
| `POST_NOTIFICATIONS` (Android 13+) | New-version notice, backup problems, long jobs | Welcome page 3 tick; turning on automatic backup | Both |
| `READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+), `READ_EXTERNAL_STORAGE` (`maxSdkVersion 32`) | Screenshot card only | When "Offer new screenshots" is turned on (Block 13) | Both |
| `USE_BIOMETRIC` | Fingerprint unlock | Never (no prompt needed) | Both |
| `INTERNET` | Only the uses in 1.4 | Never (no prompt needed) | Both |
| `ACCESS_NETWORK_STATE` | "Only on Wi-Fi" for Drive and language downloads (added by WorkManager) | Never | Both |
| `WRITE_EXTERNAL_STORAGE` (`maxSdkVersion 28`) | Documents-folder copy on Android 8–9 | First copy on those versions | Both |
| `REQUEST_INSTALL_PACKAGES` | Installing a downloaded update | Android asks once to allow installs from SMscanner | GitHub only |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC` | Long jobs (big merges, reading many pages) keep running when the app is closed | Never (no prompt needed); added in the block that first needs it, after asking the owner | Both |

**Not used:** contacts, location, phone, microphone, "all files access", accounts. After each block, check the merged manifest and remove anything a library added (`tools:node="remove"`).

---

## 10. Security rules

### 10.1 What we don't trust

Backup files; every file opened or imported (PDF, pictures, Word, Excel, PowerPoint, web pages); QR code contents; web pages; screenshots; downloaded updates; answers from GitHub's API; anything another app sends us.

### 10.2 Rules (each has a test)

| # | Rule | Test |
| --- | --- | --- |
| S1 | **IDs and paths.** Any ID from outside (backup, intent, file name) must be a UUID v4 (7.2). All paths go through `SafePaths.child`. Never build a path from a name inside an archive. | Restoring backups whose IDs are `..`, `../x`, `a/b`, empty or 300 characters is refused, and nothing outside the documents folder changes. A document named `..` in an old backup cannot make the recycle-bin clean-up delete anything else. |
| S2 | **Archives (zip, .docx, .xlsx, .pptx, .smbackup).** Read only known entry names. Limits: at most 100,000 entries; at most 50 MB for any JSON or XML entry; at most 200 MB for any image; total no more than the free space minus 200 MB. | A "zip bomb" file is refused with a clear message, without crashing. |
| S3 | **XML.** Refuse any XML that contains `<!DOCTYPE` before parsing. No external entities. Size limits as S2. | A .docx with an entity bomb is refused in under a second. |
| S4 | **Web views.** JavaScript off, except in Web page to PDF. File and content access off. No JavaScript interfaces. Only `http` and `https` addresses. All text put into HTML is escaped. | A .docx whose text contains `<script>` shows the text, it does not run it. |
| S5 | **Other apps.** Only `MainActivity` is exported. "Open with" filters (Block 16) check type and size. `FileProvider` is not exported and only exposes `cache/share/` and `docs/*/export/`. Share links grant read-only access to one file. Every `PendingIntent` is immutable. | Merged manifest review; an attempt to open a non-shared file through our provider fails. |
| S6 | **Updates** (GitHub version). Only from `https://api.github.com/repos/SyedMsidsm/SMscanner/releases` and that release's asset links. Before installing, the APK must (a) match its SHA-256 in the release's `SHA256SUMS`, (b) have our package name, (c) be signed with the same certificate as the installed app, and (d) have a higher version code. If any check fails, delete the file and say: "This update couldn't be checked, so it wasn't installed." | A debug-signed APK, a wrong checksum and an older version are each refused. |
| S7 | **Signing key and GitHub account.** The keystore is never in git. CI signs only in a protected `release` environment that needs the owner's approval. The owner's GitHub account uses two-step login (passkey or authenticator app). The owner keeps two offline copies of the keystore and its passwords in a password manager. The builder never sees the passwords. | Release workflow cannot run without the owner's approval. |
| S8 | **App lock.** PIN of 4–8 digits; easy PINs (one digit repeated, like 1111, or a straight run up or down, like 1234 or 9876) get the warning "That PIN is easy to guess. Use it anyway?" with USE IT \| CHANGE before they are accepted. Hashed with PBKDF2-HMAC-SHA256, 16-byte random salt, iterations tuned so one check takes about 300 ms on the owner's phone (at least 120,000), off the main thread, constant-time compare. Wrong attempts are saved (restarting the app doesn't reset them): after 5 wrong, wait 30 s, doubling each time up to 1 hour. Recovery code: 12 random characters, hashed the same way, shown once. Fingerprint through `BiometricPrompt` with `BIOMETRIC_STRONG`. "Hide in recent apps" sets `FLAG_SECURE`. Locked documents never appear in search, the screenshot card or the Documents folder copy, and sharing them needs unlocking. The About screen says honestly: **the lock hides documents inside SMscanner; it does not encrypt the files.** | Unit tests for hashing, lock-out timing and recovery; UI test that a locked document is missing from search. |
| S9 | **Backups.** Password option: AES-256-GCM, key from PBKDF2-HMAC-SHA256 (at least 310,000 iterations) with a random salt and nonce; the manifest is covered by the authentication tag, so tampering is detected. Restore only adds. Old-format import passes S1 and S2. | Round trip with and without a password; a changed byte makes restore refuse the file. |
| S10 | **Google Drive** (GitHub version). Only the `drive.file` scope (SMscanner sees only files it made). Google Play services keeps the sign-in; we never store tokens. No client secret in the app. HTTPS only. "Stop copying" signs out and revokes access. | Manual check of the consent screen wording in Block 26. |
| S11 | **No secrets in the app.** No API keys or passwords in code, resources or CI logs. | `git grep` check in CI for key-like strings. |
| S12 | **Logs.** Never log document text, file names, PINs or account names. A crash report holds only the stack trace, phone model, Android version and app version, and the user sees the full text before sending it. | Test crash in a debug build; read the report. |
| S13 | **Supply chain.** Gradle dependency verification (`gradle/verification-metadata.xml` with SHA-256 checksums). GitHub Actions pinned to commit SHAs. Dependabot security updates on. | CI fails if a dependency's checksum changes unexpectedly. |
| S14 | **Opening others' files.** Parse off the main thread with time and memory limits. A broken or hostile file shows "This file couldn't be opened." and never crashes the app. Keep PDF libraries up to date. | A folder of damaged and oversized test files opens without a crash. |
| S15 | **Security review.** Do a focused security review of the new code (10.3) before closing Blocks 10, 12, 16, 26 and 28. Fix findings before closing. | The review notes are in `docs/security/` and linked in PROGRESS.md. |

### 10.3 How to do a security review

Any builder can follow this; no special tool is needed (an AI agent may use its own security-review tool if it has one, as long as it covers these steps).

1. **List the trust boundaries the block added or changed:** where outside data enters (files, intents, network answers, QR content, user text) and what it can reach (files, database, other documents, the network, the installer).
2. **For each boundary, check every rule in 10.2** that applies (S1–S14), in the code, not from memory.
3. **Try hostile inputs** in unit or instrumented tests: crafted IDs and paths, oversized and broken files, `<!DOCTYPE` in XML, script in HTML, wrong signatures and checksums, as relevant. Each confirmed problem gets a regression test.
4. **Write the notes** in `docs/security/block-NN.md`: what was checked, each finding with its file and line, the concrete harm (who could do what), severity (high / medium / low), the fix, and the test that proves it.
5. **Fix and re-check** before closing the block. Anything that can't be checked from the code (for example a Google console setting) is listed as "needs checking" with the steps for the owner.

---

## 11. Builds, signing, versions and releases

### 11.1 Identity

- App name: **SMscanner**.
- Application ID: **`io.github.syedmsidsm.smscanner`** (the owner confirms in Block 0, step 1; it never changes after the first release).
- Debug builds add `.debug` to the ID and "(debug)" to the name, so they install beside the real app.

### 11.2 Build variants

`github` and `fdroid` flavors × `debug` and `release`. Release builds use R8 shrinking and resource shrinking, with keep rules for PdfBox-Android, the OCR engine, kotlinx.serialization and the Google libraries. Build only for `arm64-v8a` and `armeabi-v7a` (no x86; old-app lesson: a 338 MB APK).

### 11.3 Version numbers

- `versionName`: `0.BB.P` while building, where `BB` is the block number and `P` the fix number after closing (e.g. `0.06.0`, `0.06.1`). Test versions add `-beta.N` (e.g. `0.06.0-beta.2`). `1.0.0` after Block 28.
- `versionCode`: a single counter in `version.properties`, increased by one for **every** build that is published. Never reused.

### 11.4 Signing

- The release keystore is made once, in Block 0, by the owner on their own computer; the owner types the passwords.
- Gradle reads the signing details from environment variables (CI) or a local `keystore.properties` (gitignored). If neither exists, release builds **fail** with a clear message; they never fall back to the debug key.
- `.gitignore` covers `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`.

### 11.5 Continuous integration (GitHub Actions)

- **`build.yml`** on every push and pull request: JDK 17 or 21, Gradle cache, then `./gradlew testGithubDebugUnitTest testFdroidDebugUnitTest lintGithubRelease lintFdroidRelease assembleGithubRelease assembleFdroidRelease`, with release builds signed by a throwaway key made inside the job (never published), so shrinking problems show up early. Also runs the F-Droid dependency check (5.4) and the secret scan (S11). Uploads the GitHub-version APK as a workflow artifact.
- **`release.yml`** on tags `v*`: runs in the protected `release` environment (the owner approves each run, S7), signs with the real key, builds the GitHub version, writes `SHA256SUMS`, and creates the GitHub Release with `SMscanner-<version>.apk`, `SHA256SUMS` and the notes from `CHANGELOG.md`. Tags containing `-beta` are marked pre-release.
- All actions pinned to commit SHAs (S13).

### 11.6 Budgets (measured on the owner's phone)

| Measure | Target |
| --- | --- |
| APK size (GitHub version, both ARM ABIs, with the four reading languages) | ≤ 80 MB; aim for ≤ 60 MB |
| App start to Home (cold) | ≤ 1.5 s |
| Shutter to page saved (without reading text) | ≤ 3 s |
| Reading text, one A4 page | ≤ 6 s (Block 1 measures the real number) |
| Memory | No out-of-memory crash on a 100-page document |

A missed target is reported to the owner, who decides whether it is acceptable.

### 11.7 Installing (goes into README, in plain English)

1. On the phone, open the **Releases** page of the repository and tap the newest `SMscanner-x.y.z.apk`.
2. The first time only: allow your browser to install unknown apps.
3. Tap **Install** (or **Update**). Updating keeps all your scans, because every version is signed with the same key.

### 11.8 F-Droid

Store texts and screenshots live in `fastlane/metadata/android/en-US/` (F-Droid reads this layout). Aim for **reproducible builds**, so F-Droid can publish our own signed APK and people can switch between the GitHub and F-Droid versions without reinstalling. Details in Block 14.

### 11.9 Repository layout

```
SMscanner/
├── .github/workflows/      build.yml, release.yml
├── .github/dependabot.yml
├── app/                    the app (flavors github, fdroid)
├── app/schemas/            Room schema history
├── docs/
│   ├── SPEC.md             this file
│   ├── PROGRESS.md         where we are, block by block
│   ├── VERSIONS.md         tool and library versions with the date checked
│   ├── design/             every approved design: pictures, exact HTML, sources, notes (3.6)
│   ├── benchmarks/         reading and edge-finding results
│   ├── security/           security review notes per block
│   └── reference/old-app/  reusable pieces of the old app (section 14)
├── fastlane/metadata/      F-Droid store texts
├── gradle/                 libs.versions.toml, verification-metadata.xml
├── test-pages/             test pages with no personal information (public)
├── CHANGELOG.md, CLAUDE.md, LICENSE, NOTICE, PRIVACY.md, README.md, SECURITY.md
└── version.properties
```

---

## 12. Testing

### 12.1 What the builder checks in every block

- Unit tests for all pure logic (filters, geometry, parsers, backup format, hashing, search normalisation).
- Room DAO tests and a migration test for every schema version.
- Compose UI tests for the main path of each screen, where practical.
- Release builds of both versions, with R8 on.
- Merged manifest permissions (section 9) and the F-Droid dependency check.
- A regression test for every bug the owner reports, where one can be written.

### 12.2 Benchmarks

Reading text (Block 1) and finding page edges (Block 3) are chosen by measurement, with the numbers kept in `docs/benchmarks/`. Re-run them whenever the engine or its settings change.

### 12.3 The owner's tests

- **First on the owner's phone.** Its model and Android version are recorded in `docs/PROGRESS.md` in Block 0.
- **Later on a cheap Android phone** (3 GB of memory or less): in Block 28, and earlier whenever one is available.
- Each block's **Owner test** list is in plain words and can be done on the phone alone.

### 12.4 Test pages and privacy

The repository is public. Test pages in `test-pages/` must contain **no personal information**: use printed sheets of known text (Block 1), or the owner's pages with personal details covered. Real private pages stay on the owner's computer in `test-pages-private/` (gitignored) and are never committed.

### 12.5 Testers

A small group of friends and family who scan Arabic, Urdu and Kannada papers install test versions (Settings › Online & updates › Include test versions) and send their findings through the owner.

---

## 13. The blocks (the build plan)

### 13.0 How to read a block

Each block has:

- **Delivers:** what the owner gets, in one or two sentences.
- **Needs before starting:** earlier blocks and owner items that must be done.
- **Designs:** the boards to follow (sections 3.1 and 3.2).
- **Owner items:** things only the owner can do, with click-by-click steps.
- **Steps:** done in order. Every step ends with a **Check**. Step 0 is always "Start the block" (0.3); the last step is always "Finish" (0.4).
- **Owner test:** what the owner checks on their phone, in plain words.
- **Done when:** the conditions for closing (0.5).

| Block | Name | Version |
| --- | --- | --- |
| 0 | Foundation: repository, rules, signing, opening screen | 0.00 |
| 1 | Reading benchmark: choose the text reader for each language | 0.01 |
| 2 | Camera | 0.02 |
| 3 | Finding page edges and auto shutter | 0.03 |
| 4 | Crop screen | 0.04 |
| 5 | Review and filters | 0.05 |
| 6 | Saving and the Document screen | 0.06 |
| 7 | Home, tags, search by name, recycle bin | 0.07 |
| 8 | Reading text and the Text view | 0.08 |
| 9 | Settings and theme | 0.09 |
| 10 | Backup and restore | 0.10 |
| 11 | App lock | 0.11 |
| 12 | New-version notice and in-app update | 0.12 |
| 13 | Screenshot card | 0.13 |
| 14 | F-Droid version | 0.14 |
| 15 | Page editor (Edit PDF) | 0.15 |
| 16 | Opening and importing files | 0.16 |
| 17 | Tools tab and Merge | 0.17 |
| 18 | Organize tools | 0.18 |
| 19 | Scan tools | 0.19 |
| 20 | Translate | 0.20 |
| 21 | Convert to PDF | 0.21 |
| 22 | Convert from PDF | 0.22 |
| 23 | Edit tools | 0.23 |
| 24 | Optimize tools | 0.24 |
| 25 | Security tools | 0.25 |
| 26 | Copy to Google Drive | 0.26 |
| 27 | Workflows | 0.27 |
| 28 | Version 1.0 | 1.0.0 |

---

### Block 0 — Foundation: repository, rules, signing, opening screen

**Delivers:** an installable SMscanner with its icon, the opening animation, the three welcome pages and an empty Home screen; the repository with its licence, rules and automatic builds; the signing key, kept safe by the owner.

**Needs before starting:** nothing.

**Designs:** Logo (D2), Opening screen (animation, storyboard, welcome pages), Home board 5 (first launch, empty), 07 board 11 (crash report).

**Owner items:**

- **O0.1 Two-step login on GitHub.** On github.com: your picture (top right) › Settings › Password and authentication › Enable two-factor authentication. Choose a passkey or an authenticator app, and save the recovery codes somewhere safe (not on the same phone).
- **O0.2 Phone details.** Tell the builder your phone's make and model and its Android version (Settings › About phone).
- **O0.3 The signing key.** On your computer, in a terminal opened in a private folder, run the command the builder gives you (Java's `keytool`, making `smscanner-release.jks`). Type the passwords yourself when asked and store them in a password manager. Then copy the `.jks` file to two safe places (for example a USB stick and a private cloud folder). If this key is lost, no future update can install over the app.
- **O0.4 GitHub secrets and the release environment.** On the repository page: Settings › Secrets and variables › Actions › New repository secret. Add `KEYSTORE_BASE64` (the builder gives you a command that turns the `.jks` into text on your computer), `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Then Settings › Environments › New environment › `release` › Required reviewers › add yourself, and move the four secrets into that environment.
- **O0.5 Allow installs.** The first time you open an APK from GitHub, Android asks to allow your browser to install apps. Allow it.

**Steps:**

0. **Start the block** (0.3).
1. **Confirm the identity.** Ask the owner to confirm: app name "SMscanner", application ID `io.github.syedmsidsm.smscanner`, licence AGPL-3.0.
   **Check:** the owner's "yes" is written in PROGRESS.md.
2. **Repository basics.** Add `LICENSE` (the full AGPL-3.0 text from gnu.org), `README.md` (what it is, install steps 11.7, the two versions, privacy in short), `SECURITY.md` (how to report a problem privately: GitHub's private vulnerability reporting), `PRIVACY.md` (the plain-English privacy policy: what 1.4 says, no tracking, what each internet use sends), `CHANGELOG.md`, `NOTICE`, `.gitignore`, `.editorconfig`. Turn on private vulnerability reporting in the repository settings (owner, one switch).
   **Check:** every file exists; `git grep` finds no secrets; README renders on GitHub.
3. **Check the versions.** Look up the newest stable Gradle, Android Gradle Plugin, Kotlin, KSP, Compose BOM, AndroidX libraries and SDK level. Write `gradle/libs.versions.toml` and `docs/VERSIONS.md` with today's date.
   **Check:** each version is the newest stable one, with the source noted.
4. **The Gradle project.** Create the app module with: the application ID; the `store` flavors `github` and `fdroid` (5.4); ABI filters `arm64-v8a`, `armeabi-v7a`; R8 and resource shrinking for release; the debug suffix; signing from environment variables or `keystore.properties`, failing clearly when missing; `version.properties` with `versionCode = 1`, `versionName = 0.00.0`.
   **Check:** `assembleGithubDebug` and `assembleFdroidDebug` succeed; `assembleGithubRelease` without a key fails with the clear message.
5. **Dependency safety.** Turn on Gradle dependency verification and generate `gradle/verification-metadata.xml`. Add `.github/dependabot.yml` (security updates for Gradle and GitHub Actions).
   **Check:** a build with a tampered checksum fails.
6. **CI.** Add `build.yml` and `release.yml` exactly as 11.5, with actions pinned to commit SHAs, the F-Droid dependency check and the secret scan.
   **Check:** a pull request runs `build.yml` green; `release.yml` waits for the owner's approval in the `release` environment.
7. **App skeleton.** `SMscannerApp`, `AppContainer`, `MainActivity` (a `FragmentActivity`), navigation host, an empty Room database v1 with all tables from section 6 (so early blocks need no migrations), DataStore settings with the defaults from section 8, and the crash handler (step 11).
   **Check:** the app starts on the emulator or phone; the database file is created with every table; unit tests for the settings defaults pass.
8. **The Holo kit.** Build `ui/holo/`: dark and light colour tokens (3.3), type scale with bundled Roboto, and every component in 3.3. Add a hidden **Look book** screen (debug builds only) that shows every component in both themes.
   **Check:** screenshots of the Look book next to the boards match in colour, size and spacing (the builder compares them; the owner sees the Look book in the test).
9. **Fonts and icon.** Bundle the fonts from 3.5 (licences in `NOTICE`). Build the adaptive launcher icon and the monochrome icon from the D2 logo (3.4), with "SM" as paths.
   **Check:** the icon shows correctly in Android's launcher preview at all sizes, including the round mask.
10. **Opening screen and welcome pages.** Use Android's splash screen API with the static icon, then the opening animation (3.4) on the first launch. On later launches, show the animation only for as long as the app actually needs to load (no artificial wait). After the first animation, show the three welcome pages from the Opening screen board. Page 3 has the ticked "Tell me when a new version is out" (GitHub version only); "Start" saves it to `updateCheck` and, if ticked on Android 13+, asks for notification permission. Then show Home's empty state (Home board 5) **without** the camera button, the Tools tab or buttons whose blocks aren't built yet.
    **Check:** first launch shows animation → 3 pages → empty Home; second launch goes straight to Home; the F-Droid version has no update tick.
11. **Crash report (opt-in).** On a crash, save a short report (stack trace, phone model, Android version, app version, no document data) in private storage. On the next launch, show a Holo dialog: "SMscanner closed unexpectedly. Send a report to help fix it?" with NO and SEND. SEND opens the share sheet with the report as plain text (the user picks email or another app). Nothing is sent by the app itself.
    **Check:** a test crash in a debug build produces the dialog; the shared text contains no file names or document text (S12).
12. **Design copies.** The approved designs were exported into `docs/design/` before Block 0 (3.6). Check that every design in 3.1 has its folder, pictures, HTML and notes; re-export any design the owner has changed since (`docs/design/README.md`).
    **Check:** every board in 3.1 has its picture and HTML.
13. **PROGRESS.md.** Fill in the owner's phone details, the block list and today's state.
14. **Finish** (0.4). The first test version is `0.00.0-beta.1`.

**Owner test:**

1. On your phone, open the release link and install SMscanner (allow installs if asked).
2. Look at the icon on your home screen. Is it the approved SM logo, sharp and correctly shaped?
3. Open the app. Do you see the logo animation: white corners closing in, the green line sweeping down, then the name?
4. Swipe through the three welcome pages. On page 3, leave "Tell me when a new version is out" ticked and tap Start. Does Android ask to allow notifications? (Allow.)
5. You should see the empty Home screen ("No documents yet") in the dark Holo look.
6. Close the app completely and open it again. It should go straight to Home, without the welcome pages.
7. When the builder sends `beta.2`, install it over the first one. Your choices from step 4 must still be there (no welcome pages again).
8. Check that you received the signing key steps (O0.3, O0.4) and that the key is stored in two places.

**Done when:** the owner's test passes; the signing key is stored twice; CI and the release workflow work; PROGRESS.md is filled in.

---

### Block 1 — Reading benchmark: choose the text reader for each language

**Delivers:** measured results showing which reader (OCR engine) reads English, Arabic, Urdu and Kannada best on the owner's phone, how fast and how big, and the owner's choice for each language.

**Needs before starting:** Block 0 closed.

**Designs:** none for users; the benchmark screen exists only in debug builds and uses the Holo kit.

**Owner items:**

- **O1.1 Print and photograph the test sheets.** The builder sends printable PDFs (step 1). Print them, then photograph each sheet with your phone's normal camera: once flat in good light, once at a slight angle, once in dimmer light.
- **O1.2 Real pages.** Photograph about 10 real pages per language (receipts, letters, notices, book pages). Cover or avoid anything personal. Pages you don't want in the public repository stay private (12.4).
- **O1.3 Check the typed text.** For each real page, the builder types out the exact text from your photo. Check it and correct it (for Urdu and Kannada, ask someone who reads them if you need to).

**Steps:**

0. **Start the block** (0.3).
1. **Make the test sheets.** For each language, make 4 printable A4 sheets with known text, using the Noto fonts: (a) a plain paragraph at 12 pt; (b) small print at 9 pt; (c) two columns; (d) a receipt-style page with numbers, plus a mixed sheet with that language and English together. Save the exact text of each sheet as its "ground truth".
   **Check:** each PDF opens, and its ground-truth text matches what is printed (copy-paste check).
2. **Collect the candidates.** Add each candidate behind one `OcrEngine` interface (input: a rendered page image and languages; output: words with boxes, confidence and reading order):
   - **Tesseract 5** through Tesseract4Android, with the `tessdata_best` and the `tessdata_fast` models for `eng`, `ara`, `urd`, `kan`;
   - **PaddleOCR** models run on ONNX Runtime, for each language where PaddleOCR publishes a model (check its current language list for Arabic, Urdu and Kannada; skip a language with no model);
   - **ML Kit Text Recognition (Latin)** for English only, GitHub version only.
   **Check:** each candidate reads one sample page and returns words with boxes.
3. **Measuring tool.** Write the scoring as pure code with unit tests: character error rate (CER) and word error rate (WER), with Unicode normalisation (NFC) and the same Arabic/Urdu letter-form folding the search uses. Add a debug-only **Benchmark** screen: choose a folder of photos with their ground-truth files, run every candidate, show and export a CSV with CER, WER, seconds per page and peak memory for each page and each engine.
   **Check:** unit tests prove CER/WER on hand-made examples (e.g. one wrong letter in 100 → CER 1%).
4. **Same preparation as the real app.** Each photo goes through the same steps a scan will (edge crop by hand for now, perspective correction, "Original" filter), so the numbers match real use.
   **Check:** the prepared images look like straight, cropped pages.
5. **Run it on the owner's phone.** Send a test version with the Benchmark screen (debug build, installs beside the real app). The owner taps Run and sends back the exported CSV (or the builder reads it over USB if the owner connects the phone).
   **Check:** the CSV has results for every engine × language × page.
6. **Write up the results** in `docs/benchmarks/ocr-YYYY-MM-DD.md`: for each language a table of engines with CER on printed sheets, CER on real pages, seconds per page and size added to the app. Add a plain-English recommendation per language and an approach for mixed pages (e.g. Arabic + English together).
   **Check:** every number in the write-up traces to the CSV.
7. **Be honest about Urdu.** Nastaliq-style Urdu is hard for current readers. If no engine reads printed Urdu with CER at or below about 10%, tell the owner plainly and give options (ship Urdu marked "beta" in Settings, try other models, or wait).
   **Check:** the owner has the facts before deciding.
8. **The owner chooses.** Record the choice for each language in section 2 (new decision) and in PROGRESS.md.
9. **Keep only the winners.** Remove the losing engines' code, models and libraries. Keep the Benchmark screen in debug builds for future re-runs. Write tests that the chosen engine reads one sheet per language below the measured CER.
   **Check:** the release APK size is within budget (11.6); tests pass.
10. **Finish** (0.4).

**Owner test:**

1. Print the sheets and take the photos (O1.1, O1.2).
2. Install the benchmark build, open Benchmark, tap Run, wait, and send the results.
3. Read the plain-English results. Do they match what you would expect from your own pages?
4. Choose an engine for each language (or ask more questions).

**Done when:** the owner's choice is recorded; only the chosen engines remain; their tests pass.

---

### Block 2 — Camera

**Delivers:** SMscanner's own camera, matching OKEN's screen: the 5 modes, flash, page counter with the last photo, import from the gallery, portrait only, capture guidance. Photos are kept safely in a scan session. (Edges and auto shutter come in Block 3; crop, review and saving in Blocks 4–6.)

**Needs before starting:** Block 1 closed.

**Designs:** 02 Camera (all 12 boards); 07 boards 12, 13 and 16 (camera access off, unfinished scan, leaving the camera with pages). References: `docs/reference/old-app/docs/CAMERA-ADDON.md` and `docs/reference/old-app/docs/FIXES-2.md` (capture guidance and portrait lock).

**Steps:**

0. **Start the block** (0.3).
1. **List the boards.** Write every element and state from the 12 Camera boards into PROGRESS.md (top controls, mode strip, shutter, page counter, gallery, panels and menus).
   **Check:** the list is complete; open questions are asked.
2. **Camera preview and capture.** CameraX `Preview` + `ImageCapture` (maximum quality) + `ImageAnalysis` (for Block 3), bound to the lifecycle. Tap to focus. Flash off / on / auto as on the boards. Portrait only: the screen never rotates, but each photo is saved upright using the sensor orientation.
   **Check:** on the owner's phone model (or the closest emulator), preview runs smoothly and a photo is saved upright in all four phone orientations.
3. **Permission.** First open asks for the camera. If refused, show a Holo screen explaining why and a button to Android's app settings. Never ask again automatically.
   **Check:** both paths tested.
4. **Scan session.** Each photo goes to `filesDir/scan-session/{sessionId}/` with a small JSON list (temp file + rename). If the app is killed, the next start offers "Continue your unfinished scan?" (old-app lesson: not in cache).
   **Check:** kill the app after 3 photos; the session comes back with all 3.
5. **Layout and modes.** Build the screen to match the boards: the 5 modes (Docs, ID Card, Book, QR Code, To Text) in OKEN's order, page counter with the last photo's thumbnail, gallery button (Android's photo picker, no storage permission), shutter. Modes that need a later block (ID Card, Book, QR Code, To Text) are hidden until that block is built (golden rule 5); Docs works now.
   **Check:** every built element matches its board; hidden modes don't appear.
6. **Shutter sound and volume keys.** Follow the settings (sound on by default; volume keys off by default).
   **Check:** both settings change the behaviour.
7. **Capture guidance.** Port the guidance state machine from `docs/reference/old-app/guidance/reference_guidance.py` as pure Kotlin with its tests: messages like "Hold steady" or "Move closer", shown as on the boards. In this block it uses only blur and brightness; edge-based messages are added in Block 3.
   **Check:** ported unit tests pass with the same results as the reference.
8. **Menus, panels and the rest of the boards** (02 Camera boards and notes, section 17.4):
   - Top bar in OKEN's order: Flash · Photo size · Filter · Grid · Settings. One menu at a time; the open menu's icon turns green; tapping its icon again, tapping outside or Back closes it. The live outline and auto shutter pause while a menu is open.
   - Flash: Flash Auto · Flash On · Flash Off · Torch. Torch keeps the light on while aiming and switches off when you leave the camera.
   - Photo size: the phone's real 4:3 sizes of at least 1600 × 1200, largest first, written like "12M (4080x3060)".
   - Filter panel: the 7 filters with No shadow marked Beta. The chosen filter is used for the next photos and becomes the default (the same setting as Settings › Starting filter).
   - Grid: 3 × 3 lines over the preview, remembered.
   - Settings panel: Auto shutter, Auto crop images, Crop screen after a photo (the three choices), Mute mode, and the line "Also in Settings → Scanning". They are the same settings as in Settings (section 8).
   - Bottom: ✕ (a back arrow after the first photo) · shutter · Import (photos, through Android's photo picker) · Import Files (picture files now; PDFs once Block 16 is built).
   - After the first photo: the mode slider shows only the current mode, and the right side shows the last page's thumbnail with the page count; tapping it opens Review. An amber dot on the thumbnail means a page needs a look (blurry, or a crop worth checking).
   - Portrait only: when the phone is turned sideways, the icons, labels and hint turn to stay upright.
   - Hints: "Too dark" (suggests the flash) and "Glare" come in this block; the ones that need page edges ("Searching for a page…" after 4 frames with no page, "Move closer" when the page fills less than 25% of the frame, "Move farther" above 92%, "Hold still…") come in Block 3. Hints show even when auto shutter is off, and the shutter button always works.
   - Back with pages taken: "Discard 3 pages?" with KEEP SCANNING | DISCARD (07 board 16).
   **Check:** every menu, panel and hint matches its board and note; a setting changed here shows the same value in Settings once Block 9 exists.
9. **Leaving the camera.** For now, "done" with photos shows a simple Holo list of the session's photos (debug builds only) so the owner can confirm they were kept. Release builds still don't show the camera button until Block 6 (no half-feature).
   **Check:** the debug build shows all captured photos, upright.
10. **Finish** (0.4). This block's test version is a **debug** build so the camera can be reached.

**Owner test:**

1. Install the test version. Tap the camera button. Allow the camera.
2. Does the screen look like the Camera boards (layout, buttons, colours)?
3. Take 5 photos of a page. Is the page counter right? Is the last photo's thumbnail shown?
4. Try flash on, off and auto.
5. Turn the phone sideways while taking a photo. The screen must not rotate, and the saved photo must be upright.
6. Import 2 pictures from the gallery.
7. Take 3 photos, then swipe the app away from recent apps. Open it again: does it offer to continue the scan, with all 3 photos?
8. Point the camera at something blurry or dark. Do you see the guidance messages?

**Done when:** the owner's test passes.

---

### Block 3 — Finding page edges and auto shutter

**Delivers:** the camera outlines the page live, takes the photo by itself when the page is steady and sharp, and knows when it is unsure about the edges (which decides whether the crop screen appears).

**Needs before starting:** Block 2 closed.

**Designs:** 02 Camera boards showing the page outline and auto shutter; Settings board 2 (auto shutter switch).

**Owner items:** **O3.1** About 20 photos of pages on difficult backgrounds (wood, carpet, white table, hand shadows, curled pages).

**Steps:**

0. **Start the block** (0.3).
1. **Test set.** Copy the 7 test photos and `expected.json` from `docs/reference/old-app/detect-tests/` into `test-pages/edges/`, and add the owner's photos with hand-marked corners (the builder marks them; the owner checks).
   **Check:** every photo has four marked corners or "no page".
2. **Scoring.** Pure code with tests: for each photo, the average corner error as a percentage of the page diagonal, and pass/fail (pass = every corner within 2% of the diagonal, or "no page" correctly reported).
   **Check:** unit tests on hand-made cases.
3. **Candidates.** Behind one `EdgeFinder` interface: (a) a classic OpenCV pipeline (downscale, edges, contours, best four-sided shape, refined corners); (b) a small open-licence document-corner model on ONNX Runtime, if one with a compatible licence and acceptable size exists (check licence first, ask the owner before adding). Each returns four corners plus a **confidence** 0..1.
   **Check:** each candidate runs on all test photos.
4. **Benchmark** on the owner's phone (debug Benchmark screen, as Block 1): pass rate, average corner error, milliseconds per frame. Write up in `docs/benchmarks/edges-YYYY-MM-DD.md` with a recommendation.
   **Check:** the owner chooses; the losing candidate is removed.
5. **Live outline.** Run the chosen finder on the analysis stream at 8–15 frames per second, smoothing corners between frames so the outline doesn't jitter. Draw the outline as on the boards.
   **Check:** smooth outline on the owner's phone; no visible lag in the preview.
6. **Auto shutter.** Take the photo when: a page is found with confidence above a threshold, corners have moved less than 2% for about 0.8 s (02 Camera notes), with the ring filling around the shutter during those 0.8 s, and the image is sharp (blur measure above a threshold). Show the countdown or ring as on the boards. The setting and the camera-panel switch are the same (D10).
   **Check:** auto shutter fires on a steady page and never fires on the "no page" photos.
7. **"Unsure" signal.** Save the corners and confidence with each photo. A photo is "unsure" when the confidence is below a threshold chosen from the benchmark (so the crop screen appears only when needed, D9).
   **Check:** most clear photos are "sure"; the hard ones are "unsure".
8. **Guidance with edges.** Add edge-based messages ("Searching for a page…", "Move closer", "Move farther", "Hold still…", with the thresholds in Block 2, step 8). After a photo, auto shutter waits 1.5 s and for the page to move or leave, so the same page is never taken twice to the guidance state machine.
   **Check:** guidance unit tests updated and passing.
9. **Finish** (0.4) (debug build, as Block 2).

**Owner test:**

1. Point the camera at a page on a dark table, then on a white table, then on a patterned surface. Does a green outline follow the page edges?
2. Hold the phone still over a page. Does it take the photo by itself? Turn auto shutter off in the camera panel: it must stop doing that.
3. Point it at a room with no page. It must not take a photo by itself.
4. Look at the photos afterwards (debug list): are the outlines right?

**Done when:** the owner's test passes and the benchmark write-up is committed.

---

### Block 4 — Crop screen

**Delivers:** OKEN's crop screen: full-width photo, 8 handles (corners and edge middles), helper line, Auto Crop switch, Retake and Continue; perspective correction. Shown only when the camera is unsure, after every photo, or never, per the setting.

**Needs before starting:** Block 3 closed. **Open question to settle first:** in OKEN, does "Continue" on the crop screen go to Review or back to the camera? (The owner checks on their phone in step 1.)

**Designs:** 03 Crop (6 boards); Settings board 3 (crop dialog).

**Steps:**

0. **Start the block** (0.3).
1. **Settle the open question.** Ask the owner to try OKEN and say where Continue goes. Record the answer in section 15 and PROGRESS.md.
   **Check:** answer recorded.
2. **Geometry as pure code.** Quad handling: dragging a corner moves that corner; dragging an edge middle moves the whole edge; quads can't fold over themselves; the helper line from the boards. Perspective warp to a flat rectangle with the right aspect ratio (from the corner distances).
   **Check:** unit tests for dragging rules, fold prevention and warp output size.
3. **Screen.** Build the crop screen to the boards: no title bar, full-width photo, 8 handles with a magnified view while dragging (if on the boards), Auto Crop switch (off = whole photo), Retake, Continue.
   **Check:** matches every board state.
4. **Details from the boards and notes** (03 Crop, section 17.5):
   - The message at the top says why the screen opened ("Check the corners. The page edges weren't clear.") and fades after 3 s.
   - While dragging, a magnifier shows the area under the finger at 2.6× with a crosshair, on the side of the screen away from the finger.
   - Handles snap to a found page edge when within about 12 px, and can't leave the photo.
   - Auto Crop on: the found corners. Off: the whole photo ("Auto Crop is off. The whole photo will be kept."). On again: back to the found corners.
   - Corners crossing: the outline and handles turn red, the message reads "Two corners cross. Move them back to the page corners." and Continue is disabled until the shape is fixed.
   - No page found: the corners start at the photo's corners, with "Couldn't find the page edges. Drag the corners onto the page."
   - Retake deletes this photo and goes back to the camera. Back asks "Discard this photo?" ("It won't be added to your scan. Pages you already took stay.") with KEEP EDITING | DISCARD.
   - The full photo is always kept, so the crop can be changed later in Review, even made bigger.
   **Check:** each state matches its board (03 Crop boards 1–6).
5. **When it appears.** After a photo: "only when unsure" (default) shows it only for unsure photos; "after every photo" always; "never" never. Store the final quad in the page's `cropQuad` and keep the full photo as `orig/` so the crop can be redone later.
   **Check:** all three settings behave as described (temporary debug switch until Settings exists in Block 9).
6. **Finish** (0.4) (debug build).

**Owner test:**

1. Take a photo of a page on a busy background (the camera will be unsure). Does the crop screen appear?
2. Drag a corner, then an edge middle. Does the whole edge move?
3. Turn Auto Crop off: you should see the whole photo. Turn it on again.
4. Tap Retake: you go back to the camera. Take another, then Continue.
5. Take a photo of a clear page: the crop screen should **not** appear.

**Done when:** the owner's test passes.

---

### Block 5 — Review and filters

**Delivers:** OKEN's review screen: editable document name, green Done, the page with a bin on its corner, page switcher, "Apply to all pages", the 7 filters (Magic Color first), and Retake · Add · Left · Crop.

**Needs before starting:** Block 4 closed.

**Designs:** 04 Review & filters (6 boards).

**Steps:**

0. **Start the block** (0.3).
1. **Port the filters.** Copy the 7 filters from `docs/reference/old-app/code/Filters.kt` (No shadow, Original, Lighten, Magic Color, Grayscale, B&W, Eco) with their unit and golden tests (`tests/FiltersTest.kt`, `tests/FiltersGoldenTest.kt`, golden images in `filters/samples/`). Rename "Enhanced" to `MAGIC_COLOR`. Remove the "beta" mark from No shadow only if its golden tests pass and the owner likes it.
   **Check:** all ported tests pass unchanged.
2. **Render pipeline** (pure code): original photo → crop (quad) → rotation → filter → brightness/contrast → JPEG. Run it at preview size for the screen and at full size when saving.
   **Check:** unit tests for order of operations; preview and full size match visually.
3. **Screen.** Back, the dashed editable name `New Doc dd-MM-yyyy HH.mm` (from the name pattern), green Done, the page with the bin on its corner, `‹ 1/3 ›`, "Apply to all pages", the filter strip with live thumbnails, and the bottom row Retake · Add · Left (rotate left) · Crop.
   **Check:** matches every board state; filter thumbnails appear within half a second.
4. **Actions.** Retake replaces this page via the camera; Add returns to the camera to add pages; Left rotates; Crop opens the crop screen for this page; the bin removes the page (with Undo); "Apply to all pages" applies the current filter to every page.
   **Check:** each action works and survives rotating through the pages.
5. **Details from the boards and notes** (04 Review & filters, section 17.6):
   - Opens from the camera's page thumbnail, or after Continue when the crop screen is set to "After every photo". Swipe or ‹ › to move between pages.
   - The name starts as "New Doc 27-11-2026 14.05" (the name pattern); tap it to type a new one.
   - A filter changes this page only, unless Apply to all pages is on. The 7 filters in OKEN's order, each showing this page; Magic Color by default; the chosen one in green.
   - Blurry page: an amber warning "This page looks blurry" with RETAKE and KEEP; KEEP hides it for that page (Block 3's sharpness measure).
   - The bin on the page's corner deletes it; "Page 2 deleted · UNDO" stays for 5 s.
   - Long-press the page to arrange pages: "Arrange pages", "Drag a page to its new place.", DONE.
   - Crop opens the crop screen with the original photo, so the crop can be made bigger.
   - Back returns to the camera with every page kept. Done saves and opens the Document screen (in To Text mode, the Text view). Reading text and the searchable PDF finish in the background.
   - The name offered from the page text (04 board 2) comes in Block 8.
   **Check:** every state matches its board (04 boards 1 and 3–6).
6. **Done** saves through `AddPagesUseCase` (5.3). Until Block 6 exists, Done in debug builds shows the saved files list.
   **Check:** saved pages have the chosen filter and crop.
7. **Finish** (0.4) (debug build).

**Owner test:**

1. Scan 3 pages. Change the name. Try each filter on page 1. Is Magic Color selected at first?
2. Tap "Apply to all pages". Do pages 2 and 3 change?
3. Rotate a page with Left. Re-crop a page with Crop.
4. Delete a page with the bin, then Undo.
5. Tap Add, scan one more page, and come back. Are there 4 pages now?

**Done when:** the owner's test passes.

---

### Block 6 — Saving and the Document screen

**Delivers:** scans become real documents: the PDF is built, and the Document screen shows the pages with Add, Share (PDF, pictures, long image), select mode and the More menu. From this block on, the camera button appears in release builds.

**Needs before starting:** Block 5 closed.

**Designs:** 05 Document (6 boards); 07 boards 9 (page viewer) and 10 (move pages). Share sheet and More menu as on those boards; Text and Word share options are hidden until Blocks 8 and 22.

**Steps:**

0. **Start the block** (0.3).
1. **Saving.** `AddPagesUseCase` writes source, rendered and thumbnail images and database rows in one transaction (5.3). File names come from `SafePaths` (S1).
   **Check:** killing the app during a save never leaves a half-saved document (test with a forced crash between steps).
2. **PDF builder.** PdfBox-Android builds the PDF from rendered images: page size (A4 / Letter / Auto), file size setting (Small, Balanced, Best → JPEG quality and resolution), document name as the PDF title. Runs in `PdfRebuildWorker` (5.5).
   **Check:** a 3-page scan opens correctly in two other PDF apps (e.g. Google Drive's viewer and the phone's default); file size per page is within ±30% of the setting's estimate.
3. **Document screen.** Name with the pencil (rename), select button, 2-column page grid with `01` badges, dashed "add" tile, bottom bar Add · Share · More (Collage and Edit PDF appear in Blocks 19 and 15). Tap a page to open a zoomable, swipeable page viewer.
   **Check:** matches the boards.
4. **Reordering and pages.** Long-press and drag to reorder pages. Select mode: Share · Save to Gallery · Move (to another document) · Delete, and More (Copy). Delete shows the Undo bar.
   **Check:** reordering survives closing the app; Undo restores deleted pages exactly.
5. **Share sheet.** PDF (waits for the rebuild with "Updating PDF…"), Pictures (JPEGs), Long image (pages stacked into one tall image, limited to a safe height). Shares go through `FileProvider` with read-only grants (S5).
   **Check:** sharing to WhatsApp and Gmail works for each type.
6. **More menu, selecting and sharing details** (05 Document boards and notes, section 17.7; 07 boards 9–10):
   - More menu, in this order: Text (Block 8), Rename, Save PDF to phone (Android's save screen), Print (Android's print screen with the PDF; no permission needed), Add password (Block 25.2), Compress (Block 24.1), Page size (A4 / Letter / Auto dialog), Lock (Block 11), Book split (Block 19.4), Move to recycle bin. Items whose block isn't built yet are hidden.
   - Select mode: the top shows "2 selected" with Select All / Deselect All; Share · Save to Gallery · Move (to another document or a new one) · Delete · More (Copy; Collage once Block 19.5 exists). Delete shows "2 pages deleted · UNDO" for 5 s. Deleting every page moves the whole document to the recycle bin instead. Back leaves select mode.
   - Share sheet rows: PDF ("Searchable · 1.2 MB"), Word (".docx · text you can edit", Block 22), Text (".txt · just the words", Block 8), Pictures ("3 JPG files"), Long image ("All pages in one tall JPG"). Sizes are measured, not guessed. Word and Text wait for reading to finish, with progress.
   - While text is read, the bar at the top says "Reading text · page 2 of 3 · Then the PDF becomes searchable. You can keep working." (Block 8).
   - Tapping a page opens the page viewer (07 board 9); the dashed tile and Add open the camera, and new pages go at the end.
   **Check:** each item works, or is hidden until its block; Print shows Android's print preview with the document.
7. **Documents-folder copy** (setting off by default, 7.3). The switch itself appears in Settings (Block 9); the code and its tests are written now.
   **Check:** unit/instrumented test writes, renames and removes the copy.
8. **The camera button goes live.** Home shows the camera button; the camera's Docs mode creates real documents and opens the Document screen when done.
   **Check:** scan → review → Done → Document screen works end to end.
9. **Finish** (0.4).

**Owner test:**

1. Scan a 3-page document and tap Done. Does the Document screen show 3 pages, numbered 01–03?
2. Rename it with the pencil.
3. Drag page 3 to the front. Close the app, reopen: is the order kept?
4. Share the PDF to WhatsApp (or email). Open it on another phone or computer: is it clean and readable?
5. Share as Pictures, then as one Long image.
6. Select 2 pages and delete them, then tap Undo.
7. Tap a page: can you zoom and swipe?
8. More › Print: does Android's print preview show the document?
9. More › Save PDF to phone: save it to Downloads and open it from the Files app.

**Done when:** the owner's test passes.

---

### Block 7 — Home, tags, search by name, recycle bin

**Delivers:** the full Home screen: list and grid, "All docs (n) ▾" filter with tags, sort, select mode, the ⋮ menu, search by name, the recycle bin and a tag manager.

**Needs before starting:** Block 6 closed.

**Designs:** 06 Home boards 1–6; 07 boards 1–8 (filter, sort and ⋮ menus, rename, tags, manage tags, recycle bin, empty the bin) and 15 (phone almost full).

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 07 boards 1–8 and 15 and section 17.13. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **List and grid.** Rows with first page, name (Arabic, Urdu and Kannada in their own script and direction), date · pages, tag, ⋮. Grid as on board 2. Switch remembered.
   **Check:** 200 sample documents scroll smoothly on the owner's phone.
3. **Filter, sort, select.** "All docs (n) ▾": All docs, Ungrouped, each tag with its count, Manage tags. Sort: last changed, date created, name. Select mode (long-press or the select button): Tags · Share · Delete now; Merge and Lock appear in Blocks 17 and 11.
   **Check:** counts are correct after adding, tagging and deleting.
4. **⋮ menu.** Rename, Tags, Share, Move to recycle bin (Lock appears in Block 11).
   **Check:** each works; rename updates the search index (old-app bug).
5. **Search by name.** Search bar as on board 3, using the FTS table (only names are indexed until Block 8). Each keystroke cancels the previous search.
   **Check:** typing fast never shows results for an older query.
6. **Recycle bin.** Moving to the bin keeps files for 30 days; the bin lists them with Restore and Delete forever; Empty bin; the daily clean-up worker deletes files only through `SafePaths` (S1).
   **Check:** restore brings everything back; delete forever removes files and the search row.
7. **Empty state** (board 5) with the camera and import buttons (import from gallery uses the photo picker).
   **Check:** matches the board.
8. **Finish** (0.4).

**Owner test:**

1. Scan 4 documents. Give two of them the tag "Receipts". Does the filter show "Receipts (2)"?
2. Switch between list and grid. Sort by name.
3. Name a document in Arabic or Urdu (type it). Does it show right-to-left correctly?
4. Search for part of a document's name.
5. Select 2 documents and move them to the recycle bin. Open the bin, restore one, delete the other forever.
6. In Manage tags, rename a tag and delete one.

**Done when:** the owner's test passes.

---

### Block 8 — Reading text and the Text view

**Delivers:** every scan is read in the background in the chosen languages; PDFs become searchable; Home search finds words inside pages; the Text view shows the text with unsure words marked, lets you fix words, find, re-read in another language, copy, share and save as .txt or .docx.

**Needs before starting:** Block 7 closed; Block 1's engine choice.

**Designs:** Text view (all 7 boards); 05 Document (reading-text banner); Home board 3 (search inside pages).

**Steps:**

0. **Start the block** (0.3).
1. **Reading worker.** `ReadTextWorker` reads each new page with the chosen engine(s) for the ticked languages, saves words with boxes and confidence to `ocr/{pageId}.json` and the text to `pages.ocrText`, updates the search row. Shows the reading-text banner on the Document screen while working. Pages are read one at a time; cancelling or closing the app resumes later.
   **Check:** a 10-page scan is fully read; killing the app midway resumes without duplicates.
2. **Reading order and mixed scripts.** Arabic and Urdu lines right-to-left, Kannada and English left-to-right; mixed lines kept in logical order (Unicode bidi). Joined broken lines when copying (setting).
   **Check:** unit tests on sample word lists for each script and a mixed line.
3. **Searchable PDF.** Add an invisible text layer (render mode 3) to each page, word by word at its box, using a glyph-less font and text in logical order (the way Tesseract's own PDF output works), so search and copy work for all four scripts.
   **Check:** in two other PDF apps, searching finds an Arabic, an Urdu, a Kannada and an English word, and copying a line gives the right text.
4. **Search inside pages.** Port `docs/reference/old-app/code/SearchNormalizer.kt` (and its tests) for Arabic/Urdu letter forms and diacritics. Home search now matches names and page text and shows the matched words as on board 3. **Locked documents are never shown** (ready for Block 11).
   **Check:** searching "bill" finds both the English and Arabic documents of board 3's example; ported tests pass.
5. **Text view.** PAGE headers, the text in each page's script and direction with the Noto fonts, dotted amber underline on unsure words (setting; threshold from Block 1), the READ IN spinner to re-read a page in another language, bottom bar COPY ALL · SHARE · SAVE AS.
   **Check:** matches all Text view boards, including Arabic and Urdu + Kannada.
6. **Fix a word.** Tapping a word opens the fix popup (board 3); the correction updates the text, the search index and the PDF text layer, and never changes the image.
   **Check:** a fixed word is found by search and appears in the copied text.
7. **Find.** Find bar (board 4) with match count and next/previous.
   **Check:** works in all four scripts.
8. **Save as.** Dialog (board 7): .txt (UTF-8) or .docx (a minimal, valid Word file written by our own code: paragraphs per page, right-to-left paragraphs marked as such). Saved through Android's save screen.
   **Check:** the .docx opens correctly in Word and Google Docs, including Arabic paragraphs right-to-left.
9. **Share sheet "Text"** on the Document screen now appears.
   **Check:** sharing text to a notes app works.
10. **Name from the page** (04 Review board 2): once page 1's text is read (usually a second or two), Review shows "Name from this page" with a suggested name built from the largest text near the top of page 1 (at most 60 characters) and USE / ✕. USE renames the document; ✕ hides it for that document. If the text arrives after Review has closed, the offer shows on the Document screen instead.
   **Check:** scanning the sample invoice offers "Al Noor Stationery invoice…"; after ✕ it is never offered again for that document.
11. **Finish** (0.4).

**Owner test:**

1. Scan an English page and an Arabic (or Urdu, or Kannada) page. Do you see "Reading text…" and then the text?
2. Open the Text view. Is the text right? Are uncertain words underlined in amber?
3. Tap an underlined word and fix it.
4. On Home, search for a word that appears **inside** a page (not in its name). Is the document found, with the word shown?
5. Share the PDF and open it in another app. Search for a word inside it. Copy a line of Arabic or Urdu: is it in the right order?
6. Use READ IN to re-read a page in another language.
7. Save the text as .docx and open it in Word or Google Docs.

**Done when:** the owner's test passes.

---

### Block 9 — Settings and theme

**Delivers:** all Settings screens from the boards, wired to everything built so far, plus the theme choice (Dark / Light / Same as phone) across the app, and the About screen.

**Needs before starting:** Block 8 closed.

**Designs:** Settings boards 1–5 and 10 (Backup, App lock and Online & updates rows appear in their own blocks); Home board 7 (light mode).

**Steps:**

0. **Start the block** (0.3).
1. **Preference kit.** Holo preference rows, section headers, tick boxes, switches and radio dialogs (from the Holo kit) bound to DataStore keys (section 8).
   **Check:** every row shows its current value under the title, as on the boards.
2. **Screens.** Settings home (sections SCANNING, DOCUMENTS, PRIVACY, APP — rows for blocks not yet built are hidden), Camera & scanning (with the crop dialog, board 3), Text recognition (languages with their own scripts, board 4), Names & PDF (board 5).
   **Check:** each change takes effect at once (no Save button) and survives restarting the app.
3. **Remove the temporary debug switches** from earlier blocks (e.g. crop setting) now that real settings exist.
   **Check:** no debug-only toggles left in release builds.
4. **Theme.** Theme row and dialog (board 10). Apply the light tokens (3.3) to every screen built so far; camera and crop stay black; pages stay white. "Same as phone" follows Android's dark theme, live.
   **Check:** every built screen looks right in both themes (builder screenshots each; owner checks the main ones); contrast of all text meets WCAG AA (4.5:1).
5. **About.** Version, licence (AGPL-3.0), link to the source code, privacy policy, open-source licences list (from `NOTICE`), "Send feedback" (email or GitHub), and the honest app-lock note once Block 11 exists.
   **Check:** every link opens.
6. **Finish** (0.4).

**Owner test:**

1. Open Settings from the gear on Home. Does it look like the Settings boards?
2. Turn auto shutter off here, then open the camera: is it off there too?
3. Change "Show the crop screen" to "After every photo" and scan: does the crop screen always appear now?
4. Untick a reading language and scan a page in it. Then tick it again.
5. Change the name pattern and scan: does the new name follow it?
6. Settings › Theme › Light. Look at Home, a document and the Text view. Then try "Same as phone" and switch your phone's dark mode on and off.
7. Open About and tap each link.

**Done when:** the owner's test passes.

---

### Block 10 — Backup and restore

**Delivers:** one-file backups (`.smbackup`) saved wherever the user chooses (phone, SD card or Google Drive through Android's save screen), an optional password, weekly automatic backup to a folder, restore that only adds, and import of old Abdul's Scanner backups. All of it safe against crafted files.

**Needs before starting:** Block 9 closed.

**Designs:** Settings board 7 (Backup & restore; the Google Drive rows are hidden until Block 26); 07 boards 17–24 (backing up, password, saved, restore summary, wrong password, restored, automatic backup, failed banner).

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 07 boards 17–24 and section 17.13. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **Format v1** (write it into `docs/backup-format.md`): a zip with `manifest.json` (`format: "smscanner-backup"`, `formatVersion: 1`, app version, created time, counts), `data.json` (documents, pages, tags, document tags, QR history, signatures, workflows, through dedicated serializable classes, never the Room entities), and `files/docs/{docId}/{src|orig|pages|ocr}/{pageId}.{jpg|json}`, `files/signatures/{id}.png`. Thumbnails and PDFs are not included (they are rebuilt). Settings, PIN and recovery code are not included.
   **Check:** the format document is complete and reviewed.
3. **Writer.** Snapshot the database in one read transaction; write the zip to `cacheDir/tmp` (images stored, JSON deflated); reopen and verify (manifest parses, entry count matches); copy to the destination; verify the size; only then update `lastBackupAt`.
   **Check:** round-trip unit test on a sample library.
4. **Password option** (S9): the zip is encrypted with AES-256-GCM; the key comes from the password with PBKDF2 (≥ 310,000 iterations) and a random salt. The password is typed each time and never stored. Wrong password → "That password didn't open this backup."
   **Check:** round trip with a password; one changed byte → refused.
5. **Reader and restore** with every rule in S1 and S2: known entry names only, limits, every ID validated, every path through `SafePaths`. Show the summary dialog, then restore additively: documents already on the phone are skipped ("2 were already on this phone"), tags merge by name, files written first (temp then rename) and rows inserted in one transaction, PDFs and thumbnails rebuilt in the background.
   **Check:** the crafted-backup tests from S1 and S2 pass (including the `..` document with an old deleted date); a normal restore matches the original library exactly.
6. **Old Abdul's Scanner backups.** Accept `format: "abdulsscanner-backup"`, `formatVersion: 1` zips (old layout in `docs/reference/old-app/docs/old-backup-format-v1.md`, DTOs in `docs/reference/old-app/code/BackupDtos.kt`), mapping old fields to the new model (`ENHANCED` → `MAGIC_COLOR`, etc.), with the same S1/S2 rules. The old reader is **not** copied (it trusted the IDs).
   **Check:** a real old backup made with the old app restores correctly; the crafted old-format tests are refused.
7. **Automatic backup.** Choose a folder (Android's folder picker, permission kept), a day of the week, keep the last 3 automatic backups (deleting only files matching our own name pattern). `AutoBackupWorker` runs weekly when storage and battery aren't low, and skips if nothing changed. On failure: notification and the Home banner "Automatic backup failed — choose the folder again". Note under the folder row: Google Drive folders usually can't be chosen here; use "Copy to Google Drive" (Block 26) or "Back up now".
   **Check:** a forced run writes a backup; a revoked folder shows the banner.
8. **Security review** (S15) focused on backup files. Write notes to `docs/security/block-10.md` and fix every finding.
   **Check:** review notes committed; findings fixed.
9. **Finish** (0.4).

**Owner test:**

1. Settings › Backup & restore › Back up now. In the save screen, choose Google Drive (or a phone folder). Does the backup finish and show its size?
2. Back up again with a password.
3. Delete two documents forever (recycle bin › Delete forever). Restore from the backup. Do they come back, and does it say the others were already on the phone?
4. Try the password backup with a wrong password, then the right one.
5. If you still have a backup from the old Abdul's Scanner app, restore it.
6. Turn on automatic backup to a phone folder. The builder will tell you how to trigger a test run.

**Done when:** the owner's test passes and the security review is closed.

---

### Block 11 — App lock

**Delivers:** an optional PIN lock with fingerprint, a recovery code, lock again after a chosen time, hide in recent apps, and per-document locking.

**Needs before starting:** Block 10 closed.

**Designs:** Settings board 6 (App lock); 07 boards 25–30 (lock screen, too many wrong PINs, set a PIN, PINs didn't match, recovery code, forgot PIN).

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 07 boards 25–30 and section 17.13. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **Lock logic** (pure code with tests): the easy-PIN check (S8: one digit repeated, or a straight run up or down, any length 4–8; for example 0000, 1111, 1234, 4321, 56789, 98765432), hashing, lock-out timing and recovery exactly as S8, with the attempt counter and lock-out time saved in DataStore. Tune the PBKDF2 iterations on the owner's phone to about 300 ms (never below 120,000) and store the count with the hash.
   **Check:** unit tests for the easy-PIN check (every repeated and straight-run PIN of 4 to 8 digits is caught; 1357, 2580 and 1122 are not); unit tests for right PIN, wrong PIN, lock-out after 5, doubling, restart not resetting, recovery code.
3. **Screens.** Lock screen at app start and after "lock again after"; PIN set-up; the recovery code shown once with "I've written it down"; fingerprint through `BiometricPrompt` (`BIOMETRIC_STRONG`) on `MainActivity` (a `FragmentActivity`, old-app bug B1).
   **Check:** fingerprint works on the owner's phone; cancelling the prompt falls back to the PIN.
4. **Hide in recent apps:** `FLAG_SECURE` on all screens while the setting is on (this also blocks screenshots of SMscanner).
   **Check:** the recent-apps preview is blank.
5. **Locked documents.** Lock / unlock in the ⋮ menu and select bar (now visible). A locked document shows the blurred page with a lock (Home boards), asks for the PIN to open, is removed from search results and the screenshot card, never has a Documents-folder copy, and sharing needs unlocking.
   **Check:** UI test: a locked document never appears in search, even while the app is unlocked.
6. **About note:** "The lock hides documents inside SMscanner. It does not encrypt the files." (S8)
7. **Finish** (0.4).

**Owner test:**

1. Settings › App lock › turn it on. Set a PIN. Write down the recovery code.
2. Close and reopen the app: does it ask for the PIN? Try your fingerprint.
3. Enter a wrong PIN 5 times. Does it make you wait? Close and reopen the app: are you still made to wait?
4. Use "Forgot PIN?" with the recovery code.
5. Lock one document. Search for a word inside it: it must not appear.
6. Open recent apps: is SMscanner's preview blank?
7. Settings › App lock › Change PIN, and try 1234. It should warn "That PIN is easy to guess. Use it anyway?" Tap CHANGE and pick a better one.

**Done when:** the owner's test passes.

---

### Block 12 — New-version notice and in-app update (GitHub version)

**Delivers:** once a day, the app checks GitHub for a newer release and shows a notification; the dialog lists what's new; DOWNLOAD fetches the APK, checks it thoroughly and hands it to Android's installer.

**Needs before starting:** Block 11 closed.

**Designs:** Settings boards 8 (Online & updates) and 9 (new-version dialog); 07 boards 31–33 (downloading, couldn't be checked, allow installs).

**Steps:**

0. **Start the block** (0.3).
1. **Checker** (GitHub version only, behind `UpdateChecker`): `UpdateCheckWorker` once a day with a network constraint, if `updateCheck` is on. It reads `https://api.github.com/repos/SyedMsidsm/SMscanner/releases` (unauthenticated, no personal data), ignores drafts, ignores pre-releases unless "Include test versions" is on, and compares version codes (each release's notes include its `versionCode`). The F-Droid version has no checker and hides these settings.
   **Check:** unit tests on sample API answers (newer, same, older, pre-release, malformed).
2. **Notification and dialog.** Notification "SMscanner X is out" opens the dialog (board 9): WHAT'S NEW (first few lines of the release notes, as plain text), size, LATER | DOWNLOAD. "Check now" in Settings runs the check at once.
   **Check:** matches the board; release notes containing HTML show as plain text.
3. **Download and checks** (S6): download the APK asset over HTTPS into private storage with progress; verify the SHA-256 against `SHA256SUMS`, the package name, the signing certificate (equal to the installed app's) and a higher version code. Any failure: delete the file and show "This update couldn't be checked, so it wasn't installed."
   **Check:** the three bad cases in S6 are refused; a good one passes.
4. **Install.** Hand the APK to Android through `PackageInstaller` (Android asks once to allow installs from SMscanner). After updating, the app opens normally with all data.
   **Check:** update from `0.12.0-beta.1` to `beta.2` on the owner's phone keeps every document.
5. **Security review** (S15) of the update path → `docs/security/block-12.md`.
6. **Finish** (0.4). The builder publishes two test versions so the owner can test updating.

**Owner test:**

1. Install test version 1. In Settings › Online & updates, make sure "Tell me when a new version is out" and "Include test versions" are ticked.
2. When the builder publishes test version 2, tap "Check now". Does the dialog show what's new?
3. Tap DOWNLOAD, then allow installs from SMscanner when Android asks. After the update, are all your documents still there?
4. Wait a day with version 2 installed and no newer one: you should get no notification.

**Done when:** the owner's test passes and the security review is closed.

---

### Block 13 — Screenshot card

**Delivers:** right after you take a screenshot, Home offers it in a small "New screenshot · Tap to scan it" card; tapping it opens Review with the screenshot as a page.

**Needs before starting:** Block 12 closed.

**Designs:** Home board 6; 07 board 14 (asking once); Settings board 2 (SCREENSHOTS › Offer new screenshots). Behaviour from `docs/reference/old-app/docs/FIXES-2.md` section 3 (summarised here).

**Steps:**

0. **Start the block** (0.3).
1. **Ask once, gently.** The first time Home shows after this update, a one-time card (not a blocking dialog): "Show new screenshots here? SMscanner can offer a screenshot to scan right after you take one. It only looks at your newest screenshot." ALLOW / NO THANKS. Allow → Android's photo permission (section 9). No thanks → never ask again; the Settings switch can turn it on later. Never nag after a refusal.
   **Check:** both paths; denying the Android permission leaves the feature off quietly.
2. **Finding the newest screenshot:** query MediaStore for the newest image whose path contains "Screenshots", taken in the last **10 minutes**, not dismissed or already scanned; observe MediaStore while Home is showing so a screenshot taken while the app was in the background appears on return. On Android 14+, if the user chose "selected photos only", the card works only for photos they selected; explain this in the Settings summary.
   **Check:** instrumented test with a fake screenshot.
3. **Card** (board 6): bottom-right above the camera button, thumbnail, "New screenshot", "Tap to scan it", ✕. Only one card, for the single newest screenshot. ✕ remembers the image ID (last 50) so it never comes back.
   **Check:** matches the board; ✕ works across restarts.
4. **Tap** → Review & filters with the screenshot as one page (no camera, no crop needed, Crop available) → Done saves it like any scan. Nothing is read or copied until the tap.
   **Check:** end to end.
5. **Finish** (0.4).

**Owner test:**

1. Open SMscanner. Allow "Show new screenshots here?" and allow photo access.
2. Take a screenshot of any app, then open SMscanner. Does the card appear?
3. Tap it, choose a filter, tap Done: is it a new document?
4. Take another screenshot, tap ✕ on the card. Reopen the app: the card must not come back.
5. Turn "Offer new screenshots" off in Settings: no more cards.

**Done when:** the owner's test passes.

---

### Block 14 — F-Droid version

**Delivers:** a clean F-Droid version (no Google code, no self-updater) and its submission to F-Droid, which is free. Review by F-Droid can take weeks; work on the next blocks continues meanwhile (the only exception to "wait", agreed by the owner).

**Needs before starting:** Block 13 closed.

**Owner items:**

- **O14.1** Create a free account on gitlab.com (F-Droid uses GitLab). Turn on two-step login there too.
- **O14.2** Fork the `fdroiddata` repository on GitLab and open the merge request the builder prepares (the builder gives click-by-click steps and the exact text).
- **O14.3** Answer reviewers' questions (the builder drafts the answers).

**Steps:**

0. **Start the block** (0.3).
1. **No Google code.** Check the `fdroid` dependency tree (5.4) and run F-Droid's own scanner (`fdroid scanner`, from fdroidserver) on the built APK if it can be installed locally; otherwise inspect the APK's classes for `com.google.android.gms` and `com.google.mlkit`.
   **Check:** nothing closed found.
2. **No self-updates.** The F-Droid version has no update checker, no `REQUEST_INSTALL_PACKAGES`, and no code that downloads executable files.
   **Check:** merged manifest and a code search.
3. **Store listing** in `fastlane/metadata/android/en-US/`: title, short description, full description (plain English: what it does, offline, languages, no tracking), at least 4 phone screenshots, changelogs by version code.
   **Check:** the owner approves the texts and screenshots.
4. **Reproducible build.** Make the release build reproducible (fixed timestamps, no build-machine paths, same JDK). Build twice in clean environments and compare.
   **Check:** both builds are byte-for-byte identical apart from the signature, or the remaining differences are listed for the owner.
5. **Metadata for F-Droid**: prepare `metadata/io.github.syedmsidsm.smscanner.yml` (categories, licence AGPL-3.0-only, source code and issue tracker links, build recipe for the `fdroid` flavor, `AllowedAPKSigningKeys` if reproducible) and the merge-request description.
   **Check:** `fdroid lint` and `fdroid build` pass locally if fdroidserver is available; otherwise the recipe is reviewed line by line.
6. **Submit** with the owner (O14.2). Record the merge-request link in PROGRESS.md.
7. **Finish** (0.4): the F-Droid-version APK is attached to the pre-release too, for the owner to try.

**Owner test:**

1. Install the F-Droid-version test APK (uninstall the GitHub version first only if the builder says the signatures differ; back up before).
2. Check: no "Tell me when a new version is out", no Google's scanner choice; scanning, reading text and backup work.
3. Read the store texts and screenshots and approve them.
4. Open the merge request on GitLab (O14.2).

**Done when:** the merge request is open and its build passes F-Droid's checks. Acceptance into F-Droid is tracked in PROGRESS.md.

---

### Block 15 — Page editor (Edit PDF)

**Delivers:** the page editor from the boards: page with `‹ 1 / 3 ›` and undo, a sideways tool strip (Crop · Rotate · Filter · Adjust · Sign · Text · Draw · Watermark · Pages · Retake), tool panels with `✕ CANCEL | ✓ DONE`, marks kept as separate editable layers, and a Pages grid. Opened from the Document screen's "Edit PDF" button (now visible).

**Needs before starting:** Block 14 closed (F-Droid review may still be open).

**Designs:** Page editor (all 9 boards).

Each sub-block goes through the full rhythm (0.1) on its own.

**Shared steps (done in 15.1):**

0. **Start the block** (0.3).
1. **Editor frame:** normal bar ("Edit PDF", document name, Undo, ⋮), the page area with selection boxes (dashed green with handles and ✕), the pager, the tool strip with the active tool green and the fade on the right, the done bar in tool modes. Undo covers every change since opening.
   **Check:** matches the Edit PDF board.
2. **Marks model** (pure code with tests): a list of layers per page (type, position, size, rotation, colour, content), drawn on top of the rendered image; tapping a mark selects it to move, resize, change or delete. The source image never changes.
   **Check:** unit tests: add, move, resize, delete, undo, save and reload.

**15.1 Crop · Rotate · Filter · Adjust · Retake.** Reuse Blocks 4 and 5 (crop screen, rotation, 7 filters with "Apply to all pages", brightness and contrast sliders with RESET, retake via the camera).
*Owner test:* open a document › Edit PDF; change a page's filter, adjust brightness, rotate, re-crop and retake a page; undo one change; tap DONE and check the PDF.

**15.2 Pages.** Pages view (board 4): 3-column grid, multi-select, drag to reorder, "Add pages" tile, bottom bar ROTATE · DUPLICATE · EXTRACT (to a new document) · DELETE.
*Owner test:* reorder, duplicate, extract two pages into a new document, delete one, and undo.

**15.3 Sign.** Sign panel (board 5): saved signatures (up to 5), a NEW tile, black or blue ink; place and resize on the page. New-signature pad (board 6): sign above the line, CLEAR, ink choice, "Save for next time"; saved as a transparent PNG.
*Owner test:* draw a signature, save it, place it on page 1, move and resize it; reopen the document later and move it again.

**15.4 Text.** Text panel (board 7): text field, size slider, 4 inks, "White box behind the text". Typing in English, Arabic, Urdu or Kannada shows in the right script and direction.
*Owner test:* add "Paid in cash" and a line in Arabic or Urdu; change colour and size; turn on the white box.

**15.5 Draw.** Draw panel (board 8): PEN · HIGHLIGHTER (see-through) · ERASER (removes only what you drew), 4 marker colours, size slider.
*Owner test:* highlight a line, circle something with the pen, erase part of it.

**15.6 Watermark.** Watermark panel (board 9): text (e.g. "COPY"), strength %, DIAGONAL | STRAIGHT, "All pages".
*Owner test:* add "COPY" diagonally to all pages; share the PDF and look at it in another app.

**Done when (whole block):** all six sub-blocks are closed.

---

### Block 16 — Opening and importing files

**Delivers:** SMscanner appears in Android's "Open with" for PDFs and pictures (and the other file types the owner chooses), shows them in a simple viewer (pages, zoom, find text, share) and can add them to SMscanner as documents.

**Needs before starting:** Block 15 closed.

**Designs:** 07 boards 36–40 (viewer, find, password, couldn't be opened, added to Docs).

**Steps:**

0. **Start the block** (0.3).
1. **Confirm the list of file types** with the owner (the wish list mentions about 31). For each type, decide: view directly (PDF, JPEG, PNG, WebP, HEIC), convert to PDF on import (Word, Excel, PowerPoint, text, web page, once Block 21 exists), or not supported. Write the table into this spec.
   **Check:** the owner approves the table.

   **Block 16 approved file-type matrix (Q5):**

   | Category | Extensions / MIME types | Handling | When |
   | --- | --- | --- | --- |
   | PDF documents | `.pdf` (`application/pdf`) | **View directly** (`PdfRenderer` + `PdfBox-Android`) & import as `IMPORT_PDF` | Block 16 |
   | Raster images | `.jpg`, `.jpeg`, `.png`, `.webp`, `.heic`, `.heif`, `.bmp`, `.gif` (`image/*`) | **View directly** (1 image per page, EXIF-upright) & import as `IMPORT_IMAGES` | Block 16 |
   | Word / Rich text | `.doc`, `.docx`, `.rtf`, `.odt` | **Convert to PDF on import** (not registered in Open-with until converter exists) | Block 21.2 |
   | Spreadsheets | `.xls`, `.xlsx`, `.csv`, `.ods` | **Convert to PDF on import** | Block 21.3 |
   | Presentations | `.ppt`, `.pptx`, `.odp` | **Convert to PDF on import** | Block 21.4 |
   | Plain text / Markdown / Web | `.txt`, `.md`, `.html`, `.htm`, `.mhtml` | **Convert to PDF on import** | Block 21.5 |
   | Unsupported / unsafe | Executables (`.apk`, `.exe`, `.sh`), archives (`.zip`, `.rar`, `.7z`, `.tar`), audio/video (`.mp3`, `.mp4`, `.mkv`), unknown binary | **Not supported** — refused cleanly with "This file couldn't be opened" dialog | Always |
2. **Read the boards and their notes:** 07 boards 36–40 and section 17.13. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
3. **Choose the PDF viewing engine:** Android's built-in `PdfRenderer` versus MuPDF (AGPL), on 20 varied PDFs (scanned, text, large, damaged, password-protected): speed, correctness, text search support, APK size. Write up in `docs/benchmarks/pdf-viewer-YYYY-MM-DD.md`; the owner chooses.
   **Check:** decision recorded; loser removed.
4. **"Open with" and share-to.** Intent filters for the approved types on a dedicated activity (exported, read-only, S5); size and type checks before opening; parsing off the main thread with limits (S14).
   **Check:** opening from Files, Gmail and WhatsApp works; the damaged-file folder never crashes the app.
5. **Viewer.** Pages, zoom, page jump, find text (text PDFs, or read text for scanned ones), share, "Add to SMscanner" (creates an `IMPORT_PDF` or `IMPORT_IMAGES` document through `AddPagesUseCase`, keeping the original file name in `sourceName`). Password-protected PDFs ask for the password first.
   **Check:** an imported PDF behaves like any scanned document (editor, tools, search).
6. **Security review** (S15) of the file-opening path → `docs/security/block-16.md`.
7. **Finish** (0.4).

**Owner test:**

1. In your phone's Files app, open a PDF with SMscanner. Zoom, find a word, share it.
2. Tap "Add to SMscanner". Is it in Docs now?
3. Open a photo from your gallery with SMscanner and add it.
4. Open a password-protected PDF (the builder sends one).
5. Open the damaged test file the builder sends: you should see a clear message, not a crash.

**Done when:** the owner's test passes and the security review is closed.

---

### Block 17 — Tools tab and Merge

**Delivers:** the Tools tab with its sections of tiles (only built tools appear), tool search, the common tool flow, and the first tool: Merge.

**Needs before starting:** Block 16 closed.

**Designs:** Tools boards 1, 2, 4–9.

**Steps:**

0. **Start the block** (0.3).
1. **Tools tab** (board 1): same top bar and bottom bar as Home with TOOLS lit; sections of square tiles, four across; a section appears only when at least one of its tools is built. "Scan to PDF" and "Edit PDF" are already built and appear now.
   **Check:** matches the board; no unbuilt tile is visible.
2. **Search** (board 2): matches names and the extra words people use (jpg, image, combine, password, smaller, ocr…), from a list kept next to each tool.
   **Check:** unit tests for the synonym matching.
3. **Common flow** (boards 5–9), written once as a reusable piece (13.T):
   1. Source dialog: Documents in SMscanner / PDF files on this phone. Camera tools skip this.
   2. Pick in tap order, with order badges and a page total.
   3. The tool's own screen: only its choices, one bottom button saying what will happen.
   4. Progress dialog with CANCEL; long jobs continue with a notification if the app is closed (`ToolJobWorker`).
   5. Done dialog: SHARE | OPEN. The result is a new document; originals stay unless the user unticks "Keep the originals". Results made from phone files are saved to `Documents/SMscanner` with a button to add them to SMscanner.
   **Check:** a fake tool runs through every step, including cancel (which leaves no partial files) and app-closed continuation.
4. **Merge** (board 7): ORDER list with drag handles, NEW DOCUMENT name field ("Merged dd-MM-yyyy"), "Keep the originals" ticked, button "MERGE · N PAGES". For SMscanner documents, merge page records (no image re-encoding); for phone PDFs, merge with PdfBox. Password-protected PDFs ask for their password first.
   **Check:** merging 3 documents (14 pages) keeps order, quality and read text; merging two phone PDFs keeps their text.
5. **Merge in Home's select bar** now appears.
6. **Finish** (0.4).

**Owner test:**

1. Open the Tools tab. Do you see only Scan to PDF, Edit PDF and Merge?
2. Search "combine": does Merge appear?
3. Merge three of your documents in a chosen order. Check the result's page order and that the originals are still there.
4. Merge two PDF files from your phone's Downloads.
5. Start a big merge and tap CANCEL: no half-made document should remain.

**Done when:** the owner's test passes.

---

### 13.T The standard tool recipe

Blocks 18–25 add tools one at a time. Every tool is a **sub-block** that follows the full rhythm (0.1) and these steps:

0. **Start the sub-block** (0.3).
1. **Read the tool's boards and their notes** (08 Tool screens, listed in 3.2; notes in section 17.14). Put every element and behaviour into the checklist in PROGRESS.md.
   **Check:** every note for the tool is in the checklist.
2. **The engine as pure code** with unit tests on small sample files in `test-pages/tools/<tool>/`: normal cases, a 200-page file, a password-protected file, a damaged file.
   **Check:** tests pass; the damaged file gives a clear error, never a crash (S14).
3. **The screen** wired into the common flow (17, step 3).
   **Check:** matches the approved board.
4. **Edge cases:** locked documents ask for the PIN; low storage (7.4); CANCEL leaves no partial files; long jobs continue with a notification.
   **Check:** each case tested.
5. **The tile and search words** appear in the Tools tab.
6. **Finish** (0.4).

**Standard owner test** (plus the tool's own items): run the tool on 3 of your own documents or files; open the result in another app; check the originals are unchanged; try CANCEL; try a big file.

---

### Block 18 — Organize tools

**Needs before starting:** Block 17 closed. Each tool is a sub-block (13.T).

**Designs:** 08 boards 1–5.

- **18.1 Split.** Split by page ranges ("1-3, 4-10"), every N pages, or one file per page. The RESULT list under the choices updates as you type, and the button says how many documents it will make. A range outside the document, or one that can't be read, turns the field red with the message "Pages go from 1 to 10" (with the real page count) and the button stays off until it is fixed. Result: several new documents; "Keep the original" is ticked by default. *Own test:* split a 10-page document into 1-3 and 4-10; then type 1-30 and check the field turns red and the button is off.
- **18.2 Remove pages.** Opens the page grid (same as Organize pages); tick pages; button "REMOVE N PAGES". *Own test:* remove 2 pages from a phone PDF.
- **18.3 Extract pages.** Same grid; button "EXTRACT N PAGES" into a new document. *Own test:* extract pages 2 and 5.
- **18.4 Organize pages.** Same grid: drag to reorder, rotate, delete, insert blank page. *Own test:* reorder a phone PDF and save it.
- **18.5 Rotate.** Rotate all or chosen pages by 90°, 180° or 270°. For phone PDFs, rotate without re-encoding (page rotation attribute). *Own test:* rotate a sideways scan.

**Done when:** all five sub-blocks are closed.

---

### Block 19 — Scan tools

**Needs before starting:** Block 18 closed. Each tool is a sub-block (13.T). Each also turns on its camera mode (Block 2) where it has one.

**Designs:** 08 boards 6–11; the camera modes on 02 Camera boards 9–12.

- **19.1 To text.** Camera mode "To Text": photograph, read, open the Text view directly (a `TEXT` document). *Own test:* photograph a paragraph and copy its text.
- **19.2 QR code.** Camera mode "QR Code" and "from a picture": decode with ZXing (both versions). Port `docs/reference/old-app/code/QrParser.kt` and its tests (only `http`, `https` and `www.` become links; others are text). Result screen with actions (open link only after a tap and with the full address shown; Wi-Fi join, call, email, SMS, map, add contact) and QR history. *Own test:* scan a website QR, a Wi-Fi QR and a QR from a screenshot; check the history.
- **19.3 ID card.** Camera mode "ID Card": front and back on one page at real card size (85.6 × 54 mm) on A4, auto-tagged "ID Card". *Own test:* scan both sides of a card and print-preview the page.
- **19.4 Book.** Camera mode "Book": one photo of an open book becomes two pages, split at the fold (found automatically, adjustable), with page curl reduced where possible. *Own test:* scan 3 spreads of a book; check the order and the split.
- **19.5 Collage.** Put 2, 4 or 6 pictures or pages on one page with layouts to choose from; also on the Document screen's bottom bar (now visible). *Own test:* make a 4-picture collage.

**Done when:** all five sub-blocks are closed.

---

### Block 20 — Translate (GitHub version)

**Delivers:** translate a document's read text into English, Arabic, Urdu or Kannada on the phone, for free. Each language is downloaded once (about 30 MB) from Google; after that it works offline and the text never leaves the phone. The result opens in the Text view.

**Needs before starting:** Block 19 closed.

**Designs:** Tools board 3 (Translate, first time: "Download Urdu?" CANCEL | DOWNLOAD); Settings board 8 (TRANSLATE: languages on this phone, Wi-Fi only); Text view boards for the result. 08 boards 12–14 (translate to, translating, the translation in the Text view).

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 08 boards 12–14 and section 17.14. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **Translator** behind the `Translator` interface (5.4): ML Kit on-device translation in the GitHub version; none in the F-Droid version (tile and settings hidden there). Source language from each page's `ocrLangs`, or detected.
   **Check:** unit tests with a fake translator for page splitting and joining; on the phone, a sample in each direction.
3. **Language packs.** First use of a language shows the download dialog (board 3); downloads respect "Only on Wi-Fi"; Settings lists downloaded languages with their sizes and lets the user remove them.
   **Check:** download, use offline (airplane mode), remove.
4. **Flow.** Tools › Translate (or the Text view's ⋮ › Translate): pick a document, choose the target language, translate page by page with progress, open the result in the Text view (a new `TEXT` document linked to the original) with COPY ALL · SHARE · SAVE AS. Translation goes through English between non-English languages; say so in the result header.
   **Check:** a 5-page Urdu document translates to English; the original is unchanged.
5. **Finish** (0.4).

**Owner test:**

1. Tools › Translate. Pick an Urdu or Arabic document, choose English. Does it ask to download the language? Download on Wi-Fi.
2. Is the English readable? Save it as .docx.
3. Turn on airplane mode and translate another document: it must still work.
4. In Settings › Online & updates, remove a language.

**Done when:** the owner's test passes.

---

### Block 21 — Convert to PDF

**Needs before starting:** Block 20 closed. Each tool is a sub-block (13.T). Office files are read with our own parsers (no Apache POI), following S2–S4.

**Designs:** 08 boards 15–17.

- **21.1 Pictures to PDF.** Pick pictures (photo picker), order them, choose page size and margins; each picture becomes a page (and is read for text if reading is on). *Own test:* 6 photos into one PDF.
- **21.2 Word to PDF.** Port `docs/reference/old-app/code/DocxToHtml.kt` and its tests, adding S2 and S3 (refuse `<!DOCTYPE`, size limits). HTML → PDF through Android's print system in an off-screen web view with JavaScript off (S4). Supports paragraphs, headings, bold/italic/underline, lists, tables, images, right-to-left paragraphs. *Own test:* convert one of your Word files, including one with Arabic or Urdu.
- **21.3 Excel to PDF.** Port `docs/reference/old-app/code/XlsxToHtml.kt` (same safeguards): each sheet as a table, landscape when wide. *Own test:* a spreadsheet with two sheets.
- **21.4 PowerPoint to PDF.** New reader for `.pptx`: each slide's text boxes, pictures and simple shapes placed on a page. Say honestly in the tool's screen that complex animations and effects are not kept. *Own test:* a 10-slide presentation.
- **21.5 Web page to PDF.** Type an address (http/https only); load in a web view with JavaScript on, file access off (S4); PDF through the print system. *Own test:* save a news article as a PDF.

**Done when:** all five sub-blocks are closed.

---

### Block 22 — Convert from PDF

**Needs before starting:** Block 21 closed. Each tool is a sub-block (13.T). For scanned pages, the text comes from the read text (Block 8); for text PDFs, from the PDF's own text.

**Designs:** 08 boards 18–23.

- **22.1 PDF to JPG.** Each page as a JPEG at a chosen quality, saved to the gallery or shared. *Own test:* export 3 pages to the gallery.
- **22.2 PDF to Markdown.** Text with headings (from font size or layout), lists and paragraphs. *Own test:* open the .md in a notes app.
- **22.3 PDF to Word.** A `.docx` written by our own code: paragraphs, headings, simple tables, right-to-left text; an option to place each page's picture behind the text for scanned pages. *Own test:* convert a scanned letter and a text PDF; edit both in Word or Google Docs.
- **22.4 PDF to Excel.** Tables found from text positions (text PDFs) or word boxes (scanned pages), each table on its own sheet. Test on the owner's real documents first; if quality isn't good enough, tell the owner before building the screen. *Own test:* a bank statement or price list.
- **22.5 PDF to PowerPoint.** One slide per page, page picture full-slide, with optional editable text boxes. *Own test:* open in PowerPoint or Google Slides.
- **22.6 PDF to PDF/A.** PDF/A-2b: fonts embedded, sRGB output intent, XMP metadata, no encryption. Check every result with veraPDF in CI on sample files. *Own test:* convert a document; the builder confirms the veraPDF report.

**Done when:** all six sub-blocks are closed.

---

### Block 23 — Edit tools

**Needs before starting:** Block 22 closed. Each tool is a sub-block (13.T). ("Edit PDF" is the page editor from Block 15.)

**Designs:** 08 boards 24–27.

- **23.1 Page numbers.** Position (6 places), format ("1", "Page 1 of 9"), start number, font size, pages to skip; Arabic-Indic digits as an option. *Own test:* number a 9-page document from page 2.
- **23.2 Watermark.** The editor's watermark (15.6) as a tool for several documents or phone PDFs at once: text or picture, strength, diagonal or straight. *Own test:* watermark two PDFs with "COPY".
- **23.3 Crop pages.** Crop margins of all or chosen pages (phone PDFs: crop box, no re-encoding). *Own test:* remove wide margins from a PDF.
- **23.4 Forms.** Fill a PDF's form fields (text, tick boxes, choices) with PdfBox; option to flatten when saving. *Own test:* fill a sample government-style form.

**Done when:** all four sub-blocks are closed.

---

### Block 24 — Optimize tools

**Needs before starting:** Block 23 closed. Each tool is a sub-block (13.T).

**Designs:** 08 boards 28–31.

- **24.1 Compress.** Presets "Smallest", "Balanced", "Under 5 MB (for email)", "Under 2 MB": re-encode page images at lower quality or resolution until the target is met; show before → after sizes. *Own test:* make a 20 MB PDF fit under 5 MB and check it's still readable.
- **24.2 Repair.** Open a damaged PDF with the lenient reader, rebuild its structure and save a clean copy; report what could not be recovered. *Own test:* repair the damaged test file the builder sends.
- **24.3 Make searchable.** Read the text of a phone PDF made of pictures and add the invisible text layer (Block 8 method). *Own test:* make a scanned PDF from another app searchable, then search it in another app.

**Done when:** all three sub-blocks are closed.

---

### Block 25 — Security tools

**Needs before starting:** Block 24 closed. Each tool is a sub-block (13.T).

**Designs:** 08 boards 32–36; Sign uses page editor boards 5–6.

- **25.1 Sign.** Sign a phone PDF using the page editor's Sign tool (15.3) without importing it first; saves a signed copy. *Own test:* sign a PDF from Downloads.
- **25.2 Protect.** Password-protect a PDF with AES-256 (PdfBox), with options to block printing or copying. The password is typed by the user and never stored. *Own test:* protect a PDF and open it in another app with the password.
- **25.3 Unlock.** Remove a password the user knows. *Own test:* unlock the PDF from 25.2.
- **25.4 Redact.** Draw black boxes over text or pictures; **truly remove** what is underneath: for scanned pages, burn the box into the image and delete the covered words from the read text; for text PDFs, rasterise the redacted pages so nothing can be copied back. Warn clearly that this is permanent and works on a copy. *Own test:* redact an account number, then try to search and copy it in another app: it must be gone.
- **25.5 Compare.** Two documents side by side: text differences highlighted (added, removed, changed) page by page, with a list of changes. *Own test:* compare two versions of a contract.

**Done when:** all five sub-blocks are closed.

---

### Block 26 — Copy to Google Drive (GitHub version)

**Delivers:** after each automatic backup, the backup file is also uploaded to an "SMscanner" folder in the user's own Google Drive (Wi-Fi only by default, keeping the last 3). SMscanner can only see files it made there.

**Needs before starting:** Block 25 closed.

**Designs:** Settings board 7 (GOOGLE DRIVE: Copy to Google Drive switch, Google account, Upload) and board 8 (BACKUP row). 07 boards 34–35 (Copy to Google Drive explanation, stop copying); the sign-in itself is Google's own screens.

**Owner items** (the builder gives exact, current click-by-click steps, because Google's console changes):

- **O26.1** Turn on GitHub Pages for the repository so `PRIVACY.md` and a short homepage have public web addresses (Google requires both).
- **O26.2** In Google Cloud Console (free), with your Google account: create a project "SMscanner"; enable the Google Drive API; set up the OAuth consent screen (External; app name SMscanner; your support email; the homepage and privacy policy addresses; scope `drive.file` only); create an **Android** OAuth client with the package name and the SHA-1 fingerprint of the release key (and one for the debug key for testing). The builder never needs your Google password.
- **O26.3** Publish the consent screen ("In production"). `drive.file` is in Google's non-sensitive group, so it should not need Google's security review; Google may ask to verify the app name and logo. Check the current rules at this step.

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 07 boards 34–35 and section 17.13. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **Authorization** behind `DriveCopy` (5.4) with Google Identity Services, asking only for `drive.file` (S10). Google Play services keeps the sign-in; we store only the account's display name for the Settings row.
   **Check:** the consent screen shows only "See, edit, create and delete only the specific Google Drive files you use with this app".
3. **Upload** (`DriveCopyWorker`): after a successful automatic backup, a resumable upload over HTTPS into the "SMscanner" folder (created by the app), Wi-Fi only when set, keeping the last 3 of our own files. Failures retry later and show the Home banner after 3 failures.
   **Check:** upload of a 500 MB backup survives a network drop.
4. **Restore from Drive** works through "Restore from a backup file" (Android's file picker shows Drive); no extra code path.
   **Check:** restore a Drive copy on a second phone or after reinstalling.
5. **Stop copying:** switch off → stop uploads and revoke access.
   **Check:** after revoking, the app no longer has access (Google account › Security › third-party access no longer lists it).
6. **Security review** (S15) → `docs/security/block-26.md`.
7. **Finish** (0.4).

**Owner test:**

1. Settings › Backup & restore › Copy to Google Drive: turn it on and sign in. Read Google's permission screen: it should only mention files SMscanner makes.
2. Run an automatic backup (the builder says how). Open Google Drive: is there an "SMscanner" folder with the backup?
3. Turn copying off. Check that SMscanner's access is gone in your Google account.

**Done when:** the owner's test passes and the security review is closed.

---

### Block 27 — Workflows

**Delivers:** saved chains of tools that run with one tap, with four ready-made workflows plus "make your own" (at most about 5 steps), run only when tapped (no timers or watched folders), free in both versions (D22).

**Needs before starting:** Block 26 closed.

**Designs:** 08 boards 37–43 (workflows, edit, add a step, step options, running, done, a step couldn't finish).

**Steps:**

0. **Start the block** (0.3).
1. **Read the boards and their notes:** 08 boards 37–43 and section 17.14. Put every element and behaviour into the block's checklist in PROGRESS.md.
   **Check:** every note for these boards is in the checklist.
2. **Model:** a workflow is a name and an ordered list of steps; each step is a tool ID plus that tool's options (JSON in `workflows.stepsJson`). Every tool exposes a small "run with these options on this document" entry point, the same one its screen uses.
   **Check:** unit tests: build, save, reload, run a 3-step chain on a sample document.
3. **Ready-made workflows** (owner may change them at step 1):
   - **Email-ready:** Make searchable → Compress (under 5 MB).
   - **Office copy:** Page numbers → Watermark "COPY" → Protect with password.
   - **Receipt:** Magic Color → Make searchable → tag "Receipts" → name "Receipt dd-MM-yyyy".
   - **Read in English** (GitHub version): To text → Translate to English → save as .docx.
   **Check:** each runs end to end on a sample.
4. **Make your own:** pick steps from the built tools, set each tool's options once, reorder, name, save; edit and delete later.
5. **Run:** pick one or more documents, run every step in order with progress and CANCEL; the result is a new document (originals kept). If a step fails, stop and say which step and why.
   **Check:** cancel mid-chain leaves no partial files; a failing step is reported clearly.
6. **Finish** (0.4).

**Owner test:**

1. Run "Email-ready" on a big scan. Is the result under 5 MB and searchable?
2. Make your own workflow with 3 steps, save it, run it on two documents.
3. Edit it (add a step), then delete it.

**Done when:** the owner's test passes.

---

### Block 28 — Version 1.0

**Delivers:** SMscanner 1.0.0, tested end to end on the owner's phone and on a cheap Android phone, with budgets met, a final security review, and the F-Droid listing updated.

**Needs before starting:** Block 27 closed.

**Owner items:** **O28.1** A cheap Android phone (3 GB of memory or less) to test on: your own, a family member's, or a second-hand one.

**Steps:**

0. **Start the block** (0.3).
1. **Full test list.** Combine every block's Owner test into one numbered list grouped by area, in plain English, in `docs/TEST-1.0.md`.
2. **Budgets** (11.6) measured on both phones; fix misses or get the owner's decision.
3. **Big-library test:** 300 documents, one with 150 pages: scrolling, search, backup, restore, merge.
4. **Accessibility pass:** TalkBack labels on every button, touch targets at least 48 dp, text readable at the largest font size, contrast AA in both themes.
5. **Final security review** (S15) of the whole app → `docs/security/1.0.md`; fix every finding.
6. **Release 1.0.0** on GitHub (normal release) and update the F-Droid metadata and changelog.
7. **Finish** (0.4) with the 1.0 release candidate first (`1.0.0-beta.N`), then the release after the owner's OK.

**Owner test:** the whole of `docs/TEST-1.0.md`, first on your own phone, then the main parts on the cheap phone.

**Done when:** the owner says SMscanner 1.0 is ready.

---

## 14. Reusing pieces of the old app

Copies of every piece worth reusing are in this repository under [`docs/reference/old-app/`](reference/old-app/README.md) (from the old Abdul's Scanner app, version 1.0.5), so the old repository is never needed. Bring over only these pieces, with their tests, and adapt names to SMscanner:

| Piece | Copy in this repository (`docs/reference/old-app/`) | Use in | Notes |
| --- | --- | --- | --- |
| 7 filters | `code/Filters.kt` (+ `code/PageEntity.kt` for the enum), `tests/FiltersTest.kt`, `tests/FiltersGoldenTest.kt`, `filters/` (Python reference and golden images) | Block 5 | `ENHANCED` becomes `MAGIC_COLOR` |
| Search normaliser | `code/SearchNormalizer.kt`, `tests/SearchNormalizerTest.kt` | Block 8 | Arabic/Urdu letter forms |
| QR parser | `code/QrParser.kt` (+ `code/QrHistoryEntity.kt` for the enum), `tests/QrParserTest.kt` | Block 19.2 | Only http, https and www become links |
| Word and Excel readers | `code/DocxToHtml.kt`, `code/XlsxToHtml.kt`, `code/HtmlPrinter.kt`, `tests/DocxToHtmlTest.kt`, `tests/XlsxToHtmlTest.kt` | Block 21 | Add S2 and S3: refuse `<!DOCTYPE`, cap sizes (they had neither) |
| Backup format v1 (old) | `code/BackupDtos.kt`, `docs/old-backup-format-v1.md` | Block 10 | Read old backups with a **new** reader. The old reader trusted IDs from the file and must not be copied |
| Page-edge test photos | `detect-tests/` (7 photos + `expected.json`), `tests/PageDetectorGoldenTest.kt` | Block 3 | Benchmark set |
| Capture guidance | `guidance/reference_guidance.py` | Block 2 | Port as Kotlin with its tests |
| Camera reference | `docs/CAMERA-ADDON.md`, `docs/FIXES-2.md` | Blocks 2, 13 | Behaviour reference only |

**Do not bring over:** the hand-tuned OpenCV page detector, the 1,500-line camera screen, the PaddleOCR stub (it secretly called Tesseract), the five separate save paths, the PIN code without lock-out, the backup reader.

**Lessons from the old app** (each is prevented by a rule in this spec): fingerprint never worked (`MainActivity` wasn't a `FragmentActivity`); duplicate search rows; locked documents visible in search; renames not updating search; search race on fast typing; no PIN lock-out; unfinished scans in cache; swallowed cancellations; PDF rebuilt on every tap; `largeHeap`; HD on by default; a 338 MB APK; hard-coded strings; screens without ViewModels.

---

## 15. Open questions

| # | Question | Settle in |
| --- | --- | --- |
| Q1 | In OKEN, does "Continue" on the crop screen go to Review or back to the camera? | Block 4, step 1 |
| Q2 | Final application ID (`io.github.syedmsidsm.smscanner` proposed) | Block 0, step 1 |
| Q3 | Which engine reads each language (and is Urdu good enough)? | Block 1 |
| Q4 | Which page-edge finder? | Block 3 |
| Q5 | The full list of file types to open (about 31 in the wish list) | **Settled 29 Nov 2026:** PDF + raster images directly in Block 16; Office/Text/Web on import in Block 21; executables/archives/media refused |
| Q6 | PdfRenderer or MuPDF for viewing? | **Settled 29 Nov 2026:** Android `PdfRenderer` + bundled `PdfBox-Android` (0 MB extra APK, full password + text search + OCR fallback) |
| Q7 | Is PDF to Excel good enough on the owner's real documents? | Block 22.4 |
| Q8 | Approve the designs in 07 Everyday screens and 08 Tool screens (3.2) | **Settled 27 Nov 2026: approved** (D24) |

---

## 16. Glossary

- **Block / sub-block:** one piece of the plan, built, tested by the owner and closed before the next one starts.
- **Board:** one screen design on a design canvas.
- **Test version / pre-release:** an APK on GitHub marked "pre-release", for the owner and testers.
- **GitHub version / F-Droid version:** the two builds of the app (1.5), also called flavors.
- **OCR / reading text:** turning the picture of a page into text.
- **CER / WER:** character / word error rate: the share of characters / words read wrongly. Lower is better.
- **Text layer:** invisible text in a PDF that makes it searchable and copyable.
- **Signing key:** the file that proves updates come from us. Losing it means updates can't install over the app.
- **CI:** GitHub Actions, the robot that builds and tests every change.
- **FTS:** full-text search, the database index that finds words inside pages.
- **SAF:** Android's file and folder picker.

---

## 17. Behaviour notes from the designs

Every note from every design canvas, word for word, grouped by design (the same text is in each `docs/design/<folder>/README.md`). They are part of the design and part of this spec: build every behaviour they describe. Where a note and the rest of this spec disagree, the rest of this spec wins; tell the owner. Regenerate this section with `node docs/design/_export/make-spec-notes.cjs docs/SPEC.md` whenever a design changes.

### 17.1 01 Scan flow

Folder: [`docs/design/01-scan-flow/`](design/01-scan-flow/) · used in blocks 2–6. The whole page, in words:

**Decided**
- Crop screen: **only when unsure**. Changeable in the camera settings panel and in Settings: Only when unsure, After every photo (exactly OKEN), or Never.
- Camera: **our own camera**. Google's scanner stays available as a backup in Settings. The page detector is chosen by testing, before building on it.
- Auto-capture: **on, with a setting**. "Auto shutter" switch in the camera settings panel, as in OKEN, and the same switch in Settings › Scanning.

**The flow at a glance:** Tap Scan → Camera (page outline + hints) → Capture (auto shutter or button) → Sharp? (no: blurry warning, retake or keep) → Auto-crop + flatten (original photo kept) → Edges sure? (no: crop screen, 8 handles, Continue) → More pages? (yes: next photo, the camera stays open) → tap the thumbnail → Review & filters (name, 7 filters, Done) → in the background: upright, OCR, searchable PDF (while you keep using the app) → Document (Add · Share · Edit PDF). Every photo is checked and auto-cropped the moment it is taken, and the camera stays open for the next page.

**The one real difference from OKEN:** in a 3-page scan where the app is unsure about page 2, OKEN goes Camera, Crop, Review for every page and you tap Add to return to the camera. SMscanner keeps the camera open and opens the crop screen only for page 2. With the crop screen set to "After every photo", SMscanner behaves exactly like OKEN.

**Screen by screen (OKEN → SMscanner)**
1. Camera. OKEN: top bar Flash · HD (photo size) · Filter · Grid · Settings; a hint over the preview ("Searching doc…", "Please move closer"); mode slider Book · To Text · Docs · ID Card · QR Code; bottom ✕ close · shutter · Import · Import Files; portrait only. SMscanner: same layout and controls; adds a live outline on the page and more hints (Hold still, Too dark, Glare); a ring fills around the shutter for about 0.8 s before auto-capture fires; Import picks photos, Import Files picks PDFs and image files.
2. Camera settings panel (gear). OKEN: four switches: Auto shutter · Auto crop images · Crop images after each scan · Mute mode. SMscanner: the same four rows, also in Settings › Scanning; "Crop images after each scan" becomes three choices (Only when unsure, the default · After every photo · Never); Auto shutter on by default.
3. Crop screen. OKEN: the whole photo with 8 handles (4 corners and the middle of each edge); a line explaining you can drag the handles now or use the crop tool later; bottom Auto Crop switch · Retake · Continue. SMscanner: same screen and buttons; adds a magnifier above your finger and handles that snap to a page edge; the outline turns red and Continue is disabled if the shape crosses itself; "Couldn't find the page edges" when no page was found. Opens when the app is unsure (default), after every photo, or never.
4. Camera after the first page. OKEN: the mode slider shrinks to the current mode only; left a back arrow; right the last page's thumbnail with a green count badge and ›, which opens Review. SMscanner: same; adds an amber dot on the thumbnail when a page needs a look (blurry, or a crop worth checking).
5. Review and filters. OKEN: back, the document name (tap to edit, e.g. "New Doc 11-10-2026 15.59"), Done; the page large with a delete button on its corner and a ‹ 1/3 › pager; "Apply to all pages" above 7 filters: No shadow (Beta) · Original · Lighten · Magic Color · Grayscale · B&W · Eco, Magic Color selected; bottom Retake · Add · Left (rotate) · Crop. SMscanner: same screen, same 7 filters in the same order, Magic Color by default; adds a one-tap name suggestion from the page once the text is read (such as "Electricity bill"); long-press to reorder pages; No shadow loses its Beta label once it passes our image tests.
6. Document. OKEN: back, name with a pencil, a select button; two-column page grid with 01, 02 badges and a dashed "Tap to add new pages" tile; bottom Add · Collage (paid) · Share · Edit PDF · More. SMscanner: same layout; Collage is free; adds text-reading progress ("Reading text, page 2 of 5") and the recognised text under More › Text; Share offers PDF, Word, TXT and JPG.
7. Page select. OKEN: "1 selected" with Select All / Deselect All, a tick on each page; bottom Share · Save to Gallery · Move · Delete · More (Copy, Collage). SMscanner: same; adds Undo after Delete.

**The five modes** (same as OKEN's slider, same order)
- Book: one photo of the open book. The app finds the spine, splits the spread into two pages and orders them left to right, or right to left for Arabic and Urdu books. The split line can be moved. Flattening curved text near the spine is a later improvement.
- To Text: the same capture, crop and Review steps. Done opens the recognised text (copy, share, edit) instead of the page grid. The document is still saved.
- Docs: the default: single pages, receipts, letters, multi-page documents.
- ID Card: a card-shaped frame with "Front" then "Back" prompts. Both sides on one A4 page at real card size, 85.6 × 54 mm, so it prints 1:1. Or two separate pages.
- QR Code: a square scanning frame; no photo is saved. The result opens straight away with the right actions (open link, join Wi-Fi, call, copy) and goes into QR history.

**After Done, in the background**
- Sideways or upside-down pages are turned upright using the direction of the text.
- The text is read (OCR) in your languages, set once in Settings: English, Arabic, Urdu and Kannada. Arabic and Urdu share an alphabet, so the list tells the app which models to use; any document can override it.
- A searchable PDF is built: the page picture plus an invisible text layer, so text can be selected, copied and found in any PDF app.
- The text goes into the app's search.
- A notification appears only if you have left the app and the work takes longer than about 10 s.

**When things go wrong**

| Situation | What happens |
| --- | --- |
| App closed or phone restarts mid-scan | Each page is saved to the app's own storage the moment it is taken. Next launch: "Continue your unfinished scan (3 pages)?" with Continue or Discard. |
| Back pressed in the camera with pages taken | "Discard 3 pages?" with Keep scanning or Discard. |
| No page in the photo | The photo is kept and the crop screen opens with the whole photo selected. |
| Dark room | The hint suggests the flash; the torch is in the flash menu. |
| Storage almost full | Under 200 MB free: a warning before scanning. Under 50 MB: scanning stops, with a note on how to free space. |
| Camera busy in another app | A message with Try again. |
| Very long document, 50+ pages | Pages are processed one at a time so memory use stays flat. |

**Still open:** where does OKEN's Continue go after cropping (section 15, Q1)?

### 17.2 Logo

Folder: [`docs/design/logo/`](design/logo/) · used in block 0.

**Boards:** A · Viewfinder; B · Page; C · Half scanned; Side by side; D1 · C + A, green corners; D2 · C + A, white corners

#### SMscanner logo · three concepts

**The three ideas**

A · Viewfinder: SM inside the green corner brackets the camera draws around a page, with a scan line running through. Links the icon to the camera screen.

B · Page: SM printed on a white page with a folded corner. The scan beam is part-way down; the lines below it are not scanned yet. A bright green tile that stands out on any wallpaper.

C · Half scanned: a big SM split by a scan line. Above the line the letters are solid green (scanned), below it only outlines (paper). Shows what the app does at a glance.

Fonts: A uses Roboto Black, the Android font of the Holo years; B and C use Montserrat ExtraBold. In the finished icon the letters become drawn shapes, so the app needs no font for it.

#### Merged: C inside A's corners

**The merge**

From C: the big SM cut by a glowing scan line, solid green above (scanned) and white outlines below (paper).

From A: the dark tile and the four viewfinder corners the camera draws around a page. The scan line now runs from corner to corner, as if the camera is reading the page.

D1 has green corners: one colour, very bold.
D2 has white corners: the green letters stand out more, and the corners read as the camera frame.

The corners stay inside the round-icon safe area, so nothing is cut off on phones with round icons.

### 17.3 Opening screen

Folder: [`docs/design/opening-screen/`](design/opening-screen/) · used in block 0.

**Boards:** Opening animation (loops here); Frame by frame; Welcome 1 · Scan any page; Welcome 2 · Reads the words; Welcome 3 · Kept on your phone

#### Opening screen · logo animation

**How the opening works**

- Every start: SMscanner black. The white corners close in (0.2 to 0.6 s), a green scan line sweeps down and turns the top of SM green (0.6 to 1.4 s), then the name fades in (1.4 to 1.8 s). Home opens as soon as the app is ready; the animation never keeps you waiting.
- On Android 12 and later this runs on the system start-up screen, which allows an animated icon of about 1 second, so the corners and the sweep fit there; the name fades in on SMscanner's own first frame.
- If the phone's Remove animations setting is on, the finished logo shows straight away.
- The canvas plays it on a loop so you can watch it; the app plays it once.

#### First-run welcome

**First-run welcome**

- Shown once, after the opening animation, the first time SMscanner is opened. SKIP goes straight to Home; the pages can be seen again from Settings › About.
- Swipe or tap NEXT to move between the three pages; the dots show where you are.
- Page 3: "Tell me when a new version is out" is ticked by default. GET STARTED then asks Android for notification permission (Android 13 and later). If you say no, SMscanner shows a small update banner on Home instead.
- The camera permission is not asked here. It is asked the first time you tap the camera button.

### 17.4 02 Camera

Folder: [`docs/design/02-camera/`](design/02-camera/) · used in blocks 2, 3, 19.

**Boards:** 1 · Searching for a page; 2 · Move closer; 3 · Hold still, auto-capture; 4 · After the first pages; 5 · Flash menu; 6 · Photo size menu; 7 · Filter panel; 8 · Settings panel, grid on; 9 · Book; 10 · To Text; 11 · ID Card; 12 · QR Code

#### Capture states

**Capture states**

- Searching for a page… : no page found for 4 frames in a row.
- Move closer : the page fills less than 25% of the frame. Move farther : more than 92%.
- Hold still… : page found, green outline drawn. After about 0.8 s steady (corners move less than 2%), the ring around the shutter fills and the photo is taken.
- After a photo, auto-capture waits 1.5 s and for the page to move or leave, so the same page is never taken twice.
- The shutter button always works. Hints still show when Auto shutter is off.
- The app stays portrait. When the phone is turned sideways, the icons, labels and hint turn to stay upright, as in OKEN.
- After the first photo the mode slider shows only the current mode, ✕ becomes a back arrow, and the right side shows the last page with a count. Tap it to open Review.

**Same as OKEN**

Top bar order, full-screen 3:4 preview, mode names and order, ✕ · shutter · Import · Import Files, the page count thumbnail, the four menus and their options, the 7 filters.

SMscanner adds
- A ring that fills around the shutter before auto-capture.
- More hints: Move farther, Hold still, Too dark, Glare.
- An amber dot on the thumbnail when a page needs a look.
- Crop screen as a 3-way choice instead of an on/off switch.

Own look
Icons, colours and wording are SMscanner's own, drawn to match OKEN's layout.

#### Top bar menus

**Top bar menus**

- Order, as in OKEN: Flash · Photo size (HD) · Filter · Grid · Settings.
- One menu open at a time. Tap its icon again, tap outside, or press Back to close it. The open menu's icon turns green.
- The live outline and auto-capture pause while a menu is open.
- Flash: Auto · On · Off · Torch. Torch keeps the light on while aiming and switches off when you leave the camera.
- Photo size: the phone's real 4:3 sizes of at least 1600 × 1200, largest first. The sizes drawn here are examples.
- Filter: the chosen filter is used for the next photos and becomes the default.
- Grid: 3 × 3 lines, remembered.
- Settings: the same switches as Settings → Scanning. Crop screen has three choices: Only when unsure · After every photo · Never.

#### Camera modes

**Modes, same names and order as OKEN**

- Swipe the slider or tap a name; the chosen mode sits in the middle in green.
- Book: put the spine on the dashed line. Each photo becomes two pages, A then B (B then A for right-to-left books).
- To Text: the same capture. Done opens the recognised text instead of the page grid.
- ID Card: front, then back. Both sides go on one A4 page at 85.6 × 54 mm.
- QR Code: scans by itself, so there is no shutter. Import reads a QR code from a photo. Turn light on helps in the dark.

### 17.5 03 Crop

Folder: [`docs/design/03-crop/`](design/03-crop/) · used in block 4.

**Boards:** 1 · Opened because the edges were unclear; 2 · Dragging a corner, magnifier; 3 · Auto Crop off, whole photo; 4 · No page found; 5 · Corners crossed; 6 · Back pressed

#### Adjusting the crop

**How the crop screen works**

- Opens after a photo only when the app is unsure of the page edges (default). Settings can make it open after every photo, as in OKEN, or never.
- The top message says why it opened. It fades after 3 s.
- 8 handles: 4 corners and the middle of each edge. A corner moves on its own; an edge handle moves that whole edge and keeps it parallel.
- While you drag, a magnifier shows the area under your finger at 2.6× with a crosshair, on the side of the screen away from your finger.
- Handles snap to a detected page edge when they come within about 12 px, and can't leave the photo.
- Auto Crop on: the detected corners. Off: the whole photo. Turning it back on returns to the detected corners.
- Retake: deletes this photo and goes back to the camera.
- Continue: keeps this crop and goes back to the camera for the next page. With "After every photo" it opens Review instead, as in OKEN (to be confirmed on your phone).
- The original photo is always kept, so the crop can be changed later in Review, even made bigger.

**Same as OKEN**

No title bar, the photo across the full width, 8 round handles on a green outline, the helper line with the crop-tool icon, and Auto Crop · Retake · Continue in one row.

SMscanner adds
- The reason the screen opened, at the top.
- The magnifier and snapping while you drag.
- Red outline and a disabled Continue when corners cross.
- A Discard check on Back.

Own look
Icons, colours and wording are SMscanner's own.

#### When something is wrong

**When something is wrong**

- No page found: the corners start at the photo's corners and the message says so. You drag them onto the page, or keep the whole photo.
- Corners crossing: the outline and handles turn red and Continue is disabled until the shape is fixed.
- Back: asks "Discard this photo?" so a photo is never lost by accident. Pages already taken stay in the scan.

### 17.6 04 Review & filters

Folder: [`docs/design/04-review/`](design/04-review/) · used in block 5.

**Boards:** 1 · Review, page 1 of 3; 2 · Name from the page; 3 · B&W applied to all pages; 4 · Blurry page warning; 5 · Page deleted, Undo; 6 · Arrange pages

#### Review and filters

**How Review works**

- Opens when you tap the page thumbnail in the camera, or after Continue when the crop screen is set to "After every photo".
- Swipe left or right, or tap ‹ ›, to move between pages.
- The name at the top starts as "New Doc 27-11-2026 14.05", as in OKEN. Tap it to type a new one.
- Once page 1's text is read (usually a second or two), a name from the page is offered. Use applies it; ✕ hides it. If the text comes later, the offer shows on the document instead.
- Filters: the 7 from OKEN, in OKEN's order, each showing this page. Magic Color is the default. A filter changes this page only, unless Apply to all pages is on.
- Retake: replaces this page with a new photo. Add: back to the camera, same scan. Left: turns the page 90° left. Crop: opens the crop screen for this page, with the original photo, so the crop can even be made bigger.
- Done saves and opens the document (in To Text mode, the text). Text reading and the searchable PDF finish in the background.
- Back returns to the camera with every page kept.

**Same as OKEN**

Back, the editable name and Done at the top; the page with a bin on its corner; ‹ 1/3 ›; Apply to all pages; the 7-filter strip with Beta on No shadow and the chosen filter in green; Retake · Add · Left · Crop.

SMscanner adds
- A name offered from the page text.
- The blurry-page warning.
- Undo after deleting a page.
- Arranging pages by long-press.

Look: Android 2012 (Holo)
Dark action bar with a thin Roboto Light name over a plain underline, a "✓ DONE" button set off by a divider, square Holo checkboxes, a Gmail-style Undo bar, capital-letter labels in the bottom bar, and SMscanner green (#33D69B) where Holo used blue.

#### Fixing pages

**Fixing pages**

- A page that looks blurry shows an amber warning with Retake and Keep. Keep hides it for that page.
- The bin on the page's corner deletes it. "Page 2 deleted · Undo" stays for 5 s.
- Long-press the page to arrange pages: drag a page to its new place, then Done.

### 17.7 05 Document

Folder: [`docs/design/05-document/`](design/05-document/) · used in blocks 6, 8.

**Boards:** 1 · Just saved, reading text; 2 · Share; 3 · More; 4 · Selecting pages; 5 · Selecting: More; 6 · Pages deleted, Undo

#### Document

**How the Document screen works**

- Opens after Done in Review. The scan is already saved. Reading the text and building the searchable PDF carry on in the background, shown in the bar at the top until they finish.
- Tap a page to open it full screen. Long-press a page to start selecting.
- The pencil renames the document. The button at the top right starts selecting pages.
- The dashed tile adds pages: the camera opens and new pages go at the end.
- Add: same as the dashed tile. Collage: put 2 to 4 pages on one A4 page (free). Share: PDF, Word, Text, Pictures or one long image. Edit PDF: the page editor (crop, rotate, filters, signature, watermark). More: everything else.
- Word and Text use the recognised text. If reading isn't finished yet, sharing them waits and shows progress.
- File sizes in the Share dialog are examples; the real ones are measured.

**Same as OKEN**

The name with a pencil and a select button at the top; the 2-column page grid with 01, 02 badges and the dashed "Tap to add new pages" tile; Add · Collage · Share · Edit PDF · More; select mode with Share · Save to Gallery · Move · Delete · More (Copy, Collage).

SMscanner adds
- Text-reading progress at the top.
- Word and Text in Share, Text in More.
- Undo after deleting pages.
- Collage is free, with no premium badge.

Look: Android 2012 (Holo)
Dark action bar with a thin Roboto Light title; a slim green progress line while text is read; Share as a Holo dialog with a green title and line and CANCEL at the bottom; square pop-up menus with dividers; square Holo checkboxes; a green line under the select bar; capital-letter labels in the bottom bar; a Gmail-style Undo bar. SMscanner green (#33D69B) where Holo used blue.

#### Selecting pages

**Selecting pages**

- The top shows how many are selected, with Select All or Deselect All.
- Share, Save to Gallery, Move (to another document or a new one), Delete, and More: Copy, Collage.
- Delete shows "2 pages deleted · Undo" for 5 s. Deleting every page moves the whole document to the recycle bin instead.
- The back arrow, or the phone's Back, leaves select mode.

### 17.8 06 Home

Folder: [`docs/design/06-home/`](design/06-home/) · used in blocks 7, 9, 13.

**Boards:** 1 · Home, list; 2 · Home, grid; 3 · Search inside pages; 4 · Selecting documents; 5 · First launch; 6 · New screenshot offered; 7 · Light mode; 8 · Earlier option: 2015 look

#### Home · 2012 Holo look

**How Home works**

- Top: Settings, the app name, Search, as in OKEN.
- "All docs (7) ▾" opens the filter: All docs, Ungrouped, each tag with its count, Manage tags. Beside it: sort (Last changed, Date created, Name), list or grid, and select.
- Each row: the first page, the name, date and page count, its tag, and ⋮ (Rename, Tags, Share, Lock, Move to recycle bin). Tap opens the document; long-press starts selecting.
- Names in Arabic, Urdu and Kannada show in their own script and direction.
- A locked document shows a blurred page with a lock and asks for your PIN.
- Search looks in names and in the text read from every page, in all four languages, and shows the words where they were found.
- Select: Tags · Share · Merge · Lock · Delete.
- The green camera button opens the camera in Docs mode. Tools holds the PDF and conversion tools.
- After you take a screenshot, the New screenshot card offers to scan it. Settings › Camera & scanning › Offer new screenshots turns it off.

**Same as OKEN**

Settings · name · search on top; the filter row with sort, grid and select; rows with first page, date, pages, tag and ⋮; Docs · camera button · Tools at the bottom; the New screenshot card above the camera button.

SMscanner adds
- Search inside the text of every page, with the found words shown.
- Names in four scripts.
- No premium banner and no sign-in bar.

Where the layout comes from
The owner's OKEN screenshots don't include OKEN's Home, so this follows the old repo's OKEN-based Home design.

#### First launch, screenshot card, light mode, 2015 option

**The look: Android 2012 (Holo), chosen**

Artboards 1 to 6. Black background; a dark action bar with the app icon and a thin Roboto Light title; a green capital-letter section header with a line under it; thin dark dividers; square-cornered grey tags; capital-letter tabs with a green underline; a green line under the select bar. Noto fonts for Arabic, Urdu and Kannada.

The green is SMscanner's own (#33D69B), used where Holo used its blue.

Artboard 7 is light mode (Settings › Theme: Dark, Light or Same as phone). Same layout as Holo Light: light grey background, dark text, a light action bar. Green text and lines use the deeper green #0F7A55, because the bright green is too faint on a light background. Dark stays the default.

Artboard 8 keeps the earlier 2015 option for reference.

Review and Document now follow this look too; the camera and crop screens stay black.

### 17.9 Text view

Folder: [`docs/design/text-view/`](design/text-view/) · used in blocks 8, 20.

**Boards:** 1 · Text, words to check underlined; 2 · Still reading; 3 · Fixing an uncertain word; 4 · Find in text; 5 · Arabic, right to left; 6 · Urdu and Kannada pages; 7 · Save as

#### Text view

**How the Text view works**

- Opens from To Text mode (after Done) or Document › More › Text.
- Each page's text sits under a green PAGE header. The small page button shows that page's picture, to compare.
- Tap anywhere to edit. Corrections save to the document as you type and update search; the page picture never changes.
- Words the reader wasn't sure about get a dotted amber underline, and the line at the top counts them. Tap one for choices: the suggested fix, keep it, or edit it.
- READ IN picks the languages. Auto uses the ones set in Settings. Changing it reads the pages again.
- Find (magnifier) highlights every match and steps through them.
- Bottom: COPY ALL, SHARE (as text), SAVE AS (.txt or Word).
- While pages are still being read, finished pages show at once and the rest fill in. CANCEL stops reading.

#### Other scripts and saving

**Scripts**

- Each page is laid out in its own direction: Arabic and Urdu right to left, English and Kannada left to right. A Latin line inside an Arabic page (like "Bill No. 5530") keeps its own direction.
- Fonts: Noto Naskh Arabic for Arabic, Noto Nastaliq Urdu for Urdu (it needs taller lines), Noto Sans Kannada for Kannada.
- Arabic-Indic digits such as ٥٥٣٠ stay as printed; search finds them when you type 5530 too.
- Save as Word keeps page breaks and each page's direction.

### 17.10 Settings

Folder: [`docs/design/settings/`](design/settings/) · used in blocks 9–13, 26.

**Boards:** 1 · Settings; 2 · Camera & scanning; 3 · When to show the crop screen; 4 · Text recognition; 5 · Names & PDF; 6 · App lock; 7 · Backup & restore; 8 · Online & updates; 9 · A new version is out; 10 · Dark or light

#### Settings

**How Settings works**

- Opens from the gear at the top left of Home.
- Holo preference screens: green section headers, each setting's current value under its name, square tick boxes. ON/OFF switches only for whole features (reading text, app lock, Google Drive copy).
- Changes save at once. There is no Save button.
- Auto shutter here and the switch in the camera panel are the same setting.
- Crop screen has three choices. The default is only when unsure.
- Scanner: Google's scanner is offered only on phones that have Google Play services.
- The four languages are built into the app, so nothing is downloaded. Fewer ticked languages read faster. Unticking one keeps the text already read.

#### Documents, privacy, updates and theme

**Privacy, backup, updates and theme**

- App lock: after 5 wrong PINs the app waits 30 seconds, doubling each time. Fingerprint uses Android's own fingerprint prompt. Locked documents never show in search.
- Recovery code: shown once when the PIN is set, for when the PIN is forgotten.
- Backup is one .smbackup file holding the pages, their text and the documents list. Restore only adds; nothing on the phone is deleted.
- Back up now opens Android's save screen, so the file can go to the phone, an SD card or Google Drive. Restore can open a file from any of them. Neither needs a sign-in inside SMscanner.
- Copy to Google Drive (off until you turn it on): sign in with Google once, then each automatic backup is uploaded to an SMscanner folder in your Drive, on Wi-Fi only by default, keeping the last 3. SMscanner asks Google only for the files it made itself, so it can't see anything else in your Drive. It uses the internet, so it is also listed in Online & updates.
- Theme: Dark (the default), Light, or Same as phone. The camera and crop screens stay black, and scanned pages stay white, in every theme.
- Online & updates is the one screen for everything that uses the internet. The update check follows the tick on the last welcome page and only reads the newest release on GitHub.
- Translate runs on the phone. Each language downloads once from Google (about 30 MB), then translating works offline and the text never leaves the phone. Downloaded languages are listed here and can be removed. GitHub version only: F-Droid doesn't allow Google's translator. There is no AI summary.
- New version: a phone notification opens this dialog. DOWNLOAD gets the APK from the GitHub release and hands it to Android's installer, which asks once to allow installs from SMscanner.

### 17.11 Tools

Folder: [`docs/design/tools/`](design/tools/) · used in blocks 17–27.

**Boards:** 1 · Tools tab; 2 · Finding a tool; 3 · Translate, first time; 4 · The whole list, scrolled; 5 · Where the files come from; 6 · Choosing documents; 7 · Merge: order and name; 8 · Working; 9 · Done

#### Tools

**How the Tools tab works**

- Same top bar as Home (Settings, SMscanner, search) and the same bottom bar, with TOOLS lit.
- OKEN's layout: sections of square tiles, four across. Sections: Scan, Convert to PDF, Convert from PDF, Organize, Edit, Optimize, Security, Automate.
- Repeats in the wish list are merged. JPG to PDF and Import files are one tool, Pictures to PDF. Remove pages and Extract pages open the same page grid as Organize pages, with a different button.
- Convert tiles show the file type on the page icon.
- Translate sits next to To text. Pick a document and the language to translate into; the translation opens in the Text view, where it can be copied, shared or saved. It runs on the phone: each language is downloaded once from Google (about 30 MB), then it works offline and the text never leaves the phone. It translates through English, so Arabic to Urdu goes Arabic → English → Urdu. GitHub version only, because F-Droid doesn't allow Google's translator.
- There is no AI summary.
- A tile appears only once its tool is built. No "coming soon" tiles.
- Search matches names and other words people use: jpg, image, combine, password, smaller, ocr.

#### Using a tool, with Merge as the example

**Every file tool works the same way**

1. Where the files come from: documents in SMscanner, or PDF files on the phone. Camera tools (ID card, Book, QR code) skip this.
2. Pick the files. The order you tap them is the merge order, shown on each picture.
3. The tool's own screen: only the choices that tool needs, and one button at the bottom saying what will happen.
4. A progress box with CANCEL. Long jobs keep going if you leave the app, with a notification.
5. Done. The result is a new document in Docs, and the originals stay unless you untick it. Results made from phone files are saved in Documents/SMscanner, with a button to add them to SMscanner.

Password-protected PDFs ask for their password first.

### 17.12 Page editor (Edit PDF)

Folder: [`docs/design/page-editor/`](design/page-editor/) · used in block 15.

**Boards:** 1 · Edit PDF; 2 · Filter; 3 · Adjust; 4 · Pages: order, rotate, delete; 5 · Placing a signature; 6 · Drawing a new signature; 7 · Adding text; 8 · Highlighter and pen; 9 · Watermark

#### Page editor (Edit PDF)

**How the page editor works**

- Opens from Edit PDF on the Document screen, or from Tools › Edit PDF after picking a document or a PDF file.
- Like OKEN's, it edits pages as pictures with marks on top. It doesn't retype the PDF's own text.
- Swipe, or ‹ ›, for other pages. Changes save as you go; ↶ undoes one step at a time.
- The tool strip scrolls sideways: Crop, Rotate, Filter, Adjust, Sign, Text, Draw, Watermark, Pages, Retake.
- Crop opens the crop screen on the original photo, so a page can always be cropped again. Rotate turns it 90° each tap. Retake opens the camera for this one page and keeps its filter.
- A tool with choices opens a panel above the strip, and the top bar becomes ✕ CANCEL | ✓ DONE.
- The original photo is never changed. Marks (signatures, text, drawings, watermarks) stay separate: tap one later to move, change or delete it.

#### Signing and marking up

**Signing and marks**

- Signatures are drawn once and kept on the phone, up to 5. Black or blue ink; the paper around them is see-through.
- Boards 5 to 9 show one page being marked up step by step, so earlier marks stay on it.
- Text boxes take English, Arabic, Urdu or Kannada, with the right font and direction. "White box behind" only covers what's under it. To remove something for real, use Redact in Tools.
- Draw: pen, highlighter (see-through) and an eraser that only removes drawn strokes.
- Watermark: text, see-through, diagonal or straight, on this page or all pages.
- Pages: drag to reorder; select pages to rotate, duplicate, move to a new document or delete (with UNDO).
- Shared PDFs and pictures include the marks. Search still uses the page's own text.

### 17.13 07 Everyday screens

Folder: [`docs/design/07-everyday/`](design/07-everyday/) · used in blocks 0, 2, 6, 7, 10–13, 16, 26.

**Boards:** 1 · Home: filter menu; 2 · Home: sort menu; 3 · Home: a document’s ⋮ menu; 4 · Rename; 5 · Tags for one document; 6 · Manage tags (⋮ open); 7 · Recycle bin; 8 · Empty the bin?; 9 · Page viewer; 10 · Move pages to…; 11 · Crash report (opt-in); 12 · Camera access is off; 13 · Unfinished scan; 14 · Screenshot card: asking once; 15 · Phone almost full; 16 · Leaving the camera with pages; 17 · Backing up; 18 · Backup password; 19 · Backup saved; 20 · Restore this backup?; 21 · Wrong backup password; 22 · Restored; 23 · Automatic backup; 24 · Automatic backup failed; 25 · Lock screen; 26 · Too many wrong PINs; 27 · Set a PIN; 28 · PINs didn’t match; 29 · Recovery code; 30 · Forgot PIN; 31 · Downloading an update; 32 · Update couldn’t be checked; 33 · Allow updates once; 34 · Copy to Google Drive; 35 · Stop copying to Drive; 36 · File opened from another app; 37 · Find in the file; 38 · PDF with a password; 39 · File couldn’t be opened; 40 · Added to Docs

#### Home and documents (blocks 6 and 7)

**Home menus and dialogs**

- Filter (tap "ALL DOCS (8) ▾"): All docs, Ungrouped (no tags), then every tag A to Z with its count, then Manage tags. The chosen one has the green tick and is remembered. Counts never include documents in the recycle bin.
- Sort (sort icon): Last changed (default), Date created, Name A to Z. Remembered.
- ⋮ on a row: Rename, Tags, Share, Lock (Unlock on a locked one; only once App lock is set up, otherwise it opens App lock set-up), Move to recycle bin (shows "Moved to recycle bin · UNDO" for 5 s).
- Rename: the whole name is selected, so typing replaces it. RENAME is off while the name is empty. Names can be up to 120 characters in any script; the search index and the Documents-folder copy follow at once.
- Tags: tick any number. "New tag…" adds a field; the new tag is ticked straight away. Tag names are unique, ignoring capital letters.
- All menus: Holo pop-up, square corners, closes on a tap outside or Back.

#### Tags, recycle bin, viewing and moving pages (blocks 6 and 7)

**Tags, recycle bin, pages**

- Manage tags (from the filter menu): every tag with its count. ⋮: Rename (same dialog as Rename) or Delete tag ("Delete the tag Bills? The 2 documents keep everything else." CANCEL | DELETE). NEW TAG adds one. The ID Card tag is added to ID-card scans automatically; if it is deleted, the next ID card scan creates it again.
- Recycle bin (Settings or the filter menu when it has documents): newest first, days left in amber when 3 or fewer. RESTORE puts it back exactly as it was, tags included. Long-press selects several (RESTORE · DELETE FOREVER). Tapping a document opens it read-only.
- EMPTY BIN asks first; "DELETE FOREVER" removes files and search rows at once. The daily clean-up does the same for documents past 30 days. Paths go through SafePaths only (SPEC S1).
- Page viewer (tap a page on the Document screen): black background, pinch or double-tap to zoom, swipe between pages. T shows that page's read text; Share sends this page as a picture or PDF; ⋮: Rotate, Retake, Edit, Delete page.
- Move (select pages › Move): to a new document or the end of another. The pages leave this document; Undo bar for 5 s.

#### Starting up, camera and storage (blocks 0, 2, 13)

**Safety dialogs**

- Crash report: shown once on the next start after a crash. SEND opens Android's share sheet with the report as plain text (nothing is sent by the app). NO deletes the report. Never shown twice for the same crash.
- Camera access: the first time, Android's own dialog asks. If refused, the camera shows this screen instead of the preview: OPEN SETTINGS opens SMscanner's Android settings; IMPORT FROM GALLERY still works without the camera. ✕ goes back.
- Unfinished scan: on start, if a scan session has photos that were never saved (app killed or phone restarted). CONTINUE opens the camera with them; DISCARD deletes the session folder.
- Screenshot card, asking once (block 13): the first time Home shows after that block, this card sits at the top of the list (not a blocking dialog). ALLOW asks Android for photo access; NO THANKS hides it for good. Settings › Camera & scanning › Offer new screenshots can turn it on later.
- Phone almost full: before saving a scan, backup or tool result. Under 200 MB: this warning, once a day. Under 50 MB: "Not enough space to save. Free up at least 50 MB and try again." with OK, and nothing is saved.
- Back in the camera with pages taken: KEEP SCANNING or DISCARD (deletes this scan's photos).

#### Backup and restore (block 10)

**Backup and restore flow**

- Back up now: if "Protect backups with a password" is ticked, the password dialog comes first (8+ characters; both fields must match; BACK UP stays off until they do; the eye shows the text). Then Android's save screen (name SMscanner-backup-yyyy-MM-dd.smbackup). Then progress with CANCEL (cancel deletes the half-made file), then "Backup saved" with size and place.
- Restore from a backup file: Android's file picker (phone, SD card or Drive). The file is checked first (SPEC S1, S2, S9). Then the summary. A protected backup asks for its password; a wrong one shows the red message and stays open. Then progress ("Restoring · 120 of 212 pages") and the result.
- Old Abdul's Scanner backups (.zip) restore the same way; the summary says "From Abdul's Scanner".
- Automatic backup screen (from the Automatic backup row): switch, folder (Android's folder picker, permission kept), day (radio dialog Monday…Sunday), keep last 3, status. Turning it on asks for notifications on Android 13+.
- Failed: a red banner on Home (FIX opens the folder picker) plus a notification. The banner disappears after the next good backup. Copy to Google Drive failures (block 26) use the same banner: "Copy to Google Drive failed. Tap to try again."

#### App lock (block 11)

**App lock**

- Lock screen: when the app opens, and after "Lock again after" away. Dots show how many digits were typed (4 to 8; the length is not revealed). The PIN is checked as soon as it is the right length. The fingerprint key opens Android's fingerprint prompt (also shown by itself when the screen appears, if fingerprint is on). Wrong PIN: the dots shake and clear.
- After 5 wrong PINs: "Too many wrong tries", a countdown, keypad dimmed; 30 s, doubling each time up to 1 hour; survives closing the app (SPEC S8).
- Set a PIN (turning on Lock SMscanner, or Change PIN): 4 to 8 digits, NEXT, then enter it again. No match: red message and start again. Weak PINs like 1111 or 1234 get "That PIN is easy to guess. Use it anyway?" USE IT | CHANGE.
- Recovery code: shown once right after the first PIN, 12 characters in 3 groups. DONE stays off until the box is ticked. Settings › App lock › Recovery code shows it again only after a fingerprint check.
- Forgot PIN: enter the recovery code, then set a new PIN. A wrong code counts toward the same wait as wrong PINs.
- Opening a locked document while the app is unlocked shows the same lock screen with the subtitle "Unlock Passport copy".

#### Updates and Google Drive (blocks 12 and 26)

**Updates (GitHub version) and Drive**

- After DOWNLOAD in the new-version dialog: progress with CANCEL. The download continues if the app is closed, with a notification. When done the file is checked (SPEC S6); if it passes, Android's installer opens.
- The first time, Android needs permission to install from SMscanner: the "Allow" dialog explains it, CONTINUE opens the Android setting.
- Any failed check: "This update couldn't be checked", the file is deleted. TRY AGAIN downloads again.
- Copy to Google Drive (switch in Backup & restore): this explanation, then SIGN IN opens Google's own account chooser and consent screen (Google's design, not ours). Back in SMscanner the switch is ON with the account shown.
- Turning the switch off: the Stop dialog. STOP signs out and revokes access; files already in Drive stay.

#### Opening files from other apps (block 16)

**File viewer**

- Opens when another app sends SMscanner a PDF or picture ("Open with" or Share). Title: the file name; subtitle: pages, size and where it came from. Pages scroll up and down; pinch to zoom.
- Find (magnifier): works on text PDFs straight away; for scanned PDFs it reads the text first ("Reading page 3 of 12…"). Count and ‹ › move between matches.
- Share sends the original file unchanged. ⋮: Open in another app, File details (name, size, pages, created by, has text or not).
- ADD TO SMSCANNER copies it into Docs as a new document (named from the file name). The bar then reads "ADDED TO SMSCANNER" and a bar offers OPEN.
- Password-protected PDFs ask first; wrong password: "That password didn't open the PDF." Damaged or unsupported files show the "couldn't be opened" dialog and never crash the app (SPEC S14).
- Pictures open the same way, one picture per page.

### 17.14 08 Tool screens

Folder: [`docs/design/08-tool-screens/`](design/08-tool-screens/) · used in blocks 18–25, 27.

**Boards:** 1 · Split; 2 · Remove pages; 3 · Extract pages; 4 · Organize pages; 5 · Rotate; 6 · QR code: a link; 7 · QR code: Wi-Fi; 8 · QR history; 9 · ID card result; 10 · Book: split at the fold; 11 · Collage; 12 · Translate to; 13 · Translating; 14 · Translation in the Text view; 15 · Pictures to PDF; 16 · Word / Excel / PowerPoint to PDF; 17 · Web page to PDF; 18 · PDF to JPG; 19 · PDF to Word; 20 · PDF to Excel; 21 · PDF to PowerPoint; 22 · PDF to Markdown; 23 · PDF to PDF/A; 24 · Page numbers; 25 · Watermark (tool); 26 · Crop pages; 27 · Fill a form; 28 · Compress; 29 · Repair; 30 · Repaired; 31 · Make searchable; 32 · Protect; 33 · Unlock; 34 · Redact; 35 · Redact: confirm; 36 · Compare; 37 · Workflows; 38 · Edit a workflow; 39 · Add a step; 40 · A step’s options; 41 · Running a workflow; 42 · Workflow done; 43 · A step couldn’t finish

#### Organize (block 18)

**Organize tools**

All of them start with the common flow on the Tools canvas (where the files come from › pick › this screen › progress › done). The result is a new document; the original stays unless "Keep the original" is unticked (Split) or the result screen says otherwise.
- Split: by page ranges ("1-3, 4-10"; a wrong range turns the field red: "Pages go from 1 to 10"), every N pages (a number field appears), or every page. The RESULT list updates as you type; the button names how many documents.
- Remove pages and Extract pages open the same 3-column grid as Organize, in select mode. The button counts the ticked pages and is off at 0. Removing every page is refused: "A document needs at least one page."
- Organize pages: long-press and drag to move; tap to select; Rotate (90° right per tap), Blank page (white page after the selection, same size), Duplicate, Delete. SAVE writes it; CANCEL asks "Discard your changes?" if anything changed.
- Rotate: all pages or the ticked ones; LEFT 90°, RIGHT 90°, 180°. Phone PDFs are rotated without re-encoding (page rotation setting), so quality never drops.

#### Scan tools (block 19)

**Scan tools**

- QR code: opens by itself when the camera's QR Code mode reads a code (or Import reads one from a picture). The card shows the kind and the full content. Links never open without a tap, and the full address is shown. Actions by kind: link (OPEN LINK, COPY, SHARE), Wi-Fi (JOIN NETWORK through Android, COPY PASSWORD, password hidden until SHOW), phone (CALL, COPY), email (WRITE EMAIL, COPY), SMS (SEND SMS), location (OPEN MAP), contact (ADD CONTACT), text (COPY, SHARE).
- QR history: newest first, kept on the phone, included in backups. Swipe a row away to delete it; the bin clears all ("Clear all 7 codes?" CANCEL | CLEAR).
- ID card: after front and back are taken (camera boards 11), this result: one A4 page with both sides at 85.6 × 54 mm, or two pages. Retake the back or front from here. Saved with the tag ID Card.
- Book: each photo of an open book shows this screen when the fold is found with low confidence (otherwise it is split automatically and the screen is skipped, like the crop screen). Drag the dashed line; A/B shows the page order; RIGHT TO LEFT swaps it.
- To text: no screen of its own; the camera's To Text mode opens the Text view after Done.
- Collage: from Tools or the Document screen (pages chosen). Layouts 2, 4, 6 or 1 big + 2 small; spacing; page size A4 / Letter. Tap a picture to swap it; drag to reorder. The result is a one-page document.

#### Translate (block 20, GitHub version)

**Translate**

- Starts from Tools › Translate (pick a document) or the Text view ⋮ › Translate.
- "Translate to" lists the four languages with their own names; the document's own language is greyed out. The first time a language is needed, the "Download Urdu?" dialog from the Tools canvas appears first (about 30 MB, once, Wi-Fi only by default).
- Progress goes page by page with CANCEL; it runs on the phone.
- The result opens in the Text view as a new text document linked to the original: green banner "Translated from Urdu on this phone. It may contain mistakes." ORIGINAL switches to the original text. COPY ALL, SHARE and SAVE AS (.txt or .docx) work as in the Text view. Between two non-English languages it goes through English, and the banner says so.

#### Convert to PDF (block 21)

**Convert to PDF**

- Pictures to PDF: pick pictures with Android's photo picker (no permission needed). Drag to reorder; long-press removes one. Page size: A4, Letter, or "Same as the picture". Margins: None, Small, Big. "Read the text" makes the result searchable (on by default when reading is on in Settings).
- Word, Excel and PowerPoint to PDF share one screen; the title and options follow the file type. Word: page size only. Excel: orientation, fit to width, which sheets. PowerPoint: one slide per page, notes not included. The note lists honestly what is kept and what isn't.
- Web page to PDF: http and https only; the preview loads as you type the address (after you stop typing for a second). The one tool that loads a web page; it uses the internet only for that page.

#### Convert from PDF (block 22)

**Convert from PDF**

- Results are files (not documents): saved through Android's save screen or shared; JPGs go to the gallery (Pictures/SMscanner) or are shared.
- PDF to JPG: all or chosen pages (the page grid), Standard or High quality.
- PDF to Word: Editable text (paragraphs, headings, simple tables) or Text over the page picture (looks identical, text still copyable). Right-to-left kept.
- PDF to Excel: shows the tables it found before making the file. If none are found: "No tables were found in this PDF." and the button is off.
- PDF to PowerPoint: one slide per page with the page picture; optional editable text boxes; 16:9 or 4:3.
- PDF to Markdown: a preview of the text with headings and lists; saved as .md (UTF-8).
- PDF to PDF/A: lists the checks before converting; a password-protected PDF must be unlocked first. Each result is checked against PDF/A-2b in CI on sample files.

#### Edit tools (block 23)

**Edit tools**

- Page numbers: 6 positions, 3 formats, start number, skip the first page, Arabic-Indic digits, size 8–20 pt. The preview updates at once.
- Watermark (tool): the page editor's watermark for several documents or phone PDFs at once. TEXT or PICTURE (pick an image; its strength and size can change), strength 5–60%, diagonal or straight, all pages or chosen pages.
- Crop pages: drag the box or its 8 handles; outside is darkened. ALL PAGES applies the same box to every page; THIS PAGE only to the one shown. RESET returns to the full page. For phone PDFs this sets the crop box; nothing is re-encoded.
- Fill a form: works on PDFs with form fields. Fields are highlighted on the page; tap one to fill it below (text, date, tick box, choice list). ‹ › on the keyboard move between fields. "Flatten when saving" makes the answers part of the page. PDFs without fields: "This PDF has no form fields. To write on it, use Edit PDF › Text."

#### Optimize (block 24)

**Optimize**

- Compress: four choices with the estimated size for this document (worked out from its pictures). The target sizes try lower quality, then lower resolution, until the file is small enough; if it can't reach the target: "The smallest it could get was 5.6 MB." with the result kept.
- Repair: for PDFs that won't open. The result says how many pages were recovered; pages that couldn't be are listed. The damaged file is never changed.
- Make searchable: tick the languages on the pages (defaults from Settings). Progress per page; pages that already have text are skipped and counted ("2 pages already had text").

#### Security (block 25)

**Security tools**

- Sign has no screen of its own: Tools › Sign picks a phone PDF and opens the page editor's Sign tool (page editor boards 5 and 6); the signed copy is saved next to the original.
- Protect: password at least 6 characters, typed twice; the eye shows it. Optional: block printing, block copying text. AES-256. The password is never stored.
- Unlock: needs the current password; wrong: "That password didn't open the PDF." The copy has no password.
- Redact: MARK TEXT (drag over words; snaps to whole words using the text) or DRAW BOX (any rectangle, also over pictures). Tap a box to select, move, resize or delete it (✕). Swipe between pages. REDACT asks first, then works on a copy: scanned pages get the box burned into the picture and the words removed from the read text; text PDFs have those pages turned into pictures so nothing can be copied back.
- Compare: pick two documents. Pages side by side; amber = changed, red = removed, green = added. The list shows this page's changes; Previous / Next change move through all of them.

#### Workflows (block 27)

**Workflows**

- List: four ready-made workflows and your own. ▶ runs one: pick documents (the common pick screen), then it runs with progress and CANCEL. Tap a row to see or edit its steps; ready-made ones can be copied and changed, not deleted.
- Edit: name, up to 5 steps, drag to reorder, ⋮ per step: Options, Remove. "Add a step" lists only tools that are built (Translate only in the GitHub version). A step's options are set once here (for example Compress › Under 2 MB); Protect asks for its password each time the workflow runs, never stored.
- Run: one step after another per document; the result is a new document, originals kept. Cancel leaves no half-made files.
- If a step fails, everything stops, nothing is saved, and the dialog names the step and the reason in plain words.
- No timers, no watched folders: a workflow runs only when you tap ▶.

