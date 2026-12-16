package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;

/** Short keywords for planets, points and aspects, and your own notes on each transit combination. */
public final class Meanings {
    private Meanings() {}

    /** Indexed like Ephemeris (Sun … Pluto, Node, AC, MC, Chiron). */
    public static final String[] POINT = {
            "identity, vitality, purpose",
            "feelings, needs, home, the body's rhythms",
            "thinking, speech, learning, messages",
            "love, pleasure, beauty, values, money",
            "drive, desire, courage, conflict",
            "growth, faith, luck, generosity",
            "structure, limits, duty, time, maturity",
            "change, surprise, freedom, awakening",
            "dreams, intuition, dissolving, confusion",
            "power, depth, endings, transformation",
            "path, calling, what you're growing toward",
            "self, body, how you meet the world",
            "career, reputation, public direction",
            "old wounds, healing, teaching from experience",
            "letting go, past patterns, detachment",
    };

    /** Indexed like TransitEngine aspects. */
    public static final String[] ASPECT = {
            "merges with, intensifies",
            "opens doors for, if you act",
            "challenges, pushes to act",
            "flows easily with, supports",
            "pulls against, asks for balance",
            "adjusts awkwardly with",
            "creates friction with",
            "unsettles, demands effort from",
            "asks for adjustment with",
            "slow pressure, effort, patience (Saturn)",
            "heat, drive, sometimes conflict (Mars)",
            "grace and growth (Jupiter), or fixation (the nodes)",
            "looks straight at, acts fully on",
            "intensity, sudden turns (Mars)",
            "grace and growth (Jupiter), or fixation (the nodes)",
            "weight, duty, delay (Saturn)",
    };

    /** What a moving body does to whatever it touches, for the plain reading. Indexed like Ephemeris. */
    private static final String[] FORCE = {
            "The Sun shines a light on",
            "The Moon stirs up feelings around",
            "Mercury brings thoughts, talks and messages to",
            "Venus brings warmth, pleasure and ease to",
            "Mars brings energy, heat and drive to",
            "Jupiter brings growth and opportunity to",
            "Saturn brings structure, tests and slow work to",
            "Uranus brings change and surprises to",
            "Neptune softens and blurs",
            "Pluto brings deep, lasting change to",
            "The North Node pulls you to grow through",
            "", "", // Ascendant and Midheaven don't move
            "Chiron touches old hurts around",
            "The South Node loosens your hold on",
    };

    /** What a point stands for, in a few plain words. Indexed like Ephemeris. */
    private static final String[] THEME = {
            "sense of self and purpose",
            "feelings and needs",
            "way of thinking and talking",
            "love, pleasure and what you value",
            "drive and courage",
            "growth and faith",
            "structure and responsibilities",
            "need for freedom and change",
            "dreams and intuition",
            "power and deep change",
            "path and calling",
            "self-image and how you meet the world",
            "career and reputation",
            "old wounds and healing",
            "past patterns and what you're letting go of",
    };

    /** How each aspect plays out, as a sentence (Western aspects). */
    private static final String[] HOW = {
            "The two merge, so it's felt strongly, for better or worse.",
            "It's an opening: it helps if you act on it.",
            "It's friction that pushes you to act and adjust.",
            "It flows easily, so things here come more naturally.",
            "It pulls the other way, asking you to find a balance, often through other people.",
            "It's a mild nudge; small adjustments help.",
            "It's a minor irritation that asks for a small fix.",
            "It's restless pressure that asks for effort.",
            "The two don't fit easily, so it takes some adjusting.",
    };

    /**
     * A short plain reading of a transit, e.g. "Saturn brings structure, tests and slow work to
     * your natal Mars: your drive and courage. It's friction that pushes you to act and adjust.
     * It's building toward exact. A slow transit: it sets the tone for weeks or months."
     */
    public static String explain(TransitEngine.Transit t) {
        int m = t.transiting, p = t.natal;
        StringBuilder b = new StringBuilder();
        String force = m < FORCE.length && !FORCE[m].isEmpty() ? FORCE[m] : Ephemeris.NAMES[m] + " touches";
        if (t.sky) {
            b.append(force).append(' ').append(the(p)).append("'s ").append(THEME[p])
                    .append(" in the sky. It's in the air for everyone; notice where it shows up for you.");
        } else {
            b.append(force).append(" your natal ").append(Ephemeris.NAMES[p]).append(": your ").append(THEME[p]).append('.');
        }
        b.append(' ').append(how(t));
        b.append(' ').append(t.isExact() ? "It's exact now, so it's at its strongest."
                : t.applying ? "It's building toward exact." : "It's easing off now.");
        b.append(' ').append(pace(m));
        return b.toString();
    }

    private static String how(TransitEngine.Transit t) {
        if (t.aspect < TransitEngine.FIRST_VEDIC) return HOW[t.aspect];
        String who = the(t.transiting);
        String who0 = Character.toUpperCase(who.charAt(0)) + who.substring(1);
        String kind = benefic(t.transiting)
                ? who0 + " is a natural benefic in Vedic astrology, so its aspect supports and protects what it touches."
                : who0 + " is a natural malefic in Vedic astrology, so its aspect puts pressure on what it touches.";
        if (t.aspect == 0) return "The two sit together and act as one. " + kind;
        if (t.aspect == TransitEngine.V_7TH) return "It's the full 7th aspect, which every planet casts. " + kind;
        return "It's one of " + who + "'s special aspects, as strong as its 7th. " + kind;
    }

    /** A body's name as it reads mid-sentence: "the Sun", "the North Node", "Mars". */
    private static String the(int body) {
        String n = Ephemeris.NAMES[body];
        return body == Ephemeris.SUN || body == Ephemeris.MOON || body == Ephemeris.NODE || body == Ephemeris.KETU
                ? "the " + n : n;
    }

    /** Vedic natural benefics: Jupiter, Venus, Mercury and the Moon. */
    private static boolean benefic(int body) {
        return body == Ephemeris.JUPITER || body == Ephemeris.VENUS || body == Ephemeris.MERCURY || body == Ephemeris.MOON;
    }

    private static String pace(int body) {
        if (body == Ephemeris.MOON) return "The Moon moves fast: this passes in hours.";
        if (body == Ephemeris.SUN || body == Ephemeris.MERCURY || body == Ephemeris.VENUS) return "A fast transit: it passes in a few days.";
        if (body == Ephemeris.MARS) return "Mars stays in orb for days, longer near a station.";
        return "A slow transit: it sets the tone for weeks or months.";
    }

    /** "Saturn (structure, limits…) squares → challenges, pushes to act → natal Jupiter (growth, faith…)". */
    public static String of(TransitEngine.Transit t) {
        return Ephemeris.GLYPHS[t.transiting] + " " + Ephemeris.NAMES[t.transiting] + ": " + POINT[t.transiting] + "\n"
                + TransitEngine.ASPECT_GLYPHS[t.aspect] + " " + TransitEngine.ASPECT_LABELS[t.aspect] + ": " + ASPECT[t.aspect] + "\n"
                + (t.sky ? "" : "natal ") + Ephemeris.GLYPHS[t.natal] + " " + Ephemeris.NAMES[t.natal] + ": " + POINT[t.natal];
    }

    // ---------- your notes ----------

    private static final String FILE = "notes";

    /** One note per combination (planet, aspect, point), so it comes back each time that transit returns. */
    public static String noteKey(TransitEngine.Transit t) {
        return (t.sky ? "s" : "n") + t.transiting + "-" + t.aspect + "-" + t.natal;
    }

    public static String note(Context c, TransitEngine.Transit t) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(noteKey(t), "");
    }

    public static void setNote(Context c, TransitEngine.Transit t, String text) {
        SharedPreferences.Editor e = c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit();
        if (text == null || text.trim().isEmpty()) e.remove(noteKey(t));
        else e.putString(noteKey(t), text.trim());
        e.apply();
    }
}
