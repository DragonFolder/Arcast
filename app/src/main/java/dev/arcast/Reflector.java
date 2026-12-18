package dev.arcast;

/**
 * A Reflector's Moon cycle (pure Java, no Android): the Moon's trip through all 64 gates, about 27.3
 * days, split into 28 days. Each day counts how many of your centers the Moon defines with your own
 * gates (a Reflector has none defined at birth). The cycle starts when the Moon returns to its birth
 * place, or, while a decision runs, at the moment the decision was started.
 */
final class Reflector {
    private Reflector() {}

    static final int DAYS = 28;
    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    /** The Moon's mean speed in degrees a day, and its trip back to the same longitude. */
    static final double MOON_SPEED = 13.176, SIDEREAL_MONTH = 27.3217;

    /** The centers the Moon alone defines with your gates while it sits in a gate (none defined at birth). */
    static boolean[] moonCenters(HumanDesign.Chart c, int gate) {
        boolean[] all = c.gates.clone();
        all[gate] = true;
        boolean[] cen = HumanDesign.centers(HumanDesign.channels(all));
        for (int i = 0; i < 9; i++) if (c.centers[i]) cen[i] = false;
        return cen;
    }

    static int count(boolean[] centers) {
        int n = 0;
        for (boolean b : centers) if (b) n++;
        return n;
    }

    /** "Sacral · Throat", most felt first; "" when none. */
    static String names(boolean[] centers) {
        StringBuilder b = new StringBuilder();
        for (int c : HumanDesign.BORROW_ORDER) {
            if (!centers[c]) continue;
            if (b.length() > 0) b.append(" · ");
            b.append(HumanDesign.CENTERS[c]);
        }
        return b.toString();
    }

    private static double moon(long t) { return HumanDesign.longitude(HumanDesign.MOON, t); }

    private static double diff(double a, double b) {
        double d = HumanDesign.rev(a - b);
        return d > 180 ? d - 360 : d;
    }

    /** The moment near guess when the Moon stands at lon. */
    static long moonAt(double lon, long guess) {
        long t = guess;
        for (int i = 0; i < 12; i++) {
            double d = diff(moon(t), lon);
            if (Math.abs(d) < 1e-5) break;
            t -= Math.round(d / MOON_SPEED * DAY);
        }
        return t;
    }

    /** The last time, at or before now, the Moon stood at lon. */
    static long lastReturn(double lon, long now) {
        long t = moonAt(lon, now - Math.round(HumanDesign.rev(moon(now) - lon) / MOON_SPEED * DAY));
        if (t > now) t = moonAt(lon, t - Math.round(SIDEREAL_MONTH * DAY));
        return t;
    }

    /** The next time after from the Moon stands where it stood at from: one full cycle. */
    static long cycleEnd(long from) {
        return moonAt(moon(from), from + Math.round(SIDEREAL_MONTH * DAY));
    }

    static final class Cycle {
        long start, end;
        /** Centers defined at some point in each of the 28 days, and how many. */
        final boolean[][] centers = new boolean[DAYS][];
        final int[] count = new int[DAYS];
        /** The day now falls in (0-based; -1 when now is outside), and the most centers any day has. */
        int today = -1, max;

        long dayStart(int d) { return start + (end - start) * d / DAYS; }

        long dayEnd(int d) { return start + (end - start) * (d + 1) / DAYS; }

        /** The cycle's steadiest days: those with the most centers defined (none when no day defines any). */
        boolean steadiest(int d) { return max > 0 && count[d] == max; }
    }

    /** A cycle from start to end, sampled every hour. */
    static Cycle cycle(HumanDesign.Chart c, long start, long end, long now) {
        Cycle y = new Cycle();
        y.start = start;
        y.end = end;
        for (int d = 0; d < DAYS; d++) {
            long a = y.dayStart(d), b = y.dayEnd(d);
            boolean[] union = new boolean[9];
            int lastGate = -1;
            for (long t = a; t < b; t += HOUR) {
                int g = HumanDesign.gate(moon(t));
                if (g == lastGate) continue;
                lastGate = g;
                boolean[] cen = moonCenters(c, g);
                for (int i = 0; i < 9; i++) union[i] |= cen[i];
            }
            y.centers[d] = union;
            y.count[d] = count(union);
            y.max = Math.max(y.max, y.count[d]);
            if (now >= a && now < b) y.today = d;
        }
        return y;
    }

    /** The cycle that now falls in: the decision's when one runs (decisionStart > 0 and not yet over), else the birth Moon's. */
    static Cycle current(HumanDesign.Chart c, long decisionStart, long now) {
        if (decisionStart > 0 && decisionStart <= now) {
            long end = cycleEnd(decisionStart);
            if (now < end) return cycle(c, decisionStart, end, now);
        }
        long start = lastReturn(c.pMoonLon, now);
        return cycle(c, start, cycleEnd(start), now);
    }

    /** A short word for how steady a day is, against the rest of its cycle. */
    static String steadiness(Cycle y, int d) {
        int k = y.count[d];
        if (k == 0) return "wide open day";
        if (y.steadiest(d)) return "steadiest day";
        return k >= 3 ? "steady day" : "lighter day";   // one channel defines two centers
    }

    /** What you may feel while the Moon defines these centers: a description, never a to-do. */
    static String feel(boolean[] centers) {
        int main = HumanDesign.mainBorrowed(centers);
        if (main < 0) return "Nothing is defined for you, so you may feel more of the people and places around you.";
        String f = HumanDesign.borrowedFeel(main);
        return Character.toUpperCase(f.charAt(0)) + f.substring(1)
                + (count(centers) >= 2 ? ", and steadier than on most days." : ".");
    }
}
