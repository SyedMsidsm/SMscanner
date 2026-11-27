// Assembles a Design canvas (project/Main.dc.html, one .dc.html per board, canvas.json) from the kit and a canvas module.
// Usage: node build.cjs <canvasModule.cjs> <outDir>
const fs = require('fs');
const path = require('path');
const here = __dirname;
const spec = require(path.resolve(process.argv[2]));
const out = path.resolve(process.argv[3]);
fs.mkdirSync(path.join(out, 'project'), { recursive: true });

const FONTS = 'https://fonts.googleapis.com/css2?family=Roboto:wght@300;400;500;700&family=Roboto+Mono:wght@500&family=Montserrat:wght@800&family=Noto+Naskh+Arabic:wght@400;500&family=Noto+Nastaliq+Urdu&family=Noto+Sans+Kannada:wght@400;500&display=swap';
const helmet = `<helmet>\n<link rel="stylesheet" href="${FONTS}">\n<style>\nbody{margin:0}\n</style>\n</helmet>`;
const template = fs.readFileSync(path.join(here, 'kit-template.html'), 'utf8');
const helpers = fs.readFileSync(path.join(here, 'kit-helpers.js'), 'utf8');
const views = fs.readFileSync(path.join(here, spec.views), 'utf8');
const finish = fs.readFileSync(path.join(here, 'kit-finish.js'), 'utf8');
const viewNames = spec.boards.map((b) => b.view);
const props = { view: { editor: 'enum', options: viewNames, default: viewNames[0], section: 'State' }, $preview: { width: 390, height: 844 } };
const attr = (s) => JSON.stringify(s).replace(/'/g, '&#39;');

const main = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>${spec.boards[0].title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
${helmet}
${template}
</x-dc>
<script type="text/x-dc" data-dc-script data-props='${attr(props)}'>
class Component extends DCLogic {
  renderVals() {
${helpers}
${views}
${finish}
  }
}
</script>
</body>
</html>
`;
fs.writeFileSync(path.join(out, 'project', 'Main.dc.html'), main);

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/"/g, '&quot;');
for (const b of spec.boards) {
  if (b.file === 'Main.dc.html') continue;
  const f = `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>${esc(b.title)}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
${helmet}
<div style="width: 390px; height: 844px">
<dc-import name="Main" view="${b.view}" hint-size="390px,844px"></dc-import>
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{"$preview":{"width":390,"height":844}}'>
class Component extends DCLogic {
  renderVals() {
    return {};
  }
}
</script>
</body>
</html>
`;
  fs.writeFileSync(path.join(out, 'project', b.file), f);
}

// layout: rows of boards, each row preceded by a title note; stickies to the right of each row
const boards = {};
const notes = {};
let y = 0;
spec.rows.forEach((r, ri) => {
  notes['t' + (ri + 1)] = { x: 0, y: y - 300, text: r.title, kind: 'title1', maxW: Math.max(1330, r.files.length * 470 - 80) };
  r.files.forEach((f, i) => {
    const b = spec.boards.find((x) => x.file === f);
    boards[f] = { x: i * 470, y, w: 390, h: 844, title: b.title };
  });
  if (r.note) notes['s' + (ri + 1)] = { x: r.files.length * 470, y, w: 520, size: 'm', fill: 'gray', text: r.note };
  y += 844 + 520;
});
const canvas = {
  v: 3,
  createdOnFiles: { v: 1, at: new Date().toISOString().replace(/\.\d+Z$/, 'Z') },
  title: spec.title,
  launch: { view: 'canvas' },
  pages: [],
  boards,
  order: spec.boards.map((b) => b.file),
  notes,
  designSystems: []
};
fs.writeFileSync(path.join(out, 'project', 'canvas.json'), JSON.stringify(canvas, null, 2));
console.log(spec.title + ': ' + spec.boards.length + ' boards, Main ' + Math.round(main.length / 1024) + ' KB');
