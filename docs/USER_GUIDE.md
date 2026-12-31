# BookGoblin user guide

Applies to BookGoblin 0.3.0-beta.2 (build 65). BookGoblin is a personal library catalogue and reading tracker. It works independently of GoblinReader, without a required account. Some features use optional network services.

[Download BookGoblin](../README.md#get-bookgoblin-for-android) · [Data ownership and recovery](DATA_OWNERSHIP.md)

## 1. Set up your library

Install the official signed APK on Android 8 or later. If upgrading, export a backup before installing over the existing app. Do not uninstall or clear app data.

Use **Add** to create a book record. Search by title, scan an ISBN barcode or enter the details yourself. Check the edition, author, ISBN, total pages and cover before saving. Online metadata may describe a different edition; you can correct it manually.

BookGoblin supports cataloguing physical books, ebooks, comics, manga and audiobooks. It records ownership and reading progress, not the contents of the publications. For audiobooks, use listening minutes instead of pages; playback happens in a separate app.

### Import a collection

1. Export a CSV from Goodreads or StoryGraph.
2. Open **Options → Import library → Choose CSV file**.
3. Review the preview of new, duplicate and invalid entries.
4. Confirm the import. Existing books are preserved.

Imports are processed locally. Not every field from another service maps to BookGoblin. Check dates, ratings, edition details and unknown page counts after importing; covers and platform-specific reading activity may need manual work. Keep the original CSV and export a BookGoblin backup.

## 2. Explore and organise

- **Home:** current books, reading goals, recent additions and shortcuts into your collection.
- **Library:** cover grid or list, search, sorting and filters. Organise records by status, author, series, genre, custom lists, ratings and ownership.
- **Wishlist:** keep books you want separately from books you own.
- **Authors and series:** explore saved authors and related titles.
- **Stats:** recorded reading activity and insights; historical activity reflects logged progress, not an estimate of every past session.

From **Options**, use **Artwork manager** to inspect and repair missing covers, and **Library maintenance** to look for missing ISBNs and authors. Manual corrections remain useful when online metadata is incomplete.

## 3. Track reading and remember stories

Open a book's details and update its reading progress with the actual total page or listening minute completed. BookGoblin records increases in reading history; reducing progress does not erase previously recorded activity. Unknown book lengths can be left unknown.

**Scriptorium** is your per-book notebook. Use it for thoughts, observations and reading notes.

**Living Codex** is a manual reference for the story: characters, locations, concepts, attributes, theories and relationships. Its scope depends on the reading position you explicitly log for that edition. Review your page before adding scoped information. Whole-book reveal is explicit; it can expose spoilers. Changing the edition or length can change which entries are visible.

BookGoblin does not infer a physical book's content or guarantee spoiler safety when you log the wrong position.

## 4. Connect GoblinReader (optional)

Install compatible official releases of [GoblinReader](https://github.com/RobinV87/GoblinReader). Use beta.12 or newer for catalogue artwork; older versions may offer fewer bridge features.

### Share your collection for Mood Reader

1. In BookGoblin, open **Options** and enable **Share catalogue with GoblinReader**.
2. In GoblinReader, enable Mood discovery under **Settings → Reading & discovery** (the exact category name can vary by version).
3. Open the Reading Den and choose Mood discovery. If using Sanctuary, return to the Den first.
4. Choose a mood or browse the available discovery options. You can include wishlist books when desired.

Only the compatible signed companion can access the opt-in catalogue projection. Available locally stored covers are shared read-only; missing artwork retains a fallback. No ebook files, personal notes or detailed reading history are transferred by this catalogue feature. Disable sharing in BookGoblin whenever you no longer want the companion to query it.

### Link and read an exact EPUB

From the BookGoblin book details, use **Find in GoblinReader** or **Link EPUB** to establish an exact file identity. The same EPUB must be imported into GoblinReader to open it. Title or ISBN alone is not sufficient for an exact reading-position link.

The linked Reader percentage and estimated page are informational. Log the actual page in BookGoblin if you want to advance its manual journal scope.

### Preview the linked Living Codex

Open the linked Living Codex in GoblinReader at your current reading location, then use **Open shared Codex preview** in BookGoblin. Review the consent and scope in Reader. The preview is read-only and temporary; BookGoblin does not acquire an editable copy of the Reader journal. Editing takes place in the authoritative app.

If the companion is missing, untrusted or incompatible, normal BookGoblin library and manual journal features still work. Re-link the identical EPUB after device recovery.

## 5. Back up before you need it

Open **Options → Backup & restore → Back up** and save a portable file outside BookGoblin. Keep a second copy somewhere you control. The portable export includes catalogue records, wishlist, saved covers where available, reading history, journals, Living Codex, favourite authors and reading goals. It does not include EPUB files or Reader links.

The app also retains automatic local snapshots. These are useful for recovery on the same device, but clearing app data or uninstalling removes them.

To restore, select a backup, inspect the preview and confirm replacement of the local library. A safety snapshot is required before replacement. Use a disposable library for testing restores; never experiment with your only copy.

In compatible builds, **Options → GoblinSync** offers optional local folder, NAS, Google Drive and self-hosted backup destinations. Configuration and recovery requirements depend on the chosen provider. GoblinSync is not transparent simultaneous multi-device editing. See [data ownership and recovery](DATA_OWNERSHIP.md) for what is included and excluded.

## 6. Updates and help

Go to **Options → App updates**, choose your release channel and check for updates. The app verifies the update before Android requests installation consent. The settings icon highlights an available update.

Stable excludes beta offers. Beta provides opt-in early access. Changing to Stable does not downgrade an installed beta; wait for a compatible newer stable release. Do not uninstall to switch channels.

For bugs, include the app version, Android version, reproducible steps and expected/actual result in [GitHub Issues](https://github.com/RobinV87/BookGoblin/issues). Do not include private library exports, credentials or recovery keys. Beta features, provider compatibility and tablet/accessibility behavior still require physical-device validation.
