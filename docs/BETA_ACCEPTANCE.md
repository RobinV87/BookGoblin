# BookGoblin beta acceptance

Status: stable bridge and Reader beta.3 published; beta.1 candidate preparation. A green build is not device acceptance.

## A. Stable bridge (required before any beta)

- [ ] PR Android compilation, unit tests (including ReleaseSelectionTest), lint, workflow syntax and Python release-version/signature-parser tests pass.
- [ ] Main production configuration unit tests, lint, unsigned release build and aggregate gate pass.
- [ ] Publish BookGoblin Update from the exact successful main commit with Verify only unchecked and tester/engine verification unchecked. Keep release-version.txt set to stable.
- [ ] Confirm the release is not a GitHub prerelease and the numeric android-build-N tag/versionCode strictly increases.
- [ ] Install the bridge over official 0.2.62 or another supported signed installed build, without clearing data. Confirm package name, version and signing continuity.
- [ ] Open Options → Updates. Confirm Stable is default, Beta is explicitly selectable, channel is retained after process restart, and changing channels clears any previous offer. The selected channel does not trigger a downgrade.
- [ ] Test network failure and a subsequent successful check; stale offers should not remain after failure. Confirm Android's install consent still applies.

## B. Data and offline smoke tests (disposable library or verified duplicate)

- [ ] Before upgrade, export a portable JSON backup outside the app and confirm it is readable. Keep the original installed library.
- [ ] Compare books, wishlist, custom lists, covers, notes, journal, reading history, favorite authors, goals and IDs before/after upgrade.
- [ ] Add/edit a book, update progress, add notes, search/filter, restart and verify persistence in airplane mode. No account or Reader dependency for the core library.
- [ ] Confirm automatic local snapshot and manual export work. Restore a known backup on a disposable device or emulator and compare records and cover bytes.
- [ ] Verify malformed or interrupted restore leaves existing data intact; test recovery journal on disposable data only.
- [ ] Check a representative large library for responsiveness. Record device, dataset size, operation and elapsed time rather than claim a universal threshold.
- [ ] Test startup, background/foreground, rotation and offline lookup; record actual crashes or blockers.

## C. Ecosystem and security

- [ ] Confirm exact compatible signed GoblinReader version is published; shared Codex preview remains optional and does not expose out-of-scope entries. Do not mark this integration verified until both signed apps are tested.
- [ ] Confirm GoblinSync stays opt-in; local backup and restore do not require Google Drive or a server.
- [ ] On a disposable environment, exercise Google Drive authorization, wrong recovery key, conflict rejection and independent local recovery. Keep experimental sync clearly labeled.
- [ ] Ensure updater rejects invalid/mismatched version, digest, signing certificate and package. Existing signing checks must remain enforced, including the build-19 pinned reference APK.
- [ ] Record release/CI links and physical device outcomes. Any data loss, crash in core flows or incompatible update blocks beta publication.

## D. First beta publication (after remaining roadmap gates)

- [ ] Stable bridge has been published and installed by testers.
- [ ] Complete UI/UX and ecosystem integration review and beta acceptance from the remaining roadmap.
- [ ] Set release-version.txt to 0.3.0-beta.1 in a reviewed commit; build fresh on main. Do not retag or relabel an older APK.
- [ ] Verify the signed candidate and publish with the existing release workflow; it marks the release as a GitHub prerelease while retaining numeric tag/versionCode.
- [ ] A Stable user sees no beta offer. A Beta user sees the newer verified release and can install over the bridge. A manually installed beta defaults to Beta unless an explicit preference exists.
- [ ] Switching a beta installation to Stable waits for a newer stable build; never uninstall or downgrade to test the channel. A subsequent compatible higher-version stable release may be installed normally.
- [ ] Publish known limitations and issue-reporting guidance.

Keep signed releases immutable and existing signing identity intact. No destructive tests against the only copy of a real library. Phase 1 does not itself publish beta. Timing and Android device behavior remain unverified until real runs and device checks are recorded.


## Phase 4 — production signed-APK acceptance gate

The manual **Beta acceptance (signed upgrade)** workflow is independent of normal PR/main CI. It uses no signing secrets, no Engine package credentials, and no Gradle compilation. It tests the exact verified, non-debuggable production APK, not the experimental Engine database pilot.

1. Publish the stable bridge containing phases 1–3 from its successful main candidate before merging Phase 4 if possible. Install it over the existing official build.
2. Merge Phase 4 after its PR tests pass. Confirm the new exact main commit's production CI succeeds.
3. Run **Publish BookGoblin Update** on main with Verify only checked, engine verification and tester ZIP unchecked. Do not publish yet.
4. Copy the numeric run ID from the successful verification run URL. Open **Beta acceptance (signed upgrade)** on main, enter that ID and a published stable baseline build (62 or later; normally the installed stable bridge).
5. Both API 26 and 35 jobs must pass. They authenticate the verification artifact's successful main run/commit, validate both APKs against the existing signing fingerprint, check SHA-256, package, increasing build number, and non-debuggable candidate, then exercise installation and relaunch on disposable rootable emulators. Fixtures cover library/wishlist IDs, progress, history, a Scriptorium note, a whole-book-only Codex record, a cover and reading goals. Candidate launches with Wi-Fi and cellular data disabled. The script refuses physical devices and an emulator with BookGoblin already installed.
6. Keep the run links and results. Complete real-device UI/backup/companion checks separately. A green emulator gate is not proof of Google Drive/NAS recovery, spoiler scope rendering or tablet accessibility.
7. For the actual beta commit, repeat production CI, verify-only signing and this acceptance gate on that exact commit before publishing. The workflow never publishes a release or changes the signing key.

Additional JVM regressions cover 1,000-record portable archive roundtrip, preservation of a whole-book-only Codex across export/import, and rejection of an unrelated journal identity. The JVM timing is diagnostic, not an Android performance claim.

### Evidence at Phase 4 preparation (2026-12-27)

- Phase 3 production CI: https://github.com/RobinV87/BookGoblin/actions/runs/52122434051 — success, commit 039b647e17ad32911848faea6afa9b799a86acc8.
- Reader certificate-fix main CI: https://github.com/RobinV87/GoblinReader/actions/runs/52122405542 — success.
- At preparation, published BookGoblin was still 0.2.62 and Reader beta.2. Publication, new Phase 4 automated tests, physical acceptance and signed beta upgrade remain pending.

Record actual outcomes instead of checking off planned tests. Never use a personal library for the rooted emulator fixture.


## Phase 5 — first beta publication

Confirmed on 2026-12-27:
- [x] BookGoblin 0.2.63 stable bridge published: https://github.com/RobinV87/BookGoblin/releases/tag/android-build-63
- [x] Stable bridge main CI: https://github.com/RobinV87/BookGoblin/actions/runs/52143980149
- [x] GoblinReader beta.3 published: https://github.com/RobinV87/GoblinReader/releases/tag/v0.1.0-beta.3
- [x] Phase 4 test implementation merged and main CI successful.
- [ ] Beta candidate main CI, signed verification and both emulator tests.
- [ ] Physical-device acceptance (user must record actual results).

After merging the beta version commit, follow this sequence:
1. Confirm Automatic Code Testing succeeds on that exact main commit.
2. Run Publish BookGoblin Update on main with Verify only checked; engine verification and tester ZIP unchecked. Do not enter an acceptance run ID yet.
3. Run Beta acceptance (signed upgrade) on main with the successful verification run ID and baseline_build 63. Both API jobs must pass. Each now saves the tested APK SHA-256, verification run ID, baseline and exact commit.
4. Complete and record real-device smoke checks on the signed verification APK, including backup, update channel, Reader preview and spoiler boundary. Keep the stable bridge available; do not uninstall to downgrade.
5. Run Publish BookGoblin Update on main with Verify only unchecked, engine verification and tester ZIP unchecked, and acceptance_run set to the successful Beta acceptance workflow run ID (not the verification run ID).
6. The release workflow checks both acceptance manifests, the successful same-commit verification run, APK digest, alignment, package/version and signing continuity. It publishes the exact tested signed APK as a GitHub prerelease. It never signs another copy for this beta publication. Beta tag pushes without a manual acceptance run are rejected.

If main changes, a candidate is rebuilt, the artifact expires, or the version allocation becomes stale, repeat verification and acceptance. No bypass or relabeling. Device/provider checks are still manual and are not represented by the emulator pass.
