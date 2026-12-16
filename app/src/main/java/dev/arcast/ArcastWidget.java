package dev.arcast;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Home-screen widget: an "astrological weather forecast". The date and the Moon, a line on the
 * conditions (hard/soft balance), the aspects in effect now with when each goes exact or ends, and
 * what's coming in the next week. Tapping it opens the app.
 *
 * It redraws every ~30 min (updatePeriodMillis), and whenever the app or its background check runs.
 */
public class ArcastWidget extends AppWidgetProvider {

    static final int MAX_ROWS = 6;
    private static final int[] ROW = {R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6};
    private static final int[] SYM = {R.id.sym1, R.id.sym2, R.id.sym3, R.id.sym4, R.id.sym5, R.id.sym6};
    private static final int[] WORDS = {R.id.words1, R.id.words2, R.id.words3, R.id.words4, R.id.words5, R.id.words6};
    private static final int[] WHEN = {R.id.when1, R.id.when2, R.id.when3, R.id.when4, R.id.when5, R.id.when6};

    // Heights in dp, matching widget_forecast.xml
    private static final int PADDING = 20, HEADER = 22, CONDITIONS = 18, ROW_H = 22, COMING = 22;

    /** How much fits in a widget of the given height. */
    static final class Fit {
        int rows;
        boolean extras;   // the conditions line and the "Next" line
    }

    static Fit fit(int heightDp) {
        Fit f = new Fit();
        int avail = heightDp - PADDING - HEADER;
        f.extras = avail >= CONDITIONS + COMING + ROW_H;
        if (f.extras) avail -= CONDITIONS + COMING;
        f.rows = Math.max(0, Math.min(MAX_ROWS, avail / ROW_H));
        return f;
    }

    private static Fit fitFor(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        // In portrait the widget is minWidth × maxHeight
        int h = o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        return fit(h > 0 ? h : 110);
    }

    /** Asks every Arcast widget on the home screen to redraw (does nothing if there are none). */
    static void requestUpdate(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ArcastWidget.class));
        if (ids == null || ids.length == 0) return;
        c.sendBroadcast(new Intent(c, ArcastWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        redraw(c, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle newOptions) {
        redraw(c, new int[]{id});
    }

    /** The work (timing searches, the week ahead) takes a moment, so it runs off the main thread. */
    private void redraw(Context c, int[] ids) {
        final PendingResult pending = goAsync();
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                draw(app, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("ArcastWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    static void draw(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Settings s = Settings.load(c);
        Fit[] fits = new Fit[ids.length];
        int most = 0;
        for (int i = 0; i < ids.length; i++) {
            fits[i] = fitFor(m, ids[i]);
            most = Math.max(most, fits[i].rows);
        }
        Forecast f = Forecast.make(s, System.currentTimeMillis(), most);
        for (int i = 0; i < ids.length; i++) m.updateAppWidget(ids[i], views(c, f, fits[i]));
    }

    // ---------- drawing ----------

    static RemoteViews views(Context c, Forecast f, Fit fit) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        int accent = c.getColor(R.color.widget_accent), plain = c.getColor(R.color.widget_text);

        v.setTextViewText(R.id.date, new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(new Date(f.now)));
        v.setTextViewText(R.id.moon, Sky.PHASE_GLYPHS[f.phase] + " " + f.litPercent + "% · ☽ "
                + Ephemeris.SIGN_GLYPHS[f.moonSign]);

        boolean extras = fit.extras && f.ready;
        v.setViewVisibility(R.id.conditions, extras ? View.VISIBLE : View.GONE);
        if (extras) v.setTextViewText(R.id.conditions, conditions(f));

        int shown = 0;
        for (int i = 0; i < MAX_ROWS; i++) {
            Forecast.Row r = i < fit.rows && i < f.rows.size() ? f.rows.get(i) : null;
            v.setViewVisibility(ROW[i], r == null ? View.GONE : View.VISIBLE);
            if (r == null) continue;
            shown++;
            TransitEngine.Transit t = r.t;
            v.setTextViewText(SYM[i], Ephemeris.GLYPHS[t.transiting] + (t.retro ? TransitEngine.RETRO : "") + " "
                    + TransitEngine.ASPECT_GLYPHS[t.aspect] + " " + Ephemeris.GLYPHS[t.natal]);
            v.setTextViewText(WORDS[i], Ephemeris.NAMES[t.transiting] + " " + TransitEngine.ASPECT_NAMES[t.aspect] + " "
                    + (t.sky ? "" : "natal ") + Ephemeris.NAMES[t.natal]);
            v.setTextViewText(WHEN[i], when(c, r, f.now));
            boolean soon = r.exactNow || (r.exactAt > 0 && r.exactAt - f.now < Forecast.DAY);
            v.setTextColor(WHEN[i], soon ? accent : plain);
        }

        String empty = !f.ready ? "Open Arcast and add your birth date to see your transits here."
                : shown == 0 && fit.rows > 0 && !extras ? "Nothing within orb right now." : "";
        v.setViewVisibility(R.id.empty, empty.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.empty, empty);

        String next = extras ? coming(c, f) : "";
        v.setViewVisibility(R.id.coming, next.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.coming, next);

        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.widget_root, open);
        return v;
    }

    /** e.g. "◐ Mixed · 3 hard, 2 soft · 1 exact" or "Nothing within orb". */
    static String conditions(Forecast f) {
        if (f.total == 0) return "○ Quiet · nothing within orb";
        String mood = f.hard > 0 && f.soft > 0 ? "Mixed" : f.hard > 0 ? "Hard" : f.soft > 0 ? "Soft" : "Conjunctions";
        List<String> parts = new ArrayList<>();
        if (f.hard > 0) parts.add(f.hard + " hard");
        if (f.soft > 0) parts.add(f.soft + " soft");
        int other = f.total - f.hard - f.soft;
        if (other > 0) parts.add(other + (other == 1 ? " conjunction" : " conjunctions"));
        String out = f.badge() + " " + mood + " · " + String.join(", ", parts);
        if (f.exact > 0) out += " · " + f.exact + " exact";
        return out;
    }

    /** The timing column: "exact now", "exact 3:40 PM", "exact Sat", "until 19 Jan", "for months". */
    static String when(Context c, Forecast.Row r, long now) {
        if (r.exactNow) return "exact now";
        if (r.exactAt > 0) return "exact " + day(c, r.exactAt, now, true);
        if (r.endsAt > 0) return "until " + day(c, r.endsAt, now, true);
        return "for months";
    }

    /** "Next  ♀︎ △ ☽ Fri · ● ♑ Sat · ☿ D Mon", or "" when nothing's coming this week. */
    static String coming(Context c, Forecast f) {
        List<String> items = new ArrayList<>();
        for (Sky.Event e : f.coming) items.add(shortSymbols(e) + " " + day(c, e.time, f.now, false));
        return items.isEmpty() ? "" : "Next  " + String.join(" · ", items);
    }

    static String shortSymbols(Sky.Event e) {
        String g = e.body >= 0 ? Ephemeris.GLYPHS[e.body] : "";
        String sign = e.sign >= 0 ? Ephemeris.SIGN_GLYPHS[e.sign] : "";
        switch (e.type) {
            case Sky.STATION_R: return g + " ℞";
            case Sky.STATION_D: return g + " D";
            case Sky.INGRESS: return g + " → " + sign;
            case Sky.NEW_MOON: return "● " + sign;
            case Sky.FIRST_QUARTER: return "◐ " + sign;
            case Sky.FULL_MOON: return "○ " + sign;
            case Sky.LAST_QUARTER: return "◑ " + sign;
            case Sky.SOLAR_ECLIPSE: return "● eclipse " + sign;
            case Sky.LUNAR_ECLIPSE: return "○ eclipse " + sign;
            case Sky.TRANSIT_BEGIN:
                return g + " " + TransitEngine.ASPECT_GLYPHS[e.aspect] + " " + Ephemeris.GLYPHS[e.natal] + " starts";
            default:
                return g + " " + TransitEngine.ASPECT_GLYPHS[e.aspect] + " " + Ephemeris.GLYPHS[e.natal];
        }
    }

    /**
     * A moment relative to now: the time of day if it's today (when withTime), "tmrw" for tomorrow,
     * the weekday within a week, else the date.
     */
    static String day(Context c, long t, long now, boolean withTime) {
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        a.setTimeInMillis(now);
        b.setTimeInMillis(t);
        int days = daysBetween(a, b);
        if (days <= 0) {
            return withTime ? android.text.format.DateFormat.getTimeFormat(c).format(new Date(t)) : "today";
        }
        if (days == 1) return "tmrw";
        if (days < 7) return new SimpleDateFormat("EEE", Locale.getDefault()).format(new Date(t));
        return new SimpleDateFormat(b.get(Calendar.YEAR) == a.get(Calendar.YEAR) ? "d MMM" : "d MMM yy",
                Locale.getDefault()).format(new Date(t));
    }

    private static int daysBetween(Calendar a, Calendar b) {
        Calendar x = (Calendar) a.clone(), y = (Calendar) b.clone();
        for (Calendar k : new Calendar[]{x, y}) {
            k.set(Calendar.HOUR_OF_DAY, 12);
            k.set(Calendar.MINUTE, 0);
            k.set(Calendar.SECOND, 0);
            k.set(Calendar.MILLISECOND, 0);
        }
        return (int) Math.round((y.getTimeInMillis() - x.getTimeInMillis()) / (double) Forecast.DAY);
    }
}
