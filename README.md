# BookGoblin

An offline-first native Android library and reading tracker, inspired by the BookGoblin concept and built using FitGoblin's Android/Compose build foundation.

## First milestone

Add, edit, search, filter and delete books, manga, comics and audiobooks. Record reading status, page or listening-minute progress and notes. Home shows currently reading items; Stats shows simple collection totals. The app starts with an empty library and works without an account or network.

Your library is stored locally in app-private storage. It does not sync, and uninstalling or clearing app data deletes it. Backup/export, cover art, barcode lookup, reading history, streaks, challenges, audio playback and the shared Goblin backend are not implemented yet. Audiobook tracking records minutes; it does not play audio.

## Build

Use JDK 17 and Android SDK 35. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest`; the APK is at `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds a debug APK on pushes and pull requests. Debug builds are for testing, and independently signed builds cannot necessarily update each other.
