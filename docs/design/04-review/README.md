# 04 Review & filters

Design for SMscanner, used in block 5 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/N8o7K5kWRM9kVYeaxvFUND

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Review, page 1 of 3 | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Name from the page | [NameSuggestion.png](boards/NameSuggestion.png) | [NameSuggestion.html](boards/NameSuggestion.html) |
| 3 | 3 · B&W applied to all pages | [ApplyAll.png](boards/ApplyAll.png) | [ApplyAll.html](boards/ApplyAll.html) |
| 4 | 4 · Blurry page warning | [Blurry.png](boards/Blurry.png) | [Blurry.html](boards/Blurry.html) |
| 5 | 5 · Page deleted, Undo | [Deleted.png](boards/Deleted.png) | [Deleted.html](boards/Deleted.html) |
| 6 | 6 · Arrange pages | [Arrange.png](boards/Arrange.png) | [Arrange.html](boards/Arrange.html) |

### 1 · Review, page 1 of 3

<img src="boards/Main.png" alt="1 · Review, page 1 of 3" width="300">

### 2 · Name from the page

<img src="boards/NameSuggestion.png" alt="2 · Name from the page" width="300">

### 3 · B&W applied to all pages

<img src="boards/ApplyAll.png" alt="3 · B&W applied to all pages" width="300">

### 4 · Blurry page warning

<img src="boards/Blurry.png" alt="4 · Blurry page warning" width="300">

### 5 · Page deleted, Undo

<img src="boards/Deleted.png" alt="5 · Page deleted, Undo" width="300">

### 6 · Arrange pages

<img src="boards/Arrange.png" alt="6 · Arrange pages" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Review and filters

### Section: Fixing pages

#### How Review works

• Opens when you tap the page thumbnail in the camera, or after Continue when the crop screen is set to "After every photo".
• Swipe left or right, or tap ‹ ›, to move between pages.
• The name at the top starts as "New Doc 27-11-2026 14.05", as in OKEN. Tap it to type a new one.
• Once page 1's text is read (usually a second or two), a name from the page is offered. Use applies it; ✕ hides it. If the text comes later, the offer shows on the document instead.
• Filters: the 7 from OKEN, in OKEN's order, each showing this page. Magic Color is the default. A filter changes this page only, unless Apply to all pages is on.
• Retake: replaces this page with a new photo. Add: back to the camera, same scan. Left: turns the page 90° left. Crop: opens the crop screen for this page, with the original photo, so the crop can even be made bigger.
• Done saves and opens the document (in To Text mode, the text). Text reading and the searchable PDF finish in the background.
• Back returns to the camera with every page kept.

#### Fixing pages

• A page that looks blurry shows an amber warning with Retake and Keep. Keep hides it for that page.
• The bin on the page's corner deletes it. "Page 2 deleted · Undo" stays for 5 s.
• Long-press the page to arrange pages: drag a page to its new place, then Done.

#### Same as OKEN

Back, the editable name and Done at the top; the page with a bin on its corner; ‹ 1/3 ›; Apply to all pages; the 7-filter strip with Beta on No shadow and the chosen filter in green; Retake · Add · Left · Crop.

SMscanner adds
• A name offered from the page text.
• The blurry-page warning.
• Undo after deleting a page.
• Arranging pages by long-press.

Look: Android 2012 (Holo)
Dark action bar with a thin Roboto Light name over a plain underline, a "✓ DONE" button set off by a divider, square Holo checkboxes, a Gmail-style Undo bar, capital-letter labels in the bottom bar, and SMscanner green (#33D69B) where Holo used blue.
