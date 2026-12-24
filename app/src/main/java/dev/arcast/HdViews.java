package dev.arcast;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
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
        /** Reflectors only: the Moon cycle now falls in (the decision's while one runs). */
        Reflector.Cycle cycle;
        /** Reflectors: the running decision's end (0 = none), or, for a day after, when the last one ended. */
        long decisionEnd, decisionDoneAt;

        boolean reflector() { return chart != null && chart.type == HumanDesign.REFLECTOR; }
    }

    static Today compute(Settings s, long now, boolean withEnds) {
        Today t = new Today();
        t.now = now;
        t.chart = natal(s);
        t.sky = HumanDesign.now(t.chart, now, withEnds);
        if (t.reflector()) {
            try {
                if (s.hdDecisionStart > 0 && s.hdDecisionStart <= now) {
                    long end = Reflector.cycleEnd(s.hdDecisionStart);
                    if (now < end) t.decisionEnd = end;
                    else if (now < end + DAY) t.decisionDoneAt = end;
                }
                t.cycle = Reflector.current(t.chart, t.decisionEnd > 0 ? s.hdDecisionStart : 0, now);
            } catch (RuntimeException e) {
                android.util.Log.e("HdViews", "Moon cycle failed", e);
            }
        }
        return t;
    }

    /** The chart HD mode uses: a sample Type's when one is picked in Settings, else yours (null without birth data). */
    static HumanDesign.Chart natal(Settings s) {
        if (s.hdSample >= 0 && s.hdSample < HumanDesign.SAMPLE_UTC.length) {
            return HumanDesign.chart(HumanDesign.SAMPLE_UTC[s.hdSample]);
        }
        return s.hasBirth() ? HumanDesign.chart(s.birthUtcMillis) : null;
    }

    /** "Sample Reflector", shown wherever a sample chart stands in for yours. */
    static String sampleLabel(Settings s) {
        return s.hdSample >= 0 && s.hdSample < HumanDesign.TYPES.length ? "Sample " + HumanDesign.TYPES[s.hdSample] : "";
    }

    // ---------- words ----------

    /** "26.3" */
    /** Every hexagram on the widgets is this size, so they line up. */
    static final int HEX_W_DP = 13, HEX_H_DP = 12;

    /**
     * A gate's I Ching hexagram: six bars, line 1 at the bottom, broken bars for yin lines.
     * activeLine (1–6) is drawn in gold; 0 draws none.
     */
    static Bitmap hexagram(Context c, int gate, int activeLine, int color, int gold) {
        float d = c.getResources().getDisplayMetrics().density;
        int w = Math.max(6, Math.round(HEX_W_DP * d)), h = Math.max(6, Math.round(HEX_H_DP * d));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] lines = HumanDesign.hexagram(gate);
        float slot = h / 6f, bar = slot * 0.62f, gap = w * 0.2f;
        for (int i = 0; i < 6; i++) {
            int line = i + 1;
            float top = h - (i + 1) * slot + (slot - bar) / 2f;
            p.setColor(line == activeLine ? gold : color);
            if (lines[i] == 1) {
                cv.drawRect(0, top, w, top + bar, p);
            } else {
                cv.drawRect(0, top, (w - gap) / 2f, top + bar, p);
                cv.drawRect((w + gap) / 2f, top, w, top + bar, p);
            }
        }
        return bmp;
    }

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

    // Center positions on a 100 × 170 grid, and their shapes. The Heart sits clear of the
    // Solar Plexus–Throat line.
    private static final float[][] POS = {
            {50, 12}, {50, 37}, {50, 62}, {50, 90}, {64, 104}, {50, 129}, {13, 120}, {87, 120}, {50, 158}};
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
        b.append(" ").append(HumanDesign.gateName(n.gate[HumanDesign.SUN])).append(" · ").append(HumanDesign.earthShort(n));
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

    static final int VIEW_CHANNELS = 0, VIEW_CENTERS = 1, VIEW_GATES = 2;

    /**
     * Fills the HD part of the Transits tab: Channels, Centers and Gates buttons at the top, one view
     * at a time so the tab doesn't run long. Opens on Channels; remembers the last one picked.
     */
    static void fill(Ui ui, LinearLayout box, Today t, Settings s) {
        box.removeAllViews();
        android.content.SharedPreferences prefs = ui.a.getPreferences(Context.MODE_PRIVATE);
        int view = prefs.getInt("hdTransitsView", VIEW_CHANNELS);
        TextView[] seg = ui.segmented3(box, new String[]{"Channels", "Centers", "Gates"}, which -> {
            prefs.edit().putInt("hdTransitsView", which).apply();
            fill(ui, box, t, s);
        });
        ui.styleSegments(seg, view);
        LinearLayout body = ui.column();
        body.setPadding(0, ui.dp(8), 0, 0);
        box.addView(body);
        // A Reflector's Moon cycle leads, above every view
        if (t.reflector() && t.cycle != null && view != VIEW_GATES) {
            ReflectorViews.card(ui, body, t, s, () -> {
                HdViews.Today again = compute(s, System.currentTimeMillis(), true);
                fill(ui, box, again, s);
            });
        }
        if (view == VIEW_GATES) { gates(ui, body, t); return; }
        if (t.chart == null) {
            TextView none = ui.text("Set your birth date and time in Settings to see your Type and the channels "
                    + "today's sky completes for you.", 15);
            none.setAlpha(0.8f);
            none.setPadding(0, ui.dp(8), 0, 0);
            body.addView(none);
            return;
        }
        if (view == VIEW_CENTERS) centers(ui, body, t, s); else channels(ui, body, t, s);
    }

    // ---------- Channels: yours first, as a card; the rest one line each ----------

    private static void channels(Ui ui, LinearLayout box, Today t, Settings s) {
        Context c = ui.a;
        HumanDesign.Now n = t.sky;
        int lilac = c.getColor(R.color.widget_accent);
        if (n.active.isEmpty()) {
            TextView none = ui.text("No channels lit by the sky right now: no transit sits in the other half of "
                    + "one of your hanging gates, and the sky completes none on its own.", 14);
            none.setAlpha(0.75f);
            box.addView(none);
            return;
        }
        boolean first = true;
        for (HumanDesign.Active x : n.active) {
            LinearLayout card = Brief.card(c);
            int color = x.personal ? lilac : Color.WHITE;
            String tag = x.personal ? "yours" : "sky";
            if (first) {
                LinearLayout head = ui.row();
                TextView kind = ui.text(tag.toUpperCase(java.util.Locale.ROOT), 11);
                kind.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                kind.setTextColor(color);
                kind.setLetterSpacing(0.06f);
                head.addView(kind, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView till = ui.text(HdWidgets.lasts(c, t.now, x.end), 12);
                till.setAlpha(0.75f);
                head.addView(till);
                card.addView(head);
                TextView name = ui.text(x.label(), 22);
                name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
                name.setTextColor(color);
                name.setPadding(0, ui.dp(2), 0, 0);
                card.addView(name);
                TextView gates = ui.text(x.gates(), 14);
                card.addView(gates);
                List<Integer> open = HumanDesign.openCenters(t.chart, x);
                if (!open.isEmpty()) {
                    StringBuilder o = new StringBuilder("Defines your open ");
                    for (int i = 0; i < open.size(); i++) {
                        o.append(i == 0 ? "" : " and ").append(HumanDesign.CENTERS[open.get(i)]);
                    }
                    TextView def = ui.text(o.toString(), 13);
                    def.setAlpha(0.75f);
                    def.setPadding(0, ui.dp(2), 0, 0);
                    card.addView(def);
                }
            } else {
                LinearLayout r = ui.row();
                SpannableStringBuilder sb = new SpannableStringBuilder(x.label());
                sb.setSpan(new ForegroundColorSpan(color), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                int at = sb.length();
                sb.append("  ").append(tag);
                sb.setSpan(new android.text.style.RelativeSizeSpan(0.75f), at, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(0xB3FFFFFF), at, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                TextView name = new TextView(c);
                name.setText(sb);
                name.setTextSize(16);
                r.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView till = ui.text(HdWidgets.lasts(c, t.now, x.end), 13);
                till.setAlpha(0.75f);
                r.addView(till);
                card.addView(r);
            }
            card.setOnClickListener(v -> channelSheet(ui.a, t, x, s.detailedExplanations));
            box.addView(card);
            first = false;
        }
        TextView hint = ui.text("Lilac: completes a gate of yours · white: the sky's own. Tap a channel for "
                + "what it means.", 12);
        hint.setAlpha(0.6f);
        hint.setPadding(0, ui.dp(4), 0, 0);
        box.addView(hint);
    }

    /** A channel's tap view: your own completed channel opens the full view; the sky's gets a short one. */
    private static void channelSheet(android.app.Activity a, Today t, HumanDesign.Active x, boolean detailed) {
        for (HumanDesign.Hit h : t.sky.hits) {
            if (h.channel == x.channel) { hitSheet(a, h, t.now, detailed); return; }
        }
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, x.label(), 19, Brief.TEXT, true));
        col.addView(Brief.text(a, x.gates() + (x.end > 0 ? " · complete " + till(a, t.now, x.end) : ""), 12,
                Brief.DIM, false));
        int ca = HumanDesign.CENTER_OF[x.gateA], cb = HumanDesign.CENTER_OF[x.gateB];
        TextView bold = Brief.text(a, "The sky joins " + HumanDesign.CENTERS[ca] + " and " + HumanDesign.CENTERS[cb]
                + " on its own.", 16, Brief.TEXT, true);
        bold.setPadding(0, Brief.dp(a, 12), 0, Brief.dp(a, 2));
        col.addView(bold);
        col.addView(Brief.text(a, "Everyone feels this one, not only you"
                + (HumanDesign.openCenters(t.chart, x).isEmpty() ? "." : ", and it lights an open center of yours, so "
                + "you may feel it more. It passes."), 14, Brief.DIM, false));
        Brief.sheet(a, col);
    }

    // ---------- Centers: the bodygraph, then each borrowed center and who defines it ----------

    private static void centers(Ui ui, LinearLayout box, Today t, Settings s) {
        Context c = ui.a;
        HumanDesign.Now n = t.sky;
        HumanDesign.Chart ch = t.chart;
        // The detailed bodygraph, the page's width: your chart in navy, today's sky in gold
        ImageView graph = HdBodygraph.view(ui, ch, n);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.topMargin = ui.dp(6);
        box.addView(graph, glp);
        TextView graphKey = ui.text(HdBodygraph.key(true), 11);
        graphKey.setAlpha(0.6f);
        graphKey.setPadding(0, ui.dp(6), 0, 0);
        box.addView(graphKey);
        LinearLayout top = ui.row();
        top.setPadding(0, ui.dp(10), 0, 0);
        LinearLayout you = ui.column();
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
        top.addView(you, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.setOnClickListener(v -> typeSheet(ui.a, ch, s.detailedExplanations));
        box.addView(top);

        ui.section(box, "Borrowed today");
        boolean any = false;
        for (int cen : HumanDesign.BORROW_ORDER) {
            if (!n.borrowed[cen]) continue;
            any = true;
            LinearLayout col = ui.column();
            col.setPadding(0, ui.dp(5), 0, ui.dp(7));
            LinearLayout r = ui.row();
            TextView name = ui.text(HumanDesign.CENTERS[cen], 16);
            name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            r.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            StringBuilder who = new StringBuilder();
            for (int b : HumanDesign.bodiesDefining(ch, n, cen)) {
                who.append(who.length() > 0 ? ", " : "").append(HumanDesign.BODY_GLYPHS[b]).append(" ")
                        .append(HumanDesign.BODY_NAMES[b]);
            }
            TextView by = ui.text(who.toString(), 13);
            by.setAlpha(0.8f);
            by.setGravity(Gravity.END);
            r.addView(by);
            col.addView(r);
            TextView why = ui.text(HumanDesign.borrowedWhy(n, cen, ch.authority), 13);
            why.setAlpha(0.7f);
            why.setPadding(0, ui.dp(2), 0, 0);
            col.addView(why);
            box.addView(col);
        }
        if (!any) {
            TextView none = ui.text("None right now: today's sky doesn't define any of your open centers.", 14);
            none.setAlpha(0.75f);
            box.addView(none);
        }
    }

    // ---------- Gates: one row per planet, tap for more ----------

    private static final int[] GATE_ORDER = {HumanDesign.SUN, HumanDesign.EARTH, HumanDesign.MOON, HumanDesign.NNODE,
            HumanDesign.SNODE, HumanDesign.MERCURY, HumanDesign.VENUS, HumanDesign.MARS, HumanDesign.JUPITER,
            HumanDesign.SATURN, HumanDesign.URANUS, HumanDesign.NEPTUNE, HumanDesign.PLUTO};

    private static void gates(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        HumanDesign.Now n = t.sky;
        for (int b : GATE_ORDER) {
            LinearLayout item = ui.column();
            LinearLayout r = ui.row();
            r.setPadding(0, ui.dp(8), 0, ui.dp(8));
            TextView glyph = ui.text(HumanDesign.BODY_GLYPHS[b], 17);
            glyph.setLayoutParams(new LinearLayout.LayoutParams(ui.dp(30), -2));
            r.addView(glyph);
            SpannableStringBuilder sb = new SpannableStringBuilder(gl(n, b));
            int col = b == HumanDesign.SUN || b == HumanDesign.EARTH ? c.getColor(R.color.widget_gold)
                    : b == HumanDesign.MOON ? c.getColor(R.color.widget_accent) : 0;
            if (col != 0) sb.setSpan(new ForegroundColorSpan(col), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.append(" ").append(HumanDesign.gateName(n.gate[b]));
            if (b == HumanDesign.SUN || b == HumanDesign.EARTH) {
                int at = sb.length();
                sb.append(b == HumanDesign.SUN ? "  theme" : "  theme, opposite ☉");
                sb.setSpan(new android.text.style.RelativeSizeSpan(0.75f), at, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new ForegroundColorSpan(0xB3FFFFFF), at, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            TextView name = new TextView(c);
            name.setText(sb);
            name.setTextSize(16);
            r.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView chev = ui.text("›", 18);
            chev.setAlpha(0.5f);
            r.addView(chev);
            item.addView(r);
            TextView more = ui.text("", 13);
            more.setAlpha(0.75f);
            more.setPadding(ui.dp(30), 0, 0, ui.dp(8));
            more.setVisibility(View.GONE);
            item.addView(more);
            final int body = b;
            r.setOnClickListener(v -> {
                boolean show = more.getVisibility() != View.VISIBLE;
                if (show && more.getText().length() == 0) more.setText(gateMore(c, t, body));
                more.setVisibility(show ? View.VISIBLE : View.GONE);
                chev.setText(show ? "⌄" : "›");
            });
            box.addView(item);
        }
        TextView hint = ui.text("Gate.line for each planet now. Tap one for how long it stays and what it "
                + "touches in your chart.", 12);
        hint.setAlpha(0.6f);
        hint.setPadding(0, ui.dp(6), 0, 0);
        box.addView(hint);
    }

    /** What one planet's gate means for you: how long it stays, and whether it echoes or completes your gates. */
    private static String gateMore(Context c, Today t, int body) {
        HumanDesign.Now n = t.sky;
        int g = n.gate[body];
        long end = body == HumanDesign.SUN ? n.sunEnd : body == HumanDesign.MOON ? n.moonEnd
                : HumanDesign.gateEnd(body, t.now, g);
        StringBuilder b = new StringBuilder(HumanDesign.BODY_NAMES[body] + " in gate " + g + " " + HumanDesign.gateName(g)
                + ", line " + n.line[body]);
        String till = till(c, t.now, end);
        b.append(till.isEmpty() ? " for a long while." : ", " + till + ".");
        if (body == HumanDesign.SUN) {
            int e = n.gate[HumanDesign.EARTH];
            b.append("\nThe Earth sits opposite in ").append(e).append(".").append(n.line[HumanDesign.EARTH]).append(" ")
                    .append(HumanDesign.gateName(e)).append(": the ground under this theme.");
        } else if (body == HumanDesign.EARTH) {
            b.append("\nAlways opposite the Sun (").append(HumanDesign.BODY_GLYPHS[HumanDesign.SUN]).append(" ")
                    .append(gl(n, HumanDesign.SUN)).append("): the ground under its theme.");
        }
        HumanDesign.Chart ch = t.chart;
        if (ch == null) return b.toString();
        if (ch.gates[g]) b.append("\nYour gate too: the sky echoes it.");
        for (int i = 0; i < HumanDesign.CHANNELS.length; i++) {
            if (HumanDesign.CHANNELS[i][0] != g && HumanDesign.CHANNELS[i][1] != g) continue;
            int p = HumanDesign.partner(i, g);
            if (ch.channels[i]) continue;
            if (ch.gates[p] && !ch.gates[g]) {
                b.append("\nCompletes ").append(HumanDesign.channelLabel(i, p)).append(" with your ").append(p).append(".");
                continue;
            }
            for (int o = 0; o < HumanDesign.BODIES; o++) {
                if (o == body || n.gate[o] != p) continue;
                b.append("\nCompletes ").append(HumanDesign.channelLabel(i, g)).append(" with ")
                        .append(HumanDesign.BODY_GLYPHS[o]).append(" ").append(HumanDesign.BODY_NAMES[o]).append(".");
                break;
            }
        }
        return b.toString();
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
                "The bodygraph shows your nine centers and all 64 gates. Lilac centers are defined: steady and "
                        + "yours. Pale gold ones are defined only by today's sky, so that energy is borrowed and "
                        + "passes. White ones are open. A gate in navy is active in your chart, one in gold is lit by "
                        + "today's sky, and navy and gold stripes mean both. Each half of a channel takes its gate's "
                        + "color, so a transit completes a channel when it sits in the gold half across from one of "
                        + "your navy hanging gates."));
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

    /**
     * The birth-time warning: the Moon's gate, the lines and the Profile can change with a few minutes
     * of birth time. In pink, and longer, when the birth time is unknown (noon was used).
     */
    static TextView birthTimeNote(Context c, boolean unknown) {
        TextView w = Brief.text(c, unknown
                ? "Your birth time is unknown, so this used noon. The Moon's gate, the lines and your Profile can "
                + "change with a few minutes of birth time, and the Type and centers within hours. Check them "
                + "against a chart from your recorded birth time."
                : "The Moon's gate, the lines and your Profile can change with a few minutes of birth time.",
                unknown ? 13 : 12, unknown ? c.getColor(R.color.pill_weak_text) : Brief.DIM, unknown);
        w.setPadding(0, Brief.dp(c, 10), 0, 0);
        return w;
    }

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
        final int[] sample = {s.hdSample};
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = Brief.text(a, "Your design", 19, Brief.TEXT, true);
        col.addView(title);
        TextView from = Brief.text(a, "From the birth data in Settings", 12, Brief.DIM, false);
        col.addView(from);
        LinearLayout facts = new LinearLayout(a);
        facts.setOrientation(LinearLayout.VERTICAL);
        col.addView(facts);
        TextView note = birthTimeNote(a, s.timeUnknown);
        col.addView(note);
        Runnable show = () -> {
            HumanDesign.Chart ch = sample[0] >= 0 ? HumanDesign.chart(HumanDesign.SAMPLE_UTC[sample[0]])
                    : HumanDesign.chart(s.birthUtcMillis);
            facts.removeAllViews();
            facts.addView(fact(a, "Type", HumanDesign.TYPES[ch.type]));
            facts.addView(fact(a, "Authority", HumanDesign.AUTHORITIES[ch.authority]));
            facts.addView(fact(a, "Profile", HumanDesign.profileName(ch)));
            title.setText(sample[0] >= 0 ? "Sample " + HumanDesign.TYPES[sample[0]] : "Your design");
            from.setText(sample[0] >= 0 ? "A sample chart to try this Type's screens; your birth data stays as it is"
                    : "From the birth data in Settings");
            note.setVisibility(sample[0] >= 0 ? View.GONE : View.VISIBLE);
        };
        show.run();
        // Try any Type with a sample chart (also in Settings → Human Design options)
        TextView tryLabel = Brief.label(a, "Chart to use");
        tryLabel.setPadding(0, Brief.dp(a, 12), 0, 0);
        col.addView(tryLabel);
        String[] names = new String[HumanDesign.TYPES.length + 1];
        names[0] = "Your chart";
        for (int i = 0; i < HumanDesign.TYPES.length; i++) names[i + 1] = "Sample " + HumanDesign.TYPES[i];
        android.widget.Spinner pick = new android.widget.Spinner(a);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(a,
                android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(ad);
        pick.setSelection(sample[0] + 1);
        pick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                if (sample[0] == pos - 1) return;
                sample[0] = pos - 1;
                show.run();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        col.addView(pick);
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
            if (s.hdSample != sample[0]) s.hdDecisionStart = 0;
            s.hdSample = sample[0];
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
