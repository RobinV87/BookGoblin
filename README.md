# BookGoblin

**Your books, your library, your data.**

BookGoblin is a local-first Android app for cataloguing the books you own, keeping track of what you read, and remembering the stories along the way. Build your personal library without creating an account or depending on a cloud service.

## Download

Requires **Android 8.0 (API 26) or newer**.

| Channel | Download |
| --- | --- |
| Beta (early access) | [Download beta APK — 0.3.0-beta.2](https://github.com/RobinV87/BookGoblin/releases/download/android-build-65/BookGoblin-Android.apk) · [Release notes and checksum](https://github.com/RobinV87/BookGoblin/releases/tag/android-build-65) |
| Stable | [Latest stable release (APK)](https://github.com/RobinV87/BookGoblin/releases/latest/download/BookGoblin-Android.apk) · [Release notes](https://github.com/RobinV87/BookGoblin/releases/latest) |

[**All releases, including newer betas**](https://github.com/RobinV87/BookGoblin/releases) · [Changelog](CHANGELOG.md)

GitHub's "Latest" label points to the stable channel; betas appear as pre-releases. Choose the most recent beta on the full releases page if it is newer than the download above.

## What you can do

- **Build your library.** Catalogue physical books, ebooks, manga, comics and audiobooks. Browse cover shelves or lists, search, filter and organize by series, author, genre, custom lists, ratings and ownership.
- **Keep track of reading.** See your current books, reading status, progress and reading insights. Record physical pages and keep personal journal notes in the Scriptorium.
- **Discover and collect.** Scan ISBN barcodes, search for editions and covers, and maintain wishlists and favorite authors. Metadata and covers from online sources can vary by edition; verify the details for your own copy.
- **Bring your collection with you.** Import Goodreads or StoryGraph CSV files with a preview of new, duplicate and invalid entries. Existing books are preserved.
- **Remember the story.** Optionally link compatible, officially signed [GoblinReader](https://github.com/RobinV87/GoblinReader) installations for a consented, spoiler-scoped Codex preview. Your print journal stays independent, and your physical reading position is yours to log.
- **Protect the hoard.** Create portable exports and local recovery snapshots, and optionally configure GoblinSync backup destinations.

BookGoblin is a catalogue and reading tracker, not an ebook or audiobook player. Use GoblinReader to read EPUBs.

## Privacy and data ownership

BookGoblin is designed around local ownership: no account required for your library, no advertisements and no tracking as part of the reading experience. Your collection, notes and progress stay in your app's local storage unless you explicitly export or configure a backup.

Online book lookup, cover downloads, update checks and optional backup destinations need a network connection. Online lookup sends the relevant search to the metadata provider. The core library works offline. Imports are processed on your device.

Automatic local snapshots are helpful, but clearing app data or uninstalling deletes app-private storage. Keep an independent portable backup outside the app. Optional backup destinations include local storage, NAS, configured Google Drive or a self-hosted vault; provider-specific recovery requirements apply. Backup is not automatic two-way synchronization, and Reader links may need to be recreated after recovery.

## Install and update

1. Download the official APK from your chosen release above (not the "Source code" ZIP).
2. Open it on your Android device. If Android prompts for permission to install from that source, review the prompt and approve only if you trust the APK.
3. For an existing installation, export a backup first and install the new APK over the existing app. **Do not uninstall BookGoblin just to update.**
4. In the app, open **Settings → App updates**, select your preferred release channel and check for updates. Confirm installation in Android when prompted.

Beta is opt-in and may contain bugs. Switching to Stable does not downgrade an installed beta. Check that the library, journal, progress and covers are intact after an upgrade. Never rely on a single backup destination or restore a newer backup into an unsupported older version.

## The Goblin reading ecosystem

| Project | Purpose |
| --- | --- |
| **BookGoblin** | Your collection, wishlist and reading history |
| [GoblinReader](https://github.com/RobinV87/GoblinReader) | A dedicated Android reading companion |
| [GoblinEngine](https://github.com/RobinV87/GoblinEngine) | Shared infrastructure for the Goblin apps |

Each app is useful independently. Integrations are optional; they do not turn your local libraries into a shared editable database.

## Feedback and development

BookGoblin is in active development. Share reproducible bugs and suggestions in [GitHub Issues](https://github.com/RobinV87/BookGoblin/issues), including your app version, Android version, expected behavior and steps to reproduce. Do not attach private library data, credentials or recovery keys.

Build from source using JDK 17 and Android SDK 37:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Debug builds are for development and may not share the production APK's signing certificate. They cannot necessarily update an official installation. See [Android release](docs/ANDROID_RELEASE.md) and [Android updates](docs/ANDROID_UPDATES.md) for signing, release and upgrade requirements.
