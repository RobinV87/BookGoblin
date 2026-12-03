# Artwork pilot

The engine build uses ArtworkCache in the existing filesDir/covers directory. Source URL hashing and filenames are unchanged. Cache hits avoid network calls; failed fetches have an in-process cooldown. The existing HTTPS host restriction, download bounds and JPEG resize remain in BookGoblin.

Valid-looking resolved JPEGs are also copied into a content-addressed AssetStore in filesDir/goblin-cover-assets. This is a transitional secondary store, not the authoritative cover location. Identical bytes deduplicate inside the vault only; existing cover files remain, so total storage can increase. Copy failures do not hide existing covers. No asset references, backup format, manual cover handling or deletion policies change. Bounds decoding is not full integrity validation; corrupt existing covers are not automatically replaced in this phase. The vault is not yet included in backups and can be rebuilt from resolved covers. No automatic cleanup.

Default builds retain the original downloader. The existing authenticated pilot compiles the engine adapter; Android runtime tests for offline hits, corrupt covers, concurrency and storage failures are still needed before production.
