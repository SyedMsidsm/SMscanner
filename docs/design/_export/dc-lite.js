// Minimal renderer for SMscanner's .dc.html design boards.
// Supports what the boards use: {{ dotted.lookups }}, {{ true|false }}, <sc-if value>,
// <sc-for list as>, <dc-import name ...props>, <helmet>, and the DCLogic renderVals() class.
(async function () {
  const q = new URLSearchParams(location.search);
  const dir = q.get('c');
  const board = q.get('b');
  const cache = {};
  const added = new Set();
  class DCLogic { constructor(props) { this.props = props; } }

  async function load(name) {
    if (!cache[name]) {
      const res = await fetch('/' + dir + '/' + name);
      cache[name] = new DOMParser().parseFromString(await res.text(), 'text/html');
    }
    return cache[name];
  }
  const camel = (s) => s.replace(/-([a-z])/g, (m, c) => c.toUpperCase());
  function evalExpr(e, scope) {
    e = e.trim();
    if (e === 'true') return true;
    if (e === 'false') return false;
    if (e === 'null') return null;
    if (/^-?\d+(\.\d+)?$/.test(e)) return Number(e);
    const parts = e.split('.');
    let v = scope[parts[0]];
    for (let i = 1; i < parts.length && v != null; i++) v = v[parts[i]];
    return v;
  }
  const HOLE = /\{\{([^}]*)\}\}/g;
  const interp = (str, scope) => str.replace(HOLE, (m, e) => { const v = evalExpr(e, scope); return v == null ? '' : String(v); });
  const single = (str) => { const m = str.match(/^\s*\{\{([^}]*)\}\}\s*$/); return m ? m[1] : null; };

  function addHelmet(doc) {
    const h = doc.querySelector('helmet');
    if (!h) return;
    for (const el of h.children) {
      const key = el.outerHTML;
      if (added.has(key)) continue;
      added.add(key);
      document.head.appendChild(document.importNode(el, true));
    }
  }

  async function renderFile(name, props) {
    const doc = await load(name);
    addHelmet(doc);
    const sc = doc.querySelector('script[type="text/x-dc"]');
    const defaults = {};
    try {
      const dp = JSON.parse(sc.getAttribute('data-props') || '{}');
      for (const [k, v] of Object.entries(dp)) {
        if (k[0] !== '$' && v && typeof v === 'object' && 'default' in v) defaults[k] = v.default;
      }
    } catch (e) { /* no defaults */ }
    const allProps = Object.assign({}, defaults, props);
    const Comp = new Function('DCLogic', sc.textContent + '\n;return Component;')(DCLogic);
    const vals = new Comp(allProps).renderVals() || {};
    const scope = Object.assign({}, vals);
    const root = doc.querySelector('x-dc');
    const out = document.createDocumentFragment();
    for (const n of root.childNodes) {
      if (n.nodeType === 1 && n.localName === 'helmet') continue;
      await renderNode(n, scope, out);
    }
    return out;
  }

  async function renderNode(n, scope, parent) {
    if (n.nodeType === 3) { parent.appendChild(document.createTextNode(interp(n.nodeValue, scope))); return; }
    if (n.nodeType !== 1) return;
    const tag = n.localName;
    if (tag === 'sc-if') {
      const e = single(n.getAttribute('value') || '');
      if (e != null && evalExpr(e, scope)) for (const c of n.childNodes) await renderNode(c, scope, parent);
      return;
    }
    if (tag === 'sc-for') {
      const e = single(n.getAttribute('list') || '');
      const list = e != null ? evalExpr(e, scope) : [];
      const as = n.getAttribute('as') || 'item';
      for (const it of (list || [])) {
        const s = Object.assign({}, scope, { [as]: it });
        for (const c of n.childNodes) await renderNode(c, s, parent);
      }
      return;
    }
    if (tag === 'dc-import') {
      const props = {};
      let name = 'Main';
      for (const a of n.attributes) {
        if (a.name === 'name') { name = a.value; continue; }
        if (a.name.startsWith('hint-')) continue;
        const e = single(a.value);
        props[camel(a.name)] = e != null ? evalExpr(e, scope) : interp(a.value, scope);
      }
      parent.appendChild(await renderFile(name.endsWith('.dc.html') ? name : name + '.dc.html', props));
      return;
    }
    const ns = n.namespaceURI;
    const el = ns && ns !== 'http://www.w3.org/1999/xhtml' ? document.createElementNS(ns, n.localName) : document.createElement(n.localName);
    for (const a of n.attributes) {
      if (a.name.startsWith('hint-')) continue;
      const e = single(a.value);
      let v;
      if (e != null) {
        v = evalExpr(e, scope);
        if (v === false || v == null) continue;
        if (v === true) v = '';
      } else {
        v = interp(a.value, scope);
      }
      if (a.namespaceURI) el.setAttributeNS(a.namespaceURI, a.name, String(v));
      else el.setAttribute(a.name, String(v));
    }
    for (const c of n.childNodes) await renderNode(c, scope, el);
    parent.appendChild(el);
  }

  try {
    const doc = await load(board);
    document.title = (doc.querySelector('title') || {}).textContent || board;
    document.body.appendChild(await renderFile(board, {}));
  } catch (err) {
    document.body.textContent = 'Render error: ' + err;
  }
  for (const s of document.querySelectorAll('script')) s.remove();
  await document.fonts.ready;
  const html = '<!doctype html>\n<!-- Rendered from docs/design source by the SMscanner design export. Values here are final (no template holes). -->\n' + document.documentElement.outerHTML;
  await fetch('/__save?c=' + encodeURIComponent(dir) + '&b=' + encodeURIComponent(board), { method: 'POST', body: html });
  document.documentElement.setAttribute('data-rendered', '1');
})();
