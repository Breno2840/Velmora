# Changelog

All notable project changes are documented here.

## 0.1.0-beta04 — Large RAR import stability

- Avoided Junrar's memory-heavy InputStream archive cache by staging RAR files to disk and opening them with random file access.
- Increased the compressed archive and extracted-content limits to 1 GB, while retaining the 40 MB per-image safety limit.
- Delete the temporary RAR file after extraction or failure.


## 0.2.0-beta03 — CBR/RAR support

- Added RAR archive extraction for CBR and RAR manga files, including RAR5 support through Junrar.
- Kept archive extraction inside private app storage and enforced page/import size limits while reading entries.
- Updated the import guidance to list CBR/RAR alongside CBZ/ZIP.

## 0.2.0-beta02 — Import and reader

- Added CBZ/ZIP archive import through Android's Storage Access Framework.
- Added multi-image import for JPG, JPEG, PNG, WebP, and BMP.
- Added natural page ordering and validation of image files.
- Added private app storage for imported pages and persistent library metadata.
- Added a full-screen reader with swipe, edge-tap, and previous/next controls.
- Added automatic reading-position persistence.
- Added image decode downsampling and import size limits for device safety.
- Updated documentation to reflect the working beta scope.

### Still planned

- Folder-tree import and chapter grouping.
- Real cover thumbnails and a more expressive populated-library carousel.
- Reading settings and realistic 3D page curl.
- Automated tests and physical-device verification.
