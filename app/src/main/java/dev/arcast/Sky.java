package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Sky timing: upcoming events (stations, sign changes, lunations, eclipses, transits to your
 * chart beginning / going exact / ending), the void-of-course Moon, planetary days and hours,
 * sunrise and sunset, and the lunar phase.
 *
 * Event times are found by sampling and then bisecting to about a minute.
 */
public final class Sky {
    private Sky() {}

    private static final long MIN = 60_000L, HOUR = 3_600_000L, DAY = 86_400_000L;

    // ---------- events ----------

    public static final int STATION_R = 0, STATION_D = 1, INGRESS = 2, NEW_MOON = 3, FIRST_QUARTER = 4,
            FULL_MOON = 5, LAST_QUARTER = 6, SOLAR_ECLIPSE = 7, LUNAR_ECLIPSE = 8,
            TRANSIT_BEGIN = 9, TRANSIT_EXACT = 10, TRANSIT_END = 11, MOON_INGRESS = 12;

    public static final class Event implements Comparable<Event> {
        public long time;
        public int type;
        public int body = -1;       // planet (stations, ingresses, transits)
        public int sign = -1;       // sign entered, or the sign of a lunation / station
        public double lon = Double.NaN;
        public boolean retro;       // ingress made while retrograde (re-entering a sign)
        public int aspect = -1, natal = -1;   // transit events
        public int touches = -1;    // natal point within 2° of a station / lunation / eclipse

        @Override public int compareTo(Event o) { return Long.compare(time, o.time); }

        public boolean isSky() { return type != TRANSIT_BEGIN && type != TRANSIT_EXACT && type != TRANSIT_END; }

        /** Stable id, for "already notified" bookkeeping. */
        public String key() {
            return type + ":" + body + ":" + aspect + ":" + natal + ":" + (time / (6 * HOUR));
        }

        String deg() {
            if (Double.isNaN(lon)) return "";
            double d = lon % 30;
            int whole = (int) Math.floor(d);
            int m = (int) Math.floor((d - whole) * 60);
            return whole + "°" + Ephemeris.SIGN_GLYPHS[Ephemeris.signOf(lon)] + String.format(Locale.US, "%02d′", m);
        }

        private String touch() {
            return touches >= 0 ? " · on your natal " + Ephemeris.GLYPHS[touches] + " " + Ephemeris.NAMES[touches] : "";
        }

        /** Short symbol line, e.g. "♄ SD 3°♈12′" or "● 24°♐" or "♄ □ natal ♃". */
        public String symbols() {
            switch (type) {
                case STATION_R: return Ephemeris.GLYPHS[body] + " ℞ " + deg();
                case STATION_D: return Ephemeris.GLYPHS[body] + " D " + deg();
                case INGRESS:
                case MOON_INGRESS: return Ephemeris.GLYPHS[body] + " → " + Ephemeris.SIGN_GLYPHS[sign] + (retro ? " ℞" : "");
                case NEW_MOON: return "● " + deg();
                case FIRST_QUARTER: return "◐ " + deg();
                case FULL_MOON: return "○ " + deg();
                case LAST_QUARTER: return "◑ " + deg();
                case SOLAR_ECLIPSE: return "● ☉ eclipse " + deg();
                case LUNAR_ECLIPSE: return "○ ☽ eclipse " + deg();
                default:
                    return Ephemeris.GLYPHS[body] + " " + TransitEngine.ASPECT_GLYPHS[aspect] + " natal " + Ephemeris.GLYPHS[natal];
            }
        }

        /**
         * Title with planet names, for when names are on: "♄ Saturn ℞ 3°♈12′", "♃ Jupiter → ♋ Cancer",
         * "● New Moon 24°♐". Short enough for one line.
         */
        public String title(boolean names) {
            if (!names) return symbols();
            String g = body >= 0 ? Ephemeris.GLYPHS[body] + " " + NotifText.shortName(body) : "";
            switch (type) {
                case STATION_R: return g + " ℞ " + deg();
                case STATION_D: return g + " direct " + deg();
                case INGRESS:
                case MOON_INGRESS: return g + " → " + Ephemeris.SIGN_GLYPHS[sign] + " " + SIGN_NAMES[sign] + (retro ? " ℞" : "");
                case NEW_MOON: return "● New Moon " + deg();
                case FIRST_QUARTER: return "◐ First quarter " + deg();
                case FULL_MOON: return "○ Full Moon " + deg();
                case LAST_QUARTER: return "◑ Last quarter " + deg();
                default: return symbols();
            }
        }

        /** Words, e.g. "Saturn stations direct at 3°♈12′ · on your natal AC Ascendant". */
        public String text() {
            String name = body >= 0 ? Ephemeris.NAMES[body] : "";
            switch (type) {
                case STATION_R: return name + " stations retrograde at " + deg() + touch();
                case STATION_D: return name + " stations direct at " + deg() + touch();
                case INGRESS:
                case MOON_INGRESS:
                    return name + (retro ? " (℞) moves back into " : " enters ") + SIGN_NAMES[sign];
                case NEW_MOON: return "New Moon at " + deg() + touch();
                case FIRST_QUARTER: return "First quarter Moon at " + deg();
                case FULL_MOON: return "Full Moon at " + deg() + touch();
                case LAST_QUARTER: return "Last quarter Moon at " + deg();
                case SOLAR_ECLIPSE: return "Solar eclipse (at the New Moon) at " + deg() + touch();
                case LUNAR_ECLIPSE: return "Lunar eclipse (at the Full Moon) at " + deg() + touch();
                default:
                    String what = name + " " + TransitEngine.ASPECT_NAMES[aspect] + " natal " + Ephemeris.NAMES[natal];
                    return type == TRANSIT_BEGIN ? what + " · comes into orb"
                            : type == TRANSIT_END ? what + " · leaves orb" : what + " · exact";
            }
        }
    }

    public static final String[] SIGN_NAMES = {"Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra",
            "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"};

    /** Signed difference a − b, wrapped to (−180, 180]. */
    static double wrap(double x) {
        x = ((x % 360.0) + 360.0) % 360.0;
        return x > 180 ? x - 360 : x;
    }

    private static double rev(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }

    /** A function of time whose sign change marks an event. */
    interface F { double at(long t); }

    /** Bisects a sign change of f between a and b (f(a), f(b) of opposite sign) to ~30 s. */
    static long bisect(F f, long a, long b) {
        double fa = f.at(a);
        while (b - a > 30_000L) {
            long m = (a + b) / 2;
            double fm = f.at(m);
            if ((fm < 0) == (fa < 0)) { a = m; fa = fm; } else b = m;
        }
        return (a + b) / 2;
    }

    static double lonOf(Settings s, int body, long t) {
        return TransitEngine.skyPoints(s, t)[body];
    }

    /** Apparent daily motion (degrees per day, negative when retrograde). */
    static double speed(Settings s, int body, long t) {
        return wrap(lonOf(s, body, t + 6 * HOUR) - lonOf(s, body, t - 6 * HOUR)) * 2;
    }

    private static final int[] STATION_BODIES = {Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS,
            Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.URANUS, Ephemeris.NEPTUNE, Ephemeris.PLUTO, Ephemeris.CHIRON};
    private static final int[] INGRESS_BODIES = {Ephemeris.SUN, Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS,
            Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.URANUS, Ephemeris.NEPTUNE, Ephemeris.PLUTO, Ephemeris.CHIRON};

    /** Jupiter to Pluto: the planets whose sign changes are rare enough to mark on the calendars (0.54). */
    public static boolean outer(int body) { return body >= Ephemeris.JUPITER && body <= Ephemeris.PLUTO; }

    /** A sign change by Jupiter, Saturn, Uranus, Neptune or Pluto (retrograde re-entries included). */
    public static boolean outerIngress(Event e) { return e.type == INGRESS && outer(e.body); }

    /** The outer planets' sign changes between from and to (in the chart's zodiac, sidereal in Vedic). */
    public static List<Event> outerIngresses(Settings s, long from, long to) {
        List<Event> out = new ArrayList<>();
        for (Event e : ingresses(s, from, to, false)) if (outerIngress(e)) out.add(e);
        Collections.sort(out);
        return out;
    }

    /** Is this one of the slow planets (Jupiter–Pluto, Chiron)? */
    public static boolean slow(int body) {
        return (body >= Ephemeris.JUPITER && body <= Ephemeris.PLUTO) || body == Ephemeris.CHIRON
                || body == Ephemeris.NODE || body == Ephemeris.KETU;
    }

    /** Natal point (planets and angles) within 2° of lon, or -1. */
    private static int touching(double lon, double[] natal) {
        if (natal == null) return -1;
        int best = -1;
        double bestOrb = 2.0;
        for (int n = 0; n < natal.length; n++) {
            if (Double.isNaN(natal[n])) continue;
            double o = Math.abs(wrap(lon - natal[n]));
            if (o <= bestOrb) { bestOrb = o; best = n; }
        }
        return best;
    }

    public static List<Event> stations(Settings s, long from, long to) {
        List<Event> out = new ArrayList<>();
        double[] natal = s.hasBirth() ? TransitEngine.natalPoints(s) : null;
        for (int b : STATION_BODIES) {
            if (!TransitEngine.uses(s, b)) continue;
            final int body = b;
            F v = t -> speed(s, body, t);
            long step = 12 * HOUR;
            double prev = v.at(from);
            for (long t = from + step; t <= to + step; t += step) {
                double cur = v.at(t);
                if ((prev < 0) != (cur < 0)) {
                    Event e = new Event();
                    e.time = bisect(v, t - step, t);
                    e.type = prev > 0 ? STATION_R : STATION_D;
                    e.body = body;
                    e.lon = lonOf(s, body, e.time);
                    e.sign = Ephemeris.signOf(e.lon);
                    e.touches = touching(e.lon, natal);
                    if (e.time >= from && e.time <= to) out.add(e);
                }
                prev = cur;
            }
        }
        return out;
    }

    /** Sign changes. Includes the Moon only when asked (it changes sign every 2–3 days). */
    public static List<Event> ingresses(Settings s, long from, long to, boolean withMoon) {
        List<Event> out = new ArrayList<>();
        List<Integer> bodies = new ArrayList<>();
        for (int b : INGRESS_BODIES) if (TransitEngine.uses(s, b)) bodies.add(b);
        if (withMoon) bodies.add(Ephemeris.MOON);
        for (int body : bodies) {
            long step = body == Ephemeris.MOON ? 2 * HOUR : slow(body) ? DAY : 6 * HOUR;
            double prevLon = lonOf(s, body, from);
            for (long t = from + step; t <= to + step; t += step) {
                double lon = lonOf(s, body, t);
                int a = Ephemeris.signOf(prevLon), b = Ephemeris.signOf(lon);
                if (a != b) {
                    double moved = wrap(lon - prevLon);
                    // forwards it crosses the start of the new sign b; backwards, the start of a. Either way it enters b.
                    int entered = b;
                    double boundary = moved >= 0 ? b * 30.0 : a * 30.0;
                    final double bd = boundary;
                    final int bb = body;
                    Event e = new Event();
                    e.time = bisect(x -> wrap(lonOf(s, bb, x) - bd), t - step, t);
                    e.type = body == Ephemeris.MOON ? MOON_INGRESS : INGRESS;
                    e.body = body;
                    e.sign = entered;
                    e.retro = moved < 0;
                    e.lon = bd;
                    if (e.time >= from && e.time <= to) out.add(e);
                }
                prevLon = lon;
            }
        }
        return out;
    }

    /** Moon–Sun elongation, 0–360 (zodiac-independent). */
    static double elongation(long t) {
        double[] p = Ephemeris.positions(t);
        return rev(p[Ephemeris.MOON] - p[Ephemeris.SUN]);
    }

    /** New, quarter and full Moons, flagged as eclipses when near the lunar nodes. */
    public static List<Event> lunations(Settings s, long from, long to, boolean quarters) {
        List<Event> out = new ArrayList<>();
        double[] natal = s.hasBirth() ? TransitEngine.natalPoints(s) : null;
        long step = 6 * HOUR;
        double prev = elongation(from);
        for (long t = from + step; t <= to + step; t += step) {
            double cur = elongation(t);
            int qa = (int) (prev / 90), qb = (int) (cur / 90);
            if (qa != qb) {
                final double target = qb * 90.0;
                long when = bisect(x -> wrap(elongation(x) - target), t - step, t);
                int type = qb == 0 ? NEW_MOON : qb == 1 ? FIRST_QUARTER : qb == 2 ? FULL_MOON : LAST_QUARTER;
                if ((type == FIRST_QUARTER || type == LAST_QUARTER) && !quarters) { prev = cur; continue; }
                Event e = new Event();
                e.time = when;
                e.type = type;
                e.lon = lonOf(s, Ephemeris.MOON, when);
                e.sign = Ephemeris.signOf(e.lon);
                if (type == NEW_MOON || type == FULL_MOON) {
                    // Eclipse when the Sun is near a lunar node (mean node, tropical; the zodiac doesn't matter)
                    double[] p = Ephemeris.positions(when);
                    double nodeDist = Math.abs(wrap(p[Ephemeris.SUN] - p[Ephemeris.NODE]));
                    nodeDist = Math.min(nodeDist, 180 - nodeDist);
                    if (type == NEW_MOON && nodeDist < SOLAR_LIMIT) e.type = SOLAR_ECLIPSE;
                    if (type == FULL_MOON && nodeDist < LUNAR_LIMIT) e.type = LUNAR_ECLIPSE;
                    e.touches = touching(e.lon, natal);
                }
                if (e.time >= from && e.time <= to) out.add(e);
            }
            prev = cur;
        }
        return out;
    }

    /** Sun–node distance limits for eclipses (degrees). Lunar includes penumbral eclipses. */
    static final double SOLAR_LIMIT = 17.0, LUNAR_LIMIT = 16.0;

    /**
     * Transits to your natal chart (not the Moon) within [from, to]. Slow planets get
     * "comes into orb", "exact" and "leaves orb"; Sun–Mars only "exact", to keep the list short.
     */
    public static List<Event> transits(Settings s, long from, long to) {
        List<Event> out = new ArrayList<>();
        if (!s.hasBirth()) return out;
        double[] natal = TransitEngine.natalPoints(s);
        long step = 6 * HOUR;
        int n = (int) ((to - from) / step) + 2;
        double[][] pos = new double[n][];
        long[] times = new long[n];
        for (int i = 0; i < n; i++) {
            times[i] = from + i * step;
            pos[i] = TransitEngine.skyPoints(s, times[i]);
        }
        for (int body : TransitEngine.movers(s)) {
            if (body == Ephemeris.MOON) continue;
            double limit = TransitEngine.orbLimit(s, body);
            for (int pt = 0; pt < natal.length; pt++) {
                if (Double.isNaN(natal[pt])) continue;
                final double np = natal[pt];
                for (int a : TransitEngine.aspectsOf(s, body)) {
                    final double A = TransitEngine.ASPECT_ANGLES[a];
                    final double allowed = TransitEngine.allowed(a, limit);
                    final int bb = body;
                    // exact: sign change of g; orb edge: sign change of h
                    F g = t -> exactFn(wrap(lonOf(s, bb, t) - np), A);
                    F h = t -> orbFn(wrap(lonOf(s, bb, t) - np), A) - allowed;
                    double gPrev = exactFn(wrap(pos[0][body] - np), A);
                    double hPrev = orbFn(wrap(pos[0][body] - np), A) - allowed;
                    for (int i = 1; i < n; i++) {
                        double d = wrap(pos[i][body] - np);
                        double gCur = exactFn(d, A), hCur = orbFn(d, A) - allowed;
                        // exact crossing: only where the orb is small (rules out the far side of the wrap)
                        if ((gPrev < 0) != (gCur < 0) && orbFn(d, A) < 10) {
                            add(out, s, bisect(g, times[i - 1], times[i]), TRANSIT_EXACT, body, a, pt, from, to);
                        }
                        if (slow(body) && (hPrev < 0) != (hCur < 0)) {
                            long when = bisect(h, times[i - 1], times[i]);
                            add(out, s, when, hCur < 0 ? TRANSIT_BEGIN : TRANSIT_END, body, a, pt, from, to);
                        }
                        gPrev = gCur;
                        hPrev = hCur;
                    }
                }
            }
        }
        return out;
    }

    private static void add(List<Event> out, Settings s, long when, int type, int body, int a, int pt, long from, long to) {
        if (when < from || when > to) return;
        Event e = new Event();
        e.time = when;
        e.type = type;
        e.body = body;
        e.aspect = a;
        e.natal = pt;
        e.lon = lonOf(s, body, when);
        out.add(e);
    }

    /** Changes sign at the exact aspect, for a signed separation d (−180..180] and aspect angle A. */
    static double exactFn(double d, double A) {
        if (A < 0) return wrap(d - A);          // one-way (Vedic) aspect to the point -A degrees ahead
        if (A == 0) return d;
        if (A == 180) return wrap(d - 180);
        return Math.abs(d) - A;
    }

    /** Distance from the exact aspect, in degrees. */
    static double orbFn(double d, double A) {
        if (A < 0) return Math.abs(wrap(d - A));
        if (A == 0) return Math.abs(d);
        if (A == 180) return 180 - Math.abs(d);
        return Math.abs(Math.abs(d) - A);
    }

    /** Everything, sorted by time. */
    public static List<Event> upcoming(Settings s, long from, long to) {
        List<Event> all = new ArrayList<>();
        all.addAll(stations(s, from, to));
        all.addAll(ingresses(s, from, to, false));
        all.addAll(lunations(s, from, to, true));
        all.addAll(transits(s, from, to));
        Collections.sort(all);
        return all;
    }

    // ---------- void-of-course Moon ----------

    /** {voidStart, voidEnd (= Moon's next ingress), sign entered} for the current or next void period. */
    public static long[] voidOfCourse(Settings s, long now, boolean modern) {
        List<Event> ing = ingresses(s, now - 3 * DAY, now + 4 * DAY, true);
        long prevIn = Long.MIN_VALUE, nextIn = Long.MAX_VALUE;
        int nextSign = -1;
        for (Event e : ing) {
            if (e.body != Ephemeris.MOON) continue;
            if (e.time <= now) prevIn = e.time;
            else if (e.time < nextIn) { nextIn = e.time; nextSign = e.sign; }
        }
        if (prevIn == Long.MIN_VALUE || nextIn == Long.MAX_VALUE) return null;
        long last = lastMoonAspect(s, prevIn, nextIn, modern);
        long start = last > 0 ? last : prevIn;
        return new long[]{start, nextIn, nextSign};
    }

    private static long lastMoonAspect(Settings s, long a, long b, boolean modern) {
        int maxBody = modern ? Ephemeris.PLUTO : Ephemeris.SATURN;
        long step = HOUR;
        long last = -1;
        for (int p = Ephemeris.SUN; p <= maxBody; p++) {
            if (p == Ephemeris.MOON) continue;
            final int pp = p;
            for (int k = 0; k < 5; k++) {
                final double A = TransitEngine.ASPECT_ANGLES[k];
                F g = t -> {
                    double[] x = Ephemeris.positions(t);
                    return exactFn(wrap(x[Ephemeris.MOON] - x[pp]), A);
                };
                F o = t -> {
                    double[] x = Ephemeris.positions(t);
                    return orbFn(wrap(x[Ephemeris.MOON] - x[pp]), A);
                };
                double prev = g.at(a);
                long t0 = a;
                while (t0 < b) {
                    long tt = Math.min(t0 + step, b - 1000);   // the last, partial step too (stop just short of the ingress)
                    if (tt <= t0) break;
                    double cur = g.at(tt);
                    if ((prev < 0) != (cur < 0) && o.at(tt) < 20) {
                        long when = bisect(g, t0, tt);
                        if (when > last) last = when;
                    }
                    prev = cur;
                    t0 = tt;
                }
            }
        }
        return last;
    }

    // ---------- Sun: rising and setting ----------

    /** Sun's altitude (degrees) at a place. */
    static double sunAltitude(long t, double lat, double lonEast) {
        double jd = Ephemeris.julianDay(t);
        double T = (jd - 2451545.0) / 36525.0;
        double lam = Math.toRadians(Ephemeris.positions(t)[Ephemeris.SUN]);
        double eps = Math.toRadians(23.4392911 - 0.0130042 * T);
        double ra = Math.atan2(Math.cos(eps) * Math.sin(lam), Math.cos(lam));
        double dec = Math.asin(Math.sin(eps) * Math.sin(lam));
        double gmst = 280.46061837 + 360.98564736629 * (jd - 2451545.0) + 0.000387933 * T * T;
        double ha = Math.toRadians(rev(gmst + lonEast)) - ra;
        double phi = Math.toRadians(lat);
        return Math.toDegrees(Math.asin(Math.sin(phi) * Math.sin(dec) + Math.cos(phi) * Math.cos(dec) * Math.cos(ha)));
    }

    /** Sunrise (rising = true) or sunset times in [from, to], with the usual −0.833° horizon. */
    public static List<Long> sunEvents(double lat, double lonEast, long from, long to, boolean rising) {
        List<Long> out = new ArrayList<>();
        long step = 20 * MIN;
        F f = t -> sunAltitude(t, lat, lonEast) + 0.833;
        double prev = f.at(from);
        for (long t = from + step; t <= to; t += step) {
            double cur = f.at(t);
            if ((prev < 0) != (cur < 0) && (cur > prev) == rising) out.add(bisect(f, t - step, t));
            prev = cur;
        }
        return out;
    }

    // ---------- planetary days and hours ----------

    /** Chaldean order, slowest to fastest. */
    public static final int[] CHALDEAN = {Ephemeris.SATURN, Ephemeris.JUPITER, Ephemeris.MARS, Ephemeris.SUN,
            Ephemeris.VENUS, Ephemeris.MERCURY, Ephemeris.MOON};
    /** Day rulers, Sunday first. */
    public static final int[] DAY_RULERS = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN};

    public static final class Hour {
        public int dayRuler, ruler, number;  // number 1–12 by day, 13–24 by night
        public boolean night;
        public long start, end;
        public long sunrise, sunset;
        /**
         * No sunrise or sunset that day (midnight Sun or polar night): the day is taken as 6 AM to
         * 6 PM local mean solar time, the usual stand-in, and the hours come from that.
         */
        public boolean fixed;
    }

    /**
     * The planetary hour at a time and place. Where the Sun doesn't rise or set (near the poles) it
     * falls back to a 6 AM–6 PM local mean solar day, marked {@link Hour#fixed}; null only with no place.
     */
    public static Hour planetaryHour(long now, double lat, double lonEast) {
        if (Double.isNaN(lat) || Double.isNaN(lonEast)) return null;
        Hour h = sunHour(now, lat, lonEast);
        return h != null ? h : fixedHour(now, lonEast);
    }

    /** The 6 AM–6 PM local mean solar day around {@code now} (for days with no sunrise or sunset). */
    public static Hour fixedHour(long now, double lonEast) {
        long shift = Math.round(lonEast * 240_000.0);          // local mean time minus UTC
        long local = now + shift;
        long rise = Math.floorDiv(local, DAY) * DAY + 6 * HOUR - shift;
        if (now < rise) rise -= DAY;
        return hourFrom(now, rise, rise + 12 * HOUR, rise + DAY, lonEast, true);
    }

    /** From real sunrise and sunset, or null where the Sun doesn't rise or set around then. */
    static Hour sunHour(long now, double lat, double lonEast) {
        List<Long> rises = sunEvents(lat, lonEast, now - 2 * DAY, now + 2 * DAY, true);
        List<Long> sets = sunEvents(lat, lonEast, now - 2 * DAY, now + 2 * DAY, false);
        long rise = Long.MIN_VALUE;
        for (long r : rises) if (r <= now) rise = r;
        if (rise == Long.MIN_VALUE) return null;
        long set = Long.MAX_VALUE, nextRise = Long.MAX_VALUE;
        for (long x : sets) if (x > rise) { set = x; break; }
        for (long r : rises) if (r > rise) { nextRise = r; break; }
        if (set == Long.MAX_VALUE || nextRise == Long.MAX_VALUE || set > nextRise) return null;
        return hourFrom(now, rise, set, nextRise, lonEast, false);
    }

    private static Hour hourFrom(long now, long rise, long set, long nextRise, double lonEast, boolean fixed) {
        Hour h = new Hour();
        h.fixed = fixed;
        h.sunrise = rise;
        h.sunset = set;
        // weekday of the sunrise, in local mean time at this longitude
        double jdLocal = Ephemeris.julianDay(rise) + lonEast / 360.0;
        int weekday = (int) (((Math.floor(jdLocal + 1.5) % 7) + 7) % 7);   // 0 = Sunday
        h.dayRuler = DAY_RULERS[weekday];
        int idx;
        if (now < set) {
            long len = (set - rise) / 12;
            idx = (int) Math.min(11, (now - rise) / len);
            h.start = rise + idx * len;
            h.end = idx == 11 ? set : h.start + len;
        } else {
            long len = (nextRise - set) / 12;
            int k = (int) Math.min(11, (now - set) / len);
            idx = 12 + k;
            h.start = set + k * len;
            h.end = k == 11 ? nextRise : h.start + len;
            h.night = true;
        }
        h.number = idx + 1;
        int first = 0;
        for (int i = 0; i < 7; i++) if (CHALDEAN[i] == h.dayRuler) first = i;
        h.ruler = CHALDEAN[(first + idx) % 7];
        return h;
    }

    // ---------- lunar phase ----------

    /** The eight phases of the lunation cycle, by Moon–Sun elongation in 45° steps. */
    public static final String[] PHASES = {"New Moon", "Crescent", "First Quarter", "Gibbous", "Full Moon",
            "Disseminating", "Last Quarter", "Balsamic"};
    public static final String[] PHASE_GLYPHS = {"🌑", "🌒", "🌓", "🌔", "🌕", "🌖", "🌗", "🌘"};

    public static int phaseIndex(long t) { return (int) (elongation(t) / 45.0) % 8; }

    /** Lit fraction of the Moon, 0–1. */
    public static double illumination(long t) {
        return (1 - Math.cos(Math.toRadians(elongation(t)))) / 2;
    }
}
