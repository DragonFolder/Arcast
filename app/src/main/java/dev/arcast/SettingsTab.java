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
import android.widget.CompoundButton;
import android.widget.ImageView;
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

/** Settings tab: birth chart, chart style, what to track, sky timing, notifications. */
final class SettingsTab extends Ui {
    private Button dateBtn, timeBtn, findBtn;
    private CheckBox timeUnknownBox;
    private EditText zoneField, placeField, latField, lonField, orbPField, orbOField;
    private TextView placeStatus, zoneNote;
    private LinearLayout natalGrid;
    private RadioButton modeNatal, modeSky, modeBoth;
    private CheckBox moonBox;
    private Switch enabledSwitch;
    private CheckBox housesBox, chironBox, outersBox, minorBox;
    private TextView nakNatal;
    private Spinner zodiacSpin, ayanamsaSpin, houseSpin, nodeSpin, notifySpin, decanSpin, aspectSpin;
    private Section secBirth, secStyle, secTrack, secNotif, secTiming, secWidget;
    // Simple / Advanced
    private TextView[] modeSeg;
    private TextView modeHint;
    private Section secSimpleNotif, secHd, secBazi, secGk, secNum, secDm;
    private CheckBox dmHitBox, dmStatusBox;
    private FrameLayout[] dmPreviews;
    private CheckBox numBirthdayBox, numStatusBox, numMonthBox, numYearBox;
    private FrameLayout[] numPreviews;
    private CheckBox gkStatusBox, gkProfileBox, gkSunBox;
    private FrameLayout[] gkPreviews;
    // BaZi options
    private RadioButton[] bzStyleRadios, bzSexRadios;
    private CheckBox bzStemCombineBox, bzStemClashBox, hdColorsBox;
    private CheckBox bzDay23Box, bzClashBox, bzTermBox, bzYearBox, bzLuckBox, bzCombineBox, bzHourBox, bzTongShuBox,
            bzStatusBox;
    private FrameLayout[] baziPreviews;
    /** In Human Design and BaZi the Western notification section is hidden, so this switch turns all alerts on or off. */
    private Switch alertsSwitch;
    private View modeRow;
    private CheckBox plainBox;
    private CheckBox detailedBox, hdStatusBox, hdChannelBox, hdSunGateBox, hdCentersBox, hdMoonChannelBox,
            hdMoonGateBox;
    private RadioButton simpleQuiet, simpleBalanced, simpleNone, simpleNotifCustom;
    private RadioGroup simpleNotifGroup;
    private CheckBox namesSimple, namesAdvanced;
    private boolean syncing;   // true while code (not a tap) is setting the Simple controls
    private FrameLayout widgetPreview;
    /** Live previews of the two Vedic and the two Human Design widgets, side by side. */
    private FrameLayout[] vedicPreviews, hdPreviews;
    private CheckBox widgetHourBox, widgetAngelBox, profectionBox, nProgressions, hdDoneBox, hdSteadyBox;
    private Spinner hdSampleSpin;
    private LinearLayout angelAllow;
    private boolean housesTouched;
    // Sky timing
    private EditText hereField;
    private TextView hereStatus;
    private Button hereFind;
    private double pendingHereLat = Double.NaN, pendingHereLon = Double.NaN;
    private String pendingHerePlace = null;
    private CheckBox nStations, nEclipses, nLunations, nSlowIngress, nQuarters, nFastIngress, nMoonIngress, nVoid, nHour;
    private CheckBox quietBox;
    /** Before a birth chart is saved, the date and time count only once they're picked (no 1995-09-01 12:00 by default). */
    private boolean datePicked, timePicked;
    private Spinner vocSpin;
    // System and Vedic options
    private LinearLayout systemRow;
    private Section secVedic;
    private Spinner vAyanamsaSpin;
    private RadioButton basisBoth, basisMoon, basisLagna, windowSouth, windowNorth, iconHora, iconTara;
    private CheckBox vedhaBox, vStatusBox, vDashaBox, vSadeSatiBox, vSlowSignBox, vEclipseBox, vChandrashtamaBox,
            vRahuKaalBox, vNakshatraBox, vMorningBox;

    SettingsTab(MainActivity a, Settings s) { super(a, s); }

    /** A collapsible settings section: tappable title with a one-line summary, and a body. */
    private static final class Section {
        LinearLayout wrap;   // header, body and divider, so the whole section can be hidden
        LinearLayout body;
        TextView summary;
    }

    private Section collapsible(LinearLayout root, String title, boolean open) {
        return collapsible(root, title, open, null);
    }

    /** onOpen runs each time the section is opened (e.g. to draw something only when it's seen). */
    private Section collapsible(LinearLayout root, String title, boolean open, Runnable onOpen) {
        Section sec = new Section();
        LinearLayout header = column();
        header.setPadding(0, dp(14), 0, dp(10));
        TypedValue tv = new TypedValue();
        if (a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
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
            if (nowOpen && onOpen != null) onOpen.run();
        });
        View divider = new View(a);
        divider.setBackgroundColor(Color.argb(0x30, 0x88, 0x88, 0x88));
        sec.wrap = column();
        sec.wrap.addView(header);
        sec.wrap.addView(sec.body);
        sec.wrap.addView(divider, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        root.addView(sec.wrap);
        return sec;
    }

    View build() {
        LinearLayout page = column();
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(12));
        scroll.addView(root);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // ===== System: the same sheet as the top bar =====
        systemRow = row();
        systemRow.setPadding(0, dp(10), 0, dp(10));
        TypedValue stv = new TypedValue();
        if (a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, stv, true)) {
            systemRow.setBackgroundResource(stv.resourceId);
        }
        systemRow.setOnClickListener(v -> a.showSystemSheet());
        root.addView(systemRow);
        updateSystemRow();

        // ===== Simple or Advanced =====
        modeSeg = segmented(root, "Simple", "Advanced", i -> setAdvanced(i == 1));
        modeRow = (View) modeSeg[0].getParent();
        modeHint = text("", 12);
        modeHint.setAlpha(0.65f);
        modeHint.setPadding(0, 0, 0, dp(4));
        root.addView(modeHint);
        detailedBox = check(root, "Detailed explanations: show the full text when you tap a planet, transit or "
                + "Panchang row (off: a short summary with the details folded)");
        plainBox = check(root, "Plain labels on widgets: say what a term means first (\"Earned money\"), with the real "
                + "term small and gray beside it (off: real terms only). Tap a term's row on a widget to learn it.");
        alertsSwitch = new Switch(a);
        alertsSwitch.setText("Arcast notifications");
        alertsSwitch.setPadding(0, dp(6), 0, dp(6));
        root.addView(alertsSwitch);

        // ===== 1. Your birth chart (open until birth data is saved) =====
        secBirth = collapsible(root, "Your birth chart", !s.hasBirth());
        LinearLayout b = secBirth.body;
        caption(b, "Date & local time");
        LinearLayout dt = row();
        dateBtn = new Button(a);
        timeBtn = new Button(a);
        dt.addView(dateBtn, weight1());
        dt.addView(timeBtn, weight1());
        b.addView(dt);
        dateBtn.setOnClickListener(v -> new DatePickerDialog(a, (picker, y, m, d) -> {
            s.year = y; s.month = m + 1; s.day = d; datePicked = true; fillButtons();
        }, s.year, s.month - 1, s.day).show());
        timeBtn.setOnClickListener(v -> new TimePickerDialog(a, (picker, h, mi) -> {
            s.hour = h; s.minute = mi; timePicked = true; fillButtons();
        }, s.hour, s.minute, true).show());

        timeUnknownBox = check(b, "I don't know my birth time (uses noon; no houses or Ascendant)");
        timeUnknownBox.setOnCheckedChangeListener((v, on) -> timeBtn.setEnabled(!on));
        caption(b, "Time zone (filled in from the birthplace)");
        zoneField = edit("e.g. Asia/Manila", InputType.TYPE_CLASS_TEXT);
        b.addView(zoneField);
        zoneNote = hint(b, "");
        zoneNote.setPadding(0, 0, 0, dp(2));
        zoneNote.setVisibility(View.GONE);

        caption(b, "Birthplace (optional – adds houses, Ascendant & Midheaven)");
        LinearLayout placeRow = row();
        placeField = edit("e.g. Quezon City, Philippines",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        placeRow.addView(placeField, weight1());
        findBtn = new Button(a);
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

        Button rerun = new Button(a);
        rerun.setText("Run the first-time setup again");
        rerun.setOnClickListener(v -> {
            s.setupDone = false;
            s.save(a);
            a.recreate();
        });
        caption(b, "Your natal chart");
        natalGrid = column();
        natalGrid.setPadding(0, dp(4), 0, 0);
        b.addView(natalGrid);
        nakNatal = text("", 13);
        nakNatal.setAlpha(0.8f);
        nakNatal.setPadding(0, dp(4), 0, 0);
        b.addView(nakNatal);
        b.addView(rerun);

        // ===== Simple: notifications =====
        secSimpleNotif = collapsible(root, "Notifications", true);
        LinearLayout sn = secSimpleNotif.body;
        caption(sn, "How much should it tell you?");
        simpleNotifGroup = new RadioGroup(a);
        simpleQuiet = radio(simpleNotifGroup, "Quiet: aspects close to exact, eclipses and stations");
        simpleBalanced = radio(simpleNotifGroup, "Balanced: all your active aspects, plus eclipses, stations, "
                + "New and Full Moons and slow planets changing sign");
        simpleNone = radio(simpleNotifGroup, "None: just use the app");
        simpleNotifCustom = radio(simpleNotifGroup, "Custom (changed in Advanced → Notifications)");
        simpleNotifCustom.setEnabled(false);
        sn.addView(simpleNotifGroup);
        namesSimple = namesBox(sn);

        // ===== Western options: the Arcast widget (the Vedic and HD widgets are in their own sections) =====
        secWidget = collapsible(root, "Western options", false, this::showWidgetPreview);
        LinearLayout wg = secWidget.body;
        TextView widgetHint = text("Used by the Western widget whatever the system. Today's sky, like a weather forecast: a clock with the planetary hour, the slow "
                + "transit acting most strongly on your chart and when it goes exact, a fast planet going exact today, "
                + "your busiest natal point, and the next "
                + "full and new Moons, eclipses, stations and sign changes. It refreshes about every 30 minutes, "
                + "whenever you open the app, and as each planetary hour begins.", 13);
        widgetHint.setAlpha(0.75f);
        widgetHint.setPadding(0, dp(4), 0, dp(10));
        caption(wg, "Western widget (Arcast)");
        wg.addView(widgetHint);
        widgetHourBox = new CheckBox(a);
        widgetHourBox.setText("Planetary hour next to the clock (for your birthplace, or where you are now "
                + "in Advanced → Sky timing)");
        widgetHourBox.setChecked(s.widgetHour);
        widgetHourBox.setOnCheckedChangeListener((v, on) -> {
            s.widgetHour = on;
            Settings.saveWidgetHour(a, on);
            ArcastWidget.requestUpdate(a);
            showWidgetPreview();
        });
        wg.addView(widgetHourBox);
        widgetAngelBox = new CheckBox(a);
        widgetAngelBox.setText("Clock glows on angel numbers: 1:11, 2:22, 3:33, 4:44, 5:55, 11:11, 12:12 and 12:34, "
                + "AM and PM (on a 24-hour clock 13:11 glows as 1:11 PM, and 22:22 glows too)");
        widgetAngelBox.setChecked(s.widgetAngel);
        widgetAngelBox.setOnCheckedChangeListener((v, on) -> {
            s.widgetAngel = on;
            Settings.saveWidgetAngel(a, on);
            ArcastWidget.requestUpdate(a);
            showAngelAllow();
        });
        wg.addView(widgetAngelBox);
        profectionBox = new CheckBox(a);
        profectionBox.setText("Year of… line: your annual profection, the year's lord and house (\"Year of ♄ · 7th house\", "
                + "traditional rulers; off by default)");
        profectionBox.setChecked(s.profectionLine);
        profectionBox.setOnCheckedChangeListener((v, on) -> {
            s.profectionLine = on;
            Settings p = Settings.load(a);
            p.profectionLine = on;
            p.save(a);
            ArcastWidget.requestUpdate(a);
            showWidgetPreview();
        });
        wg.addView(profectionBox);
        // Android 12+ needs "Alarms & reminders" for the glow to start and stop on the minute
        angelAllow = new LinearLayout(a);
        angelAllow.setOrientation(LinearLayout.VERTICAL);
        angelAllow.setPadding(dp(32), 0, 0, dp(6));
        TextView angelWhy = text("For the glow to come on right at 1:11 and go off a minute later, Android needs you "
                + "to allow Arcast \"Alarms & reminders\". These alarms never wake the phone.", 13);
        angelWhy.setAlpha(0.75f);
        angelAllow.addView(angelWhy);
        Button allowAlarms = new Button(a);
        allowAlarms.setText("Allow alarms");
        allowAlarms.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT < 31) return;
            try {
                a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        android.net.Uri.parse("package:" + a.getPackageName())));
            } catch (RuntimeException e) {
                Toast.makeText(a, "Open Android settings → Apps → Arcast → Alarms & reminders", Toast.LENGTH_LONG).show();
            }
        });
        angelAllow.addView(allowAlarms, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wg.addView(angelAllow);
        showAngelAllow();
        widgetPreview = new FrameLayout(a);
        wg.addView(widgetPreview, new LinearLayout.LayoutParams(dp(170), dp(170)));
        Button addWidget = new Button(a);
        addWidget.setText("Add Western widget");
        addWidget.setOnClickListener(v -> pinWidget());
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(10);
        wg.addView(addWidget, wlp);

        // ===== Vedic options (Simple and Advanced) =====
        buildVedicSection(root);

        // ===== Human Design options (Simple and Advanced) =====
        buildHdSection(root);

        // ===== BaZi options (Simple and Advanced) =====
        buildBaziSection(root);

        // ===== Numerology options (0.52) =====
        buildNumSection(root);

        // ===== Gene Keys options (AidaKaze only) =====
        buildGkSection(root);

        // ===== Destiny Matrix options (AidaKaze only) =====
        buildDmSection(root);

        // ===== 2. Chart style =====
        secStyle = collapsible(root, "Chart style", false);
        LinearLayout cs = secStyle.body;
        LinearLayout presets = row();
        Button western = new Button(a);
        western.setText("Western defaults");
        Button vedic = new Button(a);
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
        caption(cs, "Aspects");
        aspectSpin = spinner(new String[]{"Western: by angle (conjunction, square, trine…)",
                "Vedic: graha drishti (7th house for all; Mars 4th and 8th, Jupiter 5th and 9th, Saturn 3rd and 10th)"});
        cs.addView(aspectSpin);
        caption(cs, "Decans (shown in the app only)");
        decanSpin = spinner(Ephemeris.DECAN_SYSTEMS);
        cs.addView(decanSpin);
        zodiacSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                updateAyanamsaEnabled();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        aspectSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                updateMinorEnabled();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        western.setOnClickListener(v -> {
            zodiacSpin.setSelection(Settings.TROPICAL);
            houseSpin.setSelection(Ephemeris.PLACIDUS);
            nodeSpin.setSelection(0);
            if (decanSpin.getSelectedItemPosition() != Ephemeris.DECANS_OFF) decanSpin.setSelection(Ephemeris.DECANS_CHALDEAN);
            styleControls(Settings.STYLE_WESTERN);
            houseSpin.setSelection(Ephemeris.PLACIDUS);
            Toast.makeText(a, "Tropical, Placidus, mean node, Western aspects – tap Save to apply", Toast.LENGTH_SHORT).show();
        });
        vedic.setOnClickListener(v -> {
            zodiacSpin.setSelection(Settings.SIDEREAL);
            ayanamsaSpin.setSelection(0);
            houseSpin.setSelection(Ephemeris.WHOLE_SIGN);
            nodeSpin.setSelection(0);
            if (decanSpin.getSelectedItemPosition() != Ephemeris.DECANS_OFF) decanSpin.setSelection(Ephemeris.DECANS_DREKKANA);
            styleControls(Settings.STYLE_VEDIC);
            Toast.makeText(a, "Sidereal (Lahiri), Whole Sign, mean node, graha drishti – tap Save to apply", Toast.LENGTH_SHORT).show();
        });

        // ===== 3. What to track =====
        secTrack = collapsible(root, "What to track", false);
        LinearLayout tr = secTrack.body;
        caption(tr, "Aspects");
        RadioGroup modes = new RadioGroup(a);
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
        moonBox = new CheckBox(a);
        moonBox.setText("The Moon (notifications: exact alerts only)");
        tr.addView(moonBox);
        chironBox = new CheckBox(a);
        chironBox.setText("Chiron ⚷");
        tr.addView(chironBox);
        outersBox = new CheckBox(a);
        outersBox.setText("Uranus, Neptune and Pluto ♅ ♆ ♇");
        tr.addView(outersBox);
        minorBox = new CheckBox(a);
        minorBox.setText("Minor aspects ⚻ ⚺ ∠ ⚼ (half orb; Western aspects only)");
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
        hereField = edit("City or town", InputType.TYPE_CLASS_TEXT);
        hereRow.addView(hereField, weight1());
        hereFind = new Button(a);
        hereFind.setText("Find");
        hereRow.addView(hereFind);
        tm.addView(hereRow);
        hereStatus = text("", 12);
        hereStatus.setAlpha(0.75f);
        tm.addView(hereStatus);
        Button useBirth = new Button(a);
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
        enabledSwitch = new Switch(a);
        enabledSwitch.setText("Show aspects in the status bar");
        enabledSwitch.setPadding(0, dp(4), 0, dp(4));
        nt.addView(enabledSwitch);
        enabledSwitch.setOnCheckedChangeListener((v, on) -> { if (alertsSwitch.isChecked() != on) alertsSwitch.setChecked(on); });
        alertsSwitch.setOnCheckedChangeListener((v, on) -> { if (enabledSwitch.isChecked() != on) enabledSwitch.setChecked(on); });
        caption(nt, "Notify when an aspect is within");
        notifySpin = spinner(Settings.NOTIFY_LABELS);
        nt.addView(notifySpin);
        TextView notifyHint = text("The Transits tab still lists everything within the full orb. "
                + "Exact aspects always show.", 12);
        notifyHint.setAlpha(0.65f);
        nt.addView(notifyHint);
        quietBox = check(nt, "Quiet alerts: sound only when Mars or a slower planet goes exact");
        TextView quietHint = text("New aspects, and the Sun, Mercury, Venus and the Moon going exact, "
                + "still show in the status bar, without a sound. Part of Quiet.", 12);
        quietHint.setAlpha(0.65f);
        quietHint.setPadding(dp(32), 0, 0, 0);
        nt.addView(quietHint);
        housesBox = new CheckBox(a);
        housesBox.setText("Show natal houses in notifications (needs birthplace)");
        housesBox.setOnClickListener(v -> housesTouched = true);
        nt.addView(housesBox);
        namesAdvanced = namesBox(nt);
        namesSimple.setOnCheckedChangeListener((v, on) -> { if (namesAdvanced.isChecked() != on) namesAdvanced.setChecked(on); });
        namesAdvanced.setOnCheckedChangeListener((v, on) -> { if (namesSimple.isChecked() != on) namesSimple.setChecked(on); });
        caption(nt, "Also notify about (frequent ones start off)");
        nStations = check(nt, "Stations: planets turning retrograde or direct (about 15 a year)");
        nEclipses = check(nt, "Eclipses (4–6 a year)");
        nLunations = check(nt, "New and Full Moons (twice a month)");
        nSlowIngress = check(nt, "Jupiter to Pluto and Chiron changing sign (a few a year)");
        nQuarters = check(nt, "Quarter Moons (twice a month)");
        nFastIngress = check(nt, "Sun to Mars changing sign (about weekly)");
        nMoonIngress = check(nt, "Moon changing sign (every 2–3 days)");
        nVoid = check(nt, "Moon void of course, shown while it lasts (every 2–3 days)");
        nHour = check(nt, "Planetary hour as a status-bar icon, always shown (changes hourly; needs a location)");
        nProgressions = check(nt, "Secondary progressions (advanced, off by default): the progressed Moon changing sign, "
                + "a progressed planet turning retrograde or direct, or coming within 1° of a natal planet (a few a year)");
        TextView legend = text("One status-bar icon per group (moving planet or natal point), the busiest first. "
                + "Its corner shows the aspect, "
                + "or when it makes several: ● all hard  ○ all soft  ◐ mixed  ⊙ conjunctions/quincunxes only. "
                + "The Moon only sends exact alerts.", 12);
        legend.setAlpha(0.65f);
        legend.setPadding(0, dp(8), 0, 0);
        nt.addView(legend);

        // Picking in Simple sets the Advanced controls underneath, so Save has one place to read from.
        simpleNotifGroup.setOnCheckedChangeListener((g, id) -> {
            if (syncing) return;
            int level = id == simpleQuiet.getId() ? Settings.NOTIFY_QUIET
                    : id == simpleNone.getId() ? Settings.NOTIFY_NONE
                    : id == simpleBalanced.getId() ? Settings.NOTIFY_BALANCED : Settings.NOTIFY_CUSTOM;
            Settings t = fromNotifControls();
            t.applyNotifyLevel(level);
            toNotifControls(t);
        });

        wireVedic();

        // 0.54.1: the installed version, and any widget that failed to draw, at the bottom
        aboutText = text("", 12);
        aboutText.setAlpha(0.6f);
        aboutText.setPadding(0, dp(16), 0, dp(8));
        root.addView(aboutText);
        updateAbout();

        // Save stays pinned under the scrolling settings.
        Button save = new Button(a);
        save.setText("Save");
        save.setOnClickListener(v -> { if (save()) a.showTab(MainActivity.TAB_TRANSITS); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(16), dp(4), dp(16), dp(8));
        page.addView(save, lp);
        return page;
    }

    private TextView aboutText;

    /** "Arcast 0.54.1", and under it any widget's last failure to draw. */
    void updateAbout() {
        if (aboutText == null) return;
        String v = "?";
        try {
            v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
            // leave it as ?
        }
        String err = WidgetErrors.summary(a);
        aboutText.setText(a.getString(R.string.app_name) + " " + v
                + (err == null ? "" : "\nA widget couldn't draw itself:\n" + err));
    }

    // ---------- System row and Vedic options ----------

    /** The System row at the top: the active system's badge and name; tapping opens the sheet. */
    void updateSystemRow() {
        if (systemRow == null) return;
        systemRow.removeAllViews();
        ImageView badge = new ImageView(a);
        badge.setImageDrawable(new SystemSwitch.Badge(s.system()));
        systemRow.addView(badge, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout words = column();
        words.setPadding(dp(12), 0, dp(8), 0);
        TextView t = text("System", 17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        words.addView(t);
        TextView l = text(Settings.SYSTEM_NAMES[s.system()] + " · widgets keep their own system", 13);
        l.setAlpha(0.65f);
        words.addView(l);
        systemRow.addView(words, weight1());
        TextView change = text("Change ▾", 15);
        change.setTextColor(ACCENT);
        systemRow.addView(change);
        applySystem();
    }

    private RadioButton[] radios(LinearLayout root, String... labels) {
        RadioGroup g = new RadioGroup(a);
        RadioButton[] out = new RadioButton[labels.length];
        for (int i = 0; i < labels.length; i++) out[i] = radio(g, labels[i]);
        root.addView(g);
        return out;
    }

    private TextView hint(LinearLayout root, String t) {
        TextView h = text(t, 12);
        h.setAlpha(0.65f);
        h.setPadding(dp(32), 0, 0, dp(2));
        root.addView(h);
        return h;
    }

    private void buildNumSection(LinearLayout root) {
        secNum = collapsible(root, "Numerology options", false, this::showNumPreview);
        LinearLayout v = secNum.body;
        TextView why = text("Pythagorean numerology from your birth date. Used when the system is Numerology, and "
                + "always by the Numerology widget.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);
        caption(v, "Personal year");
        numBirthdayBox = check(v, "Start my personal year on my birthday (off: on Jan 1)");
        caption(v, "Status-bar icon");
        numStatusBox = check(v, "Show today's personal day number");
        caption(v, "Numerology alerts (on by default)");
        numMonthBox = check(v, "A new personal month starts");
        numYearBox = check(v, "A new personal year starts");
        caption(v, "Numerology widget (2×2)");
        numPreviews = previewRow(v);
        numPreviews[1].setVisibility(View.GONE);
        Button add = new Button(a);
        add.setText("Add Numerology");
        add.setOnClickListener(x -> pin(NumerologyWidget.class, "Numerology"));
        v.addView(add);
    }

    /** Draws the Numerology widget as it looks right now, off the main thread. */
    private void showNumPreview() {
        if (numPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            android.widget.RemoteViews rv = null;
            try {
                rv = NumWidgets.views(a, NumViews.compute(snap, System.currentTimeMillis()));
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "numerology preview failed", e);
            }
            final android.widget.RemoteViews f = rv;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (f != null) putPreview(numPreviews[0], f);
            });
        }).start();
    }

    private void buildDmSection(LinearLayout root) {
        secDm = collapsible(root, "Destiny Matrix options", false, this::showDmPreview);
        LinearLayout v = secDm.body;
        TextView why = text("Your matrix comes from your birth date. Today's arcana is today's date added up and "
                + "reduced to 1–22.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);
        caption(v, "Status-bar icon");
        dmStatusBox = check(v, "Show today's arcana number");
        caption(v, "Destiny Matrix alerts");
        dmHitBox = check(v, "Today's arcana lands on one of your points (on by default)");
        caption(v, "Destiny Matrix widget (2×2)");
        dmPreviews = previewRow(v);
        dmPreviews[1].setVisibility(View.GONE);
        Button add = new Button(a);
        add.setText("Add Destiny Matrix");
        add.setOnClickListener(x -> pin(DestinyWidget.class, "Destiny Matrix"));
        v.addView(add);
    }

    /** Draws the Destiny Matrix widget as it looks right now, off the main thread. */
    private void showDmPreview() {
        if (dmPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            android.widget.RemoteViews rv = null;
            try {
                rv = DmWidgets.views(a, DmViews.compute(snap, System.currentTimeMillis()));
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "destiny matrix preview failed", e);
            }
            final android.widget.RemoteViews f = rv;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (f != null) putPreview(dmPreviews[0], f);
            });
        }).start();
    }

    private void buildGkSection(LinearLayout root) {
        secGk = collapsible(root, "Gene Keys options", false, this::showGkPreview);
        LinearLayout v = secGk.body;
        TextView why = text("Your keys come from your birth chart: Life's Work and Evolution from your Personality Sun "
                + "and Earth, Radiance and Purpose from your Design Sun and Earth.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);
        caption(v, "Status-bar icon");
        gkStatusBox = check(v, "Show the Sun's key number");
        caption(v, "Gene Keys alerts");
        gkProfileBox = check(v, "The Sun moves onto one of your four profile keys (on by default)");
        gkSunBox = check(v, "The Sun enters any new key, about every 6 days (off by default)");
        caption(v, "Gene Keys widget (2×2)");
        gkPreviews = previewRow(v);
        gkPreviews[1].setVisibility(View.GONE);
        Button add = new Button(a);
        add.setText("Add Gene Keys");
        add.setOnClickListener(x -> pin(GeneKeysWidget.class, "Gene Keys"));
        v.addView(add);
    }

    /** Draws the Gene Keys widget as it looks right now, off the main thread. */
    private void showGkPreview() {
        if (gkPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            android.widget.RemoteViews rv = null;
            try {
                rv = GkWidgets.views(a, GkViews.compute(snap, System.currentTimeMillis()));
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "gene keys preview failed", e);
            }
            final android.widget.RemoteViews f = rv;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (f != null) putPreview(gkPreviews[0], f);
            });
        }).start();
    }

    private void buildBaziSection(LinearLayout root) {
        secBazi = collapsible(root, "BaZi options", false, this::showBaziPreviews);
        LinearLayout v = secBazi.body;
        TextView why = text("Used when the system is BaZi, and by the BaZi widgets unless a widget has its own style.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);

        caption(v, "Write the pillars in");
        bzStyleRadios = radios(v, "English (Yang Fire · Wood Tiger)", "Chinese (丙寅)", "Pinyin (Bing Yin)",
                "Emoji (⚪🔥 · 🌳🐅)");
        hint(v, "Ten Gods stay in English in every style. Emoji look a little different on each phone brand.");

        caption(v, "For your luck pillars");
        TextView sexWhy = text(BaziViews.WHY_SEX, 12);
        sexWhy.setAlpha(0.65f);
        v.addView(sexWhy);
        bzSexRadios = radios(v, "Male", "Female", "Not set (no luck pillars)");

        caption(v, "Day");
        bzDay23Box = check(v, "The day pillar changes at 11 PM (the Rat hour), not midnight");

        caption(v, "Status-bar icon");
        bzStatusBox = check(v, "Show the animal of the current two-hour pillar");

        caption(v, "BaZi alerts (on by default)");
        bzClashBox = check(v, "Tomorrow clashes your day or year branch (the evening before)");
        bzTermBox = check(v, "A new solar term starts a new month pillar");
        bzYearBox = check(v, "The year pillar changes at Li Chun");
        bzLuckBox = check(v, "Your luck pillar changes (a month before, then on the day)");
        caption(v, "BaZi alerts (off by default)");
        bzCombineBox = check(v, "Today combines with your day or year branch");
        bzStemCombineBox = check(v, "Today's stem combines with your Day Master (gold pill on the widget)");
        bzStemClashBox = check(v, "Today's stem clashes with your Day Master (gold pill on the widget)");
        bzHourBox = check(v, "Each new two-hour pillar");
        bzTongShuBox = check(v, "Tong Shu morning note: the day officer, what it suits and what to avoid");

        caption(v, "BaZi widgets (2×2)");
        baziPreviews = previewRow(v);
        LinearLayout pins = row();
        Button day = new Button(a);
        day.setText("Add BaZi Day");
        day.setOnClickListener(x -> pin(BaziDayWidget.class, "BaZi Day"));
        Button season = new Button(a);
        season.setText("Add BaZi Season");
        season.setOnClickListener(x -> pin(BaziSeasonWidget.class, "BaZi Season"));
        pins.addView(day, weight1());
        pins.addView(season, weight1());
        v.addView(pins);
        hint(v, "Long-press a widget on your home screen to give it its own style.");
    }

    private static final int[] STYLE_ORDER = {Bazi.STYLE_ENGLISH, Bazi.STYLE_CHINESE, Bazi.STYLE_PINYIN,
            Bazi.STYLE_EMOJI};

    private String baziSummary() {
        String style = Bazi.STYLE_NAMES[s.bzStyle];
        if (!s.hasBirth()) return "Needs your birth data · " + style;
        try {
            BaziViews.Today t = BaziViews.compute(s, System.currentTimeMillis());
            return Bazi.dayMaster(t.dm(), Bazi.STYLE_PINYIN) + " · " + style
                    + (s.bzSex < 0 ? " · luck direction not set" : "");
        } catch (RuntimeException e) {
            return "Style, alerts and widgets";
        }
    }

    private void fillBazi() {
        for (int i = 0; i < STYLE_ORDER.length; i++) bzStyleRadios[i].setChecked(STYLE_ORDER[i] == s.bzStyle);
        (s.bzSex == Bazi.MALE ? bzSexRadios[0] : s.bzSex == Bazi.FEMALE ? bzSexRadios[1] : bzSexRadios[2]).setChecked(true);
        bzDay23Box.setChecked(s.bzDay23);
        bzStatusBox.setChecked(s.bzStatus);
        bzClashBox.setChecked(s.bzClash);
        bzTermBox.setChecked(s.bzTerm);
        bzYearBox.setChecked(s.bzYear);
        bzLuckBox.setChecked(s.bzLuck);
        bzCombineBox.setChecked(s.bzCombine);
        bzStemCombineBox.setChecked(s.bzStemCombine);
        bzStemClashBox.setChecked(s.bzStemClash);
        bzHourBox.setChecked(s.bzHour);
        bzTongShuBox.setChecked(s.bzTongShu);
    }

    private void saveBazi() {
        for (int i = 0; i < STYLE_ORDER.length; i++) if (bzStyleRadios[i].isChecked()) s.bzStyle = STYLE_ORDER[i];
        s.bzSex = bzSexRadios[0].isChecked() ? Bazi.MALE : bzSexRadios[1].isChecked() ? Bazi.FEMALE : -1;
        s.bzDay23 = bzDay23Box.isChecked();
        s.bzStatus = bzStatusBox.isChecked();
        s.bzClash = bzClashBox.isChecked();
        s.bzTerm = bzTermBox.isChecked();
        s.bzYear = bzYearBox.isChecked();
        s.bzLuck = bzLuckBox.isChecked();
        s.bzCombine = bzCombineBox.isChecked();
        s.bzStemCombine = bzStemCombineBox.isChecked();
        s.bzStemClash = bzStemClashBox.isChecked();
        s.bzHour = bzHourBox.isChecked();
        s.bzTongShu = bzTongShuBox.isChecked();
    }

    private String baziKey() {
        StringBuilder k = new StringBuilder();
        for (CompoundButton b : new CompoundButton[]{bzStyleRadios[0], bzStyleRadios[1], bzStyleRadios[2],
                bzStyleRadios[3], bzSexRadios[0],
                bzSexRadios[1], bzSexRadios[2], bzDay23Box, bzStatusBox, bzClashBox, bzTermBox, bzYearBox, bzLuckBox,
                bzCombineBox, bzHourBox, bzTongShuBox, bzStemCombineBox, bzStemClashBox}) {
            k.append(b.isChecked() ? '1' : '0');
        }
        return k.toString();
    }

    /** Draws the BaZi Day and Season widgets as they look right now, off the main thread. */
    private void showBaziPreviews() {
        if (baziPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            android.widget.RemoteViews day = null, season = null;
            try {
                BaziViews.Today t = BaziViews.compute(snap, System.currentTimeMillis());
                day = BaziWidgets.day(a, t, snap.bzStyle);
                season = BaziWidgets.season(a, t, snap.bzStyle);
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "bazi preview failed", e);
            }
            final android.widget.RemoteViews fd = day, fs = season;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (fd != null) putPreview(baziPreviews[0], fd);
                if (fs != null) putPreview(baziPreviews[1], fs);
            });
        }).start();
    }

    /** General settings always show; each system's own sections show only while that system is active. */
    private void applySystem() {
        if (secBazi == null || secNotif == null || secGk == null || secNum == null || secDm == null) return;
        int sys = s.system();
        boolean astro = sys == Settings.SYSTEM_WESTERN || sys == Settings.SYSTEM_VEDIC;
        boolean adv = s.advanced;
        modeRow.setVisibility(astro ? View.VISIBLE : View.GONE);
        modeHint.setVisibility(astro ? View.VISIBLE : View.GONE);
        alertsSwitch.setVisibility(astro ? View.GONE : View.VISIBLE);
        secSimpleNotif.wrap.setVisibility(astro && !adv ? View.VISIBLE : View.GONE);
        secStyle.wrap.setVisibility(astro && adv ? View.VISIBLE : View.GONE);
        secTrack.wrap.setVisibility(astro && adv ? View.VISIBLE : View.GONE);
        secTiming.wrap.setVisibility(astro && adv ? View.VISIBLE : View.GONE);
        secNotif.wrap.setVisibility(astro && adv ? View.VISIBLE : View.GONE);
        secWidget.wrap.setVisibility(sys == Settings.SYSTEM_WESTERN ? View.VISIBLE : View.GONE);
        secVedic.wrap.setVisibility(sys == Settings.SYSTEM_VEDIC ? View.VISIBLE : View.GONE);
        secHd.wrap.setVisibility(sys == Settings.SYSTEM_HD ? View.VISIBLE : View.GONE);
        secBazi.wrap.setVisibility(sys == Settings.SYSTEM_BAZI ? View.VISIBLE : View.GONE);
        secGk.wrap.setVisibility(sys == Settings.SYSTEM_GK ? View.VISIBLE : View.GONE);
        secNum.wrap.setVisibility(sys == Settings.SYSTEM_NUM ? View.VISIBLE : View.GONE);
        secDm.wrap.setVisibility(sys == Settings.SYSTEM_DM ? View.VISIBLE : View.GONE);
    }

    private void buildVedicSection(LinearLayout root) {
        secVedic = collapsible(root, "Vedic options", false, this::showVedicPreviews);
        LinearLayout v = secVedic.body;
        TextView why = text("Used when the system is Vedic, and always by the Vedic widgets.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);

        caption(v, "Ayanamsa");
        vAyanamsaSpin = spinner(Ephemeris.AYANAMSA_NAMES);
        v.addView(vAyanamsaSpin);

        caption(v, "Count houses from");
        RadioButton[] basis = radios(v, "Both the Moon and the Lagna (☽ and L pills)", "The natal Moon only (☽)",
                "The Lagna only (L)");
        basisBoth = basis[0]; basisMoon = basis[1]; basisLagna = basis[2];

        vedhaBox = check(v, "Vedha: grey out a good house that another planet blocks");
        hint(v, "Counted from the Moon. The Sun and Saturn don't block each other, nor do the Moon and Mercury.");

        caption(v, "Daily window");
        RadioButton[] win = radios(v, "South Indian: Rahu Kaal", "North Indian: Abhijit muhurta and Choghadiya");
        windowSouth = win[0]; windowNorth = win[1];

        caption(v, "Status-bar icon");
        vStatusBox = check(v, "Show a Vedic icon in the status bar (“RK” during Rahu Kaal)");
        RadioButton[] icon = radios(v, "The Hora's planet", "Today's tara (1–9)");
        iconHora = icon[0]; iconTara = icon[1];
        vStatusBox.setOnCheckedChangeListener((b, on) -> { iconHora.setEnabled(on); iconTara.setEnabled(on); });

        caption(v, "Vedic alerts (on by default)");
        vDashaBox = check(v, "Dasha and antardasha changes");
        vSadeSatiBox = check(v, "Sade Sati starting or changing phase");
        vSlowSignBox = check(v, "Jupiter, Saturn, Rahu and Ketu changing sign (with ☽ and L houses)");
        vEclipseBox = check(v, "Eclipses");
        vChandrashtamaBox = check(v, "Chandrashtama: the Moon in the 8th from your natal Moon");
        caption(v, "Vedic alerts (off by default)");
        vRahuKaalBox = check(v, "Rahu Kaal starting (daily)");
        vNakshatraBox = check(v, "Moon changing nakshatra, with the tara (about daily)");
        vMorningBox = check(v, "A morning note when the tithi, yoga or karana is one to avoid");

        caption(v, "Vedic widgets (2×2)");
        vedicPreviews = previewRow(v);
        LinearLayout pins = row();
        Button sky = new Button(a);
        sky.setText("Add Vedic Sky");
        sky.setOnClickListener(x -> pin(VedicSkyWidget.class, "Vedic Sky"));
        Button day = new Button(a);
        day.setText("Add Vedic Day");
        day.setOnClickListener(x -> pin(VedicDayWidget.class, "Vedic Day"));
        pins.addView(sky, weight1());
        pins.addView(day, weight1());
        v.addView(pins);
    }

    /** Keeps the Vedic ayanamsa and eclipse controls in step with their twins in Advanced. */
    private void wireVedic() {
        vAyanamsaSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (ayanamsaSpin.getSelectedItemPosition() != pos) ayanamsaSpin.setSelection(pos);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        AdapterView.OnItemSelectedListener old = ayanamsaSpin.getOnItemSelectedListener();
        ayanamsaSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (vAyanamsaSpin.getSelectedItemPosition() != pos) vAyanamsaSpin.setSelection(pos);
                if (old != null) old.onItemSelected(parent, view, pos, id);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
        vEclipseBox.setOnCheckedChangeListener((b, on) -> { if (nEclipses.isChecked() != on) nEclipses.setChecked(on); });
        nEclipses.setOnCheckedChangeListener((b, on) -> { if (vEclipseBox.isChecked() != on) vEclipseBox.setChecked(on); });
    }

    private void buildHdSection(LinearLayout root) {
        secHd = collapsible(root, "Human Design options", false, this::showHdPreviews);
        LinearLayout v = secHd.body;
        TextView why = text("Used when the system is Human Design, and always by the HD widgets.", 13);
        why.setAlpha(0.7f);
        why.setPadding(0, 0, 0, dp(6));
        v.addView(why);

        caption(v, "Status-bar icon");
        hdStatusBox = check(v, "Show the Sun's gate number in the status bar");

        caption(v, "Human Design alerts (on by default)");
        hdChannelBox = check(v, "A transit (the Sun and slower) completes one of your channels");
        hdSunGateBox = check(v, "The Sun enters a new gate (about weekly)");
        hdCentersBox = check(v, "A transit defines one of your open centers for a day or longer");
        caption(v, "Human Design alerts (off by default)");
        hdMoonChannelBox = check(v, "The Moon completes one of your channels (a few times a day)");
        hdMoonGateBox = check(v, "The Moon changes gate (about every 10 hours)");
        caption(v, "Reflector alerts (for a Reflector's chart)");
        hdDoneBox = check(v, "Your decision's Moon cycle is complete (on by default)");
        hdSteadyBox = check(v, "Your steadiest days in the Moon cycle, when the Moon defines the most of your "
                + "centers (off by default)");

        caption(v, "Chart view");
        hdColorsBox = check(v, "Show your four Colors (Determination, Motivation, Environment, Perspective)");
        hint(v, "These need an exact birth time: a few minutes can change them.");

        caption(v, "Chart to use");
        String[] samples = new String[HumanDesign.TYPES.length + 1];
        samples[0] = "Your chart";
        for (int i = 0; i < HumanDesign.TYPES.length; i++) samples[i + 1] = "Sample " + HumanDesign.TYPES[i];
        hdSampleSpin = spinner(samples);
        v.addView(hdSampleSpin);
        TextView sampleWhy = text("A sample chart lets you try another Type's screens, widgets and alerts. Your own "
                + "birth data stays as it is.", 12);
        sampleWhy.setAlpha(0.65f);
        v.addView(sampleWhy);

        caption(v, "Human Design widgets (2×2)");
        hdPreviews = previewRow(v);
        LinearLayout pins = row();
        Button sky = new Button(a);
        sky.setText("Add HD Sky");
        sky.setOnClickListener(x -> pin(HdSkyWidget.class, "HD Sky"));
        Button day = new Button(a);
        day.setText("Add HD Day");
        day.setOnClickListener(x -> pin(HdDayWidget.class, "HD Day"));
        pins.addView(sky, weight1());
        pins.addView(day, weight1());
        v.addView(pins);
    }

    private String hdSummary() {
        if (!s.hasBirth() && s.hdSample < 0) return "Needs your birth data";
        try {
            HumanDesign.Chart ch = HdViews.natal(s);
            return (s.hdSample >= 0 ? HdViews.sampleLabel(s) + ": " : "") + HumanDesign.TYPES[ch.type] + " · " + HumanDesign.AUTHORITIES[ch.authority] + " · " + ch.profile();
        } catch (RuntimeException e) {
            return "Status icon, alerts and widgets";
        }
    }

    private void fillHd() {
        detailedBox.setChecked(s.detailedExplanations);
        plainBox.setChecked(s.plainLabels);
        hdStatusBox.setChecked(s.hdStatus);
        hdChannelBox.setChecked(s.hdChannel);
        hdSunGateBox.setChecked(s.hdSunGate);
        hdCentersBox.setChecked(s.hdCenters);
        hdMoonChannelBox.setChecked(s.hdMoonChannel);
        hdMoonGateBox.setChecked(s.hdMoonGate);
        hdDoneBox.setChecked(s.hdDecisionDone);
        hdSteadyBox.setChecked(s.hdSteadyDays);
        hdColorsBox.setChecked(s.hdColors);
        hdSampleSpin.setSelection(s.hdSample + 1);
    }

    private void saveHd() {
        s.detailedExplanations = detailedBox.isChecked();
        s.plainLabels = plainBox.isChecked();
        s.hdStatus = hdStatusBox.isChecked();
        s.hdChannel = hdChannelBox.isChecked();
        s.hdSunGate = hdSunGateBox.isChecked();
        s.hdCenters = hdCentersBox.isChecked();
        s.hdMoonChannel = hdMoonChannelBox.isChecked();
        s.hdMoonGate = hdMoonGateBox.isChecked();
        s.hdDecisionDone = hdDoneBox.isChecked();
        s.hdSteadyDays = hdSteadyBox.isChecked();
        s.hdColors = hdColorsBox.isChecked();
        int sample = hdSampleSpin.getSelectedItemPosition() - 1;
        if (sample != s.hdSample) s.hdDecisionStart = 0;   // a decision belongs to the chart it started on
        s.hdSample = sample;
    }

    private String hdKey() {
        StringBuilder k = new StringBuilder();
        for (CheckBox b : new CheckBox[]{detailedBox, plainBox, hdStatusBox, hdChannelBox, hdSunGateBox, hdCentersBox,
                hdMoonChannelBox, hdMoonGateBox, hdDoneBox, hdSteadyBox, hdColorsBox}) {
            k.append(b.isChecked() ? '1' : '0');
        }
        k.append(hdSampleSpin.getSelectedItemPosition());
        return k.toString();
    }

    private void fillVedic() {
        vAyanamsaSpin.setSelection(s.ayanamsa);
        (s.houseBasis == Settings.BASIS_MOON ? basisMoon : s.houseBasis == Settings.BASIS_LAGNA ? basisLagna
                : basisBoth).setChecked(true);
        vedhaBox.setChecked(s.vedha);
        (s.dailyWindow == Settings.WINDOW_NORTH ? windowNorth : windowSouth).setChecked(true);
        vStatusBox.setChecked(s.vedicStatus);
        (s.statusTara ? iconTara : iconHora).setChecked(true);
        iconHora.setEnabled(s.vedicStatus);
        iconTara.setEnabled(s.vedicStatus);
        vDashaBox.setChecked(s.vDasha);
        vSadeSatiBox.setChecked(s.vSadeSati);
        vSlowSignBox.setChecked(s.vSlowSign);
        vEclipseBox.setChecked(s.notifEclipses);
        vChandrashtamaBox.setChecked(s.vChandrashtama);
        vRahuKaalBox.setChecked(s.vRahuKaal);
        vNakshatraBox.setChecked(s.vNakshatra);
        vMorningBox.setChecked(s.vMorning);
    }

    private void saveVedic() {
        s.houseBasis = basisMoon.isChecked() ? Settings.BASIS_MOON : basisLagna.isChecked() ? Settings.BASIS_LAGNA
                : Settings.BASIS_BOTH;
        s.vedha = vedhaBox.isChecked();
        s.dailyWindow = windowNorth.isChecked() ? Settings.WINDOW_NORTH : Settings.WINDOW_SOUTH;
        s.vedicStatus = vStatusBox.isChecked();
        s.statusTara = iconTara.isChecked();
        s.vDasha = vDashaBox.isChecked();
        s.vSadeSati = vSadeSatiBox.isChecked();
        s.vSlowSign = vSlowSignBox.isChecked();
        s.vChandrashtama = vChandrashtamaBox.isChecked();
        s.vRahuKaal = vRahuKaalBox.isChecked();
        s.vNakshatra = vNakshatraBox.isChecked();
        s.vMorning = vMorningBox.isChecked();
    }

    private String vedicKey() {
        StringBuilder k = new StringBuilder();
        for (CompoundButton b : new CompoundButton[]{basisBoth, basisMoon, basisLagna, vedhaBox, windowSouth, windowNorth,
                vStatusBox, iconHora, iconTara, vDashaBox, vSadeSatiBox, vSlowSignBox, vChandrashtamaBox, vRahuKaalBox,
                vNakshatraBox, vMorningBox}) {
            k.append(b.isChecked() ? '1' : '0');
        }
        return k.toString();
    }

    private void pin(Class<?> provider, String name) {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            m.requestPinAppWidget(new android.content.ComponentName(a, provider), null, null);
        } else {
            Toast.makeText(a, "Long-press your home screen, tap Widgets, and look for Arcast " + name + ".",
                    Toast.LENGTH_LONG).show();
        }
    }

    private CheckBox namesBox(LinearLayout root) {
        CheckBox b = check(root, "Show planet names (\u201cSaturn \u25A1 natal Mars\u201d)");
        TextView hint = text("Off: symbols only (\u201c\u2644 \u25A1 \u2642\uFE0E\u201d)", 12);
        hint.setAlpha(0.65f);
        hint.setPadding(dp(32), 0, 0, 0);
        root.addView(hint);
        return b;
    }

    /** Simple shows birth details, how much to notify and each system's options; Advanced shows everything. */
    private void setAdvanced(boolean on) {
        if (on != s.advanced) {
            s.advanced = on;
            Settings.saveAdvanced(a, on);
        }
        if (!on) syncSimple();
        applyMode();
    }

    private void applyMode() {
        boolean adv = s.advanced;
        styleSegments(modeSeg, adv ? 1 : 0);
        modeHint.setText(adv ? "Every option: chart style, what to track, sky timing and each kind of notification."
                : "Just the essentials. Chart style, orbs, decans, minor aspects and more are in Advanced.");
        applySystem();
    }

    /** Sets the Simple choices from what the Advanced controls hold now (saved or not). */
    private void syncSimple() {
        syncing = true;
        int level = fromNotifControls().notifyLevel();
        simpleNotifCustom.setVisibility(level == Settings.NOTIFY_CUSTOM ? View.VISIBLE : View.GONE);
        (level == Settings.NOTIFY_QUIET ? simpleQuiet : level == Settings.NOTIFY_BALANCED ? simpleBalanced
                : level == Settings.NOTIFY_NONE ? simpleNone : simpleNotifCustom).setChecked(true);
        syncing = false;
    }

    /** The Vedic and Western presets also set the aspects, Chiron, Uranus–Pluto and minor aspects (unsaved until Save). */
    private void styleControls(int style) {
        Settings t = s.copy();              // keeps Western's remembered houses and bodies
        t.zodiac = zodiacSpin.getSelectedItemPosition();
        t.houseSystem = houseSpin.getSelectedItemPosition();
        t.vedicAspects = aspectSpin.getSelectedItemPosition() == 1;
        t.includeChiron = chironBox.isChecked();
        t.outerPlanets = outersBox.isChecked();
        t.minorAspects = minorBox.isChecked();
        t.applyStyle(style);
        zodiacSpin.setSelection(t.zodiac);
        houseSpin.setSelection(t.houseSystem);
        aspectSpin.setSelection(t.vedicAspects ? 1 : 0);
        chironBox.setChecked(t.includeChiron);
        outersBox.setChecked(t.outerPlanets);
        minorBox.setChecked(t.minorAspects);
        updateMinorEnabled();
    }

    /** Minor aspects are angles, so they only go with Western aspects. */
    private void updateMinorEnabled() {
        if (minorBox == null || aspectSpin == null) return;
        boolean western = aspectSpin.getSelectedItemPosition() == 0;
        minorBox.setEnabled(western);
        minorBox.setAlpha(western ? 1f : 0.5f);
    }

    /** The notification controls as a scratch Settings (only the notification fields are meaningful). */
    private Settings fromNotifControls() {
        Settings t = new Settings();
        t.enabled = enabledSwitch.isChecked();
        t.notifyOrb = notifySpin.getSelectedItemPosition();
        t.notifStations = nStations.isChecked();
        t.notifEclipses = nEclipses.isChecked();
        t.notifLunations = nLunations.isChecked();
        t.notifSlowIngress = nSlowIngress.isChecked();
        t.notifQuarters = nQuarters.isChecked();
        t.notifFastIngress = nFastIngress.isChecked();
        t.notifMoonIngress = nMoonIngress.isChecked();
        t.notifVoid = nVoid.isChecked();
        t.notifHour = nHour.isChecked();
        t.quietAlerts = quietBox.isChecked();
        return t;
    }

    private void toNotifControls(Settings t) {
        enabledSwitch.setChecked(t.enabled);
        notifySpin.setSelection(t.notifyOrb);
        nStations.setChecked(t.notifStations);
        nEclipses.setChecked(t.notifEclipses);
        nLunations.setChecked(t.notifLunations);
        nSlowIngress.setChecked(t.notifSlowIngress);
        nQuarters.setChecked(t.notifQuarters);
        nFastIngress.setChecked(t.notifFastIngress);
        nMoonIngress.setChecked(t.notifMoonIngress);
        nVoid.setChecked(t.notifVoid);
        nHour.setChecked(t.notifHour);
        quietBox.setChecked(t.quietAlerts);
    }

    private static final String[] LEVELS = {"Quiet", "Balanced", "None", "Custom"};

    /** One-line summaries under each settings section title. */
    void updateSummaries() {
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
                + (s.outerPlanets ? "" : " · no Uranus–Pluto") + (s.vedicAspects ? " · Rahu, Ketu" : "")
                + (s.minorAspects ? " · minor aspects" : "")
                + String.format(Locale.US, " · orbs %s° / %s°", trim(s.orbPersonal), trim(s.orbOuter)));
        secTiming.summary.setText((s.hasHere() ? s.herePlace : s.hasLocation() ? "Birthplace" : "No location")
                + " · void: " + (s.vocModern ? "Sun–Pluto" : "Sun–Saturn"));
        secNotif.summary.setText(!s.enabled ? "Off"
                : "On · within " + Settings.NOTIFY_LABELS[s.notifyOrb]
                + (s.groupBy == Settings.GROUP_NATAL ? " · by natal point" : " · by transiting planet")
                + (s.showHousesInNotif() ? " · houses" : "") + (s.showNames ? " · names" : " · symbols"));
        secSimpleNotif.summary.setText(LEVELS[s.notifyLevel()] + (s.enabled ? s.showNames ? " · planet names" : " · symbols only" : ""));
        secVedic.summary.setText("Houses from " + (s.houseBasis == Settings.BASIS_MOON ? "the Moon"
                : s.houseBasis == Settings.BASIS_LAGNA ? "the Lagna" : "the Moon and Lagna")
                + (s.vedha ? " · vedha" : "") + " · " + (s.dailyWindow == Settings.WINDOW_NORTH ? "Abhijit, Choghadiya"
                : "Rahu Kaal") + " · " + Ephemeris.AYANAMSA_NAMES[s.ayanamsa].replaceAll(" \\(.*\\)", ""));
        updateSystemRow();
        int widgets = widgetCount();
        secWidget.summary.setText(widgets == 0 ? "Western widget not on your home screen yet"
                : widgets == 1 ? "Western widget on your home screen" : widgets + " Western widgets on your home screen");
        secHd.summary.setText(hdSummary());
        secBazi.summary.setText(baziSummary());
    }

    private int widgetCount() {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        if (m == null) return 0;
        int[] ids = m.getAppWidgetIds(new android.content.ComponentName(a, ArcastWidget.class));
        return ids == null ? 0 : ids.length;
    }

    /** Shows the "Allow alarms" line while the glow is on but the phone doesn't allow on-the-minute alarms. */
    private void showAngelAllow() {
        if (angelAllow == null) return;
        angelAllow.setVisibility(s.widgetAngel && !ArcastWidget.exactAllowed(a) ? View.VISIBLE : View.GONE);
    }

    /** Draws the widget as it looks right now (same views as on the home screen), off the main thread. */
    private void showWidgetPreview() {
        if (widgetPreview == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            Forecast f = Forecast.make(snap.western(), System.currentTimeMillis());
            final ArcastWidget.Fit fit = ArcastWidget.fit(170, 170, f.hour != null, f.ready && f.today != null,
                    f.profection != null, true, f.ready && f.top != null);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                widgetPreview.removeAllViews();
                try {
                    widgetPreview.addView(ArcastWidget.views(a, f, fit).apply(a, widgetPreview));
                } catch (RuntimeException e) {
                    widgetPreview.addView(text("Preview not available.", 13));
                }
            });
        }).start();
    }

    private static final int PREVIEW_DP = 160;

    /** Two widget-sized frames side by side, for a section's pair of widgets. */
    private FrameLayout[] previewRow(LinearLayout parent) {
        LinearLayout r = row();
        r.setPadding(0, dp(2), 0, dp(8));
        FrameLayout[] f = {new FrameLayout(a), new FrameLayout(a)};
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(PREVIEW_DP), dp(PREVIEW_DP));
        r.addView(f[0], lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(dp(PREVIEW_DP), dp(PREVIEW_DP));
        lp2.setMarginStart(dp(8));
        r.addView(f[1], lp2);
        parent.addView(r);
        return f;
    }

    private void putPreview(FrameLayout frame, android.widget.RemoteViews rv) {
        frame.removeAllViews();
        try {
            frame.addView(rv.apply(a, frame));
        } catch (RuntimeException e) {
            frame.addView(text("Preview not available.", 13));
        }
    }

    /** Draws the Vedic Sky and Vedic Day widgets as they look right now, off the main thread. */
    private void showVedicPreviews() {
        if (vedicPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            long now = System.currentTimeMillis();
            android.widget.RemoteViews sky = null, day = null;
            try {
                VedicViews.Today t = VedicViews.compute(snap, now, snap.hasBirth());
                sky = VedicWidgets.sky(a, snap.hasBirth() ? t : null, PREVIEW_DP);
                day = VedicWidgets.day(a, t, PREVIEW_DP);
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "vedic preview failed", e);
            }
            final android.widget.RemoteViews fs = sky, fd = day;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (fs != null) putPreview(vedicPreviews[0], fs);
                if (fd != null) putPreview(vedicPreviews[1], fd);
            });
        }).start();
    }

    /** Draws the HD Sky and HD Day widgets as they look right now, off the main thread. */
    private void showHdPreviews() {
        if (hdPreviews == null) return;
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            android.widget.RemoteViews sky = null, day = null;
            try {
                HdViews.Today t = HdViews.compute(snap, System.currentTimeMillis(), true);
                sky = HdWidgets.sky(a, t);
                day = HdWidgets.day(a, t);
            } catch (RuntimeException e) {
                android.util.Log.e("SettingsTab", "hd preview failed", e);
            }
            final android.widget.RemoteViews fs = sky, fd = day;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (fs != null) putPreview(hdPreviews[0], fs);
                if (fd != null) putPreview(hdPreviews[1], fd);
            });
        }).start();
    }

    /** Asks the launcher to put the widget on the home screen (Android 8+, if the launcher supports it). */
    private void pinWidget() {
        android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(a);
        if (m != null && m.isRequestPinAppWidgetSupported()) {
            m.requestPinAppWidget(new android.content.ComponentName(a, ArcastWidget.class), null, null);
        } else {
            Toast.makeText(a, "Long-press your home screen, tap Widgets, and look for Arcast.", Toast.LENGTH_LONG).show();
        }
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    private void updateAyanamsaEnabled() {
        boolean sidereal = zodiacSpin.getSelectedItemPosition() == Settings.SIDEREAL;
        ayanamsaSpin.setEnabled(sidereal);
        ayanamsaSpin.setAlpha(sidereal ? 1f : 0.4f);
    }

    private RadioButton radio(RadioGroup group, String label) {
        RadioButton b = new RadioButton(a);
        b.setId(View.generateViewId());
        b.setText(label);
        group.addView(b);
        return b;
    }

    // ---------- birthplace search ----------

    private void findPlace() {
        String q = placeField.getText().toString().trim();
        if (q.isEmpty()) {
            Toast.makeText(a, "Type a city or town first.", Toast.LENGTH_SHORT).show();
            return;
        }
        findBtn.setEnabled(false);
        placeStatus.setText("Searching…");
        new Thread(() -> {
            List<Geo.Place> found;
            String error = null;
            try {
                found = Geo.search(a.getApplicationContext(), q);
            } catch (Exception e) {
                found = new ArrayList<>();
                error = "Couldn't search right now – check your internet connection.";
            }
            final List<Geo.Place> results = found;
            final String err = error;
            a.runOnUiThread(() -> showPlaces(q, results, err));
        }).start();
    }

    private void findHere() {
        String q = hereField.getText().toString().trim();
        if (q.isEmpty()) { Toast.makeText(a, "Type a city or town first.", Toast.LENGTH_SHORT).show(); return; }
        hereFind.setEnabled(false);
        hereStatus.setText("Searching…");
        new Thread(() -> {
            List<Geo.Place> found;
            String error = null;
            try { found = Geo.search(a.getApplicationContext(), q); }
            catch (Exception e) { found = new ArrayList<>(); error = "Couldn't search right now – check your internet connection."; }
            final List<Geo.Place> results = found;
            final String err = error;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                hereFind.setEnabled(true);
                if (err != null) { hereStatus.setText(err); return; }
                if (results.isEmpty()) { hereStatus.setText("No match for “" + q + "”."); return; }
                if (results.size() == 1) { useHere(results.get(0)); return; }
                String[] labels = new String[results.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = results.get(i).label;
                new AlertDialog.Builder(a).setTitle("Which one?")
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
        if (a.isFinishing() || a.isDestroyed()) return;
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
        new AlertDialog.Builder(a)
                .setTitle("Which one?")
                .setItems(labels, (d, i) -> usePlace(results.get(i)))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void usePlace(Geo.Place p) {
        latField.setText(String.format(Locale.US, "%.4f", p.lat));
        lonField.setText(String.format(Locale.US, "%.4f", p.lon));
        placeStatus.setText(String.format(Locale.US, "📍 %s · finding its time zone…", p.label));
        lookUpZone(p, tz -> {
            if (tz != null) zoneField.setText(tz);
            placeStatus.setText(String.format(Locale.US, "📍 %s%s – tap Save to apply", p.label,
                    tz != null ? " · " + tz : " · set the time zone yourself"));
        });
    }

    // ---------- data ----------

    private void fillButtons() {
        dateBtn.setText(datePicked || s.hasBirth()
                ? String.format(Locale.US, "%04d-%02d-%02d", s.year, s.month, s.day) : "Choose date");
        timeBtn.setText(timePicked || s.hasBirth()
                ? String.format(Locale.US, "%02d:%02d", s.hour, s.minute) : "Choose time");
    }

    /** The birth time's offset that day (and daylight saving, a skipped or repeated hour, local mean time). */
    private void showZoneNote() {
        if (zoneNote == null) return;
        String t = "";
        if (s.hasBirth() && !s.timeUnknown) {
            try { t = BirthZone.describe(s.birthZone()); } catch (RuntimeException e) { t = ""; }
        }
        zoneNote.setText(t);
        zoneNote.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    void fillFields() {
        fillButtons();
        zoneField.setText(s.zoneId);
        showZoneNote();
        timeUnknownBox.setChecked(s.timeUnknown);
        timeBtn.setEnabled(!s.timeUnknown);
        placeField.setText(s.place);
        if (s.hasLocation()) {
            latField.setText(String.valueOf(s.latitude));
            lonField.setText(String.valueOf(s.longitude));
        }
        orbPField.setText(String.valueOf(s.orbPersonal));
        orbOField.setText(String.valueOf(s.orbOuter));
        moonBox.setChecked(s.includeMoon);
        chironBox.setChecked(s.includeChiron);
        outersBox.setChecked(s.outerPlanets);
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
        aspectSpin.setSelection(s.vedicAspects ? 1 : 0);
        updateMinorEnabled();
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
        nProgressions.setChecked(s.progressionAlerts);
        quietBox.setChecked(s.quietAlerts);
        if (profectionBox.isChecked() != s.profectionLine) profectionBox.setChecked(s.profectionLine);
        fillVedic();
        fillHd();
        fillBazi();
        numBirthdayBox.setChecked(s.numFromBirthday);
        numStatusBox.setChecked(s.numStatus);
        numMonthBox.setChecked(s.numMonthAlert);
        numYearBox.setChecked(s.numYearAlert);
        dmHitBox.setChecked(s.dmHitAlert);
        dmStatusBox.setChecked(s.dmStatus);
        gkStatusBox.setChecked(s.gkStatus);
        gkProfileBox.setChecked(s.gkProfileSun);
        gkSunBox.setChecked(s.gkSunKey);
        alertsSwitch.setChecked(s.enabled);
        if (widgetHourBox.isChecked() != s.widgetHour) widgetHourBox.setChecked(s.widgetHour);
        if (widgetAngelBox.isChecked() != s.widgetAngel) widgetAngelBox.setChecked(s.widgetAngel);
        vocSpin.setSelection(s.vocModern ? 0 : 1);
        namesSimple.setChecked(s.showNames);
        namesAdvanced.setChecked(s.showNames);
        hereField.setText(s.herePlace);
        hereStatus.setText(s.hasHere() ? "📍 " + s.herePlace : "Using your birthplace");
        updateAyanamsaEnabled();
        syncSimple();
        applyMode();
        updateSummaries();
        savedForm = formKey();
    }

    private static double parseOr(String text, double fallback) {
        try { return Double.parseDouble(text.trim()); } catch (Exception e) { return fallback; }
    }

    /** Saves the form; false (with a message) when something has to be fixed first. */
    boolean save() {
        String chartBefore = chartKey(s);
        boolean unknown = timeUnknownBox.isChecked();
        // With no birth chart saved yet, only save one once the date (and the time, or "don't know") is picked.
        boolean birthReady = s.hasBirth() || (datePicked && (timePicked || unknown));
        if (!s.hasBirth() && datePicked && !birthReady) {
            Toast.makeText(a, "Choose your birth time, or tick “I don't know my birth time”.", Toast.LENGTH_LONG).show();
            return false;
        }
        String zone = zoneField.getText().toString().trim();
        if (birthReady) {
            if (!Geo.isZone(zone)) {
                Toast.makeText(a, "Unknown time zone “" + zone + "”. Use a name like Asia/Manila.",
                        Toast.LENGTH_LONG).show();
                return false;
            }
            s.zoneId = zone;
            s.timeUnknown = unknown;
            if (s.timeUnknown) { s.hour = 12; s.minute = 0; }
            s.recomputeUtc();
        }
        double lat = parseOr(latField.getText().toString(), Double.NaN);
        double lon = parseOr(lonField.getText().toString(), Double.NaN);
        if (!Double.isNaN(lat) && (lat < -89 || lat > 89)) lat = Double.NaN;
        if (!Double.isNaN(lon) && (lon < -180 || lon > 180)) lon = Double.NaN;
        s.latitude = lat;
        s.longitude = lon;
        s.place = placeField.getText().toString().trim();
        if (birthReady) {
            // Again now the birthplace is in: before standard time, local mean time comes from its longitude
            s.recomputeUtc();
            BirthZone.Result bz = s.birthZone();
            if (bz.kind == BirthZone.GAP || bz.kind == BirthZone.OVERLAP) {
                Toast.makeText(a, BirthZone.describe(bz), Toast.LENGTH_LONG).show();
            }
            showZoneNote();
        }
        s.orbPersonal = Math.max(0.1, Math.min(10, parseOr(orbPField.getText().toString(), 1.0)));
        s.orbOuter = Math.max(0.1, Math.min(10, parseOr(orbOField.getText().toString(), 1.5)));
        if (!s.vedicAspects && aspectSpin.getSelectedItemPosition() == 1) {
            // Going Vedic here: remember Western's houses and bodies for the way back
            s.westHouse = s.houseSystem;
            s.westChiron = s.includeChiron;
            s.westOuter = s.outerPlanets;
            s.westMinor = s.minorAspects;
        }
        s.includeMoon = moonBox.isChecked();
        s.includeChiron = chironBox.isChecked();
        s.outerPlanets = outersBox.isChecked();
        s.vedicAspects = aspectSpin.getSelectedItemPosition() == 1;
        s.minorAspects = minorBox.isChecked() && !s.vedicAspects;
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
        s.quietAlerts = quietBox.isChecked();
        s.vocModern = vocSpin.getSelectedItemPosition() == 0;
        s.showNames = namesAdvanced.isChecked();
        s.progressionAlerts = nProgressions.isChecked();
        saveVedic();
        saveHd();
        saveBazi();
        s.numFromBirthday = numBirthdayBox.isChecked();
        s.numStatus = numStatusBox.isChecked();
        s.numMonthAlert = numMonthBox.isChecked();
        s.numYearAlert = numYearBox.isChecked();
        s.dmHitAlert = dmHitBox.isChecked();
        s.dmStatus = dmStatusBox.isChecked();
        s.gkStatus = gkStatusBox.isChecked();
        s.gkProfileSun = gkProfileBox.isChecked();
        s.gkSunKey = gkSunBox.isChecked();
        if (pendingHerePlace != null) {
            s.hereLat = pendingHereLat;
            s.hereLon = pendingHereLon;
            s.herePlace = pendingHerePlace;
            pendingHerePlace = null;
        }
        a.upcomingChanged();      // settings may change the timeline
        s.save(a);
        // A new chart or new things to track would make every aspect found "new": post them quietly once.
        if (!chartBefore.equals(chartKey(s))) Notifier.startQuietly(a);

        if (s.enabled && s.canRun()) TransitJobService.schedule(a);
        else TransitJobService.cancel(a);
        a.refresh();
        a.updateSystemChip();
        ArcastWidget.requestUpdate(a);
        VedicWidgets.requestUpdate(a);
        HdWidgets.requestUpdate(a);
        BaziWidgets.requestUpdate(a);
        NumWidgets.requestUpdate(a);
        GkWidgets.requestUpdate(a);
        DmWidgets.requestUpdate(a);
        updateSummaries();
        savedForm = formKey();
        Toast.makeText(a, "Saved", Toast.LENGTH_SHORT).show();
        return true;
    }

    // ---------- unsaved changes ----------

    /** The form as it was last filled in or saved, to tell whether anything changed since. */
    private String savedForm;

    /** Everything Save reads, as one string (the widget boxes and Simple/Advanced save at once, so they're left out). */
    private String formKey() {
        StringBuilder k = new StringBuilder();
        k.append(s.year).append('-').append(s.month).append('-').append(s.day).append(' ')
                .append(s.hour).append(':').append(s.minute).append('|').append(datePicked).append(timePicked).append('|');
        for (EditText e : new EditText[]{zoneField, placeField, latField, lonField, orbPField, orbOField}) {
            k.append(e.getText().toString().trim()).append('|');
        }
        for (CheckBox b : new CheckBox[]{timeUnknownBox, moonBox, chironBox, outersBox, minorBox, nStations, nEclipses,
                nLunations, nSlowIngress, nQuarters, nFastIngress, nMoonIngress, nVoid, nHour, quietBox, namesAdvanced,
                nProgressions}) {
            k.append(b.isChecked() ? '1' : '0');
        }
        k.append('|').append(housesTouched && housesBox.isChecked()).append(enabledSwitch.isChecked())
                .append(modeSky.isChecked()).append(modeBoth.isChecked()).append('|');
        for (Spinner sp : new Spinner[]{zodiacSpin, ayanamsaSpin, houseSpin, decanSpin, nodeSpin, notifySpin, vocSpin, aspectSpin}) {
            k.append(sp.getSelectedItemPosition()).append(',');
        }
        k.append('|').append(pendingHerePlace).append('|').append(vedicKey()).append('|').append(hdKey()).append('|').append(baziKey())
                .append('|').append(numBirthdayBox.isChecked()).append(numStatusBox.isChecked())
                .append(numMonthBox.isChecked()).append(numYearBox.isChecked())
                .append('|').append(dmHitBox.isChecked()).append(dmStatusBox.isChecked())
                .append('|').append(gkStatusBox.isChecked()).append(gkProfileBox.isChecked()).append(gkSunBox.isChecked());
        return k.toString();
    }

    /** True when the form holds changes that Save hasn't stored yet. */
    boolean hasUnsavedChanges() {
        return savedForm != null && !savedForm.equals(formKey());
    }

    /** Puts the form back to what's saved. */
    void discardChanges() {
        Settings saved = Settings.load(a);
        s.year = saved.year; s.month = saved.month; s.day = saved.day;   // the date and time pickers change these directly
        s.hour = saved.hour; s.minute = saved.minute;
        datePicked = false;
        timePicked = false;
        housesTouched = false;
        pendingHerePlace = null;
        pendingHereLat = Double.NaN;
        pendingHereLon = Double.NaN;
        placeStatus.setText("");
        if (!s.hasLocation()) { latField.setText(""); lonField.setText(""); }
        fillFields();
    }

    /** Everything that decides which aspects are found (not how they're shown). */
    static String chartKey(Settings s) {
        return s.birthSet + "|" + s.birthUtcMillis + "|" + s.latitude + "|" + s.longitude + "|" + s.timeUnknown + "|"
                + s.zodiac + "|" + s.ayanamsa + "|" + s.houseSystem + "|" + s.trueNode + "|" + s.aspectMode + "|"
                + s.includeMoon + "|" + s.includeChiron + "|" + s.minorAspects + "|" + s.orbPersonal + "|" + s.orbOuter + "|"
                + s.vedicAspects + "|" + s.outerPlanets;
    }

    /** The quick part of a refresh, on the main thread: the widget preview (it works in the background itself) and the alarms line. */
    void refreshQuick() {
        updateAbout();
        if (secWidget != null && secWidget.body.getVisibility() == View.VISIBLE) showWidgetPreview();
        if (secVedic != null && secVedic.body.getVisibility() == View.VISIBLE) showVedicPreviews();
        if (secHd != null && secHd.body.getVisibility() == View.VISIBLE) showHdPreviews();
        if (secBazi != null && secBazi.body.getVisibility() == View.VISIBLE) showBaziPreviews();
        if (secGk != null && secGk.body.getVisibility() == View.VISIBLE) showGkPreview();
        if (secDm != null && secDm.body.getVisibility() == View.VISIBLE) showDmPreview();
        if (secNum != null && secNum.body.getVisibility() == View.VISIBLE) showNumPreview();
        showAngelAllow();
    }

    /** Your natal planets as grid cells, worked out off the main thread; null without a birth date. */
    static final class Natal {
        final List<String> cells = new ArrayList<>();
        String nak;   // null outside the sidereal zodiac
    }

    static Natal computeNatal(MainActivity a) {
        Settings s = Settings.load(a);
        if (!s.hasBirth()) return null;
        Natal n = new Natal();
        double[] natal = TransitEngine.natalPoints(s);
        boolean[] natalRetro = TransitEngine.retrograde(s, s.birthUtcMillis);
        for (int i = 0; i < natal.length; i++) {
            if (Double.isNaN(natal[i])) continue;
            boolean r = TransitEngine.canRetro(i) && natalRetro[i];
            n.cells.add(cellD(s, i, natal[i], r));
        }
        if (s.zodiac == Settings.SIDEREAL) n.nak = "Natal Moon nakshatra (janma): " + Ephemeris.nakshatra(natal[Ephemeris.MOON])
                + (Double.isNaN(natal[Ephemeris.ASC]) ? "" : "\nAscendant nakshatra: " + Ephemeris.nakshatra(natal[Ephemeris.ASC]));
        return n;
    }

    /** Your natal chart grid (and nakshatras in sidereal mode). */
    void showNatal(Natal n) {
        if (n != null) {
            fillGrid(natalGrid, n.cells);
            nakNatal.setVisibility(n.nak != null ? View.VISIBLE : View.GONE);
            if (n.nak != null) nakNatal.setText(n.nak);
        } else {
            nakNatal.setVisibility(View.GONE);
            natalGrid.removeAllViews();
            TextView t = text("Set your birth date and tap Save.", 13);
            t.setAlpha(0.7f);
            natalGrid.addView(t);
        }
    }
}
