package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * How long each transit to your natal chart stays in orb: when it comes into orb, when it's
 * exact (more than once when a planet turns retrograde) and when it leaves. Drawn as bars in
 * the Upcoming tab.
 */
final class AspectSpans {
    private static final long HOUR = 3_600_000L, DAY = 86_400_000L;
    /** How far back or ahead to look for the edges of a span that runs past the window. */
    static final long REACH = 730 * DAY;

    static final class Span {
        int body, aspect, natal;
        long start, end;                 // into orb, out of orb
        boolean openStart, openEnd;      // still in orb at the edge of the search
        final List<Long> exacts = new ArrayList<>();

        boolean covers(long from, long to) { return start < to && end > from; }

        /** Hard (square, opposition, semi-square, sesquiquadrate) aspects are drawn pink, the rest blue. */
        boolean hard() {
            int k = TransitEngine.ASPECT_KIND[aspect];
            return k == 2 || k == 3;
        }

        /** The exact time inside [from, to), or -1. */
        long exactIn(long from, long to) {
            for (long e : exacts) if (e >= from && e < to) return e;
            return -1;
        }

        /** The next exact time at or after t, or -1 when it has passed (separating). */
        long nextExact(long t) {
            for (long e : exacts) if (e >= t) return e;
            return -1;
        }
    }

    private AspectSpans() {}

    /** Every transit (not the Moon's) that is in orb at some time in [from, to), sorted by start. */
    static List<Span> find(Settings s, long from, long to) {
        List<Span> out = new ArrayList<>();
        if (!s.hasBirth() || to <= from) return out;
        double[] natal = TransitEngine.natalPoints(s);
        int aspects = s.minorAspects ? TransitEngine.ASPECT_ANGLES.length : TransitEngine.FIRST_MINOR;
        int[] movers = TransitEngine.movers(s);
        long step = 6 * HOUR;
        int n = (int) ((to - from + step - 1) / step) + 1;
        long[] times = new long[n];
        double[][] pos = new double[n][];
        for (int i = 0; i < n; i++) {
            times[i] = Math.min(from + i * step, to);
            pos[i] = TransitEngine.skyPoints(s, times[i]);
        }
        List<Span> openBefore = new ArrayList<>(), openAfter = new ArrayList<>();
        for (int body : movers) {
            if (body == Ephemeris.MOON) continue;
            double limit = TransitEngine.orbLimit(s, body);
            for (int pt = 0; pt < natal.length; pt++) {
                if (Double.isNaN(natal[pt])) continue;
                for (int a = 0; a < aspects; a++) {
                    double A = TransitEngine.ASPECT_ANGLES[a];
                    double allowed = a >= TransitEngine.FIRST_MINOR ? limit / 2 : limit;
                    Span cur = null;
                    double dPrev = Sky.wrap(pos[0][body] - natal[pt]);
                    if (Sky.orbFn(dPrev, A) < allowed) {
                        cur = span(body, a, pt);
                        cur.start = from;
                        openBefore.add(cur);
                    }
                    for (int i = 1; i < n; i++) {
                        double d = Sky.wrap(pos[i][body] - natal[pt]);
                        boolean was = Sky.orbFn(dPrev, A) < allowed, is = Sky.orbFn(d, A) < allowed;
                        if (!was && is) {
                            cur = span(body, a, pt);
                            cur.start = edge(s, body, natal[pt], A, allowed, times[i - 1], times[i]);
                        }
                        if (cur != null && crossesExact(dPrev, d, A)) {
                            cur.exacts.add(exact(s, body, natal[pt], A, times[i - 1], times[i]));
                        }
                        if (was && !is && cur != null) {
                            cur.end = edge(s, body, natal[pt], A, allowed, times[i - 1], times[i]);
                            out.add(cur);
                            cur = null;
                        }
                        dPrev = d;
                    }
                    if (cur != null) {
                        cur.end = to;
                        openAfter.add(cur);
                        out.add(cur);
                    }
                }
            }
        }
        reach(s, natal, openBefore, from, -1);
        reach(s, natal, openAfter, to, 1);
        for (Span sp : out) Collections.sort(sp.exacts);
        Collections.sort(out, (x, y) -> Long.compare(x.start, y.start));
        return out;
    }

    private static Span span(int body, int aspect, int natal) {
        Span sp = new Span();
        sp.body = body;
        sp.aspect = aspect;
        sp.natal = natal;
        return sp;
    }

    /** True when the exact aspect falls between two samples (the far side of the wrap doesn't count). */
    static boolean crossesExact(double d0, double d1, double A) {
        return (Sky.exactFn(d0, A) < 0) != (Sky.exactFn(d1, A) < 0) && Sky.orbFn(d1, A) < 10 && Sky.orbFn(d0, A) < 10;
    }

    private static long edge(Settings s, int body, double np, double A, double allowed, long t0, long t1) {
        return Sky.bisect(t -> Sky.orbFn(Sky.wrap(Sky.lonOf(s, body, t) - np), A) - allowed, t0, t1);
    }

    private static long exact(Settings s, int body, double np, double A, long t0, long t1) {
        return Sky.bisect(t -> Sky.exactFn(Sky.wrap(Sky.lonOf(s, body, t) - np), A), t0, t1);
    }

    /**
     * Walks a day at a time back from the window's start (dir −1) or on from its end (dir 1) to
     * find where spans that run past it come into or leave orb, picking up their exact times on the way.
     */
    private static void reach(Settings s, double[] natal, List<Span> open, long edgeTime, int dir) {
        if (open.isEmpty()) return;
        Map<Span, Double> prev = new HashMap<>();
        double[] p0 = TransitEngine.skyPoints(s, edgeTime);
        for (Span sp : open) prev.put(sp, Sky.wrap(p0[sp.body] - natal[sp.natal]));
        List<Span> left = new ArrayList<>(open);
        long tPrev = edgeTime;
        for (long k = 1; !left.isEmpty() && k * DAY <= REACH; k++) {
            long t = edgeTime + dir * k * DAY;
            double[] p = TransitEngine.skyPoints(s, t);
            for (int i = left.size() - 1; i >= 0; i--) {
                Span sp = left.get(i);
                double A = TransitEngine.ASPECT_ANGLES[sp.aspect];
                double limit = TransitEngine.orbLimit(s, sp.body);
                double allowed = sp.aspect >= TransitEngine.FIRST_MINOR ? limit / 2 : limit;
                double np = natal[sp.natal];
                double d0 = prev.get(sp), d = Sky.wrap(p[sp.body] - np);
                long lo = Math.min(tPrev, t), hi = Math.max(tPrev, t);
                if (crossesExact(d0, d, A)) sp.exacts.add(exact(s, sp.body, np, A, lo, hi));
                if (Sky.orbFn(d, A) >= allowed) {
                    long when = edge(s, sp.body, np, A, allowed, lo, hi);
                    if (dir < 0) sp.start = when; else sp.end = when;
                    left.remove(i);
                } else {
                    prev.put(sp, d);
                }
            }
            tPrev = t;
        }
        for (Span sp : left) {
            if (dir < 0) { sp.openStart = true; sp.start = edgeTime - REACH; }
            else { sp.openEnd = true; sp.end = edgeTime + REACH; }
        }
    }

    /** Spans in orb at some time in [from, to): long ones (over a week) first, then by start. */
    static List<Span> rows(List<Span> spans, long from, long to) {
        List<Span> out = new ArrayList<>();
        for (Span sp : spans) if (sp.covers(from, to)) out.add(sp);
        Collections.sort(out, (x, y) -> {
            boolean lx = x.end - x.start > 7 * DAY, ly = y.end - y.start > 7 * DAY;
            if (lx != ly) return lx ? -1 : 1;
            return Long.compare(x.start, y.start);
        });
        return out;
    }

    /**
     * The day of the month to open for a timeline row: its next exact day in the month, else its
     * last exact day, else today if it's in orb today, else its first day in the month.
     */
    static int dayToShow(AspectSpans.Span sp, long from, long to, long now) {
        long pick = -1, lastExact = -1;
        for (long e : sp.exacts) {
            if (e < from || e >= to) continue;
            if (e >= now && pick < 0) pick = e;
            lastExact = e;
        }
        if (pick < 0) pick = lastExact;
        if (pick < 0) pick = now >= sp.start && now < sp.end && now >= from && now < to ? now : Math.max(sp.start, from);
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.setTimeInMillis(pick);
        return k.get(java.util.Calendar.DAY_OF_MONTH);
    }
}
