package dev.arcast;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Single-screen settings + live view of natal chart and active transits. */
public class MainActivity extends Activity {
    private Settings s;
    private Button dateBtn, timeBtn;
    private EditText zoneField, placeField, latField, lonField, orbPField, orbOField;
    private Button findBtn;
    private TextView placeStatus;
    private CheckBox moonBox;
    private Switch enabledSwitch;
    private TextView natalView, transitView;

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
        if (s.enabled && s.hasBirth()) TransitJobService.schedule(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView label(LinearLayout root, String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setPadding(0, dp(14), 0, dp(2));
        root.addView(t);
        return t;
    }

    private EditText field(LinearLayout root, String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setSingleLine(true);
        root.addView(e);
        return e;
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Arcast");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("Shows an icon in your status bar for every transiting planet making a major "
                + "aspect (☌ ⚹ □ △ ☍) to your natal chart.");
        root.addView(sub);

        label(root, "Birth date & local time");
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        dateBtn = new Button(this);
        timeBtn = new Button(this);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(dateBtn, half);
        row.addView(timeBtn, new LinearLayout.LayoutParams(half));
        root.addView(row);
        dateBtn.setOnClickListener(v -> new DatePickerDialog(this, (picker, y, m, d) -> {
            s.year = y; s.month = m + 1; s.day = d; fillButtons();
        }, s.year, s.month - 1, s.day).show());
        timeBtn.setOnClickListener(v -> new TimePickerDialog(this, (picker, h, mi) -> {
            s.hour = h; s.minute = mi; fillButtons();
        }, s.hour, s.minute, true).show());

        label(root, "Birth time zone (handles historical DST)");
        zoneField = field(root, "e.g. Asia/Manila", InputType.TYPE_CLASS_TEXT);

        label(root, "Birthplace (optional – adds Ascendant & Midheaven)");
        LinearLayout placeRow = new LinearLayout(this);
        placeRow.setOrientation(LinearLayout.HORIZONTAL);
        placeField = new EditText(this);
        placeField.setHint("e.g. Quezon City, Philippines");
        placeField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        placeField.setSingleLine(true);
        placeRow.addView(placeField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        findBtn = new Button(this);
        findBtn.setText("Find");
        findBtn.setOnClickListener(v -> findPlace());
        placeRow.addView(findBtn);
        root.addView(placeRow);
        placeStatus = new TextView(this);
        placeStatus.setTextSize(13);
        root.addView(placeStatus);

        label(root, "Coordinates (filled in by Find – or type them yourself)");
        LinearLayout row2 = new LinearLayout(this);
        int dec = InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED;
        latField = new EditText(this); latField.setHint("Latitude (N +)"); latField.setInputType(dec);
        lonField = new EditText(this); lonField.setHint("Longitude (E +)"); lonField.setInputType(dec);
        row2.addView(latField, new LinearLayout.LayoutParams(half));
        row2.addView(lonField, new LinearLayout.LayoutParams(half));
        root.addView(row2);

        label(root, "Orb for Sun, Mercury, Venus, Mars (°)");
        orbPField = field(root, "1.0", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        label(root, "Orb for Jupiter → Pluto (°)");
        orbOField = field(root, "1.5", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);

        moonBox = new CheckBox(this);
        moonBox.setText("Include transiting Moon (changes every few hours)");
        root.addView(moonBox);

        enabledSwitch = new Switch(this);
        enabledSwitch.setText("Status bar notifications on");
        enabledSwitch.setPadding(0, dp(8), 0, dp(8));
        root.addView(enabledSwitch);

        Button save = new Button(this);
        save.setText("Save & check now");
        save.setOnClickListener(v -> saveAndCheck());
        root.addView(save);

        label(root, "ACTIVE TRANSITS").setTypeface(Typeface.DEFAULT_BOLD);
        transitView = new TextView(this);
        transitView.setTextSize(15);
        root.addView(transitView);

        label(root, "NATAL CHART").setTypeface(Typeface.DEFAULT_BOLD);
        natalView = new TextView(this);
        natalView.setTypeface(Typeface.MONOSPACE);
        root.addView(natalView);

        setContentView(scroll);
    }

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
                found = new java.util.ArrayList<>();
                error = "Couldn't search right now – check your internet connection.";
            }
            final List<Geo.Place> results = found;
            final String err = error;
            runOnUiThread(() -> showPlaces(q, results, err));
        }).start();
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
        placeStatus.setText(String.format(Locale.US, "📍 %s (%.4f, %.4f) – tap Save to apply",
                p.label, p.lat, p.lon));
    }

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
        enabledSwitch.setChecked(s.enabled);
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
        s.enabled = enabledSwitch.isChecked();
        s.save(this);

        if (s.enabled) TransitJobService.schedule(this);
        else TransitJobService.cancel(this);
        refresh();
        Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show();
    }

    private void refresh() {
        if (!s.hasBirth()) {
            natalView.setText("Enter your birth data and tap Save.");
            transitView.setText("—");
            return;
        }
        List<TransitEngine.Transit> list = TransitJobService.runCheck(this);

        StringBuilder tb = new StringBuilder();
        if (list.isEmpty()) tb.append("Nothing within orb right now.");
        for (TransitEngine.Transit t : list) {
            tb.append(t.title()).append('\n').append("   ").append(t.detail()).append("\n\n");
        }
        transitView.setText(tb.toString().trim());

        double[] natal = TransitEngine.natalPoints(s);
        StringBuilder nb = new StringBuilder();
        for (int i = 0; i < natal.length; i++) {
            if (Double.isNaN(natal[i])) continue;
            nb.append(String.format(Locale.US, "%-3s %-10s %s%n",
                    Ephemeris.GLYPHS[i].replace("︎", ""), Ephemeris.NAMES[i], Ephemeris.format(natal[i])));
        }
        natalView.setText(nb.toString());
    }
}
