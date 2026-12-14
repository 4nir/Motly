#!/usr/bin/env bash
# Installs the APK on the emulator, walks the app, screenshots each screen, and fails the job
# if any screen is blank or if the expanded player never opened.
set -euo pipefail
mkdir -p screenshots
adb wait-for-device
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.motly.scl/.MainActivity
sleep 10

dump() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || true
}

center_of_text() {
  dump
  python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1]
try:
    xml = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
except Exception:
    xml = ''
for m in re.finditer(r'text="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if want in m.group(1):
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

center_of_desc() {
  dump
  python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1]
try:
    xml = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
except Exception:
    xml = ''
for m in re.finditer(r'content-desc="([^"]*)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    if want in m.group(1):
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
}

tap_text() {
  local coords
  coords=$(center_of_text "$1")
  if [ -z "${coords}" ]; then
    echo "WARN: text not found: $1"
    return 0
  fi
  adb shell input tap ${coords}
  sleep 2
}

tap_miniplayer() {
  local coords
  coords=$(center_of_desc "miniplayer")
  if [ -z "${coords}" ]; then
    echo "FAIL: mini player not found on screen"
    exit 1
  fi
  adb shell input tap ${coords}
  sleep 3
}

shot() { adb exec-out screencap -p > "screenshots/$1.png"; }

shot 01-home
tap_text "بحث";      shot 02-search
tap_text "مكتبتي";   shot 03-library
tap_text "الإعدادات"; shot 04-settings
adb shell input keyevent 4; sleep 2

# expanded player from the mini player
tap_miniplayer
shot 05-player
dump
if ! grep -q "بيتشغل الآن" /tmp/ui.xml; then
  echo "FAIL: the expanded player did not open (its header is missing)"
  cp /tmp/ui.xml screenshots/ui-after-player-tap.xml || true
  exit 1
fi
adb shell input keyevent 4; sleep 2

# start the first track of the home list, then open the player again with real playback
SIZE=$(adb shell wm size | tr -d '\r' | awk -F' ' '{print $3}')
W=${SIZE%x*}; H=${SIZE#*x}
echo "screen ${W}x${H}"
tap_text "الرئيسية"
adb shell input tap $((W / 2)) $((H * 42 / 100))
sleep 12
shot 06-playing
tap_miniplayer
shot 07-player-playing
dump
if ! grep -q "بيتشغل الآن" /tmp/ui.xml; then
  echo "FAIL: the expanded player did not open with a track playing"
  cp /tmp/ui.xml screenshots/ui-after-player-tap-2.xml || true
  exit 1
fi
adb shell input keyevent 4; sleep 1

python3 - <<'PY'
import os, subprocess, sys

def stats(path):
    for tool in ("convert", "magick"):
        try:
            out = subprocess.run([tool, path, "-colorspace", "Gray", "-format", "%[fx:standard_deviation]", "info:"],
                                 capture_output=True, text=True, timeout=60)
            if out.returncode == 0 and out.stdout.strip():
                return float(out.stdout.strip())
        except FileNotFoundError:
            continue
    return None

files = sorted(f for f in os.listdir("screenshots") if f.endswith(".png"))
bad = []
seen = {}
for f in files:
    p = os.path.join("screenshots", f)
    sd = stats(p)
    size = os.path.getsize(p)
    digest = subprocess.run(["md5sum", p], capture_output=True, text=True).stdout.split()[0]
    print(f"{f}: stddev={sd} bytes={size} md5={digest[:8]}")
    if sd is not None and sd < 0.02:
        bad.append(f)
    if size < 8000:
        bad.append(f)
    if digest in seen:
        print(f"DUPLICATE: {f} is identical to {seen[digest]}")
        bad.append(f)
    seen[digest] = f
if not files:
    print("no screenshots captured")
    sys.exit(1)
if bad:
    print("EMPTY, BLANK OR DUPLICATE SCREENS: " + ", ".join(sorted(set(bad))))
    sys.exit(1)
print("all screens rendered distinct content")
PY
