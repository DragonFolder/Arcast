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

    ChartTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(12), dp(12), dp(12), dp(20));
        scroll.addView(root);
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

    /** Wheel (natal inside, now outside) or aspect grid. */
    void refresh(long now) {
        double[] pos = TransitEngine.skyPoints(s, now);
        boolean[] retro = TransitEngine.retrograde(s, now);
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
    }
}
