// Renders every design board to PNG (via headless Chrome) and to a static HTML file.
// Usage: node render.js <srcDir> <outDir>
const http = require('http');
const fs = require('fs');
const path = require('path');
const { execFile } = require('child_process');

const SRC = path.resolve(process.argv[2]);
const OUT = path.resolve(process.argv[3]);
const CHROME = 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const PROFILES = path.join(path.dirname(OUT), 'profiles');
const PARALLEL = 4;
const SCALE = 2;
const MIME = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.json': 'application/json' };

const server = http.createServer((req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1');
  if (req.method === 'POST' && url.pathname === '/__save') {
    const c = url.searchParams.get('c');
    const b = url.searchParams.get('b');
    if (!/^[\w.-]+$/.test(c) || !/^[\w.-]+\.dc\.html$/.test(b)) { res.writeHead(400); res.end(); return; }
    const chunks = [];
    req.on('data', (d) => chunks.push(d));
    req.on('end', () => {
      const dir = path.join(OUT, c);
      fs.mkdirSync(dir, { recursive: true });
      fs.writeFileSync(path.join(dir, b.replace(/\.dc\.html$/, '.html')), Buffer.concat(chunks));
      res.writeHead(204); res.end();
    });
    return;
  }
  const file = path.join(SRC, decodeURIComponent(url.pathname));
  if (!file.startsWith(SRC) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404); res.end(); return; }
  res.writeHead(200, { 'Content-Type': MIME[path.extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-store' });
  fs.createReadStream(file).pipe(res);
});

function run(args) {
  return new Promise((resolve) => execFile(CHROME, args, { timeout: 90000 }, (err, so, se) => resolve({ err, se })));
}

server.listen(0, '127.0.0.1', async () => {
  const port = server.address().port;
  const jobs = [];
  for (const c of fs.readdirSync(SRC)) {
    const cj = path.join(SRC, c, 'canvas.json');
    if (!fs.existsSync(cj)) continue;
    const canvas = JSON.parse(fs.readFileSync(cj, 'utf8'));
    for (const b of canvas.order) {
      const { w, h } = canvas.boards[b];
      jobs.push({ c, b, w, h });
    }
  }
  console.log(`port ${port}, ${jobs.length} boards`);
  let next = 0, done = 0, failed = 0;
  async function worker(i) {
    const profile = path.join(PROFILES, 'p' + i);
    while (next < jobs.length) {
      const j = jobs[next++];
      const dir = path.join(OUT, j.c);
      fs.mkdirSync(dir, { recursive: true });
      const png = path.join(dir, j.b.replace(/\.dc\.html$/, '.png'));
      const url = `http://127.0.0.1:${port}/render.html?c=${encodeURIComponent(j.c)}&b=${encodeURIComponent(j.b)}`;
      const r = await run(['--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', '--no-default-browser-check',
        `--user-data-dir=${profile}`, `--force-device-scale-factor=${SCALE}`, `--window-size=${j.w},${j.h}`,
        '--virtual-time-budget=15000', `--screenshot=${png}`, url]);
      const ok = fs.existsSync(png) && fs.existsSync(png.replace(/\.png$/, '.html'));
      if (!ok) { failed++; console.log('FAILED', j.c, j.b, r.err ? String(r.err).slice(0, 200) : ''); }
      done++;
      if (done % 10 === 0) console.log(`${done}/${jobs.length}`);
    }
  }
  await Promise.all(Array.from({ length: PARALLEL }, (_, i) => worker(i)));
  console.log(`finished: ${done - failed} ok, ${failed} failed`);
  server.close();
});
