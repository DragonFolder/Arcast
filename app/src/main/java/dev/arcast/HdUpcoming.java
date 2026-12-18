package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Human Design mode's Upcoming tab: a month calendar like the other modes, with bars for the
 * channels the sky completes (lilac when one of your gates is in it, white when the sky does it
 * alone), or, toggled, for the open centers it defines. ☉ marks the days the Sun changes gate.
 */
final class HdUpcoming {
    static final int CHANNELS = 0, CENTERS = 1, CYCLE = 2;
    private static final long DAY = 86_400_000L, PAD = 10 * DAY;
    static final int SKY = Color.rgb(0xE6, 0xE2, 0xEE);

    private final Ui ui;
    private final LinearLayout box;
    private final SharedPreferences prefs;
    private final Map<Integer, HdCalendar.Result> cache = new HashMap<>();
    private final Map<Integer, Boolean> loading = new HashMap<>();
    private int year, month, selDay, view, gen;
    private boolean started;
    private long cachedAt;

    HdUpcoming(Ui ui, LinearLayout box) {
        this.ui = ui;
        this.box = box;
        prefs = ui.a.getPreferences(Context.MODE_PRIVATE);
        view = prefs.getInt("hdUpcomingView", CHANNELS);
        if (view < CHANNELS || view > CYCLE) view = CHANNELS;
    }

    /** Called when the tab is shown; force works everything out again. */
    void show(boolean force) {
        if (force || System.currentTimeMillis() - cachedAt > 3600_000L) {
            cache.clear();
            loading.clear();
            gen++;
            cachedAt = System.currentTimeMillis();
        }
        if (!started) { goToday(); return; }
        draw();
    }

    private void goToday() {
        Calendar c = Calendar.getInstance();
        year = c.get(Calendar.YEAR);
        month = c.get(Calendar.MONTH);
        selDay = c.get(Calendar.DAY_OF_MONTH);
        started = true;
        draw();
    }

    private void shift(int step) {
        int m = year * 12 + month + step;
        year = m / 12;
        month = m % 12;
        Calendar now = Calendar.getInstance();
        selDay = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month ? now.get(Calendar.DAY_OF_MONTH) : 1;
        draw();
    }

    private long monthStart() { return new GregorianCalendar(year, month, 1).getTimeInMillis(); }

    private long monthEnd() {
        Calendar c = new GregorianCalendar(year, month, 1);
        c.add(Calendar.MONTH, 1);
        return c.getTimeInMillis();
    }

    /** Works the month out off the main thread, then draws again. */
    private void load(int key) {
        if (loading.containsKey(key)) return;
        loading.put(key, true);
        final Settings snap = Settings.load(ui.a);
        final long from = monthStart() - PAD, to = monthEnd() + PAD;
        final int myGen = gen;
        new Thread(() -> {
            HdCalendar.Result r;
            try {
                HumanDesign.Chart ch = HdViews.natal(snap);
                r = HdCalendar.compute(ch, from, to);
            } catch (RuntimeException e) {
                android.util.Log.e("HdUpcoming", "month failed", e);
                r = new HdCalendar.Result();
            }
            final HdCalendar.Result fr = r;
            ui.a.runOnUiThread(() -> {
                if (ui.a.isFinishing() || ui.a.isDestroyed() || myGen != gen) return;
                cache.put(key, fr);
                loading.remove(key);
                if (Settings.load(ui.a).system() == Settings.SYSTEM_HD && key == year * 12 + month) draw();
            });
        }).start();
    }

    private void draw() {
        Context c = ui.a;
        box.removeAllViews();
        int key = year * 12 + month;
        HdCalendar.Result res = cache.get(key);
        if (res == null) load(key);

        // Reflectors get a third view: their 28-day Moon cycle (and start on it)
        HdViews.Today ref = null;
        try {
            Settings snap = Settings.load(c);
            HumanDesign.Chart ch = HdViews.natal(snap);
            if (ch != null && ch.type == HumanDesign.REFLECTOR) ref = HdViews.compute(snap, System.currentTimeMillis(), false);
        } catch (RuntimeException e) {
            android.util.Log.e("HdUpcoming", "Moon cycle failed", e);
        }
        if (ref != null && ref.cycle == null) ref = null;
        if (ref != null && !prefs.getBoolean("hdCycleSeen", false)) {
            view = CYCLE;
            prefs.edit().putBoolean("hdCycleSeen", true).putInt("hdUpcomingView", CYCLE).apply();
        }
        if (ref == null && view == CYCLE) view = CHANNELS;
        java.util.function.IntConsumer pick = which -> {
            view = which;
            prefs.edit().putInt("hdUpcomingView", which).apply();
            draw();
        };
        TextView[] seg = ref != null ? ui.segmented3(box, new String[]{"Channels", "Centers", "Moon cycle"}, pick)
                : ui.segmented(box, "Channels", "Centers", pick);
        ui.styleSegments(seg, view);
        if (view == CYCLE) {
            ReflectorViews.calendar(ui, box, ref);
            return;
        }

        LinearLayout bar = ui.row();
        bar.setPadding(0, ui.dp(6), 0, ui.dp(4));
        TextView prev = nav("‹", -1), next = nav("›", 1);
        TextView title = ui.text(new SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(new Date(monthStart())), 17);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, ui.dp(8), 0, ui.dp(8));
        title.setOnClickListener(v -> goToday());
        bar.addView(prev);
        bar.addView(title, ui.weight1());
        bar.addView(next);
        box.addView(bar);

        boolean have = Settings.load(c).hasBirth();
        TextView key1 = ui.text(view == CHANNELS
                ? (have ? "Lilac: completes with your gates · white: the sky's own" : "Channels the sky completes on its own")
                : (have ? "Your open centers the sky defines" : "Centers the sky defines on its own"), 12);
        key1.setAlpha(0.6f);
        key1.setGravity(Gravity.CENTER);
        key1.setPadding(0, 0, 0, ui.dp(4));
        box.addView(key1);

        int firstDow = Calendar.getInstance().getFirstDayOfWeek();
        LinearLayout head = ui.row();
        SimpleDateFormat narrow = new SimpleDateFormat("EEEEE", Locale.getDefault());
        Calendar wd = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            wd.set(Calendar.DAY_OF_WEEK, (firstDow - 1 + i) % 7 + 1);
            TextView t = ui.text(narrow.format(wd.getTime()), 12);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(0.5f);
            t.setPadding(0, ui.dp(4), 0, ui.dp(4));
            head.addView(t, ui.weight1());
        }
        box.addView(head);

        List<AspectSpans.Span> spans = res == null ? null : spans(c, res);
        Map<Integer, HdCalendar.SunGate> sunDays = new HashMap<>();
        if (res != null) {
            Calendar k = Calendar.getInstance();
            for (HdCalendar.SunGate g : res.sun) {
                k.setTimeInMillis(g.time);
                if (k.get(Calendar.YEAR) == year && k.get(Calendar.MONTH) == month) sunDays.put(k.get(Calendar.DAY_OF_MONTH), g);
            }
        }
        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month ? now.get(Calendar.DAY_OF_MONTH) : -1;
        boolean pastMonth = year * 12 + month < now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH);
        int[] cells = UpcomingTab.monthCells(year, month, firstDow);
        int lead = 0;
        while (cells[lead] == 0) lead++;
        long nowMs = System.currentTimeMillis();
        float density = c.getResources().getDisplayMetrics().density;
        float cw = (c.getResources().getDisplayMetrics().widthPixels - ui.dp(40)) / 7f;
        android.graphics.Paint labelPaint = SpanViews.WeekBars.labelPaint(c);
        int fg = new TextView(c).getCurrentTextColor();
        for (int i = 0; i < cells.length; i += 7) {
            LinearLayout r = ui.row();
            r.setGravity(Gravity.TOP);
            for (int j = i; j < i + 7; j++) {
                int d = cells[j];
                View cell = d == 0 ? new View(c)
                        : dayCell(d, sunDays.get(d), d == today, pastMonth || (today > 0 && d < today));
                r.addView(cell, new LinearLayout.LayoutParams(0, ui.dp(46), 1f));
            }
            int[] days = new int[7];
            System.arraycopy(cells, i, days, 0, 7);
            FrameLayout week = new FrameLayout(c);
            LinearLayout inner = ui.column();
            inner.addView(r);
            week.addView(inner, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            week.addView(new SpanViews.DayLines(c, fg, days), new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            box.addView(week);
            if (spans == null) continue;
            Calendar k = new GregorianCalendar(year, month, 1);
            k.add(Calendar.DAY_OF_MONTH, i - lead);
            long weekStart = k.getTimeInMillis();
            int firstCol = 0, lastCol = 6;
            while (days[firstCol] == 0) firstCol++;
            while (days[lastCol] == 0) lastCol--;
            Calendar f = new GregorianCalendar(year, month, days[firstCol]);
            Calendar t = new GregorianCalendar(year, month, days[lastCol]);
            t.add(Calendar.DAY_OF_MONTH, 1);
            long wFrom = f.getTimeInMillis(), wTo = t.getTimeInMillis();
            AspectSpans.Lanes lanes = AspectSpans.lanes(spans, wFrom, wTo, weekStart, Integer.MAX_VALUE,
                    SpanViews.WeekBars.room(labelPaint, wFrom, wTo, weekStart, cw, density));
            if (lanes.spans.isEmpty()) continue;
            inner.addView(new SpanViews.WeekBars(c, lanes, days, weekStart, nowMs, true, fg, d -> {
                selDay = d;
                draw();
            }));
        }

        if (res == null) {
            TextView w = ui.text("Working it out…", 14);
            w.setAlpha(0.6f);
            w.setPadding(0, ui.dp(10), 0, 0);
            box.addView(w);
            return;
        }
        dayList(c, res, sunDays.get(selDay), have);
    }

    /** The month's bars for the view picked, as calendar spans. */
    private List<AspectSpans.Span> spans(Context c, HdCalendar.Result res) {
        int lilac = c.getColor(R.color.widget_accent);
        List<AspectSpans.Span> out = new ArrayList<>();
        for (HdCalendar.Bar x : res.bars) {
            if (x.kind != (view == CHANNELS ? HdCalendar.CHANNEL : HdCalendar.CENTER)) continue;
            AspectSpans.Span sp = new AspectSpans.Span();
            sp.start = x.start;
            sp.end = x.end;
            sp.openStart = x.openStart;
            sp.openEnd = x.openEnd;
            sp.label = HdCalendar.shortLabel(x);
            sp.name = HdCalendar.longLabel(x);
            sp.color = x.kind == HdCalendar.CENTER || x.personal ? lilac : SKY;
            out.add(sp);
        }
        return out;
    }

    private TextView nav(String label, int step) {
        TextView t = ui.text(label, 26);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.ACCENT);
        t.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(4));
        t.setContentDescription(step < 0 ? "Previous month" : "Next month");
        t.setOnClickListener(v -> shift(step));
        return t;
    }

    private View dayCell(int d, HdCalendar.SunGate sun, boolean isToday, boolean past) {
        Context c = ui.a;
        LinearLayout cell = ui.column();
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, ui.dp(5), 0, ui.dp(2));
        boolean selected = d == selDay;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(ui.dp(12));
        if (selected) bg.setColor(Ui.ACCENT);
        else if (isToday) bg.setStroke(ui.dp(1), Ui.ACCENT);
        else bg.setColor(Color.TRANSPARENT);
        cell.setBackground(bg);
        TextView num = ui.text(String.valueOf(d), 15);
        num.setGravity(Gravity.CENTER);
        if (selected) { num.setTextColor(Color.WHITE); num.setTypeface(Typeface.DEFAULT_BOLD); }
        else if (past) num.setAlpha(0.45f);
        cell.addView(num);
        TextView mark = ui.text(sun == null ? "" : "☉" + sun.gate, 11);
        mark.setGravity(Gravity.CENTER);
        mark.setSingleLine(true);
        mark.setTextColor(selected ? Color.WHITE : c.getColor(R.color.widget_gold));
        if (past && !selected) mark.setAlpha(0.5f);
        cell.addView(mark);
        cell.setContentDescription(d + (sun == null ? "" : ", the Sun enters gate " + sun.gate));
        cell.setOnClickListener(v -> { selDay = d; draw(); });
        LinearLayout wrap = new LinearLayout(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2));
        wrap.addView(cell, lp);
        return wrap;
    }

    /** The selected day: the Sun's new gate if it moves, then what's on that day in the view picked. */
    private void dayList(Context c, HdCalendar.Result res, HdCalendar.SunGate sun, boolean have) {
        Calendar k = new GregorianCalendar(year, month, Math.max(1, selDay));
        long ds = k.getTimeInMillis();
        k.add(Calendar.DAY_OF_MONTH, 1);
        long de = k.getTimeInMillis();
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
        TextView h = ui.text(dayFmt.format(new Date(ds)), 15);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setPadding(0, ui.dp(14), 0, ui.dp(4));
        box.addView(h);

        if (sun != null) {
            long next = 0;
            for (HdCalendar.SunGate g : res.sun) if (g.time > sun.time) { next = g.time; break; }
            int earth = HumanDesign.gate(HumanDesign.longitude(HumanDesign.EARTH, sun.time + 60_000L));
            box.addView(item(c, "☉ enters " + sun.gate + " " + HumanDesign.gateName(sun.gate) + " · ⊕ " + earth,
                    c.getColor(R.color.widget_gold),
                    null, VedicViews.clock(c, sun.time) + " · the theme"
                            + (next > 0 ? " until " + dayFmt.format(new Date(next)) : "")));
        }
        int lilac = c.getColor(R.color.widget_accent);
        int shown = 0;
        for (HdCalendar.Bar x : res.bars) {
            if (x.kind != (view == CHANNELS ? HdCalendar.CHANNEL : HdCalendar.CENTER)) continue;
            if (x.start >= de || x.end <= ds) continue;
            String sub;
            if (x.kind == HdCalendar.CHANNEL) {
                int a = HumanDesign.CHANNELS[x.index][0], b = HumanDesign.CHANNELS[x.index][1];
                sub = a + " " + HumanDesign.gateName(a) + " + " + b + " " + HumanDesign.gateName(b) + "\n" + when(c, x, ds, de);
            } else {
                sub = "Borrowed · " + when(c, x, ds, de);
            }
            String tag = x.kind == HdCalendar.CHANNEL && have ? (x.personal ? "yours" : "sky") : null;
            box.addView(item(c, HdCalendar.longLabel(x), x.kind == HdCalendar.CENTER || x.personal ? lilac : SKY, tag, sub));
            shown++;
        }
        if (shown == 0 && sun == null) {
            TextView none = ui.text(view == CHANNELS ? "No channel from the sky on this day." : "No open center borrowed on this day.", 14);
            none.setAlpha(0.7f);
            box.addView(none);
        }
        if (!have) {
            TextView set = ui.text("Set your birth date and time in Settings to see the channels that use your gates and the centers you borrow.", 13);
            set.setAlpha(0.7f);
            set.setPadding(0, ui.dp(10), 0, 0);
            box.addView(set);
        }
    }

    /** "from 3:40 PM · till Jan 12, 7:26 PM". */
    private static String when(Context c, HdCalendar.Bar x, long ds, long de) {
        SimpleDateFormat d = new SimpleDateFormat("MMM d", Locale.getDefault());
        String from = x.openStart ? "since before " + d.format(new Date(x.start)) : x.start >= ds ? "from " + VedicViews.clock(c, x.start)
                : "since " + d.format(new Date(x.start));
        String till = x.openEnd ? "still on after " + d.format(new Date(x.end)) : x.end <= de ? "till " + VedicViews.clock(c, x.end)
                : "till " + d.format(new Date(x.end)) + ", " + VedicViews.clock(c, x.end);
        return from + " · " + till;
    }

    private View item(Context c, String title, int color, String tag, String sub) {
        LinearLayout r = ui.column();
        r.setPadding(ui.dp(4), ui.dp(4), 0, ui.dp(4));
        LinearLayout top = ui.row();
        TextView t = ui.text(title, 16);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(color);
        top.addView(t);
        if (tag != null) {
            TextView g = ui.text("  " + tag, 12);
            g.setAlpha(0.6f);
            top.addView(g);
        }
        r.addView(top);
        TextView s = ui.text(sub, 13);
        s.setAlpha(0.75f);
        r.addView(s);
        return r;
    }
}
