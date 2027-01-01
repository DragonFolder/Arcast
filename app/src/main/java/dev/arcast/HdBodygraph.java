package dev.arcast;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * The detailed bodygraph for the app's Human Design view (the widgets keep the small one in
 * {@link HdViews#bodygraph}). Drawn on a "Moonlit Paper" card, in the logo's colors: every one of the
 * 64 gates shows its number, and every channel shows as a faint gray track. Each half of a channel
 * belongs to the gate at its end, and takes that gate's color: navy when your natal chart activates
 * it, gold when today's transits do, navy and gold stripes when both do. Inactive gates stay a faint
 * gray. Defined centers are filled: lilac when your chart defines them, pale gold when only today's
 * sky does; open centers stay white.
 */
final class HdBodygraph {
    private HdBodygraph() {}

    /** A gate's state: not active, natal only, transit only, both. */
    static final int OFF = 0, NATAL = 1, TRANSIT = 2, BOTH = 3;

    // Moonlit Paper, from the logo: lilac-white paper, navy lines, lilac and gold. The gold lines are a
    // shade deeper than the logo's bullseye so they read on the lilac paper.
    static final int PAPER_TOP = 0xFFFBF8FF, PAPER_BOTTOM = 0xFFE4D8FF, NAVY = 0xFF1B1640, LILAC = 0xFFC3A2F2,
            GOLD = 0xFFE0A82E, GOLD_SOFT = 0xFFFFE7A0, OPEN = 0xFFFFFFFF, GRAY = 0x401B1640, GRAY_TEXT = 0x701B1640,
            PAPER_TEXT = 0xFFFBF8FF;

    /** The drawing's grid, in units; the picture keeps this shape. */
    static final float W = 300, H = 550;

    /** Where each gate's number sits (index = gate, 1–64), on the W × H grid. */
    static final float[][] GATE_POS = new float[65][];

    private static void at(float x, float y, int gate) { GATE_POS[gate] = new float[]{x, y}; }

    static {
        // 0.53: each center's gates sit on a grid (the same inset from every side), and the channels
        // between two centers line up, so the three from Head to Ajna, Ajna to Throat, Throat to G,
        // G to Sacral and Sacral to Root all run straight down, evenly spaced.
        // Head
        at(128, 58, 64); at(150, 58, 61); at(172, 58, 63);
        // Ajna
        at(128, 94, 47); at(150, 94, 24); at(172, 94, 4); at(134, 112, 17); at(166, 112, 11); at(150, 131, 43);
        // Throat
        at(134, 175, 62); at(150, 175, 23); at(166, 175, 56); at(119, 193, 16); at(119, 210, 20);
        at(181, 189, 35); at(181, 203, 12); at(181, 217, 45); at(133, 228, 31); at(150, 228, 8); at(167, 228, 33);
        // G Center
        at(150, 258, 1); at(133, 271, 7); at(167, 271, 13); at(116, 292, 10); at(184, 292, 25);
        at(133, 313, 15); at(167, 313, 46); at(150, 326, 2);
        // Heart
        at(224, 313, 21); at(208, 334, 51); at(224, 334, 26); at(240, 334, 40);
        // Sacral
        at(133, 377, 5); at(150, 377, 14); at(167, 377, 29); at(119, 400, 34); at(119, 418, 27); at(181, 418, 59);
        at(128, 430, 42); at(150, 430, 3); at(172, 430, 9);
        // Spleen
        at(22, 352, 48); at(36, 362, 57); at(52, 372, 44); at(68, 386, 50); at(52, 405, 32); at(36, 416, 28);
        at(22, 428, 18);
        // Solar Plexus
        at(278, 352, 36); at(264, 362, 22); at(248, 372, 37); at(232, 386, 6); at(248, 405, 49); at(264, 416, 55);
        at(278, 428, 30);
        // Root
        at(128, 479, 53); at(150, 479, 60); at(172, 479, 52); at(119, 496, 54); at(119, 512, 38); at(119, 528, 58);
        at(181, 496, 19); at(181, 512, 39); at(181, 528, 41);
    }

    /**
     * Bends for the channels that would otherwise run on top of each other (0.53). Gates 10, 20 and 34
     * sit almost in a line, so Awakening (10-20), Exploration (10-34) and Charisma (20-34) would share
     * one track. Charisma swings out to the left around the G Center's corner, and
     * Awakening and Exploration bow a little to the right along the G's edges, so the six channels of
     * 10, 20, 34 and 57 each show on their own. Each entry: the two gates, then the points it bends at.
     */
    static final float[][] BENDS = {
            {20, 34, 94, 305},
            {10, 34, 124, 350},
            {10, 20, 123, 250},
    };

    /** How round a bend is, in grid units. */
    static final float BEND_RADIUS = 30;

    /** A channel's track from gate a to gate b: the two gates, with any bends between. */
    static float[][] route(int a, int b) {
        for (float[] r : BENDS) {
            boolean fwd = r[0] == a && r[1] == b, back = r[0] == b && r[1] == a;
            if (!fwd && !back) continue;
            int n = (r.length - 2) / 2;
            float[][] out = new float[n + 2][];
            out[0] = GATE_POS[a];
            out[n + 1] = GATE_POS[b];
            for (int i = 0; i < n; i++) {
                int k = fwd ? i : n - 1 - i;
                out[i + 1] = new float[]{r[2 + 2 * k], r[3 + 2 * k]};
            }
            return out;
        }
        return new float[][]{GATE_POS[a], GATE_POS[b]};
    }

    /** The track as a path, with each bend rounded off. */
    static Path path(float[][] pts) {
        Path p = new Path();
        p.moveTo(pts[0][0], pts[0][1]);
        for (int i = 1; i < pts.length - 1; i++) {
            float[] a = pts[i - 1], b = pts[i], c = pts[i + 1];
            float l1 = (float) Math.hypot(a[0] - b[0], a[1] - b[1]), l2 = (float) Math.hypot(c[0] - b[0], c[1] - b[1]);
            float r = Math.min(BEND_RADIUS, Math.min(l1, l2) / 2);
            p.lineTo(b[0] + (a[0] - b[0]) * r / l1, b[1] + (a[1] - b[1]) * r / l1);
            p.quadTo(b[0], b[1], b[0] + (c[0] - b[0]) * r / l2, b[1] + (c[1] - b[1]) * r / l2);
        }
        float[] z = pts[pts.length - 1];
        p.lineTo(z[0], z[1]);
        return p;
    }

    /**
     * Each gate's state (index = gate): natal from your chart's gates, transit from today's sky. Either
     * may be null.
     */
    static int[] states(boolean[] natal, int[] skyGates) {
        int[] s = new int[65];
        if (natal != null) for (int g = 1; g <= 64 && g < natal.length; g++) if (natal[g]) s[g] |= NATAL;
        if (skyGates != null) for (int g : skyGates) if (g >= 1 && g <= 64) s[g] |= TRANSIT;
        return s;
    }

    /** Centers defined by your chart (natal) and by your chart with today's sky (all). */
    static boolean[][] centers(boolean[] natal, int[] skyGates) {
        boolean[] mine = new boolean[65], all = new boolean[65];
        int[] st = states(natal, skyGates);
        for (int g = 1; g <= 64; g++) {
            mine[g] = (st[g] & NATAL) != 0;
            all[g] = st[g] != OFF;
        }
        return new boolean[][]{HumanDesign.centers(HumanDesign.channels(mine)),
                HumanDesign.centers(HumanDesign.channels(all))};
    }

    /** A width for the picture: the screen's, less the page's margins, up to 420 dp. */
    static int widthFor(Ui ui) {
        int screen = ui.a.getResources().getDisplayMetrics().widthPixels;
        return Math.max(ui.dp(200), Math.min(screen - ui.dp(40), ui.dp(420)));
    }

    /** As an image for a page: fills the width it's given and keeps its shape. */
    static android.widget.ImageView view(Ui ui, HumanDesign.Chart chart, HumanDesign.Now sky) {
        android.widget.ImageView v = new android.widget.ImageView(ui.a);
        v.setImageBitmap(draw(chart, sky, widthFor(ui)));
        v.setAdjustViewBounds(true);
        v.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        v.setContentDescription(HdViews.bodygraphText(chart, sky));
        return v;
    }

    /** The picture, widthPx wide (its height follows the grid's shape). */
    static Bitmap draw(HumanDesign.Chart chart, HumanDesign.Now sky, int widthPx) {
        int w = Math.max(60, widthPx), h = Math.round(w * H / W);
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        float s = w / W;
        k.scale(s, s);

        boolean[] natal = chart != null ? chart.gates : null;
        int[] skyGates = sky != null ? sky.gate : null;
        int[] st = states(natal, skyGates);
        boolean[][] ce = centers(natal, skyGates);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // The paper
        p.setShader(new LinearGradient(0, 0, W, H, PAPER_TOP, PAPER_BOTTOM, Shader.TileMode.CLAMP));
        k.drawRoundRect(new RectF(0, 0, W, H), 14, 14, p);
        p.setShader(null);

        // Every channel as a faint track, then each active gate's half in its color
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(3.2f);
        p.setColor(GRAY);
        for (int[] ch : HumanDesign.CHANNELS) k.drawPath(path(route(ch[0], ch[1])), p);
        Paint stripe = new Paint(Paint.ANTI_ALIAS_FLAG);
        stripe.setStyle(Paint.Style.STROKE);
        stripe.setStrokeWidth(3.6f);
        stripe.setColor(GOLD);
        stripe.setPathEffect(new DashPathEffect(new float[]{4.5f, 4.5f}, 0));
        p.setStrokeWidth(3.6f);
        for (int[] ch : HumanDesign.CHANNELS) {
            for (int end = 0; end < 2; end++) {
                int g = ch[end];
                if (st[g] == OFF) continue;
                // The half of the track nearest this gate, bends and all
                PathMeasure pm = new PathMeasure(path(route(g, ch[1 - end])), false);
                Path half = new Path();
                pm.getSegment(0, pm.getLength() / 2, half, true);
                p.setColor(st[g] == TRANSIT ? GOLD : NAVY);
                k.drawPath(half, p);
                if (st[g] == BOTH) k.drawPath(half, stripe);
            }
        }

        // The centers, over the channels' ends
        for (int c = 0; c < 9; c++) {
            Path shape = shape(c);
            p.setStyle(Paint.Style.FILL);
            p.setColor(ce[0][c] ? LILAC : ce[1][c] ? GOLD_SOFT : OPEN);
            k.drawPath(shape, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.4f);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(NAVY);
            k.drawPath(shape, p);
        }

        // Every gate's number: a navy, gold or navy-ringed-in-gold disc when active, faint gray when not
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(7.6f);
        Paint.FontMetrics fm = t.getFontMetrics();
        float mid = -(fm.ascent + fm.descent) / 2;
        float r = 6.6f;
        for (int g = 1; g <= 64; g++) {
            float[] a = GATE_POS[g];
            int state = st[g];
            if (state != OFF) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(state == TRANSIT ? GOLD : NAVY);
                k.drawCircle(a[0], a[1], r, p);
                if (state == BOTH) {
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.6f);
                    p.setColor(GOLD);
                    k.drawCircle(a[0], a[1], r - 0.8f, p);
                }
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setColor(state == TRANSIT ? NAVY : PAPER_TEXT);
            } else {
                t.setTypeface(Typeface.DEFAULT);
                t.setColor(GRAY_TEXT);
            }
            k.drawText(String.valueOf(g), a[0], a[1] + mid, t);
        }
        return b;
    }

    /** Each center's outline on the grid. */
    private static Path shape(int c) {
        Path p = new Path();
        switch (c) {
            case HumanDesign.HEAD: tri(p, 150, 10, 190, 66, 110, 66); break;
            case HumanDesign.AJNA: tri(p, 110, 86, 190, 86, 150, 146); break;
            case HumanDesign.THROAT: p.addRoundRect(new RectF(110, 166, 190, 238), 4, 4, Path.Direction.CW); break;
            case HumanDesign.G:
                p.moveTo(150, 246); p.lineTo(196, 292); p.lineTo(150, 338); p.lineTo(104, 292); p.close();
                break;
            case HumanDesign.HEART: tri(p, 224, 296, 252, 342, 196, 342); break;
            case HumanDesign.SACRAL: p.addRoundRect(new RectF(110, 368, 190, 440), 4, 4, Path.Direction.CW); break;
            case HumanDesign.SPLEEN: tri(p, 10, 338, 94, 390, 10, 442); break;
            case HumanDesign.SOLAR: tri(p, 290, 338, 206, 390, 290, 442); break;
            default: p.addRoundRect(new RectF(110, 468, 190, 540), 4, 4, Path.Direction.CW); break;
        }
        return p;
    }

    private static void tri(Path p, float x1, float y1, float x2, float y2, float x3, float y3) {
        p.moveTo(x1, y1);
        p.lineTo(x2, y2);
        p.lineTo(x3, y3);
        p.close();
    }

    /** The key under the picture. */
    static String key(boolean withSky) {
        return withSky
                ? "Navy: your chart · gold: today's sky · navy and gold stripes: both · gray: not active. "
                  + "Lilac centers are yours, pale gold ones today's sky defines for you."
                : "Navy: active in your chart · gray: not active. Lilac centers are defined.";
    }
}
