package dev.arcast;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The Chart and Upcoming tabs in Human Design mode, so neither shows the astrology chart underneath:
 * Chart is your bodygraph with its Personality and Design activations and channels; Upcoming lists
 * the Sun's gate changes and the channels a transit (the Sun and slower) completes for you.
 */
final class HdTabs {
    private HdTabs() {}

    static final int PERSONALITY = Color.WHITE;
    static final int DESIGN = Color.rgb(0xF2, 0x8B, 0x8B);    // Design is red in Human Design

    private static final int[] ORDER = {HumanDesign.SUN, HumanDesign.EARTH, HumanDesign.MOON, HumanDesign.NNODE,
            HumanDesign.SNODE, HumanDesign.MERCURY, HumanDesign.VENUS, HumanDesign.MARS, HumanDesign.JUPITER,
            HumanDesign.SATURN, HumanDesign.URANUS, HumanDesign.NEPTUNE, HumanDesign.PLUTO};

    // ---------- Chart tab ----------

    /** Your bodygraph, with today's sky over it when withSky. */
    static void chart(Ui ui, LinearLayout box, HdViews.Today t, Settings s, boolean withSky, java.util.function.IntConsumer pick) {
        Context c = ui.a;
        box.removeAllViews();
        if (t == null || t.chart == null) {
            TextView none = ui.text("Set your birth date and time in Settings to see your bodygraph.", 15);
            none.setAlpha(0.8f);
            none.setPadding(0, ui.dp(12), 0, 0);
            box.addView(none);
            return;
        }
        HumanDesign.Chart ch = t.chart;
        TextView[] seg = ui.segmented(box, "Your chart", "With today's sky", pick);
        ui.styleSegments(seg, withSky ? 1 : 0);

        LinearLayout top = ui.row();
        top.setGravity(Gravity.TOP);
        top.setPadding(0, ui.dp(12), 0, 0);
        ImageView graph = new ImageView(c);
        HumanDesign.Now sky = withSky ? t.sky : null;
        graph.setImageBitmap(HdViews.bodygraph(ch, sky, ui.dp(250), 0xFFFFFFFF, c.getColor(R.color.widget_accent), 0x99FFFFFF));
        graph.setContentDescription(HdViews.bodygraphText(ch, sky));
        top.addView(graph);

        LinearLayout acts = ui.column();
        acts.setPadding(ui.dp(14), 0, 0, 0);
        LinearLayout head = ui.row();
        head.addView(cell(ui, "", 13, 0x99FFFFFF, ui.dp(26)));
        head.addView(cell(ui, "Design", 11, DESIGN, ui.dp(58)));
        head.addView(cell(ui, "Personality", 11, PERSONALITY, ui.dp(70)));
        // Plain type for the column names, so "Personality" fits its column on one line
        for (int i = 0; i < head.getChildCount(); i++) {
            TextView h = (TextView) head.getChildAt(i);
            h.setTypeface(Typeface.DEFAULT);
            h.setSingleLine(true);
        }
        acts.addView(head);
        for (int b : ORDER) {
            LinearLayout r = ui.row();
            r.addView(cell(ui, HumanDesign.BODY_GLYPHS[b], 14, 0xCCFFFFFF, ui.dp(26)));
            r.addView(cell(ui, ch.dGate[b] + "." + ch.dLine[b], 14, DESIGN, ui.dp(58)));
            r.addView(cell(ui, ch.pGate[b] + "." + ch.pLine[b], 14, PERSONALITY, ui.dp(70)));
            r.setContentDescription(HumanDesign.BODY_NAMES[b] + ": Design gate " + ch.dGate[b] + " line " + ch.dLine[b]
                    + ", Personality gate " + ch.pGate[b] + " line " + ch.pLine[b]);
            acts.addView(r);
        }
        top.addView(acts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(top);

        TextView key = ui.text(withSky ? "White: yours · lilac: lent by today's sky · outline: open"
                : "White: defined · outline: open · red Design (about 3 months before birth), white Personality (birth)", 12);
        key.setAlpha(0.6f);
        key.setPadding(0, ui.dp(8), 0, 0);
        box.addView(key);

        LinearLayout you = ui.column();
        you.setPadding(0, ui.dp(10), 0, 0);
        TextView type = ui.text(HumanDesign.TYPES[ch.type], 18);
        type.setTypeface(Typeface.DEFAULT_BOLD);
        you.addView(type);
        TextView sub = ui.text(HumanDesign.AUTHORITIES[ch.authority] + " authority · "
                + HumanDesign.profileName(ch) + " · strategy: " + HumanDesign.STRATEGIES[ch.type], 14);
        sub.setAlpha(0.8f);
        you.addView(sub);
        TextView more = ui.text("Tap for what it means", 13);
        more.setTextColor(Ui.ACCENT);
        more.setPadding(0, ui.dp(4), 0, 0);
        you.addView(more);
        you.setOnClickListener(v -> HdViews.typeSheet(ui.a, ch, s.detailedExplanations));
        box.addView(you);

        ui.section(box, "Your channels");
        boolean any = false;
        for (int i = 0; i < HumanDesign.CHANNELS.length; i++) {
            if (!ch.channels[i]) continue;
            any = true;
            int a = HumanDesign.CHANNELS[i][0], b = HumanDesign.CHANNELS[i][1];
            TextView r = ui.text(HumanDesign.channelLabel(i, a) + "  ·  " + HumanDesign.CENTERS[HumanDesign.CENTER_OF[a]]
                    + " to " + HumanDesign.CENTERS[HumanDesign.CENTER_OF[b]], 14);
            r.setPadding(0, ui.dp(3), 0, ui.dp(3));
            box.addView(r);
        }
        if (!any) {
            TextView none = ui.text("No defined channels: every center is open (Reflector).", 14);
            none.setAlpha(0.8f);
            box.addView(none);
        }

        ui.section(box, "Centers");
        StringBuilder def = new StringBuilder(), open = new StringBuilder();
        for (int cen = 0; cen < 9; cen++) {
            StringBuilder to = ch.centers[cen] ? def : open;
            to.append(to.length() > 0 ? ", " : "").append(HumanDesign.CENTERS[cen]);
        }
        TextView centers = ui.text("Defined: " + (def.length() > 0 ? def : "none") + "\nOpen: "
                + (open.length() > 0 ? open : "none"), 14);
        centers.setLineSpacing(ui.dp(3), 1f);
        box.addView(centers);
    }

    private static TextView cell(Ui ui, String t, float sp, int color, int width) {
        TextView v = ui.text(t, sp);
        v.setTextColor(color);
        v.setTypeface(Typeface.MONOSPACE);
        v.setLayoutParams(new LinearLayout.LayoutParams(width, LinearLayout.LayoutParams.WRAP_CONTENT));
        return v;
    }

    // ---------- Upcoming tab ----------

    static final long DAY = 86_400_000L;
    static final int DAYS = 60;

    /** One coming change: the Sun's new gate, or a transit completing one of your channels. */
    static final class Event implements Comparable<Event> {
        long time, end;
        int body, gate, channel = -1, natalGate;
        @Override public int compareTo(Event o) { return Long.compare(time, o.time); }
    }

    /** Bodies that matter for the list: everything but the Moon, which changes gate every ~10 hours. */
    private static final int[] SLOW = {HumanDesign.SUN, HumanDesign.EARTH, HumanDesign.NNODE, HumanDesign.SNODE,
            HumanDesign.MERCURY, HumanDesign.VENUS, HumanDesign.MARS, HumanDesign.JUPITER, HumanDesign.SATURN,
            HumanDesign.URANUS, HumanDesign.NEPTUNE, HumanDesign.PLUTO};

    /** The next {@link #DAYS} days: the Sun's gate changes, and channels the Sun and slower complete for you. */
    static List<Event> events(HumanDesign.Chart natal, long from) {
        List<Event> out = new ArrayList<>();
        long to = from + DAYS * DAY;
        for (int body : SLOW) {
            long t = from;
            int g = HumanDesign.gate(HumanDesign.longitude(body, t));
            for (int guard = 0; guard < 40; guard++) {
                long end = HumanDesign.gateEnd(body, t, g);
                if (end <= 0 || end > to) break;
                t = end + 60_000L;
                g = HumanDesign.gate(HumanDesign.longitude(body, t));
                long next = HumanDesign.gateEnd(body, t, g);
                if (body == HumanDesign.SUN) {
                    Event e = new Event();
                    e.time = end;
                    e.end = next;
                    e.body = body;
                    e.gate = g;
                    out.add(e);
                }
                if (natal == null || natal.gates[g]) continue;
                for (int ch = 0; ch < HumanDesign.CHANNELS.length; ch++) {
                    if (natal.channels[ch]) continue;
                    if (HumanDesign.CHANNELS[ch][0] != g && HumanDesign.CHANNELS[ch][1] != g) continue;
                    int p = HumanDesign.partner(ch, g);
                    if (!natal.gates[p]) continue;
                    Event e = new Event();
                    e.time = end;
                    e.end = next;
                    e.body = body;
                    e.gate = g;
                    e.channel = ch;
                    e.natalGate = p;
                    out.add(e);
                }
            }
        }
        Collections.sort(out);
        return out;
    }

    static void upcoming(Ui ui, LinearLayout box, List<Event> list, boolean haveChart) {
        Context c = ui.a;
        box.removeAllViews();
        ui.section(box, "Coming up in Human Design");
        TextView intro = ui.text("The next " + DAYS + " days: the Sun's new gate (the theme, about weekly) and "
                + "the channels a transit, the Sun or slower, completes for you. Moon channels come and go "
                + "within hours, so they show on the Transits tab instead.", 13);
        intro.setAlpha(0.7f);
        box.addView(intro);
        if (list == null) {
            TextView w = ui.text("Working it out…", 15);
            w.setAlpha(0.6f);
            w.setPadding(0, ui.dp(10), 0, 0);
            box.addView(w);
            return;
        }
        if (!haveChart) {
            TextView none = ui.text("Set your birth date and time in Settings to see the channels transits complete for you.", 14);
            none.setAlpha(0.8f);
            none.setPadding(0, ui.dp(8), 0, 0);
            box.addView(none);
        }
        SimpleDateFormat day = new SimpleDateFormat("EEE, MMM d", Locale.getDefault());
        String lastDay = null;
        for (Event e : list) {
            String d = day.format(new Date(e.time));
            if (!d.equals(lastDay)) {
                TextView h = ui.text(d, 13);
                h.setTypeface(Typeface.DEFAULT_BOLD);
                h.setAlpha(0.7f);
                h.setPadding(0, ui.dp(12), 0, ui.dp(2));
                box.addView(h);
                lastDay = d;
            }
            LinearLayout r = ui.column();
            r.setPadding(ui.dp(4), ui.dp(3), 0, ui.dp(3));
            TextView title;
            String sub;
            if (e.channel < 0) {
                title = ui.text("☉ enters " + e.gate + " " + HumanDesign.gateName(e.gate), 16);
                title.setTextColor(c.getColor(R.color.widget_gold));
                sub = VedicViews.clock(c, e.time) + " · the theme"
                        + (e.end > 0 ? " until " + day.format(new Date(e.end)) : "");
            } else {
                title = ui.text(HumanDesign.channelLabel(e.channel, e.natalGate), 16);
                title.setTextColor(c.getColor(R.color.widget_accent));
                sub = HumanDesign.BODY_GLYPHS[e.body] + " " + HumanDesign.BODY_NAMES[e.body] + " enters " + e.gate
                        + " + your " + e.natalGate + " · from " + VedicViews.clock(c, e.time)
                        + (e.end > 0 ? " till " + day.format(new Date(e.end)) : "");
            }
            title.setTypeface(Typeface.DEFAULT_BOLD);
            r.addView(title);
            TextView s = ui.text(sub, 13);
            s.setAlpha(0.75f);
            r.addView(s);
            box.addView(r);
        }
        if (list.isEmpty() && haveChart) {
            TextView none = ui.text("Nothing in the next " + DAYS + " days.", 14);
            none.setAlpha(0.75f);
            box.addView(none);
        }
    }
}
