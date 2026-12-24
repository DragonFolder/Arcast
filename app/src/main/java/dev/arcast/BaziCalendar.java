package dev.arcast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;
import java.util.TimeZone;

/**
 * The BaZi Upcoming tab's calendar math, pure Java: a month's day pillars with the solar terms that
 * start new BaZi months, and a BaZi year's twelve months (Li Chun to Li Chun). Marks say where a pillar
 * clashes or combines with your chart: its branch with your day or year branch, its stem with your
 * Day Master.
 */
final class BaziCalendar {
    private BaziCalendar() {}

    static final long DAY = Bazi.DAY;
    static final int CLASH = 1, COMBINE = 2;

    /** CLASH and/or COMBINE for a pillar against your chart (0 without a chart). */
    static int marks(Bazi.Chart ch, int pillar) {
        if (ch == null) return 0;
        int b = Bazi.branch(pillar), s = Bazi.stem(pillar);
        int dayB = Bazi.branch(ch.day), yearB = Bazi.branch(ch.year), dm = ch.dm();
        int m = 0;
        if (Bazi.clash(b, dayB) || Bazi.clash(b, yearB) || Bazi.stemClash(s, dm)) m |= CLASH;
        if (Bazi.combine(b, dayB) || Bazi.combine(b, yearB) || Bazi.stemCombine(s, dm)) m |= COMBINE;
        return m;
    }

    // ---------- a month of days ----------

    static final class Month {
        int year, month;            // month 0-based, as java.util.Calendar has it
        int days;
        int[] pillar, jie, officer, marks;   // index 1..days; jie is the BaZi month (0 = Tiger) the day counts in
        long[] termAt;              // the moment a new BaZi month starts on that day, or 0
    }

    /** Day pillars for a calendar month, by date (the pillar that holds most of the day). */
    static Month month(int year, int month, TimeZone tz, Bazi.Chart ch) {
        Month m = new Month();
        m.year = year;
        m.month = month;
        Calendar c = new GregorianCalendar(tz);
        c.clear();
        c.set(year, month, 1, 12, 0, 0);
        m.days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        int n = m.days + 1;
        m.pillar = new int[n];
        m.jie = new int[n];
        m.officer = new int[n];
        m.marks = new int[n];
        m.termAt = new long[n];
        long[] noon = new long[n];
        for (int d = 1; d <= m.days; d++) {
            c.set(Calendar.DAY_OF_MONTH, d);
            noon[d] = c.getTimeInMillis();
        }
        Calendar start = new GregorianCalendar(tz);
        start.clear();
        start.set(year, month, 1, 0, 0, 0);
        Calendar end = (Calendar) start.clone();
        end.add(Calendar.MONTH, 1);
        long from = start.getTimeInMillis(), to = end.getTimeInMillis();
        // The solar terms that fall in the month (one, now and then none or two)
        List<Long> terms = new ArrayList<>();
        for (long t = Bazi.termAfter(from - 1); t < to; t = Bazi.termAfter(t + 60_000L)) terms.add(t);
        int jie = Bazi.jieIndex(Bazi.sunLon(from));
        for (int d = 1; d <= m.days; d++) {
            long dayStart = noon[d] - 12 * Bazi.HOUR, dayEnd = noon[d] + 12 * Bazi.HOUR;
            for (long t : terms) {
                if (t >= dayStart && t < dayEnd) m.termAt[d] = t;
            }
            // A term's own day already counts in the new month, so its day officer repeats the day before's
            int k = jie;
            for (long t : terms) if (t < dayEnd) k = (k + 1) % 12;
            m.jie[d] = k;
            m.pillar[d] = Bazi.dayPillar(year, month + 1, d);
            m.officer[d] = Bazi.officer(Bazi.branch(m.pillar[d]), (k + 2) % 12);
            m.marks[d] = marks(ch, m.pillar[d]);
        }
        return m;
    }

    // ---------- a BaZi year of months ----------

    static final class Year {
        int solarYear;              // the year Li Chun falls in
        int pillar;                 // the year pillar
        final long[] start = new long[13];   // start[k] for month k (0 = Tiger), start[12] = the next Li Chun
        final int[] month = new int[12], marks = new int[12];
    }

    /** The solar year (by its Li Chun) that holds t. */
    static int solarYearAt(long t, TimeZone tz) {
        Calendar c = new GregorianCalendar(tz);
        c.setTimeInMillis(t);
        int y = c.get(Calendar.YEAR);
        return t < liChun(y) ? y - 1 : y;
    }

    /** Li Chun (the Sun at 315°) in a Gregorian year, about Feb 4. */
    static long liChun(int y) { return Bazi.crossing(315, guess(y, 0)); }

    private static long guess(int y, int k) {
        Calendar c = new GregorianCalendar(TimeZone.getTimeZone("UTC"));
        c.clear();
        c.set(y, Calendar.FEBRUARY, 4, 12, 0, 0);
        return c.getTimeInMillis() + Math.round(k * (Bazi.YEAR_DAYS / 12) * DAY);
    }

    static Year year(int solarYear, Bazi.Chart ch) {
        Year y = new Year();
        y.solarYear = solarYear;
        y.pillar = Bazi.yearPillar(solarYear);
        for (int k = 0; k < 12; k++) {
            y.start[k] = Bazi.crossing((315 + 30 * k) % 360, guess(solarYear, k));
            y.month[k] = Bazi.monthPillar(Bazi.stem(y.pillar), k);
            y.marks[k] = marks(ch, y.month[k]);
        }
        y.start[12] = liChun(solarYear + 1);
        return y;
    }

    /** The month (0–11) of this year running at t, or -1 when t is outside the year. */
    static int monthAt(Year y, long t) {
        for (int k = 0; k < 12; k++) if (t >= y.start[k] && t < y.start[k + 1]) return k;
        return -1;
    }
}
