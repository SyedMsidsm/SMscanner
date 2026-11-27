# SMscanner — Progress

Read `docs/SPEC.md` section 0 first. This file says where we are. Update it after every step (SPEC 0.2, rule 9).

## Now

- **Current block:** Block 0 — Foundation (not started)
- **Current step:** waiting for the owner to say "start Block 0"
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
| 0 | Foundation: repository, rules, signing, opening screen | ⬜ | | |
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

## Log

| Date | What happened |
| --- | --- |
| 2026-11-27 | Designs approved. SPEC.md 1.0 written and pushed. Waiting to start Block 0. |
| 2026-11-27 | SPEC.md 1.1: all 12 designs exported into `docs/design/` (84 boards as pictures and exact HTML, sources, notes); AGENTS.md and GEMINI.md added so any AI agent can build from the repository. |
| 2026-11-27 | SPEC.md 1.2: every remaining screen designed: 07 Everyday screens (40 boards) and 08 Tool screens (43 boards), **waiting for the owner's approval** (SPEC 3.2, Q8). Old-app reusable pieces copied into `docs/reference/old-app/`. |
| 2026-11-27 | The owner approved designs 07 and 08 ("Ok I approve"). SPEC.md 1.3: every note from every design copied into SPEC section 17; the easy-PIN warning (S8, Block 11) and the Split range check (Block 18.1) written into their blocks with owner tests. Every board detail missing from the blocks added (camera menus and hints, crop details, Review details, the Document More menu including Print, name from the page, auto shutter timing 0.8 s / 2%). Settings › Camera & scanning gains "Auto crop images" to match the approved camera panel (Settings canvas v14). All designs are now approved. |
