package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Finds major aspects from transiting planets to natal points, and between planets in the sky. */
public final class TransitEngine {

    // Major aspects 0-4, minor aspects 5-8 (only when "minor aspects" is on, with half the orb),
    // Vedic aspects (graha drishti) 9-15. A negative angle is a one-way aspect: the moving planet
    // aspects the point that far ahead of it in the zodiac (Mars's 4th = 90° ahead, its 8th = 210°).
    public static final double[] ASPECT_ANGLES = {0, 60, 90, 120, 180, 30, 45, 135, 150,
            -60, -90, -120, 180, -210, -240, -270};
    public static final String[] ASPECT_NAMES = {"conjunct", "sextile", "square", "trine", "opposite",
            "semi-sextile", "semi-square", "sesquiquadrate", "quincunx",
            "3rd aspect", "4th aspect", "5th aspect", "7th aspect", "8th aspect", "9th aspect", "10th aspect"};
    /** Aspect names as nouns, for "gets a square from …". */
    public static final String[] ASPECT_NOUNS = {"conjunction", "sextile", "square", "trine", "opposition",
            "semi-sextile", "semi-square", "sesquiquadrate", "quincunx",
            "3rd aspect", "4th aspect", "5th aspect", "7th aspect", "8th aspect", "9th aspect", "10th aspect"};
    public static final String[] ASPECT_GLYPHS = {"☌", "⚹", "□", "△", "☍", "⚺", "∠", "⚼", "⚻",
            "③", "④", "⑤", "⑦", "⑧", "⑨", "⑩"};
    public static final int FIRST_MINOR = 5;
    /** First of the Vedic aspects. */
    public static final int FIRST_VEDIC = 9;
    /** 0 = conjunction, 1 = soft, 2 = hard, 3 = minor hard, 4 = minor soft, 5 = quincunx */
    public static final int[] ASPECT_KIND = {0, 1, 2, 1, 2, 4, 3, 3, 5,
            2, 2, 1, 2, 2, 1, 2};

    public static final String[] ASPECT_LABELS = {"Conjunction", "Sextile", "Square", "Trine", "Opposition",
            "Semi-sextile", "Semi-square", "Sesquiquadrate", "Quincunx",
            "3rd aspect", "4th aspect", "5th aspect", "7th aspect", "8th aspect", "9th aspect", "10th aspect"};

    static final int V_3RD = 9, V_4TH = 10, V_5TH = 11, V_7TH = 12, V_8TH = 13, V_9TH = 14, V_10TH = 15;
    private static final int[] MAJOR = {0, 1, 2, 3, 4};
    private static final int[] MAJOR_MINOR = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final int[] V_ANY = {0, V_7TH};
    private static final int[] V_MARS = {0, V_7TH, V_4TH, V_8TH};
    private static final int[] V_JUPITER = {0, V_7TH, V_5TH, V_9TH};
    private static final int[] V_SATURN = {0, V_7TH, V_3RD, V_10TH};

    /**
     * The aspects a moving body can make. Western: the five majors (plus the minors when they're on).
     * Vedic: conjunction and the 7th for all; Mars adds the 4th and 8th, Jupiter and the nodes the
     * 5th and 9th, Saturn the 3rd and 10th.
     */
    public static int[] aspectsOf(Settings s, int body) {
        if (!s.vedicAspects) return s.minorAspects ? MAJOR_MINOR : MAJOR;
        switch (body) {
            case Ephemeris.MARS: return V_MARS;
            case Ephemeris.JUPITER: case Ephemeris.NODE: case Ephemeris.KETU: return V_JUPITER;
            case Ephemeris.SATURN: return V_SATURN;
            default: return V_ANY;
        }
    }

    /**
     * Whole-sign drishti: does a graha at {@code from} see the sign {@code to} is in, by this aspect?
     * The conjunction is its own sign, the 7th the sign opposite; a one-way aspect counts that many
     * signs ahead (Mars's 4th: three signs on).
     */
    public static boolean seesSign(double from, double to, int aspect) {
        double A = ASPECT_ANGLES[aspect];
        int ahead = (int) Math.round(Math.abs(A) / 30.0);
        return (Ephemeris.signOf(from) + ahead) % 12 == Ephemeris.signOf(to);
    }

    /** One-way aspect (a Vedic special aspect): only the moving planet casts it. */
    public static boolean oneWay(int aspect) { return ASPECT_ANGLES[aspect] < 0; }

    /** The orb allowed for an aspect: half for the Western minor aspects. */
    public static double allowed(int aspect, double limit) {
        return aspect >= FIRST_MINOR && aspect < FIRST_VEDIC ? limit / 2 : limit;
    }

    public static final String RETRO = "℞";

    public static final class Transit implements Comparable<Transit> {
        /** transiting = moving planet; natal = natal point, or the second sky planet when sky is true. */
        public int transiting, natal, aspect;
        public boolean sky;          // true = aspect between two planets in the sky now
        public double orb;           // degrees from exact
        public boolean applying;
        public boolean retro;        // transiting planet is retrograde
        public boolean otherRetro;   // second planet is retrograde (natal planet: at birth; sky planet: now)
        public double transitLon, otherLon;
        public int houseA, houseB;   // natal houses (1-12) of the two points; 0 = unknown / not shown
        public double maxOrb;        // the orb allowed for this aspect (used for the notification orb)
        /** Vedic: counted by whole sign, so the orb can be wider than {@link #maxOrb}. */
        public boolean wholeSign;
        /** The moment this was worked out. */
        public long at;
        /** How fast the orb is changing, degrees a day: negative while applying. */
        public double orbRate;
        /**
         * The real exact moment, when it's close: the next one while applying (if it comes within
         * {@link #EXACT_AHEAD}), or the one just passed while it's still within the exact orb. -1 otherwise.
         */
        public long exactAt = -1;

        public String key() { return (sky ? "s" : "n") + transiting + "-" + aspect + "-" + natal; }

        /** e.g. "♄ Saturn ℞  □  natal ♂ Mars" */
        public String title() {
            String a = Ephemeris.GLYPHS[transiting] + " " + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "");
            String b = (sky ? "" : "natal ") + Ephemeris.GLYPHS[natal] + " " + Ephemeris.NAMES[natal]
                    + (otherRetro ? " " + RETRO : "");
            return a + "  " + ASPECT_GLYPHS[aspect] + "  " + b;
        }

        /** The aspect without the moving planet, for rows grouped under it: "□ square natal ♂ Mars ℞". */
        public String aspectTitle() {
            return ASPECT_GLYPHS[aspect] + "  " + ASPECT_NAMES[aspect] + " " + (sky ? "" : "natal ")
                    + Ephemeris.GLYPHS[natal] + " " + Ephemeris.NAMES[natal] + (otherRetro ? " " + RETRO : "");
        }

        /** Symbols only, for the notification title: "♄4♈ □ ♂11♑" (planet, house, sign, ℞ if retrograde). */
        public String symbolTitle(boolean withHouses) {
            return point(transiting, transitLon, houseA, retro, withHouses) + " " + ASPECT_GLYPHS[aspect]
                    + " " + point(natal, otherLon, houseB, otherRetro, withHouses);
        }

        /** The moving planet alone, e.g. "♄4♈" or "♃9♌℞". */
        /** The aspected point alone (natal point, or the other sky planet), e.g. "♂11♑". */
        public String otherPoint(boolean withHouses) {
            return point(natal, otherLon, houseB, otherRetro, withHouses);
        }

        /** One line for a natal point's grouped notification, e.g. "□ ♄4♈  Saturn square · applying". */
        public String lineFromMover(boolean withHouses) {
            return ASPECT_GLYPHS[aspect] + " " + point(transiting, transitLon, houseA, retro, withHouses) + "  "
                    + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "") + " " + ASPECT_NAMES[aspect] + " · "
                    + (isExact() ? "exact now" : applying ? "applying" : "separating")
                    + (sky ? " (in the sky)" : "");
        }

        /** The aspect seen from the aspected point, for rows grouped under it: "□  square from ♄ Saturn ℞". */
        public String fromMoverTitle() {
            return ASPECT_GLYPHS[aspect] + "  " + ASPECT_NAMES[aspect] + " from " + (sky ? "" : "transiting ")
                    + Ephemeris.GLYPHS[transiting] + " " + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "");
        }

        public String movingPoint(boolean withHouses) {
            return point(transiting, transitLon, houseA, retro, withHouses);
        }

        /** One line for a planet's grouped notification, e.g. "□ ♂11♑  square natal Mars · applying". */
        public String line(boolean withHouses) {
            return ASPECT_GLYPHS[aspect] + " " + point(natal, otherLon, houseB, otherRetro, withHouses) + "  "
                    + ASPECT_NAMES[aspect] + " " + (sky ? "" : "natal ") + Ephemeris.NAMES[natal]
                    + (otherRetro ? " " + RETRO : "") + " · "
                    + (isExact() ? "exact now" : applying ? "applying" : "separating")
                    + (sky ? " (in the sky)" : "");
        }

        static String point(int body, double lon, int house, boolean r, boolean withHouses) {
            return Ephemeris.GLYPHS[body] + (withHouses && house > 0 ? String.valueOf(house) : "")
                    + Ephemeris.SIGN_GLYPHS[Ephemeris.signOf(lon)] + (r ? RETRO : "");
        }

        /** In words, for the notification text: "Saturn ℞ square natal Mars · applying" */
        /**
         * The same sentence from the aspected point's side, for grouping by natal point:
         * "Natal Mars ℞ gets a square from Saturn · applying".
         */
        public String sentence(boolean natalFirst) {
            if (!natalFirst) return sentence();
            String who = (sky ? "" : "Natal ") + Ephemeris.NAMES[natal] + (otherRetro ? " " + RETRO : "");
            String noun = ASPECT_NOUNS[aspect];
            return who + " gets " + (noun.matches("^([aeiou]|8th).*") ? "an " : "a ") + noun + " from " + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "")
                    + " · " + (applying ? "applying" : "separating");
        }

        public String positions(boolean natalFirst) {
            if (!natalFirst) return positions();
            return (sky ? "" : "natal ") + Ephemeris.NAMES[natal] + (otherRetro ? " " + RETRO : "")
                    + " at " + Ephemeris.format(otherLon).trim() + " · "
                    + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "") + " at "
                    + Ephemeris.format(transitLon).trim();
        }

        /** Symbols only, aspected point first: "♂11♑ □ ♄4♈". */
        public String symbolTitle(boolean withHouses, boolean natalFirst) {
            if (!natalFirst) return symbolTitle(withHouses);
            return point(natal, otherLon, houseB, otherRetro, withHouses) + " " + ASPECT_GLYPHS[aspect]
                    + " " + point(transiting, transitLon, houseA, retro, withHouses);
        }

        public String sentence() {
            return Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "") + " " + ASPECT_NAMES[aspect] + " "
                    + (sky ? "" : "natal ") + Ephemeris.NAMES[natal] + (otherRetro ? " " + RETRO : "")
                    + " · " + (applying ? "applying" : "separating");
        }

        /** e.g. "Square · applying" (no orb – for notifications) */
        public String shortDetail() {
            return ASPECT_LABELS[aspect] + " · " + (applying ? "applying" : "separating");
        }

        /** e.g. "♄ in 10th house · natal ♂ in 4th house"; empty if houses are unknown. */
        public String houses() {
            if (houseA == 0) return "";
            String g1 = Ephemeris.GLYPHS[transiting];
            String out = g1 + " in " + Ephemeris.ordinal(houseA) + " house";
            if (houseB != 0) {
                out += " · " + (sky ? "" : "natal ") + Ephemeris.GLYPHS[natal]
                        + " in " + Ephemeris.ordinal(houseB) + " house";
            }
            return out;
        }

        /** e.g. "Square · orb 1°08′ · applying" */
        public String detail() {
            int deg = (int) orb;
            int min = (int) Math.round((orb - deg) * 60);
            if (min == 60) { min = 0; deg++; }
            if (wholeSign) return String.format(Locale.US, "%s · whole sign · %d°%02d′ from exact · %s",
                    ASPECT_LABELS[aspect], deg, min, applying ? "applying" : "separating");
            return String.format(Locale.US, "%s · orb %d°%02d′ · %s",
                    ASPECT_LABELS[aspect], deg, min, applying ? "applying" : "separating");
        }

        /** e.g. "Saturn ℞ at 12°03′ Pis · natal Mars at 4°10′ Cap" */
        public String positions() {
            return Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "") + " at "
                    + Ephemeris.format(transitLon).trim() + " · "
                    + (sky ? "" : "natal ") + Ephemeris.NAMES[natal] + (otherRetro ? " " + RETRO : "")
                    + " at " + Ephemeris.format(otherLon).trim();
        }

        /**
         * Exact from the moment the aspect perfects (or, if it stops short at a station, from its
         * closest approach) for as long as it stays within the exact orb. Never before: an aspect
         * still applying is only exact in the last {@link #EXACT_EARLY} before its exact moment,
         * which covers a wake-up alarm going off a little early.
         */
        public boolean isExact() {
            double th = exactThreshold(transiting);
            if (sky) th = Math.max(th, exactThreshold(natal));
            if (orb > th) return false;
            if (!applying) return true;
            return exactAt >= 0 && exactAt - at <= EXACT_EARLY;
        }

        @Override public int compareTo(Transit o) { return Double.compare(orb, o.orb); }
    }

    /** How far ahead the exact moment is worked out (and a check scheduled for it). */
    static final long EXACT_AHEAD = 2 * 86_400_000L;
    /** An applying aspect counts as exact this close to its exact moment. */
    static final long EXACT_EARLY = 2 * 60_000L;
    /** Half the time span over which the orb's rate of change is measured. */
    private static final long RATE_H = 3_600_000L;

    private TransitEngine() {}

    private static double norm(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }

    /** Sun..Node at a moment, in the chosen zodiac and with the chosen (mean/true) node. */
    public static double[] skyPoints(Settings s, long utcMillis) {
        // 14 slots, indexed like Ephemeris (ASC/MC slots unused here, Chiron last)
        double[] base = Ephemeris.positions(utcMillis);
        double[] p = new double[Ephemeris.BODIES];
        System.arraycopy(base, 0, p, 0, base.length);
        p[Ephemeris.ASC] = Double.NaN;
        p[Ephemeris.MC] = Double.NaN;
        p[Ephemeris.CHIRON] = s.includeChiron ? Ephemeris.chiron(utcMillis) : Double.NaN;
        if (s.trueNode) p[Ephemeris.NODE] = Ephemeris.trueNode(utcMillis);
        p[Ephemeris.KETU] = s.vedicAspects ? norm(p[Ephemeris.NODE] + 180) : Double.NaN;
        if (!s.outerPlanets) p[Ephemeris.URANUS] = p[Ephemeris.NEPTUNE] = p[Ephemeris.PLUTO] = Double.NaN;
        double ay = s.ayanamsaAt(utcMillis);
        if (ay != 0) for (int i = 0; i < p.length; i++) if (!Double.isNaN(p[i])) p[i] = norm(p[i] - ay);
        return p;
    }

    /**
     * Moving bodies to check: Sun to Saturn, Uranus to Pluto unless they're off, both lunar nodes
     * with Vedic aspects, and Chiron when it's on (Moon filtered by callers).
     */
    public static int[] movers(Settings s) {
        List<Integer> l = new ArrayList<>();
        for (int i = Ephemeris.SUN; i <= Ephemeris.SATURN; i++) l.add(i);
        if (s.outerPlanets) { l.add(Ephemeris.URANUS); l.add(Ephemeris.NEPTUNE); l.add(Ephemeris.PLUTO); }
        if (s.vedicAspects) { l.add(Ephemeris.NODE); l.add(Ephemeris.KETU); }
        if (s.includeChiron) l.add(Ephemeris.CHIRON);
        int[] out = new int[l.size()];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }

    /** Is this body on in these settings (Chiron, the outer planets and the South Node can be off)? */
    public static boolean uses(Settings s, int body) {
        if (body == Ephemeris.CHIRON) return s.includeChiron;
        if (body == Ephemeris.URANUS || body == Ephemeris.NEPTUNE || body == Ephemeris.PLUTO) return s.outerPlanets;
        if (body == Ephemeris.KETU) return s.vedicAspects;
        return true;
    }

    /** True for bodies that can go retrograde (not Sun, Moon, Ascendant or Midheaven). */
    public static boolean canRetro(int body) {
        return (body >= Ephemeris.MERCURY && body <= Ephemeris.PLUTO) || body == Ephemeris.CHIRON;
    }

    /** Natal house cusps in the chosen system and zodiac, or null without birth data and place. */
    public static double[] natalCusps(Settings s) {
        if (!s.hasBirth() || !s.hasHouses()) return null;
        return Ephemeris.houses(s.birthUtcMillis, s.latitude, s.longitude, s.houseSystem,
                s.ayanamsaAt(s.birthUtcMillis));
    }

    /** Natal points: 13 entries (Sun..Node, ASC, MC); ASC/MC are NaN if no location. */
    public static double[] natalPoints(Settings s) {
        double[] out = new double[Ephemeris.BODIES];
        double[] p = skyPoints(s, s.birthUtcMillis);
        System.arraycopy(p, 0, out, 0, p.length);
        if (s.hasHouses()) {
            double[] a = Ephemeris.angles(s.birthUtcMillis, s.latitude, s.longitude);
            double ay = s.ayanamsaAt(s.birthUtcMillis);
            out[Ephemeris.ASC] = norm(a[0] - ay);
            out[Ephemeris.MC] = norm(a[1] - ay);
        } else {
            out[Ephemeris.ASC] = Double.NaN;
            out[Ephemeris.MC] = Double.NaN;
        }
        // Vedic aspects fall on signs and planets; the Midheaven isn't one of the points they use.
        if (s.vedicAspects) out[Ephemeris.MC] = Double.NaN;
        return out;
    }

    static boolean isPersonal(int body) { return body <= Ephemeris.MARS; }

    static double separation(double a, double b) {
        double d = Math.abs(a - b) % 360.0;
        return d > 180 ? 360 - d : d;
    }

    /** Retrograde flags for Sun..Node at the given moment (Sun and Moon are never retrograde). */
    public static boolean[] retrograde(Settings s, long utcMillis) {
        double[] before = skyPoints(s, utcMillis - 12 * 3600_000L);
        double[] after = skyPoints(s, utcMillis + 12 * 3600_000L);
        boolean[] r = new boolean[Ephemeris.BODIES];
        for (int i = Ephemeris.MERCURY; i < Ephemeris.BODIES; i++) {
            if (i == Ephemeris.ASC || i == Ephemeris.MC || Double.isNaN(before[i]) || Double.isNaN(after[i])) continue;
            double d = ((after[i] - before[i]) % 360.0 + 540.0) % 360.0 - 180.0;
            r[i] = d < 0;
        }
        return r;
    }

    static double orbLimit(Settings s, int body) {
        double limit = isPersonal(body) ? s.orbPersonal : s.orbOuter;
        return body == Ephemeris.MOON ? Math.min(limit, 1.0) : limit;
    }

    public static List<Transit> find(Settings s, long nowUtc) {
        List<Transit> result = new ArrayList<>();
        double[] now = skyPoints(s, nowUtc);
        // Applying or separating comes from which way the orb is moving right now (positions an hour
        // either side). Comparing with a later orb instead gets it wrong near exact, when the planet
        // has passed exact by the later time.
        double[] before = skyPoints(s, nowUtc - RATE_H);
        double[] after = skyPoints(s, nowUtc + RATE_H);
        boolean[] retro = retrograde(s, nowUtc);
        boolean[] natalRetro = s.hasBirth() ? retrograde(s, s.birthUtcMillis) : new boolean[Ephemeris.BODIES];
        int[] movers = movers(s);
        double[] cusps = natalCusps(s);

        // Transiting planets to natal points
        if (s.aspectMode != Settings.MODE_SKY && s.hasBirth()) {
            double[] natal = natalPoints(s);
            for (int t : movers) {
                if (t == Ephemeris.MOON && !s.includeMoon) continue;
                if (Double.isNaN(now[t])) continue;
                double limit = orbLimit(s, t);
                for (int n = 0; n < natal.length; n++) {
                    if (Double.isNaN(natal[n])) continue;
                    double d = Sky.wrap(now[t] - natal[n]);
                    double dRate = Sky.wrap(after[t] - before[t]) * 86_400_000.0 / (2 * RATE_H);
                    for (int a : aspectsOf(s, t)) {
                        double orb = Sky.orbFn(d, ASPECT_ANGLES[a]);
                        double allowed = allowed(a, limit);
                        // Vedic: graha drishti falls on the whole sign, so any natal point in a sign the
                        // graha sees counts; the orb still measures how close it is (and drives the alerts).
                        if (s.vedicAspects ? seesSign(now[t], natal[n], a) : orb <= allowed) {
                            Transit tr = new Transit();
                            tr.wholeSign = s.vedicAspects;
                            tr.maxOrb = allowed;
                            tr.transiting = t;
                            tr.natal = n;
                            tr.aspect = a;
                            tr.orb = orb;
                            tr.retro = canRetro(t) && retro[t];
                            tr.otherRetro = canRetro(n) && natalRetro[n];
                            tr.transitLon = now[t];
                            tr.otherLon = natal[n];
                            timing(s, tr, nowUtc, d, dRate);
                            if (cusps != null) {
                                tr.houseA = Ephemeris.houseOf(now[t], cusps);
                                // the Ascendant and Midheaven are house cusps themselves
                                tr.houseB = n != Ephemeris.ASC && n != Ephemeris.MC ? Ephemeris.houseOf(natal[n], cusps) : 0;
                            }
                            result.add(tr);
                        }
                    }
                }
            }
        }

        // Planets in the sky aspecting each other
        if (s.aspectMode != Settings.MODE_NATAL) {
            for (int i1 = 0; i1 < movers.length; i1++) {
                int p1 = movers[i1];
                if (p1 == Ephemeris.MOON && !s.includeMoon) continue;
                if (Double.isNaN(now[p1])) continue;
                for (int i2 = i1 + 1; i2 < movers.length; i2++) {
                    int p2 = movers[i2];
                    if (p2 == Ephemeris.MOON && !s.includeMoon) continue;
                    if (Double.isNaN(now[p2])) continue;
                    if (p1 == Ephemeris.NODE && p2 == Ephemeris.KETU) continue;   // always opposite
                    double limit = Math.max(orbLimit(s, p1), orbLimit(s, p2));
                    if (p1 == Ephemeris.MOON || p2 == Ephemeris.MOON) limit = Math.min(limit, 1.0);
                    // Each way round: a two-way aspect once (p1 first), a one-way Vedic aspect from whichever casts it
                    for (int dir = 0; dir < 2; dir++) {
                        int x = dir == 0 ? p1 : p2, y = dir == 0 ? p2 : p1;
                        double d = Sky.wrap(now[x] - now[y]);
                        double dRate = Sky.wrap((after[x] - after[y]) - (before[x] - before[y]))
                                * 86_400_000.0 / (2 * RATE_H);
                        for (int a : aspectsOf(s, x)) {
                            if (dir == 1 && !oneWay(a)) continue;
                            double orb = Sky.orbFn(d, ASPECT_ANGLES[a]);
                            double allowed = allowed(a, limit);
                            if (s.vedicAspects ? !seesSign(now[x], now[y], a) : orb > allowed) continue;
                            Transit tr = new Transit();
                            tr.wholeSign = s.vedicAspects;
                            tr.maxOrb = allowed;
                            tr.sky = true;
                            tr.transiting = x;
                            tr.natal = y;
                            tr.aspect = a;
                            tr.orb = orb;
                            tr.retro = canRetro(x) && retro[x];
                            tr.otherRetro = canRetro(y) && retro[y];
                            tr.transitLon = now[x];
                            tr.otherLon = now[y];
                            timing(s, tr, nowUtc, d, dRate);
                            if (cusps != null) {
                                tr.houseA = Ephemeris.houseOf(now[x], cusps);
                                tr.houseB = Ephemeris.houseOf(now[y], cusps);
                            }
                            result.add(tr);
                        }
                    }
                }
            }
        }
        Collections.sort(result);
        return result;
    }

    /**
     * Fills in applying/separating and, when it's close, the exact moment. {@code d} is the signed
     * separation (moving point minus the other, −180..180] and {@code dRate} how fast it changes, in
     * degrees a day.
     */
    private static void timing(Settings s, Transit tr, long now, double d, double dRate) {
        double A = ASPECT_ANGLES[tr.aspect];
        tr.at = now;
        tr.orbRate = orbSlope(d, A) * dRate;
        tr.applying = tr.orbRate < 0;
        double speed = Math.abs(tr.orbRate);
        if (speed < 1e-9) return;
        long toExact = (long) (tr.orb / speed * 86_400_000.0);   // straight-line guess, refined below
        if (tr.applying) {
            if (toExact > EXACT_AHEAD) return;
            tr.exactAt = exactBetween(s, tr, now, now + toExact + toExact / 2 + 3_600_000L);
        } else if (tr.isExact()) {
            tr.exactAt = exactBetween(s, tr, now - toExact - toExact / 2 - 3_600_000L, now);
        }
    }

    /** d(orb)/d(separation): which way the orb moves when the signed separation grows. */
    static double orbSlope(double d, double A) {
        if (A < 0) return Math.signum(Sky.wrap(d - A));    // one-way aspect: like a conjunction with a point A ahead
        if (A == 0) return Math.signum(d);
        if (A == 180) return -Math.signum(d);
        return Math.signum(Math.abs(d) - A) * Math.signum(d);
    }

    /** The exact moment between a and b (to ~30 s), or -1 if the aspect doesn't perfect in between. */
    static long exactBetween(Settings s, Transit tr, long a, long b) {
        double A = ASPECT_ANGLES[tr.aspect];
        Sky.F g = x -> Sky.exactFn(signedSep(s, tr, x), A);
        double ga = g.at(a), gb = g.at(b);
        if ((ga < 0) == (gb < 0)) return -1;
        // a sign change far from the aspect is the separation wrapping round, not an exact moment
        if (Sky.orbFn(signedSep(s, tr, (a + b) / 2), A) > 10) return -1;
        return Sky.bisect(g, a, b);
    }

    /** Signed separation of the aspect's two points at time x (the natal point doesn't move). */
    private static double signedSep(Settings s, Transit tr, long x) {
        double[] p = skyPoints(s, x);
        return Sky.wrap(p[tr.transiting] - (tr.sky ? p[tr.natal] : tr.otherLon));
    }

    /** Orb under which a transit counts as "exact" (fast movers need a wider window between checks). */
    public static double exactThreshold(int transiting) {
        if (transiting == Ephemeris.MOON) return 0.35;
        if (transiting == Ephemeris.SUN || transiting == Ephemeris.MERCURY
                || transiting == Ephemeris.VENUS) return 0.15;
        return 0.1;
    }

    /**
     * Groups aspects by transiting planet, or by the aspected point (natal or sky planet).
     * Groups with the most aspects come first; ties go to the group with the tightest orb.
     * Within a group the input order (tightest first) is kept.
     */
    public static List<List<Transit>> group(List<Transit> list, boolean byNatal) {
        java.util.LinkedHashMap<Integer, List<Transit>> m = new java.util.LinkedHashMap<>();
        for (Transit t : list) {
            int key = byNatal ? (t.sky ? 100 : 0) + t.natal : t.transiting;
            List<Transit> g = m.get(key);
            if (g == null) { g = new ArrayList<>(); m.put(key, g); }
            g.add(t);
        }
        List<List<Transit>> out = new ArrayList<>(m.values());
        out.sort((a, b) -> a.size() != b.size() ? b.size() - a.size()
                : Double.compare(minOrb(a), minOrb(b)));
        return out;
    }

    private static double minOrb(List<Transit> g) {
        double m = Double.MAX_VALUE;
        for (Transit t : g) m = Math.min(m, t.orb);
        return m;
    }
}
