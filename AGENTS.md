# BookGoblin release rules

- Preserve application ID `com.bookgoblin`, saved data, and existing release certificate. Never create or rotate a signing key without the owner's explicit migration decision and a tested data recovery plan.
- Release APKs must be non-debuggable, signed using protected GitHub secrets, verified by Android build tools against the pinned previously distributed APK, and have a strictly increasing versionCode. Never put signing keys or passwords in source control or logs.
- Pull request jobs must never receive signing credentials, and release publication must use the tag workflow after validation. Do not silently downgrade, silently install, delete app data, or bypass Android security and consent.
- Run build, lint and relevant tests; report what actually ran and any unavailable device-level verification.
