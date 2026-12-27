# The Library Reimagined — Phase 2

BookGoblin is the library and librarian; GoblinReader is the reading room. The two share a calm editorial hierarchy without becoming identical.

## Design system

- Warm charcoal and walnut surfaces; brass accents; parchment text; muted sage for finished books and listening goals.
- Serif editorial headings, Material typography for controls and metadata, cover-first hierarchy.
- Consistent rounded surfaces and quieter borders. Existing dark-only appearance is retained in this phase.
- User-supplied cover art stays authoritative. No new network requests, analytics, generated cover substitutions or data migrations.

## Screen changes

- Home: current reading first, most recently recorded reading activity prioritized, secondary books, actual daily page/minute goals, recent additions and collection utilities. All previous Home destinations remain accessible.
- Library: status chips, search clear action, existing advanced filters and sorting, persistent cover grid / list preference, responsive adaptive grid, retained list/grid position during detail visits, explicit empty states.
- Details: improved cover/title hierarchy, explicit progress logging, Scriptorium and Living Codex shortcuts, additional saved edition facts.
- Journal: clearer notebook identity, note creation and search, empty state. Existing spoiler hiding and editing logic retained.
- Insights: same recorded activity and drill-downs, lower priority for optional valuation and wishlist cost. Settings uses the shared heading and colors.
- Existing storage, progress history, library import/export, Reader links, update channels and CI architecture are not replaced.

## Physical review gate

After publishing the stable Phase 1 bridge from its own successful main commit, merge this branch only after its PR checks pass.

Test on a phone and tablet, portrait and landscape, plus larger Android font sizes. Verify:
- [ ] Home shows empty, one-book and multiple-current-book states correctly. Check page and audio goals against recorded history, not saved total progress.
- [ ] All prior Home actions are reachable. Scan, add, wishlist, authors, collection, journal and insights still open their intended destinations.
- [ ] Grid/list switching persists on restart; quick status filters combine with advanced filters and sorting; clear search and filters recover empty results.
- [ ] Large collections scroll smoothly; covers remain cached offline; missing artwork recovery remains accessible.
- [ ] Open a book from Home and Library, then return to the correct screen. Check long titles and unknown book lengths.
- [ ] Progress updates, journal edits, spoiler-hidden note previews, Reader links and Living Codex work as before.
- [ ] Notes and progress persist after restart and signed upgrade. Backup/export and Stable/Beta preferences are unchanged.
- [ ] TalkBack announces controls, color is not the sole status indicator, large text does not hide essential actions.
- [ ] Review remaining editor, wishlist and specialized management screen details for visual consistency. No claim of device-level validation until completed.

Implementation is a redesign of the core browsing/reading-tracking experience, not a fully validated visual polish of every nested screen. Tablet layout uses the adaptive shelves and scrollable content; a dedicated navigation rail and appearance modes remain possible later improvements.
