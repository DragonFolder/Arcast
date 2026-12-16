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
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The bars of the Upcoming tab: one aspect's whole span, and the month timeline. */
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
     * The month as a timeline: one row per aspect in orb, bars clipped to the month (with a
     * chevron where they run on), ◆ on exact, week bands and a line at today. Tapping a row
     * calls back with the day of the month to show.
     */
    static final class Timeline extends View {
        interface OnDay { void pick(int day); }

        private final List<AspectSpans.Span> rows;
        private final List<String> labels = new ArrayList<>();
        private final long from, to, now;
        private final int days, fg;
        private final int[] weekStarts;
        private final boolean names;
        private final float dp, sp1;
        private final OnDay onDay;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Timeline(Context c, List<AspectSpans.Span> rows, List<String> labels, int year, int month,
                 long now, boolean names, int fg, OnDay onDay) {
            super(c);
            this.rows = rows;
            this.labels.addAll(labels);
            this.now = now;
            this.names = names;
            this.fg = fg;
            this.onDay = onDay;
            Calendar k = Calendar.getInstance();
            k.clear();
            k.set(year, month, 1);
            from = k.getTimeInMillis();
            days = k.getActualMaximum(Calendar.DAY_OF_MONTH);
            int firstDow = k.getFirstDayOfWeek();
            List<Integer> ws = new ArrayList<>();
            for (int d = 1; d <= days; d++) {
                k.set(Calendar.DAY_OF_MONTH, d);
                if (d == 1 || k.get(Calendar.DAY_OF_WEEK) == firstDow) ws.add(d);
            }
            weekStarts = new int[ws.size()];
            for (int i = 0; i < weekStarts.length; i++) weekStarts[i] = ws.get(i);
            k.set(Calendar.DAY_OF_MONTH, 1);
            k.add(Calendar.MONTH, 1);
            to = k.getTimeInMillis();
            dp = c.getResources().getDisplayMetrics().density;
            sp1 = c.getResources().getDisplayMetrics().scaledDensity;
            setContentDescription(rows.size() + " aspects in orb this month");
        }

        private float axisH() { return 22 * dp; }
        private float rowH() { return (names ? 40 : 26) * dp; }
        private float labelW() { return names ? 0 : 64 * dp; }

        @Override protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(axisH() + rowH() * Math.max(1, rows.size()) + 6 * dp));
        }

        /** x of a time, clamped to the month. */
        private float x(long t) {
            float x0 = labelW(), x1 = getWidth();
            double f = (double) (t - from) / (to - from);
            return (float) (x0 + (x1 - x0) * Math.max(0, Math.min(1, f)));
        }

        /** x of the start of a day of the month (1-based), ignoring daylight saving shifts. */
        private float dayX(int d) {
            float x0 = labelW(), x1 = getWidth();
            return x0 + (x1 - x0) * (d - 1) / days;
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), top = axisH(), rh = rowH(), bottom = top + rh * Math.max(1, rows.size());
            // week bands and the day numbers of each week's start
            p.setTextSize(11 * sp1);
            p.setTextAlign(Paint.Align.LEFT);
            for (int i = 0; i < weekStarts.length; i++) {
                float xa = dayX(weekStarts[i]), xb = i + 1 < weekStarts.length ? dayX(weekStarts[i + 1]) : w;
                if (i % 2 == 1) {
                    p.setColor(alpha(fg, 0x0C));
                    c.drawRect(xa, top, xb, bottom, p);
                }
                p.setColor(alpha(fg, 0x80));
                c.drawText(String.valueOf(weekStarts[i]), xa + 2 * dp, top - 7 * dp, p);
            }
            float half = (names ? 5 : 5) * dp;
            for (int i = 0; i < rows.size(); i++) {
                AspectSpans.Span sp = rows.get(i);
                float y0 = top + rh * i;
                float cy = names ? y0 + rh - 10 * dp : y0 + rh / 2;
                p.setColor(alpha(fg, sp.end < now ? 0x70 : 0xE0));
                p.setTextSize((names ? 13 : 13) * sp1);
                p.setTextAlign(Paint.Align.LEFT);
                String lab = labels.get(i);
                if (names) c.drawText(lab, 0, y0 + 15 * sp1, p);
                else c.drawText(lab, 0, cy - (p.descent() + p.ascent()) / 2, p);
                float xa = x(sp.start), xb = Math.max(x(sp.end), xa + 3 * dp);
                int col = color(sp.aspect);
                p.setColor(sp.end < now ? alpha(col, 0x80) : col);
                c.drawRoundRect(new RectF(xa, cy - half, xb, cy + half), 3 * dp, 3 * dp, p);
                p.setColor(alpha(Color.BLACK, 0x90));
                if (sp.start < from) chevron(c, xa + 4 * dp, cy, -1);
                if (sp.end > to) chevron(c, xb - 4 * dp, cy, 1);
                p.setColor(Color.WHITE);
                for (long e : sp.exacts) if (e >= from && e < to) diamond(c, p, x(e), cy, 4 * dp);
            }
            if (rows.isEmpty()) return;
            if (now >= from && now < to) {
                p.setColor(Ui.ACCENT);
                float xn = x(now);
                c.drawRect(xn - dp, top - 2 * dp, xn + dp, bottom, p);
            }
        }

        private void chevron(Canvas c, float x, float cy, int dir) {
            Path t = new Path();
            float s = 3 * dp;
            t.moveTo(x + dir * s, cy); t.lineTo(x - dir * s, cy - s); t.lineTo(x - dir * s, cy + s); t.close();
            c.drawPath(t, p);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
            if (e.getAction() != MotionEvent.ACTION_UP || onDay == null) return super.onTouchEvent(e);
            int i = (int) ((e.getY() - axisH()) / rowH());
            if (i < 0 || i >= rows.size()) return true;
            onDay.pick(AspectSpans.dayToShow(rows.get(i), from, to, now));
            performClick();
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }
    }
}
