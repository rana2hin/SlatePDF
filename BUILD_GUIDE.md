# SlatePDF — Native Android Tablet PDF Reader

A tablet-first, native Kotlin + Jetpack Compose + Material 3 PDF reader built for large screens.

## Included in This Initial Build
- **Multi-Tab PDF Browsing:** Open and switch between multiple PDFs with independent scroll position, zoom, view mode, and reading theme per tab.
- **Dual-Page Book Spread:** Toggle between single-page continuous scroll and two-page spread mode with an optional Cover Page Offset (page 1 solo, then 2–3, 4–5, etc.).
- **Side-by-Side Split-Screen Tabs:** Split the tablet screen into two independent tabbed panes with a draggable divider (30%–70%). Open different PDFs in each pane, move tabs across panes, swap panes, or duplicate a PDF to read two sections side-by-side.
- **High-Performance Native Engine:** Thread-safe `PdfRenderer` engine with shared URI sessions, background `Dispatchers.IO` decoding, and dynamic LRU `Bitmap` caching.
- **Material 3 Reading Modes:** Dynamic Color (Material You), Day, Sepia, Dark Smart-Invert, and OLED True Black via GPU `ColorFilter.colorMatrix`.
- **Collapsible Thumbnail Pane & Page Scrubber:** Fast visual navigation per pane.
- **Starter Ink & Highlighter Layer:** Per-page freehand Pen, multiply-blend Highlighter, Undo, and Clear.

## Applying This Patch & Building on GitHub Actions
1. Apply the patch in your local clone of your GitHub repository:
   ```bash
   git apply slate_pdf_reader.patch
   git add .
   git commit -m "feat: initial SlatePDF Android tablet reader with tabs, dual-page, and split-screen"
   git push origin main
   ```
2. Open the **Actions** tab on GitHub — the **Build SlatePDF Android APK** workflow runs automatically and uploads `SlatePDF-debug-apk` as a downloadable artifact.
