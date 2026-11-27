    const DEFAULT_VIEW = 'filterMenu';

    // ---------- shared pieces for this canvas ----------
    const pinPad = (p) => {
      const out = [];
      const y0 = p.y0 || 30;
      if (p.logo) out.push(O(163, y0, 64, 64, { r: 14, raw: 'overflow:hidden;', ic: 'logoK' }));
      const ty = y0 + (p.logo ? 84 : 10);
      out.push(O(20, ty, 350, 32, { fs: 24, fw: 300, tx: p.title }));
      if (p.sub) out.push(O(20, ty + 36, 350, 20, { fs: 14, c: '#A8A8A8', tx: p.sub }));
      const slots = p.slots || 4;
      const dy = ty + (p.sub ? 76 : 56);
      const dw = slots * 28;
      for (let i = 0; i < slots; i++) {
        const filled = i < (p.filled || 0);
        out.push(O(195 - dw / 2 + i * 28 + 6, dy, 16, 16, { r: 8, bg: filled ? '#F2F2F2' : 'transparent', bd: filled ? '0' : '2px solid ' + (p.err ? '#FF6B6B' : '#7A7A7A') }));
      }
      if (p.msg) out.push(O(20, dy + 30, 350, 22, { fs: 14, c: p.msgColor || '#A8A8A8', tx: p.msg }));
      const ky = p.ky || dy + 72;
      const keys = ['1', '2', '3', '4', '5', '6', '7', '8', '9', p.fp ? 'FP' : '', '0', 'BK'];
      keys.forEach((k, i) => {
        const x = 39 + (i % 3) * 112, y = ky + Math.floor(i / 3) * 76;
        if (!k) return;
        const op = p.keysOp != null ? p.keysOp : 1;
        if (k === 'FP') out.push(O(x + 36, y + 20, 40, 40, { c: G, ic: 'i-fp', op }));
        else if (k === 'BK') out.push(O(x + 38, y + 22, 36, 36, { c: '#E0E0E0', ic: 'i-bksp', op }));
        else out.push(O(x, y + 4, 112, 72, { fs: 32, fw: 300, tx: k, op }));
      });
      if (p.forgot) out.push(O(95, ky + 4 * 76 + 14, 200, 40, { c: G, fs: 14, fw: 500, ls: '0.06em', tx: 'FORGOT PIN?' }));
      return out;
    };
    const backupScreen = (driveOn) => ({
      bar: { kind: 'up', title: 'Backup & restore' },
      items: [
        hdr('BACK UP'),
        row('Back up now', 'Save one file on this phone, an SD card or Google Drive'),
        row('Automatic backup', 'Every Sunday to Download/SMscanner'),
        row('Protect backups with a password', 'You’ll need the password to restore', { r: 'check', on: true }),
        hdr('GOOGLE DRIVE'),
        row('Copy to Google Drive', driveOn ? 'Uploads each automatic backup. SMscanner sees only its own files there.' : 'Off · upload each automatic backup to your own Drive', { r: 'switch', on: driveOn }),
        row('Google account', driveOn ? 'yourname@gmail.com' : 'Not signed in', { dim: !driveOn }),
        row('Upload', 'Only on Wi-Fi · keep the last 3 backups', { dim: !driveOn }),
        hdr('RESTORE'),
        row('Restore from a backup file', 'From this phone or Google Drive. Adds its documents; nothing here is deleted.')
      ]
    });
    const onlineScreen = () => ({
      bar: { kind: 'up', title: 'Online & updates' },
      items: [
        hdr('UPDATES'),
        row('Tell me when a new version is out', 'Asks GitHub once a day. No documents or personal details are sent.', { r: 'check', on: true, h: 90, wrap: true }),
        row('Include test versions', 'Also tell me about pre-releases, which may have bugs', { r: 'check', on: false }),
        row('Check now', 'Version 1.0.0 · 1.1.0 is out')
      ]
    });
    const viewerBase = (extra) => Object.assign({
      bar: { kind: 'up', title: 'Lease agreement.pdf', sub: '12 pages · 2.4 MB · opened from Files', icons: [{ icon: 'i-search', label: 'Find' }, { icon: 'i-share', label: 'Share' }, { icon: 'i-more', label: 'More' }] },
      items: [pv(690, [sheet(35, 24, 320, 452, { tone: '#37474F', lines: 22 }), O(95, 600, 200, 40, { fs: 16, c: '#E0E0E0', tx: '‹   1 / 12   ›' }), O(20, 640, 350, 20, { fs: 12.5, c: '#8A8A8A', tx: 'Pinch to zoom · swipe for the next page' })], { bg: '#141414', alt: 'Page 1 of the PDF' })],
      bottom: { kind: 'btn', label: 'ADD TO SMSCANNER', icon: 'i-plus' }
    }, extra || {});
    const cameraBackdrop = () => [pv(816, [
      O(0, 0, 390, 560, { bg: 'linear-gradient(160deg, #3A3129, #17130F)' }),
      sheet(80, 90, 230, 320, { tone: '#1F6F52', lines: 12 }),
      O(76, 86, 238, 328, { bd: '3px solid ' + G }),
      O(0, 600, 390, 216, { bg: '#000000' }),
      O(163, 680, 64, 64, { r: 32, bd: '4px solid #FFFFFF' }),
      O(300, 688, 48, 48, { bg: '#FFFFFF', bd: '2px solid #FFFFFF', tx: '3', c: '#06281C', fw: 700, fs: 14, raw: 'background:linear-gradient(#ECECEC,#CFCFCF);' })
    ], { bg: '#000000', alt: 'Camera with 3 pages taken' })];

    const VIEWS = {
      // ---------------- Home and documents ----------------
      filterMenu: home({ menu: { x: 8, y: 134, w: 270, items: [
        { t: 'All docs', count: 8, on: true }, { t: 'Ungrouped', count: 2, sep: true },
        { t: 'Receipts', count: 1 }, { t: 'Bills', count: 2 }, { t: 'ID Card', count: 1 }, { t: 'Notes', count: 1 }, { t: 'Agreements', count: 1 }, { t: 'Whiteboard', count: 1, sep: true },
        { t: 'Manage tags', green: true }
      ] } }),
      sortMenu: home({ menu: { x: 150, y: 128, w: 230, items: [
        { t: 'Last changed', sub: 'Newest first', on: true }, { t: 'Date created', sub: 'Newest first' }, { t: 'Name', sub: 'A to Z' }
      ] } }),
      docMenu: home({ menu: { x: 170, y: 176, w: 212, items: [
        { t: 'Rename' }, { t: 'Tags' }, { t: 'Share' }, { t: 'Lock' }, { t: 'Move to recycle bin' }
      ] } }),
      rename: home({ dialog: { title: 'Rename', top: 230, items: [
        dfield('Name', 'Al Noor Stationery invoice 2026-0418', { selected: true }),
        dsmall('Any language works: English, Arabic, Urdu or Kannada.')
      ], btns: ['CANCEL', 'RENAME'] } }),
      tagSheet: home({ dialog: { title: 'Tags', top: 120, items: [
        dsmall('Al Noor Stationery invoice 2026-0418', { color: '#A8A8A8' }),
        dopt('Receipts', null, { check: true, on: true }), dopt('Bills', null, { check: true }), dopt('ID Card', null, { check: true }),
        dopt('Notes', null, { check: true }), dopt('Agreements', null, { check: true }), dopt('Whiteboard', null, { check: true }),
        dopt('New tag…', null, { icon: 'i-plus' })
      ], btns: ['CANCEL', 'DONE'] } }),
      tagManager: {
        bar: { kind: 'up', title: 'Manage tags', sub: '6 tags' },
        items: [
          note('Tags group your documents. Deleting a tag never deletes the documents in it.'),
          row('Receipts', '1 document', { icon: 'i-tag', r: 'icon', rIconId: 'i-more', rIconLabel: 'Rename or delete' }),
          row('Bills', '2 documents', { icon: 'i-tag', r: 'icon', rIconId: 'i-more' }),
          row('ID Card', '1 document · added to ID card scans by itself', { icon: 'i-tag', r: 'icon', rIconId: 'i-more' }),
          row('Notes', '1 document', { icon: 'i-tag', r: 'icon', rIconId: 'i-more' }),
          row('Agreements', '1 document', { icon: 'i-tag', r: 'icon', rIconId: 'i-more' }),
          row('Whiteboard', '1 document', { icon: 'i-tag', r: 'icon', rIconId: 'i-more' })
        ],
        bottom: { kind: 'btn', label: 'NEW TAG', icon: 'i-plus' },
        menu: { x: 190, y: 236, w: 180, items: [{ t: 'Rename' }, { t: 'Delete tag' }] }
      },
      recycleBin: {
        bar: { kind: 'up', title: 'Recycle bin', sub: '3 documents' },
        items: [
          note('Deleted documents stay here for 30 days, then they are deleted for good.'),
          doc('Old rent receipt', 'Deleted 20 Nov · 23 days left', '#8D6E63', { r: 'act', act: 'RESTORE' }),
          doc('Bank letter (copy)', 'Deleted 12 Nov · 15 days left', '#1565C0', { r: 'act', act: 'RESTORE' }),
          doc('Exam timetable 2025', 'Deleted 29 Oct · 1 day left', '#8A2B4E', { r: 'act', act: 'RESTORE', sumColor: '#F0B05C' })
        ],
        bottom: { kind: 'btn', label: 'EMPTY BIN', icon: 'i-del' }
      },
      emptyBin: {
        bar: { kind: 'up', title: 'Recycle bin', sub: '3 documents' },
        items: [
          note('Deleted documents stay here for 30 days, then they are deleted for good.'),
          doc('Old rent receipt', 'Deleted 20 Nov · 23 days left', '#8D6E63', { r: 'act', act: 'RESTORE' }),
          doc('Bank letter (copy)', 'Deleted 12 Nov · 15 days left', '#1565C0', { r: 'act', act: 'RESTORE' }),
          doc('Exam timetable 2025', 'Deleted 29 Oct · 1 day left', '#8A2B4E', { r: 'act', act: 'RESTORE', sumColor: '#F0B05C' })
        ],
        bottom: { kind: 'btn', label: 'EMPTY BIN', icon: 'i-del' },
        dialog: { title: 'Empty the recycle bin?', top: 270, items: [dp('3 documents and all their pages will be deleted for good. This can’t be undone.')], btns: ['CANCEL', 'DELETE FOREVER'] }
      },
      pageViewer: {
        bg: '#000000',
        bar: { kind: 'up', title: 'Al Noor Stationery invoice', sub: 'Page 2 of 3', icons: [{ icon: 'i-text', label: 'Show text' }, { icon: 'i-share', label: 'Share this page' }, { icon: 'i-more', label: 'More' }] },
        items: [pv(760, [
          sheet(28, 40, 334, 472, { tone: '#1F6F52', lines: 22 }),
          O(95, 560, 200, 44, { fs: 17, c: '#E0E0E0', tx: '‹    2 / 3    ›' }),
          O(20, 612, 350, 20, { fs: 12.5, c: '#8A8A8A', tx: 'Pinch or double-tap to zoom · swipe for other pages' })
        ], { bg: '#000000', alt: 'Page 2 shown full screen' })]
      },
      movePages: {
        bar: { kind: 'select', title: '2 selected', icons: [{ icon: 'i-selall', label: 'Select all' }] },
        items: [pageGrid([{ n: 1, tone: '#1F6F52' }, { n: 2, tone: '#1F6F52', on: true }, { n: 3, tone: '#1F6F52', on: true }, { add: true, addLabel: 'Tap to add new pages' }])],
        bottom: { kind: 'bar', items: [{ t: 'Share', icon: 'i-share' }, { t: 'Save to gallery', icon: 'i-img' }, { t: 'Move', icon: 'i-folder', on: true }, { t: 'Delete', icon: 'i-del' }, { t: 'More', icon: 'i-more' }] },
        dialog: { title: 'Move 2 pages to', top: 190, items: [
          dopt('A new document', 'Named “New Doc 27-11-2026 14.20”', { icon: 'i-plus' }),
          dopt('Electricity bill – EWA', '2 pages · added at the end', { icon: 'i-page' }),
          dopt('School notice', '2 pages · added at the end', { icon: 'i-page' }),
          dopt('Rent agreement 2026', '10 pages · added at the end', { icon: 'i-page' })
        ], btns: ['CANCEL'] }
      },

      // ---------------- Starting, camera and storage safety ----------------
      crashReport: home({ dialog: { title: 'SMscanner closed unexpectedly', top: 220, items: [
        dp('Send a report to help fix it? It holds only technical details: where the app went wrong, your phone model and the Android version.'),
        dsmall('None of your documents, their names or their text are in it. You’ll see the whole report and choose how to send it, for example by email.')
      ], btns: ['NO', 'SEND'] } }),
      cameraPermission: {
        bg: '#000000',
        items: [pv(816, [
          O(8, 8, 48, 48, { c: '#FFFFFF', ic: 'i-close', pad: '12px' }),
          O(155, 150, 80, 80, { r: 40, bg: '#1C1C1C', c: G, ic: 'i-cam', pad: '20px' }),
          O(20, 260, 350, 34, { fs: 24, fw: 300, tx: 'Camera access is off' }),
          O(40, 304, 310, 70, { fs: 15, lh: 1.5, c: '#CFCFCF', wrap: true, tx: 'SMscanner needs the camera to scan pages. Photos stay on your phone.' }),
          O(75, 400, 240, 48, { bg: '#0F7A55', c: '#FFFFFF', fs: 14, fw: 500, ls: '0.06em', tx: 'OPEN SETTINGS' }),
          O(40, 462, 310, 40, { fs: 13.5, lh: 1.4, c: '#A8A8A8', wrap: true, tx: 'In Settings, tap Permissions › Camera › Allow only while using the app.' }),
          O(75, 540, 240, 44, { bd: '1.5px solid ' + G, c: G, fs: 14, fw: 500, ls: '0.06em', tx: 'IMPORT FROM GALLERY' })
        ], { bg: '#000000', alt: 'Camera permission refused' })]
      },
      unfinishedScan: home({ dialog: { title: 'Continue your unfinished scan?', top: 240, items: [
        dp('3 pages you took today at 14:05 weren’t saved yet.'),
        dsmall('DISCARD deletes those 3 photos. CONTINUE opens the camera with them.')
      ], btns: ['DISCARD', 'CONTINUE'] } }),
      screenshotAsk: home({ items: [pv(176, [
        O(12, 12, 366, 152, { bg: '#161616', bd: '1px solid #2A2A2A', raw: 'border-left:3px solid ' + G + ';' }),
        O(26, 22, 30, 30, { c: G, ic: 'i-img' }),
        O(66, 24, 300, 26, { fs: 17, al: 'left', tx: 'Show new screenshots here?' }),
        O(66, 54, 300, 62, { fs: 13.5, lh: 1.4, c: '#BDBDBD', al: 'left', va: 'top', wrap: true, tx: 'SMscanner can offer a screenshot to scan right after you take one. It only looks at your newest screenshot.' }),
        O(150, 120, 110, 36, { c: '#E0E0E0', fs: 13.5, fw: 500, ls: '0.06em', tx: 'NO THANKS' }),
        O(268, 120, 96, 36, { c: G, fs: 13.5, fw: 500, ls: '0.06em', tx: 'ALLOW' })
      ], { alt: 'One-time card asking about screenshots', line: '1px solid #222222' })].concat(HOME_DOCS.slice(0, 6)) }),
      lowStorage: home({ dialog: { title: 'Your phone is almost full', top: 240, items: [
        dp('Only 180 MB is free. SMscanner warns below 200 MB and stops saving new pages, backups and tool results below 50 MB, so nothing is left half-saved.'),
        dsmall('FREE UP SPACE opens Android’s storage settings.')
      ], btns: ['OK', 'FREE UP SPACE'] } }),
      discardScan: { bg: '#000000', items: cameraBackdrop(), dialog: { title: 'Discard 3 pages?', top: 290, items: [dp('The 3 pages you took in this scan will be deleted.')], btns: ['KEEP SCANNING', 'DISCARD'] } },

      // ---------------- Backup and restore ----------------
      backupProgress: Object.assign(backupScreen(true), { dialog: { title: 'Backing up', top: 260, items: [
        dprog('Copying pages', 40, '84 of 212 pages', '40%'),
        dsmall('You can leave SMscanner; the backup carries on and a notification says when it’s done.')
      ], btns: ['CANCEL'] } }),
      backupPassword: Object.assign(backupScreen(true), { dialog: { title: 'Protect this backup', top: 200, items: [
        dfield('Password', 'sm-family-2026', { secret: true, eye: true }),
        dfield('Type it again', 'sm-family-2026', { secret: true }),
        dsmall('You’ll need this password to restore. SMscanner can’t recover a forgotten password.')
      ], btns: ['CANCEL', 'BACK UP'] } }),
      backupDone: Object.assign(backupScreen(true), { dialog: { title: 'Backup saved', top: 270, items: [
        dp('SMscanner-backup-2026-11-27.smbackup'),
        dsmall('48 documents · 212 pages · 212 MB · saved to Google Drive › My Drive')
      ], btns: ['OK'] } }),
      restoreSummary: Object.assign(backupScreen(true), { dialog: { title: 'Restore this backup?', top: 240, items: [
        dp('48 documents and 212 pages, made on 20 Nov 2026 at 09:14.'),
        dsmall('2 of them are already on this phone and will be skipped. Nothing on this phone is deleted or changed.')
      ], btns: ['CANCEL', 'RESTORE'] } }),
      restorePassword: Object.assign(backupScreen(true), { dialog: { title: 'This backup has a password', top: 250, items: [
        dfield('Password', 'familyscan', { secret: true, eye: true, err: 'That password didn’t open this backup.' })
      ], btns: ['CANCEL', 'OPEN'] } }),
      restoreResult: Object.assign(backupScreen(true), { dialog: { title: 'Restored 46 documents', top: 260, items: [
        dp('2 were already on this phone. Thumbnails and PDFs are being rebuilt in the background; you can use SMscanner meanwhile.')
      ], btns: ['OK'] } }),
      autoBackup: {
        bar: { kind: 'up', title: 'Automatic backup' },
        items: [
          row('Automatic backup', 'Makes a backup file once a week', { r: 'switch', on: true }),
          hdr('WHERE'),
          row('Folder', 'Download/SMscanner', { icon: 'i-folder', r: 'act', act: 'CHANGE' }),
          note('Google Drive folders usually can’t be chosen here. To keep a copy in Drive, use Copy to Google Drive.'),
          hdr('WHEN'),
          row('Day', 'Sunday', { r: 'chev' }),
          row('Keep', 'The last 3 automatic backups. Older ones are deleted.'),
          note('Runs only when something changed since the last backup, and not while the battery or storage is low.'),
          hdr('STATUS'),
          row('Last automatic backup', 'Sun 23 Nov 2026, 03:12 · 208 MB'),
          row('Next', 'Sun 30 Nov 2026')
        ]
      },
      backupFailedBanner: home({ items: [banner('Automatic backup failed. Choose the folder again.', { tone: 'red', act: 'FIX' })].concat(HOME_DOCS.slice(0, 7)) }),

      // ---------------- App lock ----------------
      lockScreen: { items: [pv(816, pinPad({ logo: true, title: 'Enter your PIN', filled: 2, slots: 4, fp: true, forgot: true, y0: 40 }), { alt: 'Lock screen with PIN keypad' })] },
      lockWait: { items: [pv(816, pinPad({ logo: true, title: 'Too many wrong tries', filled: 0, slots: 4, fp: false, forgot: true, y0: 40, msg: 'Try again in 0:28', msgColor: '#F0B05C', keysOp: 0.3 }), { alt: 'Lock screen waiting after wrong PINs' })] },
      setPin: {
        bar: { kind: 'up', title: 'Set a PIN' },
        items: [pv(690, pinPad({ title: 'Choose a PIN', sub: '4 to 8 digits', filled: 4, slots: 8, y0: 20 }), { alt: 'Choosing a PIN' })],
        bottom: { kind: 'btn', label: 'NEXT', icon: 'i-chev' }
      },
      confirmPin: {
        bar: { kind: 'up', title: 'Set a PIN' },
        items: [pv(690, pinPad({ title: 'Enter it again', filled: 0, slots: 8, y0: 20, err: true, msg: 'The PINs didn’t match. Try again.', msgColor: '#FF8A80' }), { alt: 'Confirming the PIN' })],
        bottom: { kind: 'btn', label: 'CONFIRM', dis: true }
      },
      recoveryCode: {
        bar: { kind: 'up', title: 'Your recovery code' },
        items: [
          para('If you ever forget your PIN, this code is the only way back in.', { pad: '18px 16px 6px' }),
          pv(120, [O(30, 20, 330, 80, { bd: '2px solid ' + G, bg: '#141414', fs: 30, fw: 500, ls: '0.12em', ff: "'Roboto Mono', Consolas, monospace", tx: 'K7Q2-M9XP-4TRA' })], { alt: 'Recovery code K7Q2-M9XP-4TRA' }),
          para('Write it down and keep it somewhere safe, away from this phone. It won’t be shown again unless you confirm with your fingerprint in Settings › App lock.', { color: '#BDBDBD', font: '400 14px/21px Roboto, sans-serif' }),
          row('I’ve written it down', null, { r: 'check', on: true })
        ],
        bottom: { kind: 'btn', label: 'DONE' }
      },
      forgotPin: {
        bar: { kind: 'up', title: 'Forgot your PIN?' },
        items: [
          para('Enter the recovery code you wrote down when you set your PIN.', { pad: '18px 16px 6px' }),
          field('Recovery code', 'K7Q2-M9XP-4TRA', { focus: true, font: "500 20px 'Roboto Mono', Consolas, monospace", help: 'Letters and numbers; dashes and spaces don’t matter.' }),
          note('Next you choose a new PIN. Your documents stay exactly as they are.'),
          note('Lost the code too? The only way in is to clear SMscanner’s data in Android’s app settings, which deletes your documents. You can then restore them from a backup.', { color: '#F0B05C' })
        ],
        bottom: { kind: 'btn', label: 'CONTINUE' }
      },

      // ---------------- Updates and Google Drive ----------------
      updateDownloading: Object.assign(onlineScreen(), { dialog: { title: 'Downloading SMscanner 1.1.0', top: 260, items: [
        dprog('From SMscanner’s GitHub page', 62, '26 of 42 MB', '62%'),
        dsmall('When it’s done, SMscanner checks the file before Android installs it.')
      ], btns: ['CANCEL'] } }),
      updateFailed: Object.assign(onlineScreen(), { dialog: { title: 'This update couldn’t be checked', top: 260, items: [
        dp('So it wasn’t installed. The download may have been damaged. Your SMscanner is unchanged.')
      ], btns: ['OK', 'TRY AGAIN'] } }),
      allowInstalls: Object.assign(onlineScreen(), { dialog: { title: 'Allow SMscanner to install updates', top: 240, items: [
        dp('Android asks once. On the next screen, turn on “Allow from this source”, then press Back to come here.'),
        dsmall('This lets SMscanner install only its own updates, after checking them.')
      ], btns: ['CANCEL', 'CONTINUE'] } }),
      driveExplain: Object.assign(backupScreen(false), { dialog: { title: 'Copy backups to Google Drive', top: 200, items: [
        dp('After each automatic backup, SMscanner uploads the file to an “SMscanner” folder in your own Google Drive.'),
        dsmall('You sign in with Google once. SMscanner can see only the files it puts there, nothing else in your Drive. Uploads use the internet, on Wi-Fi only unless you change it, and the last 3 backups are kept.')
      ], btns: ['CANCEL', 'SIGN IN'] } }),
      driveStop: Object.assign(backupScreen(true), { dialog: { title: 'Stop copying to Google Drive?', top: 260, items: [
        dp('Backups already in your Drive stay there. SMscanner signs out and no longer has access.')
      ], btns: ['CANCEL', 'STOP'] } }),

      // ---------------- Opening files from other apps ----------------
      viewer: viewerBase(),
      viewerFind: viewerBase({
        bar: { kind: 'search', title: 'Find in this file', query: 'rent', sub: '2 of 7' },
        items: [pv(690, [
          sheet(35, 24, 320, 452, { tone: '#37474F', lines: 22 }),
          O(67, 120, 46, 12, { bg: 'rgba(240, 176, 92, 0.55)' }),
          O(150, 182, 46, 12, { bg: G, op: 0.75 }),
          O(220, 264, 46, 12, { bg: 'rgba(240, 176, 92, 0.55)' }),
          O(95, 600, 200, 40, { fs: 16, c: '#E0E0E0', tx: '‹   1 / 12   ›' }),
          O(20, 640, 350, 20, { fs: 12.5, c: '#8A8A8A', tx: 'Matches on this page are marked; the current one is green' })
        ], { bg: '#141414', alt: 'Page with search matches marked' })]
      }),
      pdfPassword: viewerBase({ dialog: { title: 'This PDF has a password', top: 240, items: [
        dp('Enter it to open “Salary certificate.pdf”.'),
        dfield('Password', 'abc123', { secret: true, eye: true })
      ], btns: ['CANCEL', 'OPEN'] } }),
      cantOpen: home({ dialog: { title: 'This file couldn’t be opened', top: 250, items: [
        dp('“Scan_0042.pdf” may be damaged, or it’s a kind of file SMscanner doesn’t read.'),
        dsmall('If it’s a damaged PDF, Tools › Repair may be able to fix it.')
      ], btns: ['OK'] } }),
      addedToDocs: viewerBase({ bottom: { kind: 'btn', label: 'ADDED TO SMSCANNER', dis: true }, snack: { text: 'Added to Docs as “Lease agreement”', act: 'OPEN' } })
    };
