package dev.arcast;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * What Destiny Matrix mode shows in the app (AidaKaze only): today's arcana and whether it lands on one of
 * your points (Transits), your whole matrix drawn with every point listed (Chart), and the next 30 days'
 * arcana with your hits in gold (Upcoming).
 */
final class DmViews {
    private DmViews() {}

    static final int GOLD = BaziViews.GOLD;

    static final class Today {
        long now;
        Settings s;
        LocalDate date;
        int arcana;                       // today's
        DestinyMatrix.Matrix m;           // null without a birth date
        int yearArcana, hit = -1;         // hit: the DestinyText.POINT index today lands on
        int[] points;
        double age;
    }

    static LocalDate date(long now) { return java.time.Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate(); }

    static Today compute(Settings s, long now) {
        Today t = new Today();
        t.now = now;
        t.s = s;
        t.date = date(now);
        t.arcana = DestinyMatrix.today(t.date);
        if (s.hasBirth()) {
            t.m = DestinyMatrix.of(s.year, s.month, s.day);
            t.age = DestinyMatrix.age(LocalDate.of(s.year, s.month, s.day), t.date);
            t.yearArcana = DestinyMatrix.yearArcana(t.m, t.age);
            t.points = DestinyMatrix.points(t.m, t.yearArcana);
            t.hit = DestinyMatrix.hit(t.arcana, t.points);
        }
        return t;
    }

    static long nextMidnight(long now) {
        return date(now).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /** "Lands on your Comfort zone (13)", or null. */
    static String strip(Today t) {
        return t.hit < 0 ? null : "Lands on your " + DestinyText.POINT[t.hit].toLowerCase(Locale.ROOT) + " (" + t.arcana + ")";
    }

    private static View head(Context c, String label, String right) {
        LinearLayout r = Brief.row(c);
        r.setPadding(0, Brief.dp(c, 4), 0, 0);
        r.addView(Brief.label(c, label), Brief.weight1());
        if (right != null && !right.isEmpty()) r.addView(Brief.text(c, right, 11, Brief.DIM, false));
        return r;
    }

    private static TextView arcanaLine(Context c, int n, float sp, int color) {
        TextView v = Brief.text(c, DestinyMatrix.card(n), sp, color, true);
        v.setOnClickListener(x -> WidgetTerms.show((android.app.Activity) c, "arc:" + n));
        return v;
    }

    private static TextView none(Ui ui) {
        TextView v = ui.text("Set your birth date in Settings to see your matrix.", 15);
        v.setAlpha(0.8f);
        v.setPadding(0, ui.dp(12), 0, 0);
        return v;
    }

    // ---------- Transits tab ----------

    static void today(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        LinearLayout card = Brief.card(c);
        card.addView(head(c, "Today's arcana", t.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))));
        card.addView(arcanaLine(c, t.arcana, 22, Brief.LILAC));
        card.addView(Brief.text(c, DestinyText.SHORT[t.arcana], 14, Brief.DIM, false));
        card.addView(Brief.text(c, DestinyText.LONG[t.arcana], 14, Brief.TEXT, false));
        String strip = strip(t);
        if (strip != null) {
            TextView st = Brief.text(c, "◎ " + strip, 13, GOLD, true);
            st.setPadding(0, Brief.dp(c, 8), 0, 0);
            card.addView(st);
        }
        box.addView(card);
        if (t.m == null) { box.addView(none(ui)); return; }
        LinearLayout pts = Brief.card(c);
        pts.addView(head(c, "Your key points", null));
        for (int i = 0; i < t.points.length; i++) {
            int n = t.points[i];
            String label = i == 5 ? "Year (age " + (int) Math.floor(t.age) + ")" : DestinyText.POINT[i];
            TextView v = Brief.text(c, label + "  " + DestinyMatrix.card(n), 14, i == t.hit ? GOLD : Brief.TEXT, i == t.hit);
            v.setPadding(0, Brief.dp(c, 3), 0, Brief.dp(c, 3));
            final int p = i;
            v.setOnClickListener(x -> WidgetTerms.show(ui.a, "dmpoint:" + p));
            pts.addView(v);
        }
        box.addView(pts);
        LinearLayout tip = Brief.card(c);
        tip.addView(head(c, "Advice", null));
        tip.addView(Brief.text(c, DestinyText.TIP[t.arcana], 15, Brief.TEXT, false));
        box.addView(tip);
    }

    // ---------- Chart tab ----------

    static void chart(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (t.m == null) { box.addView(none(ui)); return; }
        DestinyMatrix.Matrix m = t.m;
        ImageView img = new ImageView(c);
        int px = Brief.dp(c, 300);
        try {
            img.setImageBitmap(draw(c, m, px));
            img.setContentDescription("Your Destiny Matrix");
            box.addView(img, new LinearLayout.LayoutParams(px, px));
        } catch (RuntimeException e) {
            android.util.Log.e("DmViews", "matrix drawing failed", e);
        }
        LinearLayout main = Brief.card(c);
        main.addView(head(c, "Main points", null));
        int[] v = {m.a, m.b, m.c, m.d, m.e};
        for (int i = 0; i < 5; i++) row(ui, main, DestinyText.POINT[i] + " · " + "ABCDE".charAt(i), v[i], "dmpoint:" + i);
        box.addView(main);
        LinearLayout anc = Brief.card(c);
        anc.addView(head(c, "Ancestral square", "the corners"));
        row(ui, anc, "F · top-left (A+B)", m.f, null);
        row(ui, anc, "G · top-right (B+C)", m.g, null);
        row(ui, anc, "H · bottom-right (C+D)", m.h, null);
        row(ui, anc, "I · bottom-left (D+A)", m.i, null);
        box.addView(anc);
        LinearLayout pur = Brief.card(c);
        pur.addView(head(c, "Purposes", null));
        row(ui, pur, "Sky (B+D)", m.sky, null);
        row(ui, pur, "Earth (A+C)", m.earth, null);
        row(ui, pur, "Personal purpose", m.personal, null);
        row(ui, pur, "Male line (F+H)", m.male, null);
        row(ui, pur, "Female line (G+I)", m.female, null);
        row(ui, pur, "Social purpose", m.social, null);
        row(ui, pur, "Spiritual purpose", m.spiritual, null);
        box.addView(pur);
        LinearLayout yr = Brief.card(c);
        yr.addView(head(c, "This year", "age " + (int) Math.floor(t.age)));
        row(ui, yr, "Year arcana", t.yearArcana, "dmpoint:5");
        box.addView(yr);
        TextView how = Brief.text(c, "Ladini-style matrix: every number is reduced to 1–22. The age line runs round "
                + "the outer points every 10 years, from A at birth.", 12, Brief.FAINT, false);
        how.setPadding(0, Brief.dp(c, 8), 0, 0);
        box.addView(how);
    }

    private static void row(Ui ui, LinearLayout card, String label, int n, String key) {
        Context c = ui.a;
        LinearLayout r = Brief.row(c);
        r.setPadding(0, Brief.dp(c, 4), 0, Brief.dp(c, 4));
        r.addView(Brief.text(c, label, 13, Brief.DIM, false), Brief.weight1());
        r.addView(Brief.text(c, DestinyMatrix.card(n), 14, Brief.TEXT, true));
        r.setOnClickListener(x -> WidgetTerms.show(ui.a, key != null ? key : "arc:" + n));
        card.addView(r);
    }

    /** The matrix as a picture: the diamond A–B–C–D, the square F–G–H–I, the center E, each with its number. */
    static Bitmap draw(Context c, DestinyMatrix.Matrix m, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        float cx = px / 2f, cy = px / 2f, R = px * 0.40f, q = R * 0.707f, dot = px * 0.065f;
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(2f, px * 0.006f));
        line.setColor(Color.argb(0x90, 0xC3, 0xA2, 0xF2));
        // the diamond and the square
        float[][] dia = {{cx - R, cy}, {cx, cy - R}, {cx + R, cy}, {cx, cy + R}};
        float[][] sq = {{cx - q, cy - q}, {cx + q, cy - q}, {cx + q, cy + q}, {cx - q, cy + q}};
        for (int i = 0; i < 4; i++) {
            k.drawLine(dia[i][0], dia[i][1], dia[(i + 1) % 4][0], dia[(i + 1) % 4][1], line);
            k.drawLine(sq[i][0], sq[i][1], sq[(i + 1) % 4][0], sq[(i + 1) % 4][1], line);
        }
        line.setColor(Color.argb(0x40, 0xFF, 0xFF, 0xFF));
        k.drawLine(cx - R, cy, cx + R, cy, line);
        k.drawLine(cx, cy - R, cx, cy + R, line);
        int[] dv = {m.a, m.b, m.c, m.d}, sv = {m.f, m.g, m.h, m.i};
        for (int i = 0; i < 4; i++) node(k, dia[i][0], dia[i][1], dot, dv[i], 0xFF3C2A66, Color.WHITE);
        for (int i = 0; i < 4; i++) node(k, sq[i][0], sq[i][1], dot * 0.85f, sv[i], 0xFF2A2250, 0xFFC3A2F2);
        node(k, cx, cy, dot * 1.15f, m.e, 0xFF5E4C26, GOLD);
        return b;
    }

    private static void node(Canvas k, float x, float y, float r, int n, int fill, int text) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(fill);
        k.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1.5f, r * 0.08f));
        p.setColor(text);
        k.drawCircle(x, y, r, p);
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(text);
        t.setTextAlign(Paint.Align.CENTER);
        t.setTextSize(r * 0.95f);
        t.setFakeBoldText(true);
        String s = String.valueOf(n);
        android.graphics.Rect bounds = new android.graphics.Rect();
        t.getTextBounds(s, 0, s.length(), bounds);
        k.drawText(s, x, y - bounds.exactCenterY(), t);
    }

    // ---------- Upcoming tab ----------

    static void upcoming(Ui ui, LinearLayout box, Settings s) {
        Context c = ui.a;
        box.removeAllViews();
        Today t = compute(s, System.currentTimeMillis());
        TextView h = Brief.label(c, "The next 30 days");
        h.setPadding(0, Brief.dp(c, 4), 0, Brief.dp(c, 4));
        box.addView(h);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault());
        for (int i = 0; i < 30; i++) {
            LocalDate d = t.date.plusDays(i);
            int a = DestinyMatrix.today(d);
            int hit = -1;
            if (t.m != null) {
                int year = DestinyMatrix.yearArcana(t.m, DestinyMatrix.age(LocalDate.of(s.year, s.month, s.day), d));
                hit = DestinyMatrix.hit(a, DestinyMatrix.points(t.m, year));
            }
            LinearLayout r = Brief.row(c);
            r.setPadding(0, Brief.dp(c, 6), 0, Brief.dp(c, 6));
            r.addView(Brief.text(c, i == 0 ? "Today" : f.format(d), 13, Brief.DIM, false),
                    new LinearLayout.LayoutParams(Brief.dp(c, 96), LinearLayout.LayoutParams.WRAP_CONTENT));
            r.addView(Brief.text(c, DestinyMatrix.card(a) + (hit >= 0 ? "  ◎ your " + DestinyText.POINT[hit] : ""),
                    14, hit >= 0 ? GOLD : Brief.TEXT, hit >= 0), Brief.weight1());
            final int n = a;
            r.setOnClickListener(v -> WidgetTerms.show(ui.a, "arc:" + n));
            box.addView(r);
        }
        if (t.m == null) box.addView(none(ui));
    }
}
