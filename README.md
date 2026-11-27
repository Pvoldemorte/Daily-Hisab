# Daily Hisab (Android)

A starter Android app for offline personal income and expense tracking.

## Features in this starter
- Cash and bank balances
- Income and expense entries
- Transaction history with delete and basic filters
- Local offline storage using Android SharedPreferences
- Four-digit PIN setup and PIN unlock
- Fingerprint/device credential unlock where supported
- GitHub Actions workflow to build a debug APK

## Build APK in GitHub
1. Upload the contents of this project folder to the root of your GitHub repository.
2. Open the repository's **Actions** tab.
3. Select **Build Daily Hisab APK** and press **Run workflow**, or push a commit.
4. When the workflow completes, open the run and download the `Daily-Hisab-debug-APK` artifact.

## Important
This is a starter version, not a fully audited finance application. It does not yet include edit/search, transfers, monthly reports, backup/restore, encrypted database storage, or production signing. The PIN is hashed but the local transaction data is not encrypted. Keep regular backups and do not use this starter as the only record of important finances.
