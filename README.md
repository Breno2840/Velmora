# Velmora

**A focused, offline-first manga reader for Android.**

Velmora is a native Android application with Kotlin as its primary language and Java interoperability where it provides a concrete benefit. The first beta prioritizes a reliable reading foundation before advanced page-turn rendering.

## Product direction

- Mobile-first interface designed for compact Android screens.
- Premium library with a large, centered featured manga carousel.
- Immersive reader with configurable reading direction and page layout.
- Offline-first library and reading progress.
- Careful memory use through bounded image decoding and caching.
- Custom page-curl rendering kept separate from reading-position state.

## First beta roadmap

1. Native Android project and Material 3 foundation.
2. Responsive library screen with a featured-cover carousel and empty state.
3. Import and validation pipeline for local manga archives and image folders.
4. Natural page ordering and explicit handling of unreadable/unsupported entries.
5. Reader state model with persistent progress.
6. Basic page rendering first; realistic page curl only after navigation and memory behavior are stable.

## Technology

- Kotlin-first Android application, with Java interoperability.
- Android Gradle Plugin 9.4.0 with built-in Kotlin support.
- Gradle 9.6.0, JDK 17, compile SDK 37, minimum Android 6.0 (API 23).
- AndroidX and Material Components.
- Native Android rendering APIs for the reader.

## Build

The GitHub Actions workflow builds the debug APK using Gradle 9.6.0 and JDK 17.

For a local command-line build, install Gradle 9.6.0 and run:

```bash
gradle assembleDebug
```

The repository currently includes the pinned Wrapper distribution configuration; the standard Wrapper launcher files still need to be generated once from a trusted Gradle 9.6.0 installation:

```bash
gradle wrapper --gradle-version 9.6.0 --distribution-type bin
```

After that, use `./gradlew assembleDebug`.

## Status

Early foundation. The library screen is a visual starting point; manga import, real cover extraction, persistent library data, reader navigation, and page-turn animation are not implemented yet. No physical-device build has been verified yet.
