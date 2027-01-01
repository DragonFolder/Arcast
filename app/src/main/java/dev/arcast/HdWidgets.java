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
import android.view.View;
import android.widget.RemoteViews;

/**
 * Draws the two fixed 2×2 Human Design widgets. Each keeps the HD system whatever the app shows.
 * HD Sky: the channel today's sky completes for you that ends soonest, its gates, a mini bodygraph,
 * the centers you borrow and your Type. HD Day: the clock, the Sun's gate as the theme, the Moon's
 * gate, and what a borrowed center means for how you decide.
 */
final class HdWidgets {
    private HdWidgets() {}

    static final String ACTION_TICK = "dev.arcast.HD_TICK";
    private static final long MIN = 60_000L;

    static void requestUpdate(Context c) {
        send(c, HdSkyWidget.class);
        send(c, HdDayWidget.class);
    }

    static boolean any(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return false;
        for (Class<?> k : new Class<?>[]{HdSkyWidget.class, HdDayWidget.class}) {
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
    static final WidgetWrap.Line[] DAY_WRAP = WidgetTerms.withAdvice(R.id.hd_advice, WidgetWrap.line(R.id.hd_theme, 1, 3),
            WidgetWrap.line(R.id.hd_earth, 1, 2), WidgetWrap.line(R.id.hd_moon, 1, 3), WidgetWrap.line(R.id.hd_why, 2, 6));

    /** HD Day rows to hide when it's tight, before cutting words (0.53): the description, then the Earth row. */
    static final int[][] DAY_DROPS = {{R.id.hd_why}, {R.id.hd_earth_row}};
    static final WidgetWrap.Line[] SKY_WRAP = WidgetTerms.withAdvice(R.id.hs_advice, WidgetWrap.line(R.id.hs_head, 1, 2),
            WidgetWrap.line(R.id.hs_gates, 1, 2), WidgetWrap.line(R.id.hs_gates_b, 1, 2), WidgetWrap.line(R.id.hs_till, 1, 2),
            WidgetWrap.line(R.id.hs_typeline, 2, 4));

    static void draw(Context c, Class<?> cls, int[] ids) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        Settings s = Settings.load(c);
        long now = System.currentTimeMillis();
        HdViews.Today t = HdViews.compute(s, now, true);
        boolean sky = cls == HdSkyWidget.class;
        String name = sky ? "HD Sky" : "HD Day";
        for (int id : ids) {
            // 0.54.1: a failure no longer leaves the old picture up; it draws plainly and is noted in Settings
            try {
                m.updateAppWidget(id, sky ? WidgetWrap.fit(c, sky(c, t), m, id, SKY_WRAP)
                        : WidgetWrap.fit(c, day(c, t), m, id, DAY_DROPS, DAY_WRAP));
                WidgetErrors.ok(c, name);
            } catch (RuntimeException e) {
                WidgetErrors.record(c, name, e);
                try {
                    m.updateAppWidget(id, sky ? sky(c, t) : day(c, t));
                } catch (RuntimeException again) {
                    WidgetErrors.record(c, name + " (plain)", again);
                }
            }
        }
        schedule(c, next(t));
    }

    /** The next moment either widget's text changes. */
    static long next(HdViews.Today t) {
        long n = t.now + 30 * MIN;
        HumanDesign.Now k = t.sky;
        for (long e : new long[]{k.sunEnd, k.moonEnd}) if (e > t.now) n = Math.min(n, e);
        for (HumanDesign.Hit h : k.hits) if (h.end > t.now) n = Math.min(n, h.end);
        for (HumanDesign.Active x : k.active) if (x.end > t.now) n = Math.min(n, x.end);
        if (t.cycle != null && t.cycle.today >= 0) n = Math.min(n, t.cycle.dayEnd(t.cycle.today));
        if (t.decisionEnd > t.now) n = Math.min(n, t.decisionEnd);
        if (t.decisionDoneAt > 0) n = Math.min(n, t.decisionDoneAt + HdViews.DAY);
        return n;
    }

    static void schedule(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 17,
                new Intent(c, HdDayWidget.class).setAction(ACTION_TICK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setWindow(AlarmManager.RTC, Math.max(now + 5_000L, at + 2_000L), 30_000L, pi);
    }

    // ---------- HD Sky ----------

    static RemoteViews sky(Context c, HdViews.Today t) {
        // A Reflector has no channels of their own to complete, so the Moon ring takes HD Sky's place
        if (t.reflector() && t.cycle != null) return ReflectorViews.widget(c, t, openApp(c));
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_hd_sky);
        v.setOnClickPendingIntent(R.id.hs_root, openApp(c));
        int lilac = c.getColor(R.color.widget_accent), dim = c.getColor(R.color.widget_text_dim);
        int white = c.getColor(R.color.widget_text);
        HumanDesign.Now n = t.sky;
        if (t.chart == null) {
            v.setTextViewText(R.id.hs_head, "Add your birth date in Arcast");
            v.setTextViewTextSize(R.id.hs_head, android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            v.setTextColor(R.id.hs_head, white);
            for (int id : new int[]{R.id.hs_gates_row, R.id.hs_till, R.id.hs_more, R.id.hs_borrowed,
                    R.id.hs_type, R.id.hs_typeline}) v.setViewVisibility(id, View.GONE);
            WidgetTerms.advice(v, R.id.hs_advice, R.id.hs_advice_div, null);
            setGraph(c, v, null, n, 78);
            return v;
        }
        // Layout A: one headline channel (yours first, then one defining an open center of yours, then
        // the longest-lasting), its gate names and end; every other channel today on a short line,
        // yours in lilac, the sky's own (none of your gates) in white. Never "+N".
        HumanDesign.Active h = n.headline();
        int others = 0;
        if (h != null) {
            SpannableStringBuilder head = new SpannableStringBuilder(HumanDesign.CHANNEL_NAMES[h.channel]);
            head.setSpan(new android.text.style.UnderlineSpan(), 0, head.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int at = head.length();
            head.append(" ").append(String.valueOf(h.gateA)).append("–").append(String.valueOf(h.gateB));
            head.setSpan(new ForegroundColorSpan(dim), at, head.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            head.setSpan(new RelativeSizeSpan(0.7f), at, head.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            v.setTextViewText(R.id.hs_head, head);
            v.setTextColor(R.id.hs_head, h.personal ? lilac : white);
            v.setContentDescription(R.id.hs_head, "Channel " + HumanDesign.CHANNEL_NAMES[h.channel] + ", gates "
                    + h.gateA + " and " + h.gateB + (h.personal ? ", completing your gate " + h.gateA : ""));
            // Each gate with its hexagram, all the same size: your gate white, the sky's lilac
            v.setTextViewText(R.id.hs_gates, h.gateA + " " + HumanDesign.GATE_NAMES[h.gateA]);
            v.setTextViewText(R.id.hs_gates_b, h.gateB + " " + HumanDesign.GATE_NAMES[h.gateB]);
            v.setViewVisibility(R.id.hs_gates_b, View.VISIBLE);
            hex(c, v, R.id.hs_hex_a, h.gateA, 0, white);
            hex(c, v, R.id.hs_hex_b, h.gateB, 0, h.personal ? lilac : white);
            v.setTextViewText(R.id.hs_till, h.end > 0 ? "complete " + HdViews.till(c, t.now, h.end)
                    : "complete for now");
            WidgetTerms.tap(c, v, R.id.hs_head, "channel:" + h.channel);
            WidgetTerms.tap(c, v, R.id.hs_gates_row, "channel:" + h.channel);
            WidgetTerms.tap(c, v, R.id.hs_till, "channel:" + h.channel);
            SpannableStringBuilder more = new SpannableStringBuilder();
            for (int i = 1; i < n.active.size(); i++) {
                HumanDesign.Active x = n.active.get(i);
                if (more.length() > 0) more.append("\n");
                int from = more.length();
                more.append(HumanDesign.CHANNEL_NAMES[x.channel]);
                more.setSpan(new ForegroundColorSpan(x.personal ? lilac : white), from, more.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                more.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), from, more.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                int rest = more.length();
                more.append(" ").append(String.valueOf(x.gateA)).append("–").append(String.valueOf(x.gateB))
                        .append(" · ").append(lasts(c, t.now, x.end));
                more.setSpan(new ForegroundColorSpan(dim), rest, more.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                others++;
            }
            if (others == 0) {
                v.setViewVisibility(R.id.hs_more, View.GONE);
            } else {
                v.setViewVisibility(R.id.hs_more, View.VISIBLE);
                v.setTextViewText(R.id.hs_more, more);
                if (others >= 4) v.setTextViewTextSize(R.id.hs_more, android.util.TypedValue.COMPLEX_UNIT_SP, 9);
            }
        } else {
            v.setViewVisibility(R.id.hs_more, View.GONE);
            v.setTextViewText(R.id.hs_head, "No channel today");
            v.setTextColor(R.id.hs_head, white);
            v.setTextViewTextSize(R.id.hs_head, android.util.TypedValue.COMPLEX_UNIT_SP, 14);
            v.setTextViewText(R.id.hs_gates, "Nothing completes your hanging gates");
            v.setViewVisibility(R.id.hs_gates_b, View.GONE);
            v.setTextViewText(R.id.hs_till, "☉ " + HdViews.gl(n, HumanDesign.SUN) + " "
                    + HumanDesign.gateName(n.gate[HumanDesign.SUN]));
        }
        // Every borrowed center, in full (never "+2"): the names wrap onto more lines, and the more
        // there are, the smaller the bodygraph gets and the Type's one-liner steps aside to make room.
        SpannableStringBuilder b = new SpannableStringBuilder("Borrowed: ");
        b.setSpan(new ForegroundColorSpan(dim), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int total = 0;
        for (int cen : HumanDesign.BORROW_ORDER) {
            if (!n.borrowed[cen]) continue;
            if (total++ > 0) b.append(", ");
            b.append(HumanDesign.CENTERS[cen]);
        }
        // Crowded: the bodygraph shrinks first, then the text
        float crowd = total / 2f + others;
        setGraph(c, v, t.chart, n, crowd <= 1 ? 78 : crowd <= 2 ? 66 : crowd <= 3 ? 56 : 48);
        if (total == 0) {
            v.setViewVisibility(R.id.hs_borrowed, View.GONE);
        } else {
            v.setTextViewText(R.id.hs_borrowed, b);
            if (total >= 4 || crowd > 3) v.setTextViewTextSize(R.id.hs_borrowed, android.util.TypedValue.COMPLEX_UNIT_SP, 10);
        }
        if (total >= 3 || crowd >= 2) v.setViewVisibility(R.id.hs_typeline, View.GONE);
        v.setTextViewText(R.id.hs_type, WidgetTerms.term(null, HumanDesign.TYPES[t.chart.type], false));
        v.setTextViewText(R.id.hs_typeline, HumanDesign.typeLine(t.chart.type));
        WidgetTerms.tap(c, v, R.id.hs_type, "type:" + t.chart.type);
        WidgetTerms.tap(c, v, R.id.hs_typeline, "type:" + t.chart.type);
        if (total > 0) WidgetTerms.tap(c, v, R.id.hs_borrowed, "borrowed");
        WidgetTerms.advice(v, R.id.hs_advice, R.id.hs_advice_div, Plain.hdSky(t.chart.type, h == null ? -1 : h.channel,
                h == null || h.end <= 0 ? 0 : h.end - t.now));
        return v;
    }

    /** "till 9:40 PM" within the day, otherwise "4 days" (or "for now" when it runs past the search). */
    static String lasts(Context c, long now, long end) {
        if (end <= 0) return "for now";
        long left = end - now;
        if (left < 20 * 3_600_000L) return HdViews.till(c, now, end);
        long days = Math.max(1, Math.round(left / 86_400_000.0));
        return days == 1 ? "1 day" : days + " days";
    }

    private static void setGraph(Context c, RemoteViews v, HumanDesign.Chart ch, HumanDesign.Now n, int dp) {
        int px = Math.round(dp * c.getResources().getDisplayMetrics().density);
        try {
            v.setImageViewBitmap(R.id.hs_graph, HdViews.bodygraph(ch, n, px, c.getColor(R.color.widget_text),
                    c.getColor(R.color.widget_accent), 0x80FFFFFF));
            if (ch != null) v.setContentDescription(R.id.hs_graph, HdViews.bodygraphText(ch, n));
        } catch (RuntimeException e) {
            v.setViewVisibility(R.id.hs_graph, View.GONE);
        }
    }

    // ---------- HD Day ----------

    static RemoteViews day(Context c, HdViews.Today t) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_hd_day);
        v.setOnClickPendingIntent(R.id.hd_root, openApp(c));
        // No AM/PM after a 24-hour clock
        v.setViewVisibility(R.id.hd_ampm, android.text.format.DateFormat.is24HourFormat(c) ? View.GONE : View.VISIBLE);
        HumanDesign.Now n = t.sky;
        int gold = c.getColor(R.color.widget_gold), lilac = c.getColor(R.color.widget_accent);
        int white = c.getColor(R.color.widget_text), dim = c.getColor(R.color.widget_text_dim);
        boolean plain = Settings.plainLabels(c);
        v.setTextViewText(R.id.hd_theme_label, plain ? "WEEK THEME" : "THEME");
        v.setTextViewText(R.id.hd_moon_label, plain ? "MOOD" : "MOON");
        v.setTextViewText(R.id.hd_theme, themeLine(n, gold));
        WidgetTerms.tap(c, v, R.id.hd_theme, "sungate:" + n.gate[HumanDesign.SUN]);
        WidgetTerms.tap(c, v, R.id.hd_earth, "earthgate:" + n.gate[HumanDesign.EARTH]);
        WidgetTerms.tap(c, v, R.id.hd_moon, "moongate:" + n.gate[HumanDesign.MOON]);
        v.setTextViewText(R.id.hd_earth, gateLine("⊕ ", n, HumanDesign.EARTH, dim));
        // Each gate's hexagram, all the same size, with the active line in gold
        hex(c, v, R.id.hd_hex_sun, n.gate[HumanDesign.SUN], n.line[HumanDesign.SUN], white);
        hex(c, v, R.id.hd_hex_earth, n.gate[HumanDesign.EARTH], n.line[HumanDesign.EARTH], dim);
        hex(c, v, R.id.hd_hex_moon, n.gate[HumanDesign.MOON], n.line[HumanDesign.MOON], lilac);
        v.setTextViewText(R.id.hd_theme_left, HdViews.sunLeft(c, t.now, n.sunEnd));
        v.setTextViewText(R.id.hd_moon, gateLine("☽ ", n, HumanDesign.MOON, lilac));
        v.setTextViewText(R.id.hd_moon_left, HdViews.till(c, t.now, n.moonEnd));
        if (t.chart == null) {
            v.setViewVisibility(R.id.hd_pill, View.GONE);
            v.setTextViewText(R.id.hd_why, "Add your birth date in Arcast for your own reminders");
            WidgetTerms.advice(v, R.id.hd_advice, R.id.hd_advice_div, null);
            return v;
        }
        int cen = HumanDesign.mainBorrowed(n.borrowed);
        String moonEnds = n.moonEnd > t.now && n.moonEnd - t.now < 20 * HdViews.HOUR ? VedicViews.clock(c, n.moonEnd) : null;
        WidgetTerms.advice(v, R.id.hd_advice, R.id.hd_advice_div, Plain.hdDayShort(t.chart.type, cen, moonEnds));
        WidgetTerms.tap(c, v, R.id.hd_advice, Plain.hdDayKey(t.chart.type, cen));
        String key = cen >= 0 ? "center:" + cen : "type:" + t.chart.type;
        WidgetTerms.tap(c, v, R.id.hd_pill, key);
        WidgetTerms.tap(c, v, R.id.hd_why, key);
        if (cen >= 0) {
            v.setTextViewText(R.id.hd_pill, WidgetTerms.term(null, HumanDesign.borrowedPill(cen), false));
            v.setTextColor(R.id.hd_pill, lilac);
            // 0.53: just the feeling; who lends it ("♅ on your Sacral") is on the tap card
            v.setTextViewText(R.id.hd_why, Plain.cap(HumanDesign.borrowedFeel(cen)));
            int by = n.borrowedBy[cen];
            if (by >= 0) {
                WidgetTerms.tap(c, v, R.id.hd_pill, "hdborrow:" + (cen * 100 + by));
                WidgetTerms.tap(c, v, R.id.hd_why, "hdborrow:" + (cen * 100 + by));
            }
        } else {
            v.setTextViewText(R.id.hd_pill, WidgetTerms.term(null, HumanDesign.TYPES[t.chart.type], false));
            v.setTextColor(R.id.hd_pill, c.getColor(R.color.widget_text));
            v.setTextViewText(R.id.hd_why, "Nothing borrowed today · your strategy: " + HumanDesign.STRATEGIES[t.chart.type]);
        }
        return v;
    }

    /** The THEME row: "☉ 26.3 the Egoist"; the Earth has its own row under it. */
    static CharSequence themeLine(HumanDesign.Now n, int gold) {
        return gateLine("☉ ", n, HumanDesign.SUN, gold);
    }

    /** A gate's hexagram into an ImageView; hidden if the bitmap can't be made. */
    private static void hex(Context c, RemoteViews v, int id, int gate, int activeLine, int color) {
        try {
            v.setImageViewBitmap(id, HdViews.hexagram(c, gate, activeLine, color, c.getColor(R.color.widget_gold)));
            v.setViewVisibility(id, View.VISIBLE);
        } catch (RuntimeException e) {
            v.setViewVisibility(id, View.GONE);
        }
    }

    /** A gate name cut to max characters with "…" (empty when there's no room). */
    static String fitName(String name, int max) {
        if (name.length() <= max) return name;
        if (max < 4) return "";
        return name.substring(0, max - 1).trim() + "…";
    }

    private static CharSequence gateLine(String glyph, HumanDesign.Now n, int body, int color) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        b.append(glyph).append(HdViews.gl(n, body));
        b.setSpan(new ForegroundColorSpan(color), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), glyph.length(), b.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append("  ").append(HumanDesign.gateName(n.gate[body]));
        return b;
    }
}
