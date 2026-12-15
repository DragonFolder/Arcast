package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Finds major aspects between transiting planets and natal points. */
public final class TransitEngine {

    public static final double[] ASPECT_ANGLES = {0, 60, 90, 120, 180};
    public static final String[] ASPECT_NAMES = {"conjunct", "sextile", "square", "trine", "opposite"};
    public static final String[] ASPECT_GLYPHS = {"☌", "⚹", "□", "△", "☍"};
    /** 0 = neutral (conjunction), 1 = soft, 2 = hard */
    public static final int[] ASPECT_KIND = {0, 1, 2, 1, 2};

    public static final class Transit implements Comparable<Transit> {
        public int transiting, natal, aspect;
        public double orb;          // degrees from exact
        public boolean applying;
        public double transitLon;

        public String key() { return transiting + "-" + aspect + "-" + natal; }

        public String title() {
            return Ephemeris.GLYPHS[transiting] + " " + Ephemeris.NAMES[transiting] + " "
                    + ASPECT_GLYPHS[aspect] + " natal " + Ephemeris.GLYPHS[natal] + " " + Ephemeris.NAMES[natal];
        }

        public String detail() {
            int deg = (int) orb;
            int min = (int) Math.round((orb - deg) * 60);
            if (min == 60) { min = 0; deg++; }
            return String.format(Locale.US, "Orb %d°%02d′ · %s · %s now at %s",
                    deg, min, applying ? "applying" : "separating",
                    Ephemeris.NAMES[transiting], Ephemeris.format(transitLon).trim());
        }

        @Override public int compareTo(Transit o) { return Double.compare(orb, o.orb); }
    }

    private TransitEngine() {}

    /** Natal points: 13 entries (Sun..Node, ASC, MC); ASC/MC are NaN if no location. */
    public static double[] natalPoints(Settings s) {
        double[] out = new double[13];
        double[] p = Ephemeris.positions(s.birthUtcMillis);
        System.arraycopy(p, 0, out, 0, 11);
        if (s.hasLocation()) {
            double[] a = Ephemeris.angles(s.birthUtcMillis, s.latitude, s.longitude);
            out[Ephemeris.ASC] = a[0];
            out[Ephemeris.MC] = a[1];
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

    public static List<Transit> find(Settings s, long nowUtc) {
        List<Transit> result = new ArrayList<>();
        if (!s.hasBirth()) return result;
        double[] natal = natalPoints(s);
        double[] now = Ephemeris.positions(nowUtc);
        double[] later = Ephemeris.positions(nowUtc + 3 * 3600_000L);

        for (int t = Ephemeris.SUN; t <= Ephemeris.PLUTO; t++) {
            if (t == Ephemeris.MOON && !s.includeMoon) continue;
            double orbLimit = isPersonal(t) ? s.orbPersonal : s.orbOuter;
            if (t == Ephemeris.MOON) orbLimit = Math.min(orbLimit, 1.0);
            for (int n = 0; n < natal.length; n++) {
                if (Double.isNaN(natal[n])) continue;
                double sep = separation(now[t], natal[n]);
                double sepLater = separation(later[t], natal[n]);
                for (int a = 0; a < ASPECT_ANGLES.length; a++) {
                    double orb = Math.abs(sep - ASPECT_ANGLES[a]);
                    if (orb <= orbLimit) {
                        Transit tr = new Transit();
                        tr.transiting = t;
                        tr.natal = n;
                        tr.aspect = a;
                        tr.orb = orb;
                        tr.applying = Math.abs(sepLater - ASPECT_ANGLES[a]) < orb;
                        tr.transitLon = now[t];
                        result.add(tr);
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
}
