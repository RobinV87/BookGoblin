# GoblinSync S3 — BookGoblin pilot

Engine 0.4.0-alpha.2 provides the encrypted snapshot client, settings UI, credential store and WorkManager scheduler. BookGoblin uses its existing production database backend. Sync is independently enabled by goblinSyncEnabled=true; engineDatabase remains an independent pilot. Signed release workflow enables sync and runs sync-specific tests/lint before signing. Public standalone builds without the flag still work.

Open Options → GoblinSync. Enter the HTTPS endpoint, vault access token and recovery key for your S2 server. Check connection, back up manually, then opt into scheduled backups. The current library screen closes on entry; reopen BookGoblin after leaving sync settings to reload the library.

Snapshots use the validated BookGoblin portable JSON format with books, wishlist, notes, journal, reading history, covers, favourite authors and reading goals. Server credentials are not part of this format. The 32 MiB engine snapshot cap includes cover bytes. Separate portable backups remain supported.

Recovery uses stable book IDs and compares portable records and cover bytes. Clean recovery adds all records; existing records must agree exactly; differing same-ID records reject recovery before changing the library. Local-only records are retained; deletions do not propagate. Favourite authors are unioned and existing local goals take precedence. No fuzzy matching or automatic conflict winner. Before applying a merge, create a local safety snapshot and use the existing restore journal; cover files are staged under unique names. Recovery is refused while a live library activity can write. Background jobs only export snapshots and never restore.

This is an experimental recovery and non-conflicting merge pilot, not transparent simultaneous multi-device editing. Snapshot size, unavailable local covers, divergent cached artwork and conflicting edits can stop sync. Keep independent verified backups. Device-loss drill, upgrade validation, actual WorkManager execution and physical recovery testing are required.

## Verification

Run the existing authenticated engine pilot or Publish BookGoblin Update in verification-only mode on main after the engine package is published. Verify the signed candidate preserves existing app data; back up a small library, restore to a fresh installation with the same vault credentials, compare IDs, wishlist, notes/history and covers. Test a conflict, offline retry and process restart. Do not clear the only copy of a real library to test recovery.

## S4 — Optional Google Drive vault

The engine alpha.3 adds a separate Google Drive vault entry in the same GoblinSync settings screen. It is optional and does not change server credentials, checkpoints or automatic server schedules. Authorize the registered Android app with your Google test account and limited drive.file scope, confirm the displayed account, and use Back up or select an exact archive to Recover. Keep the 43-character recovery key offline; it is not saved in Drive. Manual immutable-by-engine encrypted archives only, not automatic Drive sync. The same snapshot content, 32 MiB cap, merge restrictions and exclusions above apply. Keep independent backups. Test signed in-place upgrade, account authorization, wrong-key rejection, and a disposable reinstall/recovery before relying on this provider. See https://github.com/RobinV87/GoblinEngine/blob/main/docs/goblinsync-drive.md for OAuth and known limitations.
