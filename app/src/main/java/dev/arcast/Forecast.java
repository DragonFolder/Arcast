package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What the home-screen widget shows, like a weather forecast: the aspects in effect now (tightest
 * first) with when each goes exact or leaves orb, a one-line summary of the "conditions", the Moon,
 * and the next few events this week. Pure Java, so it can be tested on the JVM.
 */
final class Forecast {
    static final long MIN = 60_000L, HOUR = 3_600_000L, DAY = 86_400_000L, WEEK = 7 * DAY;

    /** One aspect in effect now, with its timing. */
    static final class Row {
        TransitEngine.Transit t;
        boolean exactNow;
        /** When it (next) goes exact while still in orb; -1 if it doesn't before leaving orb or the search ends. */
        long exactAt = -1;
        /** When it leaves orb; -1 if that's beyond the search window (months away for slow planets). */
        long endsAt = -1;
    }

    long now;
    /** False when there's nothing to compute yet (no birth data, and not in sky-only mode). */
    boolean ready;
    final List<Row> rows = new ArrayList<>();
    /** Counts over every aspect in effect now (not only the rows shown). */
    int total, hard, soft, exact;
    /** The next few events within a week: sky events the user gets notified about, and transits starting. */
    final List<Sky.Event> coming = new ArrayList<>();
    int phase, litPercent, moonSign;

    static final int MAX_COMING = 3;

    static Forecast make(Settings s, long now, int maxRows) {
        Forecast f = new Forecast();
        f.now = now;
        f.phase = Sky.phaseIndex(now);
        f.litPercent = (int) Math.round(Sky.illumination(now) * 100);
        f.moonSign = Ephemeris.signOf(TransitEngine.skyPoints(s, now)[Ephemeris.MOON]);
        f.ready = s.canRun();
        if (!f.ready) return f;

        List<TransitEngine.Transit> all = TransitEngine.find(s, now);
        Set<String> active = new HashSet<>();
        List<Row> candidates = new ArrayList<>();
        for (TransitEngine.Transit t : all) {
            active.add(t.key());
            int kind = TransitEngine.ASPECT_KIND[t.aspect];
            if (kind == 2 || kind == 3) f.hard++;
            else if (kind == 1 || kind == 4) f.soft++;
            Row r = new Row();
            r.t = t;
            r.exactNow = t.isExact();
            if (r.exactNow) f.exact++;
            candidates.add(r);
        }
        f.total = all.size();
        // Exact ones first, then the tightest orb (the list is already in orb order; the sort is stable)
        Collections.sort(candidates, (a, b) -> Boolean.compare(b.exactNow, a.exactNow));
        for (int i = 0; i < Math.min(maxRows, candidates.size()); i++) {
            Row r = candidates.get(i);
            time(s, r, now);
            f.rows.add(r);
        }
        f.coming.addAll(coming(s, now, now + WEEK, active));
        return f;
    }

    // ---------- timing of an aspect in effect ----------

    /** Signed separation (−180..180] between the two points of the aspect at time x. */
    private static double sep(Settings s, TransitEngine.Transit t, long x) {
        double[] p = TransitEngine.skyPoints(s, x);
        double other = t.sky ? p[t.natal] : t.otherLon;
        return Sky.wrap(p[t.transiting] - other);
    }

    /** Search step and how far ahead to look, by the faster of the moving bodies. */
    static long step(int body) {
        if (body == Ephemeris.MOON) return 10 * MIN;
        if (body <= Ephemeris.VENUS) return HOUR;
        if (body == Ephemeris.MARS) return 3 * HOUR;
        return 12 * HOUR;
    }

    static long horizon(int body) {
        if (body == Ephemeris.MOON) return 2 * DAY;
        if (body <= Ephemeris.VENUS) return 60 * DAY;    // Mercury and Venus can linger around a station
        if (body == Ephemeris.MARS) return 150 * DAY;
        return 540 * DAY;                                // slow planets can stay in orb for a year or more
    }

    private static int faster(int a, int b) {
        // Lower index = faster, except Chiron (13) which is slow; the Moon (1) is the fastest of all
        if (a == Ephemeris.MOON || b == Ephemeris.MOON) return Ephemeris.MOON;
        int ka = a == Ephemeris.CHIRON ? Ephemeris.SATURN : a;
        int kb = b == Ephemeris.CHIRON ? Ephemeris.SATURN : b;
        return ka <= kb ? a : b;
    }

    /** Fills in when the aspect goes exact (if it does before leaving orb) and when it leaves orb. */
    static void time(Settings s, Row r, long now) {
        TransitEngine.Transit t = r.t;
        int body = t.sky ? faster(t.transiting, t.natal) : t.transiting;
        long step = step(body), end = now + horizon(body);
        final double A = TransitEngine.ASPECT_ANGLES[t.aspect];
        final double allowed = t.maxOrb;
        Sky.F g = x -> Sky.exactFn(sep(s, t, x), A);
        Sky.F h = x -> Sky.orbFn(sep(s, t, x), A) - allowed;
        double gPrev = g.at(now);
        // While it's exact now, skip the crossing just ahead: the row already says "exact now"
        boolean skipFirst = r.exactNow;
        for (long x = now + step; x <= end; x += step) {
            double d = sep(s, t, x);
            double gCur = Sky.exactFn(d, A), orb = Sky.orbFn(d, A);
            if (orb > allowed) {
                r.endsAt = Sky.bisect(h, x - step, x);
                return;
            }
            if ((gPrev < 0) != (gCur < 0) && orb < 10) {
                if (skipFirst) skipFirst = false;
                else if (r.exactAt < 0) r.exactAt = Sky.bisect(g, x - step, x);
            }
            gPrev = gCur;
        }
    }

    // ---------- this week ----------

    /**
     * The next events in [from, to]: the sky events the user has notifications on for, slow transits
     * coming into orb, and fast transits going exact that aren't in effect yet. Soonest first.
     */
    static List<Sky.Event> coming(Settings s, long from, long to, Set<String> active) {
        List<Sky.Event> ev = new ArrayList<>();
        if (s.notifStations) ev.addAll(Sky.stations(s, from, to));
        for (Sky.Event e : Sky.lunations(s, from, to, s.notifQuarters)) {
            boolean keep;
            if (e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE) keep = s.notifEclipses || s.notifLunations;
            else if (e.type == Sky.NEW_MOON || e.type == Sky.FULL_MOON) keep = s.notifLunations;
            else keep = s.notifQuarters;
            if (keep) ev.add(e);
        }
        for (Sky.Event e : Sky.ingresses(s, from, to, false)) {
            if (Sky.slow(e.body) ? s.notifSlowIngress : s.notifFastIngress) ev.add(e);
        }
        if (s.aspectMode != Settings.MODE_SKY && s.hasBirth()) {
            for (Sky.Event e : Sky.transits(s, from, to)) {
                String key = "n" + e.body + "-" + e.aspect + "-" + e.natal;
                if (e.type == Sky.TRANSIT_BEGIN
                        || (e.type == Sky.TRANSIT_EXACT && !Sky.slow(e.body) && !active.contains(key))) ev.add(e);
            }
        }
        Collections.sort(ev);
        return ev.size() > MAX_COMING ? new ArrayList<>(ev.subList(0, MAX_COMING)) : ev;
    }

    /** Status-bar style balance badge: ● all hard, ○ all soft, ◐ mixed, ⊙ only conjunctions/quincunxes. */
    String badge() {
        if (hard > 0 && soft > 0) return "◐";
        if (hard > 0) return "●";
        if (soft > 0) return "○";
        return "⊙";
    }
}
