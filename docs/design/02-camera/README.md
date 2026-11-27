# 02 Camera

Design for SMscanner, used in block 2, 3 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/1zyqyxR9CGj3HdtvopaE3s

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Searching for a page | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Move closer | [MoveCloser.png](boards/MoveCloser.png) | [MoveCloser.html](boards/MoveCloser.html) |
| 3 | 3 · Hold still, auto-capture | [HoldStill.png](boards/HoldStill.png) | [HoldStill.html](boards/HoldStill.html) |
| 4 | 4 · After the first pages | [NextPage.png](boards/NextPage.png) | [NextPage.html](boards/NextPage.html) |
| 5 | 5 · Flash menu | [FlashMenu.png](boards/FlashMenu.png) | [FlashMenu.html](boards/FlashMenu.html) |
| 6 | 6 · Photo size menu | [PhotoSize.png](boards/PhotoSize.png) | [PhotoSize.html](boards/PhotoSize.html) |
| 7 | 7 · Filter panel | [FilterPanel.png](boards/FilterPanel.png) | [FilterPanel.html](boards/FilterPanel.html) |
| 8 | 8 · Settings panel, grid on | [SettingsPanel.png](boards/SettingsPanel.png) | [SettingsPanel.html](boards/SettingsPanel.html) |
| 9 | 9 · Book | [BookMode.png](boards/BookMode.png) | [BookMode.html](boards/BookMode.html) |
| 10 | 10 · To Text | [ToTextMode.png](boards/ToTextMode.png) | [ToTextMode.html](boards/ToTextMode.html) |
| 11 | 11 · ID Card | [IdCardMode.png](boards/IdCardMode.png) | [IdCardMode.html](boards/IdCardMode.html) |
| 12 | 12 · QR Code | [QrMode.png](boards/QrMode.png) | [QrMode.html](boards/QrMode.html) |

### 1 · Searching for a page

<img src="boards/Main.png" alt="1 · Searching for a page" width="300">

### 2 · Move closer

<img src="boards/MoveCloser.png" alt="2 · Move closer" width="300">

### 3 · Hold still, auto-capture

<img src="boards/HoldStill.png" alt="3 · Hold still, auto-capture" width="300">

### 4 · After the first pages

<img src="boards/NextPage.png" alt="4 · After the first pages" width="300">

### 5 · Flash menu

<img src="boards/FlashMenu.png" alt="5 · Flash menu" width="300">

### 6 · Photo size menu

<img src="boards/PhotoSize.png" alt="6 · Photo size menu" width="300">

### 7 · Filter panel

<img src="boards/FilterPanel.png" alt="7 · Filter panel" width="300">

### 8 · Settings panel, grid on

<img src="boards/SettingsPanel.png" alt="8 · Settings panel, grid on" width="300">

### 9 · Book

<img src="boards/BookMode.png" alt="9 · Book" width="300">

### 10 · To Text

<img src="boards/ToTextMode.png" alt="10 · To Text" width="300">

### 11 · ID Card

<img src="boards/IdCardMode.png" alt="11 · ID Card" width="300">

### 12 · QR Code

<img src="boards/QrMode.png" alt="12 · QR Code" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Capture states

### Section: Top bar menus

### Section: Camera modes

#### Capture states

• Searching for a page… : no page found for 4 frames in a row.
• Move closer : the page fills less than 25% of the frame. Move farther : more than 92%.
• Hold still… : page found, green outline drawn. After about 0.8 s steady (corners move less than 2%), the ring around the shutter fills and the photo is taken.
• After a photo, auto-capture waits 1.5 s and for the page to move or leave, so the same page is never taken twice.
• The shutter button always works. Hints still show when Auto shutter is off.
• The app stays portrait. When the phone is turned sideways, the icons, labels and hint turn to stay upright, as in OKEN.
• After the first photo the mode slider shows only the current mode, ✕ becomes a back arrow, and the right side shows the last page with a count. Tap it to open Review.

#### Top bar menus

• Order, as in OKEN: Flash · Photo size (HD) · Filter · Grid · Settings.
• One menu open at a time. Tap its icon again, tap outside, or press Back to close it. The open menu's icon turns green.
• The live outline and auto-capture pause while a menu is open.
• Flash: Auto · On · Off · Torch. Torch keeps the light on while aiming and switches off when you leave the camera.
• Photo size: the phone's real 4:3 sizes of at least 1600 × 1200, largest first. The sizes drawn here are examples.
• Filter: the chosen filter is used for the next photos and becomes the default.
• Grid: 3 × 3 lines, remembered.
• Settings: the same switches as Settings → Scanning. Crop screen has three choices: Only when unsure · After every photo · Never.

#### Modes, same names and order as OKEN

• Swipe the slider or tap a name; the chosen mode sits in the middle in green.
• Book: put the spine on the dashed line. Each photo becomes two pages, A then B (B then A for right-to-left books).
• To Text: the same capture. Done opens the recognised text instead of the page grid.
• ID Card: front, then back. Both sides go on one A4 page at 85.6 × 54 mm.
• QR Code: scans by itself, so there is no shutter. Import reads a QR code from a photo. Turn light on helps in the dark.

#### Same as OKEN

Top bar order, full-screen 3:4 preview, mode names and order, ✕ · shutter · Import · Import Files, the page count thumbnail, the four menus and their options, the 7 filters.

SMscanner adds
• A ring that fills around the shutter before auto-capture.
• More hints: Move farther, Hold still, Too dark, Glare.
• An amber dot on the thumbnail when a page needs a look.
• Crop screen as a 3-way choice instead of an on/off switch.

Own look
Icons, colours and wording are SMscanner's own, drawn to match OKEN's layout.
