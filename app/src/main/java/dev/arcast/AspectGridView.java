package dev.arcast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.OverScroller;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aspect grid for the Chart tab: rows are the planets now, columns are your natal points.
 * Each cell with an aspect shows its symbol (in the aspect's color) and the orb, with
 * "a"/"s" for applying/separating. When the columns don't fit, the grid scrolls sideways while
 * the left column (the planets now) stays put.
 */
public class AspectGridView extends View {
    private int fg = Color.WHITE;
    private int[] rows = new int[0];
    private int[] cols = new int[0];
    private boolean[] rowRetro;
    private final List<TransitEngine.Transit> aspects = new ArrayList<>();

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();

    private float sx;                        // horizontal scroll of the natal columns, in px
    private final OverScroller scroller;
    private final GestureDetector gestures;

    public AspectGridView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        scroller = new OverScroller(c);
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                scroller.forceFinished(true);
                return true;
            }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (maxScroll() <= 0) return false;
                if (Math.abs(dx) > Math.abs(dy)) getParent().requestDisallowInterceptTouchEvent(true);
                scrollTo(sx + dx);
                return true;
            }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (maxScroll() <= 0 || Math.abs(vx) < Math.abs(vy)) return false;
                scroller.fling((int) sx, 0, (int) -vx, 0, 0, (int) maxScroll(), 0, 0);
                postInvalidateOnAnimation();
                return true;
            }
        });
    }

    private float maxScroll() {
        return Math.max(0, cell() * (cols.length + 1) - getWidth());
    }

    private void scrollTo(float x) {
        sx = Math.max(0, Math.min(maxScroll(), x));
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean handled = gestures.onTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        return handled || super.onTouchEvent(e);
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            sx = Math.max(0, Math.min(maxScroll(), scroller.getCurrX()));
            postInvalidateOnAnimation();
        }
    }

    public void setForeground(int color) { fg = color; invalidate(); }

    /** rows: transiting bodies; cols: natal points; aspects: transits to natal points. */
    public void setData(int[] rows, boolean[] rowRetro, int[] cols, List<TransitEngine.Transit> aspects) {
        this.rows = rows;
        this.rowRetro = rowRetro;
        this.cols = cols;
        this.aspects.clear();
        if (aspects != null) this.aspects.addAll(aspects);
        requestLayout();
        invalidate();
    }

    /** Cell size: fill the width, but never smaller than minCell (then the grid scrolls). */
    private float cell() {
        if (getWidth() <= 0) return 0;
        return Math.max(minCell(), getWidth() / (float) (Math.max(1, cols.length) + 1));
    }

    /** Cells never get smaller than this; a wider grid scrolls sideways. */
    private float minCell() { return 40 * getResources().getDisplayMetrics().density; }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        float c = Math.max(minCell(), w / (float) (Math.max(1, cols.length) + 1));
        setMeasuredDimension(w, (int) Math.ceil(c * (rows.length + 1)) + 2);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        scrollTo(sx);
    }

    private static int alpha(int color, int a) {
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private void drawText(Canvas cv, String s, float x, float y) {
        text.getTextBounds(s, 0, s.length(), bounds);
        cv.drawText(s, x, y - bounds.exactCenterY(), text);
    }

    private TransitEngine.Transit find(int transiting, int natal) {
        TransitEngine.Transit best = null;
        for (TransitEngine.Transit t : aspects) {
            if (t.sky || t.transiting != transiting || t.natal != natal) continue;
            if (best == null || t.orb < best.orb) best = t;
        }
        return best;
    }

    private static String orb(double deg) {
        int d = (int) Math.floor(deg);
        int m = (int) Math.round((deg - d) * 60);
        if (m == 60) { d++; m = 0; }
        return String.format(Locale.US, "%d°%02d′", d, m);
    }

    @Override
    protected void onDraw(Canvas cv) {
        float c = cell();
        if (c <= 0 || rows.length == 0 || cols.length == 0) return;
        int dim = alpha(fg, 0x40);
        float h = c * (rows.length + 1);
        float right = Math.min(getWidth(), c * (cols.length + 1) - sx);

        // --- Scrolling part: natal column headers and the aspect cells, clipped right of the fixed column
        cv.save();
        cv.clipRect(c, 0, getWidth(), h);
        cv.translate(-sx, 0);
        fill.setColor(alpha(fg, 0x12));
        cv.drawRect(c, 0, c * (cols.length + 1), c, fill);
        text.setColor(fg);
        for (int j = 0; j < cols.length; j++) {
            String g = Ephemeris.GLYPHS[cols[j]];
            text.setTextSize(c * (g.matches("[A-Z]+") ? 0.34f : 0.5f));
            drawText(cv, g, c * (j + 1.5f), c * 0.5f);
        }
        for (int i = 0; i < rows.length; i++) {
            for (int j = 0; j < cols.length; j++) {
                TransitEngine.Transit t = find(rows[i], cols[j]);
                if (t == null) continue;
                float x = c * (j + 1), y = c * (i + 1);
                int col = Notifier.aspectColor(t.aspect);
                fill.setColor(alpha(col, t.isExact() ? 0x70 : 0x30));
                cv.drawRect(x + 1, y + 1, x + c - 1, y + c - 1, fill);
                text.setColor(fg);
                text.setTextSize(c * 0.42f);
                drawText(cv, TransitEngine.ASPECT_GLYPHS[t.aspect], x + c / 2, y + c * 0.38f);
                text.setTextSize(c * 0.22f);
                text.setColor(alpha(fg, 0xC0));
                drawText(cv, orb(t.orb) + (t.applying ? "a" : "s"), x + c / 2, y + c * 0.78f);
            }
        }
        line.setStrokeWidth(1);
        line.setColor(dim);
        for (int j = 1; j <= cols.length + 1; j++) cv.drawLine(c * j, 0, c * j, h, line);
        cv.restore();

        // --- Fixed part: the planets now, down the left
        fill.setColor(alpha(fg, 0x12));
        cv.drawRect(0, 0, c, h, fill);
        for (int i = 0; i < rows.length; i++) {
            float y = c * (i + 1.5f);
            text.setColor(fg);
            text.setTextSize(c * 0.5f);
            drawText(cv, Ephemeris.GLYPHS[rows[i]], c * 0.45f, y);
            if (rowRetro != null && rowRetro[rows[i]]) {
                text.setTextSize(c * 0.22f);
                drawText(cv, TransitEngine.RETRO, c * 0.84f, y + c * 0.26f);
            }
        }
        text.setColor(alpha(fg, 0x90));
        text.setTextSize(c * 0.19f);
        drawText(cv, "now", c * 0.3f, c * 0.75f);
        drawText(cv, "natal", c * 0.66f, c * 0.27f);

        // Row lines across everything, the fixed column's edge, and a shadow when scrolled
        line.setColor(dim);
        for (int i = 0; i <= rows.length + 1; i++) cv.drawLine(0, c * i, right, c * i, line);
        cv.drawLine(0, 0, 0, h, line);
        line.setColor(alpha(fg, 0x70));
        cv.drawLine(c, 0, c, h, line);
        if (sx > 0) {
            fill.setShader(new android.graphics.LinearGradient(c, 0, c + c * 0.25f, 0,
                    Color.argb(0x60, 0, 0, 0), Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP));
            cv.drawRect(c, 0, c + c * 0.25f, h, fill);
            fill.setShader(null);
        }
    }
}
