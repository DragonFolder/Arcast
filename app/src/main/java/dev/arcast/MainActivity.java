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

/** The app's one screen: four tabs (Transits, Upcoming, Chart, Settings). Each tab is its own class. */
public class MainActivity extends Activity {
    static final int TAB_TRANSITS = 0, TAB_UPCOMING = 1, TAB_CHART = 2, TAB_SETTINGS = 3;
    private static final int ACCENT = Ui.ACCENT;

    private Settings s;
    private int tab = TAB_TRANSITS;

    private TransitsTab transitsTab;
    private UpcomingTab upcomingTab;
    private ChartTab chartTab;
    private SettingsTab settingsTab;
    private View transitsPage, upcomingPage, chartPage, settingsPage;
    private TextView tabTransits, tabUpcoming, tabChart, tabSettings;
    private ColorStateList normalTextColors;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        s = Settings.load(this);
        if (!s.setupDone) {
            // First run: a short setup, then the app
            setContentView(new SetupFlow(this, s, () -> startApp(null)).build());
            return;
        }
        startApp(state);
    }

    private void startApp(Bundle state) {
        buildUi();
        settingsTab.fillFields();
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        }
        if (s.enabled && s.canRun()) TransitJobService.schedule(this);
        if (state != null) tab = state.getInt("tab", TAB_TRANSITS);
        else tab = s.canRun() ? TAB_TRANSITS : TAB_SETTINGS;
        showTab(tab);
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (transitsTab != null) refresh();
        ArcastWidget.requestUpdate(this);   // the home-screen widget catches up whenever the app opens
    }


    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView text(String t, float size) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        return v;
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

    // ---------- layout ----------

    private void buildUi() {
        LinearLayout outer = column();
        outer.setFitsSystemWindows(true);

        FrameLayout pages = new FrameLayout(this);
        transitsTab = new TransitsTab(this, s);
        upcomingTab = new UpcomingTab(this, s);
        chartTab = new ChartTab(this, s);
        settingsTab = new SettingsTab(this, s);
        transitsPage = transitsTab.build();
        upcomingPage = upcomingTab.build();
        chartPage = chartTab.build();
        settingsPage = settingsTab.build();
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

    void showTab(int which) {
        tab = which;
        transitsPage.setVisibility(which == TAB_TRANSITS ? View.VISIBLE : View.GONE);
        upcomingPage.setVisibility(which == TAB_UPCOMING ? View.VISIBLE : View.GONE);
        chartPage.setVisibility(which == TAB_CHART ? View.VISIBLE : View.GONE);
        settingsPage.setVisibility(which == TAB_SETTINGS ? View.VISIBLE : View.GONE);
        styleTab(tabTransits, which == TAB_TRANSITS);
        styleTab(tabUpcoming, which == TAB_UPCOMING);
        styleTab(tabChart, which == TAB_CHART);
        if (which == TAB_UPCOMING) upcomingTab.load(false);
        styleTab(tabSettings, which == TAB_SETTINGS);
    }

    private void styleTab(TextView t, boolean selected) {
        if (selected) t.setTextColor(ACCENT); else t.setTextColor(normalTextColors);
        t.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setAlpha(selected ? 1f : 0.7f);
    }

    /** Settings changed in a way that affects the Upcoming timeline. */
    void upcomingChanged() { upcomingTab.invalidate(); }

    /** Re-reads everything and redraws the tabs (this also refreshes the notifications). */
    void refresh() {
        long now = System.currentTimeMillis();
        transitsTab.refresh(now);
        if (tab == TAB_UPCOMING) upcomingTab.load(false);
        chartTab.refresh(now);
        settingsTab.refresh(now);
    }
}
