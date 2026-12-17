#!/bin/bash
# Runs on the GitHub emulator: walks Arcast through Western, Vedic and Human Design mode (switching
# with the system chip, as on a phone) and saves screenshots of each tab, the tap views, the Settings
# widget previews and the pinned widgets into ./shots, to spot one system's parts showing in another.
set -x
mkdir -p shots
PKG=dev.arcast
n=0
unblock() {                  # the emulator's launcher often shows "isn't responding": press Wait
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null
  adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null
  python3 - <<'EOF' | xargs -r adb shell input tap
import re
xml = open('/tmp/ui.xml', encoding='utf-8').read()
if "isn't responding" in xml or "isn&apos;t responding" in xml:
    for m in re.finditer(r'<node ([^>]*?)bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        if 'text="Wait"' in m.group(1):
            x1, y1, x2, y2 = map(int, m.groups()[1:])
            print((x1 + x2) // 2, (y1 + y2) // 2)
            break
EOF
  sleep 1
}
shot() {                     # shot <name>: screenshot to shots/NN-name.png
  n=$((n + 1))
  sleep "${2:-2}"
  unblock
  adb exec-out screencap -p > "shots/$(printf %02d $n)-$1.png"
}
tap_text() {                 # tap the first on-screen element whose text is exactly $1
  unblock
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null
  adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null
  python3 - "$1" <<'EOF' | xargs -r adb shell input tap
import re, sys
xml = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node ([^>]*?)bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    attrs = m.group(1)
    if ('text="' + sys.argv[1] + '"' in attrs or 'hint="' + sys.argv[1] + '"' in attrs
            or 'content-desc="' + sys.argv[1] + '"' in attrs):
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
EOF
}
tap_prefix() {               # tap the first on-screen element whose text starts with $1
  unblock
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null
  adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null
  python3 - "$1" <<'EOF' | xargs -r adb shell input tap
import re, sys, html
xml = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node ([^>]*?)bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
    t = re.search(r'text="([^"]*)"', m.group(1))
    if t and html.unescape(t.group(1)).startswith(sys.argv[1]):
        x1, y1, x2, y2 = map(int, m.groups()[1:])
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
EOF
}
shade_shots() {              # shade_shots <name>: the shade (top one expanded, the rest collapsed), lower down, and the texts
  adb shell cmd statusbar expand-notifications
  shot "shade-$1" 3
  adb shell input swipe 540 1800 540 900 400
  shot "shade-$1-lower" 2
  adb shell cmd statusbar collapse
  adb shell dumpsys notification --noredact > "shots/notifications-$1.txt"
  sleep 1
}
swipe_up() { adb shell input swipe 540 1700 540 600 400; }
swipe_down() { adb shell input swipe 540 600 540 1900 300; }

adb shell cmd alarm set-timezone Asia/Manila
sleep 20
tap_text "Wait"
adb shell input keyevent KEYCODE_HOME
adb install -r Arcast.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS

# Sample chart (not a real person): 22 Dec 1990, 12:00 in Manila. Its final dispositor is Saturn
# (in Capricorn), so Western mode shows the soft gold.
bits() { python3 -c "import struct,sys; print(struct.unpack('<q', struct.pack('<d', float(sys.argv[1])))[0])" "$1"; }
cat > /tmp/arcast.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="year" value="1990" />
    <int name="month" value="12" />
    <int name="day" value="22" />
    <int name="hour" value="12" />
    <int name="minute" value="0" />
    <string name="zone">Asia/Manila</string>
    <boolean name="birthSet" value="true" />
    <long name="birthUtc" value="661838400000" />
    <long name="lat" value="$(bits 14.5995)" />
    <long name="lon" value="$(bits 120.9842)" />
    <string name="place">Manila, Philippines</string>
</map>
EOF
adb push /tmp/arcast.xml /data/local/tmp/arcast.xml
adb shell chmod 644 /data/local/tmp/arcast.xml
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/arcast.xml shared_prefs/arcast.xml'"
adb logcat -c
adb shell settings put global hide_error_dialogs 1   # fewer "isn't responding" dialogs in the way

pin() {                      # pin <button text>: the Add button in Settings, then the launcher's dialog
  tap_text "$1"; sleep 2; tap_text "Wait"
  tap_text "Add to home screen"; tap_text "ADD TO HOME SCREEN"; tap_text "Add"; sleep 2
}
tabs() {                     # tabs <mode>: Transits (top, lower, bottom), Chart, Upcoming
  tap_text "Transits"; shot "$1-transits" 5
  swipe_up; shot "$1-transits-lower" 2
  swipe_up; shot "$1-transits-bottom" 2
  swipe_down; swipe_down; swipe_down
  tap_text "Chart"; shot "$1-chart" 4
  swipe_up; shot "$1-chart-lower" 2
  swipe_down; swipe_down
  tap_text "Upcoming"; shot "$1-upcoming" 12
  swipe_up; shot "$1-upcoming-lower" 2
  swipe_down; swipe_down
}
switch_to() {                # switch_to <current chip name> <system name>
  tap_prefix "$1"; shot "sheet-to-$2" 2
  tap_text "$2"; sleep 3
}

# ---------- Western ----------
adb shell am start -n $PKG/.MainActivity
sleep 5; tap_text "Wait"
tabs western
tap_text "Transits"; sleep 2
tap_prefix "✎"; shot western-tap-view 2        # a transit's tap view: "Plays out through …"
adb shell input keyevent KEYCODE_BACK; sleep 1
tap_text "Settings"; sleep 2
tap_text "Western options"; shot western-settings-preview 5
tap_text "Western options"

# ---------- Vedic: Panchang, Gochara, Transits, Chart, Upcoming ----------
tap_text "Transits"; sleep 1
switch_to "Western" "Vedic"
tap_text "Panchang"; shot vedic-panchang 6
swipe_up; shot vedic-panchang-lower 2
swipe_down; swipe_down
tap_text "Gochara"; shot vedic-gochara 4
tap_prefix "Moon"; shot vedic-moon-sheet 2
adb shell input keyevent KEYCODE_BACK; sleep 1
tap_text "▸  THIS MONTH"; shot vedic-month-open 2
tap_text "▸  LONG-TERM"; shot vedic-long-open 2
swipe_up; shot vedic-gochara-lower 2
swipe_down; swipe_down
tap_text "Chart"; shot vedic-chart 4
adb shell input tap 540 700; shot vedic-chart-house 2
swipe_up; shot vedic-chart-lower 2
swipe_down; swipe_down
tap_text "North (diamond)"; shot vedic-chart-north 2
adb shell input tap 540 700; shot vedic-chart-north-house 2
swipe_up; shot vedic-chart-north-lower 2
swipe_down; swipe_down
tap_text "South (grid)"; sleep 1
tabs vedic
tap_text "Settings"; sleep 2
tap_text "Vedic options"; sleep 4
swipe_up; swipe_up; swipe_up; shot vedic-settings-previews 2
swipe_up; shot vedic-settings-previews-lower 2
pin "Add Vedic Sky"
pin "Add Vedic Day"
adb shell am start -n $PKG/.MainActivity; sleep 3

# ---------- Human Design (from Vedic, so Vedic aspects stay underneath) ----------
tap_text "Transits"; sleep 1
switch_to "Vedic" "Human Design"
shot hd-setup 2
tap_text "Switch to Human Design"; sleep 4
tabs hd
tap_text "Chart"; sleep 2
tap_text "With today's sky"; shot hd-chart-sky 3
tap_text "Your chart"; sleep 1
tap_text "Settings"; sleep 2
tap_text "Human Design options"; sleep 4
swipe_up; swipe_up; shot hd-settings-previews 2
swipe_up; shot hd-settings-previews-lower 2
pin "Add HD Sky"
pin "Add HD Day"
adb shell input keyevent KEYCODE_HOME
shot home-widgets 5
adb shell input swipe 900 1200 150 1200 300; shot home-widgets-page2 3
adb shell dumpsys appwidget > shots/appwidget.txt
adb shell am start -n $PKG/.MainActivity; sleep 3
shade_shots hd

# ---------- back to Western: nothing of Vedic or HD left behind ----------
tap_text "Transits"; sleep 1
switch_to "Human Design" "Western"
tap_text "Transits"; shot western-again 5
tap_text "Chart"; shot western-again-chart 3
shade_shots western

adb logcat -d -b crash > shots/crash.txt
adb logcat -d -b main,system > shots/logcat.txt
set +x
problems=0
if grep -q "Process: $PKG" shots/crash.txt; then
  echo "::error::Arcast crashed during the mode check"
  grep -A 12 "Process: $PKG" shots/crash.txt | head -40
  problems=1
fi
if grep -q "ANR in $PKG" shots/logcat.txt; then
  echo "::error::Arcast stopped responding (ANR) during the mode check"
  problems=1
fi
if grep -q "Error inflating AppWidget.*$PKG" shots/logcat.txt; then
  echo "::error::A widget failed to draw"
  grep -A 6 "Error inflating AppWidget.*$PKG" shots/logcat.txt | head -20
  problems=1
fi
[ "$problems" = 0 ] && echo "No crashes, freezes or widget errors."
exit $problems
