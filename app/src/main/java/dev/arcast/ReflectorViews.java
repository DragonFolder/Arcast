package dev.arcast;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * A Reflector's Moon cycle on screen: the ring of 28 days (longer, brighter tick = more of your centers
 * the Moon defines that day, gold = today), the 2×2 widget that takes HD Sky's place for Reflectors,
 * the card at the top of the Transits tab with "Start a decision", and the 28-day calendar.
 */
final class ReflectorViews {
    private ReflectorViews() {}

    private static final int OFF = 0x40FFFFFF;

    /** The ring alone, a square bitmap. */
    static Bitmap ring(Reflector.Cycle y, int px, int lilac, int gold) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        float cx = px / 2f, r = px / 2f - px * 0.03f;
        float w = Math.max(2f, px * 0.028f);
        for (int d = 0; d < Reflector.DAYS; d++) {
            int k2 = y.count[d];
            float f = y.max == 0 ? 0 : k2 / (float) y.max;
            float len = px * (0.045f + 0.075f * f);
            int color;
            if (d == y.today) color = gold;
            else if (k2 == 0) color = OFF;
            else color = (Math.round(0x70 + 0x8F * f) << 24) | (lilac & 0xFFFFFF);
            p.setColor(color);
            p.setStrokeWidth(d == y.today ? w * 1.3f : w);
            double a = Math.toRadians(360.0 * d / Reflector.DAYS - 90);
            float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
            k.drawLine(cx + cos * r, cx + sin * r, cx + cos * (r - len), cx + sin * (r - len), p);
        }
        return b;
    }

    /** "Sacral · Throat" now, and how long the Moon stays in its gate. */
    static boolean[] nowCenters(HdViews.Today t) {
        return Reflector.moonCenters(t.chart, t.sky.gate[HumanDesign.MOON]);
    }

    /** The bottom line: the decision's day, or the cycle's. */
    static String bottom(HdViews.Today t) {
        Reflector.Cycle y = t.cycle;
        int day = y.today + 1;
        if (t.decisionEnd > 0) return "Decision · day " + day + " of " + Reflector.DAYS;
        if (t.decisionDoneAt > 0) return "Decision cycle complete";
        return "Day " + day + " of the Moon cycle";
    }

    // ---------- the 2×2 widget ----------

    static RemoteViews widget(Context c, HdViews.Today t, PendingIntent open) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_hd_ring);
        v.setOnClickPendingIntent(R.id.hr_root, open);
        int lilac = c.getColor(R.color.widget_accent), gold = c.getColor(R.color.widget_gold);
        Reflector.Cycle y = t.cycle;
        int px = Math.round(118 * c.getResources().getDisplayMetrics().density);
        v.setImageViewBitmap(R.id.hr_ring, ring(y, px, lilac, gold));
        v.setContentDescription(R.id.hr_ring, ringText(y));
        HumanDesign.Now n = t.sky;
        v.setTextViewText(R.id.hr_moon, "☽ " + HdViews.gl(n, HumanDesign.MOON));
        boolean[] cen = nowCenters(t);
        int k = Reflector.count(cen);
        v.setTextViewText(R.id.hr_centers, k == 0 ? "nothing defined" : Reflector.names(cen));
        v.setTextViewTextSize(R.id.hr_centers, TypedValue.COMPLEX_UNIT_SP, k <= 2 ? 10 : k == 3 ? 9 : 8);
        v.setTextColor(R.id.hr_centers, k == 0 ? c.getColor(R.color.widget_text_dim) : c.getColor(R.color.widget_text));
        v.setTextViewText(R.id.hr_till, HdViews.till(c, t.now, n.moonEnd));
        v.setTextViewText(R.id.hr_word, y.today >= 0 ? Reflector.steadiness(y, y.today) : "");
        v.setTextViewText(R.id.hr_bottom, bottom(t));
        boolean pill = t.decisionEnd > 0 || t.decisionDoneAt > 0;
        v.setInt(R.id.hr_bottom, "setBackgroundResource", pill ? R.drawable.pill_gold : 0);
        v.setTextColor(R.id.hr_bottom, pill ? gold : c.getColor(R.color.widget_text_dim));
        return v;
    }

    static String ringText(Reflector.Cycle y) {
        return "Moon cycle, day " + (y.today + 1) + " of " + Reflector.DAYS + ". "
                + (y.today >= 0 ? Reflector.steadiness(y, y.today) : "");
    }

    // ---------- the Transits tab card ----------

    /** The ring with today's Moon in the middle, what you may feel, your Authority, and the decision button. */
    static void card(Ui ui, LinearLayout box, HdViews.Today t, Settings s, Runnable redraw) {
        Context c = ui.a;
        Reflector.Cycle y = t.cycle;
        if (y == null) return;
        int lilac = c.getColor(R.color.widget_accent), gold = c.getColor(R.color.widget_gold);
        LinearLayout card = Brief.card(c);
        FrameLayout frame = new FrameLayout(c);
        int size = ui.dp(200);
        ImageView img = new ImageView(c);
        img.setImageBitmap(ring(y, size, lilac, gold));
        img.setContentDescription(ringText(y));
        frame.addView(img, new FrameLayout.LayoutParams(size, size, Gravity.CENTER));
        LinearLayout mid = ui.column();
        mid.setGravity(Gravity.CENTER);
        HumanDesign.Now n = t.sky;
        boolean[] cen = nowCenters(t);
        TextView moon = Brief.text(c, "☽ " + HdViews.gl(n, HumanDesign.MOON), 24, lilac, true);
        moon.setGravity(Gravity.CENTER);
        mid.addView(moon);
        TextView names = Brief.text(c, Reflector.count(cen) == 0 ? "nothing defined" : Reflector.names(cen), 14,
                Brief.TEXT, false);
        names.setGravity(Gravity.CENTER);
        mid.addView(names);
        TextView till = Brief.text(c, HdViews.till(c, t.now, n.moonEnd), 12, Brief.DIM, false);
        till.setGravity(Gravity.CENTER);
        mid.addView(till);
        TextView word = Brief.text(c, y.today >= 0 ? Reflector.steadiness(y, y.today) : "", 12, Brief.DIM, false);
        word.setGravity(Gravity.CENTER);
        mid.addView(word);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(size - ui.dp(70), FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER);
        frame.addView(mid, mp);
        card.addView(frame, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, size + ui.dp(8)));

        TextView day = Brief.text(c, bottom(t), 13, t.decisionEnd > 0 || t.decisionDoneAt > 0 ? gold : Brief.DIM, true);
        day.setGravity(Gravity.CENTER);
        card.addView(day);

        String today = "Today the Moon in " + HdViews.gl(n, HumanDesign.MOON)
                + (Reflector.count(cen) == 0 ? " defines none of your centers. "
                : " defines " + Reflector.names(cen).replace(" · ", " and ") + " for you. ")
                + Reflector.feel(cen);
        TextView feel = Brief.text(c, today, 15, Brief.TEXT, false);
        feel.setPadding(0, ui.dp(12), 0, 0);
        card.addView(feel);
        TextView auth = Brief.text(c, "Your Authority: " + HumanDesign.authorityExplain(t.chart.authority), 13,
                Brief.DIM, false);
        auth.setPadding(0, ui.dp(10), 0, 0);
        card.addView(auth);

        LinearLayout buttons = Brief.row(c);
        buttons.setPadding(0, ui.dp(12), 0, 0);
        if (t.decisionEnd > 0) {
            TextView ends = Brief.text(c, "Your decision cycle ends " + HdViews.till(c, t.now, t.decisionEnd)
                    .replaceFirst("^till ", ""), 13, Brief.DIM, false);
            buttons.addView(ends, Brief.weight1());
            TextView stop = Brief.text(c, "Stop", 15, Brief.DIM, true);
            stop.setPadding(ui.dp(12), ui.dp(8), 0, ui.dp(8));
            stop.setContentDescription("Stop the decision cycle");
            stop.setOnClickListener(v -> setDecision(ui.a, s, 0, redraw));
            buttons.addView(stop);
        } else {
            TextView start = Brief.text(c, (t.decisionDoneAt > 0 ? "Start another decision" : "Start a decision") + " ›",
                    15, gold, true);
            start.setPadding(0, ui.dp(8), 0, ui.dp(8));
            start.setOnClickListener(v -> setDecision(ui.a, s, System.currentTimeMillis(), redraw));
            buttons.addView(start);
        }
        card.addView(buttons);
        if (t.decisionEnd <= 0) {
            TextView how = Brief.text(c, "Starting one counts a full Moon cycle from now, and Arcast tells you when it's "
                    + "complete.", 12, Brief.DIM, false);
            card.addView(how);
        }
        box.addView(card);
    }

    private static void setDecision(MainActivity a, Settings s, long start, Runnable redraw) {
        s.hdDecisionStart = start;
        Settings saved = Settings.load(a);
        saved.hdDecisionStart = start;
        saved.save(a);
        Context app = a.getApplicationContext();
        new Thread(() -> {
            try {
                TransitJobService.runCheck(app);
            } catch (RuntimeException e) {
                android.util.Log.e("ReflectorViews", "refresh failed", e);
            }
        }).start();
        redraw.run();
    }

    // ---------- the 28-day calendar (Upcoming) ----------

    /** Four weeks of the cycle: each day's number, date and a bar for how many centers the Moon defines. */
    static void calendar(Ui ui, LinearLayout box, HdViews.Today t) {
        Context c = ui.a;
        Reflector.Cycle y = t.cycle;
        if (y == null) return;
        int lilac = c.getColor(R.color.widget_accent), gold = c.getColor(R.color.widget_gold);
        SimpleDateFormat md = new SimpleDateFormat("MMM d", Locale.getDefault());
        TextView head = Brief.text(c, (t.decisionEnd > 0 ? "Your decision cycle, " : "This Moon cycle, ")
                + md.format(new Date(y.start)) + " – " + md.format(new Date(y.end)), 15, Brief.TEXT, true);
        head.setGravity(Gravity.CENTER);
        head.setPadding(0, ui.dp(10), 0, ui.dp(2));
        box.addView(head);
        TextView key = Brief.text(c, "Taller bar: more of your centers the Moon defines. Gold: today.", 12, Brief.DIM,
                false);
        key.setGravity(Gravity.CENTER);
        key.setPadding(0, 0, 0, ui.dp(8));
        box.addView(key);
        TextView detail = Brief.text(c, "", 14, Brief.TEXT, false);
        detail.setPadding(ui.dp(4), ui.dp(10), ui.dp(4), 0);
        TextView[] cells = new TextView[Reflector.DAYS];
        int sel = y.today >= 0 ? y.today : 0;
        for (int w = 0; w < 4; w++) {
            LinearLayout row = ui.row();
            for (int i = 0; i < 7; i++) {
                int d = w * 7 + i;
                LinearLayout cell = ui.column();
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                cell.setPadding(ui.dp(2), ui.dp(4), ui.dp(2), ui.dp(4));
                TextView num = Brief.text(c, String.valueOf(d + 1), 13, d == y.today ? gold : Brief.TEXT, d == y.today);
                num.setGravity(Gravity.CENTER);
                cell.addView(num);
                TextView date = Brief.text(c, md.format(new Date(y.dayStart(d))), 9, Brief.FAINT, false);
                date.setGravity(Gravity.CENTER);
                date.setSingleLine(true);
                cell.addView(date);
                View bar = new View(c);
                float f = y.max == 0 ? 0 : y.count[d] / (float) y.max;
                int h = ui.dp(3) + Math.round(ui.dp(18) * f);
                GradientDrawable g = new GradientDrawable();
                g.setCornerRadius(ui.dp(2));
                g.setColor(d == y.today ? gold : y.count[d] == 0 ? OFF
                        : (Math.round(0x70 + 0x8F * f) << 24) | (lilac & 0xFFFFFF));
                bar.setBackground(g);
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ui.dp(14), h);
                bp.topMargin = ui.dp(3) + ui.dp(18) - (h - ui.dp(3));
                cell.addView(bar, bp);
                cell.setContentDescription("Day " + (d + 1) + ", " + md.format(new Date(y.dayStart(d))) + ", "
                        + (y.count[d] == 0 ? "no centers defined" : y.count[d] + " centers defined"));
                final int day = d;
                cell.setOnClickListener(v -> {
                    detail.setText(dayText(c, y, day));
                    for (int j = 0; j < cells.length; j++) {
                        cells[j].setBackground(j == day ? Brief.rounded(0x33C3A2F2, ui.dp(6)) : null);
                    }
                });
                cells[d] = num;
                row.addView(cell, ui.weight1());
            }
            box.addView(row);
        }
        detail.setText(dayText(c, y, sel));
        cells[sel].setBackground(Brief.rounded(0x33C3A2F2, ui.dp(6)));
        box.addView(detail);
    }

    private static CharSequence dayText(Context c, Reflector.Cycle y, int d) {
        SimpleDateFormat f = new SimpleDateFormat("EEE MMM d", Locale.getDefault());
        String when = "Day " + (d + 1) + " · " + f.format(new Date(y.dayStart(d))) + " " + VedicViews.clock(c, y.dayStart(d))
                + " to " + f.format(new Date(y.dayEnd(d))) + " " + VedicViews.clock(c, y.dayEnd(d));
        String what = y.count[d] == 0 ? "The Moon defines none of your centers: a " + Reflector.steadiness(y, d) + "."
                : "The Moon defines " + Reflector.names(y.centers[d]).replace(" · ", ", ") + " at some point: a "
                + Reflector.steadiness(y, d) + ". " + Reflector.feel(y.centers[d]);
        return when + "\n" + what;
    }
}
