# BookGoblin changelog

## Unreleased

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

