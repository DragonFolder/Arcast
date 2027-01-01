package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Keeps the last time each widget failed to draw (0.54.1), so a failure shows in Settings instead of
 * the widget quietly keeping its old picture. A widget that draws fine clears its own entry.
 */
final class WidgetErrors {
    private WidgetErrors() {}

    private static final String PREFS = "widget_errors";

    static void record(Context c, String widget, Throwable e) {
        android.util.Log.e("WidgetErrors", widget + " failed to draw", e);
        try {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(widget, line(widget, System.currentTimeMillis(), e)).apply();
        } catch (RuntimeException ignored) {
            // nowhere to keep it; the log has it
        }
    }

    static void ok(Context c, String widget) {
        try {
            SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (p.contains(widget)) p.edit().remove(widget).apply();
        } catch (RuntimeException ignored) {
            // fine either way
        }
    }

    /** Every widget's last failure, one per line, or null when none has failed since it last drew. */
    static String summary(Context c) {
        StringBuilder b = new StringBuilder();
        for (Object v : c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getAll().values()) {
            if (b.length() > 0) b.append('\n');
            b.append(v);
        }
        return b.length() == 0 ? null : b.toString();
    }

    /** "HD Day · 1 Jan 16:28 · NullPointerException (HdWidgets.java:270)". */
    static String line(String widget, long at, Throwable e) {
        StringBuilder b = new StringBuilder(widget).append(" · ")
                .append(new java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale.getDefault()).format(new java.util.Date(at)))
                .append(" · ").append(e.getClass().getSimpleName());
        if (e.getMessage() != null) b.append(": ").append(e.getMessage().length() > 80 ? e.getMessage().substring(0, 80) : e.getMessage());
        for (StackTraceElement s : e.getStackTrace()) {
            if (s.getClassName().startsWith("dev.arcast")) {
                b.append(" (").append(s.getFileName()).append(':').append(s.getLineNumber()).append(')');
                break;
            }
        }
        return b.toString();
    }
}
