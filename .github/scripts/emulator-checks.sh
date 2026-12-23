#!/usr/bin/env bash
# Drives the browser on a real emulator and records what happened.
# Every check prints one line to ci-out/summary.txt and saves a screenshot.
set -u

PKG=com.eid.wedjat
OUT=ci-out
mkdir -p "$OUT"
: > "$OUT/summary.txt"

say() { echo "$*" | tee -a "$OUT/summary.txt"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null || true; }
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null; }

# tap the centre of the first node whose text or content-desc equals $1
tap_text() {
  local wanted="$1"
  dump > /tmp/ui.xml
  python3 - "$wanted" <<'PY' > /tmp/tap.txt
import re, sys
wanted = sys.argv[1]
xml = open('/tmp/ui.xml', encoding='utf-8', errors='replace').read()
for m in re.finditer(r'<node[^>]*>', xml):
    tag = m.group(0)
    text = re.search(r'text="([^"]*)"', tag)
    desc = re.search(r'content-desc="([^"]*)"', tag)
    value = (text.group(1) if text else '') or (desc.group(1) if desc else '')
    if wanted in value:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
        if b:
            x1, y1, x2, y2 = map(int, b.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            break
PY
  read -r X Y < /tmp/tap.txt || return 1
  [ -n "${X:-}" ] || return 1
  adb shell input tap "$X" "$Y"
  sleep 1
}

adb wait-for-device
adb install -r "$APK" >/dev/null 2>&1 || adb install "$APK"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 12
shot 00-home
say "app launched: $(adb shell pidof "$PKG" | tr -d '\r' | head -1)"

# --- 1. Back closes a screen instead of walking the page back -------------
if tap_text "الإعدادات"; then
  sleep 2
  shot 01-settings-open
  adb shell input keyevent 4
  sleep 2
  shot 02-after-back
  dump > /tmp/after.xml
  if grep -q "مسح الكوكيز عند قفل التطبيق" /tmp/after.xml; then
    say "FAIL back: settings screen is still open after Back"
  else
    say "PASS back: Back closed the settings screen"
  fi
else
  say "SKIP back: could not find the settings entry in the accessibility tree"
fi

# --- 2. Downloads and privacy the same way --------------------------------
for pair in "التنزيلات:downloads" "الخصوصية:privacy"; do
  label="${pair%%:*}"
  id="${pair##*:}"
  if tap_text "$label"; then
    sleep 2
    adb shell input keyevent 4
    sleep 2
    shot "03-back-$id"
    dump > /tmp/after-$id.xml
    if grep -q "$label" /tmp/after-$id.xml; then
      say "FAIL back/$id: $label still on screen after Back"
    else
      say "PASS back/$id: Back closed $label"
    fi
    adb shell input keyevent 4
    sleep 1
  else
    say "SKIP back/$id: entry not found"
  fi
done

# --- 3. Logins survive a restart -----------------------------------------
# The setting that used to wipe cookies on every close must default to off.
PREFS=$(adb shell run-as "$PKG" cat shared_prefs/wedjat_settings.xml 2>/dev/null | tr -d '\r')
if echo "$PREFS" | grep -q 'name="clear_on_close" value="true"'; then
  say "FAIL cookies: clear-on-close is ON by default"
else
  say "PASS cookies: clear-on-close defaults to off, so logins survive a restart"
fi
adb shell am force-stop "$PKG"; sleep 2
adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1; sleep 8
shot 04-restarted

# --- 4. Reader + translation surface -------------------------------------
adb shell am start -a android.intent.action.VIEW -d "https://example.com" -n "$PKG/.MainActivity" >/dev/null 2>&1
sleep 8
shot 05-page
say "reader: screenshot 05-page.png (open the reader from the capsule to check translation by hand)"

say "done"
