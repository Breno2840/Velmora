# Velmora

**A focused, offline-first manga reader for Android.**

Velmora is being built as a native Android application with Kotlin as its primary language and Java interoperability where it provides a concrete benefit. The first release is focused on a reliable reading foundation before advanced page-turn rendering.

## Product direction

- Mobile-first interface designed for compact Android screens.
- Premium library with a large, centered featured manga carousel.
- Immersive reader with configurable reading direction and page layout.
- Offline-first library and reading progress.
- Careful memory use through bounded image decoding and caching.
- Custom page-curl rendering is planned as a separate rendering layer, not coupled to reading-position state.

## First beta scope

1. Native Android project and Material 3 foundation.
2. Responsive library screen with a featured-cover carousel and empty state.
3. Import and validation pipeline for local manga archives and image folders.
4. Natural page ordering and explicit handling of unreadable/unsupported entries.
5. Reader state model with persistent progress.
6. Basic page rendering first; realistic page curl only after navigation and memory behavior are stable.

## Technology

- Kotlin-first Android application, with Java interoperability.
- AndroidX and Material 3.
- Gradle Kotlin DSL.
- Native Android rendering APIs for the reader.

## Build

Open the project in Android Studio and allow Gradle sync. Build the debug variant with:

```bash
./gradlew assembleDebug
```

## Status

Early foundation. The project is not yet a feature-complete reader and has not been validated on physical devices.
