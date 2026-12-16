package dev.arcast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * What the home-screen widget shows, like a weather forecast ("Today's sky"): the one aspect acting
 * most strongly right now, with when it goes exact; the natal point that's busiest (in the most
 * aspects); and the next rarer sky events (full and new Moons, eclipses, stations, sign changes).
 * Pure Java, so it can be tested on the JVM.
 */
final class Forecast {
    static final long MIN = 60_000L, HOUR = 3_600_000L, DAY = 86_400_000L, WEEK = 7 * DAY;

    /** How far ahead the event row looks, and how many events it can hold. */
    static final long EVENT_WINDOW = 35 * DAY;
    static final int MAX_EVENTS = 2;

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
    /** The aspect acting most strongly now (exact or applying, ranked by {@link #score}); null if none. */
    Row top;
    /** How many aspects are in effect now (applying or separating). */
    int total;
    /**
     * The natal point in the most aspects right now (or, with no natal aspects, i.e. sky-only, the
     * planet in the most sky aspects), and how many. -1 when no point is in two or more.
     */
    int busiest = -1, busiestCount;
    boolean busiestNatal;
    /** The next rarer sky events, soonest first, from the start of today. */
    final List<Sky.Event> events = new ArrayList<>();
    int phase, litPercent, moonSign;
    /** Moon–Sun elongation, 0–360: under 180 the Moon is waxing. */
    double elongation;
    /** The planetary hour now, for the widget's clock; null when it's switched off, there's no location, or no sunrise. */
    Sky.Hour hour;

    /** The ring around the hour's glyph moves on in this many steps per planetary hour. */
    static final int HOUR_STEPS = 8;

    static Forecast make(Settings s, long now) {
        Forecast f = new Forecast();
        f.now = now;
        f.elongation = Sky.elongation(now);
        f.phase = Sky.phaseIndex(now);
        f.litPercent = (int) Math.round(Sky.illumination(now) * 100);
        f.moonSign = Ephemeris.signOf(TransitEngine.skyPoints(s, now)[Ephemeris.MOON]);
        f.hour = hourFor(s, now);
        f.ready = s.canRun();
        f.events.addAll(events(s, now));
        if (!f.ready) return f;

        List<TransitEngine.Transit> all = TransitEngine.find(s, now);
        f.total = all.size();
        TransitEngine.Transit best = null;
        for (TransitEngine.Transit t : all) {
            if (!live(t)) continue;
            if (best == null || score(t) < score(best)) best = t;
        }
        if (best != null) {
            f.top = new Row();
            f.top.t = best;
            f.top.exactNow = best.isExact();
            time(s, f.top, now);
        }
        busiest(f, all);
        return f;
    }

    // ---------- the planetary hour ----------

    /** The planetary hour where you are now (or at the birthplace), or null if the widget shouldn't show one. */
    static Sky.Hour hourFor(Settings s, long now) {
        if (!s.widgetHour || !s.hasTimingLocation()) return null;
        return Sky.planetaryHour(now, s.timingLat(), s.timingLon());
    }

    /** How much of the hour has gone by, 0–1. */
    static float hourDone(Sky.Hour h, long now) {
        long len = Math.max(1, h.end - h.start);
        return Math.max(0f, Math.min(1f, (now - h.start) / (float) len));
    }

    /** When the ring should next move on: the next of the hour's {@link #HOUR_STEPS} steps, or the hour's end. */
    static long nextTick(Sky.Hour h, long now) {
        long len = Math.max(1, h.end - h.start);
        long k = (now - h.start) * HOUR_STEPS / len + 1;
        long t = h.start + k * len / HOUR_STEPS;
        while (t <= now && t < h.end) t = h.start + ++k * len / HOUR_STEPS;   // integer rounding
        return Math.min(h.end, t);
    }

    // ---------- ranking ----------

    /** Only aspects that are exact now or still applying count for the top slot. */
    static boolean live(TransitEngine.Transit t) {
        return t.isExact() || t.applying;
    }

    /**
     * How much a moving body counts: slow planets more, because their aspects last and matter more;
     * the Moon least, because its aspects pass in hours.
     */
    static double weight(int body) {
        switch (body) {
            case Ephemeris.MOON: return 0.5;
            case Ephemeris.SUN: case Ephemeris.MERCURY: case Ephemeris.VENUS: return 1;
            case Ephemeris.MARS: return 1.5;
            case Ephemeris.URANUS: case Ephemeris.NEPTUNE: case Ephemeris.PLUTO: return 2.5;
            default: return 2;   // Jupiter, Saturn, Chiron, the Node
        }
    }

    /** The personal points of a chart: the Sun to Mars, the Ascendant and the Midheaven. */
    static boolean personal(int point) {
        return point <= Ephemeris.MARS || point == Ephemeris.ASC || point == Ephemeris.MC;
    }

    /**
     * Lower is stronger: the orb divided by the moving planet's weight, and by 1.5 more when it
     * touches a personal natal point. For an aspect between two sky planets, the faster one counts.
     */
    static double score(TransitEngine.Transit t) {
        int mover = t.sky ? faster(t.transiting, t.natal) : t.transiting;
        double w = weight(mover);
        if (!t.sky && personal(t.natal)) w *= 1.5;
        return t.orb / w;
    }

    /** Counts aspects by natal point (or, sky-only, by planet) and keeps the busiest, if it has 2+. */
    static void busiest(Forecast f, List<TransitEngine.Transit> all) {
        boolean natal = false;
        for (TransitEngine.Transit t : all) if (!t.sky) { natal = true; break; }
        int[] count = new int[Ephemeris.NAMES.length];
        for (TransitEngine.Transit t : all) {
            if (natal) {
                if (!t.sky) count[t.natal]++;
            } else {
                count[t.transiting]++;
                count[t.natal]++;
            }
        }
        int best = -1;
        for (int p = 0; p < count.length; p++) {
            if (count[p] < 2) continue;
            if (best < 0 || count[p] > count[best] || (count[p] == count[best] && personal(p) && !personal(best))) best = p;
        }
        f.busiestNatal = natal;
        if (best >= 0) {
            f.busiest = best;
            f.busiestCount = count[best];
        }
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

    static int faster(int a, int b) {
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
        // While it's exact now, skip the crossing just ahead: the widget already says "exact now"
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

    // ---------- rarer sky events ----------

    /** Midnight at the start of the local day that holds t. */
    static long startOfDay(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * Full and new Moons, eclipses, stations, and sign changes (not the Moon's), from the start of
     * today to {@link #EVENT_WINDOW} ahead. The soonest {@link #MAX_EVENTS}. These show whatever the
     * notification settings are: the widget is the forecast, notifications are the alerts.
     */
    static List<Sky.Event> events(Settings s, long now) {
        long from = startOfDay(now), to = now + EVENT_WINDOW;
        List<Sky.Event> ev = new ArrayList<>();
        ev.addAll(Sky.stations(s, from, to));
        ev.addAll(Sky.lunations(s, from, to, false));
        ev.addAll(Sky.ingresses(s, from, to, false));
        Collections.sort(ev);
        return ev.size() > MAX_EVENTS ? new ArrayList<>(ev.subList(0, MAX_EVENTS)) : ev;
    }

    static boolean eclipse(Sky.Event e) {
        return e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE;
    }
}
