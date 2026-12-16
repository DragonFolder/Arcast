package dev.arcast;

import java.util.List;
import java.util.function.LongFunction;
import java.util.function.Predicate;

/**
 * The words in a transit notification, kept short enough for one line each when the notification
 * is collapsed (title, then text). Pure Java, so the tests can check it.
 *
 * With names on (the default) the title reads in words, "Saturn ℞ □ natal Mars", and the text gives
 * the aspect and the symbols with houses and signs, "Square · applying · ♄4♈ ♂11♑", so the glyphs
 * are there to learn from. With names off the title is symbols only, "♄4♈ □ ♂11♑", and the text
 * is just "Square · applying". The expanded notification spells everything out in both modes.
 *
 * Each line is built from the fullest version down to the shortest, and the first one that
 * {@code fits} wins; Notifier measures with the phone's own notification text size.
 */
final class NotifText {
    private NotifText() {}

    /** Shorter names for the long points, so titles stay on one line. */
    static String shortName(int body) {
        switch (body) {
            case Ephemeris.NODE: return "Node";
            case Ephemeris.KETU: return "S. Node";
            case Ephemeris.ASC: return "Asc";
            case Ephemeris.MC: return "MC";
            default: return Ephemeris.NAMES[body];
        }
    }

    static String mover(TransitEngine.Transit t) {
        return shortName(t.transiting) + (t.retro ? " " + TransitEngine.RETRO : "");
    }

    /** The aspected point: "natal Mars", or a sky planet's bare name. */
    static String other(TransitEngine.Transit t, boolean capital) {
        String natal = t.sky ? "" : capital ? "Natal " : "natal ";
        return natal + shortName(t.natal) + (t.otherRetro ? " " + TransitEngine.RETRO : "");
    }

    private static String phase(TransitEngine.Transit t) {
        return t.isExact() ? "exact now" : t.applying ? "applying" : "separating";
    }

    /** The phase with the exact moment when it's coming up: "applying · exact 3:40 PM". */
    private static String phase(TransitEngine.Transit t, LongFunction<String> clock) {
        String when = exactWhen(t, clock);
        return phase(t) + (when.isEmpty() ? "" : " · " + when);
    }

    /** "exact 3:40 PM" (or "exact Thu 3:40 PM") for an applying aspect whose exact moment is known; else "". */
    static String exactWhen(TransitEngine.Transit t, LongFunction<String> clock) {
        if (clock == null || !t.applying || t.isExact() || t.exactAt < 0) return "";
        return "exact " + clock.apply(t.exactAt);
    }

    private static String pick(Predicate<String> fits, String... options) {
        for (String o : options) if (fits.test(o)) return o;
        return options[options.length - 1];
    }

    /** Title for one aspect. "Saturn ℞ □ natal Mars" (or "Natal Mars □ Saturn ℞" grouped by natal point). */
    static String title(TransitEngine.Transit t, boolean names, boolean houses, boolean natalFirst, Predicate<String> fits) {
        String symbols = t.symbolTitle(houses, natalFirst);
        if (!names) return pick(fits, symbols, t.symbolTitle(false, natalFirst));
        String a = TransitEngine.ASPECT_GLYPHS[t.aspect];
        String full = natalFirst ? other(t, true) + " " + a + " " + mover(t) : mover(t) + " " + a + " " + other(t, false);
        // Without "natal": only when even the full words don't fit (very narrow phones, big fonts).
        String bare = natalFirst ? shortName(t.natal) + " " + a + " " + mover(t)
                : mover(t) + " " + a + " " + shortName(t.natal);
        return pick(fits, full, bare, t.symbolTitle(false, natalFirst));
    }

    /** Collapsed text for one aspect: "Square · applying · ♄4♈ ♂11♑", "Exact now · square". */
    static String text(TransitEngine.Transit t, boolean names, boolean houses, boolean natalFirst, Predicate<String> fits) {
        return text(t, names, houses, natalFirst, fits, null);
    }

    /** The same, with the exact moment when it's coming up and fits: "Square · applying · exact 3:40 PM". */
    static String text(TransitEngine.Transit t, boolean names, boolean houses, boolean natalFirst, Predicate<String> fits,
                       LongFunction<String> clock) {
        String label = TransitEngine.ASPECT_LABELS[t.aspect];
        String core = t.isExact() ? "Exact now · " + label.toLowerCase(java.util.Locale.US)
                : label + " · " + phase(t);
        String when = exactWhen(t, clock);
        String timed = when.isEmpty() ? core : core + " · " + when;
        if (!names) return pick(fits, timed, core);
        String symbols = natalFirst
                ? TransitEngine.Transit.point(t.natal, t.otherLon, t.houseB, t.otherRetro, houses) + " "
                  + TransitEngine.Transit.point(t.transiting, t.transitLon, t.houseA, t.retro, houses)
                : TransitEngine.Transit.point(t.transiting, t.transitLon, t.houseA, t.retro, houses) + " "
                  + TransitEngine.Transit.point(t.natal, t.otherLon, t.houseB, t.otherRetro, houses);
        return pick(fits, timed + " · " + symbols, timed, core + " · " + symbols, core);
    }

    /** Expanded text for one aspect. */
    static String big(TransitEngine.Transit t, boolean names, boolean natalFirst) {
        return big(t, names, natalFirst, null);
    }

    /** The same, with the exact moment when it's coming up. */
    static String big(TransitEngine.Transit t, boolean names, boolean natalFirst, LongFunction<String> clock) {
        String when = exactWhen(t, clock);
        if (names) return t.sentence(natalFirst) + (when.isEmpty() ? "" : " · " + when) + "\n" + t.positions(natalFirst);
        String core = TransitEngine.ASPECT_LABELS[t.aspect] + " · " + phase(t, clock);
        String mov = Ephemeris.GLYPHS[t.transiting] + " " + Ephemeris.format(t.transitLon).trim();
        String oth = Ephemeris.GLYPHS[t.natal] + " " + Ephemeris.format(t.otherLon).trim();
        return core + "\n" + (natalFirst ? oth + " · " + mov : mov + " · " + oth);
    }

    /** Title for a point with several aspects: "Natal Mars · 3 aspects", "♂11♑ · 3 aspects". */
    static String groupTitle(TransitEngine.Transit top, int count, boolean names, boolean houses, boolean byNatal,
                             Predicate<String> fits) {
        String n = " · " + count + " aspects";
        if (names) {
            String who = byNatal ? other(top, true) : mover(top);
            return pick(fits, who + n, (byNatal ? shortName(top.natal) : shortName(top.transiting)) + n);
        }
        String who = byNatal ? (top.sky ? "" : "natal ") + top.otherPoint(houses) : top.movingPoint(houses);
        String whoShort = byNatal ? top.otherPoint(false) : top.movingPoint(false);
        return pick(fits, who + n, whoShort + n);
    }

    /**
     * Collapsed text for a group: its aspects, tightest first, as many as fit, then "+2 more".
     * Names on: "□ Saturn, △ Venus, +1 more". Names off: "□ ♄4♈, △ ♀5♉, +1 more".
     */
    static String groupText(List<TransitEngine.Transit> list, boolean names, boolean houses, boolean byNatal,
                            Predicate<String> fits) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            String item = item(list.get(i), names, houses, byNatal);
            String next = out.length() == 0 ? item : out + ", " + item;
            int left = list.size() - i - 1;
            String tail = left > 0 ? ", +" + left + " more" : "";
            if (i > 0 && !fits.test(next + tail)) {
                return out + ", +" + (list.size() - i) + " more";
            }
            out.setLength(0);
            out.append(next);
        }
        return out.toString();
    }

    /** One aspect inside a group, from the group's side: "□ Saturn ℞" (by natal point) or "□ natal Mars". */
    static String item(TransitEngine.Transit t, boolean names, boolean houses, boolean byNatal) {
        String a = TransitEngine.ASPECT_GLYPHS[t.aspect] + " ";
        if (names) return a + (byNatal ? mover(t) : other(t, false));
        return a + (byNatal ? t.movingPoint(houses) : t.otherPoint(houses));
    }

    /** One line per aspect in the expanded group: "□ Saturn ℞ · applying · ♄4♈" or "□ ♄4♈ · applying". */
    static String groupLine(TransitEngine.Transit t, boolean names, boolean houses, boolean byNatal) {
        return groupLine(t, names, houses, byNatal, null);
    }

    /** The same, with the exact moment when it's coming up: "□ Saturn · applying · exact 3:40 PM · ♄4♈". */
    static String groupLine(TransitEngine.Transit t, boolean names, boolean houses, boolean byNatal,
                            LongFunction<String> clock) {
        String sky = t.sky ? " (sky)" : "";
        if (names) {
            String pt = byNatal ? t.movingPoint(houses) : t.otherPoint(houses);
            return item(t, true, houses, byNatal) + " · " + phase(t, clock) + " · " + pt + sky;
        }
        return item(t, false, houses, byNatal) + " · " + phase(t, clock) + sky;
    }

    /** A clock time for a moment, with the weekday when it isn't today: "3:40 PM", "Thu 3:40 PM". */
    static String clockTime(long t, long now, java.text.DateFormat timeFormat) {
        java.util.Calendar a = java.util.Calendar.getInstance(), b = java.util.Calendar.getInstance();
        a.setTimeInMillis(t);
        b.setTimeInMillis(now);
        String hm = timeFormat.format(new java.util.Date(t));
        boolean today = a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR)
                && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR);
        if (today) return hm;
        return new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(new java.util.Date(t)) + " " + hm;
    }

    /** Rough one-line budget by characters, for tests and as a fallback when the phone can't be measured. */
    static Predicate<String> chars(int max) {
        return s -> s.replace("︎", "").codePointCount(0, s.replace("︎", "").length()) <= max;
    }
}
