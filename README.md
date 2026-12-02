# BookGoblin

An offline-first native Android library and reading tracker, inspired by the BookGoblin concept and built using FitGoblin's Android/Compose build foundation.

## Features

Add, edit, search, filter and delete books, manga, comics and audiobooks. Record reading status, page or listening-minute progress and notes. Home shows currently reading items; Stats includes reading analytics. Track physical and digital ownership, wishlists, favorite authors, series, custom lists, ratings and Scriptorium journal notes. Scan ISBN barcodes or look up books by ISBN. The app starts with an empty library and works without an account or network.

Your library is stored locally in app-private storage. It does not sync, and uninstalling or clearing app data deletes it. Audio playback and the shared Goblin backend are not implemented. Audiobook tracking records minutes; it does not play audio.

## Build

Use JDK 17 and Android SDK 35. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`; the APK is at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds a debug APK on pushes and pull requests. Debug builds are for testing, and independently signed builds cannot necessarily update each other.

## Android updates

Tap **Options → App updates → Check for updates** to check public GitHub Android releases. When a newer release is available, choose **Download & install** and confirm in Android. The app checks the APK's package, build number and signing certificate before handing it to Android. On the first attempt, Android may ask you to allow BookGoblin to install apps; return to BookGoblin and tap **Install update**.

A GitHub commit alone does not publish an update. The tag-based release procedure, existing key requirements and upgrade compatibility checks are documented in [Android release](docs/ANDROID_RELEASE.md). Never generate a replacement for the existing key or commit it to the repository. A build signed by a different key cannot update an existing installation in place. Back up your library before changing installations and verify that the backup can be restored.

## Book lookup and covers

In Add Book, enter at least three characters of a title to search Open Library. Select a result to fill title and author, a representative page count (when available), and a cover. Open Library results may combine editions, so page counts and covers can differ from your copy; edit the fields as needed. Your search title is sent to Open Library. Covers are downloaded from Open Library the first time and kept in an up-to-150 MB image cache for faster repeat viewing. Cached covers can be shown offline, but Android may clear cached data and older entries are removed as the cache fills. Chosen cover photos remain in private app storage. You can choose your own cover image instead. Existing local covers and books still work without internet.

## Import your existing library

Export your library as CSV from Goodreads (My Books → Import and export) or StoryGraph (Manage Account → Export StoryGraph Library). In BookGoblin, open **Options → Import library → Choose CSV file**. The app detects the source and previews new books, duplicates and invalid rows before saving.

Imports run locally, without sending the CSV to a server. Existing library and wishlist entries are preserved; matching ISBNs or normalized title and author are skipped, including duplicates within the file. UTF-8 CSV files up to 10 MB are supported.

Titles, authors, valid ISBNs, statuses, ratings, reviews, tags/shelves, available page counts and publication years are imported. Known owned formats are recorded when ownership is explicit. Dates, read counts and original fractional ratings are retained in notes; they do not create daily reading history. Fractional ratings round to whole stars, and did-not-finish maps to On hold. Unknown totals remain unknown; audiobook page counts are not treated as minutes. Covers, moods and other platform-specific fields are not imported. Keep the original CSV and make a JSON backup before importing.

## Export and recovery

Use **Options → Export library** for a spreadsheet-compatible CSV including wishlist records. Formula-like cells are prefixed with an apostrophe for spreadsheet safety. CSV is not a full backup or a supported BookGoblin re-import format; use JSON for complete library recovery. If the stored library cannot be decoded, startup offers the previous valid saved library or local snapshots for explicit recovery. The existing SharedPreferences format is retained to avoid a database migration before beta.

## Automatic local backups

BookGoblin creates one validated daily snapshot while the app is running and retains the seven most recent daily snapshots plus seven safety/manual snapshots. Open **Options → Backup & restore** to create or restore a local snapshot. A safety snapshot is required before CSV import or library replacement; if it fails, the operation stops. Snapshots include library entries and locally stored covers within the existing 50 MB backup limit. They are private to the app and are deleted when app data is cleared or the app is uninstalled. Export a separate JSON backup for device loss. No background scheduling while the app is closed is promised.

## Library backup and reading history

Open **Options → Backup & restore** to save a JSON backup with books, lists, ratings, reading history and locally selected covers (up to 50 MB total, 5 MB per cover). The file contains your notes and is not encrypted. Restore validates and previews the file before replacing this device's library. Back up the current library before restoring. Online cover links are included, but the cached online images are not; they need internet to load again.

Use the book editor to assign favorites, comma-separated custom lists, series and series number, genre and a 1–5 star rating. Filter by list or series in My Library; Series orders books by series and number. Increasing existing progress records the increase on that day, in pages or audiobook minutes. Existing progress and new books' starting progress are not backfilled as reading history; reducing progress does not erase previous entries. Deleting a book also deletes its history. Stats show recorded activity separately from current progress.

Search results include recognized Open Library subjects as genres. After choosing a result, BookGoblin checks matching editions for a series and number when available. Open Library data varies between editions; check the suggested values. Personal lists, progress, favorites and ratings remain yours to fill in.

Release design and migration details: [Android release](docs/ANDROID_RELEASE.md) and [Android updates](docs/ANDROID_UPDATES.md).
