package dev.arcast;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A widget's own options, shown when it's placed and when it's long-pressed (Reconfigure). Each kind
 * of widget has the options that change how it looks: the Western widget its planetary hour and
 * profection line, Vedic Sky the vedha marks, Vedic Day the South or North daily window, and the BaZi
 * pair how pillars are written. A widget can follow Settings again with "Use Settings".
 */
public class WidgetOptionsActivity extends Activity {
    private int id = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Bundle x = getIntent().getExtras();
        if (x != null) id = x.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        // Backing out still places the widget (following Settings)
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id));
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        String cls = info == null ? "" : info.provider.getClassName();

        Settings base = Settings.load(this);
        Settings w = WidgetOptions.forWidget(this, base, id).copy();
        int pad = Brief.dp(this, 20);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad, pad, Brief.dp(this, 12));
        col.setBackgroundColor(Brief.PAGE);
        col.addView(Brief.text(this, "Widget options", 19, Brief.TEXT, true));
        TextView sub = Brief.text(this, (WidgetOptions.has(this, id) ? "This widget has its own options."
                : "This widget follows Settings until you change something here.")
                + " Long-press it later to change them again.", 13, Brief.DIM, false);
        sub.setPadding(0, Brief.dp(this, 4), 0, Brief.dp(this, 8));
        col.addView(sub);

        boolean any = true;
        if (cls.endsWith(".ArcastWidget")) {
            CheckBox hour = check(col, "Planetary hour by the clock", w.widgetHour);
            hour.setOnCheckedChangeListener((b, on) -> w.widgetHour = on);
            CheckBox prof = check(col, "Year lord line (profections)", w.profectionLine);
            prof.setOnCheckedChangeListener((b, on) -> w.profectionLine = on);
            if (!base.hasHouses()) note(col, "The year lord line needs your birth time and place.");
        } else if (cls.endsWith(".VedicSkyWidget")) {
            CheckBox v = check(col, "Vedha: grey out good transits that are blocked", w.vedha);
            v.setOnCheckedChangeListener((b, on) -> w.vedha = on);
        } else if (cls.endsWith(".VedicDayWidget")) {
            label(col, "Daily window");
            radios(col, new String[]{"South: Rahu Kaal", "North: Abhijit and Choghadiya"}, w.dailyWindow,
                    i -> w.dailyWindow = i);
        } else if (cls.endsWith(".BaziDayWidget") || cls.endsWith(".BaziSeasonWidget")) {
            label(col, "Write pillars in");
            radios(col, Bazi.STYLE_NAMES, w.bzStyle, i -> w.bzStyle = i);
        } else {
            any = false;
            note(col, "This widget has no options yet.");
        }

        LinearLayout buttons = Brief.row(this);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, Brief.dp(this, 16), 0, 0);
        TextView follow = Brief.text(this, "Use Settings", 15, Brief.DIM, true);
        TextView done = Brief.text(this, any ? "Save" : "OK", 15, Brief.LILAC, true);
        follow.setPadding(Brief.dp(this, 12), Brief.dp(this, 10), Brief.dp(this, 16), Brief.dp(this, 6));
        done.setPadding(Brief.dp(this, 12), Brief.dp(this, 10), 0, Brief.dp(this, 6));
        if (any) buttons.addView(follow);
        buttons.addView(done);
        col.addView(buttons);
        final boolean save = any;
        follow.setOnClickListener(v -> {
            WidgetOptions.clear(this, id);
            redraw(cls);
            finish();
        });
        done.setOnClickListener(v -> {
            if (save) WidgetOptions.save(this, id, w);
            redraw(cls);
            finish();
        });
        ScrollView sv = new ScrollView(this);
        sv.addView(col);
        setContentView(sv);
    }

    private void redraw(String cls) {
        if (cls.endsWith(".ArcastWidget")) ArcastWidget.requestUpdate(this);
        else if (cls.contains(".Vedic")) VedicWidgets.requestUpdate(this);
        else if (cls.contains(".Bazi")) BaziWidgets.requestUpdate(this);
    }

    private CheckBox check(LinearLayout col, String text, boolean on) {
        CheckBox b = new CheckBox(this);
        b.setText(text);
        b.setTextColor(Brief.TEXT);
        b.setChecked(on);
        col.addView(b);
        return b;
    }

    private void label(LinearLayout col, String text) {
        TextView l = Brief.label(this, text);
        l.setPadding(0, Brief.dp(this, 8), 0, Brief.dp(this, 2));
        col.addView(l);
    }

    private void note(LinearLayout col, String text) {
        TextView t = Brief.text(this, text, 13, Brief.DIM, false);
        t.setPadding(0, Brief.dp(this, 6), 0, 0);
        col.addView(t);
    }

    private void radios(LinearLayout col, String[] names, int selected, java.util.function.IntConsumer pick) {
        RadioGroup g = new RadioGroup(this);
        for (int i = 0; i < names.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setText(names[i]);
            r.setTextColor(Brief.TEXT);
            r.setId(View.generateViewId());
            g.addView(r);
            if (i == selected) r.setChecked(true);
            final int k = i;
            r.setOnCheckedChangeListener((b, on) -> { if (on) pick.accept(k); });
        }
        col.addView(g);
    }
}
