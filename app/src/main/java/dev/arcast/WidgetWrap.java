package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Lets a widget's text wrap onto more lines while the widget has room, and cuts it off ("…") only
 * when it truly runs out. Each widget names the lines that may wrap, each with the fewest lines it
 * keeps (as its layout has it) and the most it may take. The widget is laid out here, at its real size
 * on the home screen, with every line at its most; while it's too tall, the line taking the most
 * lines gives one back (the lowest one first on a tie), until it fits or every line is at its fewest.
 *
 * A widget can also name rows it can do without, least useful first (0.53). Before any line gives a
 * line back and gets cut off, those rows are hidden one at a time, so the widget drops a row rather
 * than cutting words. Only once every such row is hidden do the lines start giving lines back.
 */
final class WidgetWrap {
    private WidgetWrap() {}

    /** A line that may wrap: its view, the fewest lines it keeps, and the most it may take. */
    static final class Line {
        final int id, min, max;

        Line(int id, int min, int max) { this.id = id; this.min = min; this.max = Math.max(min, max); }
    }

    static Line line(int id, int min, int max) { return new Line(id, min, max); }

    /** A little room kept back on each side when measuring (0.54.1), for launchers that inset widgets. */
    static final int SPARE_DP = 4;

    /**
     * The widget's size on the home screen in dp. 0.54.1: on Android 12 and later the launcher lists the
     * widget's exact sizes (one per orientation); the narrowest is portrait, and that one is used, since
     * some launchers (Samsung's among them) report a min width and max height larger than the widget
     * really is. Before Android 12: portrait is the min width × the max height. Either way a few dp are
     * kept back, so text measured to fit really fits.
     */
    static int[] sizeDp(AppWidgetManager m, int widgetId) {
        Bundle o = m == null ? null : m.getAppWidgetOptions(widgetId);
        if (o == null) return new int[]{0, 0};
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            java.util.ArrayList<android.util.SizeF> sizes =
                    o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            int[] p = portrait(sizes == null ? null : toPairs(sizes));
            if (p != null) { w = p[0]; h = p[1]; }
        }
        return spare(w, h);
    }

    private static float[][] toPairs(java.util.List<android.util.SizeF> sizes) {
        float[][] out = new float[sizes.size()][];
        for (int i = 0; i < sizes.size(); i++) out[i] = new float[]{sizes.get(i).getWidth(), sizes.get(i).getHeight()};
        return out;
    }

    /** Of the launcher's sizes (width, height in dp), the narrowest one, as whole dp; null with none. */
    static int[] portrait(float[][] sizes) {
        if (sizes == null) return null;
        float[] best = null;
        for (float[] s : sizes) if (s != null && s[0] > 0 && s[1] > 0 && (best == null || s[0] < best[0])) best = s;
        return best == null ? null : new int[]{(int) Math.floor(best[0]), (int) Math.floor(best[1])};
    }

    /** The size with SPARE_DP kept back from each; unknown (0) stays unknown. */
    static int[] spare(int w, int h) {
        return new int[]{w > 0 ? Math.max(1, w - SPARE_DP) : 0, h > 0 ? Math.max(1, h - SPARE_DP) : 0};
    }

    static RemoteViews fit(Context c, RemoteViews v, AppWidgetManager m, int widgetId, Line... lines) {
        int[] s = sizeDp(m, widgetId);
        return fit(c, v, s[0], s[1], lines);
    }

    /** As fit, with rows to hide (each a group of views, least useful first) before any words are cut. */
    static RemoteViews fit(Context c, RemoteViews v, AppWidgetManager m, int widgetId, int[][] drops, Line... lines) {
        int[] s = sizeDp(m, widgetId);
        return fit(c, v, s[0], s[1], drops, lines);
    }

    static RemoteViews fit(Context c, RemoteViews v, int widthDp, int heightDp, int[][] drops, Line... lines) {
        int[] n = new int[lines.length + 1];
        for (int i = 0; i < lines.length; i++) n[i] = lines[i].min;
        if (widthDp > 0 && heightDp > 0) {
            int[] got = onMain(() -> measure(c, v, widthDp, heightDp, drops, lines));
            if (got != null) n = got;
        }
        for (int i = 0; i < lines.length; i++) v.setInt(lines[i].id, "setMaxLines", n[i]);
        for (int d = 0; d < n[lines.length] && d < drops.length; d++) {
            for (int id : drops[d]) v.setViewVisibility(id, View.GONE);
        }
        return v;
    }

    /**
     * How many rows to hide and how many lines each line takes: with every line at its most, hide rows
     * one at a time until it fits; if it still doesn't with all of them hidden, lines give lines back.
     * The answer is the lines' counts with the number of rows to hide last.
     */
    static int[] chooseWithDrops(Line[] lines, int drops, java.util.function.BiPredicate<Integer, int[]> fits) {
        int[] most = new int[lines.length];
        for (int i = 0; i < lines.length; i++) most[i] = lines[i].max;
        int d = 0;
        while (d < drops && !fits.test(d, most)) d++;
        final int hidden = d;
        int[] n = hidden < drops ? most : choose(lines, x -> fits.test(hidden, x));
        int[] out = java.util.Arrays.copyOf(n, lines.length + 1);
        out[lines.length] = hidden;
        return out;
    }

    private static int[] measure(Context c, RemoteViews v, int widthDp, int heightDp, int[][] drops, Line[] lines) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.round(widthDp * d), h = Math.round((heightDp - 2) * d);   // 2 dp to spare
        FrameLayout frame = new FrameLayout(c);
        View root = v.apply(c, frame);
        TextView[] views = new TextView[lines.length];
        for (int i = 0; i < lines.length; i++) {
            View x = root.findViewById(lines[i].id);
            views[i] = x instanceof TextView ? (TextView) x : null;
        }
        View[][] rows = new View[drops.length][];
        int[][] was = new int[drops.length][];
        for (int r = 0; r < drops.length; r++) {
            rows[r] = new View[drops[r].length];
            was[r] = new int[drops[r].length];
            for (int k = 0; k < drops[r].length; k++) {
                rows[r][k] = root.findViewById(drops[r][k]);
                was[r][k] = rows[r][k] == null ? View.GONE : rows[r][k].getVisibility();
            }
        }
        return chooseWithDrops(lines, drops.length, (hide, n) -> {
            for (int r = 0; r < drops.length; r++) {
                for (int k = 0; k < rows[r].length; k++) {
                    if (rows[r][k] != null) rows[r][k].setVisibility(r < hide ? View.GONE : was[r][k]);
                }
            }
            for (int i = 0; i < lines.length; i++) if (views[i] != null) views[i].setMaxLines(n[i]);
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            return root.getMeasuredHeight() <= h;
        });
    }

    /**
     * Sets each line's most lines on v so the widget fits widthDp × heightDp. With the size unknown,
     * or if laying it out fails, the lines keep their fewest (as the layout has them).
     */
    static RemoteViews fit(Context c, RemoteViews v, int widthDp, int heightDp, Line... lines) {
        int[] n = new int[lines.length];
        for (int i = 0; i < lines.length; i++) n[i] = lines[i].min;
        if (widthDp > 0 && heightDp > 0) {
            int[] got = onMain(() -> measure(c, v, widthDp, heightDp, lines));
            if (got != null) n = got;
        }
        for (int i = 0; i < lines.length; i++) v.setInt(lines[i].id, "setMaxLines", n[i]);
        return v;
    }

    /** How many lines each takes: every one at its most, then one back at a time until it fits. */
    static int[] choose(Line[] lines, java.util.function.Predicate<int[]> fits) {
        int[] n = new int[lines.length];
        for (int i = 0; i < lines.length; i++) n[i] = lines[i].max;
        while (!fits.test(n)) {
            int pick = pickToShorten(lines, n);
            if (pick < 0) break;
            n[pick]--;
        }
        return n;
    }

    /** The line that gives a line back next: the one taking the most lines, the lowest on a tie; -1 if none can. */
    static int pickToShorten(Line[] lines, int[] n) {
        int pick = -1;
        for (int i = 0; i < lines.length; i++) {
            if (n[i] <= lines[i].min) continue;
            if (pick < 0 || n[i] >= n[pick]) pick = i;
        }
        return pick;
    }

    private static int[] measure(Context c, RemoteViews v, int widthDp, int heightDp, Line[] lines) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.round(widthDp * d), h = Math.round((heightDp - 2) * d);   // 2 dp to spare
        FrameLayout frame = new FrameLayout(c);
        View root = v.apply(c, frame);
        TextView[] views = new TextView[lines.length];
        for (int i = 0; i < lines.length; i++) {
            View x = root.findViewById(lines[i].id);
            views[i] = x instanceof TextView ? (TextView) x : null;
        }
        return choose(lines, n -> {
            for (int i = 0; i < lines.length; i++) if (views[i] != null) views[i].setMaxLines(n[i]);
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            return root.getMeasuredHeight() <= h;
        });
    }

    private interface Job { int[] run(); }

    /** Views are laid out on the main thread; the widget's own thread waits for it (briefly). */
    private static int[] onMain(Job job) {
        try {
            if (Looper.myLooper() == Looper.getMainLooper()) return job.run();
            final int[][] out = new int[1][];
            CountDownLatch done = new CountDownLatch(1);
            new Handler(Looper.getMainLooper()).post(() -> {
                try {
                    out[0] = job.run();
                } catch (RuntimeException e) {
                    android.util.Log.w("WidgetWrap", "couldn't lay out the widget", e);
                } finally {
                    done.countDown();
                }
            });
            return done.await(2, TimeUnit.SECONDS) ? out[0] : null;
        } catch (RuntimeException | InterruptedException e) {
            android.util.Log.w("WidgetWrap", "couldn't lay out the widget", e);
            return null;
        }
    }
}
