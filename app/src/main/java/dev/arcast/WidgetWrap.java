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
 */
final class WidgetWrap {
    private WidgetWrap() {}

    /** A line that may wrap: its view, the fewest lines it keeps, and the most it may take. */
    static final class Line {
        final int id, min, max;

        Line(int id, int min, int max) { this.id = id; this.min = min; this.max = Math.max(min, max); }
    }

    static Line line(int id, int min, int max) { return new Line(id, min, max); }

    /** The widget's size on the home screen in dp: portrait is the min width × the max height. */
    static int[] sizeDp(AppWidgetManager m, int widgetId) {
        Bundle o = m == null ? null : m.getAppWidgetOptions(widgetId);
        if (o == null) return new int[]{0, 0};
        return new int[]{o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0),
                o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)};
    }

    static RemoteViews fit(Context c, RemoteViews v, AppWidgetManager m, int widgetId, Line... lines) {
        int[] s = sizeDp(m, widgetId);
        return fit(c, v, s[0], s[1], lines);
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
