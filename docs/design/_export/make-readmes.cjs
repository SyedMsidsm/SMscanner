// Copies rendered boards + sources into docs/design/<folder>/ and writes a README per design.
// Usage: node make-readmes.cjs <srcDir> <outDir> <repoDesignDir>
const fs = require('fs');
const path = require('path');
const [SRC, OUT, DEST] = process.argv.slice(2).map((p) => path.resolve(p));

const META = {
  'logo': { name: 'Logo', url: 'https://claude.ai/artifact/TFt3Q1U3CHmytahN99bGAq', blocks: '0', approved: 'D2 (white corners) is the approved logo: board `MergedWhite`.' },
  'opening-screen': { name: 'Opening screen', url: 'https://claude.ai/artifact/RZp8YM7aDT3hZrE7sFtmgE', blocks: '0', approved: 'The logo animation loops on the canvas; the picture shows one moment of it. See the storyboard board for the frames and SPEC 3.4 for the timings.' },
  '02-camera': { name: '02 Camera', url: 'https://claude.ai/artifact/1zyqyxR9CGj3HdtvopaE3s', blocks: '2, 3' },
  '03-crop': { name: '03 Crop', url: 'https://claude.ai/artifact/SbrLYuJNGhZCFgvCEXhvjj', blocks: '4' },
  '04-review': { name: '04 Review & filters', url: 'https://claude.ai/artifact/N8o7K5kWRM9kVYeaxvFUND', blocks: '5' },
  '05-document': { name: '05 Document', url: 'https://claude.ai/artifact/3pUeJndfvA9uCXEmXNRzh4', blocks: '6, 8' },
  '06-home': { name: '06 Home', url: 'https://claude.ai/artifact/A6QGz81JJxCG3WbancnwrM', blocks: '7, 9, 13', approved: 'Boards 1–6 are the chosen dark Holo look; board 7 is light mode; board 8 (2015 look) is kept for reference only and is not to be built.' },
  'text-view': { name: 'Text view', url: 'https://claude.ai/artifact/EZNv3YsWQChF3FBzCqovsM', blocks: '8, 20' },
  'settings': { name: 'Settings', url: 'https://claude.ai/artifact/W6EibFCYAWbNimZ5wWL1ne', blocks: '9–13, 26' },
  'tools': { name: 'Tools', url: 'https://claude.ai/artifact/R9crnkUEQcf56qoC8rBZZ7', blocks: '17–27' },
  'page-editor': { name: 'Page editor (Edit PDF)', url: 'https://claude.ai/artifact/AtgSHvzjmXXZ24cVrQJSg9', blocks: '15' },
  '07-everyday': { name: '07 Everyday screens', url: 'https://claude.ai/artifact/Em1EFCTCdqnzEzKRRyFEep', blocks: '0, 2, 6, 7, 10, 11, 12, 13, 16, 26', approved: 'Designed 27 November 2026 to fill every gap in SPEC 3.2. **Waiting for the owner’s approval**: approve this canvas (or each block’s boards) before building from it.' },
  '08-tool-screens': { name: '08 Tool screens', url: 'https://claude.ai/artifact/LWVtBSkW3miZkPRcfxAtNx', blocks: '18–25, 27', approved: 'Designed 27 November 2026: every tool’s own screen and Workflows. **Waiting for the owner’s approval**: approve this canvas (or each block’s boards) before building from it.' }
};

for (const folder of Object.keys(META)) {
  if (!fs.existsSync(path.join(SRC, folder, 'canvas.json'))) continue;
  const m = META[folder];
  const canvas = JSON.parse(fs.readFileSync(path.join(SRC, folder, 'canvas.json'), 'utf8'));
  const dest = path.join(DEST, folder);
  fs.mkdirSync(path.join(dest, 'boards'), { recursive: true });
  fs.mkdirSync(path.join(dest, 'source'), { recursive: true });
  for (const f of fs.readdirSync(path.join(SRC, folder))) {
    fs.copyFileSync(path.join(SRC, folder, f), path.join(dest, 'source', f));
  }
  const lines = [];
  lines.push(`# ${m.name}`, '');
  lines.push(`Design for SMscanner, used in block ${m.blocks} of [docs/SPEC.md](../../SPEC.md). Where this design and the spec disagree, the spec wins.`, '');
  if (m.approved) lines.push(`> ${m.approved}`, '');
  lines.push('**Files**', '');
  lines.push('- `boards/<Name>.png`: what the screen looks like (390 × 844 phone boards at 2×).');
  lines.push('- `boards/<Name>.html`: the same screen as plain HTML with every final size, colour and text. Open it in a browser or read it for exact values.');
  lines.push('- `source/`: the design source (`.dc.html` templates and `canvas.json`). `Main.dc.html` holds the screen; the other files set its state.');
  lines.push(`- Original canvas (private to the owner): ${m.url}`, '');
  lines.push('## Boards', '');
  lines.push('| # | Board | Picture | Exact HTML |', '| --- | --- | --- | --- |');
  canvas.order.forEach((b, i) => {
    const stem = b.replace(/\.dc\.html$/, '');
    const title = canvas.boards[b].title || stem;
    lines.push(`| ${i + 1} | ${title} | [${stem}.png](boards/${stem}.png) | [${stem}.html](boards/${stem}.html) |`);
    const png = path.join(OUT, folder, stem + '.png');
    const html = path.join(OUT, folder, stem + '.html');
    fs.copyFileSync(png, path.join(dest, 'boards', stem + '.png'));
    fs.copyFileSync(html, path.join(dest, 'boards', stem + '.html'));
  });
  lines.push('');
  canvas.order.forEach((b) => {
    const stem = b.replace(/\.dc\.html$/, '');
    const title = canvas.boards[b].title || stem;
    const w = canvas.boards[b].w > 400 ? 380 : 300;
    lines.push(`### ${title}`, '', `<img src="boards/${stem}.png" alt="${title.replace(/"/g, '&quot;')}" width="${w}">`, '');
  });
  const notes = Object.values(canvas.notes || {});
  if (notes.length) {
    lines.push('## Notes from the canvas', '', 'These notes explain behaviour. They are part of the design.', '');
    for (const n of notes) {
      if (n.kind === 'title1') { lines.push(`### Section: ${n.text}`, ''); continue; }
      const [first, ...rest] = String(n.text).split('\n');
      lines.push(`#### ${first}`, '');
      lines.push(rest.join('\n').trim(), '');
    }
  }
  fs.writeFileSync(path.join(dest, 'README.md'), lines.join('\n'));
  console.log(folder, canvas.order.length, 'boards');
}
