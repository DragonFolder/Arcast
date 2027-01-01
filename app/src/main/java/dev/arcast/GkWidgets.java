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
import android.text.style.RelativeSizeSpan;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Draws the Gene Keys widget (AidaKaze only): the clock, the Sun's key and line with its shadow and
 * siddhi (the gift is on the key's own line), a gold pill when it's one of your four profile keys,
 * the Moon's key smaller, and the advice line. Rows open their term's card, as on the other widgets.
 */
final class GkWidgets {
    private GkWidgets() {}

    static final String ACTION_TICK = "dev.arcast.GK_TICK";
    private static final long MIN = 60_000L;

    static final WidgetWrap.Line[] WRAP = WidgetTerms.withAdvice(R.id.gk_advice, WidgetWrap.line(R.id.gk_sun, 1, 2),
            WidgetWrap.line(R.id.gk_spectrum, 1, 3), WidgetWrap.line(R.id.gk_moon, 1, 2));

    static void requestUpdate(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, GeneKeysWidget.class));
        if (ids == null || ids.length == 0) return;
        c.sendBroadcast(new Intent(c, GeneKeysWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    static boolean any(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return false;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, GeneKeysWidget.class));
        return ids != null && ids.length > 0;
    }

    static void draw(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        GkViews.Today t = GkViews.compute(Settings.load(c), System.currentTimeMillis());
        for (int id : ids) {
            try {
                m.updateAppWidget(id, WidgetWrap.fit(c, views(c, t), m, id, WRAP));
                WidgetErrors.ok(c, "Gene Keys");
            } catch (RuntimeException e) {
                WidgetErrors.record(c, "Gene Keys", e);
            }
        }
        long next = t.now + 30 * MIN;
        for (long e : new long[]{t.sky.sunEnd, t.sky.moonEnd}) if (e > t.now) next = Math.min(next, e);
        schedule(c, next);
    }

    static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 29,
                new Intent(c, GeneKeysWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    private static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** "Key 10.6  Naturalness" with the gift underlined (a tap opens the key's card). */
    private static CharSequence keyText(int key, int line, int dim) {
        SpannableStringBuilder b = new SpannableStringBuilder(GeneKeys.keyLine(key, line));
        b.setSpan(new ForegroundColorSpan(dim), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new RelativeSizeSpan(0.8f), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append("  ");
        b.append(WidgetTerms.term(null, GeneKeys.gift(key), false));
        return b;
    }

    static RemoteViews views(Context c, GkViews.Today t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_gk);
        v.setOnClickPendingIntent(R.id.gk_root, openApp(c));
        v.setViewVisibility(R.id.gk_ampm, android.text.format.DateFormat.is24HourFormat(c) ? View.GONE : View.VISIBLE);
        boolean plain = Settings.plainLabels(c);
        int dim = c.getColor(R.color.widget_text_dim);
        HumanDesign.Now n = t.sky;
        int sun = t.sunKey(), moon = t.moonKey();

        v.setTextViewText(R.id.gk_sun_label, plain ? "WEEK THEME" : "SUN KEY");
        v.setTextViewText(R.id.gk_moon_label, plain ? "MOOD" : "MOON KEY");
        v.setTextViewText(R.id.gk_sun_left, HdViews.sunLeft(c, t.now, n.sunEnd));
        v.setTextViewText(R.id.gk_moon_left, HdViews.till(c, t.now, n.moonEnd));
        v.setTextViewText(R.id.gk_sun, keyText(sun, n.line[HumanDesign.SUN], dim));
        v.setContentDescription(R.id.gk_sun, "Sun in key " + sun + ", line " + n.line[HumanDesign.SUN] + ", gift "
                + GeneKeys.gift(sun));
        // Plain labels: "notice" for the shadow and "at best" for the siddhi, the real words small and gray
        SpannableStringBuilder sp = new SpannableStringBuilder();
        sp.append(WidgetTerms.term("notice", "shadow", plain)).append(" ").append(GeneKeys.shadow(sun));
        sp.append(" · ");
        sp.append(WidgetTerms.term("at best", "siddhi", plain)).append(" ").append(GeneKeys.siddhi(sun));
        v.setTextViewText(R.id.gk_spectrum, sp);
        v.setTextViewText(R.id.gk_moon, keyText(moon, n.line[HumanDesign.MOON], dim));
        WidgetTerms.tap(c, v, R.id.gk_sun, "gkkey:" + sun);
        WidgetTerms.tap(c, v, R.id.gk_spectrum, "gkkey:" + sun);
        WidgetTerms.tap(c, v, R.id.gk_moon, "gkkey:" + moon);

        int sphere = t.profile == null ? -1 : t.profile.sphereOf(sun);
        if (sphere >= 0) {
            v.setViewVisibility(R.id.gk_mine, View.VISIBLE);
            v.setTextViewText(R.id.gk_mine, WidgetTerms.term(null, "On your " + GeneKeysText.SPHERES[sphere] + " key", false));
            WidgetTerms.tap(c, v, R.id.gk_mine, "gksphere:" + sphere);
        } else {
            v.setViewVisibility(R.id.gk_mine, View.GONE);
        }
        WidgetTerms.advice(v, R.id.gk_advice, R.id.gk_advice_div, GeneKeys.advice(sun, moon, t.profile));
        return v;
    }
}
