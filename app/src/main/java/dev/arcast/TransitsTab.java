package dev.arcast;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Transits tab: sky now, active aspects, planets now. */
final class TransitsTab extends Ui {
    private TextView aspectsHeader, planetsHeader, skyNow, nakNow, legend;
    private LinearLayout aspectList, skyGrid, vedicBox, hdBox;
    private TextView[] groupSeg;

    TransitsTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);

        section(root, "Sky now");
        skyNow = text("", 14);
        skyNow.setLineSpacing(dp(3), 1f);
        root.addView(skyNow);
        vedicBox = column();
        vedicBox.setVisibility(View.GONE);
        root.addView(vedicBox);
        hdBox = column();
        hdBox.setVisibility(View.GONE);
        root.addView(hdBox);
        groupSeg = segmented(root, "By natal point", "By transiting planet", which -> {
            s.groupBy = which == 0 ? Settings.GROUP_NATAL : Settings.GROUP_TRANSITING;
            s.save(a);
            a.refresh();      // also regroups the notifications
        });
        aspectsHeader = section(root, "Active aspects");
        aspectList = column();
        root.addView(aspectList);
        TextView working = text("Working out today's sky…", 15);
        working.setAlpha(0.6f);
        aspectList.addView(working);

        planetsHeader = section(root, "Planets now");
        skyGrid = column();
        root.addView(skyGrid);
        legend = text(TransitEngine.RETRO + " = retrograde", 12);
        legend.setAlpha(0.6f);
        legend.setPadding(0, dp(6), 0, 0);
        root.addView(legend);
        nakNow = text("", 14);
        nakNow.setPadding(0, dp(10), 0, 0);
        root.addView(nakNow);
        return scroll;
    }

    /** What the tab shows, worked out off the main thread by {@link #compute}. */
    static final class Data {
        Settings s;
        String skyNow;
        List<TransitEngine.Transit> list;   // null when there's no chart to check yet
        final List<String> cells = new ArrayList<>();
        String nak;                          // null outside the sidereal zodiac
        VedicViews.Today vedic;              // null outside the Vedic system
        HdViews.Today hd;                    // null outside the Human Design system
    }

    /**
     * The slow part of a refresh, for a background thread: finds the aspects (which also updates
     * the notifications and the widget), the "Sky now" lines and where the planets are.
     */
    static Data compute(MainActivity a, long now) {
        Data d = new Data();
        Settings s = Settings.load(a);
        d.s = s;
        d.skyNow = skyNowText(s, now);
        if (s.canRun()) d.list = TransitJobService.runCheck(a);
        double[] pos = TransitEngine.skyPoints(s, now);
        boolean[] retro = TransitEngine.retrograde(s, now);
        for (int i : TransitEngine.movers(s)) d.cells.add(cellD(s, i, pos[i], TransitEngine.canRetro(i) && retro[i]));
        if (s.system() == Settings.SYSTEM_VEDIC) {   // not in HD mode, even with Vedic aspects underneath
            try {
                d.vedic = VedicViews.compute(s, now, true);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "vedic failed", e);
            }
        }
        if (s.system() == Settings.SYSTEM_HD) {
            try {
                d.hd = HdViews.compute(s, now, true);
                d.cells.clear();
                for (int b : new int[]{HumanDesign.SUN, HumanDesign.EARTH, HumanDesign.MOON, HumanDesign.NNODE,
                        HumanDesign.SNODE, HumanDesign.MERCURY, HumanDesign.VENUS, HumanDesign.MARS,
                        HumanDesign.JUPITER, HumanDesign.SATURN, HumanDesign.URANUS, HumanDesign.NEPTUNE,
                        HumanDesign.PLUTO}) {
                    d.cells.add(HumanDesign.BODY_GLYPHS[b] + " " + HdViews.gl(d.hd.sky, b) + "  "
                            + HumanDesign.gateName(d.hd.sky.gate[b]));
                }
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "hd failed", e);
            }
        }
        if (s.zodiac == Settings.SIDEREAL && d.vedic == null && d.hd == null) d.nak = "☽ Moon nakshatra now: " + Ephemeris.nakshatra(pos[Ephemeris.MOON]);
        return d;
    }

    /** Shows what compute found: sky now, the active aspects (grouped like the notifications), the planets now. */
    void show(Data d) {
        styleSegments(groupSeg, s.groupBy == Settings.GROUP_NATAL ? 0 : 1);
        skyNow.setText(d.skyNow);
        showVedic(d.vedic);
        boolean hd = d.hd != null;
        hdBox.setVisibility(hd ? View.VISIBLE : View.GONE);
        if (hd) HdViews.fill(this, hdBox, d.hd, d.s);
        View segRow = (View) groupSeg[0].getParent();
        segRow.setVisibility(hd ? View.GONE : View.VISIBLE);
        aspectsHeader.setVisibility(hd ? View.GONE : View.VISIBLE);
        aspectList.setVisibility(hd ? View.GONE : View.VISIBLE);
        legend.setVisibility(hd ? View.GONE : View.VISIBLE);
        // Vedic mode: the grahas' rows already give each sign and degree, so "Planets now" steps aside,
        // and "who sees what" sits behind its own fold at the end (see showVedic).
        boolean vedic = d.vedic != null;
        planetsHeader.setVisibility(vedic ? View.GONE : View.VISIBLE);
        skyGrid.setVisibility(vedic ? View.GONE : View.VISIBLE);
        if (vedic) {
            legend.setVisibility(View.GONE);
            aspectsHeader.setVisibility(View.GONE);
            boolean open = vedicOpen("sees", false);
            segRow.setVisibility(open ? View.VISIBLE : View.GONE);
            aspectList.setVisibility(open ? View.VISIBLE : View.GONE);
            if (seesHeader != null) seesHeader.setText(seesTitle(d.list, open));
            else lastList = d.list;
        }
        aspectList.removeAllViews();
        aspectsHeader.setText(d.s.aspectMode == Settings.MODE_SKY ? "ASPECTS IN THE SKY"
                : d.s.aspectMode == Settings.MODE_BOTH ? "ACTIVE ASPECTS" : "TRANSITS TO YOUR CHART");
        if (d.list == null) {
            TextView t = text("Set your birth date and time in Settings to see your transits.", 15);
            t.setAlpha(0.8f);
            aspectList.addView(t);
        } else {
            if (d.list.isEmpty()) {
                TextView t = text("Nothing within orb right now.", 15);
                t.setAlpha(0.8f);
                aspectList.addView(t);
            }
            // Same grouping and order as the notifications: most aspects first, then tightest orb
            boolean byNatal = s.groupBy == Settings.GROUP_NATAL;
            for (List<TransitEngine.Transit> g : TransitEngine.group(d.list, byNatal)) {
                aspectList.addView(groupHeader(g, byNatal));
                for (TransitEngine.Transit t : g) aspectList.addView(aspectRow(t, byNatal));
            }
        }
        nakNow.setVisibility(d.nak != null && !vedic ? View.VISIBLE : View.GONE);
        if (d.nak != null) nakNow.setText(d.nak);
        fillGrid(skyGrid, d.cells);
    }

    /**
     * Vedic mode, grouped by how fast things change so the tab needs little scrolling:
     * Today (a two-line Panchang and the Moon) opens by itself; This month (Sun, Mercury, Venus, Mars)
     * and Long-term (the dasha, Jupiter, Saturn, Rahu, Ketu) fold away, each showing its planets'
     * ☽ houses in the header while closed. Each graha is one compact row; a tap opens its details.
     * Who sees what (graha drishti) folds away at the end. Folds remember being opened or closed.
     */
    private TextView seesHeader;

    private static final int[] TODAY = {Ephemeris.MOON};
    private static final int[] MONTH = {Ephemeris.SUN, Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS};
    private static final int[] LONG = {Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.NODE, Ephemeris.KETU};

    private boolean vedicOpen(String key, boolean def) {
        return a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("vfold_" + key, def);
    }

    private void setVedicOpen(String key, boolean open) {
        a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("vfold_" + key, open).apply();
    }

    private void showVedic(VedicViews.Today t) {
        vedicBox.removeAllViews();
        seesHeader = null;
        vedicBox.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) return;
        boolean h24 = android.text.format.DateFormat.is24HourFormat(a);

        // ---- Today ----
        LinearLayout today = fold("Today", "today", true, t.grahas == null ? null : summary(t, TODAY));
        TextView lines = text("", 14);
        lines.setLineSpacing(dp(3), 1f);
        lines.setText(VedicViews.panchangSummary(a, t, h24));
        today.addView(lines);
        TextView full = text("Full Panchang ›", 14);
        full.setTextColor(ACCENT);
        full.setTypeface(Typeface.DEFAULT_BOLD);
        full.setPadding(0, dp(6), 0, dp(4));
        full.setOnClickListener(x -> VedicViews.showPanchang(a, s));
        today.addView(full);
        if (t.grahas == null) {
            TextView none = text("Set your birth date in Settings to see your houses, bindus and dasha.", 14);
            none.setAlpha(0.8f);
            vedicBox.addView(none);
            return;
        }
        addRows(today, t, TODAY);

        // ---- This month ----
        LinearLayout month = fold("This month", "month", false, summary(t, MONTH));
        addRows(month, t, MONTH);

        // ---- Long-term ----
        LinearLayout lng = fold("Long-term", "long", false, summary(t, LONG));
        if (t.dasha != null) {
            SpannableStringBuilder dl = new SpannableStringBuilder(VedicViews.dashaLine(t.dasha));
            dl.setSpan(new ForegroundColorSpan(a.getColor(R.color.widget_gold)), 0, dl.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            dl.setSpan(new StyleSpan(Typeface.BOLD), 0, dl.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            dl.append(" until ").append(VedicViews.date(t.dasha.adEnd));
            TextView dv = text("", 14);
            dv.setText(dl);
            dv.setPadding(0, dp(2), 0, dp(2));
            lng.addView(dv);
        }
        addRows(lng, t, LONG);

        TextView key = text("☽ house from your natal Moon · L from your Lagna · bindus of 8 · "
                + "green good, pink weak, grey blocked by vedha. Tap a planet for more.", 12);
        key.setAlpha(0.6f);
        key.setPadding(0, dp(8), 0, 0);
        vedicBox.addView(key);

        // ---- Who sees what: the drishti list below, behind its own fold ----
        seesHeader = foldHeader("", vedicOpen("sees", false));
        seesHeader.setOnClickListener(x -> {
            boolean open = !vedicOpen("sees", false);
            setVedicOpen("sees", open);
            ((View) groupSeg[0].getParent()).setVisibility(open ? View.VISIBLE : View.GONE);
            aspectList.setVisibility(open ? View.VISIBLE : View.GONE);
            seesHeader.setText(seesTitle(lastList, open));
        });
        vedicBox.addView(seesHeader);
    }

    private List<TransitEngine.Transit> lastList;

    private String seesTitle(List<TransitEngine.Transit> list, boolean open) {
        lastList = list;
        int n = list == null ? 0 : list.size();
        return (open ? "▾  " : "▸  ") + "WHO SEES YOUR CHART" + (list == null ? "" : "  (" + n + ")");
    }

    private TextView foldHeader(String title, boolean open) {
        TextView h = text(title, 12);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        h.setTextColor(ACCENT);
        h.setLetterSpacing(0.08f);
        h.setPadding(0, dp(16), 0, dp(6));
        return h;
    }

    /**
     * A section that folds: an accent header with a chevron (and, while closed, a glance at what's in
     * it), and the body below. Returns the body.
     */
    private LinearLayout fold(String title, String key, boolean def, CharSequence closedGlance) {
        boolean open = vedicOpen(key, def);
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(14), 0, dp(6));
        TextView t = text((open ? "▾  " : "▸  ") + title.toUpperCase(Locale.US), 12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setLetterSpacing(0.08f);
        head.addView(t);
        TextView glance = text("", 13);
        glance.setAlpha(0.75f);
        glance.setGravity(Gravity.END);
        if (closedGlance != null) glance.setText(closedGlance);
        glance.setVisibility(open || closedGlance == null ? View.GONE : View.VISIBLE);
        head.addView(glance, weight1());
        LinearLayout body = column();
        body.setVisibility(open ? View.VISIBLE : View.GONE);
        head.setOnClickListener(x -> {
            boolean now = body.getVisibility() != View.VISIBLE;
            setVedicOpen(key, now);
            body.setVisibility(now ? View.VISIBLE : View.GONE);
            t.setText((now ? "▾  " : "▸  ") + title.toUpperCase(Locale.US));
            glance.setVisibility(now || closedGlance == null ? View.GONE : View.VISIBLE);
        });
        vedicBox.addView(head);
        vedicBox.addView(body);
        return body;
    }

    /** "♂☽2 ♀☽11 …": each planet's glyph and its house from the Moon (or Lagna), for a closed fold. */
    private CharSequence summary(VedicViews.Today t, int[] bodies) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        for (int body : bodies) {
            Vedic.Graha g = VedicViews.graha(t, body);
            if (g == null) continue;
            if (b.length() > 0) b.append("  ");
            b.append(Vedic.glyph(body));
            boolean moon = VedicViews.showMoon(t.v);
            int state = moon ? VedicViews.moonState(t.v, g) : (g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK);
            int at = b.length();
            b.append(moon ? "☽" + g.moonHouse : "L" + g.lagnaHouse);
            b.setSpan(new ForegroundColorSpan(a.getColor(VedicViews.fg(state))), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    private void addRows(LinearLayout into, VedicViews.Today t, int[] bodies) {
        for (int body : bodies) {
            Vedic.Graha g = VedicViews.graha(t, body);
            if (g != null) into.addView(VedicViews.compactRow(this, t.v, g));
        }
    }

    /** The "Sky now" lines: lunar phase, void-of-course Moon, planetary day and hour. */
    private static String skyNowText(Settings s, long now) {
        java.text.DateFormat tm = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
        java.text.DateFormat wd = new java.text.SimpleDateFormat("EEE ", Locale.getDefault());
        java.util.function.LongFunction<String> dayTime = t -> wd.format(new java.util.Date(t)) + tm.format(new java.util.Date(t));
        StringBuilder b = new StringBuilder();
        int ph = Sky.phaseIndex(now);
        b.append(Sky.PHASE_GLYPHS[ph]).append(" ").append(Sky.PHASES[ph]).append(" · ")
                .append(Math.round(Sky.illumination(now) * 100)).append("% lit");
        // next New or Full Moon
        for (Sky.Event e : Sky.lunations(s, now, now + 16L * 86_400_000L, false)) {
            boolean isNew = e.type == Sky.NEW_MOON || e.type == Sky.SOLAR_ECLIPSE;
            b.append("\nNext ").append(isNew ? "● New" : "○ Full").append(" Moon ")
                    .append(dayTime.apply(e.time))
                    .append(e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE ? " (eclipse)" : "");
            break;
        }
        // Void-of-course and the planetary hour are Western ideas: Vedic mode has the Hora in its
        // Panchang, and Human Design has neither.
        if (s.system() != Settings.SYSTEM_WESTERN) return b.toString();
        long[] v = Sky.voidOfCourse(s, now, s.vocModern);
        if (v != null) {
            String sign = Sky.SIGN_NAMES[(int) v[2]];
            if (now >= v[0]) b.append("\n☽ Void of course until ").append(tm.format(new java.util.Date(v[1])))
                    .append(", then enters ").append(sign);
            else b.append("\n☽ Goes void ").append(dayTime.apply(v[0]))
                    .append(" until ").append(tm.format(new java.util.Date(v[1]))).append(" (enters ").append(sign).append(")");
        }
        if (s.hasTimingLocation()) {
            Sky.Hour h = Sky.planetaryHour(now, s.timingLat(), s.timingLon());
            if (h != null) {
                b.append("\n").append(Ephemeris.GLYPHS[h.ruler]).append(" ").append(Ephemeris.NAMES[h.ruler])
                        .append(" hour until ").append(tm.format(new java.util.Date(h.end)))
                        .append(" · ").append(Ephemeris.GLYPHS[h.dayRuler]).append(" ")
                        .append(Ephemeris.NAMES[h.dayRuler]).append(" day");
            } else b.append("\nNo sunrise or sunset here today, so no planetary hours.");
        } else {
            b.append("\nAdd your birthplace or current location in Settings for planetary hours.");
        }
        return b.toString();
    }

    /** Western mode only: the natal final dispositor (soft gold), or -1. */
    private int finalDispositor() {
        return s.system() == Settings.SYSTEM_WESTERN ? s.finalDispositor() : -1;
    }

    /**
     * Western mode: "Plays out through ♃ in your 10th (career)", the natal planet ruling the sign the
     * transiting planet is in (traditional rulers) and that planet's natal house. Null when it can't say.
     */
    private String playsOutThrough(TransitEngine.Transit t) {
        if (s.system() != Settings.SYSTEM_WESTERN || !s.hasBirth() || t.transiting > Ephemeris.PLUTO) return null;
        int ruler = Dispositor.ruler(t.transitLon);
        String line = "Plays out through " + Ephemeris.GLYPHS[ruler].replace("\uFE0E", "") + " " + Ephemeris.NAMES[ruler];
        double[] cusps = TransitEngine.natalCusps(s);
        if (cusps != null) {
            double[] natal = TransitEngine.natalPoints(s);
            int h = Ephemeris.houseOf(natal[ruler], cusps);
            if (h >= 1 && h <= 12) line += " in your " + Ephemeris.ordinal(h) + " (" + Dispositor.HOUSE_WORDS[h] + ")";
        }
        return line;
    }

    /**
     * What a transit means, brief first: the one line it comes down to and where it stands, with the
     * full reading and keywords folded under Details (open with Detailed explanations), and your note.
     */
    private void openNote(TransitEngine.Transit t) {
        String full = Meanings.explain(t);
        int dot = full.indexOf(". ");
        String first = dot > 0 ? full.substring(0, dot + 1) : full;
        String state = t.isExact() ? "Exact now, at its strongest." : t.applying ? "Building toward exact."
                : "Easing off now.";
        LinearLayout col = column();
        col.addView(Brief.text(a, t.symbolTitle(false), 17, Brief.TEXT, true));
        TextView bold = Brief.text(a, first, 16, Brief.TEXT, true);
        bold.setPadding(0, dp(10), 0, dp(2));
        bold.setLineSpacing(dp(2), 1f);
        col.addView(bold);
        col.addView(Brief.text(a, state, 14, Brief.DIM, false));
        String via = playsOutThrough(t);
        if (via != null) {
            TextView vt = Brief.text(a, via, 14, Brief.TEXT, false);
            vt.setPadding(0, dp(4), 0, 0);
            col.addView(vt);
        }
        col.addView(Brief.divider(a));
        Brief.Accordion acc = new Brief.Accordion(s.detailedExplanations);
        col.addView(Brief.fold(a, acc, "Details", "reading, keywords", full + "\n\nKeywords: " + Meanings.of(t)));
        TextView label = Brief.label(a, "Your note (comes back whenever this transit returns)");
        label.setPadding(0, dp(10), 0, dp(2));
        col.addView(label);
        EditText note = new EditText(a);
        note.setText(Meanings.note(a, t));
        note.setHint("What this transit means for you…");
        note.setTextColor(Brief.TEXT);
        note.setHintTextColor(Brief.FAINT);
        note.setMinLines(2);
        note.setGravity(Gravity.TOP);
        col.addView(note);
        LinearLayout buttons = row();
        buttons.setGravity(Gravity.END);
        TextView close = Brief.text(a, "Close", 15, Brief.DIM, true);
        TextView save = Brief.text(a, "Save note", 15, Brief.LILAC, true);
        close.setPadding(dp(12), dp(10), dp(12), dp(6));
        save.setPadding(dp(12), dp(10), 0, dp(6));
        buttons.addView(close);
        buttons.addView(save);
        col.addView(buttons);
        android.app.Dialog d = Brief.sheet(a, col);
        close.setOnClickListener(x -> d.dismiss());
        save.setOnClickListener(x -> {
            Meanings.setNote(a, t, note.getText().toString());
            d.dismiss();
            a.refresh();
        });
    }

    /**
     * Header for one group: the moving planet ("♄ Saturn ℞ · 12°♓03′ · 4th house") or the aspected
     * point ("natal ♂ Mars · 3°♑20′ · 11th house"), with the balance badge and the aspect count.
     */
    private View groupHeader(List<TransitEngine.Transit> g, boolean byNatal) {
        TransitEngine.Transit top = g.get(0);
        int body = byNatal ? top.natal : top.transiting;
        double lon = byNatal ? top.otherLon : top.transitLon;
        boolean r = byNatal ? top.otherRetro : top.retro;
        int house = byNatal ? top.houseB : top.houseA;
        LinearLayout row = row();
        row.setPadding(0, dp(12), 0, dp(2));
        String glyph = Ephemeris.GLYPHS[body].replace("\uFE0E", "");
        SpannableStringBuilder nm = new SpannableStringBuilder((byNatal && !top.sky ? "natal " : ""));
        int gAt = nm.length();
        nm.append(glyph).append(" ").append(Ephemeris.NAMES[body]).append(r ? " " + TransitEngine.RETRO : "");
        if (byNatal && !top.sky && body == finalDispositor()) {
            nm.setSpan(new ForegroundColorSpan(a.getColor(R.color.natal_dispositor)), gAt, gAt + glyph.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView name = text("", 17);
        name.setText(nm);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        row.addView(name);
        String pos = cell(body, lon, r);
        TextView where = text("  " + pos.substring(pos.indexOf(' ') + 1).replace(" " + TransitEngine.RETRO, "")
                + (house > 0 ? " · " + Ephemeris.ordinal(house) + " house" : "")
                + (s.decans == Ephemeris.DECANS_OFF ? "" : " · " + Ephemeris.decanLabel(lon, s.decans)), 13);
        where.setAlpha(0.65f);
        row.addView(where, weight1());
        TextView badge = text(Notifier.balanceSymbol(g) + " " + g.size(), 15);
        badge.setTextColor(ACCENT);
        row.addView(badge);
        return row;
    }

    /** One aspect: colored bar on the left, title and detail on the right. */
    private View aspectRow(TransitEngine.Transit t, boolean byNatal) {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(dp(10), dp(4), 0, dp(8));
        r.setLayoutParams(rlp);

        View bar = new View(a);
        bar.setBackgroundColor(Notifier.aspectColor(t.aspect));
        r.addView(bar, new LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout col = column();
        col.setPadding(dp(12), dp(2), 0, dp(2));
        String tt = byNatal ? t.fromMoverTitle() : t.aspectTitle();
        TextView title = text("", 16);
        SpannableStringBuilder tsb = new SpannableStringBuilder(tt);
        String ng = Ephemeris.GLYPHS[t.natal];
        int nAt = tt.lastIndexOf(ng);
        if (!t.sky && t.natal == finalDispositor() && nAt >= 0) {
            tsb.setSpan(new ForegroundColorSpan(a.getColor(R.color.natal_dispositor)), nAt, nAt + ng.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        title.setText(tsb);
        col.addView(title);
        String when = NotifText.exactWhen(t, x -> NotifText.clockTime(x, System.currentTimeMillis(),
                android.text.format.DateFormat.getTimeFormat(a)));
        String sub = (t.isExact() ? "Exact now · " : "") + t.detail() + (when.isEmpty() ? "" : " · " + when)
                + (s.aspectMode == Settings.MODE_BOTH ? (t.sky ? " · sky" : " · natal") : "");
        TextView detail = text(sub, 13);
        detail.setAlpha(0.7f);
        col.addView(detail);
        if (!t.houses().isEmpty()) {
            TextView houses = text(t.houses(), 13);
            houses.setAlpha(0.7f);
            col.addView(houses);
        }
        String note = Meanings.note(a, t);
        TextView nv = text(note.isEmpty() ? "✎ add a note" : "✎ " + note, 13);
        nv.setAlpha(note.isEmpty() ? 0.4f : 0.85f);
        if (!note.isEmpty()) nv.setTypeface(Typeface.defaultFromStyle(Typeface.ITALIC));
        nv.setTextColor(ACCENT);
        col.addView(nv);
        r.setOnClickListener(v -> openNote(t));
        r.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return r;
    }
}
