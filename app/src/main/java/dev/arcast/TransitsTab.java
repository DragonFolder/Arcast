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
    private TextView aspectsHeader, skyNow, nakNow;
    private LinearLayout aspectList, skyGrid, vedicBox;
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

        section(root, "Planets now");
        skyGrid = column();
        root.addView(skyGrid);
        TextView legend = text(TransitEngine.RETRO + " = retrograde", 12);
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
        if (s.vedicAspects) {
            try {
                d.vedic = VedicViews.compute(s, now, true);
            } catch (RuntimeException e) {
                android.util.Log.e("TransitsTab", "vedic failed", e);
            }
        }
        if (s.zodiac == Settings.SIDEREAL && d.vedic == null) d.nak = "☽ Moon nakshatra now: " + Ephemeris.nakshatra(pos[Ephemeris.MOON]);
        return d;
    }

    /** Shows what compute found: sky now, the active aspects (grouped like the notifications), the planets now. */
    void show(Data d) {
        styleSegments(groupSeg, s.groupBy == Settings.GROUP_NATAL ? 0 : 1);
        skyNow.setText(d.skyNow);
        showVedic(d.vedic);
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
        nakNow.setVisibility(d.nak != null ? View.VISIBLE : View.GONE);
        if (d.nak != null) nakNow.setText(d.nak);
        fillGrid(skyGrid, d.cells);
    }

    /** Vedic mode: today's Panchang, a Full Panchang button and a card for each graha. */
    private void showVedic(VedicViews.Today t) {
        vedicBox.removeAllViews();
        vedicBox.setVisibility(t == null ? View.GONE : View.VISIBLE);
        if (t == null) return;
        section(vedicBox, "Panchang today");
        TextView lines = text("", 14);
        lines.setLineSpacing(dp(3), 1f);
        lines.setText(VedicViews.panchangLines(a, t));
        vedicBox.addView(lines);
        android.widget.Button full = new android.widget.Button(a);
        full.setText("Full Panchang");
        full.setAllCaps(false);
        full.setOnClickListener(x -> VedicViews.showPanchang(a, s));
        vedicBox.addView(full);
        section(vedicBox, "Gochara (from your natal Moon)");
        if (t.grahas == null) {
            TextView none = text("Set your birth date in Settings to see your houses, bindus and dasha.", 15);
            none.setAlpha(0.8f);
            vedicBox.addView(none);
            return;
        }
        for (int body : VedicViews.CARD_ORDER) {
            Vedic.Graha g = VedicViews.graha(t, body);
            if (g != null) vedicBox.addView(VedicViews.card(this, t.v, g));
        }
        TextView key = text("☽ house from your natal Moon · L from your Lagna · bindus of 8 · "
                + "green good, pink weak, grey blocked by vedha. Tap a planet for more.", 12);
        key.setAlpha(0.6f);
        key.setPadding(0, dp(6), 0, 0);
        vedicBox.addView(key);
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

    /** What a transit means, in plain words and keywords, and your own note for it. */
    private void openNote(TransitEngine.Transit t) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView reading = text(Meanings.explain(t), 15);
        reading.setLineSpacing(dp(3), 1f);
        box.addView(reading);
        caption(box, "Keywords");
        TextView meaning = text(Meanings.of(t), 13);
        meaning.setAlpha(0.8f);
        meaning.setLineSpacing(dp(3), 1f);
        box.addView(meaning);
        caption(box, "Your note (comes back whenever this transit returns)");
        EditText note = new EditText(a);
        note.setText(Meanings.note(a, t));
        note.setHint("What this transit means for you…");
        note.setMinLines(3);
        note.setGravity(Gravity.TOP);
        box.addView(note);
        new AlertDialog.Builder(a)
                .setTitle(t.symbolTitle(false))
                .setView(scrolling(box))
                .setPositiveButton("Save", (d, w) -> { Meanings.setNote(a, t, note.getText().toString()); a.refresh(); })
                .setNegativeButton("Close", null)
                .show();
    }

    /** The dialog's content in a scroll view, so the note box stays reachable on small screens. */
    private View scrolling(View content) {
        ScrollView sv = new ScrollView(a);
        sv.addView(content);
        return sv;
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
        TextView name = text((byNatal && !top.sky ? "natal " : "") + Ephemeris.GLYPHS[body].replace("\uFE0E", "") + " "
                + Ephemeris.NAMES[body] + (r ? " " + TransitEngine.RETRO : ""), 17);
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
        TextView title = text(byNatal ? t.fromMoverTitle() : t.aspectTitle(), 16);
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
