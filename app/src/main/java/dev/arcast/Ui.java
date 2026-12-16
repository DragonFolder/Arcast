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

/** Shared view helpers for the tabs. Each tab extends this. */
abstract class Ui {
    static final int ACCENT = Color.rgb(0x9C, 0x6A, 0xDE);
    final MainActivity a;
    final Settings s;
    private static ColorStateList normalTextColors;

    Ui(MainActivity a, Settings s) {
        this.a = a;
        this.s = s;
        if (normalTextColors == null) normalTextColors = new TextView(a).getTextColors();
    }

    static ColorStateList normalTextColors() { return normalTextColors; }

    // ---------- small view helpers ----------

    int dp(int v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }

    TextView text(String t, float size) {
        TextView v = new TextView(a);
        v.setText(t);
        v.setTextSize(size);
        return v;
    }

    /** Section heading: small, bold, accent-colored caps. */
    TextView section(LinearLayout root, String title) {
        TextView t = text(title.toUpperCase(Locale.US), 12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setLetterSpacing(0.08f);
        t.setPadding(0, dp(18), 0, dp(6));
        root.addView(t);
        return t;
    }

    /** Small caption above a field. */
    TextView caption(LinearLayout root, String t) {
        TextView v = text(t, 12);
        v.setAlpha(0.7f);
        v.setPadding(0, dp(8), 0, 0);
        root.addView(v);
        return v;
    }

    CheckBox check(LinearLayout root, String label) {
        CheckBox b = new CheckBox(a);
        b.setText(label);
        root.addView(b);
        return b;
    }

    EditText edit(String hint, int inputType) {
        EditText e = new EditText(a);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setSingleLine(true);
        return e;
    }

    LinearLayout row() {
        LinearLayout r = new LinearLayout(a);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    LinearLayout.LayoutParams weight1() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    LinearLayout column() {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        return c;
    }

    /** Fills a two-column grid with the given cells (monospace, so positions line up). */
    void fillGrid(LinearLayout grid, List<String> cells) {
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

    static String cell(int body, double lon, boolean retro) {
        return Ephemeris.GLYPHS[body].replace("︎", "") + " " + Ephemeris.format(lon).trim()
                + (retro ? " " + TransitEngine.RETRO : "");
    }

    /** A position cell, with its decan on a second line when decans are on. */
    String cellD(int body, double lon, boolean retro) { return cellD(s, body, lon, retro); }

    /** The same for given settings (safe off the main thread). */
    static String cellD(Settings x, int body, double lon, boolean retro) {
        String d = Ephemeris.decanLabel(lon, x.decans);
        return cell(body, lon, retro) + (d.isEmpty() ? "" : "\n  " + d);
    }

    /** Two-option toggle (pill buttons); returns the two labels so they can be restyled. */
    TextView[] segmented(LinearLayout root, String first, String second, java.util.function.IntConsumer onPick) {
        LinearLayout box = row();
        box.setPadding(dp(3), dp(3), dp(3), dp(3));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setStroke(dp(1), Color.argb(0x60, Color.red(ACCENT), Color.green(ACCENT), Color.blue(ACCENT)));
        box.setBackground(bg);
        TextView[] out = new TextView[2];
        String[] labels = {first, second};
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

    void styleSegments(TextView[] seg, int selected) {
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

    /** Three-option toggle, same look as segmented(). */
    TextView[] segmented3(LinearLayout root, String[] labels, java.util.function.IntConsumer onPick) {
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

    Spinner spinner(String[] items) {
        Spinner sp = new Spinner(a);
        ArrayAdapter<String> ad = new ArrayAdapter<>(a, android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        return sp;
    }

    /**
     * Finds the time zone of a place in the background. If the country has several and the
     * lookup can't tell, asks which one. Calls done with the zone id, or null.
     */
    void lookUpZone(Geo.Place p, java.util.function.Consumer<String> done) {
        new Thread(() -> {
            String tz = Geo.timeZone(p);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                if (tz != null) { done.accept(tz); return; }
                String[] zones = Geo.zonesOf(p.countryCode);
                if (zones.length == 0) { done.accept(null); return; }
                new AlertDialog.Builder(a).setTitle("Which time zone?")
                        .setItems(zones, (d, i) -> done.accept(zones[i]))
                        .setNegativeButton("Skip", (d, i) -> done.accept(null))
                        .show();
            });
        }).start();
    }
}
