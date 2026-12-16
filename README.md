# Arcast

An Android app that puts one status-bar icon on screen for each active major aspect
(☌ conjunction, ⚹ sextile, □ square, △ trine, ☍ opposition) and pings you when each one starts. It can track
transits to your natal chart, aspects between the planets in the sky right now, or both.

- **First-run setup**: four short steps (welcome, birth details, Western or Vedic, how much to notify). The birthplace search fills in the time zone by itself, and you can say you don't know your birth time (noon chart, no houses).
- **Offline**: the app has its own ephemeris built in, so it needs no internet and no API key. Planet accuracy is about 2′ (checked against Swiss Ephemeris).
- **Natal points**: Sun–Pluto, Chiron and the North Node (mean or true). Enter your birthplace and it adds the Ascendant, Midheaven and houses.
- **Transiting planets**: Sun–Pluto plus Chiron ⚷ (fitted to Swiss Ephemeris, 1900–2100; can be turned off). The Moon is optional and off by default. Retrograde planets are marked ℞.
- **Aspects**: the five majors, plus optional minor aspects (quincunx ⚻, semi-sextile ⚺, semi-square ∠, sesquiquadrate ⚼) at half the orb.
- **Nakshatras**: in the sidereal zodiac, the Moon's current nakshatra (with pada and Vimshottari lord) and your natal Moon and Ascendant nakshatras.
- **Decans** (off by default, in the app only): Chaldean faces, triplicity decans with modern rulers, or the Vedic drekkana (D3). Turned on, each position shows its decan and ruler, and the Chart tab gets an outer band with the 36 decan rulers.
- **Chart style** (Settings): tropical or sidereal zodiac (Lahiri, Fagan-Bradley, Raman or Krishnamurti ayanamsa); Placidus, Koch, Whole Sign, Equal, Porphyry, Regiomontanus or Campanus houses; mean or true node. One-tap *Western* (tropical, Placidus) and *Vedic* (sidereal Lahiri, Whole Sign) presets. All checked against Swiss Ephemeris.
- **Houses**: with a birthplace, each aspect shows which natal house each planet is in. Notifications include houses by default, except in sky-only mode; there's a checkbox to change that.
- **Three tabs**: *Transits* shows the active aspects grouped under each moving planet and where every planet is now; *Chart* shows a bi-wheel with your natal chart inside and the planets now outside, with lines for active transits, or (with the Wheel/Grid toggle) an aspect grid of the planets now against your natal points; *Settings* holds your birth chart and options.
- **Notifications**: one ongoing notification per natal point being aspected (or per transiting planet: switch it with the toggle at the top of the Transits tab), listing all its aspects; the busiest group is on top, ties going to the tightest orb. The Transits tab uses the same grouping and order; you're alerted when a planet picks up a new aspect, and separately ("Exact") when an aspect goes exact. You can limit notifications to aspects within ¾, ½ or ¼ of the orb while the app still lists everything. The Moon only sends exact alerts.
- **Home-screen widget** ("Today's sky"): an astrological weather forecast in a glance. At the top, a live clock with the current planetary hour beside it: the hour's glyph in a ring that fills as the hour goes by, and under the clock the date and when the hour ends ("Wed 16 · until 2:41"). It uses your current location from Sky timing, or your birthplace; switch it off under Settings → Home-screen widget to show just the date. The Moon as it looks tonight sits on the right; big in the middle, the aspect acting most strongly on your chart now, with when it goes exact; under it, your busiest natal point (the one in the most aspects, e.g. "natal ♅ ×2"); and a row with the next rarer sky events: full and new Moons, eclipses (spelled out, "Solar eclipse" / "Lunar eclipse"), stations (♂℞ retrograde, ♃D direct) and sign changes (♂→♓; not the Moon's). The top aspect is picked from those exact now or applying: the orb divided by the moving planet's weight (Moon 0.5, Sun/Mercury/Venus 1, Mars 1.5, Jupiter/Saturn/Chiron/Node 2, Uranus/Neptune/Pluto 2.5), and by 1.5 more for a personal natal point (Sun to Mars, Ascendant, Midheaven); lowest wins. It's 2×2 by default; when it's made shorter it drops the busiest line, then the event row. Add it from the home screen's widget list, or with *Add Arcast widget* under Settings → Home-screen widget, which also shows a live preview. It refreshes about every 30 minutes, whenever the app runs a check and whenever you open the app; the planetary hour's ring moves on eight times an hour and changes as each hour begins, with a light alarm that doesn't wake the phone. Tap it to open the app. To have the planetary hour in the status bar as well, switch on *Planetary hour as a status-bar icon* under Notifications.
- **Upcoming** tab: a month calendar of stations, sign changes, New/Full/quarter Moons, eclipses (flagged when they fall on a natal point), and your transits coming into orb, going exact and leaving orb. Each day shows its main sky event as a glyph and a dot for each other event; tap a day to list its events (with planet names or symbols only, following the names setting). Filter by sky events or your transits.
- **Sky now** (Transits tab): lunar phase (the 8-phase lunation cycle) with % lit and the next New/Full Moon, the void-of-course Moon (modern or traditional), and the planetary day and hour for your current location (set it in Settings, or it uses your birthplace).
- **Meanings and notes**: tap any aspect for keywords on the planets and aspect, and to write your own note for that combination; it comes back whenever that transit returns.
- **Sky notifications** (each can be switched on/off): stations, eclipses, New/Full Moons and slow planets changing sign are on by default; quarter Moons, Sun–Mars and Moon sign changes, the void-of-course Moon and the planetary hour are off by default because they come often.
- **Background checks**: the app checks every ~30 min with JobScheduler, and the schedule survives a reboot.
- **Icons**: the status-bar icon is the moving planet's glyph with a small corner mark: the aspect's symbol if it makes one aspect, or a balance badge if it makes several (● all hard, ○ all soft, ◐ mixed, ⊙ only conjunctions/quincunxes). The exact orb is shown in the app.
- **Notification text** (one line each when collapsed): with **planet names** on (the default), the title reads `Saturn ℞ □ natal Mars` and the text `Square · applying · ♄4♈ ♂11♑`, so the symbols are there to learn from; a planet with several aspects reads `Natal Mars · 3 aspects` over `□ Saturn, △ Venus, +1 more`. Switch names off for symbols only: `♄4♈ □ ♂11♑` over `Square · applying` (planet, house, sign; ℞ after a retrograde planet). The expanded notification spells each aspect out. Arcast measures each line against the phone's width and drops the least important part (the symbols, then "natal") rather than letting it run off the edge. Node, Ascendant and Midheaven are written Node, Asc and MC there.
- **Simple and Advanced settings**: Simple shows only your birth details, Western or Vedic, how much to notify (Quiet, Balanced or None) and planet names. Advanced has everything else (chart style, what to track, orbs, decans, sky timing and each kind of notification). If you change something in Advanced, Simple shows it as Custom.

## Build

**Option A: Android Studio.** Open this folder, let Gradle sync, then go to *Build → Build APK(s)* (or press Run with your phone plugged in).

**Option B: GitHub (no install).** Push this folder to a GitHub repo. The included workflow (`.github/workflows/build-apk.yml`)
builds the APK. Go to *Actions → Build APK → latest run → Artifacts*, download `Arcast-apk`, unzip it and sideload the APK.

## Setup on the phone

1. Open the app and allow notifications, then go to the **Settings** tab.
2. Set your birth date, birth time and time zone (e.g. `Asia/Manila`). The time zone takes care of historical DST.
3. Optional: type your birthplace (e.g. "Quezon City, Philippines") and tap **Find** to fill in the coordinates and add AC/MC. You can also type latitude and longitude yourself (north/east are +).
4. Choose which aspects to show (transits to your natal chart, aspects in the sky, or both) and tap **Save**.

Tip: Android's status bar shows only a few icons before it collapses the rest into a dot. If you have lots of
apps posting notifications, tighten the orbs so that only the most important transits show up.

## Development

- **Code layout:** `MainActivity` is a thin shell with four tabs, each in its own class (`TransitsTab`, `UpcomingTab`, `ChartTab`, `SettingsTab`), sharing view helpers from `Ui`. The astronomy lives in `Ephemeris` (positions, houses, ayanamsas), `TransitEngine` (aspects) and `Sky` (events, void Moon, planetary hours); notifications in `Notifier` and `SkyNotifier`.
- **Tests:** `./gradlew testDebugUnitTest` checks positions, houses, ayanamsas, New/Full Moons, eclipses, stations and sunrise/sunset against Swiss Ephemeris reference data (`app/src/test/resources`), plus app logic. The build workflow runs them before every APK.
- **Screenshots:** after each build, the *UI screenshots* workflow boots an Android emulator, installs the APK with a sample chart, and saves screenshots of every tab, the widget and the notification shade to the `screens` branch.
- **Trying a branch:** start *Build APK* by hand on the branch (*Actions → Build APK → Run workflow*). Its APK goes to the `apk-preview` branch (so `apk` always matches main), and *UI screenshots* run with `apk_branch: apk-preview` saves its screens to `screens-preview`.
