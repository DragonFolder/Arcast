package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDateTime;
import java.time.ZoneId;

/** Persisted user settings (birth data, orbs, toggles). */
public final class Settings implements Cloneable {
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
    /**
     * Vedic aspects (graha drishti) instead of Western ones: every planet aspects the 7th sign from
     * it, Mars also the 4th and 8th, Jupiter (and the nodes) the 5th and 9th, Saturn the 3rd and
     * 10th, counted forward, one way. Adds the South Node (Ketu) and moves both nodes as transiting
     * planets. Part of the Vedic preset.
     */
    public boolean vedicAspects = false;
    /** Uranus, Neptune and Pluto. Traditional Vedic astrology doesn't use them, so the Vedic preset turns them off. */
    public boolean outerPlanets = true;
    /** How aspects are grouped, in notifications and the Transits tab. */
    public static final int GROUP_TRANSITING = 0, GROUP_NATAL = 1;
    public int groupBy = GROUP_NATAL;
    public boolean chartGrid = false;

    /** Settings tab: false = Simple (birth details, kind of astrology, how much to notify), true = Advanced. */
    public boolean advanced = false;
    /** Planet names in notification titles ("Saturn □ natal Mars"); off = symbols only ("♄4♈ □ ♂11♑"). */
    public boolean showNames = true;

    /** The two chart-style presets, as picked in the setup and in Simple settings. */
    public static final int STYLE_WESTERN = 0, STYLE_VEDIC = 1, STYLE_CUSTOM = 2;

    public void applyStyle(int style) {
        if (style == STYLE_VEDIC) {
            if (!vedicAspects) {         // leaving Western: remember its choices for the way back
                westHouse = houseSystem;
                westChiron = includeChiron;
                westOuter = outerPlanets;
                westMinor = minorAspects;
            }
            // The ayanamsa stays as picked (Lahiri unless they changed it)
            zodiac = SIDEREAL;
            houseSystem = Ephemeris.WHOLE_SIGN;
            vedicAspects = true;
            includeChiron = false;
            outerPlanets = false;
            minorAspects = false;
        } else if (style == STYLE_WESTERN) {
            zodiac = TROPICAL;
            if (vedicAspects) {          // coming from Vedic: bring back what it turned off
                houseSystem = westHouse;
                includeChiron = westChiron;
                outerPlanets = westOuter;
                minorAspects = westMinor;
            } else {
                houseSystem = Ephemeris.PLACIDUS;
            }
            vedicAspects = false;
        }
    }

    /** Which preset the current chart style matches, or STYLE_CUSTOM if it was changed in Advanced. */
    public static int styleOf(int zodiac, int ayanamsa, int houseSystem, boolean vedicAspects) {
        if (zodiac == TROPICAL && houseSystem == Ephemeris.PLACIDUS && !vedicAspects) return STYLE_WESTERN;
        // Any ayanamsa counts: Lahiri is the default, and the Vedic settings let them pick another
        if (zodiac == SIDEREAL && houseSystem == Ephemeris.WHOLE_SIGN && vedicAspects) return STYLE_VEDIC;
        return STYLE_CUSTOM;
    }
    public int style() { return styleOf(zodiac, ayanamsa, houseSystem, vedicAspects); }

    // ---------- systems: the app shows one at a time, widgets keep their own ----------

    public static final int SYSTEM_WESTERN = 0, SYSTEM_VEDIC = 1, SYSTEM_HD = 2, SYSTEM_BAZI = 3, SYSTEM_NUM = 4,
            SYSTEM_GK = 5, SYSTEM_DM = 6;
    public static final String[] SYSTEM_NAMES = {"Western", "Vedic", "Human Design", "BaZi", "Numerology", "Gene Keys",
            "Destiny Matrix"};

    /** The system the app shows now: Human Design when chosen, else Vedic when Vedic aspects are on, else Western. */
    public int system() {
        return hdActive ? SYSTEM_HD : dmActive ? SYSTEM_DM : gkActive ? SYSTEM_GK : numActive ? SYSTEM_NUM : baziActive ? SYSTEM_BAZI
                : vedicAspects ? SYSTEM_VEDIC : SYSTEM_WESTERN;
    }

    /** A mode that isn't astrology (Human Design, BaZi, Numerology, Gene Keys): no aspects, sign changes or planetary hour. */
    public boolean notAstrology() {
        int k = system();
        return k == SYSTEM_HD || k == SYSTEM_BAZI || k == SYSTEM_NUM || k == SYSTEM_GK || k == SYSTEM_DM;
    }

    // ---------- Destiny Matrix (AidaKaze only) ----------
    /** Destiny Matrix is the system showing; like Human Design it sits over the chart style. */
    public boolean dmActive = false;
    /** An alert when today's arcana lands on one of your points (on), and today's arcana as the status-bar icon (on). */
    public boolean dmHitAlert = true, dmStatus = true;

    // ---------- Numerology (0.52) ----------
    /** Numerology is the system showing; like Human Design it sits over the chart style, which stays as it was. */
    public boolean numActive = false;
    /** The personal year starts on your birthday instead of Jan 1. */
    public boolean numFromBirthday = false;
    /** Alerts (on by default): a new personal month, a new personal year. */
    public boolean numMonthAlert = true, numYearAlert = true;
    /** The status bar shows today's personal day number. */
    public boolean numStatus = true;

    // ---------- Gene Keys (AidaKaze only) ----------
    /** Gene Keys is the system showing; like Human Design it sits over the chart style, which stays as it was. */
    public boolean gkActive = false;
    /** Alerts: the Sun moves onto one of your four profile keys (on), the Sun enters any new key (off). */
    public boolean gkProfileSun = true, gkSunKey = false;
    /** The status bar shows the Sun's key number. */
    public boolean gkStatus = true;

    /** Human Design is the active system (the chart style underneath stays as it was). */
    public boolean hdActive = false;
    /** The Type, Authority and Profile were shown once and confirmed, so HD can be switched to. */
    public boolean hdSetUp = false;
    /** HD alerts (each with its own switch) and the status-bar icon (the Sun's gate number). */
    public boolean hdChannel = true, hdSunGate = true, hdCenters = true, hdMoonChannel = false, hdMoonGate = false;
    public boolean hdStatus = true;
    /** A sample chart's Type (index into HumanDesign.TYPES) used in place of yours, so every Type can be tried; -1 = yours. */
    public int hdSample = -1;
    /** Reflectors: when the running decision's Moon cycle started (0 = none), and its two alerts. */
    public long hdDecisionStart = 0;
    public boolean hdDecisionDone = true, hdSteadyDays = false;

    // ---------- BaZi (Four Pillars) ----------
    /** BaZi is the system showing. Like Human Design it sits over the chart style, which stays as it was. */
    public boolean baziActive = false;
    /** BaZi has been set up (its pillars shown once from the birth details). */
    public boolean baziSetUp = false;
    /** How pillars are written: Bazi.STYLE_CHINESE, STYLE_ENGLISH or STYLE_PINYIN. */
    public int bzStyle = Bazi.STYLE_ENGLISH;
    /** Only for which way the ten-year luck pillars run (-1 = not set, Bazi.MALE, Bazi.FEMALE). */
    public int bzSex = -1;
    /** A new day starts at 11 PM with the Rat hour (the traditional rule); off = at midnight. */
    public boolean bzDay23 = true;
    /** Alerts on by default: a clash with your day or year branch (the evening before), a new month, a new year, a new luck pillar. */
    public boolean bzClash = true, bzTerm = true, bzYear = true, bzLuck = true;
    /** Alerts off by default: a combination with your branches, each two-hour pillar, the Tong Shu morning note. */
    public boolean bzCombine = false, bzHour = false, bzTongShu = false;
    /** Alerts off by default: the day's stem combines with or clashes your Day Master. */
    public boolean bzStemCombine = false, bzStemClash = false;
    /** Human Design chart view: your four Colors (off by default). */
    public boolean hdColors = false;
    /** The status bar shows the animal of the current two-hour pillar. */
    public boolean bzStatus = true;
    /** Western: the annual profection line on the widget, and the progressions alert (both off by default). */
    public boolean profectionLine = false, progressionAlerts = false;
    /** Tap views open short (a verdict and one line) unless this is on. */
    public boolean detailedExplanations = false;
    /** Widgets lead with plain words ("Earned money") and keep the real term small and gray beside it. */
    public boolean plainLabels = false;

    /** Western's own choices, kept while Vedic is active so switching back restores them. */
    public int westHouse = Ephemeris.PLACIDUS;
    public boolean westChiron = true, westOuter = true, westMinor = false;

    public Settings copy() {
        try {
            return (Settings) clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }

    /** These settings as Western sees them (for the Western widget, whatever the app shows). */
    public Settings western() {
        Settings w = copy();
        if (w.vedicAspects) w.applyStyle(STYLE_WESTERN);
        return w;
    }

    /** These settings as Vedic sees them (for the Vedic widgets and alerts). */
    public Settings vedic() {
        Settings v = copy();
        if (!v.vedicAspects || v.zodiac != SIDEREAL) v.applyStyle(STYLE_VEDIC);
        return v;
    }

    // ---------- Vedic options ----------

    /** Houses in Vedic mode counted from the natal Moon, the Lagna, or both (the default). */
    public static final int BASIS_BOTH = 0, BASIS_MOON = 1, BASIS_LAGNA = 2;
    public int houseBasis = BASIS_BOTH;
    /** Vedha: a good-house transit blocked by a planet in its vedha house shows grey. */
    public boolean vedha = true;
    /** The daily window: South Indian (Rahu Kaal) or North Indian (Abhijit muhurta and Choghadiya). */
    public static final int WINDOW_SOUTH = 0, WINDOW_NORTH = 1;
    public int dailyWindow = WINDOW_SOUTH;
    /** Vedic status-bar icon: the Hora's glyph ("RK" during Rahu Kaal), or today's tara. */
    public boolean vedicStatus = true;
    public boolean statusTara = false;
    /** Vedic alerts. Eclipses use notifEclipses. */
    public boolean vDasha = true, vSadeSati = true, vSlowSign = true, vChandrashtama = true;
    public boolean vRahuKaal = false, vNakshatra = false, vMorning = false;

    /** How much to notify, as picked in the setup and in Simple settings. */
    public static final int NOTIFY_QUIET = 0, NOTIFY_BALANCED = 1, NOTIFY_NONE = 2, NOTIFY_CUSTOM = 3;

    public void applyNotifyLevel(int level) {
        if (level == NOTIFY_CUSTOM) return;
        enabled = level != NOTIFY_NONE;
        if (level == NOTIFY_NONE) return;                  // keep the rest for when they turn it back on
        notifyOrb = level == NOTIFY_QUIET ? 2 : 0;         // quiet: within ½ the orb
        notifLunations = level == NOTIFY_BALANCED;
        notifSlowIngress = level == NOTIFY_BALANCED;
        notifStations = true;
        notifEclipses = true;
        quietAlerts = level == NOTIFY_QUIET;
        notifQuarters = notifFastIngress = notifMoonIngress = notifVoid = notifHour = false;
    }

    /** Which level the current notification settings match, or NOTIFY_CUSTOM if changed in Advanced. */
    public int notifyLevel() {
        if (!enabled) return NOTIFY_NONE;
        boolean frequentOff = !notifQuarters && !notifFastIngress && !notifMoonIngress && !notifVoid && !notifHour;
        if (frequentOff && notifStations && notifEclipses) {
            if (notifyOrb == 2 && !notifLunations && !notifSlowIngress && quietAlerts) return NOTIFY_QUIET;
            if (notifyOrb == 0 && notifLunations && notifSlowIngress && !quietAlerts) return NOTIFY_BALANCED;
        }
        return NOTIFY_CUSTOM;
    }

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
    /**
     * Quiet alerts: only exact aspects from Mars and slower planets make a sound. New aspects
     * and the Sun's, Mercury's, Venus's and the Moon's exact moments still show, silently.
     * Part of the Quiet preset.
     */
    public boolean quietAlerts = false;
    public boolean vocModern = true;         // void of course counts Uranus–Pluto too
    /** The home-screen widget shows the planetary hour next to a live clock (needs a location). */
    public boolean widgetHour = true;
    /** The widget's clock glows on angel numbers (1:11, 2:22 …), when the phone allows on-the-minute alarms. */
    public boolean widgetAngel = true;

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
        String z0 = zodiac == SIDEREAL
                ? "Sidereal (" + Ephemeris.AYANAMSA_NAMES[ayanamsa].replaceAll(" \\(.*\\)", "") + ")" : "Tropical";
        String z = z0 + (vedicAspects ? " · Vedic aspects" : "");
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

    /**
     * Recomputes birthUtcMillis from the local date/time and zone, with that date's offset and daylight
     * saving, and local mean time at the birthplace before standard time. Throws on a bad zone id.
     */
    public BirthZone.Result birthZone() {
        return BirthZone.resolve(year, month, day, hour, minute, zoneId, longitude);
    }

    public void recomputeUtc() {
        birthUtcMillis = BirthZone.resolve(year, month, day, hour, minute, zoneId, longitude).utc;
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
        s.outerPlanets = p.getBoolean("outers", true);
        if (p.contains("vedicAspects")) {
            s.vedicAspects = p.getBoolean("vedicAspects", false);
        } else if (s.zodiac == SIDEREAL && s.ayanamsa == 0 && s.houseSystem == Ephemeris.WHOLE_SIGN) {
            // Before 0.40 the Vedic preset only changed the zodiac and houses, so it still used Western
            // aspects, Chiron and the outer planets. People on it get the real Vedic set now.
            s.vedicAspects = true;
            s.includeChiron = false;
            s.outerPlanets = false;
            s.minorAspects = false;
            s.migratedToVedic = true;
        }
        s.notifyOrb = p.getInt("notifyOrb", 0);
        s.decans = p.getInt("decans", Ephemeris.DECANS_OFF);
        s.groupBy = p.getInt("groupBy", GROUP_NATAL);
        s.chartGrid = p.getBoolean("chartGrid", false);
        s.timeUnknown = p.getBoolean("timeUnknown", false);
        s.advanced = p.getBoolean("advanced", false);
        s.showNames = p.getBoolean("showNames", true);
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
        // Before 0.30 Quiet had no setting of its own: people already on the Quiet preset get it on.
        s.quietAlerts = p.contains("quietAlerts") ? p.getBoolean("quietAlerts", false)
                : s.notifyOrb == 2 && !s.notifLunations && !s.notifSlowIngress;
        s.widgetHour = p.getBoolean("widgetHour", true);
        s.widgetAngel = p.getBoolean("widgetAngel", true);
        s.hereLat = Double.longBitsToDouble(p.getLong("hereLat", Double.doubleToLongBits(Double.NaN)));
        s.hereLon = Double.longBitsToDouble(p.getLong("hereLon", Double.doubleToLongBits(Double.NaN)));
        s.herePlace = p.getString("herePlace", "");
        s.westHouse = p.getInt("westHouse", Ephemeris.PLACIDUS);
        s.westChiron = p.getBoolean("westChiron", true);
        s.westOuter = p.getBoolean("westOuter", true);
        s.westMinor = p.getBoolean("westMinor", false);
        s.houseBasis = p.getInt("houseBasis", BASIS_BOTH);
        s.vedha = p.getBoolean("vedha", true);
        s.dailyWindow = p.getInt("dailyWindow", WINDOW_SOUTH);
        s.vedicStatus = p.getBoolean("vedicStatus", true);
        s.statusTara = p.getBoolean("statusTara", false);
        s.vDasha = p.getBoolean("vDasha", true);
        s.vSadeSati = p.getBoolean("vSadeSati", true);
        s.vSlowSign = p.getBoolean("vSlowSign", true);
        s.vChandrashtama = p.getBoolean("vChandrashtama", true);
        s.vRahuKaal = p.getBoolean("vRahuKaal", false);
        s.vNakshatra = p.getBoolean("vNakshatra", false);
        s.vMorning = p.getBoolean("vMorning", false);
        s.hdActive = p.getBoolean("hdActive", false);
        s.hdSetUp = p.getBoolean("hdSetUp", false);
        s.hdChannel = p.getBoolean("hdChannel", true);
        s.hdSunGate = p.getBoolean("hdSunGate", true);
        s.hdCenters = p.getBoolean("hdCenters", true);
        s.hdMoonChannel = p.getBoolean("hdMoonChannel", false);
        s.hdMoonGate = p.getBoolean("hdMoonGate", false);
        s.hdStatus = p.getBoolean("hdStatus", true);
        s.hdSample = p.getInt("hdSample", -1);
        s.hdDecisionStart = p.getLong("hdDecisionStart", 0);
        s.hdDecisionDone = p.getBoolean("hdDecisionDone", true);
        s.hdSteadyDays = p.getBoolean("hdSteadyDays", false);
        s.baziActive = p.getBoolean("baziActive", false);
        s.baziSetUp = p.getBoolean("baziSetUp", false);
        s.bzDay23 = p.getBoolean("bzDay23", true);
        s.bzClash = p.getBoolean("bzClash", true);
        s.bzTerm = p.getBoolean("bzTerm", true);
        s.bzYear = p.getBoolean("bzYear", true);
        s.bzLuck = p.getBoolean("bzLuck", true);
        s.bzCombine = p.getBoolean("bzCombine", false);
        s.bzStemCombine = p.getBoolean("bzStemCombine", false);
        s.bzStemClash = p.getBoolean("bzStemClash", false);
        s.hdColors = p.getBoolean("hdColors", false);
        s.bzHour = p.getBoolean("bzHour", false);
        s.bzTongShu = p.getBoolean("bzTongShu", false);
        s.bzStatus = p.getBoolean("bzStatus", true);
        s.bzStyle = p.getInt("bzStyle", Bazi.STYLE_ENGLISH);
        s.bzSex = p.getInt("bzSex", -1);
        s.profectionLine = p.getBoolean("profectionLine", false);
        s.progressionAlerts = p.getBoolean("progressionAlerts", false);
        s.detailedExplanations = p.getBoolean("detailedExplanations", false);
        s.plainLabels = p.getBoolean("plainLabels", false);
        s.numActive = p.getBoolean("numActive", false);
        s.numFromBirthday = p.getBoolean("numFromBirthday", false);
        s.numMonthAlert = p.getBoolean("numMonthAlert", true);
        s.numYearAlert = p.getBoolean("numYearAlert", true);
        s.numStatus = p.getBoolean("numStatus", true);
        s.gkActive = p.getBoolean("gkActive", false);
        s.dmActive = p.getBoolean("dmActive", false);
        s.dmHitAlert = p.getBoolean("dmHitAlert", true);
        s.dmStatus = p.getBoolean("dmStatus", true);
        s.gkProfileSun = p.getBoolean("gkProfileSun", true);
        s.gkSunKey = p.getBoolean("gkSunKey", false);
        s.gkStatus = p.getBoolean("gkStatus", true);
        if (s.migratedToVedic) {
            s.save(c);
            Notifier.startQuietly(c);   // the new set of aspects shows once without sounds
        }
        return s;
    }

    /** Set by load when an older Vedic setup was just moved to Vedic aspects (save it and start quietly). */
    public transient boolean migratedToVedic;

    /** The Plain labels switch, read on its own (the widgets ask for it while they draw). */
    public static boolean plainLabels(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("plainLabels", false);
    }

    /** Remembers the widget's planetary-hour switch right away (it isn't part of the Save form). */
    public static void saveWidgetHour(Context c, boolean on) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("widgetHour", on).apply();
    }

    /** Remembers the widget's angel-number glow switch right away (it isn't part of the Save form). */
    public static void saveWidgetAngel(Context c, boolean on) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("widgetAngel", on).apply();
    }

    /** Remembers Simple or Advanced right away, without saving anything else that's being edited. */
    public static void saveAdvanced(Context c, boolean on) {
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("advanced", on).apply();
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
                .putBoolean("vedicAspects", vedicAspects)
                .putBoolean("outers", outerPlanets)
                .putInt("notifyOrb", notifyOrb)
                .putInt("decans", decans)
                .putInt("groupBy", groupBy)
                .putBoolean("chartGrid", chartGrid)
                .putBoolean("timeUnknown", timeUnknown)
                .putBoolean("advanced", advanced)
                .putBoolean("showNames", showNames)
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
                .putBoolean("quietAlerts", quietAlerts)
                .putBoolean("widgetHour", widgetHour)
                .putBoolean("widgetAngel", widgetAngel)
                .putLong("hereLat", Double.doubleToLongBits(hereLat))
                .putLong("hereLon", Double.doubleToLongBits(hereLon))
                .putString("herePlace", herePlace)
                .putInt("westHouse", westHouse)
                .putBoolean("westChiron", westChiron)
                .putBoolean("westOuter", westOuter)
                .putBoolean("westMinor", westMinor)
                .putInt("houseBasis", houseBasis)
                .putBoolean("vedha", vedha)
                .putInt("dailyWindow", dailyWindow)
                .putBoolean("vedicStatus", vedicStatus)
                .putBoolean("statusTara", statusTara)
                .putBoolean("vDasha", vDasha)
                .putBoolean("vSadeSati", vSadeSati)
                .putBoolean("vSlowSign", vSlowSign)
                .putBoolean("vChandrashtama", vChandrashtama)
                .putBoolean("vRahuKaal", vRahuKaal)
                .putBoolean("vNakshatra", vNakshatra)
                .putBoolean("vMorning", vMorning)
                .putBoolean("hdActive", hdActive)
                .putBoolean("hdSetUp", hdSetUp)
                .putBoolean("hdChannel", hdChannel)
                .putBoolean("hdSunGate", hdSunGate)
                .putBoolean("hdCenters", hdCenters)
                .putBoolean("hdMoonChannel", hdMoonChannel)
                .putBoolean("hdMoonGate", hdMoonGate)
                .putBoolean("hdStatus", hdStatus)
                .putInt("hdSample", hdSample)
                .putLong("hdDecisionStart", hdDecisionStart)
                .putBoolean("hdDecisionDone", hdDecisionDone)
                .putBoolean("hdSteadyDays", hdSteadyDays)
                .putBoolean("baziActive", baziActive)
                .putBoolean("baziSetUp", baziSetUp)
                .putBoolean("bzDay23", bzDay23)
                .putBoolean("bzClash", bzClash)
                .putBoolean("bzTerm", bzTerm)
                .putBoolean("bzYear", bzYear)
                .putBoolean("bzLuck", bzLuck)
                .putBoolean("bzCombine", bzCombine)
                .putBoolean("bzStemCombine", bzStemCombine)
                .putBoolean("bzStemClash", bzStemClash)
                .putBoolean("hdColors", hdColors)
                .putBoolean("bzHour", bzHour)
                .putBoolean("bzTongShu", bzTongShu)
                .putBoolean("bzStatus", bzStatus)
                .putInt("bzStyle", bzStyle)
                .putInt("bzSex", bzSex)
                .putBoolean("profectionLine", profectionLine)
                .putBoolean("progressionAlerts", progressionAlerts)
                .putBoolean("detailedExplanations", detailedExplanations)
                .putBoolean("plainLabels", plainLabels)
                .putBoolean("numActive", numActive)
                .putBoolean("numFromBirthday", numFromBirthday)
                .putBoolean("numMonthAlert", numMonthAlert)
                .putBoolean("numYearAlert", numYearAlert)
                .putBoolean("numStatus", numStatus)
                .putBoolean("gkActive", gkActive)
                .putBoolean("dmActive", dmActive)
                .putBoolean("dmHitAlert", dmHitAlert)
                .putBoolean("dmStatus", dmStatus)
                .putBoolean("gkProfileSun", gkProfileSun)
                .putBoolean("gkSunKey", gkSunKey)
                .putBoolean("gkStatus", gkStatus)
                .apply();
    }

    /** The natal final dispositor by traditional rulers (for Western mode's soft gold), or -1. */
    int finalDispositor() { return hasBirth() ? Dispositor.finalAt(birthUtcMillis) : -1; }
}
