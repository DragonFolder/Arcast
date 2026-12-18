package dev.arcast;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Secondary progressions (pure Java, no Android): one day after birth stands for one year of life,
 * so the chart for age 30 is the sky about 30 days after birth. Three kinds of event, each a lasting
 * state with a key, so an alert can go out once when a state starts: the progressed Moon in a new
 * sign (every 2 to 3 years), a progressed planet (Mercury to Saturn) turning retrograde or direct,
 * and a progressed planet (Sun to Mars) within 1° of a major aspect to a natal planet (Sun to Pluto).
 */
final class Progressions {
    private Progressions() {}

    static final long DAY = 86_400_000L;
    static final double YEAR_DAYS = 365.2422, ORB = 1.0;
    /** The major aspects, by index into TransitEngine's aspect lists. */
    private static final int[] MAJOR = {0, 1, 2, 3, 4};

    /** The moment whose sky is the progressed chart for now. */
    static long progressedTime(long birthUtc, long now) {
        double years = (now - birthUtc) / (YEAR_DAYS * DAY);
        return birthUtc + Math.round(years * DAY);
    }

    private static double sep(double a, double b) {
        double d = Math.abs(((a - b) % 360 + 360) % 360);
        return d > 180 ? 360 - d : d;
    }

    /**
     * The states in effect: key → {title, text}. prog and natal are indexed by Ephemeris body;
     * progRetro says which progressed planets are retrograde.
     */
    static Map<String, String[]> states(double[] prog, boolean[] progRetro, double[] natal) {
        Map<String, String[]> out = new LinkedHashMap<>();
        int sign = Ephemeris.signOf(prog[Ephemeris.MOON]);
        out.put("pmoon" + sign, new String[]{
                "Progressed ☽ enters " + Sky.SIGN_NAMES[sign],
                "Your progressed Moon moved into " + Sky.SIGN_NAMES[sign] + ", where it stays for about two and a half "
                        + "years: a slow change in what you need and how you feel at home."});
        for (int p = Ephemeris.MERCURY; p <= Ephemeris.SATURN; p++) {
            boolean r = progRetro != null && progRetro[p];
            out.put("pst" + p + (r ? "R" : "D"), new String[]{
                    "Progressed " + Ephemeris.GLYPHS[p] + " turns " + (r ? "retrograde" : "direct"),
                    "Your progressed " + Ephemeris.NAMES[p] + " is now " + (r ? "retrograde" : "direct")
                            + ". In progressions this lasts years, sometimes decades: a long turn in how "
                            + Ephemeris.NAMES[p] + "'s side of life works for you."});
        }
        if (natal == null) return out;
        for (int p = Ephemeris.SUN; p <= Ephemeris.MARS; p++) {
            for (int n = Ephemeris.SUN; n <= Ephemeris.PLUTO; n++) {
                if (Double.isNaN(natal[n])) continue;
                double d = sep(prog[p], natal[n]);
                for (int a : MAJOR) {
                    double off = Math.abs(d - TransitEngine.ASPECT_ANGLES[a]);
                    if (off > ORB) continue;
                    out.put("pasp" + p + ":" + a + ":" + n, new String[]{
                            "Progressed " + Ephemeris.GLYPHS[p] + " " + TransitEngine.ASPECT_GLYPHS[a] + " natal "
                                    + Ephemeris.GLYPHS[n],
                            "Your progressed " + Ephemeris.NAMES[p] + " is within 1° of " + aNoun(a) + " to your natal "
                                    + Ephemeris.NAMES[n] + ". "
                                    + (p == Ephemeris.MOON ? "The Moon's progressions pass in a few months."
                                    : "A progressed planet holds an aspect like this for a year or more.")});
                }
            }
        }
        return out;
    }

    private static String aNoun(int a) {
        String n = TransitEngine.ASPECT_NOUNS[a];
        return (n.startsWith("o") ? "an " : "a ") + n;
    }
}
