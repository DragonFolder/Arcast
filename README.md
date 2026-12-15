# Arcast

An Android app that puts one status-bar icon on screen for each transiting planet that's making a major aspect
(☌ conjunction, ⚹ sextile, □ square, △ trine, ☍ opposition) to your natal chart, and pings you when each one starts.

- **Offline**: the app has its own ephemeris built in, so it needs no internet and no API key. Planet accuracy is about 2′ (checked against Swiss Ephemeris).
- **Natal points**: Sun–Pluto and the mean North Node. Enter your birthplace and it adds the Ascendant and Midheaven too.
- **Transiting planets**: Sun–Pluto. The Moon is optional and off by default.
- **Notifications**: you get an alert when a transit comes into orb and a second alert when it goes exact. Each icon goes away by itself once its transit leaves orb.
- **Background checks**: the app checks every ~30 min with JobScheduler, and the schedule survives a reboot.
- **Icons**: the status-bar icon is the transiting planet's glyph with the aspect glyph in the corner. When you pull down the shade, each notification shows a colored badge (red = hard, blue = soft, violet = conjunction) and the full detail, e.g. `♄ Saturn □ natal ♂ Mars · Orb 1°08′ · applying`.

## Build

**Option A: Android Studio.** Open this folder, let Gradle sync, then go to *Build → Build APK(s)* (or press Run with your phone plugged in).

**Option B: GitHub (no install).** Push this folder to a GitHub repo. The included workflow (`.github/workflows/build-apk.yml`)
builds the APK. Go to *Actions → Build APK → latest run → Artifacts*, download `Arcast-apk`, unzip it and sideload the APK.

## Setup on the phone

1. Open the app and allow notifications.
2. Set your birth date, birth time and time zone (e.g. `Asia/Manila`). The time zone takes care of historical DST.
3. Optional: type your birthplace (e.g. "Quezon City, Philippines") and tap **Find** to fill in the coordinates and add AC/MC. You can also type latitude and longitude yourself (north/east are +).
4. Tap **Save & check now**.

Tip: Android's status bar shows only a few icons before it collapses the rest into a dot. If you have lots of
apps posting notifications, tighten the orbs so that only the most important transits show up.
