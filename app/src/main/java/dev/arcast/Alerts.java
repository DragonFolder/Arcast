package dev.arcast;

/**
 * Which transit notifications make a sound. Pure rules, so they can be tested off the phone.
 *
 * Every aspect can alert twice: when it first shows up (within the notification orb) and when it
 * goes exact. On the first check after setup (or after notifications are turned back on), every
 * aspect already in effect would count as new, so that check is silent: the icons and any Exact
 * notes still show, without sound or a pop-up.
 *
 * Quiet alerts (part of the Quiet preset) keep one sound per aspect, at exact, and only from Mars
 * and slower planets. The Sun, Mercury, Venus and the Moon make several exact aspects a week,
 * so their Exact notes show silently.
 */
final class Alerts {
    private Alerts() {}

    /** Fast movers: they make most of the exact aspects (about 9 a week between them for a typical chart). */
    static boolean fast(int body) {
        return body == Ephemeris.MOON || body == Ephemeris.SUN || body == Ephemeris.MERCURY || body == Ephemeris.VENUS;
    }

    /** An aspect goes exact fast when its moving planet is fast; a sky aspect when either planet is. */
    static boolean fastAspect(TransitEngine.Transit t) {
        return fast(t.transiting) || (t.sky && fast(t.natal));
    }

    /** Whether an aspect that has just gone exact gets a sound and a pop-up. */
    static boolean exactSounds(Settings s, TransitEngine.Transit t, boolean firstCheck) {
        if (firstCheck) return false;
        return !s.quietAlerts || !fastAspect(t);
    }

    /** Whether a new aspect showing up in the status bar makes a sound. */
    static boolean newAspectSounds(Settings s, boolean firstCheck) {
        return !firstCheck && !s.quietAlerts;
    }
}
