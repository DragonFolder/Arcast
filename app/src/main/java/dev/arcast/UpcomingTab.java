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
 * event as a glyph and a dot for each other event; tapping a day lists that day's events below.
 */
final class UpcomingTab extends Ui {
    private TextView[] seg;
    private int filter = 0;              // 0 all, 1 sky, 2 your transits
    private TextView monthTitle;
    private LinearLayout grid, dayList;
    private int year, month, selDay;     // shown month (0-based) and selected day of month
    private boolean started;

    /** Events per month (key year * 12 + month), worked out in the background. */
    private final Map<Integer, List<Sky.Event>> cache = new HashMap<>();
    private final Set<Integer> loading = new HashSet<>();
    private int gen;                     // bumped when the cache is dropped, so stale results are ignored
    private long cachedAt;

    UpcomingTab(MainActivity a, Settings s) { super(a, s); }

    /** Forget the cached events (settings changed). */
    void invalidate() { drop(); }

    private void drop() {
        cache.clear();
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
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || myGen != gen) return;
                loading.remove(key);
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
        for (int i = 0; i < cells.length; i += 7) {
            LinearLayout r = row();
            r.setGravity(Gravity.TOP);
            for (int j = i; j < i + 7; j++) {
                int d = cells[j];
                View cell = d == 0 ? new View(a)
                        : dayCell(d, eventsOf(byDay, d), d == today, pastMonth || (today > 0 && d < today));
                r.addView(cell, new LinearLayout.LayoutParams(0, dp(60), 1f));
            }
            grid.addView(r);
        }
    }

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
        List<Sky.Event> list = eventsOf(byDay(ev, year, month, TimeZone.getDefault()), selDay);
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

    // ---------- pure helpers (tested in LogicTest) ----------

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
