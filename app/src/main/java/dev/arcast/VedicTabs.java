package dev.arcast;

import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Vedic mode's own tabs: Panchang (today's five limbs, brief first) and Gochara (each graha's house
 * from your Moon and Lagna, grouped by how fast it changes). The Transits tab keeps what the planets
 * are doing: who sees your chart, sign changes coming up and your dasha.
 */
final class VedicTabs extends Ui {
    private LinearLayout panchangBox, gocharaBox;
    private TextView panchangSub;

    VedicTabs(MainActivity a, Settings s) { super(a, s); }

    // ---------- Panchang ----------

    View buildPanchang() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(16), dp(6), dp(16), dp(20));
        scroll.addView(root);
        panchangSub = text("", 12);
        panchangSub.setAlpha(0.7f);
        panchangSub.setPadding(dp(4), dp(4), 0, dp(8));
        root.addView(panchangSub);
        panchangBox = column();
        root.addView(panchangBox);
        TextView working = text("Working out today's Panchang…", 15);
        working.setAlpha(0.6f);
        panchangBox.addView(working);
        return scroll;
    }

    // ---------- Gochara ----------

    private static final int[] TODAY = {Ephemeris.MOON};
    private static final int[] MONTH = {Ephemeris.SUN, Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS};
    private static final int[] LONG = {Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.NODE, Ephemeris.KETU};

    View buildGochara() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);
        gocharaBox = column();
        root.addView(gocharaBox);
        TextView working = text("Working out your gochara…", 15);
        working.setAlpha(0.6f);
        gocharaBox.addView(working);
        return scroll;
    }

    /** Fills both tabs from the Vedic part of a refresh (null outside Vedic mode). */
    void show(VedicViews.Today t) {
        if (t == null) return;
        showPanchang(t);
        showGochara(t);
    }

    private void showPanchang(VedicViews.Today t) {
        panchangBox.removeAllViews();
        String place = s.hasHere() ? s.herePlace : s.place;
        panchangSub.setText(new SimpleDateFormat("EEEE d MMMM", Locale.getDefault()).format(new Date(t.now))
                + (place == null || place.isEmpty() ? "" : " · " + place));
        panchangBox.addView(VedicBrief.panchangBody(a, t, t.v));
    }

    private void showGochara(VedicViews.Today t) {
        gocharaBox.removeAllViews();
        if (t.grahas == null) {
            section(gocharaBox, "Gochara");
            TextView none = text("Set your birth date in Settings to see each planet's house from your Moon and Lagna, "
                    + "its bindus and your dasha.", 14);
            none.setAlpha(0.8f);
            gocharaBox.addView(none);
            return;
        }
        // Two states worth seeing before anything is opened
        Vedic.Graha moon = VedicViews.graha(t, Ephemeris.MOON);
        Vedic.Graha sat = VedicViews.graha(t, Ephemeris.SATURN);
        StringBuilder flags = new StringBuilder();
        if (moon != null && moon.moonHouse == 8) flags.append("Chandrashtama today: the Moon is 8th from your natal Moon, take it easy.");
        int ss = sat == null || sat.moonHouse < 1 ? 0 : Vedic.sadeSati(sat.moonHouse);
        if (ss > 0) {
            if (flags.length() > 0) flags.append("\n");
            flags.append("Sade Sati, ").append(Vedic.SADE_SATI[ss]).append(" phase: Saturn is ")
                    .append(Ephemeris.ordinal(sat.moonHouse)).append(" from your natal Moon.");
        }
        if (flags.length() > 0) {
            TextView f = text(flags.toString(), 13);
            f.setTextColor(a.getColor(VedicViews.fg(VedicViews.WEAK)));
            f.setPadding(0, dp(10), 0, 0);
            f.setLineSpacing(dp(2), 1f);
            gocharaBox.addView(f);
        }

        LinearLayout today = fold("Today", "today", true, summary(t, TODAY));
        addRows(today, t, TODAY);
        LinearLayout month = fold("This month", "month", false, summary(t, MONTH));
        addRows(month, t, MONTH);
        LinearLayout lng = fold("Long-term", "long", false, summary(t, LONG));
        addRows(lng, t, LONG);

        TextView key = text("☽ house from your natal Moon · L from your Lagna · bindus of 8 · "
                + "green good, pink weak, grey blocked by vedha. Tap a planet for more.", 12);
        key.setAlpha(0.6f);
        key.setPadding(0, dp(10), 0, 0);
        gocharaBox.addView(key);
    }

    private boolean open(String key, boolean def) {
        return a.getPreferences(android.content.Context.MODE_PRIVATE).getBoolean("vfold_" + key, def);
    }

    private void setOpen(String key, boolean open) {
        a.getPreferences(android.content.Context.MODE_PRIVATE).edit().putBoolean("vfold_" + key, open).apply();
    }

    /**
     * A section that folds: an accent header with a chevron (and, while closed, a glance at what's in
     * it), and the body below. Remembers being opened or closed. Returns the body.
     */
    private LinearLayout fold(String title, String key, boolean def, CharSequence closedGlance) {
        boolean isOpen = open(key, def);
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(0, dp(14), 0, dp(6));
        TextView t = text((isOpen ? "▾  " : "▸  ") + title.toUpperCase(Locale.US), 12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(ACCENT);
        t.setLetterSpacing(0.08f);
        head.addView(t);
        TextView glance = text("", 13);
        glance.setAlpha(0.75f);
        glance.setGravity(Gravity.END);
        if (closedGlance != null) glance.setText(closedGlance);
        glance.setVisibility(isOpen || closedGlance == null ? View.GONE : View.VISIBLE);
        head.addView(glance, weight1());
        LinearLayout body = column();
        body.setVisibility(isOpen ? View.VISIBLE : View.GONE);
        head.setOnClickListener(x -> {
            boolean now = body.getVisibility() != View.VISIBLE;
            setOpen(key, now);
            body.setVisibility(now ? View.VISIBLE : View.GONE);
            t.setText((now ? "▾  " : "▸  ") + title.toUpperCase(Locale.US));
            glance.setVisibility(now || closedGlance == null ? View.GONE : View.VISIBLE);
        });
        gocharaBox.addView(head);
        gocharaBox.addView(body);
        return body;
    }

    /** "♂☽2 ♀☽11 …": each planet's glyph and its house from the Moon (or Lagna), for a closed fold. */
    private CharSequence summary(VedicViews.Today t, int[] bodies) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        boolean moon = VedicViews.showMoon(t.v);
        for (int body : bodies) {
            Vedic.Graha g = VedicViews.graha(t, body);
            if (g == null) continue;
            if (b.length() > 0) b.append("  ");
            b.append(Vedic.glyph(body));
            int state = moon ? VedicViews.moonState(t.v, g) : (g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK);
            int at = b.length();
            b.append(moon ? "☽" + g.moonHouse : "L" + g.lagnaHouse);
            b.setSpan(new ForegroundColorSpan(a.getColor(VedicViews.fg(state))), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return b;
    }

    private void addRows(LinearLayout into, VedicViews.Today t, int[] bodies) {
        for (int body : bodies) {
            Vedic.Graha g = VedicViews.graha(t, body);
            if (g != null) into.addView(VedicViews.compactRow(this, t.v, g));
        }
    }
}
