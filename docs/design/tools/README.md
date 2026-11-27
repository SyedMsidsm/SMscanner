# Tools

Design for SMscanner, used in block 17–27 of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.

**Files**

- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).
- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.
- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.
- Original canvas (private to the owner): https://claude.ai/artifact/R9crnkUEQcf56qoC8rBZZ7

## Boards

| # | Board | Picture | Exact HTML |
| --- | --- | --- | --- |
| 1 | 1 · Tools tab | [Main.png](boards/Main.png) | [Main.html](boards/Main.html) |
| 2 | 2 · Finding a tool | [Search.png](boards/Search.png) | [Search.html](boards/Search.html) |
| 3 | 3 · Translate, first time | [OnlineAsk.png](boards/OnlineAsk.png) | [OnlineAsk.html](boards/OnlineAsk.html) |
| 4 | 4 · The whole list, scrolled | [AllTools.png](boards/AllTools.png) | [AllTools.html](boards/AllTools.html) |
| 5 | 5 · Where the files come from | [ChooseSource.png](boards/ChooseSource.png) | [ChooseSource.html](boards/ChooseSource.html) |
| 6 | 6 · Choosing documents | [PickDocs.png](boards/PickDocs.png) | [PickDocs.html](boards/PickDocs.html) |
| 7 | 7 · Merge: order and name | [Merge.png](boards/Merge.png) | [Merge.html](boards/Merge.html) |
| 8 | 8 · Working | [Working.png](boards/Working.png) | [Working.html](boards/Working.html) |
| 9 | 9 · Done | [Done.png](boards/Done.png) | [Done.html](boards/Done.html) |

### 1 · Tools tab

<img src="boards/Main.png" alt="1 · Tools tab" width="300">

### 2 · Finding a tool

<img src="boards/Search.png" alt="2 · Finding a tool" width="300">

### 3 · Translate, first time

<img src="boards/OnlineAsk.png" alt="3 · Translate, first time" width="300">

### 4 · The whole list, scrolled

<img src="boards/AllTools.png" alt="4 · The whole list, scrolled" width="300">

### 5 · Where the files come from

<img src="boards/ChooseSource.png" alt="5 · Where the files come from" width="300">

### 6 · Choosing documents

<img src="boards/PickDocs.png" alt="6 · Choosing documents" width="300">

### 7 · Merge: order and name

<img src="boards/Merge.png" alt="7 · Merge: order and name" width="300">

### 8 · Working

<img src="boards/Working.png" alt="8 · Working" width="300">

### 9 · Done

<img src="boards/Done.png" alt="9 · Done" width="300">

## Notes from the canvas

These notes explain behaviour. They are part of the design.

### Section: Tools

### Section: Using a tool, with Merge as the example

#### How the Tools tab works

• Same top bar as Home (Settings, SMscanner, search) and the same bottom bar, with TOOLS lit.
• OKEN's layout: sections of square tiles, four across. Sections: Scan, Convert to PDF, Convert from PDF, Organize, Edit, Optimize, Security, Automate.
• Repeats in the wish list are merged. JPG to PDF and Import files are one tool, Pictures to PDF. Remove pages and Extract pages open the same page grid as Organize pages, with a different button.
• Convert tiles show the file type on the page icon.
• Translate sits next to To text. Pick a document and the language to translate into; the translation opens in the Text view, where it can be copied, shared or saved. It runs on the phone: each language is downloaded once from Google (about 30 MB), then it works offline and the text never leaves the phone. It translates through English, so Arabic to Urdu goes Arabic → English → Urdu. GitHub version only, because F-Droid doesn't allow Google's translator.
• There is no AI summary.
• A tile appears only once its tool is built. No "coming soon" tiles.
• Search matches names and other words people use: jpg, image, combine, password, smaller, ocr.

#### Every file tool works the same way

1. Where the files come from: documents in SMscanner, or PDF files on the phone. Camera tools (ID card, Book, QR code) skip this.
2. Pick the files. The order you tap them is the merge order, shown on each picture.
3. The tool's own screen: only the choices that tool needs, and one button at the bottom saying what will happen.
4. A progress box with CANCEL. Long jobs keep going if you leave the app, with a notification.
5. Done. The result is a new document in Docs, and the originals stay unless you untick it. Results made from phone files are saved in Documents/SMscanner, with a button to add them to SMscanner.

Password-protected PDFs ask for their password first.
