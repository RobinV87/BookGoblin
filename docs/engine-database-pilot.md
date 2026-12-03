# Database pilot

The opt-in engine build uses GoblinDatabase for the existing bookgoblin.db version 1. The default build retains SQLiteOpenHelper. Both share identical schema, payload codec, import marker and repository operations. Import and save now share one transaction, so a failed save also rolls back a first import. WAL remains disabled for the pilot to minimize behavioral changes. No destructive migration or schema version change is introduced. Existing settings and assets are unchanged.

Run ordinary CI and the protected authenticated pilot after merge. These compile and test dependencies but do not establish on-device upgrade compatibility. Before enabling production, test an existing populated database, legacy import, failed writes, and rollback on Android. Do not install an unsigned or differently signed pilot over production.
