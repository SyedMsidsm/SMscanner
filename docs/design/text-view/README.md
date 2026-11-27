# Text view

Design for SMscanner, used in block 8, 20 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/EZNv3YsWQChF3FBzCqovsM

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Text, words to check underlined | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Still reading | [Reading.png](boards/Reading.png) | [Reading.html](boards/Reading.html) |
| 3 | 3 · Fixing an uncertain word | [FixWord.png](boards/FixWord.png) | [FixWord.html](boards/FixWord.html) |
| 4 | 4 · Find in text | [Find.png](boards/Find.png) | [Find.html](boards/Find.html) |
| 5 | 5 · Arabic, right to left | [Arabic.png](boards/Arabic.png) | [Arabic.html](boards/Arabic.html) |
| 6 | 6 · Urdu and Kannada pages | [Mixed.png](boards/Mixed.png) | [Mixed.html](boards/Mixed.html) |
| 7 | 7 · Save as | [SaveAs.png](boards/SaveAs.png) | [SaveAs.html](boards/SaveAs.html) |

### 1 · Text, words to check underlined

<img src="boards/Main.png" alt="1 · Text, words to check underlined" width="300">

### 2 · Still reading

<img src="boards/Reading.png" alt="2 · Still reading" width="300">

### 3 · Fixing an uncertain word

<img src="boards/FixWord.png" alt="3 · Fixing an uncertain word" width="300">

### 4 · Find in text

<img src="boards/Find.png" alt="4 · Find in text" width="300">

### 5 · Arabic, right to left

<img src="boards/Arabic.png" alt="5 · Arabic, right to left" width="300">

### 6 · Urdu and Kannada pages

<img src="boards/Mixed.png" alt="6 · Urdu and Kannada pages" width="300">

### 7 · Save as

<img src="boards/SaveAs.png" alt="7 · Save as" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Text view

### Section: Other scripts and saving

#### How the Text view works

• Opens from To Text mode (after Done) or Document › More › Text.
• Each page's text sits under a green PAGE header. The small page button shows that page's picture, to compare.
• Tap anywhere to edit. Corrections save to the document as you type and update search; the page picture never changes.
• Words the reader wasn't sure about get a dotted amber underline, and the line at the top counts them. Tap one for choices: the suggested fix, keep it, or edit it.
• READ IN picks the languages. Auto uses the ones set in Settings. Changing it reads the pages again.
• Find (magnifier) highlights every match and steps through them.
• Bottom: COPY ALL, SHARE (as text), SAVE AS (.txt or Word).
• While pages are still being read, finished pages show at once and the rest fill in. CANCEL stops reading.

#### Scripts

• Each page is laid out in its own direction: Arabic and Urdu right to left, English and Kannada left to right. A Latin line inside an Arabic page (like "Bill No. 5530") keeps its own direction.
• Fonts: Noto Naskh Arabic for Arabic, Noto Nastaliq Urdu for Urdu (it needs taller lines), Noto Sans Kannada for Kannada.
• Arabic-Indic digits such as ٥٥٣٠ stay as printed; search finds them when you type 5530 too.
• Save as Word keeps page breaks and each page's direction.
