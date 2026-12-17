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
    private LinearLayout vedicBox;       // Vedic mode: the square chart in place of the wheel

    ChartTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(12), dp(12), dp(12), dp(20));
        scroll.addView(root);
        hdBox = column();
        hdBox.setVisibility(View.GONE);
        root.addView(hdBox);
        vedicBox = column();
        vedicBox.setVisibility(View.GONE);
        root.addView(vedicBox);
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
        VedicViews.Today vedic;           // Vedic mode only
        double[] natalSid, skySid;        // Vedic mode: sidereal natal and sky positions
        boolean[] natalRetroSid, skyRetroSid;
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
        if (s.system() == Settings.SYSTEM_VEDIC) {   // the square rasi chart
            d.vedic = VedicViews.compute(s, now, false);
            Settings v = d.vedic.v;
            d.skySid = TransitEngine.skyPoints(v, now);
            d.skyRetroSid = TransitEngine.retrograde(v, now);
            if (s.hasBirth()) {
                d.natalSid = TransitEngine.natalPoints(v);
                d.natalRetroSid = TransitEngine.retrograde(v, s.birthUtcMillis);
            }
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
        boolean hd = d.hd != null, vedic = d.vedic != null;
        hdBox.setVisibility(hd ? View.VISIBLE : View.GONE);
        vedicBox.setVisibility(vedic ? View.VISIBLE : View.GONE);
        ((View) chartSeg[0].getParent()).setVisibility(hd || vedic ? View.GONE : View.VISIBLE);
        if (vedic) {
            chartView.setVisibility(View.GONE);
            gridView.setVisibility(View.GONE);
            chartCaption.setVisibility(View.GONE);
            showVedic(d);
            return;
        }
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

    // ---------- Vedic: the square chart ----------

    private static final int[] GRAHAS = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN, Ephemeris.NODE, Ephemeris.KETU};
    private static final String[] ABBR = new String[Ephemeris.BODIES];
    static {
        ABBR[Ephemeris.SUN] = "Su"; ABBR[Ephemeris.MOON] = "Mo"; ABBR[Ephemeris.MARS] = "Ma";
        ABBR[Ephemeris.MERCURY] = "Me"; ABBR[Ephemeris.JUPITER] = "Ju"; ABBR[Ephemeris.VENUS] = "Ve";
        ABBR[Ephemeris.SATURN] = "Sa"; ABBR[Ephemeris.NODE] = "Ra"; ABBR[Ephemeris.KETU] = "Ke";
    }

    private static double lon(double[] p, int body) {
        if (p == null) return Double.NaN;
        if (body == Ephemeris.KETU && (body >= p.length || Double.isNaN(p[body])))
            return Double.isNaN(p[Ephemeris.NODE]) ? Double.NaN : (p[Ephemeris.NODE] + 180) % 360;
        return body < p.length ? p[body] : Double.NaN;
    }

    private boolean vedicNorth(Settings s) {
        return a.getPreferences(android.content.Context.MODE_PRIVATE)
                .getBoolean("vedicChartNorth", s.dailyWindow == Settings.WINDOW_NORTH);
    }

    /**
     * North Indian diamond or South Indian grid: natal grahas white, the sky now lilac, each transit
     * with a dot for good (green), weak (pink) or blocked (grey) from the Moon. Tap a house for who's there.
     */
    @SuppressWarnings("unchecked")
    private void showVedic(Data d) {
        vedicBox.removeAllViews();
        VedicViews.Today t = d.vedic;
        boolean north = vedicNorth(d.s);
        TextView[] seg = segmented(vedicBox, "North (diamond)", "South (grid)", which -> {
            a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("vedicChartNorth", which == 0).apply();
            showVedic(d);
        });
        styleSegments(seg, north ? 0 : 1);

        double asc = d.natalSid == null ? Double.NaN : d.natalSid[Ephemeris.ASC];
        boolean haveLagna = !Double.isNaN(asc);
        double moonRef = d.natalSid != null ? lon(d.natalSid, Ephemeris.MOON) : lon(d.skySid, Ephemeris.MOON);
        int lagna = Ephemeris.signOf(haveLagna ? asc : moonRef);

        List<VedicChartView.Mark>[] marks = new List[12];
        for (int i = 0; i < 12; i++) marks[i] = new ArrayList<>();
        if (d.natalSid != null) {
            for (int b : GRAHAS) {
                double l = lon(d.natalSid, b);
                if (Double.isNaN(l)) continue;
                boolean r = d.natalRetroSid != null && b < d.natalRetroSid.length && d.natalRetroSid[b]
                        && b != Ephemeris.NODE && b != Ephemeris.KETU;
                marks[Ephemeris.signOf(l)].add(new VedicChartView.Mark(ABBR[b] + (r ? TransitEngine.RETRO : ""), false, 0));
            }
        }
        for (int b : GRAHAS) {
            double l = lon(d.skySid, b);
            if (Double.isNaN(l)) continue;
            boolean r = d.skyRetroSid != null && b < d.skyRetroSid.length && d.skyRetroSid[b]
                    && b != Ephemeris.NODE && b != Ephemeris.KETU;
            int dot = 0;
            Vedic.Graha g = VedicViews.graha(t, b);
            if (g != null) {
                int state = VedicViews.showMoon(t.v) ? VedicViews.moonState(t.v, g)
                        : (g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK);
                dot = a.getColor(VedicViews.fg(state));
            }
            marks[Ephemeris.signOf(l)].add(new VedicChartView.Mark(ABBR[b] + (r ? TransitEngine.RETRO : ""), true, dot));
        }

        VedicChartView chart = new VedicChartView(a);
        chart.setColors(new TextView(a).getCurrentTextColor(), a.getColor(R.color.vedic_transit));
        chart.setData(north, lagna, marks);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        vedicBox.addView(chart, lp);

        LinearLayout house = column();
        house.setPadding(dp(8), dp(10), dp(8), 0);
        vedicBox.addView(house);
        TextView hint = text("Tap a house to see who's there.", 13);
        hint.setAlpha(0.6f);
        house.addView(hint);
        final double[] natal = d.natalSid, sky = d.skySid;
        chart.setOnHouse((h, sign) -> showHouse(house, t, natal, sky, h, sign, haveLagna));

        String time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date(d.now));
        TextView cap = text((d.natalSid != null ? "White: your natal grahas · " : "Set your birth date in Settings to see your natal chart. ")
                + "Lilac: the sky now, as of " + time + (t.grahas != null
                ? " · Dot: green good, pink weak, grey blocked, counted from your " + (VedicViews.showMoon(t.v) ? "Moon" : "Lagna") : "")
                + "\n" + (haveLagna ? "Houses count from your Lagna (1st)."
                : "No birth time or place, so houses count from your Moon sign (Chandra lagna).")
                + (north ? " Numbers are the signs (1 Aries … 12 Pisces)." : " Signs stay put; small numbers are your houses.")
                + " " + TransitEngine.RETRO + " = retrograde.", 12);
        cap.setAlpha(0.7f);
        cap.setPadding(dp(8), dp(12), dp(8), 0);
        cap.setLineSpacing(dp(2), 1f);
        vedicBox.addView(cap);
    }

    /** Who's in one house: natal grahas in a line, and a compact row for each graha there now. */
    private void showHouse(LinearLayout box, VedicViews.Today t, double[] natal, double[] sky, int h, int sign,
                           boolean haveLagna) {
        box.removeAllViews();
        TextView title = text(Ephemeris.ordinal(h) + " house · " + Ephemeris.SIGN_GLYPHS[sign] + " "
                + Sky.SIGN_NAMES[sign] + (haveLagna ? "" : " (from your Moon)"), 16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);
        StringBuilder n = new StringBuilder();
        if (natal != null) {
            for (int b : GRAHAS) {
                double l = lon(natal, b);
                if (Double.isNaN(l) || Ephemeris.signOf(l) != sign) continue;
                if (n.length() > 0) n.append(", ");
                n.append(Vedic.glyph(b)).append(" ").append(Vedic.name(b)).append(" ")
                        .append((int) Math.floor(((l % 30) + 30) % 30)).append("°");
            }
        }
        TextView nt = text(natal == null ? "Natal: set your birth date to see it."
                : n.length() == 0 ? "Natal: no grahas here." : "Natal: " + n, 14);
        nt.setAlpha(0.85f);
        nt.setPadding(0, dp(4), 0, dp(2));
        box.addView(nt);
        boolean any = false;
        for (int b : GRAHAS) {
            double l = lon(sky, b);
            if (Double.isNaN(l) || Ephemeris.signOf(l) != sign) continue;
            Vedic.Graha g = VedicViews.graha(t, b);
            if (g != null) {
                box.addView(VedicViews.compactRow(this, t.v, g));
            } else {
                TextView r = text("Now: " + Vedic.glyph(b) + " " + Vedic.name(b) + " "
                        + (int) Math.floor(((l % 30) + 30) % 30) + "°", 14);
                r.setPadding(0, dp(4), 0, dp(4));
                box.addView(r);
            }
            any = true;
        }
        if (!any) {
            TextView none = text("Now: no grahas passing through.", 14);
            none.setAlpha(0.7f);
            box.addView(none);
        }
    }
}
