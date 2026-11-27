    const DEFAULT_VIEW = 'split';

    // ---------- shared pieces for tool screens ----------
    const up = (title, sub, icons) => ({ kind: 'up', title, sub, icons });
    const chosen = (name, meta, tone, p) => doc(name, meta, tone, Object.assign({ r: 'act', act: 'CHANGE' }, p || {}));
    const picCell = (x, y, n, shade) => [
      O(x, y, 96, 96, { bg: 'linear-gradient(150deg, ' + shade + ', #2A2A2A)', c: 'rgba(255,255,255,0.55)', ic: 'i-img', pad: '30px' }),
      O(x - 7, y - 7, 22, 22, { bg: G, c: '#06281C', fw: 700, fs: 12, tx: String(n) })
    ];
    const card = (x, y, w, h, label) => [
      O(x, y, w, h, { bg: 'linear-gradient(135deg, #DDE6EE, #B9C7D3)', r: 6, bd: '1px solid #8A9BA8' }),
      O(x + 6, y + 8, Math.round(h * 0.42), Math.round(h * 0.52), { bg: '#8FA3B3', r: 2 }),
      O(x + Math.round(h * 0.42) + 12, y + 10, Math.round(w * 0.45), 4, { bg: '#5A6B78' }),
      O(x + Math.round(h * 0.42) + 12, y + 20, Math.round(w * 0.35), 3, { bg: '#7A8B98' }),
      O(x + Math.round(h * 0.42) + 12, y + 28, Math.round(w * 0.4), 3, { bg: '#7A8B98' }),
      O(x, y + h + 2, w, 14, { c: '#6A6A6A', fs: 9, tx: label })
    ];
    const posTile = (label, px, py, on) => ({ label, on, ovs: [O(0, 0, 30, 40, { bg: '#FFFFFF' }), O(px, py, 8, 5, { bg: on ? G : '#5A5A5A' })] });
    const layoutTile = (label, rects, on) => ({ label, on, ovs: [O(0, 0, 44, 58, { bg: '#FFFFFF' })].concat(rects.map((r) => O(r[0], r[1], r[2], r[3], { bg: on ? '#6FCFA9' : '#9A9A9A' }))) });
    const textScreenUrdu = () => ({
      bar: up('Text', 'کرایہ نامہ – دکان', [{ icon: 'i-search', label: 'Find' }, { icon: 'i-more', label: 'More' }]),
      items: [
        hdr('PAGE 1'),
        para('کرایہ نامہ – دکان', { dir: 'rtl', font: '400 22px/44px ' + UR, al: 'right' }),
        para('یہ معاہدہ یکم نومبر ۲۰۲۶ کو دکان نمبر ۱۴، مین مارکیٹ کے مالک اور کرایہ دار کے درمیان طے پایا۔', { dir: 'rtl', font: '400 18px/40px ' + UR, al: 'right' }),
        para('ماہانہ کرایہ ۲۵۰ دینار ہے جو ہر مہینے کی ۵ تاریخ تک ادا کیا جائے گا۔', { dir: 'rtl', font: '400 18px/40px ' + UR, al: 'right' })
      ],
      bottom: { kind: 'bar', items: [{ t: 'Copy all', icon: 'i-copy' }, { t: 'Share', icon: 'i-share' }, { t: 'Save as', icon: 'i-dl' }] }
    });
    const workflowsList = () => ({
      bar: up('Workflows'),
      items: [
        hdr('READY-MADE'),
        row('Email-ready', 'Make searchable → Compress (under 5 MB)', { icon: 'i-flow', iconColor: G, r: 'icon', rIconId: 'i-play', rIconLabel: 'Run' }),
        row('Office copy', 'Page numbers → Watermark “COPY” → Protect', { icon: 'i-flow', iconColor: G, r: 'icon', rIconId: 'i-play', rIconLabel: 'Run' }),
        row('Receipt', 'Magic Color → Make searchable → Tag “Receipts” → Name with the date', { icon: 'i-flow', iconColor: G, r: 'icon', rIconId: 'i-play', rIconLabel: 'Run', h: 90, wrap: true }),
        row('Read in English', 'To text → Translate to English → Save as Word', { icon: 'i-flow', iconColor: G, r: 'icon', rIconId: 'i-play', rIconLabel: 'Run' }),
        hdr('YOUR WORKFLOWS'),
        row('Send to accountant', 'Merge → Compress (under 2 MB) → Protect', { icon: 'i-flow', iconColor: G, r: 'icon', rIconId: 'i-play', rIconLabel: 'Run' }),
        note('Tap a workflow to see or change its steps. ▶ runs it on the documents you pick.')
      ],
      bottom: { kind: 'btn', label: 'NEW WORKFLOW', icon: 'i-plus' }
    });
    const workflowEdit = () => ({
      bar: { kind: 'done', cancel: 'CANCEL', done: 'SAVE' },
      items: [
        field('Name', 'Send to accountant'),
        hdr('STEPS', '3 of 5'),
        row('Merge', 'In the order you pick the documents', { lead: 'grip', r: 'icon', rIconId: 'i-more', rIconLabel: 'Step options' }),
        row('Compress', 'Under 2 MB', { lead: 'grip', r: 'icon', rIconId: 'i-more', rIconLabel: 'Step options' }),
        row('Protect', 'Password asked each time it runs', { lead: 'grip', r: 'icon', rIconId: 'i-more', rIconLabel: 'Step options' }),
        row('Add a step', null, { icon: 'i-plus', iconColor: G, titleColor: G }),
        note('Steps run from top to bottom. Drag the grip to reorder. The result is a new document; the originals stay.')
      ]
    });
    const redactBase = (extra) => Object.assign({
      bar: { kind: 'done', cancel: 'CANCEL', done: 'REDACT' },
      items: [
        banner('Redacting removes what is under the boxes for good. It works on a copy.', { tone: 'amber', icon: 'i-warn' }),
        pv(470, [
          sheet(45, 16, 300, 424, { tone: '#1565C0', lines: 20 }),
          O(75, 138, 150, 14, { bg: '#000000' }),
          O(75, 221, 210, 14, { bg: '#000000' }),
          O(170, 324, 120, 14, { bg: '#000000' }),
          O(166, 318, 128, 26, { bd: '2px dashed ' + G }),
          O(160, 312, 12, 12, { bg: G, r: 6 }), O(288, 312, 12, 12, { bg: G, r: 6 }), O(160, 338, 12, 12, { bg: G, r: 6 }), O(288, 338, 12, 12, { bg: G, r: 6 }),
          O(298, 300, 22, 22, { bg: '#1C1C1C', r: 11, c: '#FFFFFF', ic: 'i-close', pad: '5px' })
        ], { bg: '#141414', alt: 'Page with three black redaction boxes' }),
        seg(['MARK TEXT', 'DRAW BOX'], 0),
        note('3 areas marked on page 1 of 2 · swipe for the next page')
      ]
    }, extra || {});
    const comparePages = () => {
      const left = sheet(20, 30, 165, 232, { tone: '#5B4B8A', lines: 14 });
      const right = sheet(205, 30, 165, 232, { tone: '#5B4B8A', lines: 14 });
      return [
        O(20, 6, 165, 20, { fs: 12, c: '#A8A8A8', tx: '2025 · page 2' }), O(205, 6, 165, 20, { fs: 12, c: '#A8A8A8', tx: '2026 · page 2' }),
        left, right,
        O(34, 104, 120, 12, { bg: 'rgba(240, 176, 92, 0.6)' }), O(219, 104, 120, 12, { bg: 'rgba(240, 176, 92, 0.6)' }),
        O(34, 186, 130, 12, { bg: 'rgba(255, 107, 107, 0.55)' }),
        O(219, 152, 130, 26, { bg: 'rgba(51, 214, 155, 0.5)' }),
        O(22, 274, 346, 18, { fs: 11.5, c: '#A8A8A8', tx: 'Amber: changed · Red: removed · Green: added' })
      ];
    };

    const VIEWS = {
      // ---------------- Organize ----------------
      split: {
        bar: up('Split PDF'),
        items: [
          hdr('DOCUMENT'),
          chosen('Rent agreement 2026', '10 pages · 1.8 MB', '#5B4B8A'),
          hdr('SPLIT'),
          row('By page ranges', null, { r: 'radio', on: true }),
          field('Ranges', '1-3, 4-10', { focus: true }),
          row('Every few pages', null, { r: 'radio' }),
          row('Every page', null, { r: 'radio' }),
          hdr('RESULT', '2 documents'),
          row('Rent agreement 2026 (1)', 'Pages 1–3 · 3 pages', { lead: 'num', num: '1' }),
          row('Rent agreement 2026 (2)', 'Pages 4–10 · 7 pages', { lead: 'num', num: '2' }),
          row('Keep the original', null, { r: 'check', on: true })
        ],
        bottom: { kind: 'btn', label: 'SPLIT INTO 2 DOCUMENTS' }
      },
      removePages: {
        bar: { kind: 'select', title: '2 selected', icons: [{ icon: 'i-selall', label: 'Select all' }] },
        items: [
          note('Tick the pages to remove. The result is a new document; the original stays.'),
          pageGrid([1, 2, 3, 4, 5, 6, 7, 8, 9].map((n) => ({ n, tone: '#1565C0', on: n === 3 || n === 7 })))
        ],
        bottom: { kind: 'btn', label: 'REMOVE 2 PAGES', icon: 'i-del' }
      },
      extractPages: {
        bar: { kind: 'select', title: '3 selected', icons: [{ icon: 'i-selall', label: 'Select all' }] },
        items: [
          note('Tick the pages to copy into a new document. The original stays as it is.'),
          pageGrid([1, 2, 3, 4, 5, 6, 7, 8, 9].map((n) => ({ n, tone: '#5B4B8A', on: n === 2 || n === 5 || n === 6 })))
        ],
        bottom: { kind: 'btn', label: 'EXTRACT 3 PAGES', icon: 'i-page' }
      },
      organizePages: {
        bar: { kind: 'done', cancel: 'CANCEL', done: 'SAVE' },
        items: [
          note('Drag a page to move it. Tap pages to select them, then rotate, delete or add a blank page after them.'),
          pageGrid([{ n: 1 }, { n: 2 }, { n: 3, on: true }, { n: 5 }, { n: 4, lift: true, label: '04 · moving' }, { n: 6 }, { n: 7 }, { n: 8 }, { n: 9 }].map((c) => Object.assign({ tone: '#455A64' }, c)))
        ],
        bottom: { kind: 'bar', items: [{ t: 'Rotate', icon: 'i-rotr' }, { t: 'Blank page', icon: 'i-blank' }, { t: 'Duplicate', icon: 'i-copy' }, { t: 'Delete', icon: 'i-del' }] }
      },
      rotate: {
        bar: up('Rotate pages'),
        items: [
          hdr('DOCUMENT'),
          chosen('Exam timetable', '4 pages · 1.1 MB', '#8A2B4E'),
          hdr('PAGES'),
          seg(['ALL PAGES', 'CHOSEN PAGES'], 1),
          pageGrid([{ n: 1 }, { n: 2, on: true, rot: 90 }, { n: 3, on: true, rot: 90 }, { n: 4 }].map((c) => Object.assign({ tone: '#8A2B4E' }, c)), { h: 330 }),
          hdr('TURN'),
          seg(['LEFT 90°', 'RIGHT 90°', '180°'], 1)
        ],
        bottom: { kind: 'btn', label: 'ROTATE 2 PAGES' }
      },

      // ---------------- Scan tools ----------------
      qrResult: {
        bar: up('QR code', null, [{ icon: 'i-restore', label: 'QR history' }]),
        items: [
          pv(176, [
            O(16, 16, 358, 144, { bg: '#141414', bd: '1px solid #2A2A2A' }),
            O(32, 32, 40, 40, { r: 20, bg: 'rgba(51, 214, 155, 0.15)', c: G, ic: 'i-link', pad: '9px' }),
            O(84, 34, 270, 18, { al: 'left', fs: 12, fw: 700, ls: '0.08em', c: '#A8A8A8', tx: 'WEBSITE' }),
            O(84, 54, 274, 90, { al: 'left', va: 'top', fs: 17, lh: 1.4, wrap: true, tx: 'https://www.example.com/pay-bill?account=2290' })
          ], { alt: 'QR code result: a website link' }),
          note('Check the address before opening it. A QR code can point anywhere.', { color: '#F0B05C' }),
          btns([{ t: 'OPEN LINK', icon: 'i-link', primary: true }, { t: 'COPY', icon: 'i-copy' }, { t: 'SHARE', icon: 'i-share' }], { justify: 'center' }),
          hdr('ALSO'),
          row('Scan another code', null, { icon: 'i-qr' }),
          row('QR history', '12 codes, kept on this phone', { icon: 'i-restore', r: 'chev' })
        ]
      },
      qrWifi: {
        bar: up('QR code', null, [{ icon: 'i-restore', label: 'QR history' }]),
        items: [
          pv(176, [
            O(16, 16, 358, 144, { bg: '#141414', bd: '1px solid #2A2A2A' }),
            O(32, 32, 40, 40, { r: 20, bg: 'rgba(51, 214, 155, 0.15)', c: G, ic: 'i-wifi', pad: '9px' }),
            O(84, 34, 270, 18, { al: 'left', fs: 12, fw: 700, ls: '0.08em', c: '#A8A8A8', tx: 'WI-FI NETWORK' }),
            O(84, 56, 270, 26, { al: 'left', fs: 20, tx: 'AlNoor-Guest' }),
            O(84, 90, 270, 20, { al: 'left', fs: 14, c: '#BDBDBD', tx: 'Security: WPA2' })
          ], { alt: 'QR code result: a Wi-Fi network' }),
          row('Password', '••••••••••', { r: 'act', act: 'SHOW' }),
          btns([{ t: 'JOIN NETWORK', icon: 'i-wifi', primary: true }, { t: 'COPY PASSWORD', icon: 'i-copy' }], { justify: 'center' }),
          note('Android asks before joining the network.')
        ]
      },
      qrHistory: {
        bar: up('QR history', '7 codes', [{ icon: 'i-del', label: 'Clear history' }]),
        items: [
          note('Codes you scanned, newest first. They stay on this phone. Tap one to open it again; swipe it away to delete it.'),
          row('https://www.example.com/pay-bill?account=2290', 'Today 14:02 · camera', { icon: 'i-link' }),
          row('AlNoor-Guest', 'Wi-Fi · today 09:15 · camera', { icon: 'i-wifi' }),
          row('+973 1234 5678', 'Phone · yesterday · from a picture', { icon: 'i-phone' }),
          row('info@example.com', 'Email · yesterday · camera', { icon: 'i-mail' }),
          row('Table 7 · scan to order', 'Text · 24 Nov · camera', { icon: 'i-text' }),
          row('26.2235, 50.5876', 'Location · 22 Nov · camera', { icon: 'i-globe' }),
          row('Ahmed Ali · contact card', 'Contact · 20 Nov · camera', { icon: 'i-page' })
        ]
      },
      idCardResult: {
        bar: up('ID card', 'Front and back'),
        items: [
          pv(380, [
            sheet(85, 16, 220, 311, { lines: 0, sh: '0 2px 8px rgba(0,0,0,0.6)' }),
            card(140, 50, 110, 69, 'Front'),
            card(140, 150, 110, 69, 'Back'),
            O(20, 340, 350, 20, { fs: 12.5, c: '#A8A8A8', tx: 'A4 page · each side at real size, 85.6 × 54 mm' })
          ], { bg: '#141414', alt: 'Both sides of an ID card on one A4 page' }),
          seg(['ONE PAGE', 'TWO PAGES'], 0),
          note('Print at 100% (“actual size”) and the card prints at its real size. The document gets the tag ID Card.'),
          row('Retake the back', null, { icon: 'i-cam' })
        ],
        bottom: { kind: 'btn', label: 'SAVE ID CARD' }
      },
      bookSplit: {
        bg: '#000000',
        bar: up('Book', 'Spread 1 of 3'),
        items: [
          pv(430, [
            O(0, 0, 390, 430, { bg: 'linear-gradient(160deg, #3A3129, #17130F)' }),
            sheet(30, 50, 162, 320, { tone: '#6A1B9A', lines: 14, sh: '0 0 0 rgba(0,0,0,0)', paper: '#F4F0E8' }),
            sheet(198, 50, 162, 320, { tone: '#6A1B9A', lines: 14, sh: '0 0 0 rgba(0,0,0,0)', paper: '#F4F0E8' }),
            O(194, 20, 2, 390, { raw: 'border-left:2px dashed ' + G + ';' }),
            O(181, 196, 28, 28, { r: 14, bg: G, c: '#06281C', ic: 'i-grip', pad: '4px' }),
            O(95, 382, 32, 32, { bg: G, c: '#06281C', fw: 700, fs: 15, tx: 'A' }),
            O(263, 382, 32, 32, { bg: G, c: '#06281C', fw: 700, fs: 15, tx: 'B' })
          ], { bg: '#000000', alt: 'Open book split into two pages at the fold' }),
          seg(['LEFT TO RIGHT', 'RIGHT TO LEFT'], 0),
          note('Drag the line onto the fold if it isn’t there. Right to left puts the right-hand page first, for Arabic and Urdu books.')
        ],
        bottom: { kind: 'btn', label: 'CONTINUE · 2 PAGES' }
      },
      collage: {
        bar: up('Collage', '4 pictures'),
        items: [
          pv(300, [
            sheet(105, 12, 180, 255, { lines: 0 }),
            O(117, 26, 75, 108, { bg: 'linear-gradient(150deg, #607D8B, #37474F)' }), O(198, 26, 75, 108, { bg: 'linear-gradient(150deg, #8D6E63, #4E342E)' }),
            O(117, 140, 75, 108, { bg: 'linear-gradient(150deg, #43A047, #1B5E20)' }), O(198, 140, 75, 108, { bg: 'linear-gradient(150deg, #5C6BC0, #283593)' }),
            O(20, 274, 350, 20, { fs: 12.5, c: '#A8A8A8', tx: 'Tap a picture to swap it; drag to change places' })
          ], { bg: '#141414', alt: 'A4 page with four pictures' }),
          tiles([
            layoutTile('2 stacked', [[4, 4, 36, 23], [4, 31, 36, 23]], false),
            layoutTile('2 side by side', [[4, 4, 17, 50], [23, 4, 17, 50]], false),
            layoutTile('4', [[4, 4, 17, 23], [23, 4, 17, 23], [4, 31, 17, 23], [23, 31, 17, 23]], true),
            layoutTile('6', [[4, 4, 17, 15], [23, 4, 17, 15], [4, 21, 17, 15], [23, 21, 17, 15], [4, 38, 17, 15], [23, 38, 17, 15]], false),
            layoutTile('1 big, 2 small', [[4, 4, 36, 30], [4, 37, 17, 17], [23, 37, 17, 17]], false)
          ], { cols: 5, tileH: 100 }),
          hdr('SPACING'),
          seg(['NONE', 'THIN', 'WIDE'], 1),
          row('Page size', 'A4', { r: 'chev' })
        ],
        bottom: { kind: 'btn', label: 'MAKE COLLAGE' }
      },

      // ---------------- Translate ----------------
      translateTo: Object.assign(textScreenUrdu(), { dialog: { title: 'Translate to', top: 170, items: [
        dsmall('From Urdu, read from the pages · 4 pages', { color: '#A8A8A8' }),
        dopt('English', null, { radio: true, on: true }),
        dopt('Arabic', null, { radio: true, native: 'العربية', nativeLang: 'ar', nativeFont: AR }),
        dopt('Urdu', 'The document is already in Urdu', { radio: true, dim: true, native: 'اردو', nativeLang: 'ur', nativeFont: UR }),
        dopt('Kannada', null, { radio: true, native: 'ಕನ್ನಡ', nativeLang: 'kn', nativeFont: KN })
      ], btns: ['CANCEL', 'TRANSLATE'] } }),
      translating: Object.assign(textScreenUrdu(), { dialog: { title: 'Translating', top: 280, items: [
        dprog('Page 2 of 4', 50, 'Urdu → English', '50%'),
        dsmall('Runs on this phone. Nothing is sent anywhere.')
      ], btns: ['CANCEL'] } }),
      translationResult: {
        bar: up('Translation', 'Shop rent agreement · English', [{ icon: 'i-search', label: 'Find' }, { icon: 'i-more', label: 'More' }]),
        items: [
          banner('Translated from Urdu on this phone. It may contain mistakes.', { tone: 'green', icon: 'i-trans', act: 'ORIGINAL' }),
          hdr('PAGE 1'),
          para('Rent agreement – shop', { font: '500 18px/26px Roboto, sans-serif', pad: '12px 16px 4px' }),
          para('This agreement was made on 1 November 2026 between the owner of shop no. 14, Main Market, and the tenant.'),
          para('The monthly rent is 250 dinars, to be paid by the 5th of each month.'),
          hdr('PAGE 2'),
          para('The agreement is for one year and can be renewed if both sides agree. The tenant may not sublet the shop.')
        ],
        bottom: { kind: 'bar', items: [{ t: 'Copy all', icon: 'i-copy' }, { t: 'Share', icon: 'i-share' }, { t: 'Save as', icon: 'i-dl' }] }
      },

      // ---------------- Convert to PDF ----------------
      picturesToPdf: {
        bar: up('Pictures to PDF', '6 pictures'),
        items: [
          note('Drag to change the order. Each picture becomes one page.'),
          pv(250, [
            picCell(27, 18, 1, '#607D8B'), picCell(147, 18, 2, '#8D6E63'), picCell(267, 18, 3, '#43A047'),
            picCell(27, 134, 4, '#5C6BC0'), picCell(147, 134, 5, '#F57C00'), picCell(267, 134, 6, '#7E57C2')
          ], { alt: 'Six pictures in order' }),
          hdr('PAGES'),
          row('Page size', 'A4 · each picture fitted inside', { r: 'chev' }),
          row('Margins', 'Small', { r: 'chev' }),
          row('Read the text', 'Makes the PDF searchable', { r: 'check', on: true })
        ],
        bottom: { kind: 'btn', label: 'MAKE PDF · 6 PAGES' }
      },
      officeToPdf: {
        bar: up('Excel to PDF'),
        items: [
          hdr('FILE'),
          row('Price list 2026.xlsx', '2 sheets · 84 KB · from Downloads', { icon: 'i-page', r: 'act', act: 'CHANGE' }),
          hdr('PAGES'),
          row('Page size', 'A4', { r: 'chev' }),
          row('Orientation', 'Automatic · landscape for wide sheets', { r: 'chev' }),
          row('Fit each sheet to the page width', 'Text gets smaller on very wide sheets', { r: 'check', on: true }),
          row('Sheets', 'Both sheets', { r: 'chev' }),
          note('Kept: text, numbers, tables, pictures, bold, colours and right-to-left text. Not kept: charts, macros and formulas (their results are kept). Word and PowerPoint use the same screen.')
        ],
        bottom: { kind: 'btn', label: 'CONVERT TO PDF' }
      },
      webToPdf: {
        bar: up('Web page to PDF'),
        items: [
          field('Web address', 'https://example.com/news/budget-2027', { focus: true }),
          pv(320, [
            O(40, 14, 310, 292, { bg: '#FFFFFF', sh: '0 2px 6px rgba(0,0,0,0.45)' }),
            O(56, 30, 180, 14, { bg: '#263238' }), O(56, 54, 278, 8, { bg: '#90A4AE' }), O(56, 70, 250, 8, { bg: '#90A4AE' }),
            O(56, 92, 278, 110, { bg: 'linear-gradient(150deg, #B0BEC5, #78909C)' }),
            sheet(40, 200, 310, 106, { lines: 5, sh: '0 0 0 rgba(0,0,0,0)', tone: '#FFFFFF' }),
            O(40, 0, 310, 14, { fs: 11, c: '#A8A8A8', tx: 'Preview' })
          ], { bg: '#141414', alt: 'Preview of the web page' }),
          row('Page size', 'A4', { r: 'chev' }),
          row('Background colours and pictures', null, { r: 'check', on: true }),
          note('Loading the page uses the internet. Nothing else is sent.')
        ],
        bottom: { kind: 'btn', label: 'SAVE AS PDF' }
      },

      // ---------------- Convert from PDF ----------------
      pdfToJpg: {
        bar: up('PDF to JPG'),
        items: [
          hdr('DOCUMENT'),
          chosen('Al Noor Stationery invoice', '3 pages · 1.2 MB', '#1F6F52'),
          hdr('PAGES'),
          seg(['ALL 3 PAGES', 'CHOSEN PAGES'], 0),
          hdr('QUALITY'),
          row('Standard', 'About 300 KB a picture · good for sharing', { r: 'radio' }),
          row('High', 'About 1.2 MB a picture · best for printing', { r: 'radio', on: true }),
          hdr('SAVE TO'),
          row('Gallery', 'Pictures › SMscanner', { r: 'radio', on: true }),
          row('Share', 'Send the pictures to an app', { r: 'radio' })
        ],
        bottom: { kind: 'btn', label: 'EXPORT 3 PICTURES' }
      },
      pdfToWord: {
        bar: up('PDF to Word'),
        items: [
          hdr('DOCUMENT'),
          chosen('Shop rent agreement', '4 pages · scanned · Urdu', '#8D6E63'),
          hdr('LAYOUT'),
          row('Editable text', 'Paragraphs and headings you can change. The look may differ a little.', { r: 'radio', on: true, h: 90, wrap: true }),
          row('Text over the page picture', 'Looks exactly like the scan; the text can still be copied', { r: 'radio', h: 90, wrap: true }),
          note('Scanned pages use their read text. Right-to-left paragraphs stay right-to-left. Simple tables become Word tables.')
        ],
        bottom: { kind: 'btn', label: 'MAKE WORD FILE' }
      },
      pdfToExcel: {
        bar: up('PDF to Excel'),
        items: [
          hdr('DOCUMENT'),
          chosen('Price list (scan)', '1 page · scanned', '#2B6E8A'),
          hdr('TABLES FOUND', '1 table · 6 rows'),
          pv(250, (() => {
            const cols = [24, 186, 252, 316], widths = [162, 66, 64, 50];
            const data = [['Item', 'Qty', 'Price', 'Total'], ['A4 paper, box', '3', '2.600', '7.800'], ['Ballpoint pens', '20', '0.150', '3.000'], ['Highlighters', '2', '1.250', '2.500'], ['Stapler', '1', '4.900', '4.900'], ['Exercise books', '12', '0.450', '5.400']];
            const out = [];
            data.forEach((r, ri) => r.forEach((c, ci) => out.push(O(cols[ci], 14 + ri * 36, widths[ci], 36, { bg: ri === 0 ? '#DCE6EF' : '#FFFFFF', bd: '1px solid #B0BEC5', c: '#1E1E1E', fs: 13, fw: ri === 0 ? 700 : 400, al: ci === 0 ? 'left' : 'right', pad: '0 8px', tx: c }))));
            return out;
          })(), { bg: '#141414', alt: 'Preview of the table found' }),
          note('Check the preview. Numbers stay numbers; each table goes on its own sheet.'),
          row('Pages', 'All pages', { r: 'chev' })
        ],
        bottom: { kind: 'btn', label: 'MAKE EXCEL FILE' }
      },
      pdfToPpt: {
        bar: up('PDF to PowerPoint'),
        items: [
          hdr('DOCUMENT'),
          chosen('Supplier meeting slides', '8 pages · 3.4 MB', '#455A64'),
          hdr('SLIDES'),
          row('One slide per page', 'The page picture fills the slide', { r: 'radio', on: true }),
          row('Add text boxes', 'The read text as editable boxes over the picture', { r: 'check', on: true }),
          row('Slide size', '16:9 widescreen', { r: 'chev' })
        ],
        bottom: { kind: 'btn', label: 'MAKE POWERPOINT FILE' }
      },
      pdfToMarkdown: {
        bar: up('PDF to Markdown'),
        items: [
          hdr('DOCUMENT'),
          chosen('Supplier meeting notes', '3 pages', '#455A64'),
          hdr('PREVIEW'),
          pv(300, [
            O(16, 12, 358, 276, { bg: '#141414', bd: '1px solid #2A2A2A' }),
            O(30, 24, 330, 250, { al: 'left', va: 'top', wrap: true, ff: "'Roboto Mono', Consolas, monospace", fs: 13, lh: 1.6, c: '#D0D0D0', raw: 'white-space:pre-wrap;', tx: '# Supplier meeting\n\n## Decisions\n- Order 200 boxes of A4 paper\n- Next delivery: 4 December\n\n## Notes\nPrices stay the same until March.' })
          ], { alt: 'Markdown preview' }),
          row('Pages', 'All 3 pages', { r: 'chev' })
        ],
        bottom: { kind: 'btn', label: 'SAVE MARKDOWN FILE' }
      },
      pdfToPdfa: {
        bar: up('PDF to PDF/A'),
        items: [
          hdr('DOCUMENT'),
          chosen('Rent agreement 2026', '10 pages · 1.8 MB', '#5B4B8A'),
          para('PDF/A is the archive kind of PDF: fonts and colours are built into the file, so it opens the same way years from now.', { color: '#BDBDBD', font: '400 14px/21px Roboto, sans-serif' }),
          hdr('CHECKS'),
          row('Fonts built in', 'Will be added', { icon: 'i-check', iconColor: G }),
          row('Colour profile', 'sRGB will be added', { icon: 'i-check', iconColor: G }),
          row('No password', 'OK', { icon: 'i-check', iconColor: G }),
          row('Level', 'PDF/A-2b, the common archive level')
        ],
        bottom: { kind: 'btn', label: 'MAKE PDF/A' }
      },

      // ---------------- Edit ----------------
      pageNumbers: {
        bar: up('Page numbers', 'Rent agreement 2026 · 10 pages'),
        items: [
          pv(200, [
            sheet(132, 10, 126, 178, { tone: '#5B4B8A', lines: 9 }),
            O(158, 166, 74, 14, { c: '#1E1E1E', fs: 8, tx: 'Page 3 of 10' })
          ], { bg: '#141414', alt: 'Page preview with the number at the bottom centre' }),
          tiles([
            posTile('Top left', 3, 3, false), posTile('Top', 11, 3, false), posTile('Top right', 19, 3, false),
            posTile('Bottom left', 3, 32, false), posTile('Bottom', 11, 32, true), posTile('Bottom right', 19, 32, false)
          ], { cols: 6, tileH: 84, gw: 30, gh: 40 }),
          seg(['1', 'PAGE 1 OF 10', '1 / 10'], 1),
          row('Start at', null, { r: 'val', val: '1' }),
          row('Skip the first page', null, { r: 'check', on: true }),
          row('Arabic-Indic digits', '١ ٢ ٣ instead of 1 2 3', { r: 'check' }),
          slider('Size', '11 pt', 35)
        ],
        bottom: { kind: 'btn', label: 'ADD PAGE NUMBERS' }
      },
      watermarkTool: {
        bar: up('Watermark', '2 documents'),
        items: [
          pv(220, [
            sheet(127, 10, 136, 196, { tone: '#1565C0', lines: 10 }),
            O(127, 80, 136, 50, { fs: 40, fw: 700, c: '#000000', op: 0.15, rot: -35, tx: 'COPY' })
          ], { bg: '#141414', alt: 'Page with a diagonal COPY watermark' }),
          seg(['TEXT', 'PICTURE'], 0),
          field('Text', 'COPY'),
          slider('Strength', '15%', 15),
          seg(['DIAGONAL', 'STRAIGHT'], 0),
          row('Pages', 'All pages', { r: 'chev' })
        ],
        bottom: { kind: 'btn', label: 'ADD WATERMARK · 2 DOCUMENTS' }
      },
      cropPages: {
        bar: { kind: 'done', cancel: 'CANCEL', done: 'CROP' },
        items: [
          pv(560, [
            sheet(45, 20, 300, 424, { tone: '#2B6E8A', lines: 20 }),
            O(45, 20, 300, 48, { bg: 'rgba(0,0,0,0.55)' }), O(45, 396, 300, 48, { bg: 'rgba(0,0,0,0.55)' }),
            O(45, 68, 30, 328, { bg: 'rgba(0,0,0,0.55)' }), O(315, 68, 30, 328, { bg: 'rgba(0,0,0,0.55)' }),
            O(75, 68, 240, 328, { bd: '2px solid ' + G }),
            O(69, 62, 12, 12, { bg: G, r: 6 }), O(309, 62, 12, 12, { bg: G, r: 6 }), O(69, 390, 12, 12, { bg: G, r: 6 }), O(309, 390, 12, 12, { bg: G, r: 6 }),
            O(189, 62, 12, 12, { bg: G, r: 6 }), O(189, 390, 12, 12, { bg: G, r: 6 }), O(69, 226, 12, 12, { bg: G, r: 6 }), O(309, 226, 12, 12, { bg: G, r: 6 }),
            O(95, 470, 200, 40, { fs: 16, c: '#E0E0E0', tx: '‹   1 / 12   ›' })
          ], { bg: '#141414', alt: 'Page with a crop box inside the margins' }),
          seg(['ALL PAGES', 'THIS PAGE'], 0),
          btns([{ t: 'RESET' }], { justify: 'flex-end' })
        ]
      },
      forms: {
        bar: { kind: 'done', cancel: 'CANCEL', done: 'SAVE' },
        items: [
          pv(400, [
            O(45, 14, 300, 372, { bg: '#FFFFFF', sh: '0 2px 6px rgba(0,0,0,0.45)' }),
            O(65, 30, 260, 18, { c: '#1E1E1E', fw: 700, fs: 14, al: 'left', tx: 'Membership application' }),
            O(65, 66, 120, 12, { c: '#555555', fs: 10, al: 'left', tx: 'Full name' }), O(65, 80, 260, 26, { bd: '1px solid #90A4AE', bg: '#EEF6FF', c: '#1E1E1E', fs: 12, al: 'left', pad: '0 6px', tx: 'Ahmed Ali' }),
            O(65, 118, 120, 12, { c: '#555555', fs: 10, al: 'left', tx: 'Date of birth' }), O(65, 132, 140, 26, { bd: '2px solid ' + G, bg: '#E8FFF5', c: '#1E1E1E', fs: 12, al: 'left', pad: '0 6px', tx: '12/03/1990' }),
            O(65, 170, 120, 12, { c: '#555555', fs: 10, al: 'left', tx: 'Phone' }), O(65, 184, 260, 26, { bd: '1px solid #90A4AE', bg: '#EEF6FF' }),
            O(65, 226, 14, 14, { bd: '1px solid #555555', c: '#0F7A55', fw: 700, fs: 12, tx: '✓' }), O(86, 224, 200, 18, { c: '#1E1E1E', fs: 11, al: 'left', tx: 'I agree to the club rules' }),
            O(65, 250, 14, 14, { bd: '1px solid #555555' }), O(86, 248, 200, 18, { c: '#1E1E1E', fs: 11, al: 'left', tx: 'Send me the newsletter' }),
            O(65, 290, 120, 12, { c: '#555555', fs: 10, al: 'left', tx: 'Signature' }), O(65, 304, 160, 40, { bd: '1px dashed #90A4AE' })
          ], { bg: '#141414', alt: 'A form with its fields highlighted' }),
          hdr('FIELD 2 OF 6', 'Date of birth'),
          field('Date of birth', '12/03/1990', { focus: true, noLine: true }),
          row('Flatten when saving', 'The answers become part of the page and can’t be edited later', { r: 'check' })
        ]
      },

      // ---------------- Optimize ----------------
      compress: {
        bar: up('Compress'),
        items: [
          hdr('DOCUMENT'),
          chosen('Supplier catalogue', '24 pages · 20.4 MB', '#F57C00'),
          hdr('SIZE'),
          row('Smallest', 'About 2.1 MB · pictures noticeably softer', { r: 'radio' }),
          row('Balanced', 'About 4.6 MB · good for most uses', { r: 'radio', on: true }),
          row('Under 5 MB', 'For email · about 4.9 MB', { r: 'radio' }),
          row('Under 2 MB', 'For upload forms · about 1.9 MB', { r: 'radio' }),
          note('Text stays sharp; only pictures get smaller. The original isn’t changed.')
        ],
        bottom: { kind: 'btn', label: 'COMPRESS · 20.4 MB → ABOUT 4.6 MB' }
      },
      repair: {
        bar: up('Repair PDF'),
        items: [
          hdr('FILE'),
          row('Scan_0042.pdf', '2.8 MB · couldn’t be opened', { icon: 'i-warn', iconColor: '#F0B05C', r: 'act', act: 'CHANGE' }),
          para('SMscanner tries to rebuild the file’s structure and save a clean copy. The damaged file isn’t changed.', { color: '#BDBDBD', font: '400 14px/21px Roboto, sans-serif' })
        ],
        bottom: { kind: 'btn', label: 'REPAIR', icon: 'i-repair' }
      },
      repairDone: {
        bar: up('Repair PDF'),
        items: [
          hdr('FILE'),
          row('Scan_0042.pdf', '2.8 MB · couldn’t be opened', { icon: 'i-warn', iconColor: '#F0B05C', r: 'act', act: 'CHANGE' })
        ],
        bottom: { kind: 'btn', label: 'REPAIR', icon: 'i-repair' },
        dialog: { title: 'Repaired', top: 250, items: [
          dp('11 of 12 pages were recovered.'),
          dsmall('Page 7 was too damaged to read. The repaired copy is “Scan_0042 (repaired)”, saved in Documents/SMscanner.')
        ], btns: ['SHARE', 'OPEN'] }
      },
      makeSearchable: {
        bar: up('Make searchable'),
        items: [
          hdr('DOCUMENT'),
          chosen('Bank statement (scan).pdf', '8 pages · from Downloads', '#1565C0'),
          hdr('LANGUAGES ON THESE PAGES'),
          row('English', null, { r: 'check', on: true }),
          row('Arabic', null, { r: 'check', on: true, native: 'العربية', nativeLang: 'ar', nativeFont: AR }),
          row('Urdu', null, { r: 'check', native: 'اردو', nativeLang: 'ur', nativeFont: UR }),
          row('Kannada', null, { r: 'check', native: 'ಕನ್ನಡ', nativeLang: 'kn', nativeFont: KN }),
          note('Pages that already have text are skipped. The pictures don’t change; invisible text is added so the PDF can be searched and copied.')
        ],
        bottom: { kind: 'btn', label: 'MAKE SEARCHABLE · 8 PAGES' }
      },

      // ---------------- Security ----------------
      protect: {
        bar: up('Protect PDF'),
        items: [
          hdr('DOCUMENT'),
          chosen('Salary certificate', '1 page · 240 KB', '#5D4037'),
          hdr('PASSWORD'),
          field('Password', 'familyscan', { secret: true, eye: true, focus: true }),
          field('Type it again', 'familyscan', { secret: true }),
          hdr('ALSO'),
          row('Block printing', null, { r: 'check' }),
          row('Block copying text', null, { r: 'check', on: true }),
          note('If the password is forgotten, nobody can open the PDF. SMscanner doesn’t keep it.', { color: '#F0B05C' })
        ],
        bottom: { kind: 'btn', label: 'PROTECT PDF', icon: 'i-lock' }
      },
      unlock: {
        bar: up('Unlock PDF'),
        items: [
          hdr('DOCUMENT'),
          chosen('Salary certificate (protected).pdf', '1 page · has a password', '#5D4037', { locked: true }),
          field('Current password', 'familyscan', { secret: true, eye: true, focus: true }),
          note('Saves a copy without the password. Works only with the right password.')
        ],
        bottom: { kind: 'btn', label: 'REMOVE PASSWORD', icon: 'i-unlock' }
      },
      redact: redactBase(),
      redactConfirm: redactBase({ dialog: { title: 'Remove 3 areas for good?', top: 250, items: [
        dp('What is under the black boxes is removed from the copy: text, pictures and the read text. It can’t be brought back in the copy.'),
        dsmall('The original stays as it is.')
      ], btns: ['CANCEL', 'REDACT'] } }),
      compare: {
        bar: up('Compare', 'Rent agreement 2025 ↔ 2026'),
        items: [
          pv(300, comparePages(), { bg: '#141414', alt: 'Two versions side by side with changes highlighted' }),
          hdr('3 CHANGES ON THIS PAGE', '5 in total'),
          row('Changed: monthly rent', 'BD 230 → BD 250', { lead: 'num', num: '1', sel: true }),
          row('Added: parking clause', 'Paragraph 4', { lead: 'num', num: '2' }),
          row('Removed: old deposit rule', 'Paragraph 6', { lead: 'num', num: '3' })
        ],
        bottom: { kind: 'bar', items: [{ t: 'Previous', icon: 'i-chevl' }, { t: 'Next change', icon: 'i-chev', on: true }] }
      },

      // ---------------- Workflows ----------------
      workflows: workflowsList(),
      workflowEdit: workflowEdit(),
      workflowAddStep: Object.assign(workflowEdit(), { dialog: { title: 'Add a step', top: 120, items: [
        dopt('Make searchable', null, { icon: 'i-ocr' }), dopt('Compress', null, { icon: 'i-compress' }), dopt('Page numbers', null, { icon: 'i-numbers' }),
        dopt('Watermark', null, { icon: 'i-water' }), dopt('Rotate', null, { icon: 'i-rotr' }), dopt('Tag', null, { icon: 'i-tag' }),
        dopt('Translate', 'GitHub version', { icon: 'i-trans' }), dopt('Save as Word', null, { icon: 'i-page' })
      ], btns: ['CANCEL'] } }),
      workflowStepOptions: Object.assign(workflowEdit(), { dialog: { title: 'Compress', top: 220, items: [
        dopt('Smallest', null, { radio: true }), dopt('Balanced', null, { radio: true }), dopt('Under 5 MB', 'For email', { radio: true }), dopt('Under 2 MB', 'For upload forms', { radio: true, on: true })
      ], btns: ['CANCEL', 'DONE'] } }),
      workflowRunning: Object.assign(workflowsList(), { dialog: { title: 'Send to accountant', top: 270, items: [
        dprog('Step 2 of 3 · Compress', 60, 'Document 1 of 1', '60%'),
        dsmall('Keeps going if you leave SMscanner, with a notification.')
      ], btns: ['CANCEL'] } }),
      workflowDone: Object.assign(workflowsList(), { dialog: { title: 'Done', top: 260, items: [
        dp('“Send to accountant” made 1 new document: “Merged 27-11-2026”, 1.8 MB, with a password.'),
        dsmall('The originals are still in Docs.')
      ], btns: ['SHARE', 'OPEN'] } }),
      workflowFailed: Object.assign(workflowsList(), { dialog: { title: 'Step 3 couldn’t finish', top: 260, items: [
        dp('“Protect” needs a password, and none was entered.'),
        dsmall('Nothing was saved. Run the workflow again and type a password when it asks.')
      ], btns: ['OK'] } })
    };
