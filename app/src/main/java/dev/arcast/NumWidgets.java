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
 * Draws the Numerology widget (0.52): the personal day big with its keyword and meaning, a gold strip when
 * a cycle changes today, the personal month and year, the universal day and year, and the advice line.
 * Rows open their number's card; Plain labels say "Everyone's day" and "Everyone's year" for the universal ones.
 */
final class NumWidgets {
    private NumWidgets() {}

    static final String ACTION_TICK = "dev.arcast.NUM_TICK";

    static final WidgetWrap.Line[] WRAP = WidgetTerms.withAdvice(R.id.nm_advice, WidgetWrap.line(R.id.nm_meaning, 1, 2),
            WidgetWrap.line(R.id.nm_month, 1, 2), WidgetWrap.line(R.id.nm_year, 1, 2));

    static void requestUpdate(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, NumerologyWidget.class));
        if (ids == null || ids.length == 0) return;
        c.sendBroadcast(new Intent(c, NumerologyWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    static boolean any(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return false;
        int[] ids = m.getAppWidgetIds(new ComponentName(c, NumerologyWidget.class));
        return ids != null && ids.length > 0;
    }

    static void draw(Context c, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        NumViews.Today t = NumViews.compute(Settings.load(c), System.currentTimeMillis());
        for (int id : ids) m.updateAppWidget(id, WidgetWrap.fit(c, views(c, t), m, id, WRAP));
        schedule(c, NumViews.nextMidnight(t.now));
    }

    static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 31,
                new Intent(c, NumerologyWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    private static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** "Month 2 · Patience": the label dim, the number and keyword underlined (a tap opens the card). */
    private static CharSequence cell(CharSequence label, int n, boolean keyword, int dim) {
        SpannableStringBuilder b = new SpannableStringBuilder(label);
        b.setSpan(new ForegroundColorSpan(dim), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" ");
        b.append(WidgetTerms.term(null, keyword ? n + " · " + Numerology.keyword(n) : String.valueOf(n), false));
        return b;
    }

    static RemoteViews views(Context c, NumViews.Today t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_num);
        v.setOnClickPendingIntent(R.id.nm_root, openApp(c));
        v.setTextViewText(R.id.nm_date, NumViews.date(t.now).format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())));
        int dim = c.getColor(R.color.widget_text_dim);
        if (!t.ready) {
            v.setTextViewText(R.id.nm_day, "?");
            v.setTextViewText(R.id.nm_keyword, "Numerology");
            v.setTextViewText(R.id.nm_meaning, "Add your birth date in Arcast");
            for (int id : new int[]{R.id.nm_strip, R.id.nm_month, R.id.nm_year, R.id.nm_uday, R.id.nm_uyear}) {
                v.setViewVisibility(id, View.GONE);
            }
            WidgetTerms.advice(v, R.id.nm_advice, R.id.nm_advice_div, null);
            return v;
        }
        boolean plain = Settings.plainLabels(c);
        Numerology.Day d = t.day;
        v.setTextViewText(R.id.nm_day, String.valueOf(d.personalDay));
        v.setContentDescription(R.id.nm_day, "Personal day " + d.personalDay);
        v.setTextViewText(R.id.nm_day_label, plain ? "YOUR DAY" : "PERSONAL DAY");
        v.setTextViewText(R.id.nm_keyword, WidgetTerms.term(null, Numerology.keyword(d.personalDay), false));
        v.setTextViewText(R.id.nm_meaning, Numerology.meaning(d.personalDay));
        String strip = Numerology.cycleStrip(d);
        v.setViewVisibility(R.id.nm_strip, strip != null ? View.VISIBLE : View.GONE);
        if (strip != null) v.setTextViewText(R.id.nm_strip, "✦ " + strip);
        v.setTextViewText(R.id.nm_month, cell("Month", d.personalMonth, true, dim));
        v.setTextViewText(R.id.nm_year, cell("Year", d.personalYear, true, dim));
        v.setTextViewText(R.id.nm_uday, cell(WidgetTerms.term("Everyone's day", "Universal day", plain), d.universalDay, false, dim));
        v.setTextViewText(R.id.nm_uyear, cell(WidgetTerms.term("Everyone's year", "Universal year", plain), d.universalYear, false, dim));
        for (int id : new int[]{R.id.nm_day, R.id.nm_keyword, R.id.nm_meaning}) WidgetTerms.tap(c, v, id, "num:" + d.personalDay);
        WidgetTerms.tap(c, v, R.id.nm_day_label, "numpd");
        WidgetTerms.tap(c, v, R.id.nm_month, "numpm");
        WidgetTerms.tap(c, v, R.id.nm_year, "numpy");
        WidgetTerms.tap(c, v, R.id.nm_uday, "numud");
        WidgetTerms.tap(c, v, R.id.nm_uyear, "numuy");
        if (strip != null) WidgetTerms.tap(c, v, R.id.nm_strip, d.newYear ? "numpy" : "numpm");
        WidgetTerms.advice(v, R.id.nm_advice, R.id.nm_advice_div, Numerology.advice(d));
        return v;
    }
}
