#!/usr/bin/env bash
set -euo pipefail
umask 077
repo=albynbabu97/bitewise
for cmd in gh keytool openssl; do command -v "$cmd" >/dev/null || { echo "Install $cmd first"; exit 1; }; done
gh auth status
existing=$(gh secret list -R "$repo")
if grep -q 'BITEWISE_' <<<"$existing" || gh release view -R "$repo" >/dev/null 2>&1; then
 echo 'Existing signing or release setup detected. Do not rotate the key.'; exit 1
fi
dir="$HOME/.bitewise-signing"
mkdir "$dir"
openssl rand -hex 32 > "$dir/password"
keytool -genkeypair -alias bitewise -keyalg RSA -keysize 3072 -validity 15000 -dname CN=Bitewise -keystore "$dir/app.p12" -storetype PKCS12 -storepass:file "$dir/password"
echo "Back up $dir privately. You need the same key for all updates."
base64 < "$dir/app.p12" | tr -d '\n' | gh secret set BITEWISE_KEYSTORE -R "$repo"
gh secret set BITEWISE_PASSWORD -R "$repo" < "$dir/password"
gh workflow run release.yml -R "$repo" --ref main
