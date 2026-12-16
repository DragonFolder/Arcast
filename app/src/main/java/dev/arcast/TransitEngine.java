package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Finds major aspects from transiting planets to natal points, and between planets in the sky. */
public final class TransitEngine {

    // Major aspects 0-4, minor aspects 5-8 (only when "minor aspects" is on, with half the orb)
    public static final double[] ASPECT_ANGLES = {0, 60, 90, 120, 180, 30, 45, 135, 150};
    public static final String[] ASPECT_NAMES = {"conjunct", "sextile", "square", "trine", "opposite",
            "semi-sextile", "semi-square", "sesquiquadrate", "quincunx"};
    /** Aspect names as nouns, for "gets a square from …". */
    public static final String[] ASPECT_NOUNS = {"conjunction", "sextile", "square", "trine", "opposition",
            "semi-sextile", "semi-square", "sesquiquadrate", "quincunx"};
    public static final String[] ASPECT_GLYPHS = {"☌", "⚹", "□", "△", "☍", "⚺", "∠", "⚼", "⚻"};
    public static final int FIRST_MINOR = 5;
    /** 0 = conjunction, 1 = soft, 2 = hard, 3 = minor hard, 4 = minor soft, 5 = quincunx */
    public static final int[] ASPECT_KIND = {0, 1, 2, 1, 2, 4, 3, 3, 5};

    public static final String[] ASPECT_LABELS = {"Conjunction", "Sextile", "Square", "Trine", "Opposition",
            "Semi-sextile", "Semi-square", "Sesquiquadrate", "Quincunx"};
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

        private static String point(int body, double lon, int house, boolean r, boolean withHouses) {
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
            return who + " gets " + (noun.matches("^[aeiou].*") ? "an " : "a ") + noun + " from " + Ephemeris.NAMES[transiting] + (retro ? " " + RETRO : "")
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

        public boolean isExact() {
            double th = exactThreshold(transiting);
            if (sky) th = Math.max(th, exactThreshold(natal));
            return orb <= th;
        }

        @Override public int compareTo(Transit o) { return Double.compare(orb, o.orb); }
    }

    private TransitEngine() {}

    private static double norm(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }

    /** Sun..Node at a moment, in the chosen zodiac and with the chosen (mean/true) node. */
    public static double[] skyPoints(Settings s, long utcMillis) {
        // 14 slots, indexed like Ephemeris (ASC/MC slots unused here, Chiron last)
        double[] base = Ephemeris.positions(utcMillis);
        double[] p = new double[Ephemeris.CHIRON + 1];
        System.arraycopy(base, 0, p, 0, base.length);
        p[Ephemeris.ASC] = Double.NaN;
        p[Ephemeris.MC] = Double.NaN;
        p[Ephemeris.CHIRON] = s.includeChiron ? Ephemeris.chiron(utcMillis) : Double.NaN;
        if (s.trueNode) p[Ephemeris.NODE] = Ephemeris.trueNode(utcMillis);
        double ay = s.ayanamsaAt(utcMillis);
        if (ay != 0) for (int i = 0; i < p.length; i++) if (!Double.isNaN(p[i])) p[i] = norm(p[i] - ay);
        return p;
    }

    /** Moving bodies to check: Sun..Pluto, plus Chiron when it's on (Moon filtered by callers). */
    public static int[] movers(Settings s) {
        int n = Ephemeris.PLUTO + 1 + (s.includeChiron ? 1 : 0);
        int[] out = new int[n];
        for (int i = 0; i <= Ephemeris.PLUTO; i++) out[i] = i;
        if (s.includeChiron) out[n - 1] = Ephemeris.CHIRON;
        return out;
    }

    /** True for bodies that can go retrograde (not Sun, Moon, Ascendant or Midheaven). */
    public static boolean canRetro(int body) {
        return (body >= Ephemeris.MERCURY && body <= Ephemeris.PLUTO) || body == Ephemeris.CHIRON;
    }

    /** Natal house cusps in the chosen system and zodiac, or null without birth data and place. */
    public static double[] natalCusps(Settings s) {
        if (!s.hasBirth() || !s.hasLocation()) return null;
        return Ephemeris.houses(s.birthUtcMillis, s.latitude, s.longitude, s.houseSystem,
                s.ayanamsaAt(s.birthUtcMillis));
    }

    /** Natal points: 13 entries (Sun..Node, ASC, MC); ASC/MC are NaN if no location. */
    public static double[] natalPoints(Settings s) {
        double[] out = new double[Ephemeris.CHIRON + 1];
        double[] p = skyPoints(s, s.birthUtcMillis);
        System.arraycopy(p, 0, out, 0, p.length);
        if (s.hasLocation()) {
            double[] a = Ephemeris.angles(s.birthUtcMillis, s.latitude, s.longitude);
            double ay = s.ayanamsaAt(s.birthUtcMillis);
            out[Ephemeris.ASC] = norm(a[0] - ay);
            out[Ephemeris.MC] = norm(a[1] - ay);
        } else {
            out[Ephemeris.ASC] = Double.NaN;
            out[Ephemeris.MC] = Double.NaN;
        }
        return out;
    }

    static boolean isPersonal(int body) { return body <= Ephemeris.MARS; }

    private static double separation(double a, double b) {
        double d = Math.abs(a - b) % 360.0;
        return d > 180 ? 360 - d : d;
    }

    /** Retrograde flags for Sun..Node at the given moment (Sun and Moon are never retrograde). */
    public static boolean[] retrograde(Settings s, long utcMillis) {
        double[] before = skyPoints(s, utcMillis - 12 * 3600_000L);
        double[] after = skyPoints(s, utcMillis + 12 * 3600_000L);
        boolean[] r = new boolean[Ephemeris.CHIRON + 1];
        for (int i = Ephemeris.MERCURY; i <= Ephemeris.CHIRON; i++) {
            if (i == Ephemeris.ASC || i == Ephemeris.MC || Double.isNaN(before[i]) || Double.isNaN(after[i])) continue;
            double d = ((after[i] - before[i]) % 360.0 + 540.0) % 360.0 - 180.0;
            r[i] = d < 0;
        }
        return r;
    }

    private static double orbLimit(Settings s, int body) {
        double limit = isPersonal(body) ? s.orbPersonal : s.orbOuter;
        return body == Ephemeris.MOON ? Math.min(limit, 1.0) : limit;
    }

    public static List<Transit> find(Settings s, long nowUtc) {
        List<Transit> result = new ArrayList<>();
        double[] now = skyPoints(s, nowUtc);
        double[] later = skyPoints(s, nowUtc + 3 * 3600_000L);
        boolean[] retro = retrograde(s, nowUtc);
        boolean[] natalRetro = s.hasBirth() ? retrograde(s, s.birthUtcMillis) : new boolean[Ephemeris.CHIRON + 1];
        int aspects = s.minorAspects ? ASPECT_ANGLES.length : FIRST_MINOR;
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
                    double sep = separation(now[t], natal[n]);
                    double sepLater = separation(later[t], natal[n]);
                    for (int a = 0; a < aspects; a++) {
                        double orb = Math.abs(sep - ASPECT_ANGLES[a]);
                        double allowed = a >= FIRST_MINOR ? limit / 2 : limit;
                        if (orb <= allowed) {
                            Transit tr = new Transit();
                            tr.maxOrb = allowed;
                            tr.transiting = t;
                            tr.natal = n;
                            tr.aspect = a;
                            tr.orb = orb;
                            tr.applying = Math.abs(sepLater - ASPECT_ANGLES[a]) < orb;
                            tr.retro = retro[t];
                            tr.otherRetro = canRetro(n) && natalRetro[n];
                            tr.transitLon = now[t];
                            tr.otherLon = natal[n];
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
                    double limit = Math.max(orbLimit(s, p1), orbLimit(s, p2));
                    if (p1 == Ephemeris.MOON || p2 == Ephemeris.MOON) limit = Math.min(limit, 1.0);
                    double sep = separation(now[p1], now[p2]);
                    double sepLater = separation(later[p1], later[p2]);
                    for (int a = 0; a < aspects; a++) {
                        double orb = Math.abs(sep - ASPECT_ANGLES[a]);
                        double allowed = a >= FIRST_MINOR ? limit / 2 : limit;
                        if (orb <= allowed) {
                            Transit tr = new Transit();
                            tr.maxOrb = allowed;
                            tr.sky = true;
                            tr.transiting = p1;
                            tr.natal = p2;
                            tr.aspect = a;
                            tr.orb = orb;
                            tr.applying = Math.abs(sepLater - ASPECT_ANGLES[a]) < orb;
                            tr.retro = retro[p1];
                            tr.otherRetro = retro[p2];
                            tr.transitLon = now[p1];
                            tr.otherLon = now[p2];
                            if (cusps != null) {
                                tr.houseA = Ephemeris.houseOf(now[p1], cusps);
                                tr.houseB = Ephemeris.houseOf(now[p2], cusps);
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
