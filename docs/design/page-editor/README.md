# Page editor (Edit PDF)

Design for SMscanner, used in block 15 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/AtgSHvzjmXXZ24cVrQJSg9

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Edit PDF | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Filter | [Filter.png](boards/Filter.png) | [Filter.html](boards/Filter.html) |
| 3 | 3 · Adjust | [Adjust.png](boards/Adjust.png) | [Adjust.html](boards/Adjust.html) |
| 4 | 4 · Pages: order, rotate, delete | [Pages.png](boards/Pages.png) | [Pages.html](boards/Pages.html) |
| 5 | 5 · Placing a signature | [Sign.png](boards/Sign.png) | [Sign.html](boards/Sign.html) |
| 6 | 6 · Drawing a new signature | [NewSignature.png](boards/NewSignature.png) | [NewSignature.html](boards/NewSignature.html) |
| 7 | 7 · Adding text | [Text.png](boards/Text.png) | [Text.html](boards/Text.html) |
| 8 | 8 · Highlighter and pen | [Draw.png](boards/Draw.png) | [Draw.html](boards/Draw.html) |
| 9 | 9 · Watermark | [Watermark.png](boards/Watermark.png) | [Watermark.html](boards/Watermark.html) |

### 1 · Edit PDF

<img src="boards/Main.png" alt="1 · Edit PDF" width="300">

### 2 · Filter

<img src="boards/Filter.png" alt="2 · Filter" width="300">

### 3 · Adjust

<img src="boards/Adjust.png" alt="3 · Adjust" width="300">

### 4 · Pages: order, rotate, delete

<img src="boards/Pages.png" alt="4 · Pages: order, rotate, delete" width="300">

### 5 · Placing a signature

<img src="boards/Sign.png" alt="5 · Placing a signature" width="300">

### 6 · Drawing a new signature

<img src="boards/NewSignature.png" alt="6 · Drawing a new signature" width="300">

### 7 · Adding text

<img src="boards/Text.png" alt="7 · Adding text" width="300">

### 8 · Highlighter and pen

<img src="boards/Draw.png" alt="8 · Highlighter and pen" width="300">

### 9 · Watermark

<img src="boards/Watermark.png" alt="9 · Watermark" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Page editor (Edit PDF)

### Section: Signing and marking up

#### How the page editor works

• Opens from Edit PDF on the Document screen, or from Tools › Edit PDF after picking a document or a PDF file.
• Like OKEN's, it edits pages as pictures with marks on top. It doesn't retype the PDF's own text.
• Swipe, or ‹ ›, for other pages. Changes save as you go; ↶ undoes one step at a time.
• The tool strip scrolls sideways: Crop, Rotate, Filter, Adjust, Sign, Text, Draw, Watermark, Pages, Retake.
• Crop opens the crop screen on the original photo, so a page can always be cropped again. Rotate turns it 90° each tap. Retake opens the camera for this one page and keeps its filter.
• A tool with choices opens a panel above the strip, and the top bar becomes ✕ CANCEL | ✓ DONE.
• The original photo is never changed. Marks (signatures, text, drawings, watermarks) stay separate: tap one later to move, change or delete it.

#### Signing and marks

• Signatures are drawn once and kept on the phone, up to 5. Black or blue ink; the paper around them is see-through.
• Boards 5 to 9 show one page being marked up step by step, so earlier marks stay on it.
• Text boxes take English, Arabic, Urdu or Kannada, with the right font and direction. "White box behind" only covers what's under it. To remove something for real, use Redact in Tools.
• Draw: pen, highlighter (see-through) and an eraser that only removes drawn strokes.
• Watermark: text, see-through, diagonal or straight, on this page or all pages.
• Pages: drag to reorder; select pages to rotate, duplicate, move to a new document or delete (with UNDO).
• Shared PDFs and pictures include the marks. Search still uses the page's own text.
