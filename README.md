# BookGoblin

An offline-first native Android library and reading tracker, inspired by the BookGoblin concept and built using FitGoblin's Android/Compose build foundation.

## First milestone

Add, edit, search, filter and delete books, manga, comics and audiobooks. Record reading status, page or listening-minute progress and notes. Home shows currently reading items; Stats shows simple collection totals. The app starts with an empty library and works without an account or network.

Your library is stored locally in app-private storage. It does not sync, and uninstalling or clearing app data deletes it. Backup/export, cover art, barcode lookup, reading history, streaks, challenges, audio playback and the shared Goblin backend are not implemented yet. Audiobook tracking records minutes; it does not play audio.

## Build

Use JDK 17 and Android SDK 35. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`; the APK is at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds a debug APK on pushes and pull requests. Debug builds are for testing, and independently signed builds cannot necessarily update each other.

## Android updates

Tap **Updates → Check for updates** to check public GitHub Android releases. When a newer release is available, choose **Download & install** and confirm in Android. The app checks the APK's package, build number and signing certificate before handing it to Android. On the first attempt, Android may ask you to allow BookGoblin to install apps; return to BookGoblin and tap **Install update**.

A GitHub commit alone does not publish an update. To enable repeatable, installable updates, create a dedicated Android debug keystore (alias `androiddebugkey`, store and key passwords `android`), keep a private backup, and add its base64 contents as the repository Actions secret `BOOKGOBLIN_ANDROID_KEYSTORE_BASE64`. Manually run **Android build** on `main` with **Publish a signed Android prerelease** enabled. This builds an incrementing version, uploads it and publishes `BookGoblin-Android.apk`. Keep using the same keystore for all builds intended to update one another. Never commit the keystore.

Install the first signed prerelease from GitHub Releases. An older APK built with a different signing key cannot be updated in place. Android requires the same signing certificate; do not uninstall a copy containing a library you need, as the app does not yet support backup or transfer.

## Book lookup and covers

In Add Book, enter at least three characters of a title to search Open Library. Select a result to fill title and author, a representative page count (when available), and a cover. Open Library results may combine editions, so page counts and covers can differ from your copy; edit the fields as needed. Your search title is sent to Open Library. Covers are downloaded from Open Library the first time and kept in an up-to-150 MB image cache for faster repeat viewing. Cached covers can be shown offline, but Android may clear cached data and older entries are removed as the cache fills. Chosen cover photos remain in private app storage. You can choose your own cover image instead. Existing local covers and books still work without internet.

## Library backup and reading history

Open **Updates → Backup & restore** to save a JSON backup with books, lists, ratings, reading history and locally selected covers (up to 50 MB total, 5 MB per cover). The file contains your notes and is not encrypted. Restore validates and previews the file before replacing this device's library. Back up the current library before restoring. Online cover links are included, but the cached online images are not; they need internet to load again.

Use the book editor to assign favorites, comma-separated custom lists, series and series number, genre and a 1–5 star rating. Filter by list or series in My Library; Series orders books by series and number. Increasing existing progress records the increase on that day, in pages or audiobook minutes. Existing progress and new books' starting progress are not backfilled as reading history; reducing progress does not erase previous entries. Deleting a book also deletes its history. Stats show recorded activity separately from current progress.

Search results include recognized Open Library subjects as genres. After choosing a result, BookGoblin checks matching editions for a series and number when available. Open Library data varies between editions; check the suggested values. Personal lists, progress, favorites and ratings remain yours to fill in.
