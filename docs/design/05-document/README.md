# 05 Document

Design for SMscanner, used in block 6, 8 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/3pUeJndfvA9uCXEmXNRzh4

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Just saved, reading text | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Share | [ShareSheet.png](boards/ShareSheet.png) | [ShareSheet.html](boards/ShareSheet.html) |
| 3 | 3 · More | [MoreMenu.png](boards/MoreMenu.png) | [MoreMenu.html](boards/MoreMenu.html) |
| 4 | 4 · Selecting pages | [Selecting.png](boards/Selecting.png) | [Selecting.html](boards/Selecting.html) |
| 5 | 5 · Selecting: More | [SelectMore.png](boards/SelectMore.png) | [SelectMore.html](boards/SelectMore.html) |
| 6 | 6 · Pages deleted, Undo | [Deleted.png](boards/Deleted.png) | [Deleted.html](boards/Deleted.html) |

### 1 · Just saved, reading text

<img src="boards/Main.png" alt="1 · Just saved, reading text" width="300">

### 2 · Share

<img src="boards/ShareSheet.png" alt="2 · Share" width="300">

### 3 · More

<img src="boards/MoreMenu.png" alt="3 · More" width="300">

### 4 · Selecting pages

<img src="boards/Selecting.png" alt="4 · Selecting pages" width="300">

### 5 · Selecting: More

<img src="boards/SelectMore.png" alt="5 · Selecting: More" width="300">

### 6 · Pages deleted, Undo

<img src="boards/Deleted.png" alt="6 · Pages deleted, Undo" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Document

### Section: Selecting pages

#### How the Document screen works

• Opens after Done in Review. The scan is already saved. Reading the text and building the searchable PDF carry on in the background, shown in the bar at the top until they finish.
• Tap a page to open it full screen. Long-press a page to start selecting.
• The pencil renames the document. The button at the top right starts selecting pages.
• The dashed tile adds pages: the camera opens and new pages go at the end.
• Add: same as the dashed tile. Collage: put 2 to 4 pages on one A4 page (free). Share: PDF, Word, Text, Pictures or one long image. Edit PDF: the page editor (crop, rotate, filters, signature, watermark). More: everything else.
• Word and Text use the recognised text. If reading isn't finished yet, sharing them waits and shows progress.
• File sizes in the Share dialog are examples; the real ones are measured.

#### Selecting pages

• The top shows how many are selected, with Select All or Deselect All.
• Share, Save to Gallery, Move (to another document or a new one), Delete, and More: Copy, Collage.
• Delete shows "2 pages deleted · Undo" for 5 s. Deleting every page moves the whole document to the recycle bin instead.
• The back arrow, or the phone's Back, leaves select mode.

#### Same as OKEN

The name with a pencil and a select button at the top; the 2-column page grid with 01, 02 badges and the dashed "Tap to add new pages" tile; Add · Collage · Share · Edit PDF · More; select mode with Share · Save to Gallery · Move · Delete · More (Copy, Collage).

SMscanner adds
• Text-reading progress at the top.
• Word and Text in Share, Text in More.
• Undo after deleting pages.
• Collage is free, with no premium badge.

Look: Android 2012 (Holo)
Dark action bar with a thin Roboto Light title; a slim green progress line while text is read; Share as a Holo dialog with a green title and line and CANCEL at the bottom; square pop-up menus with dividers; square Holo checkboxes; a green line under the select bar; capital-letter labels in the bottom bar; a Gmail-style Undo bar. SMscanner green (#33D69B) where Holo used blue.
