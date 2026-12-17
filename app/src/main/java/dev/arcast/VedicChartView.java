package dev.arcast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * A square Vedic chart (rasi), North Indian (diamond: houses fixed, signs move) or South Indian
 * (grid: signs fixed, houses move). Natal grahas in white (n), transiting ones in lilac (t) in the same
 * houses, each transit with a green, pink or grey dot for good, weak or blocked from the Moon.
 * Tapping a house reports its number (from the Lagna) and sign.
 */
final class VedicChartView extends View {
    interface OnHouse { void picked(int house, int sign); }

    /** One graha: its symbol, with a small t (transiting) or n (natal) below and ℞ above when retrograde. */
    static final class Mark {
        final String label;
        final boolean transit, retro;
        final int dot;          // 0 none, else a color for the transit's state
        Mark(String label, boolean transit, boolean retro, int dot) {
            this.label = label; this.transit = transit; this.retro = retro; this.dot = dot;
        }
    }

    private boolean north = true;
    private int lagnaSign = 0;
    private int selected = -1;                       // house 1..12, or -1
    @SuppressWarnings("unchecked")
    private final List<Mark>[] bySign = new List[12];
    private int fg = Color.WHITE, lilac = 0xFFC9B6F2;
    private OnHouse onHouse;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG),
            small = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);

    static final String[] SHORT = {"Ari", "Tau", "Gem", "Can", "Leo", "Vir", "Lib", "Sco", "Sag", "Cap", "Aqu", "Pis"};

    VedicChartView(Context c) {
        super(c);
        for (int i = 0; i < 12; i++) bySign[i] = new ArrayList<>();
        line.setStyle(Paint.Style.STROKE);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.DEFAULT_BOLD);
        small.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
    }

    void setColors(int fg, int lilac) { this.fg = fg; this.lilac = lilac; invalidate(); }

    void setOnHouse(OnHouse h) { onHouse = h; }

    /** lagnaSign 0–11 (the Moon's sign when there's no birth time or place); marks per sign. */
    void setData(boolean north, int lagnaSign, List<Mark>[] marks) {
        this.north = north;
        this.lagnaSign = lagnaSign;
        for (int i = 0; i < 12; i++) {
            bySign[i].clear();
            if (marks != null && marks[i] != null) bySign[i].addAll(marks[i]);
        }
        invalidate();
    }

    void select(int house) { selected = house; invalidate(); }

    private int signOfHouse(int h) { return (lagnaSign + h - 1) % 12; }

    private int houseOfSign(int sign) { return ((sign - lagnaSign) % 12 + 12) % 12 + 1; }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, width);
    }

    // ---------- North Indian geometry, on a unit square ----------

    /** Each house's polygon, houses 1..12 counter-clockwise from the top diamond. */
    private static final float[][] N_POLY = {
            {.5f, 0, .75f, .25f, .5f, .5f, .25f, .25f},
            {0, 0, .5f, 0, .25f, .25f},
            {0, 0, .25f, .25f, 0, .5f},
            {0, .5f, .25f, .25f, .5f, .5f, .25f, .75f},
            {0, .5f, .25f, .75f, 0, 1},
            {0, 1, .25f, .75f, .5f, 1},
            {.5f, 1, .25f, .75f, .5f, .5f, .75f, .75f},
            {.5f, 1, .75f, .75f, 1, 1},
            {1, 1, .75f, .75f, 1, .5f},
            {1, .5f, .75f, .75f, .5f, .5f, .75f, .25f},
            {1, .5f, .75f, .25f, 1, 0},
            {1, 0, .75f, .25f, .5f, 0}};
    /** Where the labels go, and the inner corner the sign number sits toward. */
    private static final float[][] N_LABEL = {
            {.5f, .22f}, {.25f, .08f}, {.08f, .25f}, {.25f, .5f}, {.08f, .75f}, {.25f, .92f},
            {.5f, .78f}, {.75f, .92f}, {.92f, .75f}, {.75f, .5f}, {.92f, .25f}, {.75f, .08f}};
    private static final float[][] N_NUM = {
            {.5f, .42f}, {.25f, .2f}, {.2f, .25f}, {.42f, .5f}, {.2f, .75f}, {.25f, .8f},
            {.5f, .6f}, {.75f, .8f}, {.8f, .75f}, {.6f, .5f}, {.8f, .25f}, {.75f, .2f}};

    // ---------- South Indian geometry: the grid cell (col, row) of each sign ----------

    private static final int[][] S_CELL = {
            {1, 0}, {2, 0}, {3, 0}, {3, 1}, {3, 2}, {3, 3}, {2, 3}, {1, 3}, {0, 3}, {0, 2}, {0, 1}, {0, 0}};

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), pad = w * 0.02f, size = w - 2 * pad;
        line.setColor(fg);
        line.setAlpha(110);
        line.setStrokeWidth(Math.max(1.5f, w / 300f));
        txt.setTextSize(size / 24f);
        small.setTextSize(size / 34f);
        small.setColor(fg);
        small.setAlpha(120);
        if (north) drawNorth(c, pad, size); else drawSouth(c, pad, size);
    }

    private void drawNorth(Canvas c, float o, float s) {
        // Selected house first, faintly filled
        if (selected >= 1) {
            fill.setColor(lilac);
            fill.setAlpha(40);
            c.drawPath(poly(N_POLY[selected - 1], o, s), fill);
        }
        c.drawRect(o, o, o + s, o + s, line);
        c.drawLine(o, o, o + s, o + s, line);
        c.drawLine(o + s, o, o, o + s, line);
        Path d = new Path();
        d.moveTo(o + s / 2, o);
        d.lineTo(o + s, o + s / 2);
        d.lineTo(o + s / 2, o + s);
        d.lineTo(o, o + s / 2);
        d.close();
        c.drawPath(d, line);
        for (int h = 1; h <= 12; h++) {
            int sign = signOfHouse(h);
            float[] n = N_NUM[h - 1];
            c.drawText(String.valueOf(sign + 1), o + n[0] * s, o + n[1] * s + small.getTextSize() / 3, small);
            boolean kite = h == 1 || h == 4 || h == 7 || h == 10;
            float[] l = N_LABEL[h - 1];
            labels(c, bySign[sign], o + l[0] * s, o + l[1] * s, kite ? 3 : 2);
        }
        small.setAlpha(150);
        c.drawText("Lagna", o + s / 2, o + .33f * s + small.getTextSize() / 3, small);
    }

    private void drawSouth(Canvas c, float o, float s) {
        float cell = s / 4;
        if (selected >= 1) {
            int[] sc = S_CELL[signOfHouse(selected)];
            fill.setColor(lilac);
            fill.setAlpha(40);
            c.drawRect(o + sc[0] * cell, o + sc[1] * cell, o + (sc[0] + 1) * cell, o + (sc[1] + 1) * cell, fill);
        }
        for (int sign = 0; sign < 12; sign++) {
            int[] sc = S_CELL[sign];
            float x = o + sc[0] * cell, y = o + sc[1] * cell;
            c.drawRect(x, y, x + cell, y + cell, line);
            small.setTextAlign(Paint.Align.LEFT);
            c.drawText(SHORT[sign], x + cell * 0.07f, y + small.getTextSize() * 1.2f, small);
            small.setTextAlign(Paint.Align.RIGHT);
            c.drawText(String.valueOf(houseOfSign(sign)), x + cell * 0.93f, y + cell - small.getTextSize() * 0.5f, small);
            small.setTextAlign(Paint.Align.CENTER);
            if (sign == lagnaSign) {   // the Lagna's mark: a short diagonal in the corner
                c.drawLine(x, y + cell * 0.3f, x + cell * 0.3f, y, line);
            }
            labels(c, bySign[sign], x + cell / 2, y + cell * 0.52f, 3);
        }
        small.setAlpha(150);
        c.drawText("Rasi", o + s / 2, o + s / 2 + small.getTextSize() / 3, small);
    }

    /** The marks of one house, in lines of up to perLine, centered on (cx, cy). */
    private void labels(Canvas c, List<Mark> marks, float cx, float cy, int perLine) {
        if (marks.isEmpty()) return;
        int lines = (marks.size() + perLine - 1) / perLine;
        float ts = txt.getTextSize();
        Paint tag = new Paint(Paint.ANTI_ALIAS_FLAG);
        tag.setTextSize(ts * 0.5f);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        tag.setTextAlign(Paint.Align.LEFT);
        float lh = ts * 1.35f;
        float top = cy - (lines - 1) * lh / 2 + ts / 3;
        float gap = ts * 0.3f;
        for (int li = 0; li < lines; li++) {
            int from = li * perLine, to = Math.min(marks.size(), from + perLine);
            float total = 0;
            float[] widths = new float[to - from], glyphW = new float[to - from];
            for (int k = from; k < to; k++) {
                Mark m = marks.get(k);
                glyphW[k - from] = txt.measureText(m.label);
                float side = Math.max(tag.measureText(m.transit ? "t" : "n"), m.retro ? tag.measureText(TransitEngine.RETRO) : 0);
                widths[k - from] = glyphW[k - from] + ts * 0.05f + side;
                total += widths[k - from] + (k > from ? gap : 0);
            }
            float x = cx - total / 2;
            float y = top + li * lh;
            for (int k = from; k < to; k++) {
                Mark m = marks.get(k);
                int col = m.transit ? lilac : fg;
                txt.setColor(col);
                txt.setTextAlign(Paint.Align.LEFT);
                c.drawText(m.label, x, y, txt);
                // t or n low beside the symbol, ℞ high, as in the Western notation
                float sx = x + glyphW[k - from] + ts * 0.05f;
                tag.setColor(col);
                c.drawText(m.transit ? "t" : "n", sx, y + ts * 0.15f, tag);
                if (m.retro) c.drawText(TransitEngine.RETRO, sx, y - ts * 0.45f, tag);
                if (m.dot != 0) {
                    fill.setColor(m.dot);
                    fill.setAlpha(255);
                    c.drawCircle(x + glyphW[k - from] / 2, y + ts * 0.36f, ts * 0.13f, fill);
                }
                x += widths[k - from] + gap;
            }
            txt.setTextAlign(Paint.Align.CENTER);
        }
    }

    private static Path poly(float[] p, float o, float s) {
        Path path = new Path();
        path.moveTo(o + p[0] * s, o + p[1] * s);
        for (int i = 2; i < p.length; i += 2) path.lineTo(o + p[i] * s, o + p[i + 1] * s);
        path.close();
        return path;
    }

    private static boolean inside(float[] p, float x, float y) {
        boolean in = false;
        for (int i = 0, j = p.length - 2; i < p.length; j = i, i += 2) {
            float xi = p[i], yi = p[i + 1], xj = p[j], yj = p[j + 1];
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
        }
        return in;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() != MotionEvent.ACTION_UP) return super.onTouchEvent(e);
        float w = getWidth(), pad = w * 0.02f, size = w - 2 * pad;
        float x = (e.getX() - pad) / size, y = (e.getY() - pad) / size;
        int house = -1;
        if (x >= 0 && x <= 1 && y >= 0 && y <= 1) {
            if (north) {
                for (int h = 0; h < 12; h++) if (inside(N_POLY[h], x, y)) { house = h + 1; break; }
            } else {
                int col = Math.min(3, (int) (x * 4)), row = Math.min(3, (int) (y * 4));
                for (int sign = 0; sign < 12; sign++) {
                    if (S_CELL[sign][0] == col && S_CELL[sign][1] == row) { house = houseOfSign(sign); break; }
                }
            }
        }
        if (house > 0) {
            selected = house;
            invalidate();
            performClick();
            if (onHouse != null) onHouse.picked(house, signOfHouse(house));
        }
        return true;
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}
