#!/bin/bash
# Runs on the GitHub emulator: installs Arcast with a sample birth chart, walks through the
# tabs and the notification shade, and saves screenshots plus logs into ./shots.
set -x
mkdir -p shots
PKG=dev.arcast
n=0
shot() {                     # shot <name>: screenshot to shots/NN-name.png
  n=$((n + 1))
  sleep "${2:-2}"
  adb exec-out screencap -p > "shots/$(printf %02d $n)-$1.png"
}
tap_text() {                 # tap the first on-screen element whose text is exactly $1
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

# Phone in Manila time, like the sample chart
adb shell cmd alarm set-timezone Asia/Manila
# Let the freshly booted emulator settle, and dismiss any "isn't responding" dialog it shows
sleep 20
tap_text "Wait"
adb shell input keyevent KEYCODE_HOME

adb install -r Arcast.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS

# Sample chart (not a real person): 15 Jun 1990, 12:00 in Manila
bits() { python3 -c "import struct,sys; print(struct.unpack('<q', struct.pack('<d', float(sys.argv[1])))[0])" "$1"; }
cat > /tmp/arcast.xml <<EOF
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <int name="year" value="1990" />
    <int name="month" value="6" />
    <int name="day" value="15" />
    <int name="hour" value="12" />
    <int name="minute" value="0" />
    <string name="zone">Asia/Manila</string>
    <boolean name="birthSet" value="true" />
    <long name="birthUtc" value="645422400000" />
    <long name="lat" value="$(bits 14.5995)" />
    <long name="lon" value="$(bits 120.9842)" />
    <string name="place">Manila, Philippines</string>
    <boolean name="chiron" value="true" />
    <boolean name="nVoid" value="true" />
    <boolean name="nHour" value="true" />
    <int name="decans" value="1" />
</map>
EOF
adb push /tmp/arcast.xml /data/local/tmp/arcast.xml
adb shell chmod 644 /data/local/tmp/arcast.xml
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/arcast.xml shared_prefs/arcast.xml'"

adb logcat -c
adb shell am start -n $PKG/.MainActivity
sleep 4
tap_text "Wait"
shot transits 4
swipe_up; shot transits-lower
swipe_up; shot transits-bottom

# Note dialog: tap the first "add a note" link
tap_text "✎ add a note"; shot note-dialog
adb shell input keyevent KEYCODE_BACK; sleep 1

tap_text "Wait"                  # the launcher's "isn't responding" dialog can come back here
tap_text "Upcoming"; shot upcoming 10              # Fast transits: bars across the calendar weeks: into orb, ◆ exact, out of orb
swipe_up; shot upcoming-lower
swipe_down; swipe_down
tap_text "22"; shot upcoming-day-22 2           # tap a date: its events show under the calendar
swipe_up; shot upcoming-day-22-list 2
swipe_down; swipe_down
tap_text "Sky"; shot upcoming-sky 2
tap_text "My transits"; shot upcoming-mine 2
tap_text "All"
tap_text "›"; shot upcoming-next-month 12
tap_text "‹"; sleep 1
tap_text "Slow transits"; shot upcoming-slow 10     # a quarter, a row per slow transit
adb shell input tap 540 1000; shot upcoming-slow-row 2   # tap a row: its dates show in a box
tap_text "OK"; sleep 1
swipe_up; shot upcoming-slow-list 2
swipe_down; swipe_down
tap_text "›"; shot upcoming-slow-next-quarter 10
tap_text "‹"; sleep 1
tap_text "Fast transits"; sleep 1

tap_text "Chart"; shot chart-wheel 3
tap_text "Grid"; shot chart-grid 2
adb shell input swipe 900 1000 200 1000 300; shot chart-grid-scrolled 2
tap_text "Wheel"; sleep 1

tap_text "Settings"; shot settings-simple 2
swipe_up; shot settings-simple-lower 2
swipe_down; swipe_down
tap_text "Advanced"; shot settings-advanced 2
tap_text "Your birth chart"; shot settings-birth 2
tap_text "Your birth chart"
tap_text "Sky timing"; shot settings-timing 2
tap_text "Sky timing"
tap_text "Notifications"; swipe_up; shot settings-notifications 2

# Home-screen widget: its preview in Settings, then pin it and look at the home screen
tap_text "Wait"              # the emulator's launcher sometimes shows "isn't responding" here
swipe_up; swipe_up
tap_text "Western options"; swipe_up; shot settings-widget 4
swipe_up; shot settings-widget-lower 2   # the Add button sits below the angel-number option
tap_text "Add Western widget"; sleep 2; tap_text "Wait"; shot widget-pin-dialog 3
tap_text "Add to home screen"; tap_text "ADD TO HOME SCREEN"; tap_text "Add"
sleep 2
adb shell input keyevent KEYCODE_HOME
shot home-widget 4
adb shell dumpsys appwidget > shots/appwidget.txt
adb shell am start -n $PKG/.MainActivity
sleep 2

# Notifications with planet names (the default), then symbols only
shade_shots names
adb shell am force-stop $PKG        # fresh start, so every settings section starts closed
adb shell am start -n $PKG/.MainActivity; sleep 4
tap_text "Settings"; sleep 1
tap_text "Wait"
tap_text "Notifications"; swipe_up; swipe_up
tap_prefix "Show planet names"; shot settings-names-off 2
tap_text "Save"; sleep 3
shade_shots symbols
tap_text "Upcoming"; sleep 8; shot upcoming-symbols 2
tap_text "Slow transits"; sleep 8; shot upcoming-slow-symbols 2
tap_text "Fast transits"; sleep 1

# ---- The widget on other days: set the phone's clock, open the app (which redraws the widget), look ----
widget_on() {                # widget_on <name> <MMDDhhmmYYYY.ss in Manila time>
  adb shell date "$2"
  adb shell am start -n $PKG/.MainActivity; sleep 3
  adb shell input keyevent KEYCODE_HOME
  shot "widget-$1" 5
}
adb root; sleep 3; adb wait-for-device
adb shell settings put global auto_time 0
adb shell appops set $PKG SCHEDULE_EXACT_ALARM allow   # "Alarms & reminders", for the angel-number glow
widget_on angel-1111 121711112026.00       # 11:11 AM on 17 Dec: the clock glows
adb shell settings put system time_12_24 24
widget_on angel-1311-24h 121713112026.00   # 13:11 on a 24-hour clock: glows as 1:11 PM
adb shell settings put system time_12_24 12
widget_on hour-night 121621052026.00       # 9:05 PM on 16 Dec: the Moon's night hour, until 9:44
widget_on today-exact 121709002026.00      # 9 AM, 17 Dec: Saturn □ natal Uranus big, Today ♀ □ ☊ at 1:30 PM
widget_on today-tonight 122309002026.00    # 9 AM, 23 Dec: Today ♀ ☌ natal ♇ at 10:51 PM
widget_on fast-only 021209002027.00        # 9 AM, 12 Feb 2027: no slow transit live, ☿℞ □ natal ☿ takes the big slot
widget_on sign-change 122210002026.00      # the Sun enters Capricorn early on 22 Dec
widget_on solar-eclipse 020620002027.00    # the annular solar eclipse late on 6 Feb 2027
widget_on lunar-eclipse 022110002027.00    # the morning after the 20 Feb 2027 lunar eclipse (Manila)
adb shell settings put global auto_time 1
adb unroot; sleep 3; adb wait-for-device

# ---- First-run setup, from a fresh install (notifications not allowed yet, as on a new phone) ----
adb shell pm clear $PKG
adb shell pm revoke $PKG android.permission.POST_NOTIFICATIONS
adb shell am start -n $PKG/.MainActivity
shot setup-welcome 4
tap_text "Get started"; shot setup-birth 2
tap_text "Choose your birth date"; sleep 2; tap_text "OK"; sleep 1
tap_text "Next"; shot setup-needs-time 1          # no time picked yet: Next asks for it
tap_text "Choose your birth time"; sleep 2; tap_text "OK"; sleep 1
tap_text "e.g. Quezon City, Philippines"; adb shell input text "Cebu%sCity"; adb shell input keyevent KEYCODE_BACK
tap_text "Find"; shot setup-birth-place 10
tap_text "Next"; shot setup-style 2
tap_text "Vedic (Jyotish)"; shot setup-style-vedic 1
tap_text "Next"; shot setup-notifications 2
tap_text "Finish"; shot after-setup 6           # Arcast explains notifications before Android asks
tap_text "Not now"; shot notif-banner 2        # blocked: the banner with Turn on
tap_text "Turn on"; shot permission-dialog 3
tap_text "Allow"; shot after-allow 1           # the first check: no pop-up or sound
adb shell dumpsys notification --noredact > shots/notifications-first-check.txt
shade_shots first-check
tap_text "Settings"; shot settings-after-setup 2
adb logcat -d -b crash > shots/crash.txt
adb logcat -d -s AndroidRuntime:E > shots/errors.txt
adb logcat -d -b main,system > shots/logcat.txt

# ---- Fail the run if Arcast crashed, froze, or its widget couldn't be drawn ----
# (The screenshots are still kept: the workflow saves them even when this step fails.)
set +x
problems=0
if grep -q "Process: $PKG" shots/crash.txt; then
  echo "::error::Arcast crashed during the UI check (see crash.txt on the screens branch)"
  grep -A 12 "Process: $PKG" shots/crash.txt | head -40
  problems=1
fi
if grep -q "ANR in $PKG" shots/logcat.txt; then
  echo "::error::Arcast stopped responding (ANR) during the UI check"
  grep -A 6 "ANR in $PKG" shots/logcat.txt | head -20
  problems=1
fi
if grep -q "Error inflating AppWidget.*$PKG" shots/logcat.txt; then
  echo "::error::The home-screen widget failed to draw (\"Can't load widget\")"
  grep -A 6 "Error inflating AppWidget.*$PKG" shots/logcat.txt | head -20
  problems=1
fi
[ "$problems" = 0 ] && echo "No crashes, freezes or widget errors."
exit $problems
