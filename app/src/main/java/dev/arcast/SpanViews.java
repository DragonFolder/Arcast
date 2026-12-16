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

/** The bars of the Upcoming tab: one aspect's whole span, a calendar week's aspects, and the month's slow transits. */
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
     * One aspect from coming into orb to leaving it: the dates at the ends, ◆ where it's exact,
     * the part already past dimmed and a tick at now.
     */
    static final class Bar extends View {
        private final AspectSpans.Span sp;
        private final long now;
        private final int fg;
        private final float dp, sp1;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final SimpleDateFormat day = new SimpleDateFormat("d MMM", Locale.getDefault());

        Bar(Context c, AspectSpans.Span span, long now, int fg) {
            super(c);
            this.sp = span;
            this.now = now;
            this.fg = fg;
            dp = c.getResources().getDisplayMetrics().density;
            sp1 = c.getResources().getDisplayMetrics().scaledDensity;
        }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(20 * dp));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), cy = getHeight() / 2f;
            p.setTextSize(11 * sp1);
            p.setColor(alpha(fg, 0x90));
            String a = sp.openStart ? "…" : day.format(new Date(sp.start));
            String b = sp.openEnd ? "…" : day.format(new Date(sp.end));
            float lw = Math.max(p.measureText("30 Sep"), p.measureText(a)), rw = Math.max(p.measureText("30 Sep"), p.measureText(b));
            float baseline = cy - (p.descent() + p.ascent()) / 2;
            p.setTextAlign(Paint.Align.LEFT);
            c.drawText(a, 0, baseline, p);
            p.setTextAlign(Paint.Align.RIGHT);
            c.drawText(b, w, baseline, p);
            float x0 = lw + 8 * dp, x1 = w - rw - 8 * dp, half = 4 * dp;
            if (x1 <= x0) return;
            double span = Math.max(1, sp.end - sp.start);
            int col = color(sp.aspect);
            p.setColor(col);
            float xn = (float) (x0 + (x1 - x0) * Math.max(0, Math.min(1, (now - sp.start) / span)));
            RectF r = new RectF(x0, cy - half, x1, cy + half);
            c.drawRoundRect(r, half, half, p);
            if (now > sp.start) {                       // the part already past, dimmed
                p.setColor(alpha(Color.BLACK, 0x70));
                c.save();
                c.clipRect(x0, 0, xn, getHeight());
                c.drawRoundRect(r, half, half, p);
                c.restore();
            }
            p.setColor(Color.WHITE);
            for (long e : sp.exacts) {
                if (e < sp.start || e > sp.end) continue;
                diamond(c, p, (float) (x0 + (x1 - x0) * ((e - sp.start) / span)), cy, 4.5f * dp);
            }
            if (now > sp.start && now < sp.end) {
                p.setColor(Ui.ACCENT);
                c.drawRect(xn - dp, cy - half - 3 * dp, xn + dp, cy + half + 3 * dp, p);
            }
        }
    }

    /**
     * One calendar week's aspects as bars under its day numbers: each bar runs across the days the
     * aspect is in orb, longest on top, ◆ where it's exact; "+n" under a day when more don't fit.
     * Tapping picks the day under the finger.
     */
    static final class WeekBars extends View {
        interface OnDay { void pick(int day); }
        static final int MAX_LANES = 5;

        private final AspectSpans.Lanes lanes;
        private final int[] days;               // day of month per column, 0 for blanks
        private final long weekStart, now;
        private final boolean names;
        private final int fg;
        private final float dp, sp1;
        private final OnDay onDay;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private static final long DAY = 86_400_000L;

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

        private float laneH() { return 15 * dp; }
        private float gap() { return 3 * dp; }
        private boolean anyHidden() { for (int h : lanes.hidden) if (h > 0) return true; return false; }

        @Override protected void onMeasure(int w, int h) {
            float hgt = lanes.used * (laneH() + gap()) + (anyHidden() ? 14 * dp : 0) + 6 * dp;
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(hgt));
        }

        private float x(long t) {
            float cw = getWidth() / 7f;
            double f = (double) (t - weekStart) / DAY;
            return (float) (Math.max(0, Math.min(7, f)) * cw);
        }

        @Override protected void onDraw(Canvas c) {
            float cw = getWidth() / 7f, lh = laneH(), half = lh / 2;
            for (int i = 0; i < lanes.spans.size(); i++) {
                int lane = lanes.lane[i];
                if (lane < 0) continue;
                AspectSpans.Span sp = lanes.spans.get(i);
                float y0 = lane * (lh + gap()) + 2 * dp, cy = y0 + half;
                long a = Math.max(sp.start, lanes.from), b = Math.min(sp.end, lanes.to);
                float xa = x(a) + dp, xb = Math.max(x(b) - dp, xa + 4 * dp);
                boolean whole = sp.start >= lanes.from && sp.end <= lanes.to;
                int col = color(sp.aspect);
                p.setColor(sp.end < now ? alpha(col, 0x70) : alpha(col, 0xE0));
                float r = whole ? 5 * dp : 2 * dp;
                c.drawRoundRect(new RectF(xa, y0, xb, y0 + lh), r, r, p);
                // label: names if they fit, else glyphs, else nothing
                p.setTextSize(11 * sp1);
                p.setTextAlign(Paint.Align.LEFT);
                String lab = UpcomingTab.barLabel(sp, names);
                if (names && p.measureText(lab) > xb - xa - 10 * dp) lab = UpcomingTab.barLabel(sp, false);
                float lx = xa + 5 * dp, lw = p.measureText(lab);
                for (long e : sp.exacts) {            // keep the label off the first ◆
                    if (e < a || e > b) continue;
                    float xe = x(e);
                    if (xe > lx - 4 * dp && xe < lx + lw + 4 * dp) lx = xe + 7 * dp;
                    break;
                }
                if (lx + lw < xb - 4 * dp) {
                    p.setColor(Color.rgb(0x1A, 0x16, 0x24));
                    c.drawText(lab, lx, cy - (p.descent() + p.ascent()) / 2, p);
                }
                p.setColor(Color.WHITE);
                for (long e : sp.exacts) if (e >= a && e <= b) diamond(c, p, x(e), cy, 4.2f * dp);
            }
            if (anyHidden()) {
                p.setTextSize(10 * sp1);
                p.setTextAlign(Paint.Align.CENTER);
                p.setColor(alpha(fg, 0x90));
                float y = lanes.used * (lh + gap()) + 12 * dp;
                for (int d = 0; d < 7; d++) if (lanes.hidden[d] > 0) c.drawText("+" + lanes.hidden[d], cw * d + cw / 2, y, p);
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
     * The month's slow transits (Jupiter to Pluto, Chiron) in a band above the calendar: one row
     * each across the month, ◆ and its date where it's exact, the dates it comes into and leaves
     * orb when they fall in the month. Tapping picks the day under the finger.
     */
    static final class SeasonBand extends View {
        private final List<AspectSpans.Span> spans;
        private final long from, to, now;
        private final int daysInMonth;
        private final boolean names;
        private final int fg;
        private final float dp, sp1;
        private final WeekBars.OnDay onDay;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        SeasonBand(Context c, List<AspectSpans.Span> spans, long from, long to, long now,
                   boolean names, int fg, WeekBars.OnDay onDay) {
            super(c);
            this.spans = spans;
            this.from = from;
            this.to = to;
            this.now = now;
            this.names = names;
            this.fg = fg;
            this.onDay = onDay;
            Calendar k = Calendar.getInstance();
            k.setTimeInMillis(from);
            daysInMonth = k.getActualMaximum(Calendar.DAY_OF_MONTH);
            dp = c.getResources().getDisplayMetrics().density;
            sp1 = c.getResources().getDisplayMetrics().scaledDensity;
            setContentDescription(spans.size() + " slow transits this month");
        }

        private float top() { return 18 * dp; }
        private float rowH() { return 30 * dp; }
        private float barH() { return 16 * dp; }
        private float left() { return 16 * dp; }
        private float right() { return getWidth() - 16 * dp; }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(top() + spans.size() * rowH() + 6 * dp));
        }

        private float x(long t) {
            double f = (double) (Math.max(from, Math.min(to, t)) - from) / (to - from);
            return (float) (left() + f * (right() - left()));
        }

        private String dayOf(long t) {
            Calendar k = Calendar.getInstance();
            k.setTimeInMillis(t);
            return String.valueOf(k.get(Calendar.DAY_OF_MONTH));
        }

        @Override protected void onDraw(Canvas c) {
            p.setTextSize(10 * sp1);
            p.setFakeBoldText(true);
            p.setTextAlign(Paint.Align.LEFT);
            p.setColor(alpha(fg, 0x90));
            c.drawText("SLOW TRANSITS", left(), 12 * dp, p);
            p.setFakeBoldText(false);
            float bh = barH(), half = bh / 2, r = 4 * dp;
            for (int i = 0; i < spans.size(); i++) {
                AspectSpans.Span sp = spans.get(i);
                float y0 = top() + i * rowH(), cy = y0 + half;
                float xa = x(sp.start), xb = Math.max(x(sp.end), xa + 4 * dp), xn = x(now);
                int col = color(sp.aspect);
                RectF box = new RectF(xa, y0, xb, y0 + bh);
                p.setColor(alpha(col, 0xE0));
                c.drawRoundRect(box, r, r, p);
                if (now > sp.start && now > from) {          // the part already past, dimmed
                    p.setColor(alpha(Color.BLACK, 0x70));
                    c.save();
                    c.clipRect(xa, 0, Math.min(xn, xb), getHeight());
                    c.drawRoundRect(box, r, r, p);
                    c.restore();
                }
                float base = cy - (p.descent() + p.ascent()) / 2;
                p.setTextSize(10 * sp1);
                p.setColor(alpha(fg, 0x90));
                if (sp.start > from) { p.setTextAlign(Paint.Align.RIGHT); c.drawText(dayOf(sp.start), xa - 3 * dp, cy + 4 * dp, p); }
                if (sp.end < to) { p.setTextAlign(Paint.Align.LEFT); c.drawText(dayOf(sp.end), xb + 3 * dp, cy + 4 * dp, p); }
                p.setColor(Color.rgb(0x1A, 0x16, 0x24));
                p.setTextSize(12 * sp1);
                if (sp.start < from) { p.setTextAlign(Paint.Align.LEFT); c.drawText("‹", xa + 2 * dp, cy + 4 * dp, p); }
                if (sp.end > to) { p.setTextAlign(Paint.Align.RIGHT); c.drawText("›", xb - 2 * dp, cy + 4 * dp, p); }
                // label: names if they fit, else glyphs; kept off the ◆
                p.setTextSize(11 * sp1);
                p.setTextAlign(Paint.Align.LEFT);
                String lab = UpcomingTab.barLabel(sp, names);
                float lx = xa + (sp.start < from ? 12 : 6) * dp;
                if (names && lx + p.measureText(lab) > xb - 12 * dp) lab = UpcomingTab.barLabel(sp, false);
                float lw = p.measureText(lab);
                for (long e : sp.exacts) {
                    if (e < from || e >= to) continue;
                    float xe = x(e);
                    if (xe > lx - 6 * dp && xe < lx + lw + 6 * dp) lx = xe + 8 * dp;
                }
                if (lx + lw < xb - 10 * dp) {
                    c.drawText(lab, lx, cy - (p.descent() + p.ascent()) / 2, p);
                } else {                                   // too short: the label goes before the bar
                    p.setTextSize(10 * sp1);
                    float dateW = sp.start > from ? p.measureText(dayOf(sp.start)) + 8 * dp : 4 * dp;
                    p.setTextSize(11 * sp1);
                    String out = UpcomingTab.barLabel(sp, names);
                    float ox = xa - dateW;
                    if (names && ox - p.measureText(out) < 0) out = UpcomingTab.barLabel(sp, false);
                    if (ox - p.measureText(out) >= 0) {
                        p.setTextAlign(Paint.Align.RIGHT);
                        p.setColor(alpha(fg, 0xD0));
                        c.drawText(out, ox, cy - (p.descent() + p.ascent()) / 2, p);
                    }
                }
                for (long e : sp.exacts) {
                    if (e < from || e >= to) continue;
                    p.setColor(Color.WHITE);
                    diamond(c, p, x(e), cy, 4.6f * dp);
                    p.setTextSize(10 * sp1);
                    p.setFakeBoldText(true);
                    p.setTextAlign(Paint.Align.CENTER);
                    p.setColor(fg);
                    c.drawText(dayOf(e), x(e), y0 + bh + 11 * dp, p);
                    p.setFakeBoldText(false);
                }
            }
            if (now >= from && now < to && !spans.isEmpty()) {
                p.setColor(Ui.ACCENT);
                float xn = x(now);
                c.drawRect(xn - dp, top() - 2 * dp, xn + dp, top() + spans.size() * rowH() - 12 * dp, p);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
            if (e.getAction() != MotionEvent.ACTION_UP || onDay == null) return super.onTouchEvent(e);
            float f = (e.getX() - left()) / (right() - left());
            int d = 1 + (int) Math.floor(f * daysInMonth);
            if (d >= 1 && d <= daysInMonth) { onDay.pick(d); performClick(); }
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }
    }
}
