package dev.arcast;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * Upcoming tab: a month calendar of sky events and your transits. Each day shows its main sky
 * event as a glyph and a dot for each other event; tapping a day lists that day's sky events and
 * its aspects. A switch picks the screen: Fast transits (the default) runs each fast planet's
 * aspects as bars across the calendar weeks; Slow transits (Jupiter to Pluto, Chiron) shows a
 * quarter (three months) at once, a row per transit; tapping a row shows when it's in orb and exact.
 */
final class UpcomingTab extends Ui {
    private TextView[] seg, viewSeg;
    /** The Slow transits screen (true) or Fast transits (false, the default); saved on the device. */
    private boolean slowView;
    private int filter = 0;              // 0 all, 1 sky, 2 your transits
    private TextView monthTitle;
    private LinearLayout grid, dayList;
    private int year, month, selDay;     // shown month (0-based) and selected day of month
    private int selRow = -1;             // the slow transit tapped on the Slow transits screen, shaded while its dates show; -1 none
    private boolean started;

    /** Events per month (key year * 12 + month), worked out in the background. */
    private final Map<Integer, List<Sky.Event>> cache = new HashMap<>();
    /** Aspect spans per month, worked out with the events. */
    private final Map<Integer, List<AspectSpans.Span>> spanCache = new HashMap<>();
    /** Slow transits for the quarter starting at a month (same key), for the Slow transits screen. */
    private final Map<Integer, List<AspectSpans.Span>> slowCache = new HashMap<>();
    /** The outer planets' sign changes for the same quarter (0.54), marked across the Slow transits screen. */
    private final Map<Integer, List<Sky.Event>> slowIngress = new HashMap<>();
    private final Set<Integer> loading = new HashSet<>(), slowLoading = new HashSet<>();
    private int gen;                     // bumped when the cache is dropped, so stale results are ignored
    private long cachedAt;

    UpcomingTab(MainActivity a, Settings s) { super(a, s); }

    /** Forget the cached events (settings changed). */
    void invalidate() { drop(); }

    private void drop() {
        cache.clear();
        spanCache.clear();
        slowCache.clear();
        slowIngress.clear();
        loading.clear();
        slowLoading.clear();
        gen++;
        cachedAt = System.currentTimeMillis();
    }

    // Human Design mode: its own calendar (channels or centers as bars) in place of the astrology one
    private LinearLayout root, hdBox;
    private HdUpcoming hdCal;
    private BaziUpcoming bzCal;

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        this.root = root;
        hdBox = column();
        hdBox.setVisibility(View.GONE);
        root.addView(hdBox);
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);
        seg = segmented3(root, new String[]{"All", "Sky", "My transits"}, which -> {
            filter = which;
            styleSegments(seg, which);
            drawMonth();
            showDay();
        });

        LinearLayout bar = row();
        bar.setPadding(0, dp(10), 0, dp(4));
        TextView prev = navButton("‹", -1);
        monthTitle = text("", 17);
        monthTitle.setTypeface(Typeface.DEFAULT_BOLD);
        monthTitle.setGravity(Gravity.CENTER);
        monthTitle.setPadding(0, dp(8), 0, dp(8));
        monthTitle.setOnClickListener(v -> goToday());   // tap the month to come back to today
        TextView next = navButton("›", 1);
        bar.addView(prev);
        bar.addView(monthTitle, weight1());
        bar.addView(next);
        root.addView(bar);

        slowView = a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("upcomingSlow", false);
        viewSeg = segmented(root, "Fast transits", "Slow transits", which -> {
            slowView = which == 1;
            a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("upcomingSlow", slowView).apply();
            styleSegments(viewSeg, which);
            refresh();
        });
        View box = (View) viewSeg[0].getParent();
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(270), ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        blp.setMargins(0, 0, 0, dp(6));
        box.setLayoutParams(blp);
        for (TextView t : viewSeg) { t.setTextSize(13); t.setPadding(dp(6), dp(5), dp(6), dp(5)); }

        grid = column();
        root.addView(grid);
        dayList = column();
        root.addView(dayList);
        return scroll;
    }

    private TextView navButton(String label, int step) {
        TextView t = text(label, 26);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(ACCENT);
        t.setPadding(dp(16), 0, dp(16), dp(4));
        t.setContentDescription(step < 0 ? "Previous month" : "Next month");
        t.setOnClickListener(v -> shift(step));
        return t;
    }

    /** Called when the tab is shown; force works everything out again. */
    void load(boolean force) {
        if (grid == null) return;
        boolean bazi = s.system() == Settings.SYSTEM_BAZI, gk = s.system() == Settings.SYSTEM_GK;
        boolean num = s.system() == Settings.SYSTEM_NUM, dm = s.system() == Settings.SYSTEM_DM;
        boolean hd = s.system() == Settings.SYSTEM_HD || bazi || gk || num || dm;
        for (int i = 0; i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            v.setVisibility(v == hdBox ? (hd ? View.VISIBLE : View.GONE) : (hd ? View.GONE : View.VISIBLE));
        }
        if (gk) {   // Gene Keys (AidaKaze): the Sun's next keys
            hdCal = null;
            bzCal = null;
            GkViews.upcoming(this, hdBox, Settings.load(a));
            return;
        }
        if (dm) {   // Destiny Matrix (AidaKaze): the next 30 days' arcana
            hdCal = null;
            bzCal = null;
            DmViews.upcoming(this, hdBox, Settings.load(a));
            return;
        }
        if (num) {   // Numerology: the next two weeks and the next cycle changes
            hdCal = null;
            bzCal = null;
            NumViews.upcoming(this, hdBox, Settings.load(a));
            return;
        }
        if (bazi) { loadBazi(force); return; }
        if (hd) { loadHd(force); return; }
        styleSegments(seg, filter);
        styleSegments(viewSeg, slowView ? 1 : 0);
        if (force || System.currentTimeMillis() - cachedAt > 15 * 60_000L) drop();
        if (!started) { goToday(); return; }
        refresh();
    }

    /** BaZi: its own calendar, Daily (day pillars) or Seasonal (the year's months). */
    private void loadBazi(boolean force) {
        hdCal = null;   // the HD calendar drew into the same box
        if (bzCal == null) bzCal = new BaziUpcoming(this, hdBox);
        bzCal.show(force);
    }

    private void loadHd(boolean force) {
        bzCal = null;   // the BaZi calendar drew into the same box
        if (hdCal == null) hdCal = new HdUpcoming(this, hdBox);
        hdCal.show(force);
    }


    private void goToday() {
        Calendar c = Calendar.getInstance();
        year = c.get(Calendar.YEAR);
        month = c.get(Calendar.MONTH);
        selDay = c.get(Calendar.DAY_OF_MONTH);
        selRow = -1;
        started = true;
        refresh();
    }

    private void shift(int step) {
        int m = slowView ? year * 12 + qStart(month) + step * 3   // the slow screen pages a quarter at a time
                : year * 12 + month + step;
        selRow = -1;
        year = m / 12;
        month = m % 12;
        Calendar c = Calendar.getInstance();
        selDay = c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month ? c.get(Calendar.DAY_OF_MONTH) : 1;
        refresh();
    }

    private void refresh() {
        ((View) seg[0].getParent()).setVisibility(slowView ? View.GONE : View.VISIBLE);  // the slow screen is all transits
        if (slowView) {
            drawSlow();
            ensureSlow(year, qStart(month));
            return;
        }
        drawMonth();
        showDay();
        ensure(year, month);
    }

    /** Works out the slow transits for the quarter starting at a month, in the background. */
    private void ensureSlow(int y, int m) {
        final int key = y * 12 + m;
        if (slowCache.containsKey(key) || slowLoading.contains(key)) return;
        slowLoading.add(key);
        Calendar c = new GregorianCalendar(y, m, 1);
        final long from = c.getTimeInMillis();
        c.add(Calendar.MONTH, SpanViews.SlowQuarter.MONTHS);
        final long to = c.getTimeInMillis();
        final Settings snap = Settings.load(a);
        final int myGen = gen;
        new Thread(() -> {
            List<AspectSpans.Span> spans = snap.hasBirth() ? AspectSpans.find(snap, from, to, true)
                    : new ArrayList<>();
            List<Sky.Event> signs = Sky.outerIngresses(snap, from, to);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || myGen != gen) return;
                slowLoading.remove(key);
                slowCache.put(key, spans);
                slowIngress.put(key, signs);
                if (slowView && key == year * 12 + qStart(month)) drawSlow();
            });
        }).start();
    }

    /** Works out a month's events in the background, unless they're cached or on their way. */
    private void ensure(int y, int m) {
        final int key = y * 12 + m;
        if (cache.containsKey(key) || loading.contains(key)) return;
        loading.add(key);
        Calendar c = new GregorianCalendar(y, m, 1);
        final long from = c.getTimeInMillis();
        c.add(Calendar.MONTH, 1);
        final long to = c.getTimeInMillis();
        final Settings snap = Settings.load(a);
        final int myGen = gen;
        new Thread(() -> {
            List<Sky.Event> list = Sky.upcoming(snap, from, to);
            List<AspectSpans.Span> spans = AspectSpans.find(snap, from, to);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || myGen != gen) return;
                loading.remove(key);
                spanCache.put(key, spans);
                cache.put(key, list);
                if (!slowView && key == year * 12 + month) {
                    drawMonth();
                    showDay();
                    ensure((key + 1) / 12, (key + 1) % 12);   // have next month ready too
                }
            });
        }).start();
    }

    private boolean visible(Sky.Event e) {
        return filter == 0 || (filter == 1) == e.isSky();
    }

    private List<Sky.Event> eventsOf(Map<Integer, List<Sky.Event>> byDay, int d) {
        List<Sky.Event> out = new ArrayList<>();
        List<Sky.Event> all = byDay.get(d);
        if (all != null) for (Sky.Event e : all) if (visible(e)) out.add(e);
        return out;
    }

    // ---------- the month grid ----------

    private void drawMonth() {
        if (grid == null || !started) return;
        grid.removeAllViews();
        Calendar first = new GregorianCalendar(year, month, 1);
        monthTitle.setText(new SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(first.getTime()));
        int firstDow = Calendar.getInstance().getFirstDayOfWeek();

        List<AspectSpans.Span> spans = spanCache.get(year * 12 + month);
        boolean bars = filter != 1 && spans != null;
        List<AspectSpans.Span> fast = spans;
        if (bars) {
            Calendar end = new GregorianCalendar(year, month, 1);
            end.add(Calendar.MONTH, 1);
            fast = AspectSpans.pick(spans, first.getTimeInMillis(), end.getTimeInMillis(), false);
        }

        LinearLayout head = row();
        SimpleDateFormat narrow = new SimpleDateFormat("EEEEE", Locale.getDefault());
        Calendar wd = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            wd.set(Calendar.DAY_OF_WEEK, (firstDow - 1 + i) % 7 + 1);
            TextView t = text(narrow.format(wd.getTime()), 12);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(0.5f);
            t.setPadding(0, dp(4), 0, dp(4));
            head.addView(t, weight1());
        }
        grid.addView(head);

        List<Sky.Event> ev = cache.get(year * 12 + month);
        Map<Integer, List<Sky.Event>> byDay = ev == null ? new HashMap<>()
                : byDay(ev, year, month, TimeZone.getDefault());
        Calendar now = Calendar.getInstance();
        int today = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month ? now.get(Calendar.DAY_OF_MONTH) : -1;
        boolean pastMonth = year * 12 + month < now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH);

        int[] cells = monthCells(year, month, firstDow);
        int lead = 0;
        while (cells[lead] == 0) lead++;
        long nowMs = System.currentTimeMillis();
        float cw = (a.getResources().getDisplayMetrics().widthPixels - dp(40)) / 7f;   // a day's width in the grid
        android.graphics.Paint labelPaint = SpanViews.WeekBars.labelPaint(a);
        for (int i = 0; i < cells.length; i += 7) {
            LinearLayout r = row();
            r.setGravity(Gravity.TOP);
            for (int j = i; j < i + 7; j++) {
                int d = cells[j];
                List<Sky.Event> dayEv = skyOnly(eventsOf(byDay, d));    // transits are the bars
                View cell = d == 0 ? new View(a)
                        : dayCell(d, dayEv, d == today, pastMonth || (today > 0 && d < today));
                r.addView(cell, new LinearLayout.LayoutParams(0, dp(50), 1f));
            }
            int[] days = new int[7];
            System.arraycopy(cells, i, days, 0, 7);
            // the week: its day numbers and bars, with day lines drawn over both
            android.widget.FrameLayout week = new android.widget.FrameLayout(a);
            LinearLayout inner = column();
            inner.addView(r);
            week.addView(inner, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            week.addView(new SpanViews.DayLines(a, fg(), days), new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            grid.addView(week);
            if (!bars) continue;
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
            AspectSpans.Lanes lanes = AspectSpans.lanes(fast, wFrom, wTo, weekStart, Integer.MAX_VALUE,
                    SpanViews.WeekBars.room(labelPaint, wFrom, wTo, weekStart, cw, a.getResources().getDisplayMetrics().density));
            if (lanes.spans.isEmpty()) continue;
            inner.addView(new SpanViews.WeekBars(a, lanes, days, weekStart, nowMs, s.showNames, fg(), d -> {
                selDay = d;
                drawMonth();
                showDay();
            }));
        }
    }

    private static List<Sky.Event> skyOnly(List<Sky.Event> list) {
        List<Sky.Event> out = new ArrayList<>();
        for (Sky.Event e : list) if (e.isSky()) out.add(e);
        return out;
    }

    private int fg() { return new TextView(a).getCurrentTextColor(); }

    private View dayCell(int d, List<Sky.Event> events, boolean isToday, boolean past) {
        LinearLayout c = column();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(0, dp(5), 0, dp(2));
        boolean selected = d == selDay;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        if (selected) bg.setColor(ACCENT);
        else if (isToday) bg.setStroke(dp(1), ACCENT);
        else bg.setColor(Color.TRANSPARENT);
        c.setBackground(bg);

        TextView num = text(String.valueOf(d), 15);
        num.setGravity(Gravity.CENTER);
        if (selected) { num.setTextColor(Color.WHITE); num.setTypeface(Typeface.DEFAULT_BOLD); }
        else if (past) num.setAlpha(0.45f);
        c.addView(num);

        Sky.Event top = topSky(events);
        TextView mark = text(top == null ? "" : mark(top), 11);
        mark.setGravity(Gravity.CENTER);
        mark.setSingleLine(true);
        if (selected) mark.setTextColor(Color.WHITE);
        else if (top != null && strong(top)) mark.setTextColor(ACCENT);
        if (past && !selected) mark.setAlpha(0.5f);
        c.addView(mark);

        int rest = events.size() - (top == null ? 0 : 1);
        TextView dots = text(dots(rest), 9);
        dots.setGravity(Gravity.CENTER);
        dots.setLetterSpacing(0.15f);
        dots.setTextColor(selected ? Color.WHITE : ACCENT);
        if (past && !selected) dots.setAlpha(0.5f);
        c.addView(dots);

        c.setContentDescription(d + ", " + (events.isEmpty() ? "nothing" : events.size() + (events.size() == 1 ? " event" : " events")));
        c.setOnClickListener(v -> { selDay = d; drawMonth(); showDay(); });
        LinearLayout wrap = new LinearLayout(a);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(dp(2), dp(2), dp(2), dp(2));
        wrap.addView(c, lp);
        return wrap;
    }

    // ---------- the chosen day's events ----------

    private void showDay() {
        if (dayList == null || !started) return;
        dayList.removeAllViews();
        Calendar day = new GregorianCalendar(year, month, selDay);
        TextView h = section(dayList, new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(day.getTime()));
        h.setPadding(0, dp(14), 0, dp(6));
        List<Sky.Event> ev = cache.get(year * 12 + month);
        if (ev == null) {
            TextView wait = text("Working out " + monthTitle.getText() + "…", 14);
            wait.setAlpha(0.7f);
            dayList.addView(wait);
            return;
        }
        // sky events and the fast planets' transits as lines; slow transits have their own screen
        List<Sky.Event> list = fastOnly(eventsOf(byDay(ev, year, month, TimeZone.getDefault()), selDay));
        boolean names = s.showNames;
        java.text.DateFormat tm = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
        long now = System.currentTimeMillis();
        for (Sky.Event e : list) {
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(6));
            r.setGravity(Gravity.TOP);
            TextView t = text(tm.format(new Date(e.time)), 13);
            t.setAlpha(e.time < now ? 0.4f : 0.7f);
            t.setTypeface(Typeface.MONOSPACE);
            t.setPadding(0, dp(2), 0, 0);
            r.addView(t, new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = column();
            TextView title = text(title(e, names), 16);
            if (strong(e) || e.touches >= 0) title.setTextColor(ACCENT);
            col.addView(title);
            String sub = sub(e, names);
            if (!sub.isEmpty()) {
                TextView w = text(sub, 13);
                w.setAlpha(0.7f);
                col.addView(w);
            }
            r.addView(col, weight1());
            dayList.addView(r);
        }
        if (list.isEmpty()) {
            TextView t = text(filter == 2 && !s.hasBirth()
                    ? "Set your birth date in Settings to see your transits." : "Quiet day", 14);
            t.setAlpha(0.6f);
            dayList.addView(t);
        }
    }

    // ---------- the Slow transits screen ----------

    private void drawSlow() {
        if (grid == null || !started) return;
        grid.removeAllViews();
        dayList.removeAllViews();
        int q = qStart(month);
        Calendar from = new GregorianCalendar(year, q, 1);
        Calendar last = new GregorianCalendar(year, q + SpanViews.SlowQuarter.MONTHS - 1, 1);
        monthTitle.setText(new SimpleDateFormat("MMM", Locale.getDefault()).format(from.getTime()) + " – "
                + new SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(last.getTime()));
        List<AspectSpans.Span> spans = slowCache.get(year * 12 + q);
        if (spans == null) {
            grid.addView(quiet("Working out the slow transits…"));
            return;
        }
        List<Sky.Event> signs = slowIngress.get(year * 12 + q);
        if (signs == null) signs = new ArrayList<>();
        if (!s.hasBirth()) grid.addView(quiet("Set your birth date in Settings to see your transits."));
        else if (spans.isEmpty()) grid.addView(quiet("No slow transits in orb this quarter."));
        if (spans.isEmpty() && signs.isEmpty()) return;
        boolean names = s.showNames;
        long now = System.currentTimeMillis();
        List<List<AspectSpans.Span>> rows = AspectSpans.rows(spans);
        if (selRow >= rows.size()) selRow = -1;
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        grid.addView(new SpanViews.SlowQuarter(a, rows, from.getTimeInMillis(), now, names, fg(), selRow,
                i -> { selRow = i; drawSlow(); showRow(rows.get(i)); }, signs), lp);
        // The sign changes in words under the chart, one line each
        SimpleDateFormat dm = new SimpleDateFormat("d MMM", Locale.getDefault());
        for (Sky.Event e : signs) {
            TextView t = text(dm.format(new Date(e.time)) + "  " + title(e, names), 13);
            t.setTextColor(ACCENT);
            t.setPadding(0, dp(2), 0, dp(2));
            grid.addView(t);
        }
    }

    /** A slow transit's dates, in a box over the chart, wherever the screen is scrolled. */
    private void showRow(List<AspectSpans.Span> row) {
        SimpleDateFormat dmy = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        StringBuilder msg = new StringBuilder();
        for (AspectSpans.Span sp : row) {
            if (msg.length() > 0) msg.append("\n\n");
            msg.append(inOrbLine(sp, dmy));
            String ex = exactLine(sp, dmy);
            msg.append("\n").append(ex.isEmpty() ? "Not exact in this stretch" : ex);
        }
        new android.app.AlertDialog.Builder(a)
                .setTitle(spanTitle(row.get(0), s.showNames))
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .setOnDismissListener(d -> { selRow = -1; if (slowView) drawSlow(); })
                .show();
    }

    private TextView quiet(String msg) {
        TextView t = text(msg, 14);
        t.setAlpha(0.6f);
        t.setPadding(0, dp(12), 0, dp(12));
        return t;
    }

    /** "In orb 3 Mar 2026 – 20 Jan 2027"; "…" for an end more than two years off. */
    static String inOrbLine(AspectSpans.Span sp, java.text.DateFormat f) {
        return "In orb " + (sp.openStart ? "…" : f.format(new Date(sp.start)))
                + " – " + (sp.openEnd ? "…" : f.format(new Date(sp.end)));
    }

    /** "◆ 5 Apr 2026 · 2 Sep 2026", or "" when it's never exact in this stretch. */
    static String exactLine(AspectSpans.Span sp, java.text.DateFormat f) {
        StringBuilder b = new StringBuilder();
        for (long e : sp.exacts) {
            if (e < sp.start || e > sp.end) continue;
            b.append(b.length() == 0 ? "◆ " : " · ").append(f.format(new Date(e)));
        }
        return b.toString();
    }

    /** Leaves out the slow planets' transits, which have their own screen. */
    static List<Sky.Event> fastOnly(List<Sky.Event> list) {
        List<Sky.Event> out = new ArrayList<>();
        for (Sky.Event e : list) if (e.isSky() || !Sky.slow(e.body)) out.add(e);
        return out;
    }

    // ---------- pure helpers (tested in LogicTest) ----------

    /** A span's title in the day list: "♄ □ natal ♅", or "♄ Saturn □ natal ♅ Uranus" with names on. */
    static String spanTitle(AspectSpans.Span sp, boolean names) {
        String g = TransitEngine.ASPECT_GLYPHS[sp.aspect];
        return names ? point(sp.body) + " " + g + " natal " + point(sp.natal)
                : Ephemeris.GLYPHS[sp.body] + " " + g + " natal " + Ephemeris.GLYPHS[sp.natal];
    }

    /** A bar's label in the calendar: "♄□♅", or "♄ Saturn □ ♅ Uranus" with names on (when it fits). */
    static String barLabel(AspectSpans.Span sp, boolean names) {
        if (sp.label != null) return names && sp.name != null ? sp.name : sp.label;
        String g = TransitEngine.ASPECT_GLYPHS[sp.aspect];
        if (names) return point(sp.body) + " " + g + " " + point(sp.natal);
        return Ephemeris.GLYPHS[sp.body] + g + Ephemeris.GLYPHS[sp.natal];
    }

    /** The month's grid: day numbers in week rows starting on firstDow, 0 for the blanks around them. */
    /** The first month (0-based) of the quarter a month is in: Jan, Apr, Jul or Oct. */
    static int qStart(int month) { return month - month % 3; }

    static int[] monthCells(int year, int month, int firstDow) {
        Calendar c = new GregorianCalendar(year, month, 1);
        int lead = (c.get(Calendar.DAY_OF_WEEK) - firstDow + 7) % 7;
        int days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        int[] out = new int[(lead + days + 6) / 7 * 7];
        for (int i = 0; i < days; i++) out[lead + i] = i + 1;
        return out;
    }

    /** Groups a month's events by day of month, in the given time zone (events outside the month are left out). */
    static Map<Integer, List<Sky.Event>> byDay(List<Sky.Event> events, int year, int month, TimeZone tz) {
        Map<Integer, List<Sky.Event>> out = new HashMap<>();
        Calendar c = Calendar.getInstance(tz);
        for (Sky.Event e : events) {
            c.setTimeInMillis(e.time);
            if (c.get(Calendar.YEAR) != year || c.get(Calendar.MONTH) != month) continue;
            out.computeIfAbsent(c.get(Calendar.DAY_OF_MONTH), k -> new ArrayList<>()).add(e);
        }
        for (List<Sky.Event> l : out.values()) Collections.sort(l);
        return out;
    }

    /** How much a sky event stands out on the calendar; lower is bigger. Transits get none. */
    /**
     * Which sky event a day shows when it has several, lowest first. 0.54: a sign change by Jupiter to
     * Pluto comes right after an eclipse, ahead of the Moon's phases, since it happens so rarely.
     */
    static int rank(Sky.Event e) {
        if (Sky.outerIngress(e)) return 1;
        switch (e.type) {
            case Sky.SOLAR_ECLIPSE: case Sky.LUNAR_ECLIPSE: return 0;
            case Sky.NEW_MOON: case Sky.FULL_MOON: return 2;
            case Sky.STATION_R: case Sky.STATION_D: return 3;
            case Sky.INGRESS: case Sky.MOON_INGRESS: return 4;
            case Sky.FIRST_QUARTER: case Sky.LAST_QUARTER: return 5;
            default: return 99;
        }
    }

    /** The day's biggest sky event, shown as its glyph in the calendar; null when there's none. */
    static Sky.Event topSky(List<Sky.Event> events) {
        Sky.Event best = null;
        for (Sky.Event e : events) if (rank(e) < 99 && (best == null || rank(e) < rank(best))) best = e;
        return best;
    }

    /** A calendar cell's glyph for a sky event: "●", "○", "♂℞", "♃D", "☉→♑". */
    static String mark(Sky.Event e) {
        switch (e.type) {
            case Sky.SOLAR_ECLIPSE: case Sky.NEW_MOON: return "●";
            case Sky.LUNAR_ECLIPSE: case Sky.FULL_MOON: return "○";
            case Sky.FIRST_QUARTER: return "◐";
            case Sky.LAST_QUARTER: return "◑";
            case Sky.STATION_R: return Ephemeris.GLYPHS[e.body] + "℞";
            case Sky.STATION_D: return Ephemeris.GLYPHS[e.body] + "D";
            case Sky.INGRESS: case Sky.MOON_INGRESS: return Ephemeris.GLYPHS[e.body] + "→" + Ephemeris.SIGN_GLYPHS[e.sign];
            default: return "";
        }
    }

    /** Eclipses, stations and the outer planets' sign changes stand out in the accent color. */
    static boolean strong(Sky.Event e) {
        return e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE
                || e.type == Sky.STATION_R || e.type == Sky.STATION_D || Sky.outerIngress(e);
    }

    /** One dot per other event, at most three. */
    static String dots(int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < Math.min(n, 3); i++) b.append('•');
        return b.toString();
    }

    /** The event's line in the day list: symbols only, or with planet names when names are on. */
    static String title(Sky.Event e, boolean names) {
        if (!names) return e.symbols();
        switch (e.type) {
            case Sky.SOLAR_ECLIPSE: return "● Solar eclipse " + e.deg();
            case Sky.LUNAR_ECLIPSE: return "○ Lunar eclipse " + e.deg();
            case Sky.TRANSIT_BEGIN: case Sky.TRANSIT_EXACT: case Sky.TRANSIT_END:
                return point(e.body) + " " + TransitEngine.ASPECT_GLYPHS[e.aspect] + " natal " + point(e.natal);
            default: return e.title(true);
        }
    }

    /** "☉ Sun", but just "Asc" or "MC" for the angles, whose glyphs are already letters. */
    static String point(int b) {
        if (b == Ephemeris.ASC || b == Ephemeris.MC) return NotifText.shortName(b);
        return Ephemeris.GLYPHS[b] + " " + NotifText.shortName(b);
    }

    /** A short second line: where a transit stands, or the natal point a sky event falls on. */
    static String sub(Sky.Event e, boolean names) {
        if (!e.isSky()) {
            String phase = e.type == Sky.TRANSIT_BEGIN ? "comes into orb" : e.type == Sky.TRANSIT_END ? "leaves orb" : "exact";
            if (!names) return phase;
            String a = TransitEngine.ASPECT_NAMES[e.aspect];
            return Character.toUpperCase(a.charAt(0)) + a.substring(1) + " · " + phase;
        }
        if (e.touches < 0) return "";
        return names ? "On your natal " + Ephemeris.GLYPHS[e.touches] + " " + Ephemeris.NAMES[e.touches]
                : "natal " + Ephemeris.GLYPHS[e.touches];
    }
}
