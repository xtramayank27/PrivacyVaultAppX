# Changes in 1.5 (UNTESTED: compile on GitHub Actions and test on a phone before publishing)

1. build.gradle.kts: version 1.5 (versionCode 5). On CI a missing keystore now FAILS the build instead of silently signing with the debug key.
2. In-app updater: Settings -> App updates downloads the APK inside the app, verifies package + newer version + same signing key, then opens Android's installer. New file: data/update/UpdateInstaller.kt. Needs REQUEST_INSTALL_PACKAGES and the `updates` path in file_paths.xml.
3. CALL_PHONE permission removed: Contacts -> call now opens the dialer.
4. App renamed from "Privacy Vault" to "Lockr": launcher name, lock screen, dashboard, settings, biometric prompt, backup messages/file name (Lockr_*.pvbackup), export folder (Downloads/Lockr), README. Internal names are unchanged on purpose (package com.privacyvault.app, database, Keystore alias, backup format), so updates and old backups keep working.
5. About -> Support: PayPal row added (paypal.me/mayanksoni127).
6. App icons redrawn (gradient backgrounds, detailed artwork): Lockr, Calculator, Notes, Clock, Weather, Compass, Files. The picker preview now matches the real launcher crop. The duplicate "Calculator instead of PIN pad" switch was removed from the App icon screen (it stays in Settings).
7. Secure Notes improved: auto-save (also when the vault locks), labels with filter chips and quick picks, Pinned/Others sections, checklist progress on cards, Enter continues a checklist, Share as text, Make a copy, search also matches labels. Database version 4 (adds an encrypted label column; MIGRATION_3_4 keeps all existing notes). Backups now include labels; old backups still restore.
8. Nothing else changed: package name, database (version 3 + migrations) and encryption are untouched, so existing users keep their data.

Release steps: set the 4 GitHub secrets, push, check the Actions run is green and "Show signing certificate" matches the old release, create a GitHub Release tagged v1.5 (the APK is attached automatically).
