# Living Codex integration (BG-LC1 / BG-LC2 navigation slice)

BookGoblin adopts published GoblinEngine 0.4.0-alpha.8. Standalone builds use identical fallback sources for JournalRules and JournalJsonCodec, like Reader. The manual Living Codex is available from book details, with overview, category browsing, search, permanent entities, descriptions, attributes, observations, theories, notes, directional relationships and edit/delete of individual records. Scriptorium is unchanged.

## Physical books
The catalog entry ID is the journal identity. Page (or audiobook minute) boundary includes a hash of the catalog entry, format, edition identifiers and total length. Editing at a later position advances scope; changing edition/length hides previous scoped entries until explicitly revealed. Both endpoints must be visible to show links. Whole-book reveal is explicit; records authored/edited there remain whole-book-only. The shield depends on the accuracy of the catalog's manually reported or estimated progress, not the contents of a physical book. No inferred facts or online searches.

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
