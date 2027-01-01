package dev.arcast;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Draws the Destiny Matrix widget (AidaKaze only): today's arcana as a small card with its name and
 * meaning, a gold strip when it lands on one of your points, Personality, Soul, Comfort zone and this
 * year's arcana (the point that matches today in gold), and the advice line.
 */
final class DmWidgets {
    private DmWidgets() {}

    static final String ACTION_TICK = "dev.arcast.DM_TICK";

    static final WidgetWrap.Line[] WRAP = WidgetTerms.withAdvice(R.id.dm_advice, WidgetWrap.line(R.id.dm_short, 1, 2),
            WidgetWrap.line(R.id.dm_name, 1, 2));

    static void requestUpdate(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, DestinyWidget.class));
        if (ids == null || ids.length == 0) return;
        c.sendBroadcast(new Intent(c, DestinyWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    static boolean any(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return false;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, DestinyWidget.class));
        return ids != null && ids.length > 0;
    }

    static void draw(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        DmViews.Today t = DmViews.compute(Settings.load(c), System.currentTimeMillis());
        for (int id : ids) {
            try {
                m.updateAppWidget(id, WidgetWrap.fit(c, views(c, t), m, id, WRAP));
                WidgetErrors.ok(c, "Destiny Matrix");
            } catch (RuntimeException e) {
                WidgetErrors.record(c, "Destiny Matrix", e);
            }
        }
        schedule(c, DmViews.nextMidnight(t.now));
    }

    static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 37,
                new Intent(c, DestinyWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    private static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** "Personality VII": the label dim, the numeral underlined, gold when today lands on it. */
    private static CharSequence cell(CharSequence label, int n, boolean hit, int dim, int gold) {
        SpannableStringBuilder b = new SpannableStringBuilder(label);
        b.setSpan(new ForegroundColorSpan(dim), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" ");
        int at = b.length();
        b.append(WidgetTerms.term(null, DestinyText.ROMAN[n], false));
        if (hit) b.setSpan(new ForegroundColorSpan(gold), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    static RemoteViews views(Context c, DmViews.Today t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_dm);
        v.setOnClickPendingIntent(R.id.dm_root, openApp(c));
        boolean plain = Settings.plainLabels(c);
        int dim = c.getColor(R.color.widget_text_dim), gold = c.getColor(R.color.widget_gold);
        v.setTextViewText(R.id.dm_date, t.date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())));
        v.setTextViewText(R.id.dm_label, plain ? "TODAY'S CARD" : "TODAY'S ARCANA");
        v.setTextViewText(R.id.dm_card, DestinyText.ROMAN[t.arcana] + "\n" + t.arcana);
        v.setContentDescription(R.id.dm_card, "Arcana " + t.arcana);
        v.setTextViewText(R.id.dm_name, WidgetTerms.term(null, DestinyText.NAME[t.arcana], false));
        v.setTextViewText(R.id.dm_short, DestinyText.SHORT[t.arcana]);
        for (int id : new int[]{R.id.dm_card, R.id.dm_name, R.id.dm_short}) WidgetTerms.tap(c, v, id, "arc:" + t.arcana);
        WidgetTerms.tap(c, v, R.id.dm_label, "dmtoday");
        WidgetTerms.advice(v, R.id.dm_advice, R.id.dm_advice_div, DestinyText.TIP[t.arcana]);
        int[] ids = {R.id.dm_p1, R.id.dm_p2, R.id.dm_p3, R.id.dm_p4};
        if (t.m == null) {
            v.setViewVisibility(R.id.dm_strip, View.GONE);
            v.setTextViewText(R.id.dm_p1, "Add your birth date in Arcast");
            for (int i = 1; i < ids.length; i++) v.setViewVisibility(ids[i], View.GONE);
            return v;
        }
        String strip = DmViews.strip(t);
        v.setViewVisibility(R.id.dm_strip, strip != null ? View.VISIBLE : View.GONE);
        if (strip != null) {
            v.setTextViewText(R.id.dm_strip, "◎ " + strip);
            WidgetTerms.tap(c, v, R.id.dm_strip, "dmpoint:" + t.hit);
        }
        // Personality (A), Soul (B), Comfort zone (E), this year's arcana: POINT indexes 0, 1, 4, 5
        int[] which = {0, 1, 4, 5};
        for (int i = 0; i < 4; i++) {
            int p = which[i];
            CharSequence label = p == 5 ? WidgetTerms.term("This year", "Year", plain) + " (" + (int) Math.floor(t.age) + ")"
                    : DestinyText.POINT[p];
            v.setTextViewText(ids[i], cell(label, t.points[p], t.points[p] == t.arcana, dim, gold));
            WidgetTerms.tap(c, v, ids[i], "dmpoint:" + p);
        }
        return v;
    }
}
