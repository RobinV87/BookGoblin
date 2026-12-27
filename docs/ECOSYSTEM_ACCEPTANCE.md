# Phase 3 — ecosystem readiness

BookGoblin and GoblinReader use GoblinEngine Android 0.4.0-alpha.9 in their production configurations. Standalone builds use compatible local sources for the journal and Codex contract. Engine is a library, not a separately installed application. No database backend switch or new mandatory service is introduced.

## Release dependency

Reader main declares 0.1.0-beta.3 (versionCode 68), but its most recent release attempt failed while extracting BookGoblin's certificate. Reader PR #78 fixes that parser and verifies the immutable reference APK and expected certificate fingerprint. Publish Reader beta.3 from a successful main workflow before testing shared suggestions. Do not overwrite beta.2.

BookGoblin's companion UI checks installation, signature and supported actions; action presence does not prove that the Reader-side reciprocal pin or reading scope is valid. Reader still authenticates requests and asks for consent. Older v1 preview responses are supported without the optional suggestions.

## Ownership and recovery

| Data | Authority | Recovery |
| --- | --- | --- |
| Book records, saved covers, wishlist, manual progress, Scriptorium, print Codex | BookGoblin | Portable JSON, local snapshots, or GoblinSync BookGoblin archive |
| EPUB, exact locator, Reader wiki and Reader journal | GoblinReader | Reader's own library and backup mechanisms; test EPUB availability separately |
| Derived analysis/prefix cache | GoblinReader | Rebuild/refresh within Reader, never import raw graph in BookGoblin |
| Exact EPUB link and imported Reader session cache | Device-local BookGoblin preferences | Re-link identical EPUB after device loss; not in portable archive |
| Reader Codex preview | Ephemeral authorized projection | Re-request with fresh scope; never backed up or persisted |

GoblinSync is optional. Engine exposes local folder, NAS, Drive and self-hosted vault workflows; BookGoblin's adapter uses its existing validated portable snapshot and rejects divergent same-ID records. No background restore or cross-app archive substitution. Provider-specific policies and limits remain Engine-owned. Keep a separate verified JSON export; do not assume cached covers, external EPUBs or device-local link/session preferences are included.

## Progress and spoiler safety

Reader percentage and estimated page are informational only. Earlier BookGoblin releases automatically advanced manual progress; Phase 3 stops that behavior. Existing progress stays unchanged. Review it against the actual edition and explicitly log the correct page. Never convert percentage into a verified EPUB locator or reveal whole-book-only notes automatically.

## Device acceptance checklist (not yet executed)

- [ ] Publish and install the Phase 1/2 stable bridge over the existing signed BookGoblin installation.
- [ ] Merge Reader PR #78 after CI, publish signed beta.3 and update Reader in place.
- [ ] Test standalone BookGoblin with Reader absent and network disabled; library, manual progress, Scriptorium, manual Codex and local backup continue to work.
- [ ] Test missing or untrusted companion, older compatible preview, unsupported actions, exact EPUB match, cancellation, relinking and return navigation.
- [ ] Open the current Reader Codex, request the preview, decline once, then approve. Verify entries, notes, links and suggestions match only the approved scope.
- [ ] Backtrack in Reader and re-request; hidden entries/relationships and whole-book-only notes stay hidden. Backgrounding discards the preview.
- [ ] Confirm Reader percentage does not automatically change the local page or print Codex boundary. Explicitly log the verified page and check the manual journal.
- [ ] Verify ordinary signed updates preserve both journals and library IDs. Test portable export/restore on disposable data and relink the exact edition.
- [ ] Test local folder and NAS backups without Google; separately test Drive authorization and configured self-hosted vault with disposable archives. Recovery must preserve existing records or reject conflicts.
- [ ] Test incorrect archive, interrupted recovery and divergent journal/cover/progress records. Do not clear the sole copy of a real library.
- [ ] Record signed versions, CI links, device results and any blockers before declaring beta.

Cross-edition mapping and bidirectional record exchange remain follow-up issue #89. No automatic cross-app journal merge, cross-device link/session backup, or cache export is added by this phase. No actual provider or signed device tests are claimed by implementation alone.
