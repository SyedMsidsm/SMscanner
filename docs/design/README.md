# SMscanner designs

Every approved design, exported from the owner's design canvases on 27 November 2026, so any builder (person or AI agent) can work from them. Where a design and [docs/SPEC.md](../SPEC.md) disagree, **the spec wins**.

| Folder | Design | Boards | Used in block |
| --- | --- | --- | --- |
| [01-scan-flow](01-scan-flow/) | The whole scan flow, screen by screen, compared with OKEN | 1 page | 2–6 |
| [logo](logo/) | Logo concepts; **D2 (white corners)** approved | 6 | 0 |
| [opening-screen](opening-screen/) | Logo animation, storyboard, 3 welcome pages | 5 | 0 |
| [02-camera](02-camera/) | Camera states, menus and the 5 modes | 12 | 2, 3 |
| [03-crop](03-crop/) | Crop screen | 6 | 4 |
| [04-review](04-review/) | Review and the 7 filters | 6 | 5 |
| [05-document](05-document/) | Document screen, share, more, select | 6 | 6, 8 |
| [06-home](06-home/) | Home, search, select, first launch, screenshot card, light mode | 8 | 7, 9, 13 |
| [text-view](text-view/) | Read text in four languages, fix, find, save as | 7 | 8, 20 |
| [settings](settings/) | Every Settings screen and its dialogs | 10 | 9–13, 26 |
| [tools](tools/) | Tools tab and the common tool flow (Merge) | 9 | 17–27 |
| [page-editor](page-editor/) | Page editor (Edit PDF) | 9 | 15 |
| [07-everyday](07-everyday/) | Home menus and dialogs, tag manager, recycle bin, page viewer, safety dialogs, backup and restore, app lock, updates, Google Drive, file viewer | 40 | 0, 2, 6, 7, 10–13, 16, 26 |
| [08-tool-screens](08-tool-screens/) | Every tool's own screen, Translate, Workflows | 43 | 18–25, 27 |

**Every design here is approved.** Designs 07 and 08 were made and approved on 27 November 2026 with a shared Holo screen kit (`_export/kit/`); SPEC section 3.2 maps each of their boards to its block. **SPEC section 17 holds every note from every design, word for word**, so nothing lives only on a canvas.

## How to read a design folder

- **`README.md`**: the list of boards with their pictures, and the **notes from the canvas**. The notes explain behaviour (what happens on tap, timings, edge cases). They are part of the design.
- **`boards/<Name>.png`**: what the screen looks like. Phone boards are 390 × 844 (shown at 2×).
- **`boards/<Name>.html`**: the same screen as plain HTML with the final values: sizes in px (= dp on the phone), colours, fonts, text. Read it for exact numbers; open it in a browser to see it live.
- **`source/`**: the original design source. `Main.dc.html` draws the screen; each other `.dc.html` file sets one state (its props), and `canvas.json` lists the boards and holds the notes.

Design units: 1 px in a board = 1 dp on the phone. Fonts: Roboto (UI), Noto Naskh Arabic, Noto Nastaliq Urdu, Noto Sans Kannada, Montserrat ExtraBold (logo only). Colours and components: SPEC section 3.3.

## Re-exporting after a design change

When the owner approves a changed design, export it again in the same commit (SPEC 3.1):

1. Make a working folder. Copy `_export/dc-lite.js` and `_export/render.html` into it. Put each canvas's files (`*.dc.html`, `canvas.json`) in a subfolder named like its design folder here (e.g. `03-crop/`).
2. Run `node docs/design/_export/render.cjs <workingFolder> <outFolder>`. It needs Node and Google Chrome (the Chrome path is set at the top of `render.cjs`), serves the files on 127.0.0.1 only, and renders every board to PNG and plain HTML.
3. Run `node docs/design/_export/make-readmes.cjs <workingFolder> <outFolder> docs/design` to copy them here and rebuild each README (a new design needs an entry in its `META` list first).

After any design change, also run `node docs/design/_export/make-spec-notes.cjs docs/SPEC.md` so SPEC section 17 matches the notes again.

Designs 07 and 08 are generated: their screens are data in `_export/kit/views-everyday.js` and `views-tools.js`, drawn by the shared kit (`kit-template.html`, `kit-helpers.js`, `kit-finish.js`). Change a screen there, run `node _export/kit/build.cjs _export/kit/canvas-everyday.cjs <outFolder>` (or `canvas-tools.cjs`), then export as above.
