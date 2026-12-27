# Living Codex integration (BG-LC1 / BG-LC2 navigation slice)

BookGoblin adopts published GoblinEngine 0.4.0-alpha.8. Standalone builds use identical fallback sources for JournalRules and JournalJsonCodec, like Reader. The manual Living Codex is available from book details, with overview, category browsing, search, permanent entities, descriptions, attributes, observations, theories, notes, directional relationships and edit/delete of individual records. Scriptorium is unchanged.

## Physical books
The catalog entry ID is the journal identity. Page (or audiobook minute) boundary includes a hash of the catalog entry, format, edition identifiers and total length. Editing at a later position advances scope; changing edition/length hides previous scoped entries until explicitly revealed. Both endpoints must be visible to show links. Whole-book reveal is explicit; records authored/edited there remain whole-book-only. The shield depends on the accuracy of the catalog's explicitly logged page or minute, not the contents of a physical book. Reader progress remains visible as an estimate and never automatically advances that boundary. Existing saved progress is preserved; review it against your edition if earlier versions imported an estimate. No inferred facts or online searches.

The optional codex field is stored in the existing Book JSON payload. Existing books without it load unchanged; edits preserve it. BookCodec, repository, portable exports, automatic snapshots and existing BookSyncAdapter carry the same payload. Imported records are validated by the shared codec. Older BookGoblin builds may discard the new field; restore on a compatible build. Existing sync policy still rejects divergent book records rather than silently merging; no two-way journal reconciliation is added yet.

## Linked EPUBs
An existing exact EPUB link can open the actual GoblinReader Living Codex via the explicit OPEN_CODEX action. BookGoblin checks the Reader signing certificate; Reader asks the user to confirm navigation. Reader owns the journal, EPUB locators, spoiler shield and backups. No sensitive payload is returned to BookGoblin, no external cutoff can be supplied, and no new exported data provider or unrestricted write access is introduced. Requires the matching Reader feature branch to be reviewed and released separately. Beta.1 does not implement this action. Existing normal open-book behavior remains available.

Standalone manual journals and linked Reader journals are explicitly separate in this phase. No automatic merging of a print page and an EPUB locator, no shared cache or offline replica for linked books, no cross-device or cross-app data transfer. The bridge provides the same canonical wiki screen rather than two editable copies.

## Next phases
- Define a certificate-pinned, versioned and bounded journal exchange protocol with explicit per-book consent, reliable revision identifiers and conflict preflight.
- A native linked wiki view backed by the authoritative Reader journal, exposing only safe records under Reader-resolved scope.
- Explicit edition mapping/import for manual records, never percentage-based automatic scope conversion. Preserve original IDs, attachment provenance and independently recoverable snapshots.
- Verify linked identity persistence and restore across devices. Do not silently link on title or ISBN alone.

## Acceptance
Run standalone and Engine-enabled CI, then verify physical book creation, page backtracking, rename, relationships, whole-book reveal, Scriptorium retention, book metadata editing, local export and restore. Verify a linked EPUB opens the same Reader journal with its current spoiler shield, no link data returns to BookGoblin, missing/untrusted Reader fails safely, and normal Reader navigation is unaffected. No device acceptance claimed. Reader changes are a separate draft integration PR and are not part of the frozen Beta 1 release.


## LC2A — linked native preview
The new PREVIEW_CODEX v1 activity-result request uses the exact linked EPUB SHA-256, a per-request random nonce, reciprocal application signing-certificate checks, and explicit Reader confirmation. Reader builds the preview from the same spoiler-filtered personal wiki snapshot used by its UI, with whole-book reveal excluded. An unresolved reading position refuses export. The result is a bounded display projection (192 KiB UTF-8), not raw journal records: no source locators, boundary objects, excerpts, tombstones, hidden records, or background access. BookGoblin validates the Reader certificate, current linked ID, nonce, version and payload shape, then displays searchable Entries/Notes/Links without persisting the result. Closing or backgrounding the preview discards it. Editing opens Reader's canonical wiki.

Reader release CI derives the reciprocal certificate pin from BookGoblin build 19, using the existing immutable reference APK checksum and apksigner. Missing pin in a debug build disables preview requests; never accept an arbitrary caller or derive a pin from caller-provided data. The separate Reader integration PR #75 must be reviewed and released as a new version, not overwrite beta.1.

This slice does not merge manual print records or add write access, background synchronization, offline replicas, cross-device links or inferred EPUB-to-print mapping. Manual records and linked Reader data remain distinct. Next slice: explicitly mapped record transfer with destination boundary selection, identity/conflict preflight, attachment provenance and atomic import into existing journal storage. Never infer a cross-edition spoiler boundary from percentage alone.

Acceptance: test both signed apps, cancellation, wrong package/signer/nonce, missing exact EPUB, backtracking and whole-book-only notes, hidden relationship endpoints, empty and oversized previews, normal navigation, unchanged manual journal and backup restore. CI and signed-device verification required.
