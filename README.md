# Velmora

**A focused, offline-first book and manga reader for Android.**

Velmora is a native Android application built with Kotlin, with Java interoperability where useful. The beta focuses on dependable local imports, a polished library, and a configurable reading experience.

## Current beta

- Animated opening screen and a mobile-first personal library.
- Import EPUB books, CBZ/ZIP archives, CBR/RAR archives, or multiple image files through Android's system document picker.
- EPUB files found during storage scans are extracted into private app storage and opened with the EPUB reader.
- EPUB reader with table of contents, chapter transitions, scroll restoration, font size, line spacing, light/sepia/dark themes, and keep-screen-on.
- Image reader with swipe, edge-tap, previous/next navigation, and OpenGL page-curl rendering.
- Persistent local library, last-read position, reading direction, page fit, and per-book reader preferences.
- Reading time, reading sessions, page/chapter turn counts, and unlockable achievements.
- Configurable library covers or spine layouts and optional book-opening animations.
- Bounded image decoding for more modest devices.
- Import limits: up to 2,000 pages, 40 MB per image, and 512 MB per EPUB.

Supported image formats: JPG, JPEG, PNG, WebP, BMP.

## Product direction

- Mobile-first premium library with large, readable covers.
- Immersive reader with configurable reading direction and page layout.
- Offline-first library and reading progress.
- Careful memory use through bounded image decoding and caching.
- Realistic 3D page curl for image archives; EPUB uses animated chapter transitions.

## Build

The GitHub Actions workflow builds the debug APK using Gradle 9.6.0 and JDK 17.

```bash
gradle --no-daemon assembleDebug
```

## Current limitations

- Folder-tree import and chapter grouping for image archives are not implemented yet.
- Imported titles currently use the selected archive's filename or the EPUB package title.
- Library data is stored locally in app-private storage. Uninstalling the app removes imported files.
- Reading time is measured while a reader is open and is capped per session to avoid counting time spent in the background.
