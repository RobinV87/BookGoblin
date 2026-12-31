# BookGoblin changelog

## Unreleased

- Updated public documentation: current download links, clearer product overview, user guide and privacy/data-recovery reference.

## 0.3.0-beta.2 — build 65

Released as [android-build-65](https://github.com/RobinV87/BookGoblin/releases/tag/android-build-65).

- Added read-only sharing of locally stored book covers with the officially signed GoblinReader companion, when catalogue sharing is enabled.
- GoblinReader beta.12 or newer can display available shared artwork in Mood Reader without downloading it again. Missing covers retain the fallback.
- Catalogue sharing remains opt-in and device-local. No book contents, private notes or credentials are exposed by the cover endpoint.

The published GitHub release notes reused the beta.1 description. This changelog records the additional functionality in build 65 without changing the published APK or tag.

## 0.3.0-beta.1 — build 64

### BookGoblin enters beta

BookGoblin 0.3.0-beta.1 is the first opt-in beta of the reading-first library experience. The stable bridge (0.2.63) remains available for readers who prefer stable releases.

- Reading-first dashboard, adaptive cover shelves and list view, quick filters, edition details, Scriptorium and reading insights.
- Optional GoblinReader integration: view approved, spoiler-scoped Codex content with GoblinReader 0.1.0-beta.3 or later. Manual print journals remain independent.
- GoblinReader percentage and estimated page are informational; explicitly log the actual page to advance your print Codex boundary.
- Local-first library with portable export, local snapshots and optional GoblinSync destinations (local, NAS, Google Drive and self-hosted vault).
- Beta update channel and unchanged Android package/signing identity. Install over 0.2.63 without uninstalling.

### Installing the beta

1. Export a portable backup from BookGoblin 0.2.63 and retain it outside the app.
2. Open Settings → App updates, select Beta (early access), and check for updates. Alternatively download the official signed APK from this release.
3. Install normally over your existing app. Verify your library, reading history, journals and covers before continuing.

### Known limitations

- Beta software may contain bugs. Keep independent backups. Restore only on a compatible version; switching back to Stable does not downgrade an installed beta.
- The Reader preview is read-only, scoped, consented and requires a compatible officially signed Reader installation. It is not a shared editable database.
- Cross-edition journal exchange, automatic bidirectional merging and cross-device Reader link/session recovery are not implemented. Re-link the identical EPUB after device recovery.
- Google Drive and network-provider recovery require configuration and remain subject to device/provider limitations. Do not rely on a single backup destination.
- Specialized editors, large-font and tablet layouts require further user feedback; not every physical-device workflow has been independently verified.

Report reproducible issues at https://github.com/RobinV87/BookGoblin/issues with the app version, Android version, steps, and expected/actual behavior. Do not attach private library data, credentials or recovery keys.

## 0.2.63 — stable bridge

### Ecosystem readiness
- Show companion installation, trust and compatibility status before opening a linked Reader book or Codex; preserve independent offline library and journals.
- Reader reading percentage is now informational, not an automatic change to the manually logged page or spoiler boundary. Log the actual page for the edition you own.
- Clarify local, NAS, Drive and self-hosted GoblinSync choices and which data must be recovered separately.

### The Library Reimagined
- Reading-first dashboard with the current book, daily reading/listening goals and recently added covers.
- Persistent grid/list browsing, quick reading-status filters, clearer search and empty states.
- Refined book details, Scriptorium, reading insights and warm library-wide visual identity. Existing library and update data are preserved.

### Beta foundation
- Added a persistent Stable / Beta update channel. Stable remains the default for existing installations; Beta is opt-in and includes newer stable releases. Channel changes never downgrade or erase library data.
- Release candidates now bind the Android versionCode and release name to the same tested commit. This is a stable bridge update, not the first beta.
- Clear stale update results after a failed check or channel change, and reject oversized or malformed release listings.

- Shared Codex: open GoblinReader's approved cached knowledge without importing the EPUB into BookGoblin. Discover suggested entities separately from saved entries; reading scope and preview limits are visible. Requires GoblinReader beta.3 or later and official signed builds.

- Living Codex: preview the spoiler-safe linked GoblinReader wiki inside BookGoblin, with searchable entries, notes and relationships. Requires the matching signed GoblinReader update; your manual journal stays independent.

- Optional Google Drive vault: manually upload encrypted snapshots and recover a selected archive using your offline recovery key. Requires Google authorization; existing self-hosted vault remains independent.

- Experimental GoblinSync: opt-in encrypted vault backup and explicit non-conflicting recovery, without switching the production database backend.

### Improvements
- The update screen now displays formatted Markdown release notes in a dedicated What's new section.
- Release notes are maintained in the repository and included automatically when publishing an update.

### Fixes
- Publishing no longer requires manually entering a changelog on your phone.
