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

/** Chart tab: bi-wheel or aspect grid. */
final class ChartTab extends Ui {
    private ChartView chartView;
    private AspectGridView gridView;
    private TextView chartCaption;
    private TextView[] chartSeg;
    private LinearLayout hdBox;          // Human Design mode: the bodygraph in place of the wheel

    ChartTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(12), dp(12), dp(12), dp(20));
        scroll.addView(root);
        hdBox = column();
        hdBox.setVisibility(View.GONE);
        root.addView(hdBox);
        chartSeg = segmented(root, "Wheel", "Grid", which -> {
            s.chartGrid = which == 1;
            s.save(a);
            a.refresh();
        });
        chartView = new ChartView(a);
        chartView.setForeground(new TextView(a).getCurrentTextColor()); // theme's text color
        root.addView(chartView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        gridView = new AspectGridView(a);
        gridView.setForeground(new TextView(a).getCurrentTextColor());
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

    /** What the tab draws, worked out off the main thread by {@link #compute}. */
    static final class Data {
        Settings s;
        long now;
        double[] pos, natalPts, cusps;
        boolean[] retro, natalRetroNow;
        int[] movers;
        List<TransitEngine.Transit> chartAspects = new ArrayList<>();
        HdViews.Today hd;                 // Human Design mode only
    }

    /** The slow part: where everything is and which transits to draw. Uses its own copy of the settings. */
    static Data compute(MainActivity a, long now) {
        Data d = new Data();
        Settings s = Settings.load(a);
        d.s = s;
        d.now = now;
        if (s.system() == Settings.SYSTEM_HD) {      // the bodygraph, not the astrology chart underneath
            d.hd = HdViews.compute(s, now, false);
            return d;
        }
        d.pos = TransitEngine.skyPoints(s, now);
        d.retro = TransitEngine.retrograde(s, now);
        // Chart tab: natal inside, now outside, lines for transits to natal points within orb
        d.natalPts = s.hasBirth() ? TransitEngine.natalPoints(s) : null;
        d.natalRetroNow = s.hasBirth() ? TransitEngine.retrograde(s, s.birthUtcMillis) : null;
        d.cusps = TransitEngine.natalCusps(s);
        d.movers = TransitEngine.movers(s);
        if (s.hasBirth()) {
            // This copy is ours alone, so it's safe to change it for the search
            s.aspectMode = Settings.MODE_NATAL;
            s.includeMoon = true;       // the Moon is on the wheel, so show its aspects too
            d.chartAspects = TransitEngine.find(s, now);
        }
        return d;
    }

    /** Wheel (natal inside, now outside) or aspect grid. */
    void show(Data d) {
        boolean hd = d.hd != null;
        hdBox.setVisibility(hd ? View.VISIBLE : View.GONE);
        ((View) chartSeg[0].getParent()).setVisibility(hd ? View.GONE : View.VISIBLE);
        if (hd) {
            chartView.setVisibility(View.GONE);
            gridView.setVisibility(View.GONE);
            chartCaption.setVisibility(View.GONE);
            boolean withSky = a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("hdChartSky", false);
            HdTabs.chart(this, hdBox, d.hd, d.s, withSky, which -> {
                a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("hdChartSky", which == 1).apply();
                show(d);
            });
            return;
        }
        chartCaption.setVisibility(View.VISIBLE);
        Settings s = d.s;
        long now = d.now;
        double[] pos = d.pos, natalPts = d.natalPts, cusps = d.cusps;
        boolean[] retro = d.retro, natalRetroNow = d.natalRetroNow;
        List<TransitEngine.Transit> chartAspects = d.chartAspects;
        chartView.setDecans(s.decans);
        int fd = s.system() == Settings.SYSTEM_WESTERN ? s.finalDispositor() : -1;
        chartView.setDispositor(fd, a.getColor(R.color.natal_dispositor));
        chartView.setData(natalPts, natalRetroNow, cusps, pos, retro, chartAspects);
        String time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(now));
        styleSegments(chartSeg, s.chartGrid ? 1 : 0);
        chartView.setVisibility(s.chartGrid ? View.GONE : View.VISIBLE);
        gridView.setVisibility(s.chartGrid && s.hasBirth() ? View.VISIBLE : View.GONE);
        if (s.chartGrid) {
            List<Integer> cols = new ArrayList<>();
            if (natalPts != null) {
                for (int b : new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, Ephemeris.KETU, Ephemeris.CHIRON, Ephemeris.ASC, Ephemeris.MC}) {
                    if (b < natalPts.length && !Double.isNaN(natalPts[b])) cols.add(b);
                }
            }
            int[] colArr = new int[cols.size()];
            for (int k = 0; k < colArr.length; k++) colArr[k] = cols.get(k);
            gridView.setData(d.movers, retro, colArr, chartAspects);
            chartCaption.setText(s.hasBirth()
                    ? "Rows: the planets now, as of " + time + " · Columns: your natal points\n"
                    + "Each cell: the aspect and its orb (a = applying, s = separating). "
                    + "Red hard, blue soft; a stronger tint means exact. Swipe sideways for more columns.\n" + s.chartStyle()
                    : "Set your birth date in Settings to see the aspect grid.");
        } else {
            chartCaption.setText((s.hasBirth() ? "Inner ring: your natal chart (white)\n" : "Set your birth date in Settings to see your natal chart.\n")
                    + "Outer ring: the planets now, as of " + time + " (purple)\n"
                    + (s.hasBirth() ? "Lines: transits within orb (red hard, blue soft, violet dot = conjunction)\n" : "")
                    + (s.decans != Ephemeris.DECANS_OFF ? "Outer band: decan rulers, " + Ephemeris.DECAN_SYSTEMS[s.decans] + "\n" : "")
                    + (cusps == null ? "Add your birthplace in Settings to see houses and your Ascendant.\n" : "Your Ascendant is on the left; numbers are your natal houses.\n")
                    + (fd >= 0 ? "Soft gold: natal " + Ephemeris.NAMES[fd] + ", your final dispositor (every planet's ruler leads back to it)\n" : "")
                    + s.chartStyle());
        }
    }
}
