package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Each placed widget's own options, set when it's placed or long-pressed (WidgetOptionsActivity).
 * A widget that was never given its own options follows Settings; once given, it keeps its own, so a
 * widget for a system the app isn't showing can still be adjusted.
 */
final class WidgetOptions {
    private WidgetOptions() {}

    private static final String FILE = "widget_options";

    static final String HOUR = "widgetHour", PROFECTION = "profectionLine", VEDHA = "vedha",
            WINDOW = "dailyWindow", BZ_STYLE = "bzStyle";

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    static String key(int id, String opt) { return "w" + id + "_" + opt; }

    /** True once this widget has options of its own. */
    static boolean has(Context c, int id) { return prefs(c).getBoolean(key(id, "own"), false); }

    /** The settings as this widget sees them: Settings, with the widget's own options on top. */
    static Settings forWidget(Context c, Settings base, int id) {
        SharedPreferences p = prefs(c);
        if (!p.getBoolean(key(id, "own"), false)) return base;
        Settings s = base.copy();
        s.widgetHour = p.getBoolean(key(id, HOUR), s.widgetHour);
        s.profectionLine = p.getBoolean(key(id, PROFECTION), s.profectionLine);
        s.vedha = p.getBoolean(key(id, VEDHA), s.vedha);
        s.dailyWindow = p.getInt(key(id, WINDOW), s.dailyWindow);
        s.bzStyle = p.getInt(key(id, BZ_STYLE), s.bzStyle);
        return s;
    }

    static void save(Context c, int id, Settings s) {
        prefs(c).edit()
                .putBoolean(key(id, "own"), true)
                .putBoolean(key(id, HOUR), s.widgetHour)
                .putBoolean(key(id, PROFECTION), s.profectionLine)
                .putBoolean(key(id, VEDHA), s.vedha)
                .putInt(key(id, WINDOW), s.dailyWindow)
                .putInt(key(id, BZ_STYLE), s.bzStyle)
                .apply();
    }

    /** Back to following Settings. */
    static void clear(Context c, int id) {
        SharedPreferences.Editor ed = prefs(c).edit();
        String pre = "w" + id + "_";
        for (String k : prefs(c).getAll().keySet()) if (k.startsWith(pre)) ed.remove(k);
        ed.apply();
    }

    /** A cache key for widgets that share the same options (so the work is done once per kind). */
    static String signature(Settings s) {
        return s.widgetHour + ":" + s.profectionLine + ":" + s.vedha + ":" + s.dailyWindow + ":" + s.bzStyle;
    }
}
