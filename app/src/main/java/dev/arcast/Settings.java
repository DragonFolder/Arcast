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
    public boolean chartGrid = false;               // Chart tab: aspect grid instead of the wheel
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
                .apply();
    }
}
