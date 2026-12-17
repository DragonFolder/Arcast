package dev.arcast;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.view.View;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * Bi-wheel: your natal chart on the inner ring, the planets (and Chiron) right now on the outer ring, and
 * lines in the middle for transits that are within orb of a natal point.
 * With a birthplace, the wheel is turned so your Ascendant is on the left and house cusps are
 * drawn; without one, 0° Aries (of the chosen zodiac) is on the left and there are no houses.
 */
public class ChartView extends View {
    private static final int ACCENT = Color.rgb(0x9C, 0x6A, 0xDE);
    /** Element colors for the sign band: fire, earth, air, water. */
    private static final int[] ELEMENT = {
            Color.rgb(0xE0, 0x5A, 0x47), Color.rgb(0x5B, 0xA8, 0x5B),
            Color.rgb(0xD9, 0xB3, 0x3C), Color.rgb(0x3F, 0x8E, 0xE8)};

    private double[] natal;          // 13 points (Sun..Node, ASC, MC), may contain NaN; null = no birth data
    private boolean[] natalRetro;
    private int dispositor = -1;     // natal final dispositor, drawn in soft gold; -1 none
    private int gold;

    /** Marks the natal final dispositor (Western mode), or -1 for none. */
    public void setDispositor(int body, int color) { dispositor = body; gold = color; invalidate(); }
    private double[] cusps;          // 12 house cusps, or null
    private double[] sky;            // positions now (Sun..Node)
    private boolean[] skyRetro;
    private List<TransitEngine.Transit> aspects = new ArrayList<>();
    private int fg = Color.WHITE;

    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect bounds = new Rect();

    private float cx, cy;
    private double rot;              // longitude placed at 9 o'clock

    public ChartView(Context c) {
        super(c);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        text.setTextAlign(Paint.Align.CENTER);
    }

    public void setForeground(int color) { fg = color; invalidate(); }

    private int decans = Ephemeris.DECANS_OFF;
    public void setDecans(int system) { decans = system; invalidate(); }

    public void setData(double[] natal, boolean[] natalRetro, double[] cusps,
                        double[] sky, boolean[] skyRetro, List<TransitEngine.Transit> aspects) {
        this.natal = natal;
        this.natalRetro = natalRetro;
        this.cusps = cusps;
        this.sky = sky;
        this.skyRetro = skyRetro;
        this.aspects = aspects != null ? aspects : new ArrayList<>();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(w, w);
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private static int alpha(int color, int a) {
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color));
    }

    private float px(double lon, float r) {
        double th = Math.toRadians(180 + (lon - rot));
        return (float) (cx + r * Math.cos(th));
    }

    private float py(double lon, float r) {
        double th = Math.toRadians(180 + (lon - rot));
        return (float) (cy - r * Math.sin(th));
    }

    private void drawText(Canvas cv, String s, float x, float y) {
        text.getTextBounds(s, 0, s.length(), bounds);
        cv.drawText(s, x, y - bounds.exactCenterY(), text);
    }

    /** Spreads glyph positions apart so neighbors are at least minSep degrees apart. */
    private static double[] spread(double[] lons, boolean[] use, double minSep) {
        double[] out = lons.clone();
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < lons.length; i++) if (use[i] && !Double.isNaN(lons[i])) idx.add(i);
        if (idx.size() < 2) return out;
        for (int pass = 0; pass < 40; pass++) {
            idx.sort(Comparator.comparingDouble(i -> ((out[i] % 360) + 360) % 360));
            boolean moved = false;
            for (int k = 0; k < idx.size(); k++) {
                int a = idx.get(k), b = idx.get((k + 1) % idx.size());
                double gap = ((out[b] - out[a]) % 360 + 360) % 360;
                if (gap < minSep) {
                    double push = (minSep - gap) / 2 + 0.01;
                    out[a] -= push;
                    out[b] += push;
                    moved = true;
                }
            }
            if (!moved) break;
        }
        return out;
    }

    /** Bodies drawn on each ring: Sun..Node, the South Node (Vedic aspects) and Chiron (Ascendant/Midheaven are house lines). */
    private static final int[] BODIES = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, Ephemeris.KETU, Ephemeris.CHIRON};

    private void drawPlanets(Canvas cv, double[] lons, boolean[] retro, float rEdge,
                             float rGlyph, float glyphSize, int color, boolean tickOutward, int goldBody) {
        boolean[] use = new boolean[lons.length];
        for (int i : BODIES) if (i < lons.length) use[i] = !Double.isNaN(lons[i]);
        double[] shown = spread(lons, use, 9.5);
        for (int i : BODIES) {
            if (i >= lons.length || !use[i]) continue;
            // true position: a short tick on the ring edge, and a faint leader to the glyph
            float tick = dp(5) * (tickOutward ? 1 : -1);
            line.setColor(color);
            line.setStrokeWidth(dp(1.5f));
            cv.drawLine(px(lons[i], rEdge), py(lons[i], rEdge),
                    px(lons[i], rEdge + tick), py(lons[i], rEdge + tick), line);
            line.setColor(alpha(color, 0x60));
            line.setStrokeWidth(dp(0.8f));
            float rLead = rEdge + tick;
            float rNear = rGlyph + (tickOutward ? -glyphSize * 0.55f : glyphSize * 0.55f);
            cv.drawLine(px(lons[i], rLead), py(lons[i], rLead), px(shown[i], rNear), py(shown[i], rNear), line);

            text.setColor(i == goldBody ? gold : color);
            text.setTextSize(glyphSize);
            float gx = px(shown[i], rGlyph), gy = py(shown[i], rGlyph);
            drawText(cv, Ephemeris.GLYPHS[i], gx, gy);
            if (retro != null && i < retro.length && retro[i]) {
                text.setTextSize(glyphSize * 0.42f);
                drawText(cv, TransitEngine.RETRO, gx + glyphSize * 0.55f, gy + glyphSize * 0.42f);
            }
        }
    }

    @Override
    protected void onDraw(Canvas cv) {
        if (sky == null) return;
        float size = Math.min(getWidth(), getHeight());
        cx = getWidth() / 2f;
        cy = getHeight() / 2f;
        float R = size / 2f - dp(4);
        float rOuter = R;
        if (decans != Ephemeris.DECANS_OFF) R *= 0.91f;   // leave an outer band for the decans
        float rSign = R * 0.86f;     // inner edge of the sign band
        float rTrans = R * 0.69f;    // inner edge of the transit ring
        float rNatal = R * 0.50f;    // inner edge of the natal ring
        float rHouse = R * 0.42f;    // inner edge of the house-number ring / aspect circle
        // Ascendant on the left when known (for Whole Sign, cusp 1 is the sign start, not the ASC)
        rot = natal != null && !Double.isNaN(natal[Ephemeris.ASC]) ? natal[Ephemeris.ASC] : 0;
        int dim = alpha(fg, 0x50);

        // Rings
        line.setStrokeWidth(dp(1));
        line.setColor(dim);
        for (float r : new float[]{R, rSign, rTrans, rNatal, rHouse}) cv.drawCircle(cx, cy, r, line);

        // Decan band: 36 segments, each labeled with its ruling planet
        if (decans != Ephemeris.DECANS_OFF) {
            cv.drawCircle(cx, cy, rOuter, line);
            float rMid = (R + rOuter) / 2;
            for (int k = 0; k < 36; k++) {
                double a = k * 10;
                line.setColor(k % 3 == 0 ? dim : alpha(fg, 0x30));
                cv.drawLine(px(a, R), py(a, R), px(a, rOuter), py(a, rOuter), line);
                int ruler = Ephemeris.decanRuler(a + 5, decans);
                if (ruler < 0) continue;
                text.setColor(alpha(fg, 0xB0));
                text.setTextSize((rOuter - R) * 0.66f);
                drawText(cv, Ephemeris.GLYPHS[ruler], px(a + 5, rMid), py(a + 5, rMid));
            }
            line.setColor(dim);
        }

        // Sign band: boundaries, 5° ticks, glyphs in element colors
        for (int s = 0; s < 12; s++) {
            double a = s * 30;
            line.setColor(dim);
            cv.drawLine(px(a, rSign), py(a, rSign), px(a, R), py(a, R), line);
            text.setColor(ELEMENT[s % 4]);
            text.setTextSize((R - rSign) * 0.62f);
            drawText(cv, Ephemeris.SIGN_GLYPHS[s], px(a + 15, (R + rSign) / 2), py(a + 15, (R + rSign) / 2));
        }
        for (int d = 0; d < 360; d += 5) {
            if (d % 30 == 0) continue;
            float len = d % 10 == 0 ? R * 0.03f : R * 0.015f;
            cv.drawLine(px(d, rSign), py(d, rSign), px(d, rSign - len), py(d, rSign - len), line);
        }

        // Houses: cusp lines across both planet rings, angles thicker, numbers in the inner band
        if (cusps != null) {
            for (int i = 0; i < 12; i++) {
                boolean angle = i % 3 == 0;
                line.setColor(angle ? alpha(fg, 0xB0) : dim);
                line.setStrokeWidth(angle ? dp(2) : dp(1));
                cv.drawLine(px(cusps[i], rHouse), py(cusps[i], rHouse), px(cusps[i], rSign), py(cusps[i], rSign), line);
                double next = cusps[(i + 1) % 12];
                double span = ((next - cusps[i]) % 360 + 360) % 360;
                double mid = cusps[i] + span / 2;
                text.setColor(alpha(fg, 0x90));
                text.setTextSize((rNatal - rHouse) * 0.55f);
                drawText(cv, String.valueOf(i + 1), px(mid, (rNatal + rHouse) / 2), py(mid, (rNatal + rHouse) / 2));
            }
        }

        // Transit-to-natal aspect lines inside the inner circle
        float rA = rHouse;
        for (TransitEngine.Transit t : aspects) {
            if (t.sky) continue;
            int color = Notifier.aspectColor(t.aspect);
            float x1 = px(t.transitLon, rA), y1 = py(t.transitLon, rA);
            float x2 = px(t.otherLon, rA), y2 = py(t.otherLon, rA);
            line.setColor(alpha(color, 0xD0));
            line.setStrokeWidth(dp(1.6f));
            if (t.aspect == 0) {
                line.setStyle(Paint.Style.FILL);
                cv.drawCircle(x1, y1, dp(3.5f), line);
                line.setStyle(Paint.Style.STROKE);
            } else {
                cv.drawLine(x1, y1, x2, y2, line);
            }
        }

        // Planets: natal on the inner ring (Sun..Node), transits on the outer ring
        if (natal != null) {
            drawPlanets(cv, natal, natalRetro, rNatal, (rTrans + rNatal) / 2,
                    (rTrans - rNatal) * 0.48f, fg, true, dispositor);
        }
        drawPlanets(cv, sky, skyRetro, rTrans, (rSign + rTrans) / 2,
                (rSign - rTrans) * 0.48f, ACCENT, true, -1);
    }
}
