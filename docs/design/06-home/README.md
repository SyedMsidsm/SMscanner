# 06 Home

Design for SMscanner, used in block 7, 9, 13 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

> Boards 1–6 are the chosen dark Holo look; board 7 is light mode; board 8 (2015 look) is kept for reference only and is not to be built.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/A6QGz81JJxCG3WbancnwrM

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Home, list | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Home, grid | [Grid.png](boards/Grid.png) | [Grid.html](boards/Grid.html) |
| 3 | 3 · Search inside pages | [Search.png](boards/Search.png) | [Search.html](boards/Search.html) |
| 4 | 4 · Selecting documents | [Selecting.png](boards/Selecting.png) | [Selecting.html](boards/Selecting.html) |
| 5 | 5 · First launch | [Empty.png](boards/Empty.png) | [Empty.html](boards/Empty.html) |
| 6 | 6 · New screenshot offered | [Screenshot.png](boards/Screenshot.png) | [Screenshot.html](boards/Screenshot.html) |
| 7 | 7 · Light mode | [LightMode.png](boards/LightMode.png) | [LightMode.html](boards/LightMode.html) |
| 8 | 8 · Earlier option: 2015 look | [Holo.png](boards/Holo.png) | [Holo.html](boards/Holo.html) |

### 1 · Home, list

<img src="boards/Main.png" alt="1 · Home, list" width="300">

### 2 · Home, grid

<img src="boards/Grid.png" alt="2 · Home, grid" width="300">

### 3 · Search inside pages

<img src="boards/Search.png" alt="3 · Search inside pages" width="300">

### 4 · Selecting documents

<img src="boards/Selecting.png" alt="4 · Selecting documents" width="300">

### 5 · First launch

<img src="boards/Empty.png" alt="5 · First launch" width="300">

### 6 · New screenshot offered

<img src="boards/Screenshot.png" alt="6 · New screenshot offered" width="300">

### 7 · Light mode

<img src="boards/LightMode.png" alt="7 · Light mode" width="300">

### 8 · Earlier option: 2015 look

<img src="boards/Holo.png" alt="8 · Earlier option: 2015 look" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Home · 2012 Holo look

### Section: First launch, screenshot card, light mode, 2015 option

#### How Home works

• Top: Settings, the app name, Search, as in OKEN.
• "All docs (7) ▾" opens the filter: All docs, Ungrouped, each tag with its count, Manage tags. Beside it: sort (Last changed, Date created, Name), list or grid, and select.
• Each row: the first page, the name, date and page count, its tag, and ⋮ (Rename, Tags, Share, Lock, Move to recycle bin). Tap opens the document; long-press starts selecting.
• Names in Arabic, Urdu and Kannada show in their own script and direction.
• A locked document shows a blurred page with a lock and asks for your PIN.
• Search looks in names and in the text read from every page, in all four languages, and shows the words where they were found.
• Select: Tags · Share · Merge · Lock · Delete.
• The green camera button opens the camera in Docs mode. Tools holds the PDF and conversion tools.
• After you take a screenshot, the New screenshot card offers to scan it. Settings › Camera & scanning › Offer new screenshots turns it off.

#### The look: Android 2012 (Holo), chosen

Artboards 1 to 6. Black background; a dark action bar with the app icon and a thin Roboto Light title; a green capital-letter section header with a line under it; thin dark dividers; square-cornered grey tags; capital-letter tabs with a green underline; a green line under the select bar. Noto fonts for Arabic, Urdu and Kannada.

The green is SMscanner's own (#33D69B), used where Holo used its blue.

Artboard 7 is light mode (Settings › Theme: Dark, Light or Same as phone). Same layout as Holo Light: light grey background, dark text, a light action bar. Green text and lines use the deeper green #0F7A55, because the bright green is too faint on a light background. Dark stays the default.

Artboard 8 keeps the earlier 2015 option for reference.

Review and Document now follow this look too; the camera and crop screens stay black.

#### Same as OKEN

Settings · name · search on top; the filter row with sort, grid and select; rows with first page, date, pages, tag and ⋮; Docs · camera button · Tools at the bottom; the New screenshot card above the camera button.

SMscanner adds
• Search inside the text of every page, with the found words shown.
• Names in four scripts.
• No premium banner and no sign-in bar.

Where the layout comes from
The owner's OKEN screenshots don't include OKEN's Home, so this follows the old repo's OKEN-based Home design.
