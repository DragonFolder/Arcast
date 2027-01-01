package dev.arcast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The bars of the Upcoming tab: a calendar week's fast transits, and a year of slow transits. */
final class SpanViews {
    static final int HARD = Color.rgb(0xEC, 0x70, 0x96), SOFT = Color.rgb(0x60, 0x9C, 0xEC),
            CONJ = Color.rgb(0xB4, 0x8E, 0xEC);

    private SpanViews() {}

    /** Pink for hard aspects, blue for soft ones, lilac for the conjunction. */
    static int color(int aspect) {
        int k = TransitEngine.ASPECT_KIND[aspect];
        return k == 0 ? CONJ : k == 2 || k == 3 ? HARD : SOFT;
    }

    static int alpha(int c, int a) { return Color.argb(a, Color.red(c), Color.green(c), Color.blue(c)); }

    private static void diamond(Canvas c, Paint p, float x, float y, float r) {
        Path d = new Path();
        d.moveTo(x, y - r); d.lineTo(x + r, y); d.lineTo(x, y + r); d.lineTo(x - r, y); d.close();
        c.drawPath(d, p);
    }

    /**
     * One calendar week's fast transits as bars under its day numbers: each bar runs across the
     * days the aspect is in orb, longest on top, ◆ where it's exact, every bar shown. The label
     * goes inside the bar when it fits, else just beside it, so a bar's length stays true. Thin
     * lines mark the days. Tapping picks the day under the finger.
     */
    static final class WeekBars extends View {
        interface OnDay { void pick(int day); }
        static final int INSIDE = 0, RIGHT = 1, LEFT = -1;
        private static final long DAY = 86_400_000L;

        private final AspectSpans.Lanes lanes;
        private final int[] days;               // day of month per column, 0 for blanks
        private final long weekStart, now;
        private final boolean names;
        private final int fg;
        private final float dp, sp1;
        private final OnDay onDay;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        WeekBars(Context c, AspectSpans.Lanes lanes, int[] days, long weekStart, long now,
                 boolean names, int fg, OnDay onDay) {
            super(c);
            this.lanes = lanes;
            this.days = days;
            this.weekStart = weekStart;
            this.now = now;
            this.names = names;
            this.fg = fg;
            this.onDay = onDay;
            dp = c.getResources().getDisplayMetrics().density;
            sp1 = c.getResources().getDisplayMetrics().scaledDensity;
            setContentDescription(lanes.spans.size() + " aspects in orb this week");
        }

        /** The paint a bar's label is measured and drawn with. */
        static Paint labelPaint(Context c) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(11 * c.getResources().getDisplayMetrics().scaledDensity);
            return p;
        }

        /** x of time t in a week drawn cw pixels a day, kept inside the week. */
        static float xOf(long t, long weekStart, float cw) {
            double f = (double) (t - weekStart) / DAY;
            return (float) (Math.max(0, Math.min(7, f)) * cw);
        }

        /** Where the label starts inside the bar from xa to xb: after the first ◆ when it would sit on it. */
        static float insideX(AspectSpans.Span sp, long a, long b, float xa, float lw, long weekStart, float cw, float dp) {
            float lx = xa + 5 * dp;
            for (long e : sp.exacts) {
                if (e < a || e > b) continue;
                float xe = xOf(e, weekStart, cw);
                if (xe > lx - 4 * dp && xe < lx + lw + 4 * dp) lx = xe + 7 * dp;
                break;
            }
            return lx;
        }

        /**
         * Where a bar's glyph label goes: INSIDE when it fits, else RIGHT of the bar when the week
         * has room there, else LEFT. lw is the glyph label's width, cw a day's width in pixels.
         */
        static int side(AspectSpans.Span sp, long a, long b, long from, long to, long weekStart,
                        float cw, float lw, float dp) {
            float xa = xOf(a, weekStart, cw) + dp, xb = Math.max(xOf(b, weekStart, cw) - dp, xa + 4 * dp);
            if (insideX(sp, a, b, xa, lw, weekStart, cw, dp) + lw < xb - 4 * dp) return INSIDE;
            if (xb + 5 * dp + lw <= xOf(to, weekStart, cw)) return RIGHT;
            if (xa - 5 * dp - lw >= xOf(from, weekStart, cw)) return LEFT;
            return RIGHT;
        }

        /** The room a bar needs beside it for its label, in ms, for packing the lanes. */
        static AspectSpans.Room room(Paint lp, long from, long to, long weekStart, float cw, float dp) {
            return (sp, a, b) -> {
                float lw = lp.measureText(UpcomingTab.barLabel(sp, false));
                int side = side(sp, a, b, from, to, weekStart, cw, lw, dp);
                long need = (long) ((lw + 9 * dp) / cw * DAY);
                return side == INSIDE ? new long[2] : side == RIGHT ? new long[]{0, need} : new long[]{need, 0};
            };
        }

        private float laneH() { return 15 * dp; }
        private float gap() { return 3 * dp; }

        @Override protected void onMeasure(int w, int h) {
            float hgt = lanes.used * (laneH() + gap()) + 6 * dp;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(hgt));
        }

        private float x(long t) { return xOf(t, weekStart, getWidth() / 7f); }

        @Override protected void onDraw(Canvas c) {
            float cw = getWidth() / 7f, lh = laneH(), half = lh / 2;
            Paint lp = labelPaint(getContext());
            for (int i = 0; i < lanes.spans.size(); i++) {
                int lane = lanes.lane[i];
                if (lane < 0) continue;
                AspectSpans.Span sp = lanes.spans.get(i);
                float y0 = lane * (lh + gap()) + 2 * dp, cy = y0 + half;
                long a = Math.max(sp.start, lanes.from), b = Math.min(sp.end, lanes.to);
                float xa = x(a) + dp, xb = Math.max(x(b) - dp, xa + 4 * dp);
                boolean whole = sp.start >= lanes.from && sp.end <= lanes.to;
                boolean past = sp.end < now;
                int col = sp.color != 0 ? sp.color : color(sp.aspect);
                p.setColor(past ? alpha(col, 0x70) : alpha(col, 0xE0));
                float r = whole ? 5 * dp : 2 * dp;
                c.drawRoundRect(new RectF(xa, y0, xb, y0 + lh), r, r, p);
                // label: inside with names if they fit, else glyphs; beside the bar when even glyphs don't fit
                String glyphs = UpcomingTab.barLabel(sp, false);
                float gw = lp.measureText(glyphs);
                int side = side(sp, a, b, lanes.from, lanes.to, weekStart, cw, gw, dp);
                float base = cy - (lp.descent() + lp.ascent()) / 2;
                if (side == INSIDE) {
                    String lab = glyphs;
                    if (names) {
                        String full = UpcomingTab.barLabel(sp, true);
                        float fw = lp.measureText(full);
                        if (insideX(sp, a, b, xa, fw, weekStart, cw, dp) + fw < xb - 4 * dp) lab = full;
                    }
                    float lx = insideX(sp, a, b, xa, lp.measureText(lab), weekStart, cw, dp);
                    lp.setColor(Color.rgb(0x1A, 0x16, 0x24));
                    lp.setTextAlign(Paint.Align.LEFT);
                    c.drawText(lab, lx, base, lp);
                } else {
                    lp.setColor(alpha(fg, past ? 0x80 : 0xD8));
                    lp.setTextAlign(side == RIGHT ? Paint.Align.LEFT : Paint.Align.RIGHT);
                    c.drawText(glyphs, side == RIGHT ? xb + 5 * dp : xa - 5 * dp, base, lp);
                }
                p.setColor(Color.WHITE);
                for (long e : sp.exacts) if (e >= a && e <= b) diamond(c, p, x(e), cy, 4.2f * dp);
            }
            if (now >= lanes.from && now < lanes.to && lanes.used > 0) {
                p.setColor(Ui.ACCENT);
                float xn = x(now);
                c.drawRect(xn - dp, 0, xn + dp, lanes.used * (lh + gap()), p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
            if (e.getAction() != MotionEvent.ACTION_UP || onDay == null) return super.onTouchEvent(e);
            int col = (int) (e.getX() / (getWidth() / 7f));
            if (col >= 0 && col < 7 && days[col] > 0) { onDay.pick(days[col]); performClick(); }
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }
    }

    /**
     * Thin lines between a calendar week's days, drawn over the day numbers and the bars so each
     * part of a bar sits in its day, and a line along the top of the week.
     */
    static final class DayLines extends View {
        private final int fg;
        private final boolean[] blank;           // columns with no day, left without lines
        private final Paint p = new Paint();

        DayLines(Context c, int fg, int[] days) {
            super(c);
            this.fg = fg;
            blank = new boolean[7];
            for (int i = 0; i < 7; i++) blank[i] = days[i] == 0;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas c) {
            float cw = getWidth() / 7f, w = Math.max(1f, getResources().getDisplayMetrics().density * 0.75f);
            p.setColor(alpha(fg, 0x38));
            int first = 0, last = 6;
            while (first < 7 && blank[first]) first++;
            while (last >= 0 && blank[last]) last--;
            if (first > last) return;
            c.drawRect(first * cw, 0, (last + 1) * cw, w, p);
            for (int k = first; k <= last + 1; k++) {
                float x = Math.min(getWidth() - w, Math.max(0, k * cw - w / 2));
                c.drawRect(x, 0, x + w, getHeight(), p);
            }
        }
    }

    /**
     * The Slow transits screen: a quarter (three months) across, one row per slow transit (Jupiter to Pluto,
     * Chiron) from coming into orb to leaving it, ◆ with its date where it's exact, the past dimmed
     * and a line at today. Tapping a row picks it; the picked row is shaded.
     */
    static final class SlowQuarter extends View {
        static final int MONTHS = 3;
        interface OnRow { void pick(int row); }
        private final List<List<AspectSpans.Span>> rows;
        private final int selected;
        private final OnRow onRow;
        private final long from, to, now;
        private final long[] months = new long[MONTHS + 1];   // the start of each month, and the window's end
        private final boolean names;
        private final int fg;
        private final float dp, sp1;
        /** The outer planets' sign changes this quarter (0.54): a label over the chart and a dashed line down it. */
        private final List<Sky.Event> signs;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SimpleDateFormat day = new SimpleDateFormat("d MMM", Locale.getDefault()),
                monthName = new SimpleDateFormat("MMM", Locale.getDefault());

        SlowQuarter(Context c, List<List<AspectSpans.Span>> rows, long from, long now, boolean names, int fg,
                 int selected, OnRow onRow) {
            this(c, rows, from, now, names, fg, selected, onRow, null);
        }

        SlowQuarter(Context c, List<List<AspectSpans.Span>> rows, long from, long now, boolean names, int fg,
                 int selected, OnRow onRow, List<Sky.Event> signs) {
            super(c);
            this.signs = signs == null ? new java.util.ArrayList<>() : signs;
            this.rows = rows;
            this.selected = selected;
            this.onRow = onRow;
            this.from = from;
            this.now = now;
            this.names = names;
            this.fg = fg;
            Calendar k = Calendar.getInstance();
            k.setTimeInMillis(from);
            for (int i = 0; i <= MONTHS; i++) { months[i] = k.getTimeInMillis(); k.add(Calendar.MONTH, 1); }
            this.to = months[MONTHS];
            dp = c.getResources().getDisplayMetrics().density;
            sp1 = c.getResources().getDisplayMetrics().scaledDensity;
            setContentDescription(rows.size() + " slow transits this quarter"
                    + (this.signs.isEmpty() ? "" : ", " + this.signs.size() + " sign changes by the outer planets"));
        }

        /** The sign-change labels' strip, when there are any. */
        private float signStrip() { return signs.isEmpty() ? 0 : 18 * dp; }

        private float top() { return 34 * dp + signStrip(); }
        private float rowH() { return 36 * dp; }
        private float barH() { return 16 * dp; }
        private float left() { return 4 * dp; }
        private float right() { return getWidth() - 4 * dp; }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(top() + (rows.isEmpty() && !signs.isEmpty() ? 8 * dp
                    : Math.max(1, rows.size()) * rowH()) + 4 * dp));
        }

        private float x(long t) {
            double f = (double) (Math.max(from, Math.min(to, t)) - from) / (to - from);
            return (float) (left() + f * (right() - left()));
        }

        @Override protected void onDraw(Canvas c) {
            float bottom = top() + rows.size() * rowH() - 14 * dp;
            // months across the top: each month's name, a line where it starts, and faint lines with
            // day numbers on the 8th, 15th and 22nd so a date can be read off a bar
            Calendar k = Calendar.getInstance();
            float lineEnd = Math.max(bottom, top());
            for (int i = 0; i < MONTHS; i++) {
                float xa = x(months[i]), xb = x(months[i + 1]);
                p.setTextSize(12 * sp1);
                p.setFakeBoldText(true);
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(alpha(fg, 0xB0));
                c.drawText(monthName.format(new Date(months[i])), (xa + xb) / 2, 12 * dp, p);
                p.setFakeBoldText(false);
                if (i > 0) {
                    p.setColor(alpha(fg, 0x50));
                    c.drawRect(xa - 0.5f * dp, 16 * dp, xa + 0.5f * dp, lineEnd, p);
                }
                p.setTextSize(9 * sp1);
                for (int d : new int[] {8, 15, 22}) {
                    k.setTimeInMillis(months[i]);
                    k.set(Calendar.DAY_OF_MONTH, d);
                    float xd = x(k.getTimeInMillis());
                    p.setColor(alpha(fg, 0x1C));
                    c.drawRect(xd - 0.5f * dp, 28 * dp, xd + 0.5f * dp, lineEnd, p);
                    p.setColor(alpha(fg, 0x80));
                    c.drawText(String.valueOf(d), xd, 26 * dp, p);
                }
            }
            // The outer planets' sign changes: "♄→♈" over the chart, a dashed accent line down through the rows
            if (!signs.isEmpty()) {
                float y = 28 * dp + signStrip() - 4 * dp, end = Math.max(bottom, top() + 4 * dp), lastEnd = -1e9f;
                p.setTextSize(11 * sp1);
                p.setTextAlign(Paint.Align.CENTER);
                for (Sky.Event e : signs) {
                    if (e.time < from || e.time >= to) continue;
                    float xe = x(e.time);
                    p.setColor(alpha(Ui.ACCENT, e.time < now ? 0x70 : 0xD0));
                    for (float yy = y + 3 * dp; yy < end; yy += 6 * dp) {
                        c.drawRect(xe - 0.6f * dp, yy, xe + 0.6f * dp, Math.min(end, yy + 3 * dp), p);
                    }
                    String lab = Ephemeris.GLYPHS[e.body] + "→" + Ephemeris.SIGN_GLYPHS[e.sign] + (e.retro ? "℞" : "");
                    float w = p.measureText(lab);
                    float cx = Math.max(left() + w / 2, Math.min(right() - w / 2, xe));
                    if (cx - w / 2 < lastEnd + 2 * dp) cx = lastEnd + 2 * dp + w / 2;   // side by side, not on top
                    p.setFakeBoldText(true);
                    c.drawText(lab, cx, y, p);
                    p.setFakeBoldText(false);
                    lastEnd = cx + w / 2;
                }
            }
            float bh = barH(), half = bh / 2, r = 4 * dp, xn = x(now);
            for (int i = 0; i < rows.size(); i++) {
                List<AspectSpans.Span> row = rows.get(i);
                float y0 = top() + i * rowH(), cy = y0 + half;
                if (i == selected) {
                    p.setColor(alpha(fg, 0x18));
                    c.drawRoundRect(new RectF(0, y0 - 4 * dp, getWidth(), y0 + rowH() - 4 * dp), 6 * dp, 6 * dp, p);
                }
                float lastDate = -1e9f;
                boolean labeled = false;
                for (AspectSpans.Span sp : row) {
                    float xa = x(sp.start), xb = Math.max(x(sp.end), xa + 4 * dp);
                    int col = sp.color != 0 ? sp.color : color(sp.aspect);
                    RectF box = new RectF(xa, y0, xb, y0 + bh);
                    p.setColor(alpha(col, 0xE0));
                    c.drawRoundRect(box, r, r, p);
                    if (now > sp.start) {                      // the part already past, dimmed
                        p.setColor(alpha(Color.BLACK, 0x70));
                        c.save();
                        c.clipRect(xa, 0, Math.min(xn, xb), getHeight());
                        c.drawRoundRect(box, r, r, p);
                        c.restore();
                    }
                    p.setTextSize(12 * sp1);
                    p.setColor(Color.rgb(0x1A, 0x16, 0x24));
                    if (sp.start < from) { p.setTextAlign(Paint.Align.LEFT); c.drawText("‹", xa + 2 * dp, cy + 4 * dp, p); }
                    if (sp.end > to) { p.setTextAlign(Paint.Align.RIGHT); c.drawText("›", xb - 2 * dp, cy + 4 * dp, p); }
                    if (!labeled) labeled = label(c, sp, xa, xb, cy);
                    for (long e : sp.exacts) {
                        if (e < from || e >= to) continue;
                        float xe = x(e);
                        p.setColor(Color.WHITE);
                        diamond(c, p, xe, cy, 4.6f * dp);
                        p.setTextSize(10 * sp1);
                        p.setFakeBoldText(true);
                        p.setTextAlign(Paint.Align.CENTER);
                        String d = day.format(new Date(e));
                        float w = p.measureText(d);
                        float cx = Math.max(left() + w / 2, Math.min(right() - w / 2, xe));
                        if (cx - w / 2 > lastDate + 3 * dp) {
                            p.setColor(e < now ? alpha(fg, 0x80) : fg);
                            c.drawText(d, cx, y0 + bh + 11 * dp, p);
                            lastDate = cx + w / 2;
                        }
                        p.setFakeBoldText(false);
                    }
                }
            }
            if (now >= from && now < to && !rows.isEmpty()) {
                p.setColor(Ui.ACCENT);
                c.drawRect(xn - dp, top() - 4 * dp, xn + dp, bottom, p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
            if (e.getAction() != MotionEvent.ACTION_UP || onRow == null) return super.onTouchEvent(e);
            int i = (int) Math.floor((e.getY() - top() + 4 * dp) / rowH());
            if (i >= 0 && i < rows.size()) { onRow.pick(i); performClick(); }
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }

        /** The row's label: inside the bar with names if they fit, else glyphs, else beside the bar. */
        private boolean label(Canvas c, AspectSpans.Span sp, float xa, float xb, float cy) {
            p.setTextSize(11 * sp1);
            p.setTextAlign(Paint.Align.LEFT);
            float base = cy - (p.descent() + p.ascent()) / 2;
            float lx = xa + (sp.start < from ? 12 : 6) * dp, end = xb - (sp.end > to ? 12 : 6) * dp;
            String lab = UpcomingTab.barLabel(sp, names);
            if (names && lx + p.measureText(lab) > end) lab = UpcomingTab.barLabel(sp, false);
            float lw = p.measureText(lab);
            for (long e : sp.exacts) {                        // keep it off the ◆
                if (e < from || e >= to) continue;
                float xe = x(e);
                if (xe > lx - 6 * dp && xe < lx + lw + 6 * dp) lx = xe + 8 * dp;
            }
            if (lx + lw <= end) {
                p.setColor(Color.rgb(0x1A, 0x16, 0x24));
                c.drawText(lab, lx, base, p);
                return true;
            }
            String out = UpcomingTab.barLabel(sp, names);    // too short: beside the bar, where there's room
            p.setColor(alpha(fg, 0xD0));
            for (int pass = 0; pass < 2; pass++) {
                float w = p.measureText(out);
                if (xb + 6 * dp + w <= right()) { c.drawText(out, xb + 6 * dp, base, p); return true; }
                if (xa - 6 * dp - w >= left()) { p.setTextAlign(Paint.Align.RIGHT); c.drawText(out, xa - 6 * dp, base, p); return true; }
                out = UpcomingTab.barLabel(sp, false);
            }
            return false;
        }
    }
}
