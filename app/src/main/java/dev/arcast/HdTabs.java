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

    /** Your bodygraph. Today's sky over it is on the Transits tab (Centers). */
    static void chart(Ui ui, LinearLayout box, HdViews.Today t, Settings s) {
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
        // The detailed bodygraph, the page's width: every gate numbered, active ones in navy
        ImageView graph = HdBodygraph.view(ui, ch, null);
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.gravity = Gravity.CENTER_HORIZONTAL;
        glp.topMargin = ui.dp(12);
        box.addView(graph, glp);
        TextView graphKey = ui.text(HdBodygraph.key(false), 12);
        graphKey.setAlpha(0.6f);
        graphKey.setPadding(0, ui.dp(6), 0, 0);
        box.addView(graphKey);

        LinearLayout top = ui.row();
        top.setGravity(Gravity.TOP);
        top.setPadding(0, ui.dp(12), 0, 0);
        LinearLayout acts = ui.column();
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

        TextView key = ui.text("Red Design (about 3 months before birth), white Personality (birth)", 12);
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
        if (s.hdSample >= 0) {
            TextView sample = Brief.text(ui.a, HdViews.sampleLabel(s) + ": a sample chart, not yours. Switch back in "
                    + "Settings → Human Design options.", 13, ui.a.getColor(R.color.widget_gold), true);
            sample.setPadding(0, ui.dp(10), 0, 0);
            box.addView(sample);
        } else {
            box.addView(HdViews.birthTimeNote(ui.a, s.timeUnknown));
        }

        if (s.hdColors && s.hdSample < 0 && ch.dColor[HumanDesign.SUN] > 0) colors(ui, box, ch, s);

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

    /** Your four Colors, off by default (Settings → Human Design options), with the birth-time warning. */
    private static void colors(Ui ui, LinearLayout box, HumanDesign.Chart ch, Settings s) {
        ui.section(box, "Your Colors");
        int ds = ch.dColor[HumanDesign.SUN], ps = ch.pColor[HumanDesign.SUN];
        int dn = ch.dColor[HumanDesign.NNODE], pn = ch.pColor[HumanDesign.NNODE];
        String[][] rows = {
                {"Determination", "Design Sun, color " + ds, HumanDesign.DETERMINATION[ds - 1]},
                {"Motivation", "Personality Sun, color " + ps, HumanDesign.MOTIVATION[ps - 1]},
                {"Environment", "Design Node, color " + dn, HumanDesign.ENVIRONMENT[dn - 1]},
                {"Perspective", "Personality Node, color " + pn, HumanDesign.PERSPECTIVE[pn - 1]}};
        for (String[] r : rows) {
            LinearLayout row = ui.row();
            row.setPadding(0, ui.dp(4), 0, ui.dp(4));
            LinearLayout left = ui.column();
            TextView what = ui.text(r[0], 15);
            what.setTypeface(Typeface.DEFAULT_BOLD);
            left.addView(what);
            TextView from = ui.text(r[1], 12);
            from.setAlpha(0.6f);
            left.addView(from);
            row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            TextView val = ui.text(r[2], 15);
            val.setTextColor(ui.a.getColor(R.color.widget_gold));
            row.addView(val);
            row.setContentDescription(r[0] + ": " + r[2] + ", from the " + r[1]);
            box.addView(row);
        }
        TextView warn = Brief.text(ui.a, s.timeUnknown
                ? "Your birth time is unknown, so these used noon and are very likely wrong. Colors change every "
                + "few minutes of birth time; check them against a chart from your recorded birth time."
                : "Colors change with a few minutes of birth time (the Personality Node with a few hours), so check "
                + "them against a chart from your recorded birth time.", 12,
                s.timeUnknown ? 0xFFF08CB4 : 0xB8FFFFFF, false);
        warn.setPadding(0, ui.dp(4), 0, 0);
        box.addView(warn);
    }
}
