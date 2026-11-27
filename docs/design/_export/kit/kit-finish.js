    // ---------- turn the chosen view into template values ----------
    const view = this.props.view ?? DEFAULT_VIEW;
    const V = VIEWS[view] || VIEWS[DEFAULT_VIEW];
    const bar = V.bar || { kind: 'none' };
    const bottom = V.bottom || { kind: 'none' };
    const FLAGS = { isHdr: false, isNote: false, isPara: false, isBanner: false, isRow: false, isField: false, isSlider: false, isSeg: false, isTiles: false, isPv: false, isProg: false, isBtns: false, isSpace: false };
    const NI = (it) => {
      const b = Object.assign({}, FLAGS);
      if (it.k === 'hdr') return Object.assign(b, { isHdr: true, text: it.text, aside: it.aside || '' });
      if (it.k === 'note') return Object.assign(b, { isNote: true, text: it.text, color: it.color || '#A8A8A8', line: it.noLine ? '0' : '1px solid #222222' });
      if (it.k === 'para') return Object.assign(b, { isPara: true, text: it.text, dir: it.dir || 'auto', st: 'margin:0;padding:' + (it.pad || '12px 16px') + ';font:' + (it.font || '400 15px/22px Roboto, sans-serif') + ';color:' + (it.color || '#E6E6E6') + ';text-align:' + (it.al || 'start') + ';' + (it.raw || '') });
      if (it.k === 'banner') {
        const tones = { amber: ['rgba(240, 176, 92, 0.14)', '#5A4420', '#F0B05C'], red: ['rgba(255, 107, 107, 0.14)', '#5A2A2A', '#FF8A80'], green: ['rgba(51, 214, 155, 0.12)', '#1F4A3A', G] };
        const t = tones[it.tone || 'amber'];
        return Object.assign(b, { isBanner: true, text: it.text, bg: t[0], edge: t[1], fg: t[2], icon: it.icon || 'i-warn', hasAct: !!it.act, act: it.act || '', hasX: !!it.x });
      }
      if (it.k === 'row') {
        const r = it.r || 'none';
        const on = !!it.on;
        const lead = it.lead || (it.icon ? 'icon' : 'none');
        return Object.assign(b, {
          isRow: true, title: it.title, sum: it.sum || '', hasSum: !!it.sum,
          role: r === 'check' ? 'checkbox' : r === 'radio' ? 'radio' : r === 'switch' ? 'switch' : 'group',
          aria: (r === 'check' || r === 'radio' || r === 'switch') ? (on ? 'true' : 'false') : undefined,
          h: it.h || (it.sum ? 72 : 56), padL: lead === 'grip' ? 12 : 16, padR: (r === 'icon' || r === 'act') ? 4 : 16,
          rowBg: it.sel ? 'rgba(51, 214, 155, 0.12)' : 'transparent', op: it.dim ? 0.4 : 1,
          leadGrip: lead === 'grip', leadNum: lead === 'num', leadIcon: lead === 'icon', leadThumb: lead === 'thumb',
          icon: it.icon || '', iconColor: it.iconColor || '#FFFFFF', num: it.num || '', tone: it.tone || '#666666', thumbBg: '#ECECEC',
          locked: !!it.locked, hasOrder: !!it.order, order: it.order || '',
          titleFont: it.titleFont || '400 17px/22px Roboto, sans-serif', titleColor: it.titleColor || '#F2F2F2', wrap: it.wrap ? 'normal' : 'nowrap',
          hasNative: !!it.native, native: it.native || '', nativeLang: it.nativeLang || '', nativeFont: it.nativeFont || '',
          sumColor: it.sumColor || '#A8A8A8',
          rCheck: r === 'check', rRadio: r === 'radio', rSwitch: r === 'switch', rChev: r === 'chev', rVal: r === 'val', rAct: r === 'act', rIcon: r === 'icon',
          on, dot: on ? 1 : 0,
          thumbLeft: on ? '42px' : '2px', thumbBgS: on ? G : '#4A4A4A', thumbColor: on ? '#06281C' : '#D0D0D0', thumbText: on ? 'ON' : 'OFF',
          val: it.val || '', act: it.act || '', actColor: it.actColor || G, rIconId: it.rIconId || 'i-more', rIconLabel: it.rIconLabel || 'More'
        });
      }
      if (it.k === 'field') {
        const has = it.value != null && it.value !== '';
        return Object.assign(b, {
          isField: true, label: it.label,
          shown: has ? (it.secret ? '•'.repeat(String(it.value).length) : it.value) : (it.ph || ''),
          valColor: has ? '#F2F2F2' : '#6A6A6A', font: it.font || '400 17px Roboto, sans-serif', spacing: it.secret ? '0.25em' : 'normal',
          under: it.err ? '2px solid #FF6B6B' : it.focus ? '2px solid ' + G : '1px solid #6A6A6A',
          labelColor: it.err ? '#FF8A80' : it.focus ? G : '#A8A8A8',
          hasHelp: !!(it.help || it.err), help: it.err || it.help || '', helpColor: it.err ? '#FF8A80' : '#A8A8A8',
          hasEye: !!it.eye, hasSuffix: !!it.suffix, suffix: it.suffix || '', line: it.noLine ? '0' : '1px solid #222222'
        });
      }
      if (it.k === 'slider') return Object.assign(b, { isSlider: true, label: it.label, val: it.val, pct: it.pct });
      if (it.k === 'seg') return Object.assign(b, { isSeg: true, opts: it.opts.map((t, i) => ({ t, aria: i === it.on ? 'true' : 'false', color: i === it.on ? G : '#BDBDBD', line: i === it.on ? G : 'transparent' })) });
      if (it.k === 'tiles') return Object.assign(b, {
        isTiles: true, cols: it.cols || 4, tileH: it.tileH || 104, gw: it.gw || 44, gh: it.gh || 58,
        opts: it.opts.map((t) => ({ label: t.label, aria: t.on ? 'true' : 'false', edge: t.on ? G : '#2A2A2A', bg: t.on ? 'rgba(51, 214, 155, 0.1)' : '#141414', color: t.on ? G : '#D0D0D0', ovs: flat(t.ovs || []) }))
      });
      if (it.k === 'pv') return Object.assign(b, { isPv: true, h: it.h, bg: it.bg || 'transparent', line: it.line || '0', alt: it.alt || '', ovs: flat(it.ovs) });
      if (it.k === 'prog') return Object.assign(b, { isProg: true, label: it.label, pct: it.pct, meta: it.meta || '' });
      if (it.k === 'btns') return Object.assign(b, {
        isBtns: true, justify: it.justify || 'flex-end', line: it.line || '1px solid #222222',
        btns: it.btns.map((x) => (typeof x === 'string' ? { t: x } : x)).map((x) => ({ t: x.t, hasIcon: !!x.icon, icon: x.icon || '', bg: x.primary ? '#0F7A55' : 'transparent', color: x.primary ? '#FFFFFF' : (x.color || G), edge: x.primary ? '0' : (x.outline ? '1.5px solid ' + G : '0') }))
      });
      if (it.k === 'space') return Object.assign(b, { isSpace: true, h: it.h });
      return b;
    };
    const ND = (d) => {
      const base = { isPara: false, isOpt: false, isField: false, isProg: false };
      if (d.k === 'p') return Object.assign(base, { isPara: true, text: d.text, dir: d.dir || 'auto', pad: d.small ? '0 18px 14px' : '16px 18px 12px', font: d.small ? '400 13px/18px Roboto, sans-serif' : '400 15px/22px Roboto, sans-serif', color: d.small ? '#A8A8A8' : (d.color || '#E6E6E6') });
      if (d.k === 'opt') {
        const on = !!d.on;
        return Object.assign(base, {
          isOpt: true, t: d.t, hasSub: !!d.sub, sub: d.sub || '', h: d.sub ? 64 : 52, op: d.dim ? 0.4 : 1,
          radio: !!d.radio, check: !!d.check, on, dot: on ? 1 : 0,
          role: d.radio ? 'radio' : d.check ? 'checkbox' : 'button', aria: (d.radio || d.check) ? (on ? 'true' : 'false') : undefined,
          hasIcon: !!d.icon, icon: d.icon || '', hasNative: !!d.native, native: d.native || '', nativeLang: d.nativeLang || '', nativeFont: d.nativeFont || ''
        });
      }
      if (d.k === 'field') return Object.assign(base, {
        isField: true, label: d.label, shown: d.secret ? '•'.repeat(String(d.value || '').length) : (d.value || ''), font: d.font || '400 17px Roboto, sans-serif',
        spacing: d.secret ? '0.25em' : 'normal', under: d.err ? '2px solid #FF6B6B' : '2px solid ' + G, selBg: d.selected ? 'rgba(51, 214, 155, 0.35)' : 'transparent',
        hasEye: !!d.eye, hasHelp: !!(d.help || d.err), help: d.err || d.help || '', helpColor: d.err ? '#FF8A80' : '#A8A8A8'
      });
      if (d.k === 'prog') return Object.assign(base, { isProg: true, label: d.label, pct: d.pct, left: d.left || '', right: d.right || '' });
      return base;
    };

    const iconsRight = (list) => (list || []).map((x, i, a) => ({ icon: x.icon, label: x.label || '', color: x.color || '#FFFFFF', x: 338 - (a.length - 1 - i) * 48 }));
    const barIcons = iconsRight(bar.icons);
    const firstIconX = barIcons.length ? barIcons[0].x : 386;
    const hasBottom = bottom.kind !== 'none';
    const bodyTop = bar.kind === 'none' ? 28 + (V.topPad || 0) : bar.kind === 'home' ? 136 : 84;
    const dlg = V.dialog;
    const menu = V.menu;
    const snack = V.snack;
    const doneDis = !!bar.doneDisabled;
    return {
      bg: V.bg || '#0C0C0C',
      barUp: bar.kind === 'up', barHome: bar.kind === 'home', barDone: bar.kind === 'done', barSelect: bar.kind === 'select', barSearch: bar.kind === 'search',
      title: bar.title || '', sub: bar.sub || '', hasSub: !!bar.sub, query: bar.query || '', homeFilter: bar.filter || 'All docs',
      titleTop: bar.sub ? 7 : 16, titleW: Math.max(120, firstIconX - 70), backLabel: bar.backLabel || 'Back', barIcons,
      cancelLabel: bar.cancel || 'CANCEL', doneLabel: bar.done || 'DONE', doneColor: doneDis ? '#6A6A6A' : '#FFFFFF', doneTick: doneDis ? '#6A6A6A' : G,
      bodyTop, bodyH: (hasBottom ? 774 : 844) - bodyTop,
      items: (V.items || []).map(NI),
      botBtn: bottom.kind === 'btn', botLabel: bottom.label || '', botIcon: bottom.icon || 'i-check', botDisabled: !!bottom.dis,
      botColor: bottom.dis ? '#6A6A6A' : '#FFFFFF', botTick: bottom.dis ? '#6A6A6A' : G,
      botBar: bottom.kind === 'bar', botCols: (bottom.items || []).length || 1,
      botItems: (bottom.items || []).map((x) => ({ t: x.t, icon: x.icon, color: x.on ? G : (x.dim ? '#5A5A5A' : '#F2F2F2') })),
      botNav: bottom.kind === 'nav',
      hasSnack: !!snack, snackText: snack ? snack.text : '', snackAct: snack ? (snack.act || 'UNDO') : '', snackTop: hasBottom ? 712 : 782,
      hasMenu: !!menu, menuX: menu ? menu.x : 0, menuY: menu ? menu.y : 0, menuW: menu ? menu.w : 200,
      menuItems: menu ? menu.items.map((m, i, a) => ({ t: m.t, hasSub: !!m.sub, sub: m.sub || '', on: !!m.on, hasCount: m.count != null, count: m.count != null ? String(m.count) : '', color: m.danger ? '#FF8A80' : (m.green ? G : '#F2F2F2'), line: (m.sep || i === a.length - 1) ? (m.sep ? '1px solid #3A3A3A' : '0') : '0' })) : [],
      hasDlg: !!dlg, dlgTitle: dlg ? dlg.title : '', dlgTop: dlg ? (dlg.top || 250) : 0,
      dlgItems: dlg ? (dlg.items || []).map(ND) : [],
      dlgCols: dlg ? Math.max(1, (dlg.btns || []).length) : 1,
      dlgBtns: dlg ? (dlg.btns || []).map((t, i, a) => ({ t: typeof t === 'string' ? t : t.t, color: (typeof t === 'object' && t.dim) ? '#6A6A6A' : '#FFFFFF', edge: i < a.length - 1 ? '1px solid #2A2A2A' : '0' })) : []
    };
