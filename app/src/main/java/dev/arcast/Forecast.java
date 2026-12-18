package dev.arcast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * What the home-screen widget shows, like a weather forecast ("Today's sky"): the slow transit
 * acting most strongly now (Mars and slower, which sets the tone for weeks), with when it goes
 * exact; a "Today" line for a fast planet (Sun, Moon, Mercury, Venus) going exact today, which
 * marks the day; the natal point that's busiest (in the most aspects); and the next rarer sky
 * events (full and new Moons, eclipses, stations, sign changes). Pure Java, so it can be tested on the JVM.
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
    /**
     * The big slot: the slow transit acting most strongly now (exact or applying, ranked by
     * {@link #score}). With no slow transit live, the fast one from {@link #today} takes it, or else
     * the strongest live fast aspect. Null if nothing is live.
     */
    Row top;
    /**
     * The "Today" line: a fast planet's aspect that's exact now or goes exact before midnight,
     * ranked by {@link #todayRank}. Null if there's none, or when it's already in the big slot.
     */
    Row today;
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
    /** The annual profection line ("Year of ♄ · 7th house"), when it's switched on and the Ascendant is known. */
    String profection;
    /** The angel-number glow on the clock is switched on (it also needs the phone to allow on-the-minute alarms). */
    boolean angel;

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
        f.angel = s.widgetAngel;
        f.ready = s.canRun();
        f.events.addAll(events(s, now));
        if (s.profectionLine && s.hasHouses()) {
            try {
                double asc = TransitEngine.natalPoints(s)[Ephemeris.ASC];
                if (!Double.isNaN(asc)) {
                    java.time.LocalDate today = java.time.Instant.ofEpochMilli(now)
                            .atZone(java.time.ZoneId.systemDefault()).toLocalDate();
                    f.profection = Dispositor.profection(java.time.LocalDate.of(s.year, s.month, s.day), today, asc).line();
                }
            } catch (RuntimeException e) {
                f.profection = null;
            }
        }
        if (!f.ready) return f;

        List<TransitEngine.Transit> all = TransitEngine.find(s, now);
        f.total = all.size();
        TransitEngine.Transit bestSlow = null, bestFast = null;
        for (TransitEngine.Transit t : all) {
            if (!live(t)) continue;
            if (slow(t)) {
                if (bestSlow == null || score(t) < score(bestSlow)) bestSlow = t;
            } else if (bestFast == null || score(t) < score(bestFast)) {
                bestFast = t;
            }
        }
        f.today = today(s, all, now);
        if (bestSlow != null) {
            f.top = row(s, bestSlow, now);
        } else if (f.today != null) {
            // No slow transit live: the day's fast one moves up into the big slot, with its full timing
            f.top = row(s, f.today.t, now);
            f.today = null;
        } else if (bestFast != null) {
            f.top = row(s, bestFast, now);
        }
        busiest(f, all);
        return f;
    }

    private static Row row(Settings s, TransitEngine.Transit t, long now) {
        Row r = new Row();
        r.t = t;
        r.exactNow = t.isExact();
        time(s, r, now);
        return r;
    }

    // ---------- the "Today" line ----------

    /** The Sun, Moon, Mercury and Venus: their aspects pass in hours or days. */
    static boolean fast(int body) {
        return body == Ephemeris.SUN || body == Ephemeris.MOON || body == Ephemeris.MERCURY || body == Ephemeris.VENUS;
    }

    /** The body whose motion makes the aspect: the moving planet, or for two sky planets the faster. */
    static int mover(TransitEngine.Transit t) {
        return t.sky ? faster(t.transiting, t.natal) : t.transiting;
    }

    /** Mars and slower (Jupiter to Pluto, Chiron, the Node): these mark the season, so they get the big slot. */
    static boolean slow(TransitEngine.Transit t) {
        return !fast(mover(t));
    }

    /** When a row's aspect is (next) exact: now if it's exact now, else its exact time, else -1. */
    static long exactTime(Row r, long now) {
        return r.exactNow ? now : r.exactAt;
    }

    /**
     * The fast aspect for the "Today" line: of the fast aspects that are exact now or go exact before
     * midnight, the Sun, Mercury and Venus outrank the Moon (whose aspects come every couple of hours),
     * and a personal natal point outranks the rest; then the sooner exact time wins.
     */
    static Row today(Settings s, List<TransitEngine.Transit> all, long now) {
        long midnight = startOfDay(now) + DAY;
        Row best = null;
        for (TransitEngine.Transit t : all) {
            if (!live(t) || slow(t)) continue;
            Row r = new Row();
            r.t = t;
            r.exactNow = t.isExact();
            if (!r.exactNow) {
                time(s, r, now, midnight);
                if (r.exactAt < 0) continue;
            }
            if (best == null || todayRank(r, now) < todayRank(best, now)) best = r;
        }
        return best;
    }

    /** Lower comes first: strength (weight, ×1.5 for a personal natal point) decides, then the exact time. */
    static double todayRank(Row r, long now) {
        double w = weight(mover(r.t));
        if (!r.t.sky && personal(r.t.natal)) w *= 1.5;
        // Strength in whole steps first (a day has fewer than 10^5 seconds), then seconds until exact
        return -w * 1e6 + Math.max(0, exactTime(r, now) - now) / 1000.0;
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
        double w = weight(mover(t));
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
        int ka = slowRank(a), kb = slowRank(b);
        return ka <= kb ? a : b;
    }

    /** Chiron and the nodes (Rahu and Ketu) move about as slowly as Saturn. */
    private static int slowRank(int body) {
        return body == Ephemeris.CHIRON || body == Ephemeris.NODE || body == Ephemeris.KETU ? Ephemeris.SATURN : body;
    }

    /** Fills in when the aspect goes exact (if it does before leaving orb) and when it leaves orb. */
    static void time(Settings s, Row r, long now) {
        time(s, r, now, now + horizon(mover(r.t)));
    }

    /** The same, looking no further than {@code end}. */
    static void time(Settings s, Row r, long now, long end) {
        TransitEngine.Transit t = r.t;
        long step = step(mover(t));
        final double A = TransitEngine.ASPECT_ANGLES[t.aspect];
        final double allowed = t.maxOrb;
        Sky.F g = x -> Sky.exactFn(sep(s, t, x), A);
        Sky.F h = x -> Sky.orbFn(sep(s, t, x), A) - allowed;
        double gPrev = g.at(now);
        // While it's exact now, skip a crossing in the next few minutes: the widget already says "exact now".
        // (Exact now usually means just past exact, so there's no crossing ahead to skip.)
        boolean skipFirst = r.exactNow;
        // Step to the end itself too, so a crossing in the last part step (before midnight) isn't missed
        for (long prev = now; prev < end; ) {
            long x = Math.min(prev + step, end);
            double d = sep(s, t, x);
            double gCur = Sky.exactFn(d, A), orb = Sky.orbFn(d, A);
            if (orb > allowed) {
                r.endsAt = Sky.bisect(h, prev, x);
                return;
            }
            if ((gPrev < 0) != (gCur < 0) && orb < 10) {
                long at = Sky.bisect(g, prev, x);
                if (skipFirst && at - now <= TransitEngine.EXACT_EARLY + MIN) skipFirst = false;
                else if (r.exactAt < 0) r.exactAt = at;
            }
            gPrev = gCur;
            prev = x;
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
