package dev.arcast;

import java.util.Calendar;

/**
 * Angel numbers on the widget's clock: the minutes when the time on the phone's clock reads as one
 * of them, so the clock can glow. Repeating digits (1:11, 2:22, 3:33, 4:44, 5:55, 11:11, and 22:22
 * on a 24-hour clock) plus 12:12 and 12:34, as the clock shows them (12- or 24-hour). Pure Java,
 * so it can be tested on the JVM.
 */
final class Angel {
    private Angel() {}

    static final long MINUTE = 60_000L;

    /** The hour as the clock shows it: 0–23 on a 24-hour clock, 1–12 otherwise. */
    static int shownHour(int hour24, boolean is24) {
        if (is24) return hour24;
        int h = hour24 % 12;
        return h == 0 ? 12 : h;
    }

    /** The digits the clock shows, without the colon: "111" for 1:11, "1234" for 12:34. */
    static String digits(int hour24, int minute, boolean is24) {
        return shownHour(hour24, is24) + (minute < 10 ? "0" : "") + minute;
    }

    static boolean isAngel(int hour24, int minute, boolean is24) {
        String d = digits(hour24, minute, is24);
        if (d.equals("1212") || d.equals("1234")) return true;
        char c = d.charAt(0);
        if (d.length() < 3 || c == '0') return false;    // 0:00 on a 24-hour clock isn't one
        for (int i = 1; i < d.length(); i++) if (d.charAt(i) != c) return false;
        return true;
    }

    /** Whether the clock shows an angel number at time t (in the phone's time zone). */
    static boolean at(long t, boolean is24) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        return isAngel(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), is24);
    }

    /** The start of the minute that holds t. */
    static long minuteStart(long t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /**
     * When the glow should next change: the end of this angel minute while it's glowing, else the
     * start of the next angel minute (at most a few hours away).
     */
    static long nextChange(long t, boolean is24) {
        long m = minuteStart(t);
        if (at(t, is24)) return m + MINUTE;
        for (long x = m + MINUTE; x <= m + 25 * 60 * MINUTE; x += MINUTE) {
            if (at(x, is24)) return x;
        }
        return m + 25 * 60 * MINUTE;   // can't happen: there's one every few hours
    }
}
