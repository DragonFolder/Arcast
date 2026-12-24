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
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Draws the two fixed 2×2 BaZi widgets. Each keeps BaZi whatever the app shows, and each can write
 * pillars its own way (WidgetOptions). BaZi Day: the clock, today's day pillar and its Ten God, a red
 * pill when the day's branch clashes your day or year branch, the two-hour pillar and the Tong Shu
 * day officer. BaZi Season: the month, year and luck pillars, the next solar term, your Day Master.
 */
final class BaziWidgets {
    private BaziWidgets() {}

    static final String ACTION_TICK = "dev.arcast.BAZI_TICK";
    private static final long MIN = 60_000L;

    static void requestUpdate(Context c) {
        send(c, BaziDayWidget.class);
        send(c, BaziSeasonWidget.class);
    }

    static boolean any(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return false;
        for (Class<?> k : new Class<?>[]{BaziDayWidget.class, BaziSeasonWidget.class}) {
            int[] ids = m.getAppWidgetIds(new ComponentName(c, k));
            if (ids != null && ids.length > 0) return true;
        }
        return false;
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

    private static PendingIntent openApp(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Lines that wrap onto more lines while the widget has room (see WidgetWrap). */
    static final WidgetWrap.Line[] DAY_WRAP = {WidgetWrap.line(R.id.bd_today, 2, 3), WidgetWrap.line(R.id.bd_hour, 2, 3),
            WidgetWrap.line(R.id.bd_officer, 1, 2), WidgetWrap.line(R.id.bd_good, 1, 3), WidgetWrap.line(R.id.bd_avoid, 1, 2)};
    static final WidgetWrap.Line[] SEASON_WRAP = {WidgetWrap.line(R.id.bs_month, 2, 3), WidgetWrap.line(R.id.bs_year, 2, 3),
            WidgetWrap.line(R.id.bs_luck, 2, 3), WidgetWrap.line(R.id.bs_next, 1, 2), WidgetWrap.line(R.id.bs_dm, 1, 2)};

    static void draw(Context c, Class<?> cls, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Settings s = Settings.load(c);
        long now = System.currentTimeMillis();
        BaziViews.Today t = BaziViews.compute(s, now);
        boolean day = cls == BaziDayWidget.class;
        for (int id : ids) {
            int style = WidgetOptions.forWidget(c, s, id).bzStyle;
            m.updateAppWidget(id, day ? WidgetWrap.fit(c, day(c, t, style), m, id, DAY_WRAP)
                    : WidgetWrap.fit(c, season(c, t, style), m, id, SEASON_WRAP));
        }
        schedule(c, next(t));
    }

    /** The next moment either widget's text changes: the hour block, the day, the month, the year, the luck pillar. */
    static long next(BaziViews.Today t) {
        long n = Math.min(t.m.hourEnd, t.m.dayEnd);
        n = Math.min(n, t.m.termNext);
        if (t.nextLuck != null) n = Math.min(n, t.nextLuck.start);
        // "18 days left" counts down at the same time of day as the term
        long left = t.m.termNext - t.now;
        if (left > Bazi.DAY) n = Math.min(n, t.now + left % Bazi.DAY + MIN);
        return Math.max(n, t.now + MIN);
    }

    static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 23,
                new Intent(c, BaziDayWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    /**
     * A pillar with both elements: in English "Yang Fire · Wood Tiger" with the Ten God on the line under it;
     * in Chinese or pinyin "丙寅 Friend" with a small "yang Fire · Wood Tiger" line under it.
     */
    static CharSequence pillarText(int p, int style, int color, String god) {
        boolean english = style == Bazi.STYLE_ENGLISH;
        SpannableStringBuilder b = new SpannableStringBuilder(Bazi.name(p, style));
        b.setSpan(new ForegroundColorSpan(color), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (god != null && !god.isEmpty()) {
            int at = b.length();
            b.append(english ? "\n" : " ").append(god);
            b.setSpan(new ForegroundColorSpan(0xFFFFFFFF), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new RelativeSizeSpan(english ? 0.8f : 0.75f), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!english && style != Bazi.STYLE_EMOJI) {
            int at = b.length();
            b.append("\n").append(Bazi.elements(p));
            b.setSpan(new ForegroundColorSpan(0xB8FFFFFF), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new RelativeSizeSpan(style == Bazi.STYLE_CHINESE ? 0.6f : 0.7f), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    // ---------- BaZi Day ----------

    static RemoteViews day(Context c, BaziViews.Today t, int style) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_bazi_day);
        v.setOnClickPendingIntent(R.id.bd_root, openApp(c));
        // No AM/PM after a 24-hour clock
        v.setViewVisibility(R.id.bd_ampm, android.text.format.DateFormat.is24HourFormat(c) ? View.GONE : View.VISIBLE);
        int gold = c.getColor(R.color.widget_gold), lilac = c.getColor(R.color.widget_accent);
        boolean english = style == Bazi.STYLE_ENGLISH;
        String stem = BaziViews.stemLine(t, t.m.day, style);
        String clash = BaziViews.clashLine(t, t.m.day, style), combine = BaziViews.combineLine(t, t.m.day, style);
        String branch = clash != null ? clash : combine;
        boolean twoPills = stem != null && branch != null;
        // English names run long: a little smaller, and smaller again when two pills need the room
        if (english) {
            v.setTextViewTextSize(R.id.bd_today, TypedValue.COMPLEX_UNIT_SP, twoPills ? 12 : 13);
            v.setTextViewTextSize(R.id.bd_hour, TypedValue.COMPLEX_UNIT_SP, twoPills ? 11 : 12);
        } else if (twoPills) {
            v.setTextViewTextSize(R.id.bd_today, TypedValue.COMPLEX_UNIT_SP, 14);
            v.setTextViewTextSize(R.id.bd_hour, TypedValue.COMPLEX_UNIT_SP, 12);
        }
        v.setTextViewText(R.id.bd_today, pillarText(t.m.day, style, gold, BaziViews.god(t, t.m.day)));
        v.setContentDescription(R.id.bd_today, "Today, " + Bazi.full(t.m.day)
                + (t.chart != null ? ", " + BaziViews.god(t, t.m.day) : ""));
        v.setTextViewText(R.id.bd_hour, pillarText(t.m.hour, style, lilac, BaziViews.god(t, t.m.hour)));
        v.setTextViewText(R.id.bd_hour_till, HdViews.till(c, t.now, t.m.hourEnd));
        // Gold: today's stem and your Day Master. Red or green: today's branch and yours.
        if (stem != null) {
            v.setViewVisibility(R.id.bd_stem_pill, View.VISIBLE);
            v.setTextViewText(R.id.bd_stem_pill, stem);
        } else {
            v.setViewVisibility(R.id.bd_stem_pill, View.GONE);
        }
        if (clash != null) {
            v.setViewVisibility(R.id.bd_pill, View.VISIBLE);
            v.setTextViewText(R.id.bd_pill, clash);
            v.setTextColor(R.id.bd_pill, c.getColor(R.color.bazi_clash_text));
            v.setInt(R.id.bd_pill, "setBackgroundResource", R.drawable.pill_clash);
        } else if (combine != null) {
            v.setViewVisibility(R.id.bd_pill, View.VISIBLE);
            v.setTextViewText(R.id.bd_pill, combine);
            v.setTextColor(R.id.bd_pill, c.getColor(R.color.bazi_combine_text));
            v.setInt(R.id.bd_pill, "setBackgroundResource", R.drawable.pill_combine);
        } else {
            v.setViewVisibility(R.id.bd_pill, View.GONE);
        }
        int o = t.m.officer;
        v.setViewVisibility(R.id.bd_avoid, View.GONE);
        if (t.chart == null) {
            v.setTextViewText(R.id.bd_officer, Bazi.officerName(o, style));
            v.setTextViewText(R.id.bd_good, "Add your birth date in Arcast for your Ten Gods");
        } else if (twoPills) {
            // Both pills: the Tong Shu note shortens to one line
            v.setTextViewText(R.id.bd_officer, Bazi.officerName(o, style) + " · good: " + Bazi.OFFICER_GOOD[o]);
            v.setTextViewTextSize(R.id.bd_officer, TypedValue.COMPLEX_UNIT_SP, 10);
            v.setViewVisibility(R.id.bd_good, View.GONE);
        } else {
            v.setTextViewText(R.id.bd_officer, Bazi.officerName(o, style));
            v.setViewVisibility(R.id.bd_good, View.VISIBLE);
            v.setTextViewText(R.id.bd_good, "good: " + Bazi.OFFICER_GOOD[o] + " · avoid: " + Bazi.OFFICER_AVOID[o]);
        }
        return v;
    }

    // ---------- BaZi Season ----------

    static RemoteViews season(Context c, BaziViews.Today t, int style) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_bazi_season);
        v.setOnClickPendingIntent(R.id.bs_root, openApp(c));
        int gold = c.getColor(R.color.widget_gold), lilac = c.getColor(R.color.widget_accent);
        int teal = c.getColor(R.color.bazi_teal);
        boolean english = style == Bazi.STYLE_ENGLISH;
        if (english) {
            for (int id : new int[]{R.id.bs_month, R.id.bs_year, R.id.bs_luck}) {
                v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, 13);
            }
        }
        v.setTextViewText(R.id.bs_month, pillarText(t.m.month, style, gold, BaziViews.god(t, t.m.month)));
        v.setTextViewText(R.id.bs_month_left, BaziViews.monthLeft(c, t));
        v.setTextViewText(R.id.bs_year, pillarText(t.m.year, style, lilac, BaziViews.god(t, t.m.year)));
        v.setTextViewText(R.id.bs_year_till, "till " + BaziViews.shortDate(t.m.yearEnd));
        v.setTextViewText(R.id.bs_next, BaziViews.nextTerm(styled(t, style)));
        if (t.chart == null) {
            v.setTextViewText(R.id.bs_luck, "Add your birth date in Arcast");
            v.setTextViewTextSize(R.id.bs_luck, TypedValue.COMPLEX_UNIT_SP, 11);
            v.setTextColor(R.id.bs_luck, c.getColor(R.color.widget_text_dim));
            v.setTextViewText(R.id.bs_luck_ages, "");
            v.setViewVisibility(R.id.bs_dm, View.GONE);
            return v;
        }
        v.setTextViewText(R.id.bs_dm, Bazi.dayMaster(t.dm(), style));
        v.setTextViewText(R.id.bs_luck_ages, BaziViews.luckAges(t));
        if (t.luck != null) {
            v.setTextViewText(R.id.bs_luck, pillarText(t.luck.pillar, style, teal, BaziViews.god(t, t.luck.pillar)));
        } else if (t.nextLuck != null) {
            v.setTextViewText(R.id.bs_luck, pillarText(t.nextLuck.pillar, style, teal, "from " +
                    VedicViews.date(t.nextLuck.start)));
        } else {
            v.setTextViewText(R.id.bs_luck, "Set luck direction in BaZi options");
            v.setTextViewTextSize(R.id.bs_luck, TypedValue.COMPLEX_UNIT_SP, 11);
            v.setTextColor(R.id.bs_luck, c.getColor(R.color.widget_text_dim));
        }
        return v;
    }

    /** The same moment with another writing style (for the widget's own option). */
    private static BaziViews.Today styled(BaziViews.Today t, int style) {
        if (t.s.bzStyle == style) return t;
        BaziViews.Today u = new BaziViews.Today();
        u.now = t.now;
        u.m = t.m;
        u.chart = t.chart;
        u.luck = t.luck;
        u.nextLuck = t.nextLuck;
        u.s = t.s.copy();
        u.s.bzStyle = style;
        return u;
    }
}
