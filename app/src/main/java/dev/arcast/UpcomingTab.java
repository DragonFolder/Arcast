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
 * its aspects. Aspects show as bars from coming into orb to leaving it, either across the calendar
 * weeks (slow transits in a band above the month) or in the day list, by a switch under the month.
 */
final class UpcomingTab extends Ui {
    private TextView[] seg, viewSeg;
    /** Bars across the calendar (true) or in the day list (false); saved on the device. */
    private boolean calBars = true;
    private int filter = 0;              // 0 all, 1 sky, 2 your transits
    private TextView monthTitle;
    private LinearLayout grid, dayList;
    private int year, month, selDay;     // shown month (0-based) and selected day of month
    private boolean started;

    /** Events per month (key year * 12 + month), worked out in the background. */
    private final Map<Integer, List<Sky.Event>> cache = new HashMap<>();
    /** Aspect spans per month, worked out with the events. */
    private final Map<Integer, List<AspectSpans.Span>> spanCache = new HashMap<>();
    private final Set<Integer> loading = new HashSet<>();
    private int gen;                     // bumped when the cache is dropped, so stale results are ignored
    private long cachedAt;

    UpcomingTab(MainActivity a, Settings s) { super(a, s); }

    /** Forget the cached events (settings changed). */
    void invalidate() { drop(); }

    private void drop() {
        cache.clear();
        spanCache.clear();
        loading.clear();
        gen++;
        cachedAt = System.currentTimeMillis();
    }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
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

        calBars = a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("upcomingCalendarBars", true);
        viewSeg = segmented(root, "Calendar bars", "Day list bars", which -> {
            calBars = which == 0;
            a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("upcomingCalendarBars", calBars).apply();
            styleSegments(viewSeg, which);
            drawMonth();
            showDay();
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
        styleSegments(seg, filter);
        styleSegments(viewSeg, calBars ? 0 : 1);
        if (force || System.currentTimeMillis() - cachedAt > 15 * 60_000L) drop();
        if (!started) { goToday(); return; }
        refresh();
    }

    private void goToday() {
        Calendar c = Calendar.getInstance();
        year = c.get(Calendar.YEAR);
        month = c.get(Calendar.MONTH);
        selDay = c.get(Calendar.DAY_OF_MONTH);
        started = true;
        refresh();
    }

    private void shift(int step) {
        int m = year * 12 + month + step;
        year = m / 12;
        month = m % 12;
        Calendar c = Calendar.getInstance();
        selDay = c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month ? c.get(Calendar.DAY_OF_MONTH) : 1;
        refresh();
    }

    private void refresh() {
        drawMonth();
        showDay();
        ensure(year, month);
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
                if (key == year * 12 + month) {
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
        boolean bars = calBars && filter != 1 && spans != null;
        List<AspectSpans.Span> fast = spans;
        if (bars) {
            Calendar end = new GregorianCalendar(year, month, 1);
            end.add(Calendar.MONTH, 1);
            long mFrom = first.getTimeInMillis(), mTo = end.getTimeInMillis();
            List<AspectSpans.Span> slow = AspectSpans.pick(spans, mFrom, mTo, true);
            fast = AspectSpans.pick(spans, mFrom, mTo, false);
            if (!slow.isEmpty()) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, dp(2), 0, dp(8));
                grid.addView(new SpanViews.SeasonBand(a, slow, mFrom, mTo, System.currentTimeMillis(),
                        s.showNames, fg(), d -> { selDay = d; drawMonth(); showDay(); }), lp);
            }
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
        for (int i = 0; i < cells.length; i += 7) {
            LinearLayout r = row();
            r.setGravity(Gravity.TOP);
            for (int j = i; j < i + 7; j++) {
                int d = cells[j];
                List<Sky.Event> dayEv = eventsOf(byDay, d);
                if (calBars) dayEv = skyOnly(dayEv);    // transits are the bars
                View cell = d == 0 ? new View(a)
                        : dayCell(d, dayEv, d == today, pastMonth || (today > 0 && d < today));
                r.addView(cell, new LinearLayout.LayoutParams(0, dp(calBars ? 50 : 60), 1f));
            }
            grid.addView(r);
            if (!bars) continue;
            int[] days = new int[7];
            System.arraycopy(cells, i, days, 0, 7);
            Calendar k = new GregorianCalendar(year, month, 1);
            k.add(Calendar.DAY_OF_MONTH, i - lead);
            long weekStart = k.getTimeInMillis();
            int firstCol = 0, lastCol = 6;
            while (days[firstCol] == 0) firstCol++;
            while (days[lastCol] == 0) lastCol--;
            Calendar f = new GregorianCalendar(year, month, days[firstCol]);
            Calendar t = new GregorianCalendar(year, month, days[lastCol]);
            t.add(Calendar.DAY_OF_MONTH, 1);
            AspectSpans.Lanes lanes = AspectSpans.lanes(fast, f.getTimeInMillis(), t.getTimeInMillis(),
                    weekStart, SpanViews.WeekBars.MAX_LANES);
            if (lanes.spans.isEmpty()) continue;
            grid.addView(new SpanViews.WeekBars(a, lanes, days, weekStart, nowMs, s.showNames, fg(), d -> {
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
        // with bars in the calendar, the day lists every event as a line; with bars here, sky events then bars
        List<Sky.Event> list = eventsOf(byDay(ev, year, month, TimeZone.getDefault()), selDay);
        if (!calBars) list = skyOnly(list);
        long dayStart = day.getTimeInMillis();
        day.add(Calendar.DAY_OF_MONTH, 1);
        long dayEnd = day.getTimeInMillis();
        List<AspectSpans.Span> spans = spanCache.get(year * 12 + month);
        List<AspectSpans.Span> inOrb = calBars || filter == 1 || spans == null ? new ArrayList<>() : inOrb(spans, dayStart, dayEnd);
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
        if (!inOrb.isEmpty()) {
            if (!list.isEmpty()) {
                TextView h2 = text("In orb", 12);
                h2.setAlpha(0.6f);
                h2.setPadding(0, dp(10), 0, dp(2));
                dayList.addView(h2);
            }
            int fg = fg();
            for (AspectSpans.Span sp : inOrb) dayList.addView(barRow(sp, names, dayStart, dayEnd, now, fg, tm));
        }
        if (list.isEmpty() && inOrb.isEmpty()) {
            TextView t = text(filter == 2 && !s.hasBirth()
                    ? "Set your birth date in Settings to see your transits." : "Quiet day", 14);
            t.setAlpha(0.6f);
            dayList.addView(t);
        }
    }

    /** One aspect in orb: its title, when it's exact (or that it's separating), and its bar. */
    private View barRow(AspectSpans.Span sp, boolean names, long dayStart, long dayEnd, long now, int fg,
                        java.text.DateFormat tm) {
        LinearLayout col = column();
        col.setPadding(0, dp(6), 0, dp(6));
        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text(spanTitle(sp, names), 16);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(title, weight1());
        long ex = sp.exactIn(dayStart, dayEnd);
        long next = sp.nextExact(dayStart);
        String right = ex >= 0 ? "exact " + tm.format(new Date(ex))
                : next >= 0 ? "exact " + new SimpleDateFormat("d MMM", Locale.getDefault()).format(new Date(next))
                : sp.exacts.isEmpty() ? "no exact" : "separating";
        TextView r = text(right, 13);
        r.setTextColor(SpanViews.color(sp.aspect));
        r.setPadding(dp(8), 0, 0, 0);
        top.addView(r);
        col.addView(top);
        col.addView(new SpanViews.Bar(a, sp, now, fg));
        col.setContentDescription(spanTitle(sp, true) + ", " + right);
        return col;
    }

    // ---------- pure helpers (tested in LogicTest) ----------

    /** Aspects in orb at some time in [from, to), slow ones first, then by when they're exact. */
    static List<AspectSpans.Span> inOrb(List<AspectSpans.Span> spans, long from, long to) {
        List<AspectSpans.Span> out = new ArrayList<>();
        for (AspectSpans.Span sp : spans) if (sp.covers(from, to)) out.add(sp);
        Collections.sort(out, (x, y) -> {
            boolean sx = Sky.slow(x.body), sy = Sky.slow(y.body);
            if (sx != sy) return sx ? -1 : 1;
            long ex = x.nextExact(from), ey = y.nextExact(from);
            if (ex < 0) ex = Long.MAX_VALUE;
            if (ey < 0) ey = Long.MAX_VALUE;
            return ex != ey ? Long.compare(ex, ey) : Long.compare(x.start, y.start);
        });
        return out;
    }

    /** A span's title in the day list: "♄ □ natal ♅", or "♄ Saturn □ natal ♅ Uranus" with names on. */
    static String spanTitle(AspectSpans.Span sp, boolean names) {
        String g = TransitEngine.ASPECT_GLYPHS[sp.aspect];
        return names ? point(sp.body) + " " + g + " natal " + point(sp.natal)
                : Ephemeris.GLYPHS[sp.body] + " " + g + " natal " + Ephemeris.GLYPHS[sp.natal];
    }

    /** A bar's label in the calendar: "♄□♅", or "♄ Saturn □ ♅ Uranus" with names on (when it fits). */
    static String barLabel(AspectSpans.Span sp, boolean names) {
        String g = TransitEngine.ASPECT_GLYPHS[sp.aspect];
        if (names) return point(sp.body) + " " + g + " " + point(sp.natal);
        return Ephemeris.GLYPHS[sp.body] + g + Ephemeris.GLYPHS[sp.natal];
    }

    /** The month's grid: day numbers in week rows starting on firstDow, 0 for the blanks around them. */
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
    static int rank(Sky.Event e) {
        switch (e.type) {
            case Sky.SOLAR_ECLIPSE: case Sky.LUNAR_ECLIPSE: return 0;
            case Sky.NEW_MOON: case Sky.FULL_MOON: return 1;
            case Sky.STATION_R: case Sky.STATION_D: return 2;
            case Sky.INGRESS: case Sky.MOON_INGRESS: return 3;
            case Sky.FIRST_QUARTER: case Sky.LAST_QUARTER: return 4;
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

    /** Eclipses and stations stand out in the accent color. */
    static boolean strong(Sky.Event e) {
        return e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE
                || e.type == Sky.STATION_R || e.type == Sky.STATION_D;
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
