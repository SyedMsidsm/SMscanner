# SMscanner — Progress

Read `docs/SPEC.md` section 0 first. This file says where we are. Update it after every step (SPEC 0.2, rule 9).

## Now

- **Current block:** Block 0 — Foundation (in progress)
- **Current step:** Step 1 — waiting for the owner to confirm app identity and start owner items (O0.1–O0.5)
- **Last test version:** none yet

## Owner's phone

| | |
| --- | --- |
| Make and model | (Block 0, owner item O0.2) |
| Android version | |
| Google Play services | yes / no |

A cheap Android phone (3 GB of memory or less) is added for Block 28 (SPEC 12.3).

## Blocks

Status: ⬜ not started · 🟡 in progress · 🧪 waiting for the owner's test · ✅ done

| Block | Name | Status | Closed on | Owner's words |
| --- | --- | --- | --- | --- |
| 0 | Foundation: repository, rules, signing, opening screen | 🟡 | | |
| 1 | Reading benchmark | ⬜ | | |
| 2 | Camera | ⬜ | | |
| 3 | Finding page edges and auto shutter | ⬜ | | |
| 4 | Crop screen | ⬜ | | |
| 5 | Review and filters | ⬜ | | |
| 6 | Saving and the Document screen | ⬜ | | |
| 7 | Home, tags, search by name, recycle bin | ⬜ | | |
| 8 | Reading text and the Text view | ⬜ | | |
| 9 | Settings and theme | ⬜ | | |
| 10 | Backup and restore | ⬜ | | |
| 11 | App lock | ⬜ | | |
| 12 | New-version notice and in-app update | ⬜ | | |
| 13 | Screenshot card | ⬜ | | |
| 14 | F-Droid version | ⬜ | | |
| 15 | Page editor (Edit PDF) — 15.1 to 15.6 | ⬜ | | |
| 16 | Opening and importing files | ⬜ | | |
| 17 | Tools tab and Merge | ⬜ | | |
| 18 | Organize tools — 18.1 to 18.5 | ⬜ | | |
| 19 | Scan tools — 19.1 to 19.5 | ⬜ | | |
| 20 | Translate | ⬜ | | |
| 21 | Convert to PDF — 21.1 to 21.5 | ⬜ | | |
| 22 | Convert from PDF — 22.1 to 22.6 | ⬜ | | |
| 23 | Edit tools — 23.1 to 23.4 | ⬜ | | |
| 24 | Optimize tools — 24.1 to 24.3 | ⬜ | | |
| 25 | Security tools — 25.1 to 25.5 | ⬜ | | |
| 26 | Copy to Google Drive | ⬜ | | |
| 27 | Workflows | ⬜ | | |
| 28 | Version 1.0 | ⬜ | | |

## Open questions

See SPEC section 15.

## Block notes

Each block adds its own section here when it starts: the checklist of elements from its design boards (SPEC 0.3, step 3), each step's check result, APK sizes, links to test versions, and the owner's results.

### Block 0 — Foundation

**Design checklist (SPEC 0.3, step 3):**

- **Logo (D2 — `MergedWhite`):**
  - [ ] Dark tile vertical gradient `#2A2A2A` → `#121212` (adaptive icon background)
  - [ ] White viewfinder corners inside safe area (stroke 40 on 1024 grid, round caps/joins)
  - [ ] "SM" converted to vector paths (Montserrat ExtraBold): solid `#33D69B` above y = 512, white outline (stroke 9) below y = 512
  - [ ] Green scan line `#33D69B` (x 200–824, y 506–518, rx 6) with inner `#E8FFF5` highlight and soft green top glow
  - [ ] Monochrome one-colour version for Android 13+ themed icons
- **Opening screen (`Main`, `Storyboard`):**
  - [ ] System splash screen API with static icon; on first launch play full animation on `#0C0C0C` background
  - [ ] White corners close in (0.2–0.6 s), green scan line sweeps down turning top of SM green (0.6–1.4 s), "SMscanner" (bold SM + light scanner, 34 sp) and subtitle "Scans and reads, right on your phone" (14 sp `#A8A8A8`) fade in (1.4–1.8 s)
  - [ ] Respect system "Remove animations" (show finished logo immediately)
  - [ ] On later launches, show only while app loads (no artificial wait)
- **Welcome pages (`Welcome`, `Welcome2`, `Welcome3`):**
  - [ ] Shown once after first-launch animation; swipe or tap buttons; 3 indicator dots (`#33D69B` active, `#4A4A4A` inactive); top-left 32 dp logo + "SMscanner"
  - [ ] Page 1: page-in-viewfinder graphic, "Scan any page", body text, bottom bar `SKIP | NEXT ›`
  - [ ] Page 2: 4 language rows (`EN` Roboto, `AR` Noto Naskh Arabic, `UR` Noto Nastaliq Urdu, `KN` Noto Sans Kannada with `dir="auto"`), "Reads the words", body text, bottom bar `SKIP | NEXT ›`
  - [ ] Page 3: phone-with-shield graphic, "Kept on your phone", body text, ticked checkbox card "Tell me when a new version is out" / "Uses Android's notification permission" (GitHub version only; hidden on F-Droid), bottom bar `BACK | GET STARTED` (note: SPEC step 10 says "Start" while board & canvas notes say "GET STARTED" — flag to owner)
  - [ ] Tapping `SKIP` goes straight to Home; tapping `GET STARTED` saves `updateCheck` and, if ticked on Android 13+, asks for `POST_NOTIFICATIONS` permission; camera permission is NOT asked here
- **Empty Home screen (`06-home/Empty`):**
  - [ ] Dark Holo background `#0C0C0C`, 28 dp black status strip, 56 dp `#1C1C1C` action bar with 32 dp logo + Roboto Light 22 sp "SMscanner"
  - [ ] Empty state illustration (circle `#16261F`, white page with green scan line), "No documents yet", subtitle "Tap the camera button below to scan your first page. Everything stays on your phone."
  - [ ] Hide unbuilt controls per SPEC Block 0 step 10 & golden rule 5: no camera button, no Tools tab, no Settings/Search/Filter/Sort/Grid/Select/Scan/Import buttons whose blocks aren't built yet
- **Crash report dialog (`07-everyday/CrashReport`):**
  - [ ] On crash, save stack trace, phone model, Android version, app version in private storage (no document names or text, S12)
  - [ ] On next launch, show Holo dialog `#1C1C1C` with `#3A3A3A` border, green title "SMscanner closed unexpectedly" + 2 dp `#33D69B` underline, explanation paragraphs, two-button grid `NO | SEND`
  - [ ] `NO` deletes the report; `SEND` opens Android share sheet with plain text report; never shown twice for the same crash

**Step checks:**
- Step 0 (Start Block 0): ✅ Branch `block-00-foundation` created from clean `main`; Block 0 design boards read and checklist recorded.
- Step 1 (Confirm identity): ⏳ Waiting for owner confirmation.

## Log

| Date | What happened |
| --- | --- |
| 2026-11-27 | Designs approved. SPEC.md 1.0 written and pushed. Waiting to start Block 0. |
| 2026-11-27 | SPEC.md 1.1: all 12 designs exported into `docs/design/` (84 boards as pictures and exact HTML, sources, notes); AGENTS.md and GEMINI.md added so any AI agent can build from the repository. |
| 2026-11-27 | SPEC.md 1.2: every remaining screen designed: 07 Everyday screens (40 boards) and 08 Tool screens (43 boards), **waiting for the owner's approval** (SPEC 3.2, Q8). Old-app reusable pieces copied into `docs/reference/old-app/`. |
| 2026-11-27 | The owner approved designs 07 and 08 ("Ok I approve"). SPEC.md 1.3: every note from every design copied into SPEC section 17; the easy-PIN warning (S8, Block 11) and the Split range check (Block 18.1) written into their blocks with owner tests. Every board detail missing from the blocks added (camera menus and hints, crop details, Review details, the Document More menu including Print, name from the page, auto shutter timing 0.8 s / 2%). Settings › Camera & scanning gains "Auto crop images" to match the approved camera panel (Settings canvas v14). All designs are now approved. |
| 2026-11-27 | Started Block 0 (`block-00-foundation`). Added Block 0 design checklist to PROGRESS.md. Waiting for owner identity confirmation (step 1) and owner items (O0.1–O0.5). |
