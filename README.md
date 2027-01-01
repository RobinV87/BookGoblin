# BookGoblin

![BookGoblin illustrated banner: a cosy library and an illustrative phone mockup](docs/images/banner.jpg)

*Promotional artwork; actual app screenshots are shown below.*

**Your library. Your reading journey. Your data.**

BookGoblin is a local-first Android app for book lovers and collectors. Catalogue the books you own, find your next read, track your progress and keep a personal record of the stories you discover. Your library works offline, without a mandatory account or subscription.

Think of BookGoblin as your personal librarian and reading journal, not an ebook reader or an audiobook player. For reading DRM-free EPUBs and comics, use its optional companion [GoblinReader](https://github.com/RobinV87/GoblinReader).

## Get BookGoblin for Android

**Android 8.0 (API 26) or newer.** Designed for phones and tablets.

| Release channel | Download |
| --- | --- |
| **Beta: 0.3.0-beta.2 (build 65)** | [Download APK](https://github.com/RobinV87/BookGoblin/releases/download/android-build-65/BookGoblin-Android.apk) · [Release notes and checksum](https://github.com/RobinV87/BookGoblin/releases/tag/android-build-65) |
| Stable: 0.2.63 (build 63) | [Download APK](https://github.com/RobinV87/BookGoblin/releases/download/android-build-63/BookGoblin-Android.apk) · [Release notes](https://github.com/RobinV87/BookGoblin/releases/tag/android-build-63) |

[All releases, including newer betas](https://github.com/RobinV87/BookGoblin/releases) · [Changelog](CHANGELOG.md)

Beta is early-access software, not the finished 1.0 release. Newer pre-releases appear on the full releases page; GitHub's Latest label normally refers to the stable channel.

## See BookGoblin in action

Real Android screenshots from the beta, with only the system status and navigation bars cropped.

<table>
  <tr>
    <td align="center" width="33%"><a href="docs/images/home.jpg"><img src="docs/images/home.jpg" width="230" alt="BookGoblin Home with current reading and also-reading shelves"></a></td>
    <td align="center" width="33%"><a href="docs/images/book-details.jpg"><img src="docs/images/book-details.jpg" width="230" alt="Book details with edition information, progress logging and GoblinReader linking"></a></td>
    <td align="center" width="33%"><a href="docs/images/reading-insights.jpg"><img src="docs/images/reading-insights.jpg" width="230" alt="Reading insights showing collection completion, status breakdown and recorded pages"></a></td>
  </tr>
  <tr>
    <td align="center"><strong>Your reading life</strong><br>See current reads and return to your reading desk.</td>
    <td align="center"><strong>Every book, in detail</strong><br>Track progress, manage editions and link an EPUB.</td>
    <td align="center"><strong>Understand your habits</strong><br>Explore reading activity and collection trends.</td>
  </tr>
</table>

<details>
<summary>More screenshots: reading companions and collection trends</summary>

<table>
  <tr>
    <td align="center" width="50%"><a href="docs/images/reading-companions.jpg"><img src="docs/images/reading-companions.jpg" width="250" alt="Book details with Scriptorium and Living Codex shortcuts, journal tabs and edition fields"></a></td>
    <td align="center" width="50%"><a href="docs/images/collection-trends.jpg"><img src="docs/images/collection-trends.jpg" width="250" alt="Genre and author statistics from the collection"></a></td>
  </tr>
  <tr>
    <td align="center"><strong>Reading companions</strong><br>Access your journal, Living Codex and history.</td>
    <td align="center"><strong>Explore your collection</strong><br>Discover the genres and authors on your shelves.</td>
  </tr>
</table>

</details>

## Make your collection yours

| | What BookGoblin does |
| --- | --- |
| **Personal library** | Catalogue physical books, ebooks, manga, comics and audiobooks. Browse cover shelves or lists; organise by author, series, genre, status, custom lists, ratings and ownership format. |
| **Reading tracker** | See what you're currently reading, record pages or listening minutes, set daily goals and review your reading history and insights. |
| **Book discovery** | Scan ISBN barcodes, search titles and editions, explore authors, maintain wishlists and save your favourite authors. Choose your own covers or download available artwork. |
| **Scriptorium** | Keep personal notes, observations and a reading journal for each book. |
| **Living Codex** | Build your own reference to characters, places, concepts, theories and relationships. Keep scoped entries tied to your explicitly recorded reading position. |
| **Bring your library** | Preview and import Goodreads or StoryGraph CSV exports without replacing existing books. Repair missing ISBNs, authors or covers through dedicated maintenance tools. |
| **Protect the hoard** | Export your library, create local snapshots and optionally configure GoblinSync for local folders, NAS, Google Drive or a compatible self-hosted vault. |

BookGoblin does not download the contents of books, play audiobooks or require a social network. Online metadata is a convenience: verify ISBN, edition, cover and page count against your own copy.

## Better together, independent by design

![Illustrated ecosystem overview: BookGoblin and GoblinReader use GoblinEngine as a shared local-first foundation](docs/images/ecosystem.jpg)

*Concept illustration, not actual app screens or a shared database diagram.*

| App | Role |
| --- | --- |
| **BookGoblin** | Your personal library, wishlist, reading history and manual journals. |
| [GoblinReader](https://github.com/RobinV87/GoblinReader) | Your reading room for DRM-free EPUBs and comics, with saved progress and a personal story companion. |
| [GoblinEngine](https://github.com/RobinV87/GoblinEngine) | Shared local-first infrastructure, backup tools and app integration. |

With compatible officially signed apps on the same device, you can optionally share your BookGoblin catalogue and available saved covers with GoblinReader's Mood Reader. Link an exact EPUB to open it in GoblinReader, see an informational reading-progress estimate and request an approved, spoiler-scoped Codex preview.

These are optional, local integrations. BookGoblin's own collection and journals do not depend on GoblinReader. There is no shared editable database, automatic cross-edition journal merge or guaranteed live cross-device progress sync.

## Your library belongs to you

- Core library management, manual reading tracking and journals work offline.
- No mandatory account, advertising or subscription is part of the core reading-library experience.
- Online lookup sends relevant search terms or ISBNs to metadata services; cover downloads and GitHub update checks also use the network.
- Your catalogue, reading records and notes stay in app-private storage unless you explicitly share with the companion, export or configure backup destinations.
- Portable backups contain private reading information and are not encrypted. Store them securely outside the app. Uninstalling or clearing app data removes local snapshots too.

Optional backups and recovery are not the same as continuous multi-device synchronisation. Reader files and device-local links are recovered separately.

## Start here

1. Download the official APK above, not the source-code ZIP. Review Android's install prompt.
2. Open **Add** to scan an ISBN, search for a title or enter a book manually. Or open **Options → Import library** for your existing collection.
3. Open a book to log progress, update edition details, write in the Scriptorium or open the Living Codex.
4. Keep an independent backup via **Options → Backup & restore → Back up**.

Existing users: export a backup before updating, then install the signed APK over the existing installation. **Do not uninstall or clear data to update.** In-app updates are under **Options → App updates**, where you can select Stable or Beta. Switching channels does not downgrade an installed app.

## Documentation

- [Visual assets and screenshot notes](docs/images/README.md).

- [User guide](docs/USER_GUIDE.md): getting started, catalogue management, reading, backups and companion integration.
- [Privacy, data ownership and recovery](docs/DATA_OWNERSHIP.md): what stays local, what is shared and how to keep your data safe.
- [Changelog](CHANGELOG.md) and [all releases](https://github.com/RobinV87/BookGoblin/releases): changes and downloads.
- [Android release procedure](docs/ANDROID_RELEASE.md) and [update architecture](docs/ANDROID_UPDATES.md): developer and signing reference.
- [Beta acceptance](docs/BETA_ACCEPTANCE.md) and [ecosystem acceptance](docs/ECOSYSTEM_ACCEPTANCE.md): release gates and validation evidence. Some engineering notes describe earlier milestones; use the current user guide for installed beta behavior.

## Feedback and development

BookGoblin is publicly developed and currently in beta. Report reproducible bugs or suggestions in [GitHub Issues](https://github.com/RobinV87/BookGoblin/issues). Include Android version, app version, steps, and expected versus actual behavior. Never include private reading records, credentials, recovery keys or signing material.

Build from source with JDK 17 and Android SDK 37:

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Debug builds are for development. They may not have the same signing identity as official releases and must not be used to replace a production installation. See the release documentation for production configuration and signing requirements.

**Collect. Read. Remember. Protect the hoard.**
