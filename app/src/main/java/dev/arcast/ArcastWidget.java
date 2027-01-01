package dev.arcast;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.SubscriptSpan;
import android.text.style.SuperscriptSpan;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Home-screen widget, "Today's sky": an astrological weather forecast in a glance. A live clock
 * with the planetary hour beside it (or just the date, with the hour off) and the Moon; the slow
 * transit acting most strongly now, big, with when it goes exact; a "Today" line for a fast planet
 * going exact today; the busiest natal point; and the next
 * rarer sky events (full and new Moons, eclipses, stations, sign changes). Tapping it opens the app.
 *
 * It redraws every ~30 min (updatePeriodMillis), and whenever the app or its background check runs.
 * The planetary hour moves on by itself: a light alarm redraws just the hour's ring eight times an
 * hour and at the hour's end. It doesn't wake the phone; it goes off once the screen is on.
 *
 * On angel numbers (1:11, 2:22, 3:33, 4:44, 5:55, 11:11, 12:12, 12:34, and 22:22 on a 24-hour
 * clock) the clock glows for that minute. That needs on-the-minute alarms, which Android 12+ lets
 * an app set only once you allow "Alarms & reminders"; without it there's no glow. These alarms
 * don't wake the phone either: if the screen is off at 11:11, nothing happens.
 */
public class ArcastWidget extends AppWidgetProvider {

    // Heights in dp, matching widget_forecast.xml: padding, header, the big aspect with its timing line
    private static final int BASE = 20 + 24 + 55, EVENTS = 26, LINE = 17, HOUR_LINE = 14;
    /** The advice line (0.51) with its divider, at one line; it wraps further when there's room. */
    static final int ADVICE = 22;
    /** The sign-and-house captions under the headline's glyphs ("♑ 10H"): the picture grows by this. */
    static final int CAPTIONS = 14, TOP_IMG = 44;

    /** Lines that wrap onto a second line while the widget has room (see WidgetWrap). */
    static final WidgetWrap.Line[] WRAP = WidgetTerms.withAdvice(R.id.wf_advice, WidgetWrap.line(R.id.when, 1, 2),
            WidgetWrap.line(R.id.today, 1, 2), WidgetWrap.line(R.id.busiest, 1, 2), WidgetWrap.line(R.id.profection, 1, 2));

    /**
     * Rows the widget can do without, least useful first (0.53): when it's tight they go one at a time,
     * so words don't get cut. The busiest point, then the sky events, then the profection, then "Today".
     */
    static final int[][] DROPS = {{R.id.busiest}, {R.id.events}, {R.id.profection}, {R.id.today}};

    /** Redraws only the planetary hour (the ring and the line under the clock). */
    static final String ACTION_HOUR_TICK = "dev.arcast.WIDGET_HOUR_TICK";

    /** Turns the clock's angel-number glow on or off, on the minute. */
    static final String ACTION_ANGEL = "dev.arcast.WIDGET_ANGEL";

    /** What fits in a widget of a given size. */
    static final class Fit {
        boolean captions, advice, events, today, busiest, profection;
        int maxEvents;
    }

    static Fit fit(int widthDp, int heightDp) { return fit(widthDp, heightDp, false, false); }

    static Fit fit(int widthDp, int heightDp, boolean hour) { return fit(widthDp, heightDp, hour, false); }

    /**
     * The sign-and-house captions under the headline come first (they say where the aspect is),
     * then the event row (it's the rarer news), then the "Today" line (when there's a fast
     * planet going exact today), then the busiest-point line, which is the first to go on a busy day.
     * With the planetary hour on, the line under the clock (date and when the hour ends) always stays.
     */
    static Fit fit(int widthDp, int heightDp, boolean hour, boolean today) {
        return fit(widthDp, heightDp, hour, today, false);
    }

    /** The optional profection line, once switched on, comes right after the event row. */
    static Fit fit(int widthDp, int heightDp, boolean hour, boolean today, boolean profection) {
        return fit(widthDp, heightDp, hour, today, profection, true);
    }

    /** captions: whether there's a headline to caption (none on a quiet sky or before setup). */
    static Fit fit(int widthDp, int heightDp, boolean hour, boolean today, boolean profection, boolean captions) {
        return fit(widthDp, heightDp, hour, today, profection, captions, false);
    }

    /**
     * advice (0.51): there's a headline to advise on. The advice line comes right after the captions,
     * before the event row, as in the sketch: it's what a newcomer reads first.
     */
    static Fit fit(int widthDp, int heightDp, boolean hour, boolean today, boolean profection, boolean captions,
                   boolean advice) {
        Fit f = new Fit();
        int avail = heightDp - BASE - (hour ? HOUR_LINE : 0);
        f.captions = captions && avail >= CAPTIONS;
        if (f.captions) avail -= CAPTIONS;
        f.advice = advice && avail >= ADVICE;
        if (f.advice) avail -= ADVICE;
        f.events = avail >= EVENTS;
        if (f.events) avail -= EVENTS;
        f.profection = profection && avail >= LINE;
        if (f.profection) avail -= LINE;
        f.today = today && avail >= LINE;
        if (f.today) avail -= LINE;
        f.busiest = avail >= LINE;
        f.maxEvents = widthDp >= 150 ? Forecast.MAX_EVENTS : 1;
        return f;
    }

    private static Fit fitFor(AppWidgetManager m, int id, Forecast f) {
        Bundle o = m.getAppWidgetOptions(id);
        // In portrait the widget is minWidth × maxHeight
        int[] sz = WidgetWrap.sizeDp(m, id);
        int w = sz[0], h = sz[1];
        return fit(w > 0 ? w : 170, h > 0 ? h : 170, f.hour != null, f.ready && f.today != null, f.profection != null,
                f.ready && f.top != null, f.ready && f.top != null);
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
    public void onReceive(Context c, Intent i) {
        if (ACTION_ANGEL.equals(i.getAction())) {
            angelTick(c.getApplicationContext());   // quick: no forecast, so no thread needed
            return;
        }
        if (ACTION_HOUR_TICK.equals(i.getAction())) {
            final PendingResult pending = goAsync();
            final Context app = c.getApplicationContext();
            new Thread(() -> {
                try {
                    hourTick(app);
                } catch (RuntimeException e) {
                    android.util.Log.e("ArcastWidget", "hour tick failed", e);
                } finally {
                    pending.finish();
                }
            }).start();
            return;
        }
        super.onReceive(c, i);
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) WidgetOptions.clear(c, id);   // its own options go with it
    }

    @Override
    public void onDisabled(Context c) {
        scheduleTick(c, 0);
        scheduleAngel(c, 0);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        redraw(c, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle newOptions) {
        redraw(c, new int[]{id});
    }

    /** The work (timing searches, the month ahead) takes a moment, so it runs off the main thread. */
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
        Settings base = Settings.load(c);
        long now = System.currentTimeMillis();
        // Each widget can have its own options; widgets with the same ones share the work
        java.util.Map<String, Forecast> made = new java.util.HashMap<>();
        Forecast f = null;
        for (int id : ids) {
            Settings ws = WidgetOptions.forWidget(c, base, id);
            String key = WidgetOptions.signature(ws);
            Forecast fw = made.get(key);
            if (fw == null) {
                fw = Forecast.make(ws.western(), now);   // keeps its own system
                made.put(key, fw);
            }
            // 0.54.1: a failure no longer leaves the old picture up; it draws plainly and is noted in Settings
            try {
                m.updateAppWidget(id, WidgetWrap.fit(c, views(c, fw, fitFor(m, id, fw)), m, id, DROPS, WRAP));
                WidgetErrors.ok(c, "Western");
            } catch (RuntimeException e) {
                WidgetErrors.record(c, "Western", e);
                try {
                    m.updateAppWidget(id, views(c, fw, fit(170, 170)));
                } catch (RuntimeException again) {
                    WidgetErrors.record(c, "Western (plain)", again);
                }
            }
            if (f == null || (f.hour == null && fw.hour != null)) f = fw;
        }
        if (f == null) f = Forecast.make(base.western(), now);
        scheduleTick(c, f.hour == null ? 0 : Forecast.nextTick(f.hour, f.now));
        boolean is24 = android.text.format.DateFormat.is24HourFormat(c);
        scheduleAngel(c, angelOn(c, f) ? Angel.nextChange(System.currentTimeMillis(), is24) : 0);
    }

    // ---------- the angel-number glow ----------

    /** Whether the phone lets Arcast set on-the-minute alarms (always before Android 12). */
    static boolean exactAllowed(Context c) {
        if (android.os.Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am != null && am.canScheduleExactAlarms();
    }

    /** The glow can show: it's switched on, the clock is showing, and on-the-minute alarms are allowed. */
    static boolean angelOn(Context c, Forecast f) {
        return f.angel && f.hour != null && exactAllowed(c);
    }

    /** Shows the glowing clock or the plain one. */
    static void glow(RemoteViews v, boolean on) {
        v.setViewVisibility(R.id.clock, on ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.clock_glow, on ? View.VISIBLE : View.GONE);
    }

    /** On the minute: glow if the clock shows an angel number now (checked again, in case it's late), and set the next change. */
    private static void angelTick(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ArcastWidget.class));
        Settings s = Settings.load(c);
        long now = System.currentTimeMillis();
        boolean on = ids != null && ids.length > 0 && s.widgetAngel && exactAllowed(c)
                && Forecast.hourFor(s, now) != null;
        if (!on) {
            scheduleAngel(c, 0);
            if (ids != null && ids.length > 0) {
                RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
                glow(v, false);
                m.partiallyUpdateAppWidget(ids, v);
            }
            return;
        }
        boolean is24 = android.text.format.DateFormat.is24HourFormat(c);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        glow(v, Angel.at(now, is24));
        m.partiallyUpdateAppWidget(ids, v);
        scheduleAngel(c, Angel.nextChange(now, is24));
    }

    /**
     * An on-the-minute alarm for the next glow change (at = 0 cancels it). It doesn't wake the phone:
     * with the screen off it waits, and the tick then checks the time again.
     */
    static void scheduleAngel(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 12,
                new Intent(c, ArcastWidget.class).setAction(ACTION_ANGEL),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0 || !exactAllowed(c)) { am.cancel(pi); return; }
        try {
            am.setExact(AlarmManager.RTC, at, pi);
        } catch (SecurityException e) {   // the permission was taken back just now
            am.cancel(pi);
        }
    }

    // ---------- the planetary hour, between full redraws ----------

    /** Moves the hour's ring on (or to the next hour) without redoing the forecast. */
    private static void hourTick(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ArcastWidget.class));
        if (ids == null || ids.length == 0) { scheduleTick(c, 0); return; }
        long now = System.currentTimeMillis();
        Sky.Hour h = Forecast.hourFor(Settings.load(c), now);
        if (h == null) {             // switched off, or no sunrise here: redraw it all as the plain date
            draw(c, ids);
            return;
        }
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        hour(c, v, h, now);
        m.partiallyUpdateAppWidget(ids, v);
        scheduleTick(c, Forecast.nextTick(h, now));
    }

    /**
     * A light alarm for the next step of the ring (at = 0 cancels it). Not a wake-up alarm: while
     * the screen is off it waits, and goes off as soon as the phone is in use again.
     */
    static void scheduleTick(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 11,
                new Intent(c, ArcastWidget.class).setAction(ACTION_HOUR_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    /** The planetary hour beside the clock: its glyph in a ring, and "Wed 16 · until 2:41" under it. */
    static void hour(Context c, RemoteViews v, Sky.Hour h, long now) {
        int px = Math.round(20 * c.getResources().getDisplayMetrics().density);
        v.setImageViewBitmap(R.id.hour_ring, hourRing(c, h.ruler, Forecast.hourDone(h, now), px));
        boolean h24 = android.text.format.DateFormat.is24HourFormat(c);
        String until = new SimpleDateFormat(h24 ? "H:mm" : "h:mm", Locale.getDefault()).format(new Date(roundMinute(h.end)));
        // Plain labels: "Sun hour · until 2:41" in place of the date
        String lead = Settings.plainLabels(c) ? Ephemeris.NAMES[h.ruler] + " hour"
                : new SimpleDateFormat("EEE d", Locale.getDefault()).format(new Date(now));
        v.setTextViewText(R.id.hour_line, lead + " · until " + until);
        v.setContentDescription(R.id.hour_ring, Ephemeris.NAMES[h.ruler] + " hour, until "
                + android.text.format.DateFormat.getTimeFormat(c).format(new Date(roundMinute(h.end))));
    }

    static long roundMinute(long t) { return (t + 30_000L) / 60_000L * 60_000L; }

    /** The hour's glyph in a thin ring; the lilac arc grows clockwise from the top as the hour goes by. */
    static Bitmap hourRing(Context c, int ruler, float done, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        int accent = c.getColor(R.color.widget_accent);
        float stroke = Math.max(2f, px * 0.08f), r = px / 2f;
        RectF box = new RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setColor(c.getColor(R.color.widget_ring_track));
        k.drawOval(box, p);
        p.setColor(accent);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (done > 0.01f) k.drawArc(box, -90, 360 * done, false, p);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(accent);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(px * 0.6f);
        String g = Ephemeris.GLYPHS[ruler];
        android.graphics.Rect bounds = new android.graphics.Rect();
        t.getTextBounds(g, 0, g.length(), bounds);
        k.drawText(g, r, r - bounds.exactCenterY(), t);
        return b;
    }

    // ---------- drawing ----------

    static RemoteViews views(Context c, Forecast f, Fit fit) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_forecast);
        int accent = c.getColor(R.color.widget_accent), white = c.getColor(R.color.widget_text),
                dim = c.getColor(R.color.widget_text_dim);

        v.setTextViewText(R.id.date, new SimpleDateFormat("EEE d", Locale.getDefault()).format(new Date(f.now)));
        // A live clock with the planetary hour, or just the date
        boolean hr = f.hour != null;
        v.setViewVisibility(R.id.date, hr ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.clock_box, hr ? View.VISIBLE : View.GONE);
        v.setViewVisibility(R.id.hour_line, hr ? View.VISIBLE : View.GONE);
        if (hr) {
            boolean is24 = android.text.format.DateFormat.is24HourFormat(c);
            v.setViewVisibility(R.id.ampm, is24 ? View.GONE : View.VISIBLE);
            hour(c, v, f.hour, f.now);
            glow(v, angelOn(c, f) && Angel.at(System.currentTimeMillis(), is24));
        }
        boolean plain = Settings.plainLabels(c);
        if (hr) {
            WidgetTerms.tap(c, v, R.id.hour_ring, "phour");
            WidgetTerms.tap(c, v, R.id.hour_line, "phour");
        }
        int moonPx = Math.round(14 * c.getResources().getDisplayMetrics().density);
        v.setImageViewBitmap(R.id.moon, moon(c, f.elongation, moonPx));
        v.setContentDescription(R.id.moon, "Moon " + f.litPercent + "% lit, in " + Sky.SIGN_NAMES[f.moonSign]);

        // The strongest slow transit now (or, with none live, a fast one)
        v.setTextViewTextSize(R.id.top, TypedValue.COMPLEX_UNIT_SP, 32);
        v.setViewVisibility(R.id.top, View.VISIBLE);
        v.setViewVisibility(R.id.top_img, View.GONE);
        v.setViewVisibility(R.id.top_img_cap, View.GONE);
        v.setTextColor(R.id.when, dim);
        WidgetTerms.advice(v, R.id.wf_advice, R.id.wf_advice_div, null);
        if (!f.ready) {
            v.setTextViewTextSize(R.id.top, TypedValue.COMPLEX_UNIT_SP, 20);
            v.setTextViewText(R.id.top, "Arcast");
            v.setTextViewText(R.id.when, "Add your birth date in the app");
        } else if (f.top == null) {
            v.setTextViewTextSize(R.id.top, TypedValue.COMPLEX_UNIT_SP, 20);
            v.setTextViewText(R.id.top, "Quiet sky");
            v.setTextViewText(R.id.when, "nothing applying right now");
        } else {
            TransitEngine.Transit t = f.top.t;
            v.setTextViewText(R.id.top, topText(c, t));
            // A1: the picture stacks the small t / n tags and ℞ on each glyph, and (with room) each
            // planet's sign and house under it
            int img = fit.captions ? R.id.top_img_cap : R.id.top_img;
            try {
                v.setImageViewBitmap(img, topArt(c, t, fit.captions, plain));
                v.setViewVisibility(img, View.VISIBLE);
                v.setViewVisibility(R.id.top, View.GONE);
            } catch (RuntimeException e) {
                android.util.Log.w("ArcastWidget", "headline art failed", e);
            }
            String when = when(c, f.top, f.now);
            // The aspect's name leads the timing line, so a newcomer can tap it (0.51)
            SpannableStringBuilder wl = new SpannableStringBuilder(WidgetTerms.term(Plain.ASPECT[t.aspect],
                    TransitEngine.ASPECT_NAMES[t.aspect], plain));
            wl.append(" · ").append(when);
            v.setTextViewText(R.id.when, wl);
            for (int id : new int[]{R.id.when, R.id.top, R.id.top_img, R.id.top_img_cap}) {
                WidgetTerms.tap(c, v, id, "aspect:" + t.aspect);
            }
            if (fit.advice) {
                WidgetTerms.advice(v, R.id.wf_advice, R.id.wf_advice_div,
                        Plain.westernShort(t.transiting, t.aspect, t.natal, t.houseB));
                WidgetTerms.tap(c, v, R.id.wf_advice, Plain.westernKey(t.transiting, t.aspect, t.natal, t.houseA, t.houseB));
            }
            boolean soon = f.top.exactNow || (f.top.exactAt > 0 && f.top.exactAt - f.now < Forecast.DAY);
            v.setTextColor(R.id.when, soon ? accent : dim);
            String said = (t.retro ? "retrograde " : "") + Ephemeris.NAMES[t.transiting] + " "
                    + placeWords(t.transitLon, t.houseA) + " "
                    + TransitEngine.ASPECT_NAMES[t.aspect] + " " + (t.sky ? "" : "natal ") + Ephemeris.NAMES[t.natal]
                    + " " + placeWords(t.otherLon, t.houseB) + ", " + when;
            v.setContentDescription(R.id.top, said);
            v.setContentDescription(img, said);
        }

        // A fast planet going exact today
        boolean today = fit.today && f.ready && f.today != null;
        v.setViewVisibility(R.id.today, today ? View.VISIBLE : View.GONE);
        if (today) {
            v.setTextViewText(R.id.today, todayText(c, f.today, f.now, white, accent));
            v.setContentDescription(R.id.today, "Today: " + Ephemeris.NAMES[f.today.t.transiting] + " "
                    + TransitEngine.ASPECT_NAMES[f.today.t.aspect] + " " + (f.today.t.sky ? "" : "natal ")
                    + Ephemeris.NAMES[f.today.t.natal] + ", " + (f.today.exactNow ? "exact now"
                    : "exact at " + android.text.format.DateFormat.getTimeFormat(c).format(new Date(f.today.exactAt))));
        }

        // The busiest natal point
        boolean busy = fit.busiest && f.ready && f.busiest >= 0;
        v.setViewVisibility(R.id.busiest, busy ? View.VISIBLE : View.GONE);
        if (busy) {
            SpannableStringBuilder b = new SpannableStringBuilder(f.busiestNatal ? "busiest: natal " : "busiest: ");
            int at = b.length();
            b.append(Ephemeris.GLYPHS[f.busiest]).append(" ×").append(String.valueOf(f.busiestCount));
            b.setSpan(new ForegroundColorSpan(white), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (f.busiestNatal && f.busiest == Settings.load(c).finalDispositor()) {
                b.setSpan(new ForegroundColorSpan(c.getColor(R.color.natal_dispositor)), at,
                        at + Ephemeris.GLYPHS[f.busiest].length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            b.setSpan(new StyleSpan(Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            v.setTextViewText(R.id.busiest, b);
            WidgetTerms.tap(c, v, R.id.busiest, "busiest");
        }

        // The rarer sky events: one when it's an eclipse (spelled out) or the widget is narrow, else two
        int n = Math.min(fit.maxEvents, f.events.size());
        for (int i = 0; i < n; i++) if (Forecast.eclipse(f.events.get(i))) n = i == 0 ? 1 : i;
        boolean events = fit.events && n > 0;
        v.setViewVisibility(R.id.events, events ? View.VISIBLE : View.GONE);
        if (events) {
            event(c, v, f.events.get(0), f.now, R.id.ev1_mark, R.id.ev1, white, accent);
            v.setViewVisibility(R.id.ev2_box, n > 1 ? View.VISIBLE : View.GONE);
            if (n > 1) event(c, v, f.events.get(1), f.now, R.id.ev2_mark, R.id.ev2, white, accent);
        }

        // The optional profection line: the year's lord and house, in teal
        boolean prof = fit.profection && f.profection != null;
        v.setViewVisibility(R.id.profection, prof ? View.VISIBLE : View.GONE);
        if (prof) {
            v.setTextViewText(R.id.profection, f.profection);
            v.setContentDescription(R.id.profection, f.profection.replace("·", ",") + ", your annual profection");
            WidgetTerms.tap(c, v, R.id.profection, "profection");
        }

        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.widget_root, open);
        return v;
    }

    /**
     * The color for a transit's natal glyph: soft gold when that natal planet is your chart's final
     * dispositor (traditional rulers, one final dispositor only), else the given color.
     */
    static int natalColor(Context c, TransitEngine.Transit t, int otherwise) {
        return !t.sky && t.natal == Settings.load(c).finalDispositor() ? c.getColor(R.color.natal_dispositor) : otherwise;
    }

    /** "♄ □ ♅" with the aspect colored: pink for hard, blue for soft, lilac for conjunctions. */
    static CharSequence topText(Context c, TransitEngine.Transit t) {
        int kind = TransitEngine.ASPECT_KIND[t.aspect];
        int color = c.getColor(kind == 2 || kind == 3 ? R.color.widget_hard
                : kind == 1 || kind == 4 ? R.color.widget_soft : R.color.widget_accent);
        SpannableStringBuilder b = new SpannableStringBuilder(Ephemeris.GLYPHS[t.transiting]);
        tags(c, b, "t", t.retro);
        b.append(" ");
        int at = b.length();
        b.append(TransitEngine.ASPECT_GLYPHS[t.aspect]);
        b.setSpan(new ForegroundColorSpan(color), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" ");
        at = b.length();
        b.append(Ephemeris.GLYPHS[t.natal]);
        int gold = natalColor(c, t, 0);
        if (gold != 0) b.setSpan(new ForegroundColorSpan(gold), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tags(c, b, t.sky ? "t" : "n", t.sky && t.otherRetro);
        return b;
    }

    /** A1 in a line of text: ℞ raised and the t / n tag lowered, both small, after a glyph. */
    static void tags(Context c, SpannableStringBuilder b, String tag, boolean retro) {
        if (retro) {
            int at = b.length();
            b.append(TransitEngine.RETRO);
            b.setSpan(new RelativeSizeSpan(0.45f), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new SuperscriptSpan(), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_hard)), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        int at = b.length();
        b.append(tag);
        b.setSpan(new RelativeSizeSpan(0.45f), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new SubscriptSpan(), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_text_dim)), at, b.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /**
     * A planet's place for the caption under its glyph: its sign and the natal house it's in, "♑ 10H".
     * Just the sign when the house isn't known (no birth time, or the point is the Ascendant or Midheaven).
     */
    static String caption(double lon, int house) {
        String sign = Ephemeris.SIGN_GLYPHS[Ephemeris.signOf(lon)];
        return house > 0 ? sign + " " + house + "H" : sign;
    }

    /** With Plain labels, the house's part of life after it: "♊ 2H money". */
    static String caption(double lon, int house, boolean plain) {
        String s = caption(lon, house);
        return plain && house >= 1 && house <= 12 ? s + " " + Plain.HOUSE_WORD[house] : s;
    }

    /** The same in words, for screen readers: "in Capricorn, 10th house". */
    static String placeWords(double lon, int house) {
        String sign = "in " + Sky.SIGN_NAMES[Ephemeris.signOf(lon)];
        return house > 0 ? sign + ", " + Ephemeris.ordinal(house) + " house" : sign;
    }

    static Bitmap topArt(Context c, TransitEngine.Transit t) { return topArt(c, t, false, false); }

    static Bitmap topArt(Context c, TransitEngine.Transit t, boolean captions) { return topArt(c, t, captions, false); }

    /**
     * The headline as a picture: each planet glyph with t / n below at the right and ℞ above. With
     * captions, each planet's sign and house sit under it: the transiting planet's sign now and the
     * natal house it's passing through, the natal planet's own sign and house.
     */
    static Bitmap topArt(Context c, TransitEngine.Transit t, boolean captions, boolean plain) {
        int kind = TransitEngine.ASPECT_KIND[t.aspect];
        int color = c.getColor(kind == 2 || kind == 3 ? R.color.widget_hard
                : kind == 1 || kind == 4 ? R.color.widget_soft : R.color.widget_accent);
        int white = c.getColor(R.color.widget_text), dim = c.getColor(R.color.widget_text_dim),
                pink = c.getColor(R.color.widget_hard);
        java.util.List<GlyphArt.Item> row = GlyphArt.items();
        GlyphArt.Item a = new GlyphArt.Item(Ephemeris.GLYPHS[t.transiting], white).below("t", dim);
        if (t.retro) a.above(TransitEngine.RETRO, pink);
        row.add(a);
        row.add(new GlyphArt.Item(TransitEngine.ASPECT_GLYPHS[t.aspect], color).scale(0.9f));
        GlyphArt.Item b = new GlyphArt.Item(Ephemeris.GLYPHS[t.natal], natalColor(c, t, white)).below(t.sky ? "t" : "n", dim);
        if (t.sky && t.otherRetro) b.above(TransitEngine.RETRO, pink);
        if (captions) {
            a.caption(caption(t.transitLon, t.houseA, plain), dim);
            b.caption(caption(t.otherLon, t.houseB, plain), dim);
        }
        row.add(b);
        return GlyphArt.draw(c, row, 30, 0.22f, captions ? CAPTIONS / (float) TOP_IMG : 0f);
    }

    /**
     * The "Today" line: "Today ☉ □ AC · 3:40 PM", or "· now" while it's exact. The aspect keeps its
     * hard/soft color, and the time is lilac within the hour, like the big slot's timing line.
     */
    static CharSequence todayText(Context c, Forecast.Row r, long now, int white, int accent) {
        SpannableStringBuilder b = new SpannableStringBuilder("Today ");
        int at = b.length();
        b.append(topText(c, r.t));
        b.setSpan(new ForegroundColorSpan(white), at, at + Ephemeris.GLYPHS[r.t.transiting].length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int natalAt = b.toString().lastIndexOf(Ephemeris.GLYPHS[r.t.natal]);
        if (natalAt >= at) {
            b.setSpan(new ForegroundColorSpan(natalColor(c, r.t, white)), natalAt, natalAt + Ephemeris.GLYPHS[r.t.natal].length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        b.setSpan(new StyleSpan(Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" · ");
        at = b.length();
        b.append(r.exactNow ? "now" : android.text.format.DateFormat.getTimeFormat(c).format(new Date(r.exactAt)));
        if (r.exactNow || r.exactAt - now < Forecast.HOUR) {
            b.setSpan(new ForegroundColorSpan(accent), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    /**
     * "exact now", "exact 3:40 PM", "exact Wed", "exact 10 Feb", or just "applying". A date to go exact
     * already says it's applying, so the word is left out to keep the line short (0.53).
     */
    static String when(Context c, Forecast.Row r, long now) {
        if (r.exactNow) return "exact now";
        if (r.exactAt > 0) return "exact " + day(c, r.exactAt, now, true);
        return "applying";
    }

    /** One event: a Moon or eclipse mark where it has one, then its symbols or name, then the day. */
    private static void event(Context c, RemoteViews v, Sky.Event e, long now, int markId, int textId,
                              int white, int accent) {
        int mark = 0;
        String what = "";
        String g = e.body >= 0 ? Ephemeris.GLYPHS[e.body] : "";
        switch (e.type) {
            case Sky.FULL_MOON: mark = R.drawable.ev_full; break;
            case Sky.NEW_MOON: mark = R.drawable.ev_new; break;
            case Sky.SOLAR_ECLIPSE: mark = R.drawable.ev_solar; what = "Solar eclipse"; break;
            case Sky.LUNAR_ECLIPSE: mark = R.drawable.ev_lunar; what = "Lunar eclipse"; break;
            case Sky.STATION_R: what = g + TransitEngine.RETRO; break;
            case Sky.STATION_D: what = g + "D"; break;
            case Sky.INGRESS: what = g + "→" + Ephemeris.SIGN_GLYPHS[e.sign]; break;
            default: what = g;
        }
        v.setViewVisibility(markId, mark != 0 ? View.VISIBLE : View.GONE);
        if (mark != 0) v.setImageViewResource(markId, mark);
        SpannableStringBuilder b = new SpannableStringBuilder();
        if (!what.isEmpty()) {
            b.append(what);
            b.setSpan(new ForegroundColorSpan(white), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (!Forecast.eclipse(e)) b.setSpan(new RelativeSizeSpan(1.15f), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.append(" ");
        }
        String when = day(c, e.time, now, false);
        int at = b.length();
        b.append(when);
        if (when.equals("today")) {
            b.setSpan(new ForegroundColorSpan(accent), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        v.setTextViewText(textId, b);
        v.setContentDescription(textId, eventWords(e) + ", " + when);
    }

    /** In words, for screen readers. */
    static String eventWords(Sky.Event e) {
        String name = e.body >= 0 ? Ephemeris.NAMES[e.body] : "";
        switch (e.type) {
            case Sky.FULL_MOON: return "Full Moon";
            case Sky.NEW_MOON: return "New Moon";
            case Sky.SOLAR_ECLIPSE: return "Solar eclipse";
            case Sky.LUNAR_ECLIPSE: return "Lunar eclipse";
            case Sky.STATION_R: return name + " turns retrograde";
            case Sky.STATION_D: return name + " turns direct";
            case Sky.INGRESS: return name + " enters " + Sky.SIGN_NAMES[e.sign];
            default: return name;
        }
    }

    /** The Moon as it looks now: lit on the right while waxing, on the left while waning. */
    static Bitmap moon(Context c, double elongation, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int lit = c.getColor(R.color.widget_moon_lit), dark = c.getColor(R.color.widget_moon_dark);
        float r = px / 2f;
        RectF box = new RectF(0, 0, px, px);
        p.setColor(dark);
        k.drawCircle(r, r, r, p);
        double illum = (1 - Math.cos(Math.toRadians(elongation))) / 2;
        boolean waxing = elongation < 180;
        p.setColor(lit);
        k.drawArc(box, waxing ? -90 : 90, 180, true, p);
        float half = (float) Math.abs(1 - 2 * illum) * r;
        p.setColor(illum < 0.5 ? dark : lit);
        k.drawOval(new RectF(r - half, 0, r + half, px), p);
        return b;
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
