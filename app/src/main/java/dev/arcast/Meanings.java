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
    };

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
