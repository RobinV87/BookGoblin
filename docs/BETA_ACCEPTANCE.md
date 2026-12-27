# BookGoblin beta acceptance — Phase 1

Status: implementation in review. A green build is not device acceptance.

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
