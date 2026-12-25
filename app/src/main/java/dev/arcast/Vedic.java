package dev.arcast;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Vedic (Jyotish) calculations: the Panchang (tithi, nakshatra, yoga, karana, vara), tara and
 * Chandra bala, gochara (transits counted from the natal Moon and the Lagna) with vedha, the
 * Ashtakavarga bindus, the Vimshottari dasha, and the daily windows (Rahu Kaal, Abhijit,
 * Choghadiya). All longitudes here are sidereal. No Android code, so it can be unit tested.
 */
public final class Vedic {
    private Vedic() {}

    static final long MIN = 60_000L, HOUR = 3_600_000L, DAY = 86_400_000L;
    /** Vimshottari uses the 365.25-day year. */
    static final double YEAR = 365.25 * DAY;
    public static final double NAK = 360.0 / 27.0;

    /** The nine grahas, in the order the app lists them. Ephemeris.NODE is Rahu. */
    public static final int[] GRAHAS = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN, Ephemeris.NODE, Ephemeris.KETU};

    static double rev(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }

    /** House of a sign counted from another, 1–12 (whole signs, the sign itself is the 1st). */
    public static int house(int fromSign, int sign) { return ((sign - fromSign) % 12 + 12) % 12 + 1; }

    public static String name(int body) {
        if (body == Ephemeris.NODE) return "Rahu";
        if (body == Ephemeris.KETU) return "Ketu";
        return Ephemeris.NAMES[body];
    }

    public static String glyph(int body) { return Ephemeris.GLYPHS[body]; }

    // ---------- tithi ----------

    public static final String[] TITHI_NAMES = {"Pratipada", "Dwitiya", "Tritiya", "Chaturthi", "Panchami",
            "Shashthi", "Saptami", "Ashtami", "Navami", "Dashami", "Ekadashi", "Dwadashi", "Trayodashi",
            "Chaturdashi", "Purnima"};

    /** Tithi 1–30 from the Moon–Sun gap: 1–15 Shukla (waxing), 16–30 Krishna (waning). */
    public static int tithi(double sun, double moon) { return (int) (rev(moon - sun) / 12.0) % 30 + 1; }

    public static String tithiName(int t) {
        if (t == 30) return "Amavasya";
        if (t == 15) return "Purnima";
        return TITHI_NAMES[(t - 1) % 15];
    }

    public static String paksha(int t) { return t <= 15 ? "Shukla" : "Krishna"; }

    /** Rikta ("empty") tithis, 4th, 9th and 14th of each half, and the new Moon: avoided for new starts. */
    public static boolean tithiAvoided(int t) {
        int k = (t - 1) % 15 + 1;
        return t == 30 || k == 4 || k == 9 || k == 14;
    }

    // ---------- yoga ----------

    public static final String[] YOGAS = {"Vishkambha", "Priti", "Ayushman", "Saubhagya", "Shobhana",
            "Atiganda", "Sukarma", "Dhriti", "Shula", "Ganda", "Vriddhi", "Dhruva", "Vyaghata", "Harshana",
            "Vajra", "Siddhi", "Vyatipata", "Variyana", "Parigha", "Shiva", "Siddha", "Sadhya", "Shubha",
            "Shukla", "Brahma", "Indra", "Vaidhriti"};

    /** Yoga 1–27 from the sum of the sidereal Sun and Moon. */
    public static int yoga(double sun, double moon) { return (int) (rev(sun + moon) / NAK) % 27 + 1; }

    private static final int[] AVOIDED_YOGAS = {1, 6, 9, 10, 13, 15, 17, 19, 27};

    public static boolean yogaAvoided(int y) {
        for (int a : AVOIDED_YOGAS) if (a == y) return true;
        return false;
    }

    // ---------- karana ----------

    private static final String[] MOVABLE_KARANAS = {"Bava", "Balava", "Kaulava", "Taitila", "Garaja",
            "Vanija", "Vishti"};

    /** Karana 1–60: half-tithis of 6°. */
    public static int karana(double sun, double moon) { return (int) (rev(moon - sun) / 6.0) % 60 + 1; }

    public static String karanaName(int k) {
        if (k == 1) return "Kimstughna";
        if (k == 58) return "Shakuni";
        if (k == 59) return "Chatushpada";
        if (k == 60) return "Naga";
        return MOVABLE_KARANAS[(k - 2) % 7];
    }

    /** Vishti (Bhadra) is the karana avoided for new starts. */
    public static boolean karanaAvoided(int k) { return k >= 2 && k <= 57 && (k - 2) % 7 == 6; }

    // ---------- nakshatra and tara ----------

    /** Nakshatra 0–26 of a sidereal longitude. */
    public static int nakshatra(double lon) { return (int) (rev(lon) / NAK) % 27; }

    public static int pada(double lon) {
        double l = rev(lon);
        return Math.min(4, (int) ((l - nakshatra(l) * NAK) / (NAK / 4)) + 1);
    }

    /** Vimshottari lords in order, from Ashwini: Ketu, Venus, Sun, Moon, Mars, Rahu, Jupiter, Saturn, Mercury. */
    public static final int[] DASHA_LORDS = {Ephemeris.KETU, Ephemeris.VENUS, Ephemeris.SUN, Ephemeris.MOON,
            Ephemeris.MARS, Ephemeris.NODE, Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.MERCURY};
    public static final int[] DASHA_YEARS = {7, 20, 6, 10, 7, 18, 16, 19, 17};

    public static int nakshatraLord(int nak) { return DASHA_LORDS[nak % 9]; }

    public static final String[] TARAS = {"Janma", "Sampat", "Vipat", "Kshema", "Pratyari", "Sadhaka",
            "Vadha", "Mitra", "Parama Mitra"};

    /** Tara 1–9: today's nakshatra counted from the birth nakshatra, in groups of nine. */
    public static int tara(int birthNak, int todayNak) { return ((todayNak - birthNak + 27) % 27) % 9 + 1; }

    /** Vipat, Pratyari and Vadha are the hard taras. */
    public static boolean taraBad(int t) { return t == 3 || t == 5 || t == 7; }

    /** Chandra bala: today's Moon sign counted from the natal Moon sign. Good in 1, 3, 6, 7, 10, 11. */
    public static boolean chandraBalaGood(int house) {
        return house == 1 || house == 3 || house == 6 || house == 7 || house == 10 || house == 11;
    }

    // ---------- gochara: good houses from the Moon, and vedha ----------

    /** Good houses from the natal Moon for each transiting graha. Rahu and Ketu go like Saturn. */
    public static int[] goodHouses(int body) {
        switch (body) {
            case Ephemeris.SUN: return new int[]{3, 6, 10, 11};
            case Ephemeris.MOON: return new int[]{1, 3, 6, 7, 10, 11};
            case Ephemeris.MARS: return new int[]{3, 6, 11};
            case Ephemeris.MERCURY: return new int[]{2, 4, 6, 8, 10, 11};
            case Ephemeris.JUPITER: return new int[]{2, 5, 7, 9, 11};
            case Ephemeris.VENUS: return new int[]{1, 2, 3, 4, 5, 8, 9, 11, 12};
            default: return new int[]{3, 6, 11};   // Saturn, Rahu, Ketu
        }
    }

    public static boolean good(int body, int house) {
        for (int h : goodHouses(body)) if (h == house) return true;
        return false;
    }

    /** Vedha pairs {good house, vedha house} for each transiting graha. Rahu and Ketu go like Saturn. */
    static int[][] vedhaPairs(int body) {
        switch (body) {
            case Ephemeris.SUN: return new int[][]{{3, 9}, {6, 12}, {10, 4}, {11, 5}};
            case Ephemeris.MOON: return new int[][]{{1, 5}, {3, 9}, {6, 12}, {7, 2}, {10, 4}, {11, 8}};
            case Ephemeris.MARS: return new int[][]{{3, 12}, {6, 9}, {11, 5}};
            case Ephemeris.MERCURY: return new int[][]{{2, 5}, {4, 3}, {6, 9}, {8, 1}, {10, 8}, {11, 12}};
            case Ephemeris.JUPITER: return new int[][]{{2, 12}, {5, 4}, {7, 3}, {9, 10}, {11, 8}};
            case Ephemeris.VENUS: return new int[][]{{1, 8}, {2, 7}, {3, 1}, {4, 10}, {5, 9}, {8, 5}, {9, 11},
                    {11, 6}, {12, 3}};
            default: return new int[][]{{3, 12}, {6, 9}, {11, 5}};
        }
    }

    /** The vedha house for a graha in a good house, or 0. */
    public static int vedhaHouse(int body, int goodHouse) {
        for (int[] p : vedhaPairs(body)) if (p[0] == goodHouse) return p[1];
        return 0;
    }

    /** The Sun and Saturn don't block each other, nor do the Moon and Mercury. */
    public static boolean vedhaExempt(int a, int b) {
        return (a == Ephemeris.SUN && b == Ephemeris.SATURN) || (a == Ephemeris.SATURN && b == Ephemeris.SUN)
                || (a == Ephemeris.MOON && b == Ephemeris.MERCURY) || (a == Ephemeris.MERCURY && b == Ephemeris.MOON);
    }

    /** What blocks a graha: who and from which house (from the Moon). */
    public static final class Block {
        public int by = -1, house;
        /** Vipareeta vedha: a weak-house transit that is itself blocked (its bad results held back). */
        public boolean vipareeta;
    }

    /**
     * Vedha for one graha, given every graha's house from the natal Moon (index = body, 0 = not in
     * play). A good-house transit is blocked by a graha in its vedha house; a weak-house transit
     * that is the vedha house of one of its good houses is blocked (vipareeta) by a graha there.
     */
    public static Block vedha(int body, int[] moonHouses) {
        int h = moonHouses[body];
        if (h <= 0) return null;
        if (good(body, h)) {
            int v = vedhaHouse(body, h);
            int by = occupant(body, v, moonHouses);
            if (by < 0) return null;
            Block b = new Block();
            b.by = by;
            b.house = v;
            return b;
        }
        for (int[] p : vedhaPairs(body)) {
            if (p[1] != h || good(body, h)) continue;
            int by = occupant(body, p[0], moonHouses);
            if (by < 0) continue;
            Block b = new Block();
            b.by = by;
            b.house = p[0];
            b.vipareeta = true;
            return b;
        }
        return null;
    }

    private static int occupant(int body, int house, int[] moonHouses) {
        if (house <= 0) return -1;
        for (int g : GRAHAS) {
            if (g == body || moonHouses[g] != house || vedhaExempt(body, g)) continue;
            return g;
        }
        return -1;
    }

    // ---------- Ashtakavarga ----------

    /** BAV rows are Sun, Moon, Mars, Mercury, Jupiter, Venus, Saturn; sources the same, then the Lagna. */
    static final int[] BAV_BODIES = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN};
    static final int[][][] BAV = {
            {{1, 2, 4, 7, 8, 9, 10, 11}, {3, 6, 10, 11}, {1, 2, 4, 7, 8, 9, 10, 11}, {3, 5, 6, 9, 10, 11, 12},
                    {5, 6, 9, 11}, {6, 7, 12}, {1, 2, 4, 7, 8, 9, 10, 11}, {3, 4, 6, 10, 11, 12}},
            {{3, 6, 7, 8, 10, 11}, {1, 3, 6, 7, 10, 11}, {2, 3, 5, 6, 9, 10, 11}, {1, 3, 4, 5, 7, 8, 10, 11},
                    {1, 4, 7, 8, 10, 11, 12}, {3, 4, 5, 7, 9, 10, 11}, {3, 5, 6, 11}, {3, 6, 10, 11}},
            {{3, 5, 6, 10, 11}, {3, 6, 11}, {1, 2, 4, 7, 8, 10, 11}, {3, 5, 6, 11}, {6, 10, 11, 12},
                    {6, 8, 11, 12}, {1, 4, 7, 8, 9, 10, 11}, {1, 3, 6, 10, 11}},
            {{5, 6, 9, 11, 12}, {2, 4, 6, 8, 10, 11}, {1, 2, 4, 7, 8, 9, 10, 11}, {1, 3, 5, 6, 9, 10, 11, 12},
                    {6, 8, 11, 12}, {1, 2, 3, 4, 5, 8, 9, 11}, {1, 2, 4, 7, 8, 9, 10, 11}, {1, 2, 4, 6, 8, 10, 11}},
            {{1, 2, 3, 4, 7, 8, 9, 10, 11}, {2, 5, 7, 9, 11}, {1, 2, 4, 7, 8, 10, 11}, {1, 2, 4, 5, 6, 9, 10, 11},
                    {1, 2, 3, 4, 7, 8, 10, 11}, {2, 5, 6, 9, 10, 11}, {3, 5, 6, 12}, {1, 2, 4, 5, 6, 7, 9, 10, 11}},
            {{8, 11, 12}, {1, 2, 3, 4, 5, 8, 9, 11, 12}, {3, 5, 6, 9, 11, 12}, {3, 5, 6, 9, 11},
                    {5, 8, 9, 10, 11}, {1, 2, 3, 4, 5, 8, 9, 10, 11}, {3, 4, 5, 8, 9, 10, 11}, {1, 2, 3, 4, 5, 8, 9, 11}},
            {{1, 2, 4, 7, 8, 10, 11}, {3, 6, 11}, {3, 5, 6, 10, 11, 12}, {6, 8, 9, 10, 11, 12}, {5, 6, 11, 12},
                    {6, 11, 12}, {3, 5, 6, 11}, {1, 3, 4, 6, 10, 11}},
    };

    /** Row of the BAV table for a body, or -1 (Rahu and Ketu have none). */
    static int bavRow(int body) {
        for (int i = 0; i < BAV_BODIES.length; i++) if (BAV_BODIES[i] == body) return i;
        return -1;
    }

    /**
     * Bindus (0–8) a graha gets in a sign, from the natal signs of Sun, Moon, Mars, Mercury,
     * Jupiter, Venus, Saturn and the Lagna (in that order). -1 for Rahu and Ketu.
     */
    public static int bindus(int body, int sign, int[] natalSigns) {
        int row = bavRow(body);
        if (row < 0) return -1;
        int n = 0;
        for (int src = 0; src < 8; src++) {
            int h = house(natalSigns[src], sign);
            for (int x : BAV[row][src]) if (x == h) { n++; break; }
        }
        return n;
    }

    /** Natal signs in BAV source order, or null without a Lagna. */
    public static int[] bavSources(double[] natal) {
        if (Double.isNaN(natal[Ephemeris.ASC])) return null;
        int[] s = new int[8];
        for (int i = 0; i < 7; i++) s[i] = Ephemeris.signOf(natal[BAV_BODIES[i]]);
        s[7] = Ephemeris.signOf(natal[Ephemeris.ASC]);
        return s;
    }

    // ---------- Vimshottari dasha ----------

    public static final class Dasha {
        public int md, ad;          // body indices (NODE = Rahu)
        public long mdStart, mdEnd, adStart, adEnd;
    }

    private static int lordIndex(int body) {
        for (int i = 0; i < 9; i++) if (DASHA_LORDS[i] == body) return i;
        return -1;
    }

    /** The maha and antar dasha running at time t, from the natal Moon's sidereal longitude. */
    public static Dasha dasha(double natalMoon, long birth, long t) {
        double l = rev(natalMoon);
        int nak = nakshatra(l);
        int li = nak % 9;
        double passed = (l - nak * NAK) / NAK;
        double start = birth - passed * DASHA_YEARS[li] * YEAR;
        while (t >= start + DASHA_YEARS[li] * YEAR) {
            start += DASHA_YEARS[li] * YEAR;
            li = (li + 1) % 9;
        }
        while (t < start) {                 // before birth (not used, but keep it right)
            li = (li + 8) % 9;
            start -= DASHA_YEARS[li] * YEAR;
        }
        Dasha d = new Dasha();
        d.md = DASHA_LORDS[li];
        d.mdStart = Math.round(start);
        d.mdEnd = Math.round(start + DASHA_YEARS[li] * YEAR);
        double a = start;
        int aj = li;
        for (int k = 0; k < 9; k++) {
            double len = DASHA_YEARS[li] * DASHA_YEARS[aj] / 120.0 * YEAR;
            if (t < a + len || k == 8) {
                d.ad = DASHA_LORDS[aj];
                d.adStart = Math.round(a);
                d.adEnd = Math.round(a + len);
                break;
            }
            a += len;
            aj = (aj + 1) % 9;
        }
        return d;
    }

    static int dashaYears(int body) { return DASHA_YEARS[lordIndex(body)]; }

    // ---------- Sade Sati ----------

    public static final String[] SADE_SATI = {"", "rising", "peak", "setting"};

    /** Sade Sati phase from Saturn's house from the natal Moon: 1 rising (12th), 2 peak (1st), 3 setting (2nd), 0 none. */
    public static int sadeSati(int saturnHouseFromMoon) {
        switch (saturnHouseFromMoon) {
            case 12: return 1;
            case 1: return 2;
            case 2: return 3;
            default: return 0;
        }
    }

    // ---------- graha drishti ----------

    /** Houses a graha sees, counted from its own sign: the 7th for all, plus its special aspects. */
    public static int[] drishti(int body) {
        switch (body) {
            case Ephemeris.MARS: return new int[]{4, 7, 8};
            case Ephemeris.JUPITER: case Ephemeris.NODE: case Ephemeris.KETU: return new int[]{5, 7, 9};
            case Ephemeris.SATURN: return new int[]{3, 7, 10};
            default: return new int[]{7};
        }
    }

    // ---------- daily windows ----------

    /** Rahu Kaal's eighth of daylight by weekday (Sunday first). */
    static final int[] RAHU_PART = {8, 2, 7, 5, 6, 4, 3};

    /** Rahu Kaal {start, end} for a day's sunrise, sunset and weekday (0 = Sunday). */
    public static long[] rahuKaal(long sunrise, long sunset, int weekday) {
        double part = (sunset - sunrise) / 8.0;
        int k = RAHU_PART[weekday] - 1;
        return new long[]{Math.round(sunrise + k * part), Math.round(sunrise + (k + 1) * part)};
    }

    /** Abhijit muhurta: the 8th of the 15 daytime muhurtas, around local noon. */
    public static long[] abhijit(long sunrise, long sunset) {
        double m = (sunset - sunrise) / 15.0;
        return new long[]{Math.round(sunrise + 7 * m), Math.round(sunrise + 8 * m)};
    }

    public static final String[] CHOGHADIYA = {"Udveg", "Char", "Labh", "Amrit", "Kaal", "Shubh", "Rog"};
    // Day: the sequence above, starting by weekday; night: its own order
    private static final int[] DAY_FIRST = {0, 3, 6, 2, 5, 1, 4};           // index into CHOGHADIYA
    private static final int[] NIGHT_ORDER = {5, 3, 1, 6, 4, 2, 0};       // Shubh, Amrit, Char, Rog, Kaal, Labh, Udveg
    private static final int[] NIGHT_FIRST = {0, 2, 4, 6, 1, 3, 5};       // index into NIGHT_ORDER

    /** Choghadiya (index into CHOGHADIYA) for slot 0–7 of the day or night of a weekday. */
    public static int choghadiya(int weekday, boolean night, int slot) {
        if (!night) return (DAY_FIRST[weekday] + slot) % 7;
        return NIGHT_ORDER[(NIGHT_FIRST[weekday] + slot) % 7];
    }

    /** Udveg, Kaal and Rog are the Choghadiyas avoided. */
    public static boolean choghadiyaBad(int c) { return c == 0 || c == 4 || c == 6; }

    static int weekdayOf(int dayRuler) {
        for (int i = 0; i < 7; i++) if (Sky.DAY_RULERS[i] == dayRuler) return i;
        return 0;
    }

    public static final String[] VARAS = {"Ravivara", "Somavara", "Mangalavara", "Budhavara", "Guruvara",
            "Shukravara", "Shanivara"};

    // ---------- the Panchang for a moment ----------

    public static final class Panchang {
        public long now;
        public int tithi, nak, pada, yoga, karana;
        public long tithiEnd, nakEnd, yogaEnd, karanaEnd;
        public int moonSign;
        public double moonLon;
        /** Weekday 0 = Sunday, from sunrise where there's a location, else the calendar day. */
        public int weekday;
        public Sky.Hour hour;                   // null without a location
        /** No sunrise or sunset today (near the poles): the day times use 6 AM–6 PM local solar time. */
        public boolean fixedDay;
        public long sunrise, sunset, nextSunrise, nextSunset;  // nextSunset: 0 unless tomorrow's windows were found
        public long[] rahu, abhijit;            // today's, or tomorrow's once today's has passed
        public boolean rahuTomorrow, abhijitTomorrow;
        /** Today's Rahu Kaal once it has passed and rahu holds tomorrow's (null otherwise). */
        public long[] rahuToday;
        public int chog = -1;                   // the Choghadiya now
        public long chogEnd;
        public int tara = -1, chandraHouse = -1;
        public String ayanamsa = "";
    }

    /** Sidereal Sun and Moon. */
    static double[] sunMoon(long t, int ayanamsa) {
        double[] p = Ephemeris.positions(t);
        double ay = Ephemeris.ayanamsa(ayanamsa, t);
        return new double[]{rev(p[Ephemeris.SUN] - ay), rev(p[Ephemeris.MOON] - ay)};
    }

    interface Angle { double at(long t); }

    /**
     * When an increasing angle (degrees) next crosses a multiple of step after now, or 0 if not
     * within maxSpan.
     */
    static long nextBoundary(Angle f, double step, long now, long maxSpan) {
        double v = rev(f.at(now));
        double target = (Math.floor(v / step) + 1) * step;
        Sky.F g = t -> Sky.wrap(f.at(t) - target);
        long stepMs = HOUR;
        long a = now;
        for (long t = now + stepMs; t <= now + maxSpan; t += stepMs) {
            if (g.at(t) >= 0) return Sky.bisect(g, a, t);
            a = t;
        }
        return 0;
    }

    /**
     * The Panchang now. Natal Moon (sidereal) for tara and Chandra bala, or NaN. Location for the
     * vara, hora and daily windows, or NaN.
     */
    public static Panchang panchang(long now, int ayanamsa, double natalMoon, double lat, double lon) {
        Panchang p = new Panchang();
        p.now = now;
        double[] sm = sunMoon(now, ayanamsa);
        p.tithi = tithi(sm[0], sm[1]);
        p.karana = karana(sm[0], sm[1]);
        p.yoga = yoga(sm[0], sm[1]);
        p.nak = nakshatra(sm[1]);
        p.pada = pada(sm[1]);
        p.moonLon = sm[1];
        p.moonSign = Ephemeris.signOf(sm[1]);
        Angle gap = t -> { double[] x = sunMoon(t, ayanamsa); return x[1] - x[0]; };
        Angle moon = t -> sunMoon(t, ayanamsa)[1];
        Angle sum = t -> { double[] x = sunMoon(t, ayanamsa); return x[0] + x[1]; };
        p.tithiEnd = nextBoundary(gap, 12, now, 2 * DAY);
        p.karanaEnd = nextBoundary(gap, 6, now, 2 * DAY);
        p.nakEnd = nextBoundary(moon, NAK, now, 2 * DAY);
        p.yogaEnd = nextBoundary(sum, NAK, now, 2 * DAY);
        p.ayanamsa = Ephemeris.AYANAMSA_NAMES[ayanamsa].replaceAll(" \\(.*\\)", "");
        if (!Double.isNaN(natalMoon)) {
            p.tara = tara(nakshatra(natalMoon), p.nak);
            p.chandraHouse = house(Ephemeris.signOf(natalMoon), p.moonSign);
        }
        p.weekday = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).getDayOfWeek().getValue() % 7;
        if (Double.isNaN(lat) || Double.isNaN(lon)) return p;
        Sky.Hour h = Sky.planetaryHour(now, lat, lon);
        if (h == null) return p;
        p.hour = h;
        p.weekday = weekdayOf(h.dayRuler);
        p.sunrise = h.sunrise;
        p.sunset = h.sunset;
        List<Long> rises = Sky.sunEvents(lat, lon, h.sunset, h.sunset + 2 * DAY, true);
        p.fixedDay = h.fixed;
        p.nextSunrise = h.fixed ? h.sunrise + DAY : rises.isEmpty() ? h.sunset + 12 * HOUR : rises.get(0);
        p.rahu = rahuKaal(h.sunrise, h.sunset, p.weekday);
        p.abhijit = abhijit(h.sunrise, h.sunset);
        // Once today's window has passed, show tomorrow's
        if (now >= p.rahu[1] || now >= p.abhijit[1]) {
            Sky.Hour next = Sky.planetaryHour(p.nextSunrise + MIN, lat, lon);
            if (next != null) {
                int wd = weekdayOf(next.dayRuler);
                p.nextSunset = next.sunset;
                if (now >= p.rahu[1]) {
                    p.rahuToday = p.rahu;
                    p.rahu = rahuKaal(next.sunrise, next.sunset, wd);
                    p.rahuTomorrow = true;
                }
                if (now >= p.abhijit[1]) { p.abhijit = abhijit(next.sunrise, next.sunset); p.abhijitTomorrow = true; }
            }
        }
        boolean night = now >= h.sunset;
        long from = night ? h.sunset : h.sunrise, to = night ? p.nextSunrise : h.sunset;
        double part = (to - from) / 8.0;
        int slot = (int) Math.min(7, Math.max(0, (now - from) / part));
        p.chog = choghadiya(p.weekday, night, slot);
        p.chogEnd = Math.round(from + (slot + 1) * part);
        return p;
    }

    // ---------- gochara for the nine grahas ----------

    public static final class Graha {
        public int body, sign, moonHouse = -1, lagnaHouse = -1, bindus = -1;
        public double lon;
        public boolean retro, moonGood, lagnaGood;
        public Block block;            // vedha, when it's on and something blocks it
        public long since, until;      // when it entered its sign and when it leaves (0 = not found)
        public boolean dashaLord;
        public List<Integer> sees = new ArrayList<>();   // natal points under its drishti
    }

    /** Sidereal positions of the nine grahas (index = body), using the settings' node. */
    static double[] grahaLons(Settings v, long t) {
        return TransitEngine.skyPoints(v, t);
    }

    /** When a graha entered its current sign and when it leaves it (searching back and ahead). */
    public static long[] signSpan(Settings v, int body, long now) {
        long step = body == Ephemeris.MOON ? 2 * HOUR
                : body == Ephemeris.SUN || body == Ephemeris.MERCURY || body == Ephemeris.VENUS
                || body == Ephemeris.MARS ? DAY : 3 * DAY;
        long span = body == Ephemeris.MOON ? 4 * DAY : 5L * 365 * DAY;
        int sign = Ephemeris.signOf(grahaLons(v, now)[body]);
        Sky.F f = t -> Ephemeris.signOf(grahaLons(v, t)[body]) == sign ? -1 : 1;
        long[] out = new long[2];
        long b = now;
        for (long t = now - step; t >= now - span; t -= step) {
            if (f.at(t) > 0) { out[0] = Sky.bisect(f, t, b); break; }
            b = t;
        }
        long a = now;
        for (long t = now + step; t <= now + span; t += step) {
            if (f.at(t) > 0) { out[1] = Sky.bisect(f, a, t); break; }
            a = t;
        }
        return out;
    }

    /**
     * The nine grahas now: houses from the natal Moon and Lagna (good or weak), vedha, bindus,
     * graha drishti onto natal points. v must be Vedic settings with birth data.
     */
    public static List<Graha> gochara(Settings v, long now, boolean withVedha, boolean withSpans, Dasha d) {
        double[] sky = grahaLons(v, now);
        double[] natal = TransitEngine.natalPoints(v);
        boolean[] retro = TransitEngine.retrograde(v, now);
        int moonSign = Ephemeris.signOf(natal[Ephemeris.MOON]);
        boolean lagna = !Double.isNaN(natal[Ephemeris.ASC]);
        int lagnaSign = lagna ? Ephemeris.signOf(natal[Ephemeris.ASC]) : -1;
        int[] bav = bavSources(natal);
        int[] moonHouses = new int[Ephemeris.BODIES];
        for (int g : GRAHAS) moonHouses[g] = house(moonSign, Ephemeris.signOf(sky[g]));
        List<Graha> out = new ArrayList<>();
        for (int g : GRAHAS) {
            Graha x = new Graha();
            x.body = g;
            x.lon = sky[g];
            x.sign = Ephemeris.signOf(sky[g]);
            x.retro = g == Ephemeris.NODE || g == Ephemeris.KETU ? !v.trueNode || retro[g] : retro[g];
            x.moonHouse = moonHouses[g];
            x.moonGood = good(g, x.moonHouse);
            if (lagna) {
                x.lagnaHouse = house(lagnaSign, x.sign);
                x.lagnaGood = good(g, x.lagnaHouse);
            }
            if (withVedha) x.block = vedha(g, moonHouses);
            if (bav != null) x.bindus = bindus(g, x.sign, bav);
            if (d != null) x.dashaLord = g == d.md || g == d.ad;
            for (int h : drishti(g)) {
                int seen = (x.sign + h - 1) % 12;
                for (int n : NATAL_POINTS) {
                    if (!Double.isNaN(natal[n]) && Ephemeris.signOf(natal[n]) == seen) x.sees.add(n);
                }
            }
            if (withSpans) {
                long[] span = signSpan(v, g, now);
                x.since = span[0];
                x.until = span[1];
            }
            out.add(x);
        }
        return out;
    }

    /** Natal points graha drishti can fall on: the nine grahas and the Lagna. */
    static final int[] NATAL_POINTS = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN, Ephemeris.NODE, Ephemeris.KETU, Ephemeris.ASC};

    /** Short name for a natal point: "Lagna" for the Ascendant. */
    public static String pointName(int body) {
        return body == Ephemeris.ASC ? "Lagna" : name(body);
    }

    /** Glyph for a natal point: "L" for the Lagna. */
    public static String pointGlyph(int body) {
        return body == Ephemeris.ASC ? "L" : glyph(body);
    }
}
