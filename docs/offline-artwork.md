# Offline artwork pilot

Remote cover references resolve to persistent filesDir/covers on IO dispatcher. Existing files bypass repeated secondary vault copies. Backup embeds available persistent remote covers without network access; unavailable remote references remain URLs. Old Coil-only disk cache is not migrated. Visit covers online once to populate permanent storage. No claim of measured frame-time improvement. Existing size limits remain. Test offline restart and backup round trip on device.
