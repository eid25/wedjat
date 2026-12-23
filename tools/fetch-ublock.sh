#!/usr/bin/env bash
# Downloads uBlock Origin (Firefox MV2 XPI) and unpacks it into assets.
# Re-run and rebuild the APK to update the extension itself.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="$ROOT/app/src/main/assets/extensions/ublock"
TMP="$(mktemp -d)"
curl -sSL -o "$TMP/ubo.xpi" "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/latest.xpi"
rm -rf "$DEST"
mkdir -p "$DEST"
unzip -q "$TMP/ubo.xpi" -d "$DEST"
grep -E '"(version|id)"' "$DEST/manifest.json" || true
rm -rf "$TMP"
echo "uBlock Origin unpacked into $DEST"
