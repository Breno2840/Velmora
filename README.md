# Velmora

**A focused, offline-first manga reader for Android.**

Velmora is a native Android application built with Kotlin, with Java interoperability where useful. The beta prioritizes dependable local imports and reading before advanced page-turn rendering.

## Current beta

- Import a single CBZ/ZIP or CBR/RAR archive, or multiple image files through Android's system document picker.
- Extract supported images from ZIP and RAR archives into private app storage; no broad storage permission is requested.
- Natural filename ordering for pages.
- Persistent local library and last-read page.
- Full-screen reader with swipe, edge-tap, and previous/next navigation.
- Bounded image decoding for more modest devices.
- Import limits: up to 2,000 pages, 40 MB per image, and 500 MB per import.

Supported image formats: JPG, JPEG, PNG, WebP, BMP.

## Product direction

- Mobile-first premium library with large, readable covers.
- Immersive reader with configurable reading direction and page layout.
- Offline-first library and reading progress.
- Careful memory use through bounded image decoding and caching.
- Custom page-curl rendering only after core reading behavior is stable.

## Build

The GitHub Actions workflow builds the debug APK using Gradle 9.6.0 and JDK 17.

```bash
gradle assembleDebug
```

## Current limitations

- Folder-tree import and chapter grouping are not implemented yet.
- Imported titles currently use the selected archive's filename (or a generic title for a set of images).
- The reader uses standard page display; realistic 3D page curl is planned for a later iteration.
- Library data is stored locally in app-private storage. Uninstalling the app removes imported files.
