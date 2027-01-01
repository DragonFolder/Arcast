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

/**
 * The app's one screen. Bottom tabs: Transits, Upcoming and Chart; in Vedic mode Panchang, Gochara,
 * Transits, Chart and Upcoming. Settings opens from the gear in the top bar. Each tab is its own class.
 */
public class MainActivity extends Activity {
    static final int TAB_TRANSITS = 0, TAB_UPCOMING = 1, TAB_CHART = 2, TAB_SETTINGS = 3, TAB_PANCHANG = 4,
            TAB_GOCHARA = 5;
    private static final int ACCENT = Ui.ACCENT;

    Settings s;
    private int tab = TAB_TRANSITS;

    private TransitsTab transitsTab;
    private UpcomingTab upcomingTab;
    private ChartTab chartTab;
    private SettingsTab settingsTab;
    private VedicTabs vedicTabs;
    private View transitsPage, upcomingPage, chartPage, settingsPage, panchangPage, gocharaPage;
    private TextView tabTransits, tabUpcoming, tabChart, tabPanchang, tabGochara;
    private LinearLayout tabsRow;
    private int prevTab = TAB_TRANSITS;     // where the gear (or Back) returns to from Settings
    private LinearLayout notifBanner;
    private boolean explaining;
    private static final String PERM = "android.permission.POST_NOTIFICATIONS";
    private static final String UI_STATE = "ui_state";
    private ColorStateList normalTextColors;
    private LinearLayout systemChip;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        s = Settings.load(this);
        if (!s.setupDone) {
            // First run: a short setup, then the app
            setContentView(new SetupFlow(this, s, () -> {
                startApp(null);
                WidgetPins.offerOnce(this, s.system());   // this system's widgets, with Add to home screen buttons
            }).build());
            return;
        }
        startApp(state);
    }

    private void startApp(Bundle state) {
        buildUi();
        systemChip = (LinearLayout) SystemSwitch.installChip(this, s.system(), this::showSystemSheet);
        settingsTab.fillFields();
        if (s.enabled && s.canRun()) TransitJobService.schedule(this);
        if (state != null) {
            tab = state.getInt("tab", TAB_TRANSITS);
            prevTab = state.getInt("prevTab", defaultTab());
        } else {
            tab = s.canRun() ? defaultTab() : TAB_SETTINGS;
        }
        showTab(tab);
        invalidateOptionsMenu();
        refresh();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(android.content.Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (transitsTab != null) handleIntent(intent);
    }

    /** The Vedic Day widget opens the full Panchang; a term's row on any widget opens its explainer (0.51). */
    private void handleIntent(android.content.Intent intent) {
        if (intent == null) return;
        String explain = intent.getStringExtra(WidgetTerms.EXTRA_EXPLAIN);
        if (explain != null) {
            intent.removeExtra(WidgetTerms.EXTRA_EXPLAIN);
            WidgetTerms.show(this, explain);
            return;
        }
        if (!intent.getBooleanExtra(VedicWidgets.EXTRA_PANCHANG, false)) return;
        intent.removeExtra(VedicWidgets.EXTRA_PANCHANG);
        if (s.system() == Settings.SYSTEM_VEDIC) leaveSettingsThen(() -> showTab(TAB_PANCHANG));
        else VedicViews.showPanchang(this, s);
    }

    // ---------- the system switch ----------

    /** Opens the "Choose a system" sheet (from the top bar or the System row in Settings). */
    void showSystemSheet() {
        SystemSwitch.showSheet(this, s.system(), this::switchSystem);
    }

    /** Shows another system; unsaved settings are asked about first. Widgets keep their own system. */
    void switchSystem(int system) {
        if (system == s.system() || !SystemSwitch.ready(s, system)) return;
        Runnable go = () -> {
            s.gkActive = system == Settings.SYSTEM_GK;   // Gene Keys (AidaKaze): over the chart style, like HD
            s.numActive = system == Settings.SYSTEM_NUM;   // Numerology: over the chart style, like HD
            s.dmActive = system == Settings.SYSTEM_DM;     // Destiny Matrix (AidaKaze): the same
            if (system == Settings.SYSTEM_HD) {
                s.hdActive = true;            // the chart style underneath stays as it was
                s.baziActive = false;
            } else if (system == Settings.SYSTEM_BAZI) {
                s.baziActive = true;          // like Human Design, the chart style underneath stays as it was
                s.hdActive = false;
            } else if (system == Settings.SYSTEM_GK || system == Settings.SYSTEM_NUM || system == Settings.SYSTEM_DM) {
                s.hdActive = false;
                s.baziActive = false;
            } else {
                s.hdActive = false;
                s.baziActive = false;
                s.applyStyle(system == Settings.SYSTEM_VEDIC ? Settings.STYLE_VEDIC : Settings.STYLE_WESTERN);
            }
            s.save(this);
            Notifier.startQuietly(this);       // the new system's aspects show once, without sounds
            upcomingChanged();
            settingsTab.fillFields();
            updateSystemChip();
            if (s.enabled && s.canRun()) TransitJobService.schedule(this);
            refresh();
            ArcastWidget.requestUpdate(this);
            VedicWidgets.requestUpdate(this);
            HdWidgets.requestUpdate(this);
            BaziWidgets.requestUpdate(this);
            NumWidgets.requestUpdate(this);
            GkWidgets.requestUpdate(this);
            DmWidgets.requestUpdate(this);
            Toast.makeText(this, "Showing " + Settings.SYSTEM_NAMES[system], Toast.LENGTH_SHORT).show();
            WidgetPins.offerOnce(this, system);   // the first time: this system's widgets to add
        };
        if (settingsTab == null || !settingsTab.hasUnsavedChanges()) { go.run(); return; }
        new AlertDialog.Builder(this)
                .setTitle("Save your changes first?")
                .setMessage("You changed some settings but haven't saved them yet.")
                .setPositiveButton("Save", (d, w) -> { if (settingsTab.save()) go.run(); })
                .setNegativeButton("Discard", (d, w) -> { settingsTab.discardChanges(); go.run(); })
                .setNeutralButton("Keep editing", null)
                .show();
    }

    /** Redraws the top-bar chip and the System row after the system changes (also after Save in Settings). */
    void updateSystemChip() {
        if (systemChip != null) SystemSwitch.fillChip(this, systemChip, s.system());
        if (tabsRow != null) {
            layoutTabs();
            if (!valid(prevTab)) prevTab = defaultTab();
            showTab(valid(tab) ? tab : defaultTab());
        }
        if (settingsTab != null) settingsTab.updateSystemRow();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
        out.putInt("prevTab", prevTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (transitsTab != null) refresh();
        ArcastWidget.requestUpdate(this);   // the home-screen widgets catch up whenever the app opens
        VedicWidgets.requestUpdate(this);
        HdWidgets.requestUpdate(this);
        BaziWidgets.requestUpdate(this);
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
        outer.addView(buildNotifBanner());

        FrameLayout pages = new FrameLayout(this);
        transitsTab = new TransitsTab(this, s);
        upcomingTab = new UpcomingTab(this, s);
        chartTab = new ChartTab(this, s);
        settingsTab = new SettingsTab(this, s);
        vedicTabs = new VedicTabs(this, s);
        panchangPage = vedicTabs.buildPanchang();
        gocharaPage = vedicTabs.buildGochara();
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
        pages.addView(panchangPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        pages.addView(gocharaPage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        outer.addView(pages, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View divider = new View(this);
        divider.setBackgroundColor(Color.argb(0x40, 0x88, 0x88, 0x88));
        outer.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        tabsRow = row();
        tabTransits = tabButton("Transits", TAB_TRANSITS);
        tabUpcoming = tabButton("Upcoming", TAB_UPCOMING);
        tabChart = tabButton("Chart", TAB_CHART);
        tabPanchang = tabButton("Panchang", TAB_PANCHANG);
        tabGochara = tabButton("Gochara", TAB_GOCHARA);
        layoutTabs();
        outer.addView(tabsRow);

        setContentView(outer);
    }

    /** The bottom bar for the system shown: Vedic has five tabs, the others three. Settings is the gear. */
    private void layoutTabs() {
        tabsRow.removeAllViews();
        boolean vedic = s.system() == Settings.SYSTEM_VEDIC;
        TextView[] order = vedic
                ? new TextView[]{tabPanchang, tabGochara, tabTransits, tabChart, tabUpcoming}
                : new TextView[]{tabTransits, tabUpcoming, tabChart};
        for (TextView t : order) {
            t.setTextSize(vedic ? 13 : 14);
            tabsRow.addView(t, weight1());
        }
    }

    /** True for a tab the current system has. */
    private boolean valid(int which) {
        if (which == TAB_PANCHANG || which == TAB_GOCHARA) return s.system() == Settings.SYSTEM_VEDIC;
        return which >= TAB_TRANSITS && which <= TAB_SETTINGS;
    }

    /** Where the app opens: today's Panchang in Vedic mode, otherwise Transits. */
    private int defaultTab() {
        return s.system() == Settings.SYSTEM_VEDIC ? TAB_PANCHANG : TAB_TRANSITS;
    }

    // ---------- the Settings gear ----------

    private static final int MENU_SETTINGS = 1, MENU_WIDGETS = 2;

    @Override
    public boolean onCreateOptionsMenu(android.view.Menu menu) {
        if (transitsTab == null) return false;      // not during first-run setup
        int fg = new TextView(this).getCurrentTextColor();
        android.view.MenuItem widgets = menu.add(android.view.Menu.NONE, MENU_WIDGETS, 0, "Widgets");
        android.graphics.drawable.Drawable wi = getDrawable(R.drawable.ic_widgets);
        if (wi != null) {
            wi = wi.mutate();
            wi.setTint(fg);
            widgets.setIcon(wi);
        }
        widgets.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        android.view.MenuItem gear = menu.add(android.view.Menu.NONE, MENU_SETTINGS, 0, "Settings");
        android.graphics.drawable.Drawable icon = getDrawable(R.drawable.ic_settings);
        if (icon != null) {
            icon = icon.mutate();
            icon.setTint(new TextView(this).getCurrentTextColor());
            gear.setIcon(icon);
        }
        gear.setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(android.view.MenuItem item) {
        if (item.getItemId() == MENU_WIDGETS) {
            WidgetPins.showScreen(this);
            return true;
        }
        if (item.getItemId() != MENU_SETTINGS) return super.onOptionsItemSelected(item);
        if (tab == TAB_SETTINGS) leaveSettingsThen(() -> showTab(valid(prevTab) ? prevTab : defaultTab()));
        else showTab(TAB_SETTINGS);
        return true;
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
        t.setOnClickListener(v -> { if (which == tab) showTab(which); else leaveSettingsThen(() -> showTab(which)); });
        return t;
    }

    /** Leaving Settings with changes that aren't saved yet asks first: save them, throw them away, or stay. */
    private void leaveSettingsThen(Runnable go) {
        if (tab != TAB_SETTINGS || settingsTab == null || !settingsTab.hasUnsavedChanges()) { go.run(); return; }
        new AlertDialog.Builder(this)
                .setTitle("Save your changes?")
                .setMessage("You changed some settings but haven't saved them yet.")
                .setPositiveButton("Save", (d, w) -> { if (settingsTab.save()) go.run(); })
                .setNegativeButton("Discard", (d, w) -> { settingsTab.discardChanges(); go.run(); })
                .setNeutralButton("Keep editing", null)
                .show();
    }

    @Override
    public void onBackPressed() {
        if (settingsTab != null && tab == TAB_SETTINGS && s.canRun()) {   // Back from Settings: the tab you came from
            leaveSettingsThen(() -> showTab(valid(prevTab) ? prevTab : defaultTab()));
            return;
        }
        if (settingsTab != null && tab == TAB_SETTINGS && settingsTab.hasUnsavedChanges()) {
            leaveSettingsThen(super::onBackPressed);
            return;
        }
        super.onBackPressed();
    }

    void showTab(int which) {
        if (!valid(which)) which = defaultTab();
        if (which != TAB_SETTINGS) prevTab = which;
        tab = which;
        panchangPage.setVisibility(which == TAB_PANCHANG ? View.VISIBLE : View.GONE);
        gocharaPage.setVisibility(which == TAB_GOCHARA ? View.VISIBLE : View.GONE);
        styleTab(tabPanchang, which == TAB_PANCHANG);
        styleTab(tabGochara, which == TAB_GOCHARA);
        transitsPage.setVisibility(which == TAB_TRANSITS ? View.VISIBLE : View.GONE);
        upcomingPage.setVisibility(which == TAB_UPCOMING ? View.VISIBLE : View.GONE);
        chartPage.setVisibility(which == TAB_CHART ? View.VISIBLE : View.GONE);
        settingsPage.setVisibility(which == TAB_SETTINGS ? View.VISIBLE : View.GONE);
        styleTab(tabTransits, which == TAB_TRANSITS);
        styleTab(tabUpcoming, which == TAB_UPCOMING);
        styleTab(tabChart, which == TAB_CHART);
        if (which == TAB_UPCOMING) upcomingTab.load(false);
    }

    private void styleTab(TextView t, boolean selected) {
        if (selected) t.setTextColor(ACCENT); else t.setTextColor(normalTextColors);
        t.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        t.setAlpha(selected ? 1f : 0.7f);
    }

    /** Settings changed in a way that affects the Upcoming timeline. */
    void upcomingChanged() { upcomingTab.invalidate(); }

    // ---------- notification permission ----------

    /** Android 13 and later ask before an app can post notifications. */
    private boolean permissionMissing() {
        return Build.VERSION.SDK_INT >= 33 && checkSelfPermission(PERM) != PackageManager.PERMISSION_GRANTED;
    }

    /** Blocked by Android: permission not given, or notifications turned off for Arcast. */
    private boolean notificationsBlocked() {
        return !getSystemService(android.app.NotificationManager.class).areNotificationsEnabled();
    }

    /** Says what notifications are for before Android asks, once (after setup, or when they're turned on). */
    private void maybeExplainNotifications() {
        if (!s.enabled || !s.canRun() || !permissionMissing() || explaining) return;
        android.content.SharedPreferences ui = getSharedPreferences(UI_STATE, MODE_PRIVATE);
        if (ui.getBoolean("notifExplained", false)) return;
        ui.edit().putBoolean("notifExplained", true).apply();
        explaining = true;
        new AlertDialog.Builder(this)
                .setTitle("Allow notifications?")
                .setMessage("Arcast shows each planet that's aspecting your chart as a small icon in your "
                        + "status bar, and tells you when an aspect goes exact.\n\n"
                        + "Android will ask you next. You can change how much Arcast notifies in Settings.")
                .setPositiveButton("Continue", (d, w) -> askPermission())
                .setNegativeButton("Not now", null)
                .setOnDismissListener(d -> { explaining = false; updateNotifBanner(); })
                .show();
    }

    private void askPermission() {
        getSharedPreferences(UI_STATE, MODE_PRIVATE).edit().putBoolean("permRequested", true).apply();
        requestPermissions(new String[]{PERM}, 1);
    }

    /** The banner's button: Android's own question while it can still ask, otherwise Arcast's notification settings. */
    private void turnOnNotifications() {
        boolean requested = getSharedPreferences(UI_STATE, MODE_PRIVATE).getBoolean("permRequested", false);
        if (permissionMissing() && (!requested || shouldShowRequestPermissionRationale(PERM))) {
            askPermission();
            return;
        }
        try {
            startActivity(new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (Exception e) {
            Toast.makeText(this, "Open your phone's Settings → Apps → Arcast → Notifications.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (transitsTab != null) refresh();   // posts the notifications now that they're allowed (quietly, the first time)
    }

    private View buildNotifBanner() {
        notifBanner = row();
        notifBanner.setPadding(dp(16), dp(10), dp(8), dp(10));
        notifBanner.setBackgroundColor(Color.argb(0x33, Color.red(ACCENT), Color.green(ACCENT), Color.blue(ACCENT)));
        TextView msg = text("Notifications are off for Arcast, so your transits won't show in the status bar.", 14);
        notifBanner.addView(msg, weight1());
        Button on = new Button(this);
        on.setText("Turn on");
        on.setOnClickListener(v -> turnOnNotifications());
        notifBanner.addView(on);
        notifBanner.setVisibility(View.GONE);
        return notifBanner;
    }

    /** Shows the banner while notifications are wanted (not None) but Android blocks them. */
    private void updateNotifBanner() {
        if (notifBanner == null) return;
        boolean show = s.enabled && s.canRun() && notificationsBlocked() && !explaining;
        notifBanner.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    /** Works out the tabs off the main thread, one refresh at a time, so opening the app doesn't stall. */
    private final java.util.concurrent.ExecutorService worker = java.util.concurrent.Executors.newSingleThreadExecutor();
    /** Counts refreshes, so an older one that finishes late never draws over a newer one. */
    private volatile int refreshGen;

    /** Re-reads everything and redraws the tabs (this also refreshes the notifications). */
    void refresh() {
        maybeExplainNotifications();
        updateNotifBanner();
        long now = System.currentTimeMillis();
        if (tab == TAB_UPCOMING) upcomingTab.load(false);
        settingsTab.refreshQuick();
        final int gen = ++refreshGen;
        try {
            worker.execute(() -> {
                if (gen != refreshGen) return;      // a newer refresh is already queued
                final TransitsTab.Data td;
                final ChartTab.Data cd;
                final SettingsTab.Natal nd;
                try {
                    td = TransitsTab.compute(this, now);
                    cd = ChartTab.compute(this, now);
                    nd = SettingsTab.computeNatal(this);
                } catch (RuntimeException e) {
                    runOnUiThread(() -> { throw e; });   // keep a bug visible, as it was on the main thread
                    return;
                }
                runOnUiThread(() -> {
                    if (gen != refreshGen || isFinishing() || isDestroyed()) return;
                    transitsTab.show(td);
                    vedicTabs.show(td.vedic);
                    chartTab.show(cd);
                    settingsTab.showNatal(nd);
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // the activity is closing
        }
    }

    @Override
    protected void onDestroy() {
        worker.shutdownNow();
        super.onDestroy();
    }
}
