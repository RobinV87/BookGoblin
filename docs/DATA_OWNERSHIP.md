# Privacy, data ownership and recovery

Current user-facing reference for BookGoblin 0.3.0-beta.2. This describes the intended data boundaries of the published app, not an independent security audit or legal privacy policy.

## What lives where?

| Information | Authoritative location | Recovery |
| --- | --- | --- |
| Catalogue, wishlist, ratings, reading history, Scriptorium and manual Living Codex | BookGoblin app-private library | Portable backup, local snapshots or configured GoblinSync archives |
| Locally saved artwork | BookGoblin private cover storage | Included when available and within backup limits; missing artwork can be repaired separately |
| Reading goals and favourite authors | BookGoblin preferences | Included in current portable backups; older backups may lack them |
| Exact EPUB link and imported Reader session cache | Device-local BookGoblin preferences | Re-link the same EPUB after device loss; not part of portable library backups |
| EPUB and comic files, exact reading position and Reader's own notes/Codex | GoblinReader | Back up and restore separately in GoblinReader |
| Approved linked Codex preview | Temporary view in BookGoblin | Re-request in Reader; not persisted or exported by BookGoblin |
| Backup-provider credentials and recovery secrets | Separate provider/engine storage | Configure the destination again as needed; retain any required recovery secret independently |

## When does BookGoblin use the network?

Core catalogue management and manual journals work offline. No online account is required for those functions.

Optional book lookup sends relevant title, author or ISBN queries to metadata providers such as Open Library. Cover downloads retrieve remote artwork. GitHub update checks and APK downloads contact GitHub. Optional backup destinations contact the configured provider, such as a NAS, Google Drive or self-hosted vault. These services have their own terms and privacy practices.

CSV imports are processed locally. The on-device catalogue bridge does not upload the collection to a server. It is disabled by default and checks the calling companion's package and signing certificate. When enabled, it exposes bounded read-only catalogue fields (including status, ownership format, wishlist/favourite flags and linked file identity) and available saved cover files. It does not expose book contents, raw journals, detailed reading history or credentials. A separate, explicitly approved Codex preview has its own reading-scope checks and is temporary.

## Backup is not live sync

### Portable export

In Options → Backup & restore, use Back up to create an independent file. The export can contain private notes, journals and covers. It is **not encrypted**; store it somewhere private. The logical backup size limit is 50 MiB, with up to 5 MiB per embedded cover. Missing artwork is not guaranteed to be recoverable offline.

Restore previews and validates the archive, then replaces this device's library if confirmed. A safety snapshot is created before replacement. Keep backups from a compatible app version, and never rely on a backup without testing recovery on disposable data.

### Local snapshots

BookGoblin retains seven daily snapshots and seven safety/manual snapshots. Daily snapshots are created while the app runs; they are not a guarantee of background backups while the app is closed. Snapshots reside in private device storage and are lost if app data is cleared or the app is uninstalled.

### GoblinSync

Compatible Engine-enabled releases provide optional backup/recovery destinations: local folder, NAS, Google Drive and self-hosted vault. Provider requirements, archive limits, authorization and any legacy encrypted recovery modes differ. The app's portable export remains available independently.

Recovery is explicitly requested, not automatically applied in the background. BookGoblin's non-conflicting merge policy uses stable book IDs and rejects divergent same-ID records rather than silently selecting a winner. It does not propagate deletions or implement automatic bidirectional journal reconciliation. Treat this as backup/recovery, not live sync.

## Safe recovery checklist

1. Export a portable BookGoblin backup and keep a separate copy outside app-private storage.
2. Back up GoblinReader independently if you use it; retain original publication files as well.
3. Preserve any provider authorization or recovery information securely, separately from your exported library.
4. Test recovery on disposable data using a compatible version. Check counts, IDs, notes, covers, history, goals and journal entries.
5. On a replacement device, recover BookGoblin and GoblinReader separately. Re-link the identical EPUB where needed.
6. If a provider rejects a conflict or a file is malformed, stop and retain all copies. Do not delete the original library to force recovery.

## Limits and ongoing validation

The beta release uses signed update checks and automated acceptance gates, but not every physical-device workflow or provider failure mode has been independently tested. Do not infer cloud backup success or complete recovery from a green CI run.

Engineering references: [beta acceptance](BETA_ACCEPTANCE.md), [ecosystem acceptance](ECOSYSTEM_ACCEPTANCE.md), [GoblinSync pilot history](goblinsync.md), [shared Codex protocol](shared-codex.md), and [Android release](ANDROID_RELEASE.md). Historical pilot notes may describe earlier provider behavior; the installed version and provider UI determine the supported configuration.
