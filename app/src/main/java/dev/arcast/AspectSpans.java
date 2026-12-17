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
        // a bar that isn't an aspect (Human Design): its own short label, longer name and color
        String label, name;
        int color;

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
    static List<Span> find(Settings s, long from, long to) { return find(s, from, to, false); }

    /**
     * Like find, but with slowOnly only the slow planets' transits (Jupiter to Pluto, Chiron),
     * sampled twice a day so a whole year stays quick to work out.
     */
    static List<Span> find(Settings s, long from, long to, boolean slowOnly) {
        List<Span> out = new ArrayList<>();
        if (!s.hasBirth() || to <= from) return out;
        double[] natal = TransitEngine.natalPoints(s);
        int[] movers = TransitEngine.movers(s);
        long step = slowOnly ? 12 * HOUR : 6 * HOUR;
        int n = (int) ((to - from + step - 1) / step) + 1;
        long[] times = new long[n];
        double[][] pos = new double[n][];
        for (int i = 0; i < n; i++) {
            times[i] = Math.min(from + i * step, to);
            pos[i] = TransitEngine.skyPoints(s, times[i]);
        }
        List<Span> openBefore = new ArrayList<>(), openAfter = new ArrayList<>();
        for (int body : movers) {
            if (body == Ephemeris.MOON || (slowOnly && !Sky.slow(body))) continue;
            double limit = TransitEngine.orbLimit(s, body);
            for (int pt = 0; pt < natal.length; pt++) {
                if (Double.isNaN(natal[pt])) continue;
                for (int a : TransitEngine.aspectsOf(s, body)) {
                    double A = TransitEngine.ASPECT_ANGLES[a];
                    double allowed = TransitEngine.allowed(a, limit);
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
                double allowed = TransitEngine.allowed(sp.aspect, limit);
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

    /**
     * Slow transits grouped into rows, one per planet, aspect and natal point (a transit that
     * leaves orb and comes back stays on its row), rows in the order they first came into orb.
     */
    static List<List<Span>> rows(List<Span> spans) {
        List<List<Span>> out = new ArrayList<>();
        List<Span> sorted = new ArrayList<>(spans);
        Collections.sort(sorted, (x, y) -> Long.compare(x.start, y.start));
        for (Span sp : sorted) {
            List<Span> row = null;
            for (List<Span> r : out) {
                Span f = r.get(0);
                if (f.body == sp.body && f.aspect == sp.aspect && f.natal == sp.natal) { row = r; break; }
            }
            if (row == null) { row = new ArrayList<>(); out.add(row); }
            row.add(sp);
        }
        return out;
    }

    /** A week's bars packed into lanes: lane[i] for spans.get(i), −1 when it didn't fit. */
    static final class Lanes {
        long from, to;
        final List<Span> spans = new ArrayList<>();
        int[] lane = new int[0];
        int used;
        final int[] hidden = new int[7];   // per day of the week: bars that didn't fit
    }

    /**
     * The spans in orb some time in [from, to) whose transiting planet is slow (Jupiter to Pluto,
     * Chiron) or, with slow false, fast; slow ones in the order they came into orb.
     */
    static List<Span> pick(List<Span> all, long from, long to, boolean slow) {
        List<Span> out = new ArrayList<>();
        for (Span sp : all) if (sp.covers(from, to) && Sky.slow(sp.body) == slow) out.add(sp);
        if (slow) Collections.sort(out, (x, y) -> Long.compare(x.start, y.start));
        return out;
    }

    /**
     * Packs the spans in orb during [from, to) into at most max lanes, longest first so slow
     * transits keep their place from week to week. weekStart is the start of the week's first
     * column, for counting what didn't fit per day.
     */
    static Lanes lanes(List<Span> all, long from, long to, long weekStart, int max) {
        return lanes(all, from, to, weekStart, max, null);
    }

    /** Room a bar needs beside it in its lane, for a label drawn outside: {before, after}, in ms. */
    interface Room { long[] around(Span sp, long a, long b); }

    /** Like lanes above, with room kept beside each bar (by room, when not null) for its label. */
    static Lanes lanes(List<Span> all, long from, long to, long weekStart, int max, Room room) {
        Lanes out = new Lanes();
        out.from = from;
        out.to = to;
        for (Span sp : all) if (sp.covers(from, to)) out.spans.add(sp);
        Collections.sort(out.spans, (x, y) -> {
            long dx = x.end - x.start, dy = y.end - y.start;
            return dx != dy ? Long.compare(dy, dx) : Long.compare(x.start, y.start);
        });
        out.lane = new int[out.spans.size()];
        List<List<long[]>> taken = new ArrayList<>();
        long pad = DAY / 8;                 // a little room between bars that share a lane
        for (int i = 0; i < out.spans.size(); i++) {
            Span sp = out.spans.get(i);
            long a = Math.max(sp.start, from), b = Math.min(sp.end, to);
            long[] extra = room == null ? new long[2] : room.around(sp, a, b);
            long ra = a - extra[0], rb = b + extra[1];
            int pick = -1;
            for (int l = 0; l < taken.size() && pick < 0; l++) {
                boolean free = true;
                for (long[] iv : taken.get(l)) if (ra < iv[1] + pad && rb + pad > iv[0]) { free = false; break; }
                if (free) pick = l;
            }
            if (pick < 0) { taken.add(new ArrayList<>()); pick = taken.size() - 1; }
            taken.get(pick).add(new long[]{ra, rb});
            if (pick >= max) {
                out.lane[i] = -1;
                for (int d = 0; d < 7; d++) {
                    long ds = weekStart + d * DAY, de = ds + DAY;
                    if (a < de && b > ds) out.hidden[d]++;
                }
            } else {
                out.lane[i] = pick;
                out.used = Math.max(out.used, pick + 1);
            }
        }
        return out;
    }
}
