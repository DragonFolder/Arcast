package dev.arcast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Aspect grid for the Chart tab: rows are the planets now, columns are your natal points.
 * Each cell with an aspect shows its symbol (in the aspect's color) and the orb, with
 * "a"/"s" for applying/separating.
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

    public AspectGridView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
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

    private float cell() {
        return getWidth() > 0 ? getWidth() / (float) (cols.length + 1) : 0;
    }

    /** Cells never get smaller than this; a wider grid scrolls sideways. */
    private float minCell() { return 40 * getResources().getDisplayMetrics().density; }

    private int availWidth;
    public void setAvailableWidth(int w) { availWidth = w; requestLayout(); }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int avail = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED ? availWidth : MeasureSpec.getSize(widthSpec);
        if (avail <= 0) avail = getResources().getDisplayMetrics().widthPixels;
        int n = Math.max(1, cols.length) + 1;
        int w = (int) Math.max(avail, Math.ceil(minCell() * n));
        float c = w / (float) n;
        setMeasuredDimension(w, (int) Math.ceil(c * (rows.length + 1)) + 2);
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

        // Header backgrounds
        fill.setColor(alpha(fg, 0x12));
        cv.drawRect(0, 0, getWidth(), c, fill);
        cv.drawRect(0, 0, c, c * (rows.length + 1), fill);

        // Column headers: natal points
        text.setColor(fg);
        for (int j = 0; j < cols.length; j++) {
            String g = Ephemeris.GLYPHS[cols[j]];
            text.setTextSize(c * (g.matches("[A-Z]+") ? 0.34f : 0.5f));
            drawText(cv, g, c * (j + 1.5f), c * 0.5f);
        }
        // Row headers: planets now (℞ in the corner)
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
        // Corner label
        text.setColor(alpha(fg, 0x90));
        text.setTextSize(c * 0.19f);
        drawText(cv, "now", c * 0.3f, c * 0.75f);
        drawText(cv, "natal", c * 0.66f, c * 0.27f);

        // Cells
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

        // Grid lines
        line.setStrokeWidth(1);
        line.setColor(dim);
        float h = c * (rows.length + 1), w = c * (cols.length + 1);
        for (int i = 0; i <= rows.length + 1; i++) cv.drawLine(0, c * i, w, c * i, line);
        for (int j = 0; j <= cols.length + 1; j++) cv.drawLine(c * j, 0, c * j, h, line);
    }
}
