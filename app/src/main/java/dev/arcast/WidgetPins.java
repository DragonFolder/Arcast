package dev.arcast;

import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

/**
 * "Add to home screen" buttons for the widgets. Each system's widgets are offered on a card the first
 * time that system is set up or opened, and all of them on the Widgets screen (the icon next to the
 * gear). A button asks the launcher to place the widget (requestPinAppWidget, Android 8+); where the
 * launcher can't, the long-press steps show instead.
 */
final class WidgetPins {
    private WidgetPins() {}

    private static final String PREFS = "ui_state";
    private static final int PREVIEW_DP = 150;

    /** One widget: its provider, its name in the app and a line on what it shows. */
    static final class Entry {
        final Class<?> provider;
        final int system;
        final String name, line;

        Entry(Class<?> provider, int system, String name, String line) {
            this.provider = provider;
            this.system = system;
            this.name = name;
            this.line = line;
        }
    }

    static final Entry[] ALL = {
            new Entry(ArcastWidget.class, Settings.SYSTEM_WESTERN, "Forecast",
                    "The transit acting most on your chart, today's exact aspects and the next sky events"),
            new Entry(VedicSkyWidget.class, Settings.SYSTEM_VEDIC, "Vedic Sky",
                    "The slow planet's sign change, its houses from your Moon and Lagna, and your dasha"),
            new Entry(VedicDayWidget.class, Settings.SYSTEM_VEDIC, "Vedic Day",
                    "Today's Panchang: Hora, tithi, nakshatra, tara and Rahu Kaal or Choghadiya"),
            new Entry(HdSkyWidget.class, Settings.SYSTEM_HD, "Sky",
                    "The channel today's sky completes for you and the centers you borrow"),
            new Entry(HdDayWidget.class, Settings.SYSTEM_HD, "Day",
                    "The Sun's gate as the theme, the Moon's gate and what it means for how you decide"),
            new Entry(BaziDayWidget.class, Settings.SYSTEM_BAZI, "Day",
                    "The day and two-hour pillars with their Ten Gods, clashes and the Tong Shu officer"),
            new Entry(BaziSeasonWidget.class, Settings.SYSTEM_BAZI, "Season",
                    "The month, year and luck pillars, the next solar term and your Day Master"),
            new Entry(NumerologyWidget.class, Settings.SYSTEM_NUM, "Numerology",
                    "Your personal day with its theme, your personal month and year, and the universal day and year"),
            new Entry(DestinyWidget.class, Settings.SYSTEM_DM, "Destiny Matrix",
                    "Today's arcana, whether it lands on one of your points, and this year's arcana"),
            new Entry(GeneKeysWidget.class, Settings.SYSTEM_GK, "Gene Keys",
                    "Today's Sun key with its shadow, gift and siddhi, the Moon's key and your own keys"),
    };

    static final String STEPS = "1. Touch and hold an empty spot on your home screen.\n"
            + "2. Tap Widgets.\n"
            + "3. Find Arcast, then touch and hold the widget you want and drag it into place.";

    /** True when the launcher lets an app ask to place a widget. */
    static boolean canPin(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m != null && m.isRequestPinAppWidgetSupported();
    }

    /** How many of this widget are on the home screen now. */
    static int placed(Context c, Class<?> provider) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        return m == null ? 0 : m.getAppWidgetIds(new ComponentName(c, provider)).length;
    }

    /** Asks the launcher to place the widget; false when it can't (then the long-press steps apply). */
    static boolean pin(Context c, Class<?> provider) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null || !m.isRequestPinAppWidgetSupported()) return false;
        try {
            return m.requestPinAppWidget(new ComponentName(c, provider), null, null);
        } catch (RuntimeException e) {
            android.util.Log.e("WidgetPins", "pin failed", e);
            return false;
        }
    }

    // ---------- the card after a system's setup ----------

    /**
     * Shows the card of this system's widgets once (the first time the system is set up or opened).
     * Returns true when it showed.
     */
    static boolean offerOnce(MainActivity a, int system) {
        SharedPreferences p = a.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String key = "pinOffered" + system;
        if (p.getBoolean(key, false)) return false;
        p.edit().putBoolean(key, true).apply();
        showCard(a, system);
        return true;
    }

    /** A sheet with this system's widgets, each with a live preview and an Add to home screen button. */
    static void showCard(MainActivity a, int system) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, "Add " + systemName(system) + " widgets to your home screen", 19, Brief.TEXT, true));
        col.addView(Brief.text(a, "They update by themselves through the day. You can add them later from the "
                + "Widgets icon next to the gear.", 13, Brief.DIM, false));
        boolean can = canPin(a);
        LinearLayout previews = Brief.row(a);
        previews.setGravity(Gravity.TOP);
        previews.setPadding(0, Brief.dp(a, 12), 0, 0);
        col.addView(previews);
        int n = 0;
        for (Entry e : ALL) {
            if (e.system != system) continue;
            LinearLayout one = new LinearLayout(a);
            one.setOrientation(LinearLayout.VERTICAL);
            one.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout frame = new FrameLayout(a);
            one.addView(frame, new LinearLayout.LayoutParams(Brief.dp(a, PREVIEW_DP), Brief.dp(a, PREVIEW_DP)));
            fillPreview(a, frame, e);
            TextView name = Brief.text(a, e.name, 14, Brief.TEXT, true);
            name.setGravity(Gravity.CENTER_HORIZONTAL);
            name.setPadding(0, Brief.dp(a, 6), 0, 0);
            one.addView(name);
            if (can) one.addView(addButton(a, e));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            if (n++ > 0) lp.setMarginStart(Brief.dp(a, 8));
            previews.addView(one, lp);
        }
        if (!can) {
            TextView why = Brief.text(a, "Your home screen doesn't let apps add widgets, so here's how to add one:",
                    13, Brief.DIM, false);
            why.setPadding(0, Brief.dp(a, 14), 0, Brief.dp(a, 4));
            col.addView(why);
            col.addView(Brief.text(a, STEPS, 14, Brief.TEXT, false));
        }
        TextView later = Brief.text(a, can ? "Maybe later" : "OK", 15, Brief.LILAC, true);
        later.setGravity(Gravity.END);
        later.setPadding(Brief.dp(a, 12), Brief.dp(a, 16), 0, Brief.dp(a, 4));
        col.addView(later);
        Dialog d = Brief.sheet(a, col);
        later.setOnClickListener(v -> d.dismiss());
    }

    // ---------- the Widgets screen ----------

    /** Every widget, the active system's first, each with its preview and button; the steps at the end. */
    static void showScreen(MainActivity a) {
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        boolean can = canPin(a);
        int active = a.s.system();
        int[] order = {active, Settings.SYSTEM_WESTERN, Settings.SYSTEM_VEDIC, Settings.SYSTEM_HD, Settings.SYSTEM_BAZI,
                Settings.SYSTEM_NUM, Settings.SYSTEM_GK, Settings.SYSTEM_DM};
        boolean[] done = new boolean[Settings.SYSTEM_NAMES.length];
        for (int sys : order) {
            if (done[sys]) continue;
            done[sys] = true;
            TextView head = Brief.label(a, systemName(sys) + (sys == active ? " · showing now" : ""));
            head.setPadding(0, Brief.dp(a, col.getChildCount() == 0 ? 4 : 18), 0, Brief.dp(a, 2));
            col.addView(head);
            for (Entry e : ALL) {
                if (e.system != sys) continue;
                LinearLayout card = Brief.card(a);
                LinearLayout r = Brief.row(a);
                r.setGravity(Gravity.TOP);
                FrameLayout frame = new FrameLayout(a);
                r.addView(frame, new LinearLayout.LayoutParams(Brief.dp(a, 120), Brief.dp(a, 120)));
                fillPreview(a, frame, e, 120);
                LinearLayout words = new LinearLayout(a);
                words.setOrientation(LinearLayout.VERTICAL);
                words.setPadding(Brief.dp(a, 12), 0, 0, 0);
                words.addView(Brief.text(a, e.name, 16, Brief.TEXT, true));
                words.addView(Brief.text(a, e.line, 12, Brief.DIM, false));
                int on = placed(a, e.provider);
                if (on > 0) {
                    words.addView(Brief.text(a, on == 1 ? "On your home screen" : "On your home screen (" + on + ")",
                            12, BaziViews.TEAL, true));
                }
                if (can) words.addView(addButton(a, e));
                r.addView(words, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(r);
                col.addView(card);
            }
        }
        TextView sh = Brief.label(a, can ? "If a button does nothing" : "Your home screen doesn't let apps add widgets");
        sh.setPadding(0, Brief.dp(a, 18), 0, Brief.dp(a, 4));
        col.addView(sh);
        col.addView(Brief.text(a, STEPS, 14, Brief.TEXT, false));
        TextView opts = Brief.text(a, "Most widgets have their own options: touch and hold one on your home screen, then "
                + "tap its settings or pencil.", 12, Brief.DIM, false);
        opts.setPadding(0, Brief.dp(a, 8), 0, Brief.dp(a, 12));
        col.addView(opts);
        Brief.page(a, "Widgets", "Each widget keeps its own system, whichever one the app shows.", col);
    }

    // ---------- pieces ----------

    static String systemName(int system) { return Settings.SYSTEM_NAMES[system]; }

    private static TextView addButton(MainActivity a, Entry e) {
        TextView b = Brief.text(a, "Add to home screen", 13, Brief.LILAC, true);
        GradientDrawable ob = new GradientDrawable();
        ob.setStroke(Brief.dp(a, 1), Brief.LILAC);
        ob.setCornerRadius(Brief.dp(a, 16));
        b.setBackground(ob);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Brief.dp(a, 12), Brief.dp(a, 6), Brief.dp(a, 12), Brief.dp(a, 6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Brief.dp(a, 8);
        b.setLayoutParams(lp);
        b.setContentDescription("Add the " + systemName(e.system) + " " + e.name + " widget to your home screen");
        b.setOnClickListener(v -> {
            if (!pin(a, e.provider)) {
                new android.app.AlertDialog.Builder(a)
                        .setTitle("Add it by hand")
                        .setMessage("Your home screen didn't take the request.\n\n" + STEPS)
                        .setPositiveButton("OK", null)
                        .show();
            }
        });
        return b;
    }

    private static void fillPreview(MainActivity a, FrameLayout frame, Entry e) { fillPreview(a, frame, e, PREVIEW_DP); }

    /** Draws the widget as it looks right now, off the main thread (same views as on the home screen). */
    private static void fillPreview(MainActivity a, FrameLayout frame, Entry e, int sizeDp) {
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            RemoteViews rv = null;
            try {
                rv = preview(a, snap, e.provider, sizeDp);
            } catch (RuntimeException ex) {
                android.util.Log.e("WidgetPins", "preview failed", ex);
            }
            final RemoteViews f = rv;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                frame.removeAllViews();
                View v = null;
                if (f != null) {
                    try {
                        v = f.apply(a, frame);
                    } catch (RuntimeException ex) {
                        android.util.Log.e("WidgetPins", "preview apply failed", ex);
                    }
                }
                if (v == null) v = Brief.text(a, "Preview not available", 12, Brief.DIM, false);
                frame.addView(v);
            });
        }).start();
    }

    private static RemoteViews preview(Context c, Settings s, Class<?> k, int sizeDp) {
        long now = System.currentTimeMillis();
        if (k == ArcastWidget.class) {
            Forecast f = Forecast.make(s.western(), now);
            return ArcastWidget.views(c, f, ArcastWidget.fit(sizeDp, sizeDp, f.hour != null,
                    f.ready && f.today != null, f.profection != null, true, f.ready && f.top != null));
        }
        if (k == VedicSkyWidget.class || k == VedicDayWidget.class) {
            VedicViews.Today t = VedicViews.compute(s, now, s.hasBirth());
            return k == VedicSkyWidget.class ? VedicWidgets.sky(c, s.hasBirth() ? t : null, sizeDp)
                    : VedicWidgets.day(c, t, sizeDp);
        }
        if (k == HdSkyWidget.class || k == HdDayWidget.class) {
            HdViews.Today t = HdViews.compute(s, now, true);
            return k == HdSkyWidget.class ? HdWidgets.sky(c, t) : HdWidgets.day(c, t);
        }
        if (k == GeneKeysWidget.class) return GkWidgets.views(c, GkViews.compute(s, now));
        if (k == NumerologyWidget.class) return NumWidgets.views(c, NumViews.compute(s, now));
        if (k == DestinyWidget.class) return DmWidgets.views(c, DmViews.compute(s, now));
        BaziViews.Today t = BaziViews.compute(s, now);
        return k == BaziDayWidget.class ? BaziWidgets.day(c, t, s.bzStyle) : BaziWidgets.season(c, t, s.bzStyle);
    }
}
