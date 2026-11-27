# Pieces of the old app to reuse

Copied from the old Abdul's Scanner app (version 1.0.5, commit `c2d74f3`, 11 November 2026) so SMscanner never needs the old repository. Same owner, so the code can be reused. SPEC section 14 says which block uses each piece. **These are references, not drop-in code:** rename the package to `io.github.syedmsidsm.smscanner`, adapt names to SPEC section 6, and keep the tests passing.

| Folder / file | What it is | Used in | What to change when reusing |
| --- | --- | --- | --- |
| `code/Filters.kt` + `code/PageEntity.kt` (its `PageFilter` enum) | The 7 page filters on pixel arrays: No shadow, Original, Lighten, Magic Color (`ENHANCED`), Grayscale, B&W, Eco | Block 5 | Rename `ENHANCED` to `MAGIC_COLOR`. Keep "beta" on No shadow until its golden test passes and the owner likes it. |
| `tests/FiltersTest.kt`, `tests/FiltersGoldenTest.kt` | Unit and golden tests for the filters | Block 5 | Point the golden test at `docs/reference/old-app/filters/samples/` (it looks for `test-photo.jpg` and `filter-<name>.png`). |
| `filters/reference_filters.py`, `filters/make_samples.py`, `filters/samples/` | The Python reference the filters were matched against, and the golden images | Block 5 | None; re-run `make_samples.py` only if a filter is changed on purpose, and get the owner's OK. |
| `code/SearchNormalizer.kt`, `tests/SearchNormalizerTest.kt` | Folds Arabic/Urdu letter forms and diacritics for search | Block 8 | None beyond the package name. Add Kannada and Urdu test cases. |
| `code/QrParser.kt`, `code/QrHistoryEntity.kt` (its `QrValueType` enum), `tests/QrParserTest.kt` | Reads QR contents into URL, Wi-Fi, phone, email, SMS, contact, geo, text | Block 19.2 | Keep the rule: only `http`, `https` and `www.` become links. |
| `code/DocxToHtml.kt`, `code/XlsxToHtml.kt`, `code/HtmlPrinter.kt`, `tests/DocxToHtmlTest.kt`, `tests/XlsxToHtmlTest.kt` | Word and Excel files to HTML, then to PDF through Android's print system | Block 21 | **Must add SPEC S2 and S3:** refuse any XML containing `<!DOCTYPE`, and cap entry and total sizes (the old code had neither). Keep JavaScript off in the web view (S4). |
| `code/BackupDtos.kt`, `docs/old-backup-format-v1.md` | The old backup format (`abdulsscanner-backup` v1) | Block 10 | **Read old backups with a new reader.** The old reader trusted IDs from the file (a document named `..` could make the clean-up delete everything). Validate every ID and path (S1, S2). |
| `detect-tests/` (7 photos + `expected.json`), `tests/PageDetectorGoldenTest.kt` | Hard page-edge photos with the expected corners | Block 3 | The photos are the benchmark set; the old detector itself is **not** reused. |
| `guidance/reference_guidance.py`, `guidance/reference_detect.py` | Reference state machine for capture hints ("Move closer", "Hold still"…) and the old detection sketch | Blocks 2, 3 | Port `reference_guidance.py` to Kotlin with the same results in tests. |
| `docs/CAMERA-ADDON.md`, `docs/FIXES-2.md` | Old behaviour notes for the camera, portrait lock, capture guidance and the screenshot card | Blocks 2, 3, 13 | Reference only. The pictures they mention were not copied; the approved designs in `docs/design/` replace them. Where they disagree with SPEC.md, SPEC.md wins. |

**Not copied on purpose:** the old OpenCV page detector, the 1,500-line camera screen, the fake PaddleOCR engine, the five save paths, the PIN code without lock-out, the old backup reader, and the owner's screenshots of the OKEN app (the designs already capture what was needed).
