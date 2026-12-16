package dev.arcast;

import java.util.Calendar;

/**
 * Angel numbers on the widget's clock: the minutes when the time reads as one of them, so the
 * clock can glow. Always counted the 12-hour way, so 1:11, 2:22, 3:33, 4:44, 5:55, 11:11, 12:12 and
 * 12:34 glow both AM and PM, even on a phone set to 24-hour time (13:11 glows as 1:11 PM). On a
 * 24-hour clock 22:22 glows too, since that's what the clock shows. Pure Java, so it can be tested
 * on the JVM.
 */
final class Angel {
    private Angel() {}

    static final long MINUTE = 60_000L;

    /** The hour on a 12-hour clock, 1–12. */
    static int hour12(int hour24) {
        int h = hour24 % 12;
        return h == 0 ? 12 : h;
    }

    /** The digits of the 12-hour time, without the colon: "111" for 1:11, "1234" for 12:34. */
    static String digits(int hour24, int minute) {
        return hour12(hour24) + (minute < 10 ? "0" : "") + minute;
    }

    /**
     * Whether hour24:minute is an angel number. The 12-hour set counts on every phone; is24 (the
     * phone shows 24-hour time) only adds 22:22.
     */
    static boolean isAngel(int hour24, int minute, boolean is24) {
        if (is24 && hour24 == 22 && minute == 22) return true;
        String d = digits(hour24, minute);
        if (d.equals("1212") || d.equals("1234")) return true;
        char c = d.charAt(0);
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
