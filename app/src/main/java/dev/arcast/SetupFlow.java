package dev.arcast;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/**
 * First-run setup, four short steps: welcome, birth details, chart style, how much to notify.
 * Everything chosen here can be changed later in Settings.
 */
final class SetupFlow extends Ui {
    private static final int STYLE_WESTERN = 0, STYLE_VEDIC = 1;
    private static final int NOTIFY_QUIET = 0, NOTIFY_BALANCED = 1, NOTIFY_NONE = 2;

    private int step = 0;
    private boolean datePicked, timePicked;
    private int style = STYLE_WESTERN, notify = NOTIFY_BALANCED;
    private final Runnable onDone;

    private LinearLayout body;
    private Button back, next;
    private TextView stepLabel;

    // birth step
    private Button dateBtn, timeBtn, findBtn;
    private CheckBox unknownTime;
    private EditText placeField, zoneField;
    private TextView placeStatus;

    SetupFlow(MainActivity a, Settings s, Runnable onDone) {
        super(a, s);
        this.onDone = onDone;
    }

    View build() {
        LinearLayout page = column();
        page.setFitsSystemWindows(true);
        ScrollView scroll = new ScrollView(a);
        body = column();
        body.setPadding(dp(24), dp(24), dp(24), dp(16));
        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout nav = row();
        nav.setPadding(dp(16), dp(8), dp(16), dp(12));
        back = new Button(a);
        back.setText("Back");
        stepLabel = text("", 13);
        stepLabel.setAlpha(0.6f);
        stepLabel.setGravity(Gravity.CENTER);
        next = new Button(a);
        nav.addView(back);
        nav.addView(stepLabel, weight1());
        nav.addView(next);
        page.addView(nav);
        back.setOnClickListener(v -> show(step - 1));
        next.setOnClickListener(v -> onNext());
        show(0);
        return page;
    }

    private void show(int which) {
        step = Math.max(0, Math.min(3, which));
        body.removeAllViews();
        back.setVisibility(step == 0 ? View.INVISIBLE : View.VISIBLE);
        stepLabel.setText(step == 0 ? "" : "Step " + step + " of 3");
        next.setText(step == 0 ? "Get started" : step == 3 ? "Finish" : "Next");
        if (step == 0) welcome();
        else if (step == 1) birth();
        else if (step == 2) chartStyle();
        else notifications();
    }

    private TextView title(String t) {
        TextView v = text(t, 24);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(0, 0, 0, dp(8));
        body.addView(v);
        return v;
    }

    private TextView para(String t) {
        TextView v = text(t, 15);
        v.setAlpha(0.85f);
        v.setLineSpacing(dp(3), 1f);
        v.setPadding(0, dp(4), 0, dp(8));
        body.addView(v);
        return v;
    }

    // ---------- step 0: welcome ----------

    private void welcome() {
        TextView logo = text("✦", 44);
        logo.setTextColor(ACCENT);
        body.addView(logo);
        title("Welcome to Arcast");
        para("Arcast keeps your astrology transits in your phone's status bar, so you always know "
                + "what's active in your chart.");
        para("• Each planet aspecting your chart gets its own small icon.\n"
                + "• Pull down your notifications for the details.\n"
                + "• Open the app for the full picture: what's coming up, a chart wheel, and your own notes.");
        para("Setup takes about a minute. You can change everything later in Settings.");
        TextView skip = text("Skip setup", 14);
        skip.setTextColor(ACCENT);
        skip.setPadding(0, dp(16), 0, 0);
        skip.setOnClickListener(v -> finish(false));
        body.addView(skip);
    }

    // ---------- step 1: birth details ----------

    private void birth() {
        title("When and where were you born?");
        para("Your transits are measured against your birth chart.");

        caption(body, "Date");
        dateBtn = new Button(a);
        body.addView(dateBtn);
        caption(body, "Time (as on your birth certificate, local time)");
        timeBtn = new Button(a);
        body.addView(timeBtn);
        unknownTime = check(body, "I don't know my birth time");
        unknownTime.setChecked(s.timeUnknown);
        TextView unknownHint = text("Then Arcast uses noon and leaves out houses and the Ascendant. "
                + "The Moon could be off by up to about 7°.", 12);
        unknownHint.setAlpha(0.6f);
        body.addView(unknownHint);
        unknownTime.setOnCheckedChangeListener((v, on) -> timeBtn.setEnabled(!on));
        timeBtn.setEnabled(!s.timeUnknown);
        fillDateTime();
        dateBtn.setOnClickListener(v -> new DatePickerDialog(a, (picker, y, m, d) -> {
            s.year = y; s.month = m + 1; s.day = d; datePicked = true; fillDateTime();
        }, s.year, s.month - 1, s.day).show());
        timeBtn.setOnClickListener(v -> new TimePickerDialog(a, (picker, h, mi) -> {
            s.hour = h; s.minute = mi; timePicked = true; fillDateTime();
        }, s.hour, s.minute, true).show());

        caption(body, "Birthplace (city or town)");
        LinearLayout placeRow = row();
        placeField = edit("e.g. Quezon City, Philippines", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        placeField.setText(s.place);
        placeRow.addView(placeField, weight1());
        findBtn = new Button(a);
        findBtn.setText("Find");
        placeRow.addView(findBtn);
        body.addView(placeRow);
        placeStatus = text(s.hasLocation() ? "📍 " + s.place : "", 13);
        placeStatus.setAlpha(0.8f);
        body.addView(placeStatus);
        findBtn.setOnClickListener(v -> findPlace());

        caption(body, "Time zone (filled in from the birthplace)");
        zoneField = edit("e.g. Asia/Manila", InputType.TYPE_CLASS_TEXT);
        zoneField.setText(s.zoneId);
        body.addView(zoneField);
    }

    private void fillDateTime() {
        dateBtn.setText(datePicked || s.birthSet
                ? String.format(Locale.US, "%04d-%02d-%02d", s.year, s.month, s.day) : "Choose your birth date");
        // Like the date: no 12:00 that looks chosen when it isn't.
        timeBtn.setText(timePicked || s.birthSet
                ? String.format(Locale.US, "%02d:%02d", s.hour, s.minute) : "Choose your birth time");
    }

    private void findPlace() {
        String q = placeField.getText().toString().trim();
        if (q.isEmpty()) { Toast.makeText(a, "Type a city or town first.", Toast.LENGTH_SHORT).show(); return; }
        findBtn.setEnabled(false);
        placeStatus.setText("Searching…");
        new Thread(() -> {
            List<Geo.Place> found;
            String err = null;
            try { found = Geo.search(a.getApplicationContext(), q); }
            catch (Exception e) { found = new java.util.ArrayList<>(); err = "Couldn't search right now – check your internet connection."; }
            final List<Geo.Place> results = found;
            final String error = err;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                findBtn.setEnabled(true);
                if (error != null) { placeStatus.setText(error); return; }
                if (results.isEmpty()) { placeStatus.setText("No match for “" + q + "”. Try adding the province or country."); return; }
                if (results.size() == 1) { usePlace(results.get(0)); return; }
                String[] labels = new String[results.size()];
                for (int i = 0; i < labels.length; i++) labels[i] = results.get(i).label;
                new android.app.AlertDialog.Builder(a).setTitle("Which one?")
                        .setItems(labels, (d, i) -> usePlace(results.get(i)))
                        .setNegativeButton("Cancel", null).show();
            });
        }).start();
    }

    private void usePlace(Geo.Place p) {
        s.latitude = p.lat;
        s.longitude = p.lon;
        s.place = p.label;
        placeStatus.setText("📍 " + p.label + " · finding its time zone…");
        lookUpZone(p, tz -> {
            if (tz != null) zoneField.setText(tz);
            placeStatus.setText("📍 " + p.label + (tz != null ? " · " + tz : " · please type the time zone"));
        });
    }

    private boolean saveBirth() {
        if (!datePicked && !s.birthSet) {
            Toast.makeText(a, "Choose your birth date first.", Toast.LENGTH_SHORT).show();
            return false;
        }
        if (!timePicked && !s.birthSet && !unknownTime.isChecked()) {
            Toast.makeText(a, "Choose your birth time, or tick “I don't know my birth time”.", Toast.LENGTH_LONG).show();
            return false;
        }
        String zone = zoneField.getText().toString().trim();
        if (!Geo.isZone(zone)) {
            Toast.makeText(a, "Unknown time zone “" + zone + "”. Use a name like Asia/Manila.", Toast.LENGTH_LONG).show();
            return false;
        }
        s.zoneId = zone;
        s.timeUnknown = unknownTime.isChecked();
        if (s.timeUnknown) { s.hour = 12; s.minute = 0; }
        s.recomputeUtc();
        return true;
    }

    // ---------- step 2: chart style ----------

    private void chartStyle() {
        title("Which kind of astrology?");
        para("This sets the zodiac and house system. You can fine-tune it later in Settings → Advanced → Chart style.");
        LinearLayout[] cards = new LinearLayout[2];
        cards[0] = card("Western", "Tropical zodiac and Placidus houses. The usual choice in Western astrology.",
                () -> { style = STYLE_WESTERN; highlight(cards, 0); });
        cards[1] = card("Vedic (Jyotish)", "Sidereal zodiac (Lahiri), whole-sign houses, and nakshatras.",
                () -> { style = STYLE_VEDIC; highlight(cards, 1); });
        highlight(cards, style);
    }

    // ---------- step 3: notifications ----------

    private void notifications() {
        title("How much should it tell you?");
        para("Notifications are the heart of Arcast, but they shouldn't be noise.");
        LinearLayout[] cards = new LinearLayout[3];
        cards[0] = card("Quiet", "Only aspects that are close to exact, plus eclipses and planets turning retrograde or direct.",
                () -> { notify = NOTIFY_QUIET; highlight(cards, 0); });
        cards[1] = card("Balanced (recommended)", "All your active aspects, grouped by natal planet, plus eclipses, stations, "
                + "New and Full Moons and slow planets changing sign.",
                () -> { notify = NOTIFY_BALANCED; highlight(cards, 1); });
        cards[2] = card("None for now", "Just use the app. You can turn notifications on in Settings.",
                () -> { notify = NOTIFY_NONE; highlight(cards, 2); });
        highlight(cards, notify);
        TextView more = text("More options (void-of-course Moon, planetary hours, quarter Moons, sign changes of "
                + "fast planets) are in Settings → Advanced → Notifications.", 12);
        more.setAlpha(0.6f);
        more.setPadding(0, dp(12), 0, 0);
        body.addView(more);
    }

    // ---------- cards ----------

    private LinearLayout card(String head, String desc, Runnable onPick) {
        LinearLayout c = column();
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView h = text(head, 17);
        h.setTypeface(Typeface.DEFAULT_BOLD);
        c.addView(h);
        TextView d = text(desc, 14);
        d.setAlpha(0.8f);
        d.setPadding(0, dp(4), 0, 0);
        c.addView(d);
        c.setOnClickListener(v -> onPick.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        body.addView(c, lp);
        return c;
    }

    private void highlight(LinearLayout[] cards, int selected) {
        for (int i = 0; i < cards.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(14));
            boolean on = i == selected;
            g.setStroke(dp(on ? 2 : 1), on ? ACCENT : Color.argb(0x50, 0x88, 0x88, 0x88));
            g.setColor(on ? Color.argb(0x26, Color.red(ACCENT), Color.green(ACCENT), Color.blue(ACCENT)) : Color.TRANSPARENT);
            cards[i].setBackground(g);
        }
    }

    // ---------- navigation ----------

    private void onNext() {
        if (step == 1 && !saveBirth()) return;
        if (step < 3) { show(step + 1); return; }
        finish(true);
    }

    private void finish(boolean apply) {
        if (apply) {
            s.applyStyle(style == STYLE_VEDIC ? Settings.STYLE_VEDIC : Settings.STYLE_WESTERN);
            s.applyNotifyLevel(notify == NOTIFY_QUIET ? Settings.NOTIFY_QUIET
                    : notify == NOTIFY_NONE ? Settings.NOTIFY_NONE : Settings.NOTIFY_BALANCED);
        }
        s.setupDone = true;
        s.save(a);
        onDone.run();
    }
}
