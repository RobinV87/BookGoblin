# Advanced backup pilot

Portable ZIP logical schema 2 separates embedded covers into SHA-256 named assets and deduplicates identical bytes. Schema 1 ZIP and legacy JSON remain readable. Import validates archive, extracts through engine journaled restore into a disposable private staging directory only, checks asset references and hashes, reconstructs bounded legacy payload and invokes existing preview/confirmation flow. The live database is never swapped by this path.

Repository exportDatabaseSnapshot exposes a database-only engine snapshot to an unused private destination, using the existing database owner. It is not yet wired to UI or automatic safety backups and excludes settings and covers. Database-only archives use a distinct app ID and are not accepted by normal restore.

The journal protects staging activation only, not the live library/settings restore. Full live recovery coordination remains outstanding. The existing 50 MiB logical cap and 64 MiB archive cap remain; import reconstructs base64 in memory. Device and compatibility tests are required. Default builds remain unchanged except for the unused snapshot API which rejects calls.
