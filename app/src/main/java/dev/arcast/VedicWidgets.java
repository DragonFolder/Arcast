package dev.arcast;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

import java.util.List;

/**
 * Draws the two fixed 2×2 Vedic widgets. Each keeps the Vedic system whatever the app shows.
 * Vedic Sky: the slow planet's sign change, its ☽ / L / bindu pills, what it sees and the dasha.
 * Vedic Day: clock and Hora, tithi and nakshatra with end times, tara dots, Chandra bala and the
 * day's warnings (all of them, up to three).
 */
final class VedicWidgets {
    private VedicWidgets() {}

    /** Extra on the app's intent: open the full Panchang. */
    static final String EXTRA_PANCHANG = "dev.arcast.PANCHANG";
    static final String ACTION_DAY_TICK = "dev.arcast.VEDIC_DAY_TICK";

    static void requestUpdate(Context c) {
        send(c, VedicSkyWidget.class);
        send(c, VedicDayWidget.class);
    }

    private static void send(Context c, Class<?> cls) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, cls));
        if (ids == null || ids.length == 0) return;
        c.sendBroadcast(new Intent(c, cls)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    /** Lines that wrap onto more lines while the widget has room (see WidgetWrap). */
    static final WidgetWrap.Line[] SKY_WRAP = {WidgetWrap.line(R.id.vs_dasha, 1, 2), WidgetWrap.line(R.id.vs_until, 1, 2)};
    static final WidgetWrap.Line[] DAY_WRAP = {WidgetWrap.line(R.id.vd_tithi, 1, 2), WidgetWrap.line(R.id.vd_nak, 1, 2),
            WidgetWrap.line(R.id.vd_note, 1, 3)};

    private static int heightDp(AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        return o == null ? 0 : o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
    }

    private static PendingIntent openApp(Context c, boolean panchang) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (panchang) i.putExtra(EXTRA_PANCHANG, true);
        return PendingIntent.getActivity(c, panchang ? 2 : 0, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static void pill(Context c, RemoteViews v, int id, String text, int state) {
        v.setViewVisibility(id, View.VISIBLE);
        v.setTextViewText(id, text);
        v.setInt(id, "setBackgroundResource", VedicViews.bg(state));
        v.setTextColor(id, c.getColor(VedicViews.fg(state)));
    }

    // ---------- Vedic Sky ----------

    static void drawSky(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Settings s = Settings.load(c);
        long now = System.currentTimeMillis();
        java.util.Map<String, VedicViews.Today> made = new java.util.HashMap<>();
        for (int id : ids) {
            Settings ws = WidgetOptions.forWidget(c, s, id);   // its own options, if it has them
            String key = WidgetOptions.signature(ws);
            VedicViews.Today t = made.get(key);
            if (t == null && ws.hasBirth()) {
                t = VedicViews.compute(ws, now, true);
                made.put(key, t);
            }
            m.updateAppWidget(id, WidgetWrap.fit(c, sky(c, t, heightDp(m, id)), m, id, SKY_WRAP));
        }
    }

    static RemoteViews sky(Context c, VedicViews.Today t, int hDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_vedic_sky);
        v.setOnClickPendingIntent(R.id.vs_root, openApp(c, false));
        v.setViewVisibility(R.id.vs_head, View.GONE);
        Vedic.Graha g = t == null ? null : VedicViews.headline(t);
        if (g == null) {
            v.setTextViewText(R.id.vs_head_text, "Add your birth date in Arcast");
            v.setTextViewTextSize(R.id.vs_head_text, android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            for (int id : new int[]{R.id.vs_lord, R.id.vs_pills, R.id.vs_sees_row, R.id.vs_div, R.id.vs_dasha,
                    R.id.vs_until}) v.setViewVisibility(id, View.GONE);
            return v;
        }
        Settings vs = t.v;
        SpannableStringBuilder head = new SpannableStringBuilder(Vedic.glyph(g.body));
        if (g.dashaLord) {
            head.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_gold)), 0, head.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        head.append("→").append(Ephemeris.SIGN_GLYPHS[g.sign]);
        v.setTextViewText(R.id.vs_head_text, head);
        v.setContentDescription(R.id.vs_head_text, Vedic.name(g.body) + " in " + VedicViews.sign(g.sign)
                + (g.since > 0 ? ", since " + VedicViews.date(g.since) : "")
                + (g.until > 0 ? ", until " + VedicViews.date(g.until) : ""));
        v.setViewVisibility(R.id.vs_lord, g.dashaLord ? View.VISIBLE : View.GONE);

        if (VedicViews.showMoon(vs)) pill(c, v, R.id.vs_moon, VedicViews.moonPill(vs, g), VedicViews.moonState(vs, g));
        else v.setViewVisibility(R.id.vs_moon, View.GONE);
        if (VedicViews.showLagna(vs, g)) {
            pill(c, v, R.id.vs_lagna, "L" + g.lagnaHouse, g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK);
        } else {
            v.setViewVisibility(R.id.vs_lagna, View.GONE);
        }
        if (g.bindus >= 0 && g.body != Ephemeris.NODE) {
            pill(c, v, R.id.vs_bindu, g.bindus + "/8", VedicViews.binduGood(g.bindus) ? VedicViews.GOOD : VedicViews.WEAK);
        } else {
            v.setViewVisibility(R.id.vs_bindu, View.GONE);
        }

        boolean roomy = hDp == 0 || hDp >= 140;
        if (roomy && !g.sees.isEmpty()) {
            List<GlyphArt.Item> row = GlyphArt.items();
            int white = c.getColor(R.color.widget_text), dim = c.getColor(R.color.widget_text_dim);
            for (int i = 0; i < Math.min(5, g.sees.size()); i++) {
                row.add(new GlyphArt.Item(Vedic.pointGlyph(g.sees.get(i)), white).below("n", dim));
            }
            try {
                v.setImageViewBitmap(R.id.vs_sees, GlyphArt.draw(c, row, 16, 0.3f));
                v.setViewVisibility(R.id.vs_sees_row, View.VISIBLE);
                StringBuilder d = new StringBuilder("Sees natal ");
                for (int i = 0; i < g.sees.size(); i++) {
                    if (i > 0) d.append(", ");
                    d.append(Vedic.pointName(g.sees.get(i)));
                }
                v.setContentDescription(R.id.vs_sees, d);
            } catch (RuntimeException e) {
                v.setViewVisibility(R.id.vs_sees_row, View.GONE);
            }
        } else {
            v.setViewVisibility(R.id.vs_sees_row, View.GONE);
        }

        if (t.dasha != null) {
            v.setTextViewText(R.id.vs_dasha, VedicViews.dashaLine(t.dasha));
            v.setContentDescription(R.id.vs_dasha, Vedic.name(t.dasha.md) + "–" + Vedic.name(t.dasha.ad) + " dasha");
            v.setTextViewText(R.id.vs_until, "until " + VedicViews.date(t.dasha.adEnd));
        } else {
            for (int id : new int[]{R.id.vs_div, R.id.vs_dasha, R.id.vs_until}) v.setViewVisibility(id, View.GONE);
        }
        return v;
    }

    // ---------- Vedic Day ----------

    static void drawDay(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Settings s = Settings.load(c);
        long now = System.currentTimeMillis();
        VedicViews.Today t = VedicViews.compute(s, now, false);
        java.util.Map<String, VedicViews.Today> made = new java.util.HashMap<>();
        made.put(WidgetOptions.signature(s), t);
        long next = nextDayRedraw(t);
        for (int id : ids) {
            Settings ws = WidgetOptions.forWidget(c, s, id);   // its own options, if it has them
            String key = WidgetOptions.signature(ws);
            VedicViews.Today tw = made.get(key);
            if (tw == null) {
                tw = VedicViews.compute(ws, now, false);
                made.put(key, tw);
                long n = nextDayRedraw(tw);
                if (n > 0 && (next <= 0 || n < next)) next = n;
            }
            m.updateAppWidget(id, WidgetWrap.fit(c, day(c, tw, heightDp(m, id)), m, id, DAY_WRAP));
        }
        scheduleDay(c, next);
    }

    static RemoteViews day(Context c, VedicViews.Today t, int hDp) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_vedic_day);
        v.setOnClickPendingIntent(R.id.vd_root, openApp(c, true));
        Vedic.Panchang p = t.p;
        boolean h24 = android.text.format.DateFormat.is24HourFormat(c);
        v.setViewVisibility(R.id.vd_ampm, h24 ? View.GONE : View.VISIBLE);

        if (p.hour != null) {
            int px = Math.round(24 * c.getResources().getDisplayMetrics().density);
            v.setImageViewBitmap(R.id.vd_hora, ArcastWidget.hourRing(c, p.hour.ruler, Forecast.hourDone(p.hour, t.now), px));
            v.setContentDescription(R.id.vd_hora, Ephemeris.NAMES[p.hour.ruler] + " Hora, until "
                    + VedicViews.clock(c, p.hour.end));
        } else {
            v.setViewVisibility(R.id.vd_hora, View.GONE);
        }

        String day = new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(new java.util.Date(t.now));
        v.setTextViewText(R.id.vd_tithi, day + " · " + Vedic.tithiName(p.tithi));
        v.setContentDescription(R.id.vd_tithi, day + ", " + Vedic.paksha(p.tithi) + " " + Vedic.tithiName(p.tithi));
        setTill(c, v, R.id.vd_tithi_end, p.tithiEnd);

        int lord = Vedic.nakshatraLord(p.nak);
        SpannableStringBuilder nak = new SpannableStringBuilder(Ephemeris.NAKSHATRAS[p.nak]).append(" ");
        int at = nak.length();
        nak.append(Vedic.glyph(lord));
        nak.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_accent)), at, nak.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        v.setTextViewText(R.id.vd_nak, nak);
        v.setContentDescription(R.id.vd_nak, Ephemeris.NAKSHATRAS[p.nak] + ", ruled by " + Vedic.name(lord));
        setTill(c, v, R.id.vd_nak_end, p.nakEnd);

        if (p.tara > 0) {
            boolean bad = Vedic.taraBad(p.tara);
            v.setTextViewText(R.id.vd_tara, Vedic.TARAS[p.tara - 1]);
            v.setTextColor(R.id.vd_tara, c.getColor(bad ? R.color.pill_weak_text : R.color.pill_good_text));
            int hpx = Math.round(8 * c.getResources().getDisplayMetrics().density);
            v.setImageViewBitmap(R.id.vd_dots, dots(c, p.tara, hpx));
            v.setContentDescription(R.id.vd_dots, "Tara " + p.tara + " of 9");
            boolean cbGood = Vedic.chandraBalaGood(p.chandraHouse);
            pill(c, v, R.id.vd_cb, "☽" + p.chandraHouse, cbGood ? VedicViews.GOOD : VedicViews.WEAK);
            v.setContentDescription(R.id.vd_cb, "Chandra bala: Moon in the " + Ephemeris.ordinal(p.chandraHouse)
                    + (cbGood ? ", good" : ", weak"));
            v.setViewVisibility(R.id.vd_msg, View.GONE);
        } else {
            v.setTextViewText(R.id.vd_tara, "Add birth date");
            v.setTextColor(R.id.vd_tara, c.getColor(R.color.widget_text_dim));
            v.setViewVisibility(R.id.vd_dots, View.GONE);
            v.setViewVisibility(R.id.vd_cb, View.GONE);
        }

        List<VedicViews.Warn> w = VedicViews.warnings(t, h24);
        int[] wid = {R.id.vd_w1, R.id.vd_w2, R.id.vd_w3};
        for (int i = 0; i < wid.length; i++) {
            if (i < w.size()) {
                pill(c, v, wid[i], w.get(i).text, w.get(i).bad ? VedicViews.WEAK : VedicViews.GOOD);
            } else {
                v.setViewVisibility(wid[i], View.GONE);
            }
        }
        String note = VedicViews.note(t, h24);
        if (p.hour == null) note = "add a location for Hora and " + (t.v.dailyWindow == Settings.WINDOW_NORTH
                ? "Abhijit" : "Rahu Kaal");
        boolean roomy = hDp == 0 || hDp >= 160 || w.size() < 3;
        if (note != null && roomy) {
            v.setTextViewText(R.id.vd_note, note);
            v.setViewVisibility(R.id.vd_note, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.vd_note, View.GONE);
        }
        return v;
    }

    private static void setTill(Context c, RemoteViews v, int id, long end) {
        if (end > 0) v.setTextViewText(id, "till " + VedicViews.clock(c, end));
        else v.setViewVisibility(id, View.GONE);
    }

    /** Nine dots for the nine taras; today's is bigger, green when good and pink when weak. */
    static Bitmap dots(Context c, int tara, int hPx) {
        float r = hPx / 2f, small = r * 0.55f, gap = hPx * 0.5f;
        int w = Math.round(9 * hPx + 8 * gap);
        Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, hPx), Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 1; i <= 9; i++) {
            float cx = (i - 1) * (hPx + gap) + r;
            boolean bad = Vedic.taraBad(i);
            if (i == tara) {
                p.setColor(c.getColor(bad ? R.color.pill_weak_text : R.color.pill_good_text));
                k.drawCircle(cx, r, r, p);
            } else {
                p.setColor(c.getColor(R.color.widget_ring_track));
                k.drawCircle(cx, r, small, p);
            }
        }
        return b;
    }

    /** The next moment something on the Day widget changes (or the Hora ring should move on). */
    static long nextDayRedraw(VedicViews.Today t) {
        long now = t.now, next = now + 30 * 60_000L;
        Vedic.Panchang p = t.p;
        long[] cands = {p.tithiEnd, p.nakEnd, p.yogaEnd, p.karanaEnd, p.chogEnd,
                p.rahu == null ? 0 : p.rahu[0], p.rahu == null ? 0 : p.rahu[1],
                p.hour == null ? 0 : Forecast.nextTick(p.hour, now)};
        for (long x : cands) if (x > now && x < next) next = x;
        return next;
    }

    /** A light alarm (not a wake-up) for the next redraw; at = 0 cancels it. */
    static void scheduleDay(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 13,
                new Intent(c, VedicDayWidget.class).setAction(ACTION_DAY_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }
}
