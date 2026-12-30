# Bitewise
Offline Android 8+ meal journal. Log one entry per occasion, even when over the limit. The default is two per calendar month. Change the selected year's limit in Settings. Preview and share a 1080×1350 PNG with monthly counts, level and XP. Each daily check-in earns 10 XP. Five check-ins advance a level. Each phone keeps its own journal, with no server or account. Clearing storage or uninstalling removes it.

## First release
With GitHub CLI authenticated as the owner, JDK 17 and OpenSSL installed, run `bash setup.sh` from this checkout once. Keep ~/.bitewise-signing private and backed up. The script creates a unique PKCS12 key and sets BITEWISE_KEYSTORE (base64) and BITEWISE_PASSWORD as Actions secrets. If interrupted, reuse those files to finish setting the secrets manually and run Android release from Actions. Never commit signing material.

Pushes affecting the app on main or manual workflow dispatch build and sign Bitewise.apk. Install from [Releases](https://github.com/albynbabu97/bitewise/releases/latest). Settings → Check for updates queries public GitHub releases, using v1.0.RUN_NUMBER. Tap Download and install. Bitewise uses private cache, verifies size, SHA-256, package, version and signer, then hands off to Android for confirmation. Android may prompt for permission to install from Bitewise. Older releases through 1.0.13 still use Files for this upgrade. Keep protection on and never override a block.

## Development
Use Gradle 8.9, JDK 17 and Android SDK 35. Run `gradle assembleDebug` on a test device profile. Run `gradle testDebugUnitTest` for native UI, data migration and card tests. All screens are Jetpack Compose. DataStore holds the journal. On upgrade only, a temporary offline WebView reads the old localStorage key before the first native write. No web UI is displayed.
