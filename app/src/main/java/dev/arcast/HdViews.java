package dev.arcast;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Human Design system shows: the bodygraph, today's Sun and Moon gates, the channels the
 * sky completes for you, the centers it lends you, and the Type tap view. Shared by the Transits
 * tab, the two HD widgets and the HD notifications.
 */
final class HdViews {
    private HdViews() {}

    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    /** Everything HD for one moment. */
    static final class Today {
        long now;
        HumanDesign.Chart chart;     // null without birth data
        HumanDesign.Now sky;
    }

    static Today compute(Settings s, long now, boolean withEnds) {
        Today t = new Today();
        t.now = now;
        if (s.hasBirth()) t.chart = HumanDesign.chart(s.birthUtcMillis);
        t.sky = HumanDesign.now(t.chart, now, withEnds);
        return t;
    }

    // ---------- words ----------

    /** "26.3" */
    static String gl(HumanDesign.Now n, int body) { return n.gate[body] + "." + n.line[body]; }

    /** "4 more days", or "till 3:10 PM" when it ends within the day. */
    static String sunLeft(Context c, long now, long end) {
        if (end <= 0) return "";
        long ms = end - now;
        if (ms < 20 * HOUR) return "till " + VedicViews.clock(c, end);
        long days = Math.max(1, Math.round(ms / (double) DAY));
        return days == 1 ? "1 more day" : days + " more days";
    }

    static String till(Context c, long now, long end) {
        if (end <= 0) return "";
        if (end - now < 20 * HOUR) return "till " + VedicViews.clock(c, end);
        if (end - now < 6 * DAY) return "till " + VedicViews.dayTime(c, end);
        return "till " + VedicViews.date(end);
    }

    // ---------- the bodygraph ----------

    // Center positions on a 100 × 170 grid, and their shapes
    private static final float[][] POS = {
            {50, 12}, {50, 37}, {50, 62}, {50, 90}, {71, 101}, {50, 129}, {13, 120}, {87, 120}, {50, 158}};
    private static final int TRI_UP = 0, TRI_DOWN = 1, SQUARE = 2, DIAMOND = 3, TRI_LEFT = 4, TRI_RIGHT = 5;
    private static final int[] SHAPE = {TRI_UP, TRI_DOWN, SQUARE, DIAMOND, TRI_UP, SQUARE, TRI_LEFT, TRI_RIGHT, SQUARE};
    private static final float[] SIZE = {16, 16, 15, 19, 12, 16, 15, 15, 15};

    /**
     * A small bodygraph: your defined centers filled in own, centers today's transits define for you
     * in transit, open centers as an outline; channels drawn as lines in the same colors.
     */
    static Bitmap bodygraph(HumanDesign.Chart chart, HumanDesign.Now sky, int heightPx, int own, int transit, int open) {
        int h = Math.max(20, heightPx), w = Math.max(12, Math.round(h * 100f / 170f));
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        float sx = w / 100f, sy = h / 170f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);

        boolean[] natalCh = chart != null ? chart.channels : new boolean[HumanDesign.CHANNELS.length];
        boolean[] natalCe = chart != null ? chart.centers : new boolean[9];
        boolean[] all = chart != null ? chart.gates.clone() : new boolean[65];
        if (sky != null) for (int g : sky.gate) all[g] = true;
        boolean[] allCh = HumanDesign.channels(all);
        boolean[] allCe = HumanDesign.centers(allCh);

        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * sx);
        boolean[][] drawn = new boolean[9][9];
        for (int pass = 0; pass < 2; pass++) {          // transit lines first, your own on top
            for (int i = 0; i < HumanDesign.CHANNELS.length; i++) {
                boolean mine = natalCh[i];
                if (!allCh[i] || (pass == 0) == mine) continue;
                int x = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[i][0]], y = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[i][1]];
                if (drawn[x][y] && !mine) continue;
                drawn[x][y] = drawn[y][x] = true;
                p.setColor(mine ? own : transit);
                k.drawLine(POS[x][0] * sx, POS[x][1] * sy, POS[y][0] * sx, POS[y][1] * sy, p);
            }
        }
        for (int c = 0; c < 9; c++) {
            Path path = shape(c, sx, sy);
            if (natalCe[c] || allCe[c]) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(natalCe[c] ? own : transit);
            } else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.4f * sx);
                p.setColor(open);
            }
            k.drawPath(path, p);
        }
        return b;
    }

    private static Path shape(int c, float sx, float sy) {
        float x = POS[c][0] * sx, y = POS[c][1] * sy, r = SIZE[c] / 2f;
        float rx = r * sx, ry = r * sy * 1.0f;
        float rr = Math.min(rx, ry * sx / sy);
        rx = rr;
        ry = rr;
        Path p = new Path();
        switch (SHAPE[c]) {
            case TRI_UP: p.moveTo(x, y - ry); p.lineTo(x + rx, y + ry); p.lineTo(x - rx, y + ry); break;
            case TRI_DOWN: p.moveTo(x - rx, y - ry); p.lineTo(x + rx, y - ry); p.lineTo(x, y + ry); break;
            case TRI_LEFT: p.moveTo(x - rx, y); p.lineTo(x + rx, y - ry); p.lineTo(x + rx, y + ry); break;
            case TRI_RIGHT: p.moveTo(x + rx, y); p.lineTo(x - rx, y - ry); p.lineTo(x - rx, y + ry); break;
            case DIAMOND: p.moveTo(x, y - ry); p.lineTo(x + rx, y); p.lineTo(x, y + ry); p.lineTo(x - rx, y); break;
            default: p.addRect(x - rx, y - ry, x + rx, y + ry, Path.Direction.CW); break;
        }
        p.close();
        return p;
    }

    // ---------- the Transits tab ----------

    static CharSequence themeLine(Context c, HumanDesign.Now n, long now) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        int at = b.length();
        b.append("☉ ").append(gl(n, HumanDesign.SUN));
        b.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_gold)), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" ").append(HumanDesign.gateName(n.gate[HumanDesign.SUN]));
        return b;
    }

    static CharSequence moonLine(Context c, HumanDesign.Now n) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        int at = b.length();
        b.append("☽ ").append(gl(n, HumanDesign.MOON));
        b.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_accent)), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(" ").append(HumanDesign.gateName(n.gate[HumanDesign.MOON]));
        return b;
    }

    /** Hits sorted soonest-ending first. */
    static List<HumanDesign.Hit> hitsByEnd(HumanDesign.Now n) {
        List<HumanDesign.Hit> l = new ArrayList<>(n.hits);
        l.sort((x, y) -> Long.compare(x.end <= 0 ? Long.MAX_VALUE : x.end, y.end <= 0 ? Long.MAX_VALUE : y.end));
        return l;
    }

    /** Fills the HD part of the Transits tab. */
    static void fill(Ui ui, LinearLayout box, Today t, Settings s) {
        Context c = ui.a;
        box.removeAllViews();
        HumanDesign.Now n = t.sky;
        ui.section(box, "Human Design today");
        box.addView(labelled(ui, "Theme", sunLeft(c, t.now, n.sunEnd), themeLine(c, n, t.now)));
        box.addView(labelled(ui, "Moon", till(c, t.now, n.moonEnd), moonLine(c, n)));

        if (t.chart == null) {
            TextView none = ui.text("Set your birth date and time in Settings to see your Type and the channels "
                    + "today's sky completes for you.", 15);
            none.setAlpha(0.8f);
            none.setPadding(0, ui.dp(8), 0, 0);
            box.addView(none);
            return;
        }
        HumanDesign.Chart ch = t.chart;
        LinearLayout top = ui.row();
        top.setPadding(0, ui.dp(10), 0, 0);
        ImageView graph = new ImageView(c);
        graph.setImageBitmap(bodygraph(ch, n, ui.dp(150), 0xFFFFFFFF, c.getColor(R.color.widget_accent), 0x99FFFFFF));
        graph.setContentDescription(bodygraphText(ch, n));
        top.addView(graph);
        LinearLayout you = ui.column();
        you.setPadding(ui.dp(16), 0, 0, 0);
        TextView type = ui.text(HumanDesign.TYPES[ch.type], 18);
        type.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        you.addView(type);
        TextView sub = ui.text(HumanDesign.AUTHORITIES[ch.authority] + " authority · " + ch.profile() + " profile", 13);
        sub.setAlpha(0.75f);
        you.addView(sub);
        TextView strat = ui.text("Strategy: " + HumanDesign.STRATEGIES[ch.type], 14);
        strat.setPadding(0, ui.dp(6), 0, 0);
        you.addView(strat);
        TextView more = ui.text("Tap for what it means", 13);
        more.setTextColor(Ui.ACCENT);
        more.setPadding(0, ui.dp(6), 0, 0);
        you.addView(more);
        TextView key = ui.text("White: yours · lilac: lent by today's sky · outline: open", 11);
        key.setAlpha(0.6f);
        key.setPadding(0, ui.dp(10), 0, 0);
        you.addView(key);
        top.addView(you, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.setOnClickListener(v -> typeSheet(ui.a, ch, s.detailedExplanations));
        box.addView(top);

        ui.section(box, "Channels today completes for you");
        List<HumanDesign.Hit> hits = hitsByEnd(n);
        if (hits.isEmpty()) {
            TextView none = ui.text("None right now: no transit sits in the other half of one of your hanging gates.", 14);
            none.setAlpha(0.75f);
            box.addView(none);
        }
        for (HumanDesign.Hit h : hits) box.addView(hitRow(ui, h, t.now, s));

        int[] order = HumanDesign.BORROW_ORDER;
        boolean any = false;
        for (int cen : order) {
            if (!n.borrowed[cen]) continue;
            if (!any) ui.section(box, "Borrowed today");
            any = true;
            LinearLayout r = ui.column();
            r.setPadding(0, ui.dp(4), 0, ui.dp(6));
            TextView pill = VedicViews.pill(c, HumanDesign.borrowedPill(cen), VedicViews.GREY);
            pill.setTextColor(c.getColor(R.color.widget_accent));
            pill.setBackgroundResource(R.drawable.pill_neutral);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            r.addView(pill, lp);
            TextView why = ui.text(HumanDesign.borrowedWhy(n, cen, ch.authority), 14);
            why.setAlpha(0.85f);
            why.setPadding(0, ui.dp(3), 0, 0);
            r.addView(why);
            box.addView(r);
        }
    }

    private static View labelled(Ui ui, String label, String right, CharSequence value) {
        LinearLayout col = ui.column();
        col.setPadding(0, ui.dp(6), 0, 0);
        LinearLayout head = ui.row();
        TextView l = ui.text(label.toUpperCase(java.util.Locale.ROOT), 11);
        l.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        l.setAlpha(0.65f);
        head.addView(l, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView r = ui.text(right, 12);
        r.setAlpha(0.65f);
        head.addView(r);
        col.addView(head);
        TextView val = new TextView(ui.a);
        val.setText(value);
        val.setTextSize(17);
        col.addView(val);
        return col;
    }

    private static View hitRow(Ui ui, HumanDesign.Hit h, long now, Settings s) {
        LinearLayout r = ui.column();
        r.setPadding(0, ui.dp(6), 0, ui.dp(6));
        TextView name = ui.text(h.label(), 16);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        name.setTextColor(ui.a.getColor(R.color.widget_accent));
        r.addView(name);
        TextView sub = ui.text(HumanDesign.BODY_GLYPHS[h.body] + " " + HumanDesign.BODY_NAMES[h.body] + " in "
                + h.gate + " + your " + h.natalGate + (h.end > 0 ? " · " + till(ui.a, now, h.end) : ""), 13);
        sub.setAlpha(0.75f);
        r.addView(sub);
        r.setOnClickListener(v -> hitSheet(ui.a, h, now, s.detailedExplanations));
        return r;
    }

    static String bodygraphText(HumanDesign.Chart ch, HumanDesign.Now n) {
        StringBuilder b = new StringBuilder("Bodygraph. Defined: ");
        boolean first = true;
        for (int c = 0; c < 9; c++) {
            if (!ch.centers[c]) continue;
            b.append(first ? "" : ", ").append(HumanDesign.CENTERS[c]);
            first = false;
        }
        if (first) b.append("none");
        if (n != null && n.anyBorrowed()) {
            b.append(". Lent by today's sky: ");
            first = true;
            for (int c = 0; c < 9; c++) {
                if (!n.borrowed[c]) continue;
                b.append(first ? "" : ", ").append(HumanDesign.CENTERS[c]);
                first = false;
            }
        }
        return b.toString();
    }

    // ---------- tap views ----------

    /** The Type tap view: the strategy in one line, the rest folded. */
    static void typeSheet(android.app.Activity a, HumanDesign.Chart ch, boolean detailed) {
        Brief.Accordion acc = new Brief.Accordion(detailed);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, HumanDesign.TYPES[ch.type], 19, Brief.TEXT, true));
        col.addView(Brief.text(a, HumanDesign.AUTHORITIES[ch.authority] + " authority · "
                + HumanDesign.profileName(ch) + " profile", 12, Brief.DIM, false));
        TextView bold = Brief.text(a, "Strategy: " + HumanDesign.STRATEGIES[ch.type] + ".", 16, Brief.TEXT, true);
        bold.setPadding(0, Brief.dp(a, 12), 0, Brief.dp(a, 2));
        col.addView(bold);
        col.addView(Brief.text(a, "On transit days: " + HumanDesign.typeLine(ch.type) + ".", 14, Brief.DIM, false));
        col.addView(Brief.divider(a));
        col.addView(Brief.fold(a, acc, "What it means", "your Type", HumanDesign.typeExplain(ch)));
        col.addView(Brief.fold(a, acc, "How you decide", "Authority", HumanDesign.authorityExplain(ch.authority)));
        StringBuilder def = new StringBuilder();
        for (int i = 0; i < HumanDesign.CHANNELS.length; i++) {
            if (!ch.channels[i]) continue;
            def.append(def.length() > 0 ? "\n" : "").append(HumanDesign.channelLabel(i, HumanDesign.CHANNELS[i][0]));
        }
        if (def.length() == 0) def.append("No channels: every center is open.");
        StringBuilder open = new StringBuilder();
        for (int c = 0; c < 9; c++) if (!ch.centers[c]) open.append(open.length() > 0 ? ", " : "").append(HumanDesign.CENTERS[c]);
        def.append("\n\nOpen centers: ").append(open.length() > 0 ? open : "none")
                .append(". These take in and amplify other people's energy and today's transits.");
        col.addView(Brief.fold(a, acc, "Your channels", "and open centers", def));
        col.addView(Brief.fold(a, acc, "How to read this", null,
                "The bodygraph shows your nine centers. White ones are defined: steady and yours. Lilac ones are "
                        + "defined only by today's sky, so that energy is borrowed and passes. Outlined ones are open. "
                        + "A transit completes a channel when it sits in the other half of one of your hanging gates."));
        Brief.sheet(a, col);
    }

    static void hitSheet(android.app.Activity a, HumanDesign.Hit h, long now, boolean detailed) {
        Brief.Accordion acc = new Brief.Accordion(detailed);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, h.label(), 19, Brief.TEXT, true));
        col.addView(Brief.text(a, h.gates() + (h.end > 0 ? " · complete " + till(a, now, h.end) : ""), 12,
                Brief.DIM, false));
        int x = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[h.channel][0]];
        int y = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[h.channel][1]];
        TextView bold = Brief.text(a, HumanDesign.CENTERS[x] + " and " + HumanDesign.CENTERS[y] + " connect for now.",
                16, Brief.TEXT, true);
        bold.setPadding(0, Brief.dp(a, 12), 0, Brief.dp(a, 2));
        col.addView(bold);
        col.addView(Brief.text(a, "Notice it, but it isn't who you are; it passes.", 14, Brief.DIM, false));
        col.addView(Brief.divider(a));
        col.addView(Brief.fold(a, acc, "Details", "which gates", HumanDesign.hitMeaning(h)));
        Brief.sheet(a, col);
    }

    // ---------- setup ----------

    /** Shows the Type, Authority and Profile from the saved birth data once; confirming switches to HD. */
    static void setup(MainActivity a, Runnable onConfirm) {
        Settings s = a.s;
        if (!s.hasBirth()) {
            new AlertDialog.Builder(a)
                    .setTitle("Human Design needs your birth data")
                    .setMessage("Add your birth date, time and place in Settings first. Human Design uses the same "
                            + "birth data as your chart.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        HumanDesign.Chart ch = HumanDesign.chart(s.birthUtcMillis);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, "Your design", 19, Brief.TEXT, true));
        col.addView(Brief.text(a, "From the birth data in Settings", 12, Brief.DIM, false));
        col.addView(fact(a, "Type", HumanDesign.TYPES[ch.type]));
        col.addView(fact(a, "Authority", HumanDesign.AUTHORITIES[ch.authority]));
        col.addView(fact(a, "Profile", HumanDesign.profileName(ch)));
        if (s.timeUnknown) {
            TextView w = Brief.text(a, "Your birth time is unknown, so this used noon. The Moon's gate and your "
                    + "Profile can change within hours; check them against a chart you trust.", 13,
                    a.getColor(R.color.pill_weak_text), false);
            w.setPadding(0, Brief.dp(a, 10), 0, 0);
            col.addView(w);
        }
        TextView hint = Brief.text(a, "If these don't match your chart, check your birth time and time zone in "
                + "Settings.", 13, Brief.DIM, false);
        hint.setPadding(0, Brief.dp(a, 10), 0, 0);
        col.addView(hint);
        LinearLayout buttons = Brief.row(a);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, Brief.dp(a, 12), 0, 0);
        TextView no = Brief.text(a, "Not now", 15, Brief.DIM, true);
        TextView yes = Brief.text(a, "Switch to Human Design", 15, Brief.LILAC, true);
        no.setPadding(Brief.dp(a, 12), Brief.dp(a, 10), Brief.dp(a, 16), Brief.dp(a, 6));
        yes.setPadding(Brief.dp(a, 12), Brief.dp(a, 10), 0, Brief.dp(a, 6));
        buttons.addView(no);
        buttons.addView(yes);
        col.addView(buttons);
        android.app.Dialog d = Brief.sheet(a, col);
        no.setOnClickListener(v -> d.dismiss());
        yes.setOnClickListener(v -> {
            d.dismiss();
            s.hdSetUp = true;
            s.save(a);
            onConfirm.run();
        });
    }

    private static View fact(Context c, String label, String value) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, Brief.dp(c, 12), 0, 0);
        col.addView(Brief.label(c, label));
        col.addView(Brief.text(c, value, 17, Brief.TEXT, true));
        return col;
    }
}
