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

/** Three tabs: Transits (what's active now), Chart (natal + transit bi-wheel), Settings. */
public class MainActivity extends Activity {
    private static final int ACCENT = Color.rgb(0x9C, 0x6A, 0xDE);
    private static final int TAB_TRANSITS = 0, TAB_UPCOMING = 1, TAB_CHART = 2, TAB_SETTINGS = 3;

    private Settings s;
    private int tab = TAB_TRANSITS;

    private View transitsPage, upcomingPage, chartPage, settingsPage;
    private TextView tabTransits, tabUpcoming, tabChart, tabSettings;
    // Upcoming tab
    private LinearLayout upcomingList;
    private TextView[] upcomingSeg;
    private int upcomingFilter = 0;      // 0 all, 1 sky, 2 your transits
    private List<Sky.Event> upcoming;
    private long upcomingAt;
    // Sky now (Transits tab)
    private TextView skyNow;
    // Sky timing settings
    private EditText hereField;
    private TextView hereStatus;
    private Button hereFind;
    private double pendingHereLat = Double.NaN, pendingHereLon = Double.NaN;
    private String pendingHerePlace = null;
    private CheckBox nStations, nEclipses, nLunations, nSlowIngress, nQuarters, nFastIngress, nMoonIngress, nVoid, nHour;
    private Spinner vocSpin;
    private Section secTiming;

    // Chart tab
    private ChartView chartView;
    private TextView chartCaption;
    private ColorStateList normalTextColors;

    // Transits tab
    private TextView aspectsHeader;
    private LinearLayout aspectList, skyGrid;

    // Settings tab
    private Button dateBtn, timeBtn, findBtn;
    private EditText zoneField, placeField, latField, lonField, orbPField, orbOField;
    private TextView placeStatus;
    private LinearLayout natalGrid;
    private RadioButton modeNatal, modeSky, modeBoth;
    private CheckBox moonBox;
    private Switch enabledSwitch;
    private CheckBox housesBox, chironBox, minorBox;
    private TextView nakNow, nakNatal;
    private Spinner zodiacSpin, ayanamsaSpin, houseSpin, nodeSpin, notifySpin, decanSpin;
    private TextView[] groupSeg, chartSeg;
    private AspectGridView gridView;
    private Section secBirth, secStyle, secTrack, secNotif;
    private boolean housesTouched;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        s = Settings.load(this);
        buildUi();
        fillFields();
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        if (s.enabled && s.canRun()) TransitJobService.schedule(this);
        if (state != null) tab = state.getInt("tab", TAB_TRANSITS);
        else tab = s.canRun() ? TAB_TRANSITS : TAB_SETTINGS;
        showTab(tab);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    // ---------- small view helpers ----------

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String t, float size) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        return v;
    }

    /** Section heading: small, bold, accent-colored caps. */
    private TextView section(LinearLayout root, String title) {
        TextView t = text(title.toUpperCase(Locale.US), 12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(18), 0, dp(6));
        root.addView(t);
        return t;
    }

    /** Small caption above a field. */
    private TextView caption(LinearLayout root, String t) {
        TextView v = text(t, 12);
        v.setAlpha(0.7f);
        v.setPadding(0, dp(8), 0, 0);
        root.addView(v);
        return v;
    }

    private CheckBox check(LinearLayout root, String label) {
        CheckBox b = new CheckBox(this);
        b.setText(label);
        root.addView(b);
        return b;
    }

    private EditText edit(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setSingleLine(true);
        return e;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private LinearLayout.LayoutParams weight1() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private LinearLayout column() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    /** Fills a two-column grid with the given cells (monospace, so positions line up). */
    private void fillGrid(LinearLayout grid, List<String> cells) {
        grid.removeAllViews();
        for (int i = 0; i < cells.size(); i += 2) {
            LinearLayout r = row();
            for (int j = i; j < i + 2; j++) {
                TextView c = text(j < cells.size() ? cells.get(j) : "", 14);
                c.setTypeface(Typeface.MONOSPACE);
                c.setPadding(0, dp(3), 0, dp(3));
                r.addView(c, weight1());
            }
            grid.addView(r);
        }
    }

    private static String cell(int body, double lon, boolean retro) {
        return Ephemeris.GLYPHS[body].replace("︎", "") + " " + Ephemeris.format(lon).trim()
                + (retro ? " " + TransitEngine.RETRO : "");
    }

    /** A position cell, with its decan on a second line when decans are on. */
    private String cellD(int body, double lon, boolean retro) {
        String d = Ephemeris.decanLabel(lon, s.decans);
        return cell(body, lon, retro) + (d.isEmpty() ? "" : "\n  " + d);
    }

    // ---------- layout ----------

    private void buildUi() {
        LinearLayout outer = column();
        outer.setFitsSystemWindows(true);

        FrameLayout pages = new FrameLayout(this);
        transitsPage = buildTransitsPage();
        upcomingPage = buildUpcomingPage();
        chartPage = buildChartPage();
        settingsPage = buildSettingsPage();
        pages.addView(transitsPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pages.addView(upcomingPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pages.addView(chartPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pages.addView(settingsPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        outer.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(0x40, 0x88, 0x88, 0x88));
        outer.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        LinearLayout tabs = row();
        tabTransits = tabButton("Transits", TAB_TRANSITS);
        tabUpcoming = tabButton("Upcoming", TAB_UPCOMING);
        tabChart = tabButton("Chart", TAB_CHART);
        tabSettings = tabButton("Settings", TAB_SETTINGS);
        tabs.addView(tabTransits, weight1());
        tabs.addView(tabUpcoming, weight1());
        tabs.addView(tabChart, weight1());
        tabs.addView(tabSettings, weight1());
        outer.addView(tabs);

        setContentView(outer);
    }

    private TextView tabButton(String label, int which) {
        TextView t = text(label, 14);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(14), 0, dp(14));
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
            t.setBackgroundResource(tv.resourceId);
        }
        if (normalTextColors == null) normalTextColors = t.getTextColors();
        t.setOnClickListener(v -> showTab(which));
        return t;
    }

    private void showTab(int which) {
        tab = which;
        transitsPage.setVisibility(which == TAB_TRANSITS ? View.VISIBLE : View.GONE);
        upcomingPage.setVisibility(which == TAB_UPCOMING ? View.VISIBLE : View.GONE);
        chartPage.setVisibility(which == TAB_CHART ? View.VISIBLE : View.GONE);
        settingsPage.setVisibility(which == TAB_SETTINGS ? View.VISIBLE : View.GONE);
        styleTab(tabTransits, which == TAB_TRANSITS);
        styleTab(tabUpcoming, which == TAB_UPCOMING);
        styleTab(tabChart, which == TAB_CHART);
        if (which == TAB_UPCOMING) loadUpcoming(false);
        styleTab(tabSettings, which == TAB_SETTINGS);
    }

    private void styleTab(TextView t, boolean selected) {
        if (selected) t.setTextColor(ACCENT); else t.setTextColor(normalTextColors);
        t.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setAlpha(selected ? 1f : 0.7f);
    }

    /** Two-option toggle (pill buttons); returns the two labels so they can be restyled. */
    private TextView[] segmented(LinearLayout root, String a, String b, java.util.function.IntConsumer onPick) {
        LinearLayout box = row();
        box.setPadding(dp(3), dp(3), dp(3), dp(3));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.argb(0x60, Color.red(ACCENT), Color.green(ACCENT), Color.blue(ACCENT)));
        box.setBackground(bg);
        TextView[] out = new TextView[2];
        String[] labels = {a, b};
        for (int i = 0; i < 2; i++) {
            TextView t = text(labels[i], 14);
            t.setGravity(android.view.Gravity.CENTER);
            t.setPadding(dp(8), dp(7), dp(8), dp(7));
            final int which = i;
            t.setOnClickListener(v -> onPick.accept(which));
            box.addView(t, weight1());
            out[i] = t;
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, dp(4));
        root.addView(box, lp);
        return out;
    }

    private void styleSegments(TextView[] seg, int selected) {
        for (int i = 0; i < seg.length; i++) {
            boolean on = i == selected;
            android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
            d.setCornerRadius(dp(17));
            d.setColor(on ? ACCENT : Color.TRANSPARENT);
            seg[i].setBackground(d);
            if (on) seg[i].setTextColor(Color.WHITE); else seg[i].setTextColor(normalTextColors);
            seg[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
    }

    private View buildTransitsPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);

        section(root, "Sky now");
        skyNow = text("", 14);
        skyNow.setLineSpacing(dp(3), 1f);
        root.addView(skyNow);
        groupSeg = segmented(root, "By natal point", "By transiting planet", which -> {
            s.groupBy = which == 0 ? Settings.GROUP_NATAL : Settings.GROUP_TRANSITING;
            s.save(this);
            refresh();      // also regroups the notifications
        });
        aspectsHeader = section(root, "Active aspects");
        aspectList = column();
        root.addView(aspectList);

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

    private View buildUpcomingPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);
        upcomingSeg = segmented3(root, new String[]{"All", "Sky", "My transits"}, which -> {
            upcomingFilter = which;
            styleSegments(upcomingSeg, which);
            showUpcoming();
        });
        TextView hint = text("Next 60 days. Slow planets show when a transit comes into orb, goes exact and "
                + "leaves orb; the Sun to Mars show only the exact day.", 12);
        hint.setAlpha(0.6f);
        hint.setPadding(0, dp(6), 0, dp(4));
        root.addView(hint);
        upcomingList = column();
        root.addView(upcomingList);
        return scroll;
    }

    /** Three-option toggle, same look as segmented(). */
    private TextView[] segmented3(LinearLayout root, String[] labels, java.util.function.IntConsumer onPick) {
        LinearLayout box = row();
        box.setPadding(dp(3), dp(3), dp(3), dp(3));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.argb(0x60, Color.red(ACCENT), Color.green(ACCENT), Color.blue(ACCENT)));
        box.setBackground(bg);
        TextView[] out = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            TextView t = text(labels[i], 14);
            t.setGravity(Gravity.CENTER);
            t.setPadding(dp(6), dp(7), dp(6), dp(7));
            final int which = i;
            t.setOnClickListener(v -> onPick.accept(which));
            box.addView(t, weight1());
            out[i] = t;
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, dp(4));
        root.addView(box, lp);
        return out;
    }

    /** Works out the next 60 days in the background (it takes a moment), then shows them. */
    private void loadUpcoming(boolean force) {
        if (upcomingList == null) return;
        styleSegments(upcomingSeg, upcomingFilter);
        long now = System.currentTimeMillis();
        if (!force && upcoming != null && now - upcomingAt < 15 * 60_000L) { showUpcoming(); return; }
        upcomingList.removeAllViews();
        TextView wait = text("Working out the next 60 days…", 14);
        wait.setAlpha(0.7f);
        upcomingList.addView(wait);
        final Settings snap = Settings.load(this);
        new Thread(() -> {
            List<Sky.Event> list = Sky.upcoming(snap, now - 6 * 3_600_000L, now + 60L * 86_400_000L);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                upcoming = list;
                upcomingAt = now;
                showUpcoming();
            });
        }).start();
    }

    private void showUpcoming() {
        if (upcoming == null) return;
        upcomingList.removeAllViews();
        java.text.DateFormat day = new java.text.SimpleDateFormat("EEE d MMM", Locale.getDefault());
        java.text.DateFormat tm = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
        String lastDay = "";
        long now = System.currentTimeMillis();
        int shown = 0;
        for (Sky.Event e : upcoming) {
            if (upcomingFilter == 1 && !e.isSky()) continue;
            if (upcomingFilter == 2 && e.isSky()) continue;
            String d = day.format(new java.util.Date(e.time));
            if (!d.equals(lastDay)) {
                TextView h = section(upcomingList, d);
                if (lastDay.isEmpty()) h.setPadding(0, dp(8), 0, dp(6));
                lastDay = d;
            }
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(6));
            r.setGravity(Gravity.TOP);
            TextView t = text(tm.format(new java.util.Date(e.time)), 13);
            t.setAlpha(e.time < now ? 0.4f : 0.7f);
            t.setTypeface(Typeface.MONOSPACE);
            r.addView(t, new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = column();
            TextView sym = text(e.symbols(), 16);
            col.addView(sym);
            TextView words = text(e.text(), 13);
            words.setAlpha(0.7f);
            col.addView(words);
            r.addView(col, weight1());
            if (e.type == Sky.STATION_R || e.type == Sky.STATION_D || e.type == Sky.SOLAR_ECLIPSE
                    || e.type == Sky.LUNAR_ECLIPSE || e.touches >= 0) sym.setTextColor(ACCENT);
            upcomingList.addView(r);
            shown++;
        }
        if (shown == 0) {
            TextView t = text(upcomingFilter == 2 && !s.hasBirth()
                    ? "Set your birth date in Settings to see your transits."
                    : "Nothing in the next 60 days.", 14);
            t.setAlpha(0.7f);
            upcomingList.addView(t);
        }
    }

    /** The "Sky now" lines: lunar phase, void-of-course Moon, planetary day and hour. */
    private void refreshSkyNow(long now) {
        java.text.DateFormat tm = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
        java.text.DateFormat dt = new java.text.SimpleDateFormat("EEE HH:mm", Locale.getDefault());
        StringBuilder b = new StringBuilder();
        int ph = Sky.phaseIndex(now);
        b.append(Sky.PHASE_GLYPHS[ph]).append(" ").append(Sky.PHASES[ph]).append(" · ")
                .append(Math.round(Sky.illumination(now) * 100)).append("% lit");
        // next New or Full Moon
        for (Sky.Event e : Sky.lunations(s, now, now + 16L * 86_400_000L, false)) {
            boolean isNew = e.type == Sky.NEW_MOON || e.type == Sky.SOLAR_ECLIPSE;
            b.append("\nNext ").append(isNew ? "● New" : "○ Full").append(" Moon ")
                    .append(dt.format(new java.util.Date(e.time)))
                    .append(e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE ? " (eclipse)" : "");
            break;
        }
        long[] v = Sky.voidOfCourse(s, now, s.vocModern);
        if (v != null) {
            String sign = Sky.SIGN_NAMES[(int) v[2]];
            if (now >= v[0]) b.append("\n☽ Void of course until ").append(tm.format(new java.util.Date(v[1])))
                    .append(", then enters ").append(sign);
            else b.append("\n☽ Goes void ").append(dt.format(new java.util.Date(v[0])))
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
        skyNow.setText(b.toString());
    }

    /** Meaning keywords and your own note for one transit. */
    private void openNote(TransitEngine.Transit t) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(8), dp(20), 0);
        TextView meaning = text(Meanings.of(t), 14);
        meaning.setLineSpacing(dp(3), 1f);
        box.addView(meaning);
        caption(box, "Your note (comes back whenever this transit returns)");
        EditText note = new EditText(this);
        note.setText(Meanings.note(this, t));
        note.setHint("What this transit means for you…");
        note.setMinLines(3);
        note.setGravity(Gravity.TOP);
        box.addView(note);
        new AlertDialog.Builder(this)
                .setTitle(t.symbolTitle(false))
                .setView(box)
                .setPositiveButton("Save", (d, w) -> { Meanings.setNote(this, t, note.getText().toString()); refresh(); })
                .setNegativeButton("Close", null)
                .show();
    }

    private View buildChartPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        root.setPadding(dp(12), dp(12), dp(12), dp(20));
        scroll.addView(root);
        chartSeg = segmented(root, "Wheel", "Grid", which -> {
            s.chartGrid = which == 1;
            s.save(this);
            refresh();
        });
        chartView = new ChartView(this);
        chartView.setForeground(new TextView(this).getCurrentTextColor()); // theme's text color
        root.addView(chartView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        gridView = new AspectGridView(this);
        gridView.setForeground(new TextView(this).getCurrentTextColor());
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.setMargins(0, dp(8), 0, 0);
        root.addView(gridView, glp);
        chartCaption = text("", 13);
        chartCaption.setAlpha(0.75f);
        chartCaption.setPadding(dp(8), dp(10), dp(8), 0);
        root.addView(chartCaption);
        return scroll;
    }

    /** A collapsible settings section: tappable title with a one-line summary, and a body. */
    private static final class Section {
        LinearLayout body;
        TextView summary;
    }

    private Section collapsible(LinearLayout root, String title, boolean open) {
        Section sec = new Section();
        LinearLayout header = column();
        header.setPadding(0, dp(14), 0, dp(10));
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
            header.setBackgroundResource(tv.resourceId);
        }
        LinearLayout titleRow = row();
        TextView t = text(title, 17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        titleRow.addView(t, weight1());
        TextView chevron = text(open ? "▾" : "▸", 17);
        chevron.setTextColor(ACCENT);
        titleRow.addView(chevron);
        header.addView(titleRow);
        sec.summary = text("", 13);
        sec.summary.setAlpha(0.65f);
        header.addView(sec.summary);
        sec.body = column();
        sec.body.setPadding(0, 0, 0, dp(12));
        sec.body.setVisibility(open ? View.VISIBLE : View.GONE);
        header.setOnClickListener(v -> {
            boolean nowOpen = sec.body.getVisibility() != View.VISIBLE;
            sec.body.setVisibility(nowOpen ? View.VISIBLE : View.GONE);
            chevron.setText(nowOpen ? "▾" : "▸");
        });
        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(0x30, 0x88, 0x88, 0x88));
        root.addView(header);
        root.addView(sec.body);
        root.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return sec;
    }

    private View buildSettingsPage() {
        LinearLayout page = column();
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(12));
        scroll.addView(root);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ===== 1. Your birth chart (open until birth data is saved) =====
        secBirth = collapsible(root, "Your birth chart", !s.hasBirth());
        LinearLayout b = secBirth.body;
        caption(b, "Date & local time");
        LinearLayout dt = row();
        dateBtn = new Button(this);
        timeBtn = new Button(this);
        dt.addView(dateBtn, weight1());
        dt.addView(timeBtn, weight1());
        b.addView(dt);
        dateBtn.setOnClickListener(v -> new DatePickerDialog(this, (picker, y, m, d) -> {
            s.year = y; s.month = m + 1; s.day = d; fillButtons();
        }, s.year, s.month - 1, s.day).show());
        timeBtn.setOnClickListener(v -> new TimePickerDialog(this, (picker, h, mi) -> {
            s.hour = h; s.minute = mi; fillButtons();
        }, s.hour, s.minute, true).show());

        caption(b, "Time zone");
        zoneField = edit("e.g. Asia/Manila", InputType.TYPE_CLASS_TEXT);
        b.addView(zoneField);

        caption(b, "Birthplace (optional – adds houses, Ascendant & Midheaven)");
        LinearLayout placeRow = row();
        placeField = edit("e.g. Quezon City, Philippines",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        placeRow.addView(placeField, weight1());
        findBtn = new Button(this);
        findBtn.setText("Find");
        findBtn.setOnClickListener(v -> findPlace());
        placeRow.addView(findBtn);
        b.addView(placeRow);
        placeStatus = text("", 12);
        placeStatus.setAlpha(0.8f);
        b.addView(placeStatus);

        LinearLayout coords = row();
        int dec = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        latField = edit("Latitude (N +)", dec);
        lonField = edit("Longitude (E +)", dec);
        coords.addView(latField, weight1());
        coords.addView(lonField, weight1());
        b.addView(coords);

        caption(b, "Your natal chart");
        natalGrid = column();
        natalGrid.setPadding(0, dp(4), 0, 0);
        b.addView(natalGrid);
        nakNatal = text("", 13);
        nakNatal.setAlpha(0.8f);
        nakNatal.setPadding(0, dp(4), 0, 0);
        b.addView(nakNatal);

        // ===== 2. Chart style =====
        secStyle = collapsible(root, "Chart style", false);
        LinearLayout cs = secStyle.body;
        LinearLayout presets = row();
        Button western = new Button(this);
        western.setText("Western defaults");
        Button vedic = new Button(this);
        vedic.setText("Vedic defaults");
        presets.addView(western, weight1());
        presets.addView(vedic, weight1());
        cs.addView(presets);
        caption(cs, "Zodiac");
        zodiacSpin = spinner(new String[]{"Tropical", "Sidereal"});
        cs.addView(zodiacSpin);
        caption(cs, "Ayanamsa (sidereal zodiac only)");
        ayanamsaSpin = spinner(Ephemeris.AYANAMSA_NAMES);
        cs.addView(ayanamsaSpin);
        caption(cs, "House system");
        houseSpin = spinner(Ephemeris.HOUSE_SYSTEMS);
        cs.addView(houseSpin);
        caption(cs, "Lunar node");
        nodeSpin = spinner(new String[]{"Mean node", "True node"});
        cs.addView(nodeSpin);
        caption(cs, "Decans (shown in the app only)");
        decanSpin = spinner(Ephemeris.DECAN_SYSTEMS);
        cs.addView(decanSpin);
        zodiacSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                updateAyanamsaEnabled();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        western.setOnClickListener(v -> {
            zodiacSpin.setSelection(Settings.TROPICAL);
            houseSpin.setSelection(Ephemeris.PLACIDUS);
            nodeSpin.setSelection(0);
            if (decanSpin.getSelectedItemPosition() != Ephemeris.DECANS_OFF) decanSpin.setSelection(Ephemeris.DECANS_CHALDEAN);
            Toast.makeText(this, "Tropical, Placidus, mean node – tap Save to apply", Toast.LENGTH_SHORT).show();
        });
        vedic.setOnClickListener(v -> {
            zodiacSpin.setSelection(Settings.SIDEREAL);
            ayanamsaSpin.setSelection(0);
            houseSpin.setSelection(Ephemeris.WHOLE_SIGN);
            nodeSpin.setSelection(0);
            if (decanSpin.getSelectedItemPosition() != Ephemeris.DECANS_OFF) decanSpin.setSelection(Ephemeris.DECANS_DREKKANA);
            Toast.makeText(this, "Sidereal (Lahiri), Whole Sign, mean node – tap Save to apply", Toast.LENGTH_SHORT).show();
        });

        // ===== 3. What to track =====
        secTrack = collapsible(root, "What to track", false);
        LinearLayout tr = secTrack.body;
        caption(tr, "Aspects");
        RadioGroup modes = new RadioGroup(this);
        modeNatal = radio(modes, "Transits to my natal chart");
        modeSky = radio(modes, "Planets in the sky to each other");
        modeBoth = radio(modes, "Both");
        tr.addView(modes);
        // Until you pick yourself, houses in notifications follow the mode (off for sky-only).
        modes.setOnCheckedChangeListener((g, id) -> {
            if (!housesTouched && s.housesInNotif == -1 && housesBox != null) {
                housesBox.setChecked(id != modeSky.getId());
            }
        });
        caption(tr, "Bodies and extras");
        moonBox = new CheckBox(this);
        moonBox.setText("The Moon (notifications: exact alerts only)");
        tr.addView(moonBox);
        chironBox = new CheckBox(this);
        chironBox.setText("Chiron ⚷");
        tr.addView(chironBox);
        minorBox = new CheckBox(this);
        minorBox.setText("Minor aspects ⚻ ⚺ ∠ ⚼ (half orb)");
        tr.addView(minorBox);

        caption(tr, "Orbs (°)");
        LinearLayout orbs = row();
        LinearLayout o1 = column();
        LinearLayout o2 = column();
        TextView l1 = text("Sun – Mars", 12); l1.setAlpha(0.7f); o1.addView(l1);
        TextView l2 = text("Jupiter – Pluto, Chiron", 12); l2.setAlpha(0.7f); o2.addView(l2);
        int num = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL;
        orbPField = edit("1.0", num); o1.addView(orbPField);
        orbOField = edit("1.5", num); o2.addView(orbOField);
        orbs.addView(o1, weight1());
        orbs.addView(o2, weight1());
        tr.addView(orbs);

        // ===== 4. Sky timing =====
        secTiming = collapsible(root, "Sky timing", false);
        LinearLayout tm = secTiming.body;
        caption(tm, "Where you are now (for sunrise, sunset and planetary hours)");
        LinearLayout hereRow = row();
        hereField = edit("City or town (blank = your birthplace)", InputType.TYPE_CLASS_TEXT);
        hereRow.addView(hereField, weight1());
        hereFind = new Button(this);
        hereFind.setText("Find");
        hereRow.addView(hereFind);
        tm.addView(hereRow);
        hereStatus = text("", 12);
        hereStatus.setAlpha(0.75f);
        tm.addView(hereStatus);
        Button useBirth = new Button(this);
        useBirth.setText("Use my birthplace");
        tm.addView(useBirth);
        hereFind.setOnClickListener(v -> findHere());
        useBirth.setOnClickListener(v -> {
            pendingHereLat = Double.NaN;
            pendingHereLon = Double.NaN;
            pendingHerePlace = "";
            hereField.setText("");
            hereStatus.setText("Using your birthplace – tap Save to apply");
        });
        caption(tm, "Void-of-course Moon counts aspects to");
        vocSpin = spinner(new String[]{"Sun to Pluto (modern)", "Sun to Saturn (traditional)"});
        tm.addView(vocSpin);

        // ===== 5. Notifications =====
        secNotif = collapsible(root, "Notifications", false);
        LinearLayout nt = secNotif.body;
        enabledSwitch = new Switch(this);
        enabledSwitch.setText("Show aspects in the status bar");
        enabledSwitch.setPadding(0, dp(4), 0, dp(4));
        nt.addView(enabledSwitch);
        caption(nt, "Notify when an aspect is within");
        notifySpin = spinner(Settings.NOTIFY_LABELS);
        nt.addView(notifySpin);
        TextView notifyHint = text("The Transits tab still lists everything within the full orb. "
                + "Exact alerts always come through.", 12);
        notifyHint.setAlpha(0.65f);
        nt.addView(notifyHint);
        housesBox = new CheckBox(this);
        housesBox.setText("Show natal houses in notifications (needs birthplace)");
        housesBox.setOnClickListener(v -> housesTouched = true);
        nt.addView(housesBox);
        caption(nt, "Also notify about (frequent ones start off)");
        nStations = check(nt, "Stations: planets turning retrograde or direct (about 15 a year)");
        nEclipses = check(nt, "Eclipses (4–6 a year)");
        nLunations = check(nt, "New and Full Moons (twice a month)");
        nSlowIngress = check(nt, "Jupiter to Pluto and Chiron changing sign (a few a year)");
        nQuarters = check(nt, "Quarter Moons (twice a month)");
        nFastIngress = check(nt, "Sun to Mars changing sign (about weekly)");
        nMoonIngress = check(nt, "Moon changing sign (every 2–3 days)");
        nVoid = check(nt, "Moon void of course, shown while it lasts (every 2–3 days)");
        nHour = check(nt, "Planetary hour, always shown (changes hourly; needs a location)");
        TextView legend = text("One status-bar icon per group (moving planet or natal point), the busiest first. "
                + "Its corner shows the aspect, "
                + "or when it makes several: ● all hard  ○ all soft  ◐ mixed  ⊙ conjunctions/quincunxes only. "
                + "The Moon only sends exact alerts.", 12);
        legend.setAlpha(0.65f);
        legend.setPadding(0, dp(8), 0, 0);
        nt.addView(legend);

        // Save stays pinned under the scrolling settings.
        Button save = new Button(this);
        save.setText("Save");
        save.setOnClickListener(v -> saveAndCheck());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(4), dp(16), dp(8));
        page.addView(save, lp);
        return page;
    }

    /** One-line summaries under each settings section title. */
    private void updateSummaries() {
        if (secBirth == null) return;
        String place = !s.place.isEmpty() ? s.place
                : s.hasLocation() ? String.format(Locale.US, "%.2f, %.2f", s.latitude, s.longitude) : "no birthplace";
        secBirth.summary.setText(s.hasBirth()
                ? String.format(Locale.US, "%04d-%02d-%02d %02d:%02d · %s", s.year, s.month, s.day, s.hour, s.minute, place)
                : "Not set yet – start here");
        secStyle.summary.setText(s.chartStyle());
        String mode = s.aspectMode == Settings.MODE_SKY ? "Sky aspects"
                : s.aspectMode == Settings.MODE_BOTH ? "Natal + sky" : "Transits to natal";
        secTrack.summary.setText(mode + (s.includeMoon ? " · Moon" : "") + (s.includeChiron ? " · Chiron" : "")
                + (s.minorAspects ? " · minor aspects" : "")
                + String.format(Locale.US, " · orbs %s° / %s°", trim(s.orbPersonal), trim(s.orbOuter)));
        secTiming.summary.setText((s.hasHere() ? s.herePlace : s.hasLocation() ? "Birthplace" : "No location")
                + " · void: " + (s.vocModern ? "Sun–Pluto" : "Sun–Saturn"));
        secNotif.summary.setText(!s.enabled ? "Off"
                : "On · within " + Settings.NOTIFY_LABELS[s.notifyOrb]
                + (s.groupBy == Settings.GROUP_NATAL ? " · by natal point" : " · by transiting planet")
                + (s.showHousesInNotif() ? " · houses" : ""));
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    private Spinner spinner(String[] items) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        return sp;
    }

    private void updateAyanamsaEnabled() {
        boolean sidereal = zodiacSpin.getSelectedItemPosition() == Settings.SIDEREAL;
        ayanamsaSpin.setEnabled(sidereal);
        ayanamsaSpin.setAlpha(sidereal ? 1f : 0.4f);
    }

    private RadioButton radio(RadioGroup group, String label) {
        RadioButton b = new RadioButton(this);
        b.setId(View.generateViewId());
        b.setText(label);
        group.addView(b);
        return b;
    }

    // ---------- birthplace search ----------

    private void findPlace() {
        String q = placeField.getText().toString().trim();
        if (q.isEmpty()) {
            Toast.makeText(this, "Type a city or town first.", Toast.LENGTH_SHORT).show();
            return;
        }
        findBtn.setEnabled(false);
        placeStatus.setText("Searching…");
        new Thread(() -> {
            List<Geo.Place> found;
            String error = null;
            try {
                found = Geo.search(getApplicationContext(), q);
            } catch (Exception e) {
                found = new ArrayList<>();
                error = "Couldn't search right now – check your internet connection.";
            }
            final List<Geo.Place> results = found;
            final String err = error;
            runOnUiThread(() -> showPlaces(q, results, err));
        }).start();
    }

    private void findHere() {
        String q = hereField.getText().toString().trim();
        if (q.isEmpty()) { Toast.makeText(this, "Type a city or town first.", Toast.LENGTH_SHORT).show(); return; }
        hereFind.setEnabled(false);
        hereStatus.setText("Searching…");
        new Thread(() -> {
            List<Geo.Place> found;
            String error = null;
            try { found = Geo.search(getApplicationContext(), q); }
            catch (Exception e) { found = new ArrayList<>(); error = "Couldn't search right now – check your internet connection."; }
            final List<Geo.Place> results = found;
            final String err = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                hereFind.setEnabled(true);
                if (err != null) { hereStatus.setText(err); return; }
                if (results.isEmpty()) { hereStatus.setText("No match for “" + q + "”."); return; }
                if (results.size() == 1) { useHere(results.get(0)); return; }
                String[] labels = new String[results.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = results.get(i).label;
                new AlertDialog.Builder(this).setTitle("Which one?")
                        .setItems(labels, (d, i) -> useHere(results.get(i)))
                        .setNegativeButton("Cancel", null).show();
            });
        }).start();
    }

    private void useHere(Geo.Place p) {
        pendingHereLat = p.lat;
        pendingHereLon = p.lon;
        pendingHerePlace = p.label;
        hereStatus.setText("📍 " + p.label + " – tap Save to apply");
    }

    private void showPlaces(String query, List<Geo.Place> results, String error) {
        if (isFinishing() || isDestroyed()) return;
        findBtn.setEnabled(true);
        if (error != null) { placeStatus.setText(error); return; }
        if (results.isEmpty()) {
            placeStatus.setText("No match for “" + query + "”. Try adding the province or country.");
            return;
        }
        if (results.size() == 1) { usePlace(results.get(0)); return; }
        String[] labels = new String[results.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = results.get(i).label;
        placeStatus.setText("");
        new AlertDialog.Builder(this)
                .setTitle("Which one?")
                .setItems(labels, (d, i) -> usePlace(results.get(i)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void usePlace(Geo.Place p) {
        latField.setText(String.format(Locale.US, "%.4f", p.lat));
        lonField.setText(String.format(Locale.US, "%.4f", p.lon));
        placeStatus.setText(String.format(Locale.US, "📍 %s – tap Save to apply", p.label));
    }

    // ---------- data ----------

    private void fillButtons() {
        dateBtn.setText(String.format(Locale.US, "%04d-%02d-%02d", s.year, s.month, s.day));
        timeBtn.setText(String.format(Locale.US, "%02d:%02d", s.hour, s.minute));
    }

    private void fillFields() {
        fillButtons();
        zoneField.setText(s.zoneId);
        placeField.setText(s.place);
        if (s.hasLocation()) {
            latField.setText(String.valueOf(s.latitude));
            lonField.setText(String.valueOf(s.longitude));
        }
        orbPField.setText(String.valueOf(s.orbPersonal));
        orbOField.setText(String.valueOf(s.orbOuter));
        moonBox.setChecked(s.includeMoon);
        chironBox.setChecked(s.includeChiron);
        minorBox.setChecked(s.minorAspects);
        enabledSwitch.setChecked(s.enabled);
        if (s.aspectMode == Settings.MODE_SKY) modeSky.setChecked(true);
        else if (s.aspectMode == Settings.MODE_BOTH) modeBoth.setChecked(true);
        else modeNatal.setChecked(true);
        housesBox.setChecked(s.showHousesInNotif());
        zodiacSpin.setSelection(s.zodiac);
        ayanamsaSpin.setSelection(s.ayanamsa);
        houseSpin.setSelection(s.houseSystem);
        decanSpin.setSelection(s.decans);
        nodeSpin.setSelection(s.trueNode ? 1 : 0);
        notifySpin.setSelection(s.notifyOrb);
        nStations.setChecked(s.notifStations);
        nEclipses.setChecked(s.notifEclipses);
        nLunations.setChecked(s.notifLunations);
        nSlowIngress.setChecked(s.notifSlowIngress);
        nQuarters.setChecked(s.notifQuarters);
        nFastIngress.setChecked(s.notifFastIngress);
        nMoonIngress.setChecked(s.notifMoonIngress);
        nVoid.setChecked(s.notifVoid);
        nHour.setChecked(s.notifHour);
        vocSpin.setSelection(s.vocModern ? 0 : 1);
        hereField.setText(s.herePlace);
        hereStatus.setText(s.hasHere() ? "📍 " + s.herePlace : "Using your birthplace");
        updateAyanamsaEnabled();
        updateSummaries();
    }

    private static double parseOr(String text, double fallback) {
        try { return Double.parseDouble(text.trim()); } catch (Exception e) { return fallback; }
    }

    private void saveAndCheck() {
        s.zoneId = zoneField.getText().toString().trim();
        try {
            s.recomputeUtc();
        } catch (Exception e) {
            Toast.makeText(this, "Unknown time zone “" + s.zoneId + "”. Use a name like Asia/Manila.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        double lat = parseOr(latField.getText().toString(), Double.NaN);
        double lon = parseOr(lonField.getText().toString(), Double.NaN);
        if (!Double.isNaN(lat) && (lat < -89 || lat > 89)) lat = Double.NaN;
        if (!Double.isNaN(lon) && (lon < -180 || lon > 180)) lon = Double.NaN;
        s.latitude = lat;
        s.longitude = lon;
        s.place = placeField.getText().toString().trim();
        s.orbPersonal = Math.max(0.1, Math.min(10, parseOr(orbPField.getText().toString(), 1.0)));
        s.orbOuter = Math.max(0.1, Math.min(10, parseOr(orbOField.getText().toString(), 1.5)));
        s.includeMoon = moonBox.isChecked();
        s.includeChiron = chironBox.isChecked();
        s.minorAspects = minorBox.isChecked();
        s.enabled = enabledSwitch.isChecked();
        s.aspectMode = modeSky.isChecked() ? Settings.MODE_SKY
                : modeBoth.isChecked() ? Settings.MODE_BOTH : Settings.MODE_NATAL;
        if (housesTouched) s.housesInNotif = housesBox.isChecked() ? 1 : 0;
        s.zodiac = zodiacSpin.getSelectedItemPosition();
        s.ayanamsa = ayanamsaSpin.getSelectedItemPosition();
        s.houseSystem = houseSpin.getSelectedItemPosition();
        s.decans = decanSpin.getSelectedItemPosition();
        s.trueNode = nodeSpin.getSelectedItemPosition() == 1;
        s.notifyOrb = notifySpin.getSelectedItemPosition();
        s.notifStations = nStations.isChecked();
        s.notifEclipses = nEclipses.isChecked();
        s.notifLunations = nLunations.isChecked();
        s.notifSlowIngress = nSlowIngress.isChecked();
        s.notifQuarters = nQuarters.isChecked();
        s.notifFastIngress = nFastIngress.isChecked();
        s.notifMoonIngress = nMoonIngress.isChecked();
        s.notifVoid = nVoid.isChecked();
        s.notifHour = nHour.isChecked();
        s.vocModern = vocSpin.getSelectedItemPosition() == 0;
        if (pendingHerePlace != null) {
            s.hereLat = pendingHereLat;
            s.hereLon = pendingHereLon;
            s.herePlace = pendingHerePlace;
            pendingHerePlace = null;
        }
        upcoming = null;      // settings may change the timeline
        s.save(this);

        if (s.enabled && s.canRun()) TransitJobService.schedule(this);
        else TransitJobService.cancel(this);
        refresh();
        updateSummaries();
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
        showTab(TAB_TRANSITS);
    }

    private void refresh() {
        long now = System.currentTimeMillis();

        // Active aspects
        styleSegments(groupSeg, s.groupBy == Settings.GROUP_NATAL ? 0 : 1);
        refreshSkyNow(now);
        if (tab == TAB_UPCOMING) loadUpcoming(false);
        aspectList.removeAllViews();
        aspectsHeader.setText(s.aspectMode == Settings.MODE_SKY ? "ASPECTS IN THE SKY"
                : s.aspectMode == Settings.MODE_BOTH ? "ACTIVE ASPECTS" : "TRANSITS TO YOUR CHART");
        if (!s.canRun()) {
            TextView t = text("Set your birth date and time in Settings to see your transits.", 15);
            t.setAlpha(0.8f);
            aspectList.addView(t);
        } else {
            List<TransitEngine.Transit> list = TransitJobService.runCheck(this);
            if (list.isEmpty()) {
                TextView t = text("Nothing within orb right now.", 15);
                t.setAlpha(0.8f);
                aspectList.addView(t);
            }
            // Same grouping and order as the notifications: most aspects first, then tightest orb
            boolean byNatal = s.groupBy == Settings.GROUP_NATAL;
            for (List<TransitEngine.Transit> g : TransitEngine.group(list, byNatal)) {
                aspectList.addView(groupHeader(g, byNatal));
                for (TransitEngine.Transit t : g) aspectList.addView(aspectRow(t, byNatal));
            }
        }

        // Planets now
        double[] pos = TransitEngine.skyPoints(s, now);
        boolean[] retro = TransitEngine.retrograde(s, now);
        List<String> cells = new ArrayList<>();
        for (int i : TransitEngine.movers(s)) cells.add(cellD(i, pos[i], retro[i]));
        boolean sidereal = s.zodiac == Settings.SIDEREAL;
        nakNow.setVisibility(sidereal ? View.VISIBLE : View.GONE);
        if (sidereal) nakNow.setText("☽ Moon nakshatra now: " + Ephemeris.nakshatra(pos[Ephemeris.MOON]));
        fillGrid(skyGrid, cells);

        // Chart tab: natal inside, now outside, lines for transits to natal points within orb
        double[] natalPts = s.hasBirth() ? TransitEngine.natalPoints(s) : null;
        boolean[] natalRetroNow = s.hasBirth() ? TransitEngine.retrograde(s, s.birthUtcMillis) : null;
        double[] cusps = TransitEngine.natalCusps(s);
        List<TransitEngine.Transit> chartAspects = new ArrayList<>();
        if (s.hasBirth()) {
            int mode = s.aspectMode;
            boolean moon = s.includeMoon;
            s.aspectMode = Settings.MODE_NATAL;
            s.includeMoon = true;       // the Moon is on the wheel, so show its aspects too
            chartAspects = TransitEngine.find(s, now);
            s.aspectMode = mode;
            s.includeMoon = moon;
        }
        chartView.setDecans(s.decans);
        chartView.setData(natalPts, natalRetroNow, cusps, pos, retro, chartAspects);
        String time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(now));
        styleSegments(chartSeg, s.chartGrid ? 1 : 0);
        chartView.setVisibility(s.chartGrid ? View.GONE : View.VISIBLE);
        gridView.setVisibility(s.chartGrid && s.hasBirth() ? View.VISIBLE : View.GONE);
        if (s.chartGrid) {
            List<Integer> cols = new ArrayList<>();
            if (natalPts != null) {
                for (int b : new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, Ephemeris.CHIRON, Ephemeris.ASC, Ephemeris.MC}) {
                    if (b < natalPts.length && !Double.isNaN(natalPts[b])) cols.add(b);
                }
            }
            int[] colArr = new int[cols.size()];
            for (int k = 0; k < colArr.length; k++) colArr[k] = cols.get(k);
            gridView.setData(TransitEngine.movers(s), retro, colArr, chartAspects);
            chartCaption.setText(s.hasBirth()
                    ? "Rows: the planets now, as of " + time + " · Columns: your natal points\n"
                    + "Each cell: the aspect and its orb (a = applying, s = separating). "
                    + "Red hard, blue soft; a stronger tint means exact. Swipe sideways for more columns.\n" + s.chartStyle()
                    : "Set your birth date in Settings to see the aspect grid.");
        } else {
            chartCaption.setText((s.hasBirth() ? "Inner ring: your natal chart (white)\n" : "Set your birth date in Settings to see your natal chart.\n")
                    + "Outer ring: the planets now, as of " + time + " (purple)\n"
                    + (s.hasBirth() ? "Lines: transits within orb (red hard, blue soft, violet dot = conjunction)\n" : "")
                    + (s.decans != Ephemeris.DECANS_OFF ? "Outer band: decan rulers (" + Ephemeris.DECAN_SYSTEMS[s.decans] + ")\n" : "")
                    + (cusps == null ? "Add your birthplace in Settings to see houses and your Ascendant.\n" : "Your Ascendant is on the left; numbers are your natal houses.\n")
                    + s.chartStyle());
        }

        // Natal chart (Settings tab)
        if (s.hasBirth()) {
            double[] natal = TransitEngine.natalPoints(s);
            boolean[] natalRetro = TransitEngine.retrograde(s, s.birthUtcMillis);
            List<String> nc = new ArrayList<>();
            for (int i = 0; i < natal.length; i++) {
                if (Double.isNaN(natal[i])) continue;
                boolean r = TransitEngine.canRetro(i) && natalRetro[i];
                nc.add(cellD(i, natal[i], r));
            }
            fillGrid(natalGrid, nc);
            nakNatal.setVisibility(sidereal ? View.VISIBLE : View.GONE);
            if (sidereal) nakNatal.setText("Natal Moon nakshatra (janma): " + Ephemeris.nakshatra(natal[Ephemeris.MOON])
                    + (Double.isNaN(natal[Ephemeris.ASC]) ? "" : "\nAscendant nakshatra: " + Ephemeris.nakshatra(natal[Ephemeris.ASC])));
        } else {
            nakNatal.setVisibility(View.GONE);
            natalGrid.removeAllViews();
            TextView t = text("Set your birth date and tap Save.", 13);
            t.setAlpha(0.7f);
            natalGrid.addView(t);
        }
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
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(dp(10), dp(4), 0, dp(8));
        r.setLayoutParams(rlp);

        View bar = new View(this);
        bar.setBackgroundColor(Notifier.aspectColor(t.aspect));
        r.addView(bar, new LinearLayout.LayoutParams(dp(4), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout col = column();
        col.setPadding(dp(12), dp(2), 0, dp(2));
        TextView title = text(byNatal ? t.fromMoverTitle() : t.aspectTitle(), 16);
        col.addView(title);
        String sub = (t.isExact() ? "Exact now · " : "") + t.detail()
                + (s.aspectMode == Settings.MODE_BOTH ? (t.sky ? " · sky" : " · natal") : "");
        TextView detail = text(sub, 13);
        detail.setAlpha(0.7f);
        col.addView(detail);
        if (!t.houses().isEmpty()) {
            TextView houses = text(t.houses(), 13);
            houses.setAlpha(0.7f);
            col.addView(houses);
        }
        String note = Meanings.note(this, t);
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
