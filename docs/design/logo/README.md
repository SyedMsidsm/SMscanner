# Logo

Design for SMscanner, used in block 0 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

> D2 (white corners) is the approved logo: board `MergedWhite`.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/TFt3Q1U3CHmytahN99bGAq

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | A · Viewfinder | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | B · Page | [ConceptB.png](boards/ConceptB.png) | [ConceptB.html](boards/ConceptB.html) |
| 3 | C · Half scanned | [ConceptC.png](boards/ConceptC.png) | [ConceptC.html](boards/ConceptC.html) |
| 4 | Side by side | [Compare.png](boards/Compare.png) | [Compare.html](boards/Compare.html) |
| 5 | D1 · C + A, green corners | [MergedGreen.png](boards/MergedGreen.png) | [MergedGreen.html](boards/MergedGreen.html) |
| 6 | D2 · C + A, white corners | [MergedWhite.png](boards/MergedWhite.png) | [MergedWhite.html](boards/MergedWhite.html) |

### A · Viewfinder

<img src="boards/Main.png" alt="A · Viewfinder" width="380">

### B · Page

<img src="boards/ConceptB.png" alt="B · Page" width="380">

### C · Half scanned

<img src="boards/ConceptC.png" alt="C · Half scanned" width="380">

### Side by side

<img src="boards/Compare.png" alt="Side by side" width="380">

### D1 · C + A, green corners

<img src="boards/MergedGreen.png" alt="D1 · C + A, green corners" width="380">

### D2 · C + A, white corners

<img src="boards/MergedWhite.png" alt="D2 · C + A, white corners" width="380">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: SMscanner logo · three concepts

### Section: Merged: C inside A's corners

#### The merge

From C: the big SM cut by a glowing scan line, solid green above (scanned) and white outlines below (paper).

From A: the dark tile and the four viewfinder corners the camera draws around a page. The scan line now runs from corner to corner, as if the camera is reading the page.

D1 has green corners: one colour, very bold.
D2 has white corners: the green letters stand out more, and the corners read as the camera frame.

The corners stay inside the round-icon safe area, so nothing is cut off on phones with round icons.

#### The three ideas

A · Viewfinder: SM inside the green corner brackets the camera draws around a page, with a scan line running through. Links the icon to the camera screen.

B · Page: SM printed on a white page with a folded corner. The scan beam is part-way down; the lines below it are not scanned yet. A bright green tile that stands out on any wallpaper.

C · Half scanned: a big SM split by a scan line. Above the line the letters are solid green (scanned), below it only outlines (paper). Shows what the app does at a glance.

Fonts: A uses Roboto Black, the Android font of the Holo years; B and C use Montserrat ExtraBold. In the finished icon the letters become drawn shapes, so the app needs no font for it.
