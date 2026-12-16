package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** Persisted user settings (birth data, orbs, toggles). */
public final class Settings {
    private static final String FILE = "arcast";

    public int year = 1995, month = 9, day = 1, hour = 12, minute = 0; // local birth time
    public String zoneId = ZoneId.systemDefault().getId();
    public boolean birthSet = false;
    public long birthUtcMillis = 0;
    public double latitude = Double.NaN, longitude = Double.NaN;
    public String place = "";
    public boolean includeMoon = false;
    public double orbPersonal = 1.0;
    public double orbOuter = 1.5;
    public boolean enabled = true;

    /** Which aspects to look for. */
    public static final int MODE_NATAL = 0, MODE_SKY = 1, MODE_BOTH = 2;
    public int aspectMode = MODE_NATAL;

    /** Chart style. */
    public static final int TROPICAL = 0, SIDEREAL = 1;
    public int zodiac = TROPICAL;
    public int ayanamsa = 0;                       // index into Ephemeris.AYANAMSA_NAMES
    public int houseSystem = Ephemeris.PLACIDUS;   // index into Ephemeris.HOUSE_SYSTEMS
    public boolean trueNode = false;               // false = mean node
    public boolean includeChiron = true;
    public boolean minorAspects = false;           // quincunx, semi-sextile, semi-square, sesquiquadrate
    /** How aspects are grouped, in notifications and the Transits tab. */
    public static final int GROUP_TRANSITING = 0, GROUP_NATAL = 1;
    public int groupBy = GROUP_NATAL;
    public boolean chartGrid = false;

    /** Birth time not known: the chart uses noon and leaves out houses, Ascendant and Midheaven. */
    public boolean timeUnknown = false;
    /** The first-run setup has been finished (or skipped). */
    public boolean setupDone = false;

    /** Houses and angles need a birthplace and a known birth time. */
    public boolean hasHouses() { return hasLocation() && !timeUnknown; }

    /** Sky-event notifications. Rare events default on; frequent ones default off. */
    public boolean notifStations = true;     // ~15 a year
    public boolean notifEclipses = true;     // 4–6 a year
    public boolean notifLunations = true;    // New and Full Moons, twice a month
    public boolean notifSlowIngress = true;  // Jupiter–Pluto, Chiron changing sign: a few a year
    public boolean notifQuarters = false;    // quarter Moons, twice a month
    public boolean notifFastIngress = false; // Sun–Mars changing sign: about weekly
    public boolean notifMoonIngress = false; // every 2–3 days
    public boolean notifVoid = false;        // void-of-course Moon: every 2–3 days, ongoing while void
    public boolean notifHour = false;        // planetary hour: changes every hour
    public boolean vocModern = true;         // void of course counts Uranus–Pluto too

    /** Where you are now, for sunrise, sunset and planetary hours (NaN = use the birthplace). */
    public double hereLat = Double.NaN, hereLon = Double.NaN;
    public String herePlace = "";

    public boolean hasHere() { return !Double.isNaN(hereLat) && !Double.isNaN(hereLon); }
    public double timingLat() { return hasHere() ? hereLat : latitude; }
    public double timingLon() { return hasHere() ? hereLon : longitude; }
    public boolean hasTimingLocation() { return hasHere() || hasLocation(); }               // Chart tab: aspect grid instead of the wheel
    public int decans = Ephemeris.DECANS_OFF;      // shown in the app only (positions and the chart ring)

    /** Notifications only for aspects within this share of their orb (the app still lists all). */
    public static final double[] NOTIFY_FRACTIONS = {1.0, 0.75, 0.5, 0.25};
    public static final String[] NOTIFY_LABELS = {"the full orb", "¾ of the orb", "½ of the orb", "¼ of the orb"};
    public int notifyOrb = 0;
    public double notifyFraction() { return NOTIFY_FRACTIONS[Math.max(0, Math.min(3, notifyOrb))]; }

    /** Degrees to subtract from tropical longitudes at this moment (0 in the tropical zodiac). */
    public double ayanamsaAt(long utcMillis) {
        return zodiac == SIDEREAL ? Ephemeris.ayanamsa(ayanamsa, utcMillis) : 0;
    }

    /** e.g. "Tropical · Placidus · mean node" or "Sidereal (Lahiri) · Whole Sign · true node" */
    public String chartStyle() {
        String z = zodiac == SIDEREAL
                ? "Sidereal (" + Ephemeris.AYANAMSA_NAMES[ayanamsa].replaceAll(" \\(.*\\)", "") + ")" : "Tropical";
        return z + " · " + Ephemeris.HOUSE_SYSTEMS[houseSystem] + " · " + (trueNode ? "true" : "mean") + " node"
                + (decans == Ephemeris.DECANS_OFF ? "" : " · decans: " + Ephemeris.DECAN_SYSTEMS[decans].replaceAll(" \\(.*\\)", ""));
    }

    /** Houses in notifications: -1 = not chosen yet (on, except in sky-only mode), 0 = off, 1 = on. */
    public int housesInNotif = -1;
    public boolean showHousesInNotif() {
        return housesInNotif == -1 ? aspectMode != MODE_SKY : housesInNotif == 1;
    }

    public boolean hasBirth() { return birthSet; }
    /** Sky-only mode works without birth data; the others need it. */
    public boolean canRun() { return aspectMode == MODE_SKY || hasBirth(); }
    public boolean hasLocation() { return !Double.isNaN(latitude) && !Double.isNaN(longitude); }

    /** Recomputes birthUtcMillis from the local date/time and zone. Throws on a bad zone id. */
    public void recomputeUtc() {
        birthUtcMillis = LocalDateTime.of(year, month, day, hour, minute)
                .atZone(ZoneId.of(zoneId)).toInstant().toEpochMilli();
        birthSet = true;
    }

    public static Settings load(Context c) {
        SharedPreferences p = c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
        Settings s = new Settings();
        s.year = p.getInt("year", s.year);
        s.month = p.getInt("month", s.month);
        s.day = p.getInt("day", s.day);
        s.hour = p.getInt("hour", s.hour);
        s.minute = p.getInt("minute", s.minute);
        s.zoneId = p.getString("zone", s.zoneId);
        s.birthSet = p.getBoolean("birthSet", false);
        s.birthUtcMillis = p.getLong("birthUtc", 0);
        s.latitude = Double.longBitsToDouble(p.getLong("lat", Double.doubleToLongBits(Double.NaN)));
        s.longitude = Double.longBitsToDouble(p.getLong("lon", Double.doubleToLongBits(Double.NaN)));
        s.place = p.getString("place", "");
        s.includeMoon = p.getBoolean("moon", false);
        s.orbPersonal = p.getFloat("orbP", 1.0f);
        s.orbOuter = p.getFloat("orbO", 1.5f);
        s.enabled = p.getBoolean("enabled", true);
        s.aspectMode = p.getInt("aspectMode", MODE_NATAL);
        s.housesInNotif = p.getInt("housesInNotif", -1);
        s.zodiac = p.getInt("zodiac", TROPICAL);
        s.ayanamsa = p.getInt("ayanamsa", 0);
        s.houseSystem = p.getInt("houseSystem", Ephemeris.PLACIDUS);
        s.trueNode = p.getBoolean("trueNode", false);
        s.includeChiron = p.getBoolean("chiron", true);
        s.minorAspects = p.getBoolean("minorAspects", false);
        s.notifyOrb = p.getInt("notifyOrb", 0);
        s.decans = p.getInt("decans", Ephemeris.DECANS_OFF);
        s.groupBy = p.getInt("groupBy", GROUP_NATAL);
        s.chartGrid = p.getBoolean("chartGrid", false);
        s.timeUnknown = p.getBoolean("timeUnknown", false);
        s.setupDone = p.getBoolean("setupDone", s.birthSet);   // people who already set a chart skip the setup
        s.notifStations = p.getBoolean("nStations", true);
        s.notifEclipses = p.getBoolean("nEclipses", true);
        s.notifLunations = p.getBoolean("nLunations", true);
        s.notifSlowIngress = p.getBoolean("nSlowIngress", true);
        s.notifQuarters = p.getBoolean("nQuarters", false);
        s.notifFastIngress = p.getBoolean("nFastIngress", false);
        s.notifMoonIngress = p.getBoolean("nMoonIngress", false);
        s.notifVoid = p.getBoolean("nVoid", false);
        s.notifHour = p.getBoolean("nHour", false);
        s.vocModern = p.getBoolean("vocModern", true);
        s.hereLat = Double.longBitsToDouble(p.getLong("hereLat", Double.doubleToLongBits(Double.NaN)));
        s.hereLon = Double.longBitsToDouble(p.getLong("hereLon", Double.doubleToLongBits(Double.NaN)));
        s.herePlace = p.getString("herePlace", "");
        return s;
    }

    public void save(Context c) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
                .putInt("year", year).putInt("month", month).putInt("day", day)
                .putInt("hour", hour).putInt("minute", minute)
                .putString("zone", zoneId)
                .putBoolean("birthSet", birthSet)
                .putLong("birthUtc", birthUtcMillis)
                .putLong("lat", Double.doubleToLongBits(latitude))
                .putLong("lon", Double.doubleToLongBits(longitude))
                .putString("place", place)
                .putBoolean("moon", includeMoon)
                .putFloat("orbP", (float) orbPersonal)
                .putFloat("orbO", (float) orbOuter)
                .putBoolean("enabled", enabled)
                .putInt("aspectMode", aspectMode)
                .putInt("housesInNotif", housesInNotif)
                .putInt("zodiac", zodiac)
                .putInt("ayanamsa", ayanamsa)
                .putInt("houseSystem", houseSystem)
                .putBoolean("trueNode", trueNode)
                .putBoolean("chiron", includeChiron)
                .putBoolean("minorAspects", minorAspects)
                .putInt("notifyOrb", notifyOrb)
                .putInt("decans", decans)
                .putInt("groupBy", groupBy)
                .putBoolean("chartGrid", chartGrid)
                .putBoolean("timeUnknown", timeUnknown)
                .putBoolean("setupDone", setupDone)
                .putBoolean("nStations", notifStations)
                .putBoolean("nEclipses", notifEclipses)
                .putBoolean("nLunations", notifLunations)
                .putBoolean("nSlowIngress", notifSlowIngress)
                .putBoolean("nQuarters", notifQuarters)
                .putBoolean("nFastIngress", notifFastIngress)
                .putBoolean("nMoonIngress", notifMoonIngress)
                .putBoolean("nVoid", notifVoid)
                .putBoolean("nHour", notifHour)
                .putBoolean("vocModern", vocModern)
                .putLong("hereLat", Double.doubleToLongBits(hereLat))
                .putLong("hereLon", Double.doubleToLongBits(hereLon))
                .putString("herePlace", herePlace)
                .apply();
    }
}
