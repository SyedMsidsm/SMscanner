// Writes SPEC section 17 from every design canvas's notes (word for word) and the 01 Scan flow page.
// Usage: node docs/design/_export/make-spec-notes.cjs docs/SPEC.md   (replaces section 17, or adds it at the end)
const fs = require('fs');
const path = require('path');
const DESIGN = path.resolve(__dirname, '..');
const SPEC = path.resolve(process.argv[2]);

const ORDER = [
  ['logo', 'Logo', '0'],
  ['opening-screen', 'Opening screen', '0'],
  ['02-camera', '02 Camera', '2, 3, 19'],
  ['03-crop', '03 Crop', '4'],
  ['04-review', '04 Review & filters', '5'],
  ['05-document', '05 Document', '6, 8'],
  ['06-home', '06 Home', '7, 9, 13'],
  ['text-view', 'Text view', '8, 20'],
  ['settings', 'Settings', '9–13, 26'],
  ['tools', 'Tools', '17–27'],
  ['page-editor', 'Page editor (Edit PDF)', '15'],
  ['07-everyday', '07 Everyday screens', '0, 2, 6, 7, 10–13, 16, 26'],
  ['08-tool-screens', '08 Tool screens', '18–25, 27']
];

const SCAN_FLOW = `### 17.1 01 Scan flow

Folder: [\`docs/design/01-scan-flow/\`](design/01-scan-flow/) · used in blocks 2–6. The whole page, in words:

**Decided**
- Crop screen: **only when unsure**. Changeable in the camera settings panel and in Settings: Only when unsure, After every photo (exactly OKEN), or Never.
- Camera: **our own camera**. Google's scanner stays available as a backup in Settings. The page detector is chosen by testing, before building on it.
- Auto-capture: **on, with a setting**. "Auto shutter" switch in the camera settings panel, as in OKEN, and the same switch in Settings › Scanning.

**The flow at a glance:** Tap Scan → Camera (page outline + hints) → Capture (auto shutter or button) → Sharp? (no: blurry warning, retake or keep) → Auto-crop + flatten (original photo kept) → Edges sure? (no: crop screen, 8 handles, Continue) → More pages? (yes: next photo, the camera stays open) → tap the thumbnail → Review & filters (name, 7 filters, Done) → in the background: upright, OCR, searchable PDF (while you keep using the app) → Document (Add · Share · Edit PDF). Every photo is checked and auto-cropped the moment it is taken, and the camera stays open for the next page.

**The one real difference from OKEN:** in a 3-page scan where the app is unsure about page 2, OKEN goes Camera, Crop, Review for every page and you tap Add to return to the camera. SMscanner keeps the camera open and opens the crop screen only for page 2. With the crop screen set to "After every photo", SMscanner behaves exactly like OKEN.

**Screen by screen (OKEN → SMscanner)**
1. Camera. OKEN: top bar Flash · HD (photo size) · Filter · Grid · Settings; a hint over the preview ("Searching doc…", "Please move closer"); mode slider Book · To Text · Docs · ID Card · QR Code; bottom ✕ close · shutter · Import · Import Files; portrait only. SMscanner: same layout and controls; adds a live outline on the page and more hints (Hold still, Too dark, Glare); a ring fills around the shutter for about 0.8 s before auto-capture fires; Import picks photos, Import Files picks PDFs and image files.
2. Camera settings panel (gear). OKEN: four switches: Auto shutter · Auto crop images · Crop images after each scan · Mute mode. SMscanner: the same four rows, also in Settings › Scanning; "Crop images after each scan" becomes three choices (Only when unsure, the default · After every photo · Never); Auto shutter on by default.
3. Crop screen. OKEN: the whole photo with 8 handles (4 corners and the middle of each edge); a line explaining you can drag the handles now or use the crop tool later; bottom Auto Crop switch · Retake · Continue. SMscanner: same screen and buttons; adds a magnifier above your finger and handles that snap to a page edge; the outline turns red and Continue is disabled if the shape crosses itself; "Couldn't find the page edges" when no page was found. Opens when the app is unsure (default), after every photo, or never.
4. Camera after the first page. OKEN: the mode slider shrinks to the current mode only; left a back arrow; right the last page's thumbnail with a green count badge and ›, which opens Review. SMscanner: same; adds an amber dot on the thumbnail when a page needs a look (blurry, or a crop worth checking).
5. Review and filters. OKEN: back, the document name (tap to edit, e.g. "New Doc 11-10-2026 15.59"), Done; the page large with a delete button on its corner and a ‹ 1/3 › pager; "Apply to all pages" above 7 filters: No shadow (Beta) · Original · Lighten · Magic Color · Grayscale · B&W · Eco, Magic Color selected; bottom Retake · Add · Left (rotate) · Crop. SMscanner: same screen, same 7 filters in the same order, Magic Color by default; adds a one-tap name suggestion from the page once the text is read (such as "Electricity bill"); long-press to reorder pages; No shadow loses its Beta label once it passes our image tests.
6. Document. OKEN: back, name with a pencil, a select button; two-column page grid with 01, 02 badges and a dashed "Tap to add new pages" tile; bottom Add · Collage (paid) · Share · Edit PDF · More. SMscanner: same layout; Collage is free; adds text-reading progress ("Reading text, page 2 of 5") and the recognised text under More › Text; Share offers PDF, Word, TXT and JPG.
7. Page select. OKEN: "1 selected" with Select All / Deselect All, a tick on each page; bottom Share · Save to Gallery · Move · Delete · More (Copy, Collage). SMscanner: same; adds Undo after Delete.

**The five modes** (same as OKEN's slider, same order)
- Book: one photo of the open book. The app finds the spine, splits the spread into two pages and orders them left to right, or right to left for Arabic and Urdu books. The split line can be moved. Flattening curved text near the spine is a later improvement.
- To Text: the same capture, crop and Review steps. Done opens the recognised text (copy, share, edit) instead of the page grid. The document is still saved.
- Docs: the default: single pages, receipts, letters, multi-page documents.
- ID Card: a card-shaped frame with "Front" then "Back" prompts. Both sides on one A4 page at real card size, 85.6 × 54 mm, so it prints 1:1. Or two separate pages.
- QR Code: a square scanning frame; no photo is saved. The result opens straight away with the right actions (open link, join Wi-Fi, call, copy) and goes into QR history.

**After Done, in the background**
- Sideways or upside-down pages are turned upright using the direction of the text.
- The text is read (OCR) in your languages, set once in Settings: English, Arabic, Urdu and Kannada. Arabic and Urdu share an alphabet, so the list tells the app which models to use; any document can override it.
- A searchable PDF is built: the page picture plus an invisible text layer, so text can be selected, copied and found in any PDF app.
- The text goes into the app's search.
- A notification appears only if you have left the app and the work takes longer than about 10 s.

**When things go wrong**

| Situation | What happens |
| --- | --- |
| App closed or phone restarts mid-scan | Each page is saved to the app's own storage the moment it is taken. Next launch: "Continue your unfinished scan (3 pages)?" with Continue or Discard. |
| Back pressed in the camera with pages taken | "Discard 3 pages?" with Keep scanning or Discard. |
| No page in the photo | The photo is kept and the crop screen opens with the whole photo selected. |
| Dark room | The hint suggests the flash; the torch is in the flash menu. |
| Storage almost full | Under 200 MB free: a warning before scanning. Under 50 MB: scanning stops, with a note on how to free space. |
| Camera busy in another app | A message with Try again. |
| Very long document, 50+ pages | Pages are processed one at a time so memory use stays flat. |

**Still open:** where does OKEN's Continue go after cropping (section 15, Q1)?
`;

const mdNote = (text) => {
  const lines = String(text).split('\n');
  const first = lines.shift();
  const body = lines.join('\n').replace(/^\s*•\s+/gm, '- ').trim();
  return `**${first.trim()}**\n\n${body}\n`;
};

let out = `## 17. Behaviour notes from the designs

Every note from every design canvas, word for word, grouped by design (the same text is in each \`docs/design/<folder>/README.md\`). They are part of the design and part of this spec: build every behaviour they describe. Where a note and the rest of this spec disagree, the rest of this spec wins; tell the owner. Regenerate this section with \`node docs/design/_export/make-spec-notes.cjs docs/SPEC.md\` whenever a design changes.

${SCAN_FLOW}`;

ORDER.forEach(([folder, name, blocks], i) => {
  const c = JSON.parse(fs.readFileSync(path.join(DESIGN, folder, 'source', 'canvas.json'), 'utf8'));
  out += `\n### 17.${i + 2} ${name}\n\nFolder: [\`docs/design/${folder}/\`](design/${folder}/) · used in block${blocks.includes(',') || blocks.includes('–') ? 's' : ''} ${blocks}.\n\n`;
  out += '**Boards:** ' + c.order.map((b) => (c.boards[b].title || b.replace(/\.dc\.html$/, ''))).join('; ') + '\n';
  const notes = Object.values(c.notes || {}).filter((n) => n.text).sort((a, b) => (a.y - b.y) || (a.x - b.x));
  for (const n of notes) {
    if (n.kind === 'title1') out += `\n#### ${n.text}\n`;
    else out += '\n' + mdNote(n.text);
  }
});
out += '\n';

let spec = fs.readFileSync(SPEC, 'utf8');
const start = spec.indexOf('\n## 17. Behaviour notes from the designs');
if (start >= 0) spec = spec.slice(0, start);
spec = spec.replace(/\s*(---\s*)?$/, '') + '\n\n---\n\n' + out;
fs.writeFileSync(SPEC, spec);
console.log('section 17 written: ' + Math.round(out.length / 1024) + ' KB');
