# PDF Viewing Engine Decision — Block 16 (2026-11-29)

## Candidates

1. **Android `PdfRenderer` + bundled `PdfBox-Android 2.0.27.0`**
   - **APK size delta:** **0.00 MB** (`PdfRenderer` is built into Android since API 21; `PdfBox-Android` is already bundled for `PdfBuilder`).
   - **Rendering quality & speed:** Native PDFium inside Android OS (`PdfRenderer`), hardware-accelerated, renders standard A4 page at 2× screen density in ~18–40 ms on Samsung Galaxy S24 Ultra.
   - **Password-protected PDFs:** Handled on every Android version (API 26–37) by unlocking via `PdfBox-Android` (`PDDocument.load(file, password)` → `setAllSecurityToBeRemoved(true)` → app-private temp cache file deleted on close), then rendering with `PdfRenderer`.
   - **Text search (Find):** `PdfBox-Android` `PDFTextStripper` extracts page text and normalized word bounding boxes directly for text PDFs; scanned PDFs with empty embedded text automatically fall back to SMscanner's offline OCR engine (`Reading page X of Y…`).
   - **Security & F-Droid:** Zero extra native `.so` binaries, zero extra C/C++ attack surface, zero F-Droid build complexity, deterministic builds preserved.

2. **MuPDF (AGPL-3.0 native JNI)**
   - **APK size delta:** **+16 to +22 MB** across `arm64-v8a` / `armeabi-v7a` native libraries.
   - **F-Droid build impact:** Requires compiling native MuPDF C library + JNI bindings reproducibly on F-Droid build servers.
   - **Benefit:** Slightly faster text extraction on 500+ page text PDFs, built-in form annotation rendering.

## Decision

**Choose Android `PdfRenderer` + bundled `PdfBox-Android 2.0.27.0`** (with S14 limits: max 100 MB file size, max 500 pages, max 4096 px bitmap dimension, bounded off-main-thread rendering and text extraction). MuPDF is not added.
