    const G = '#33D69B';
    const AR = "'Noto Naskh Arabic', serif";
    const UR = "'Noto Nastaliq Urdu', serif";
    const KN = "'Noto Sans Kannada', sans-serif";

    // ---------- overlays (absolutely placed pieces inside previews and tiles) ----------
    const O = (x, y, w, h, p) => {
      p = p || {};
      const al = { left: 'flex-start', center: 'center', right: 'flex-end' }[p.al || 'center'];
      const va = { top: 'flex-start', center: 'center', bottom: 'flex-end' }[p.va || 'center'];
      let s = 'position:absolute;left:' + x + 'px;top:' + y + 'px;width:' + w + 'px;height:' + h + 'px;box-sizing:border-box;display:flex;align-items:' + va + ';justify-content:' + al + ';';
      if (p.bg) s += 'background:' + p.bg + ';';
      if (p.bd) s += 'border:' + p.bd + ';';
      if (p.r != null) s += 'border-radius:' + p.r + 'px;';
      s += 'color:' + (p.c || '#F2F2F2') + ';';
      s += 'font:' + (p.fw || 400) + ' ' + (p.fs || 13) + 'px/' + (p.lh || 1.25) + ' ' + (p.ff || 'Roboto, sans-serif') + ';';
      if (p.ls) s += 'letter-spacing:' + p.ls + ';';
      if (p.pad) s += 'padding:' + p.pad + ';';
      if (p.rot) s += 'transform:rotate(' + p.rot + 'deg);';
      if (p.op != null) s += 'opacity:' + p.op + ';';
      if (p.sh) s += 'box-shadow:' + p.sh + ';';
      if (p.z) s += 'z-index:' + p.z + ';';
      s += 'text-align:' + (p.al || 'center') + ';white-space:' + (p.wrap ? 'normal' : 'nowrap') + ';overflow:hidden;';
      if (p.raw) s += p.raw;
      return {
        st: s, tx: p.tx || '', dir: p.dir || 'auto',
        hasIc: !!p.ic, ic: p.ic || '', icvb: p.ic === 'logoK' ? '0 0 1024 1024' : '0 0 24 24', icw: p.ic === 'logoK' ? 1024 : 24,
        hasPath: !!p.d, d: p.d || '', vb: p.vb || ('0 0 ' + w + ' ' + h), pc: p.pc || '#1F3F9A', pw: p.pw || 2
      };
    };
    const flat = (a) => a.reduce((acc, v) => acc.concat(Array.isArray(v) ? flat(v) : [v]), []);

    // A white page with a coloured heading bar and grey text lines.
    const WIDTHS = [1, 0.86, 0.94, 0.7, 0.9, 0.62, 0.97, 0.8, 0.88, 0.55, 0.93, 0.75];
    const sheet = (x, y, w, h, p) => {
      p = p || {};
      const out = [O(x, y, w, h, { bg: p.paper || '#FFFFFF', bd: p.bd || '0', sh: p.sh || '0 2px 6px rgba(0,0,0,0.45)' })];
      const padX = Math.max(4, Math.round(w * 0.1));
      const lh = Math.max(2, Math.round(h * 0.012));
      out.push(O(x + padX, y + Math.round(h * 0.08), Math.round(w * 0.45), Math.max(3, Math.round(h * 0.03)), { bg: p.tone || '#1F6F52' }));
      const n = p.lines != null ? p.lines : Math.max(3, Math.floor(h / 16));
      const top = y + Math.round(h * 0.2);
      const span = Math.round(h * 0.7);
      for (let i = 0; i < n; i++) {
        const ly = top + Math.round((span / n) * i);
        out.push(O(x + padX, ly, Math.round((w - padX * 2) * WIDTHS[i % WIDTHS.length]), lh, { bg: p.ink || '#BDBDBD' }));
      }
      return out;
    };
    // A labelled page tile for page grids (num, selected, rotation, added badge).
    const pageCell = (x, y, p) => {
      const w = 96, h = 124;
      const out = [];
      if (p.add) {
        out.push(O(x, y, w, h, { bd: '2px dashed #5A5A5A', c: '#A8A8A8', fs: 12, wrap: true, tx: p.addLabel || 'Add pages', pad: '8px' }));
        return out;
      }
      out.push(sheet(x, y, w, h, { tone: p.tone, lines: 6 }));
      if (p.rot) out.push(O(x + w - 30, y + h - 30, 24, 24, { bg: '#1C1C1C', c: '#FFFFFF', r: 12, ic: p.rot > 0 ? 'i-rotr' : 'i-rotl', pad: '4px' }));
      if (p.on) {
        out.push(O(x - 3, y - 3, w + 6, h + 6, { bd: '3px solid ' + G }));
        out.push(O(x + w - 26, y + 4, 22, 22, { bg: G, c: '#06281C', ic: 'i-check', pad: '3px' }));
      }
      if (p.lift) out.push(O(x - 3, y - 3, w + 6, h + 6, { bd: '2px solid #FFFFFF', sh: '0 12px 24px rgba(0,0,0,0.7)' }));
      out.push(O(x, y + h + 4, w, 18, { c: p.on ? G : '#A8A8A8', fs: 12, fw: 500, tx: p.label || String(p.n).padStart(2, '0') }));
      return out;
    };
    const pageGrid = (cells, p) => {
      p = p || {};
      const cols = 3, cw = 120, x0 = 15, y0 = p.y0 || 14, rowH = p.rowH || 156;
      const ovs = cells.map((c, i) => pageCell(x0 + (i % cols) * cw + 12, y0 + Math.floor(i / cols) * rowH, c));
      const rows = Math.ceil(cells.length / cols);
      return { k: 'pv', h: p.h || (y0 + rows * rowH + 4), ovs: flat(ovs), alt: p.alt || 'Pages of the document', bg: 'transparent' };
    };

    // ---------- items ----------
    const hdr = (text, aside) => ({ k: 'hdr', text, aside });
    const note = (text, p) => Object.assign({ k: 'note', text }, p || {});
    const para = (text, p) => Object.assign({ k: 'para', text }, p || {});
    const row = (title, sum, p) => Object.assign({ k: 'row', title, sum }, p || {});
    const field = (label, value, p) => Object.assign({ k: 'field', label, value }, p || {});
    const slider = (label, val, pct) => ({ k: 'slider', label, val, pct });
    const seg = (opts, on) => ({ k: 'seg', opts, on });
    const tiles = (opts, p) => Object.assign({ k: 'tiles', opts }, p || {});
    const pv = (h, ovs, p) => Object.assign({ k: 'pv', h, ovs }, p || {});
    const prog = (label, pct, meta) => ({ k: 'prog', label, pct, meta });
    const banner = (text, p) => Object.assign({ k: 'banner', text }, p || {});
    const btns = (list, p) => Object.assign({ k: 'btns', btns: list }, p || {});
    const space = (h) => ({ k: 'space', h });
    const doc = (name, meta, tone, p) => row(name, meta, Object.assign({ lead: 'thumb', tone, h: 76, titleFont: '400 16px/21px Roboto, sans-serif' }, p || {}));

    // dialog pieces
    const dp = (text, p) => Object.assign({ k: 'p', text }, p || {});
    const dsmall = (text, p) => Object.assign({ k: 'p', text, small: true }, p || {});
    const dopt = (t, sub, p) => Object.assign({ k: 'opt', t, sub }, p || {});
    const dfield = (label, value, p) => Object.assign({ k: 'field', label, value }, p || {});
    const dprog = (label, pct, left, right) => ({ k: 'prog', label, pct, left, right });

    // shared backdrops
    const HOME_DOCS = [
      doc('Al Noor Stationery invoice 2026-0418', '27 Nov 2026 · 3 pages', '#1F6F52', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More' }),
      doc('Electricity bill – EWA', '10 Nov 2026 · 2 pages', '#1565C0', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More' }),
      doc('Passport copy', '08 Nov 2026 · 1 page', '#5D4037', { locked: true, r: 'icon', rIconId: 'i-more', rIconLabel: 'More' }),
      doc('فاتورة الكهرباء', '05 Nov 2026 · 1 page', '#1565C0', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More', titleFont: "500 16px/22px " + AR }),
      doc('ಕನ್ನಡ ಪಾಠ – ಅಧ್ಯಾಯ 3', '04 Nov 2026 · 12 pages', '#6A1B9A', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More', titleFont: "500 15px/22px " + KN }),
      doc('کرایہ نامہ – دکان', '02 Nov 2026 · 4 pages', '#8D6E63', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More', titleFont: "400 15px/28px " + UR }),
      doc('Whiteboard – supplier meeting', '01 Nov 2026 · 1 page', '#455A64', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More' }),
      doc('School notice', '30 Oct 2026 · 2 pages', '#8A5A2B', { r: 'icon', rIconId: 'i-more', rIconLabel: 'More' })
    ];
    const home = (extra) => Object.assign({ bar: { kind: 'home', filter: 'All docs (8)' }, items: HOME_DOCS, bottom: { kind: 'nav' } }, extra || {});
