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
    private TextView aspectsHeader, planetsHeader, skyNow, nakNow, legend, skyHeader;
    private LinearLayout aspectList, skyGrid, vedicBox, hdBox;
    private TextView[] groupSeg;

    TransitsTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);

        skyHeader = section(root, "Sky now");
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
        BaziViews.Today bazi;                // null outside BaZi
        GkViews.Today gk;                    // null outside Gene Keys
        NumViews.Today num;                  // null outside Numerology
        DmViews.Today dm;                    // null outside Destiny Matrix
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
        if (s.system() == Settings.SYSTEM_BAZI) {
            try {
                d.bazi = BaziViews.compute(s, now);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "bazi failed", e);
            }
        }
        if (s.system() == Settings.SYSTEM_DM) {
            try {
                d.dm = DmViews.compute(s, now);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "destiny matrix failed", e);
            }
        }
        if (s.system() == Settings.SYSTEM_NUM) {
            try {
                d.num = NumViews.compute(s, now);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "numerology failed", e);
            }
        }
        if (s.system() == Settings.SYSTEM_GK) {
            try {
                d.gk = GkViews.compute(s, now);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "gene keys failed", e);
            }
        }
        if (s.zodiac == Settings.SIDEREAL && d.vedic == null && d.hd == null && d.bazi == null && d.gk == null && d.num == null && d.dm == null) d.nak = "☽ Moon nakshatra now: " + Ephemeris.nakshatra(pos[Ephemeris.MOON]);
        return d;
    }

    /** Shows what compute found: sky now, the active aspects (grouped like the notifications), the planets now. */
    void show(Data d) {
        styleSegments(groupSeg, s.groupBy == Settings.GROUP_NATAL ? 0 : 1);
        skyNow.setText(d.skyNow);
        showVedic(d.vedic);
        boolean hd = d.hd != null || d.bazi != null || d.gk != null || d.num != null || d.dm != null;   // HD, BaZi and Gene Keys each fill the same box
        hdBox.setVisibility(hd ? View.VISIBLE : View.GONE);
        if (d.hd != null) HdViews.fill(this, hdBox, d.hd, d.s);
        else if (d.bazi != null) BaziViews.today(this, hdBox, d.bazi);
        else if (d.gk != null) GkViews.today(this, hdBox, d.gk);
        else if (d.num != null) NumViews.today(this, hdBox, d.num);
        else if (d.dm != null) DmViews.today(this, hdBox, d.dm);
        View segRow = (View) groupSeg[0].getParent();
        segRow.setVisibility(hd ? View.GONE : View.VISIBLE);
        aspectsHeader.setVisibility(hd ? View.GONE : View.VISIBLE);
        aspectList.setVisibility(hd ? View.GONE : View.VISIBLE);
        legend.setVisibility(hd ? View.GONE : View.VISIBLE);
        // Human Design mode: the Channels, Centers and Gates views stand alone, so the astrology
        // "Sky now" and the planets grid (the Gates view lists each planet's gate) step aside.
        skyHeader.setVisibility(hd ? View.GONE : View.VISIBLE);
        skyNow.setVisibility(hd ? View.GONE : View.VISIBLE);
        // Vedic mode: the Gochara tab gives each graha's sign and house, so "Planets now" steps aside.
        boolean vedic = d.vedic != null;
        planetsHeader.setVisibility(vedic || hd ? View.GONE : View.VISIBLE);
        skyGrid.setVisibility(vedic || hd ? View.GONE : View.VISIBLE);
        if (vedic) legend.setVisibility(View.GONE);
        dashaMd = vedic && d.vedic.dasha != null ? d.vedic.dasha.md : -1;
        dashaAd = vedic && d.vedic.dasha != null ? d.vedic.dasha.ad : -1;
        aspectList.removeAllViews();
        aspectsHeader.setText(vedic ? "WHO SEES YOUR CHART" : d.s.aspectMode == Settings.MODE_SKY ? "ASPECTS IN THE SKY"
                : d.s.aspectMode == Settings.MODE_BOTH ? "ACTIVE ASPECTS" : "TRANSITS TO YOUR CHART");
        if (d.list == null) {
            TextView t = text("Set your birth date and time in Settings to see your transits.", 15);
            t.setAlpha(0.8f);
            aspectList.addView(t);
        } else {
            if (d.list.isEmpty()) {
                TextView t = text(vedic ? "No graha sees your natal points right now. "
                        + "Gochara shows the houses each one is in." : "Nothing within orb right now.", 15);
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

    /** Dasha lords in Vedic mode (marked on their rows), or -1. */
    private int dashaMd = -1, dashaAd = -1;

    /**
     * Vedic mode: what the planets are doing beyond their houses (those are on the Gochara tab):
     * your dasha, then the sign changes coming up, one compact line each, soonest first. Who sees
     * your chart (graha drishti) follows as the aspect list.
     */
    private void showVedic(VedicViews.Today t) {
        vedicBox.removeAllViews();
        vedicBox.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) return;
        if (t.dasha != null) {
            section(vedicBox, "Your dasha");
            SpannableStringBuilder dl = new SpannableStringBuilder(VedicViews.dashaLine(t.dasha));
            dl.setSpan(new ForegroundColorSpan(a.getColor(R.color.widget_gold)), 0, dl.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            dl.setSpan(new StyleSpan(Typeface.BOLD), 0, dl.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            dl.append(" until ").append(VedicViews.date(t.dasha.adEnd));
            TextView dv = text("", 14);
            dv.setText(dl);
            vedicBox.addView(dv);
        }
        if (t.grahas == null) return;
        List<Vedic.Graha> next = new ArrayList<>();
        for (Vedic.Graha g : t.grahas) if (g.until > t.now) next.add(g);
        if (next.isEmpty()) return;
        next.sort((x, y) -> Long.compare(x.until, y.until));
        section(vedicBox, "Sign changes coming");
        boolean h24 = android.text.format.DateFormat.is24HourFormat(a);
        java.text.SimpleDateFormat soon = new java.text.SimpleDateFormat(h24 ? "EEE d MMM, HH:mm" : "EEE d MMM, h:mm a",
                Locale.getDefault());
        java.text.SimpleDateFormat later = new java.text.SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        for (Vedic.Graha g : next) {
            int to;
            try {
                to = Ephemeris.signOf(Vedic.grahaLons(t.v, g.until + 3_600_000L)[g.body]);
            } catch (RuntimeException e) {
                continue;
            }
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(4));
            SpannableStringBuilder line = new SpannableStringBuilder();
            line.append(Vedic.glyph(g.body)).append(" ").append(Vedic.name(g.body));
            line.setSpan(new StyleSpan(Typeface.BOLD), 0, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.append("  → ").append(Ephemeris.SIGN_GLYPHS[to]).append(" ").append(Sky.SIGN_NAMES[to]);
            TextView name = text("", 15);
            name.setText(line);
            name.setMaxLines(1);
            r.addView(name, weight1());
            boolean withinMonth = g.until - t.now < 30L * 86_400_000L;
            TextView when = text((withinMonth ? soon : later).format(new java.util.Date(g.until)), 13);
            when.setAlpha(0.7f);
            r.addView(when);
            r.setOnClickListener(x -> VedicBrief.planetSheet(a, t.v, g));
            vedicBox.addView(r);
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
        if (!byNatal && body >= 0 && (body == dashaMd || body == dashaAd)) {
            int at = nm.length();
            nm.append(body == dashaMd ? "  dasha lord" : "  sub-period lord");
            nm.setSpan(new ForegroundColorSpan(a.getColor(R.color.widget_gold)), at, nm.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            nm.setSpan(new android.text.style.RelativeSizeSpan(0.7f), at, nm.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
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
