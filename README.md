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
