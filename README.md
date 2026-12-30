# Bitewise
Offline Android 8+ meal journal. Log one entry per occasion, even when over the limit. The default is two per calendar month. Change the selected year's limit in Settings. Preview and share a 1080×1350 PNG with monthly counts, level and XP. Each daily check-in earns 10 XP. Five check-ins advance a level. Each phone keeps its own journal, with no server or account. Clearing storage or uninstalling removes it.

## First release
With GitHub CLI authenticated as the owner, JDK 17 and OpenSSL installed, run `bash setup.sh` from this checkout once. Keep ~/.bitewise-signing private and backed up. The script creates a unique PKCS12 key and sets BITEWISE_KEYSTORE (base64) and BITEWISE_PASSWORD as Actions secrets. If interrupted, reuse those files to finish setting the secrets manually and run Android release from Actions. Never commit signing material.

Pushes affecting the app on main or manual workflow dispatch build and sign Bitewise.apk. Install from [Releases](https://github.com/albynbabu97/bitewise/releases/latest). Settings → Check for updates queries public GitHub releases, using v1.0.RUN_NUMBER. Tap Download and install. Bitewise uses private cache, verifies size, SHA-256, package, version and signer, then hands off to Android for confirmation. Android may prompt for permission to install from Bitewise. Older releases through 1.0.13 still use Files for this upgrade. Keep protection on and never override a block.

## Development
Use Gradle 8.9, JDK 17 and Android SDK 35. Run `gradle assembleDebug` on a test device profile. Run `gradle testDebugUnitTest` for native UI, data migration and card tests. All screens are Jetpack Compose. DataStore holds the journal. On upgrade only, a temporary offline WebView reads the old localStorage key before the first native write. No web UI is displayed.

## Buddy mode
Enable Settings → Make it yours → Buddy Mode to see the Buddy tab. It defaults off unless a pairing or summary already exists. Home shows a card only once a summary is available. Turning it off hides both surfaces and pauses future syncs without deleting your pairing or the last shared summary. To delete the server pairing, disconnect before turning it off.

Set a nickname in Settings. Under Buddy, share the summary code privately. Your friend pastes it into Buddy and confirms the preview. Exchange new codes whenever you want to refresh the saved snapshot. Codes are self-reported, unauthenticated summaries. They include nickname, month, count, limit, streak, cumulative check-ins and a timestamp. Only the Android share sheet sends messages.

### Optional live pairing
On your homelab with Docker Compose and a current checkout, run

```sh
cd buddy
sudo install -d -m 700 -o 1000 -g 1000 data
docker compose up -d
```

The Node service listens on loopback port 8787. Configure a dedicated HTTPS hostname on your existing reverse proxy or a host-based Cloudflare Tunnel pointing to http://127.0.0.1:8787. Use a trusted server and restrict ingress to your users where possible. Anyone reaching the service can create an invite. Do not log request bodies. Data is visible to the server operator. Do not commit the data directory.

Both phones enter the same HTTPS origin under Buddy → Automatic sync. One creates and privately shares an invite. The other pastes only the code and taps Join buddy. Invites expire after 24 hours and work once. Each phone sends its latest summary on changes and roughly every 30 seconds while open. No journal entries or spending are uploaded. Disconnect both removes the pair from the server. A disconnected phone may retain a snapshot until it syncs. Forget locally only clears this device. Inactive pairs expire after 90 days on the next request. Test with Node 24 via `cd buddy && node test.mjs`.
