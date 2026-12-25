package dev.arcast;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * What the Vedic system shows: today's Panchang, the nine grahas with their house pills, vedha and
 * bindus, and the dasha. The model and wording here are shared by the Transits tab, the full
 * Panchang, the Vedic widgets and the Vedic alerts.
 */
final class VedicViews {
    private VedicViews() {}

    // ---------- the model ----------

    /** Everything Vedic for one moment, worked out off the main thread. */
    static final class Today {
        Settings v;                     // the settings as Vedic sees them
        long now;
        boolean ready;                  // birth data saved
        Vedic.Panchang p;
        Vedic.Dasha dasha;              // null without birth data
        List<Vedic.Graha> grahas;       // null without birth data
        double natalMoon = Double.NaN;
    }

    static Today compute(Settings s, long now, boolean withSpans) {
        Today t = new Today();
        t.v = s.vedic();
        t.now = now;
        t.ready = s.hasBirth();
        if (t.ready) t.natalMoon = TransitEngine.natalPoints(t.v)[Ephemeris.MOON];
        double lat = s.hasTimingLocation() ? s.timingLat() : Double.NaN;
        double lon = s.hasTimingLocation() ? s.timingLon() : Double.NaN;
        t.p = Vedic.panchang(now, t.v.ayanamsa, t.natalMoon, lat, lon);
        if (t.ready) {
            t.dasha = Vedic.dasha(t.natalMoon, t.v.birthUtcMillis, now);
            t.grahas = Vedic.gochara(t.v, now, t.v.vedha, withSpans, t.dasha);
        }
        return t;
    }

    static Vedic.Graha graha(Today t, int body) {
        if (t.grahas == null) return null;
        for (Vedic.Graha g : t.grahas) if (g.body == body) return g;
        return null;
    }

    /**
     * The slow planet for the Vedic Sky headline: Jupiter, Saturn or Rahu, the dasha lord first
     * (maha dasha before antardasha), otherwise the one that changed sign most recently.
     */
    static Vedic.Graha headline(Today t) {
        if (t.grahas == null) return null;
        int[] slow = {Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.NODE};
        if (t.dasha != null) {
            for (int b : slow) if (b == t.dasha.md) return graha(t, b);
            for (int b : slow) if (b == t.dasha.ad) return graha(t, b);
        }
        Vedic.Graha best = null;
        for (int b : slow) {
            Vedic.Graha g = graha(t, b);
            if (g != null && (best == null || g.since > best.since)) best = g;
        }
        return best;
    }

    // ---------- pills ----------

    static final int GOOD = 0, WEAK = 1, GREY = 2, GOLD = 3;

    /** Counted from the Moon: green in a good house, pink in a weak one, grey when vedha blocks it. */
    static int moonState(Settings v, Vedic.Graha g) {
        if (v.vedha && g.block != null) return GREY;
        return g.moonGood ? GOOD : WEAK;
    }

    static String moonPill(Settings v, Vedic.Graha g) {
        return (moonState(v, g) == GREY ? "⊘" : "") + "☽" + g.moonHouse;
    }

    static boolean showMoon(Settings v) { return v.houseBasis != Settings.BASIS_LAGNA; }

    static boolean showLagna(Settings v, Vedic.Graha g) {
        return v.houseBasis != Settings.BASIS_MOON && g.lagnaHouse > 0;
    }

    /** 4 or more bindus of 8 count as support. */
    static boolean binduGood(int bindus) { return bindus >= 4; }

    /** With both bases on: "good from both", "mixed", or nothing when both are weak. */
    static String bothLabel(Settings v, Vedic.Graha g) {
        if (v.houseBasis != Settings.BASIS_BOTH || g.lagnaHouse <= 0) return null;
        boolean moon = moonState(v, g) == GOOD;
        if (moon && g.lagnaGood) return "good from both";
        if (moon != g.lagnaGood) return "mixed";
        return null;
    }

    static int bg(int state) {
        return state == GOOD ? R.drawable.pill_good : state == WEAK ? R.drawable.pill_weak
                : state == GREY ? R.drawable.pill_grey : R.drawable.pill_gold;
    }

    static int fg(int state) {
        return state == GOOD ? R.color.pill_good_text : state == WEAK ? R.color.pill_weak_text
                : state == GREY ? R.color.pill_grey_text : R.color.pill_gold_text;
    }

    // ---------- warnings for the day ----------

    static final class Warn {
        final String text;
        final boolean bad;
        /** Today's Rahu Kaal after it has passed: shown crossed out (0.51). */
        boolean passed;
        /** The explainer a tap on it opens (Plain.explain), or null. */
        String key;
        Warn(String text, boolean bad) { this.text = text; this.bad = bad; }
        Warn key(String k) { key = k; return this; }
    }

    /** Today's Rahu Kaal has passed and the day isn't over yet (until sunset it shows crossed out on the widget). */
    static boolean rahuPassedToday(Today t) {
        return t.v.dailyWindow != Settings.WINDOW_NORTH && t.p.rahuToday != null && t.p.sunset > 0 && t.now < t.p.sunset;
    }

    static String hm(long t, boolean h24) {
        return new SimpleDateFormat(h24 ? "H:mm" : "h:mm", Locale.getDefault()).format(new Date(ArcastWidget.roundMinute(t)));
    }

    static String clock(Context c, long t) {
        return android.text.format.DateFormat.getTimeFormat(c).format(new Date(ArcastWidget.roundMinute(t)));
    }

    static boolean inRahu(Today t) {
        return t.p.rahu != null && t.now >= t.p.rahu[0] && t.now < t.p.rahu[1];
    }

    /**
     * Up to three warnings, all listed: South, Rahu Kaal ("till 2:42" while it's on, else its
     * window); North, the Choghadiya now; then Vishti karana and an avoided yoga.
     */
    static List<Warn> warnings(Today t, boolean h24) { return warnings(t, h24, false); }

    /** withPassed (the widget): before sunset, today's Rahu Kaal stays, crossed out, once it has passed. */
    static List<Warn> warnings(Today t, boolean h24, boolean withPassed) {
        List<Warn> w = new ArrayList<>();
        Vedic.Panchang p = t.p;
        if (t.v.dailyWindow == Settings.WINDOW_NORTH) {
            if (p.chog >= 0) {
                w.add(new Warn(Vedic.CHOGHADIYA[p.chog] + " till " + hm(p.chogEnd, h24), Vedic.choghadiyaBad(p.chog)).key("chog"));
            }
        } else if (withPassed && rahuPassedToday(t)) {
            Warn x = new Warn("Rahu Kaal " + hm(p.rahuToday[0], h24) + "–" + hm(p.rahuToday[1], h24), false).key("rahu");
            x.passed = true;
            w.add(x);
        } else if (p.rahu != null) {
            w.add(new Warn(inRahu(t) ? "Rahu Kaal till " + hm(p.rahu[1], h24)
                    : "Rahu Kaal " + hm(p.rahu[0], h24) + "–" + hm(p.rahu[1], h24), true).key("rahu"));
        }
        if (Vedic.karanaAvoided(p.karana)) w.add(new Warn("⚠ " + Vedic.karanaName(p.karana) + " karana", true));
        if (Vedic.yogaAvoided(p.yoga)) w.add(new Warn("⚠ " + Vedic.YOGAS[p.yoga - 1] + " yoga", true));
        while (w.size() > 3) w.remove(w.size() - 1);
        return w;
    }

    /** True when something today is one to avoid for new starts (beyond the daily window). */
    static boolean avoidDay(Vedic.Panchang p) {
        return Vedic.karanaAvoided(p.karana) || Vedic.yogaAvoided(p.yoga) || Vedic.tithiAvoided(p.tithi);
    }

    /** The small line under the warnings, or null. */
    static String note(Today t, boolean h24) {
        Vedic.Panchang p = t.p;
        if (t.v.dailyWindow == Settings.WINDOW_NORTH) {
            String ab = p.abhijit == null ? "" : "Abhijit " + hm(p.abhijit[0], h24) + "–" + hm(p.abhijit[1], h24);
            if (avoidDay(p)) return ab.isEmpty() ? "avoid new starts" : "avoid new starts · " + ab;
            return ab.isEmpty() ? null : ab;
        }
        if (Vedic.karanaAvoided(p.karana) || Vedic.yogaAvoided(p.yoga)) return "avoid new starts";
        if (p.rahu != null) return "avoid new starts then";
        return null;
    }

    // ---------- words ----------

    static String sign(int sign) { return Sky.SIGN_NAMES[sign]; }

    static String date(long t) {
        return new SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(new Date(t));
    }

    static String dayTime(Context c, long t) {
        return new SimpleDateFormat("EEE ", Locale.getDefault()).format(new Date(t)) + clock(c, t);
    }

    static String span(Context c, Vedic.Graha g) {
        boolean moon = g.body == Ephemeris.MOON;
        StringBuilder b = new StringBuilder();
        if (g.since > 0) b.append("since ").append(moon ? dayTime(c, g.since) : date(g.since));
        if (g.until > 0) b.append(b.length() > 0 ? " · " : "").append("until ")
                .append(moon ? dayTime(c, g.until) : date(g.until));
        return b.toString();
    }

    static String dashaLine(Vedic.Dasha d) {
        return Vedic.glyph(d.md) + "–" + Vedic.glyph(d.ad) + " dasha";
    }

    static String listHouses(int[] houses) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < houses.length; i++) {
            if (i > 0) b.append(i == houses.length - 1 ? " and " : ", ");
            b.append(Ephemeris.ordinal(houses[i]));
        }
        return b.toString();
    }

    /** What a graha's pills mean, for the tap view. */
    static String explain(Context c, Settings v, Vedic.Graha g) {
        StringBuilder b = new StringBuilder();
        String n = Vedic.name(g.body);
        b.append(n).append(g.retro && g.body != Ephemeris.NODE && g.body != Ephemeris.KETU ? " (retrograde)" : "")
                .append(" is in ").append(sign(g.sign)).append(".");
        String sp = span(c, g);
        if (!sp.isEmpty()) b.append(" In this sign ").append(sp).append(".");
        b.append("\n\nGood houses for ").append(n).append(": the ").append(listHouses(Vedic.goodHouses(g.body)))
                .append(".");
        b.append("\n\n☽ From your natal Moon: the ").append(Ephemeris.ordinal(g.moonHouse)).append(" house, ")
                .append(g.moonGood ? "a good house." : "a weak house.");
        if (g.block != null) {
            if (!g.block.vipareeta) {
                b.append(v.vedha ? " Blocked by " : " Vedha (off in Settings) would block it: ")
                        .append(Vedic.glyph(g.block.by)).append(" in the ").append(Ephemeris.ordinal(g.block.house))
                        .append(v.vedha ? ", so its good results are held back." : ".");
            } else {
                b.append(v.vedha ? " Vipareeta vedha: " : " Vipareeta vedha (off in Settings): ")
                        .append(Vedic.glyph(g.block.by)).append(" in the ").append(Ephemeris.ordinal(g.block.house))
                        .append(" holds back its weak results.");
            }
        }
        if (g.lagnaHouse > 0) {
            b.append("\n\nL From your Lagna: the ").append(Ephemeris.ordinal(g.lagnaHouse)).append(" house, ")
                    .append(g.lagnaGood ? "a good house." : "a weak house.");
        } else {
            b.append("\n\nAdd your birth time and place for houses from the Lagna and for bindus.");
        }
        if (g.bindus >= 0) {
            b.append("\n\nBindus: ").append(g.bindus).append(" of 8 in ").append(sign(g.sign))
                    .append(binduGood(g.bindus) ? " (4 or more: support for this transit)." : " (under 4: little support).");
        }
        if (!g.sees.isEmpty()) {
            b.append("\n\nSees (graha drishti): natal ");
            for (int i = 0; i < g.sees.size(); i++) {
                if (i > 0) b.append(", ");
                int p = g.sees.get(i);
                b.append(Vedic.pointGlyph(p)).append(" ").append(Vedic.pointName(p));
            }
            b.append(".");
        }
        if (g.dashaLord) b.append("\n\n").append(n).append(" rules your current dasha, so this transit counts double.");
        return b.toString();
    }

    // ---------- the Transits tab ----------

    /** The order the cards go in: slow planets first. */
    static final int[] CARD_ORDER = {Ephemeris.SATURN, Ephemeris.JUPITER, Ephemeris.NODE, Ephemeris.KETU,
            Ephemeris.MARS, Ephemeris.SUN, Ephemeris.VENUS, Ephemeris.MERCURY, Ephemeris.MOON};

    /** The Panchang lines for the top of the Transits tab. */
    static CharSequence panchangLines(Context c, Today t) {
        Vedic.Panchang p = t.p;
        boolean h24 = android.text.format.DateFormat.is24HourFormat(c);
        SpannableStringBuilder b = new SpannableStringBuilder();
        String day = new SimpleDateFormat("EEE", Locale.getDefault()).format(new Date(t.now));
        b.append(day).append(" · ").append(Vedic.paksha(p.tithi)).append(" ").append(Vedic.tithiName(p.tithi));
        if (p.tithiEnd > 0) b.append(" till ").append(clock(c, p.tithiEnd));
        b.append("\n").append(Ephemeris.NAKSHATRAS[p.nak]).append(" ").append(Vedic.glyph(Vedic.nakshatraLord(p.nak)));
        if (p.nakEnd > 0) b.append(" till ").append(clock(c, p.nakEnd));
        if (p.tara > 0) {
            b.append("\n").append(Vedic.TARAS[p.tara - 1]).append(" tara").append(Vedic.taraBad(p.tara) ? " (weak)" : "")
                    .append(" · Chandra bala ☽").append(String.valueOf(p.chandraHouse))
                    .append(Vedic.chandraBalaGood(p.chandraHouse) ? " (good)" : p.chandraHouse == 8
                            ? " (Chandrashtama)" : " (weak)");
        }
        b.append("\nYoga ").append(Vedic.YOGAS[p.yoga - 1]).append(" · Karana ").append(Vedic.karanaName(p.karana));
        if (p.hour != null) {
            b.append("\n").append(Ephemeris.GLYPHS[p.hour.ruler]).append(" Hora till ").append(clock(c, p.hour.end));
        }
        for (Warn w : warnings(t, h24)) b.append("\n").append(w.text);
        String note = note(t, h24);
        if (note != null && t.v.dailyWindow == Settings.WINDOW_NORTH) b.append("\n").append(note);
        if (p.hour == null) b.append("\nAdd your birthplace or where you are now for the Hora and ")
                .append(t.v.dailyWindow == Settings.WINDOW_NORTH ? "Choghadiya." : "Rahu Kaal.");
        if (t.dasha != null) {
            int at = b.length();
            b.append("\n").append(dashaLine(t.dasha));
            b.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_gold)), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new StyleSpan(Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.append(" until ").append(date(t.dasha.adEnd));
        }
        return b;
    }

    /**
     * The Panchang in two lines for the Transits tab: the tithi and nakshatra (with their end times),
     * then what to watch today (Rahu Kaal or the Choghadiya, an avoided karana or yoga), or the Hora.
     * The Full Panchang has the rest.
     */
    static CharSequence panchangSummary(Context c, Today t, boolean h24) {
        Vedic.Panchang p = t.p;
        SpannableStringBuilder b = new SpannableStringBuilder();
        b.append(Vedic.paksha(p.tithi)).append(" ").append(Vedic.tithiName(p.tithi));
        if (p.tithiEnd > 0) b.append(" till ").append(clock(c, p.tithiEnd));
        b.append(" · ").append(Ephemeris.NAKSHATRAS[p.nak]).append(" ").append(Vedic.glyph(Vedic.nakshatraLord(p.nak)));
        if (p.tara > 0 && Vedic.taraBad(p.tara)) b.append(" (weak tara)");
        StringBuilder watch = new StringBuilder();
        for (Warn w : warnings(t, h24)) watch.append(watch.length() > 0 ? " · " : "").append(w.text);
        if (watch.length() == 0 && p.hour != null) {
            watch.append(Ephemeris.GLYPHS[p.hour.ruler]).append(" Hora till ").append(clock(c, p.hour.end));
        }
        if (watch.length() > 0) b.append("\n").append(watch);
        return b;
    }

    /**
     * One graha on one line, for the Transits tab: glyph (gold for the dasha lord, ℞ above), name,
     * sign and degree, then its ☽/L house pills and bindus. A tap opens its details.
     */
    static View compactRow(Ui ui, Settings v, Vedic.Graha g) {
        Context c = ui.a;
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Math.round(5 * d), 0, Math.round(5 * d));
        ImageView glyph = new ImageView(c);
        try {
            glyph.setImageBitmap(glyphArt(c, g, 17));
        } catch (RuntimeException e) {
            glyph.setImageDrawable(null);
        }
        glyph.setContentDescription(Vedic.name(g.body));
        glyph.setAdjustViewBounds(true);
        glyph.setScaleType(ImageView.ScaleType.FIT_START);
        row.addView(glyph, new LinearLayout.LayoutParams(Math.round(34 * d), ViewGroup.LayoutParams.WRAP_CONTENT));
        SpannableStringBuilder name = new SpannableStringBuilder(Vedic.name(g.body));
        name.setSpan(new StyleSpan(Typeface.BOLD), 0, name.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int at = name.length();
        name.append("  ").append(Ephemeris.SIGN_GLYPHS[g.sign]).append(" ")
                .append(String.valueOf((int) Math.floor(((g.lon % 30) + 30) % 30))).append("°");
        name.setSpan(new ForegroundColorSpan(c.getColor(R.color.widget_text_dim)), at, name.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView title = new TextView(c);
        title.setText(name);
        title.setTextSize(15);
        title.setMaxLines(1);
        title.setContentDescription(Vedic.name(g.body) + " in " + sign(g.sign));
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        List<View> items = new ArrayList<>();
        if (showMoon(v)) items.add(pill(c, moonPill(v, g), moonState(v, g)));
        if (showLagna(v, g)) items.add(pill(c, "L" + g.lagnaHouse, g.lagnaGood ? GOOD : WEAK));
        if (g.bindus >= 0) items.add(pill(c, g.bindus + "/8", binduGood(g.bindus) ? GOOD : WEAK));
        for (int i = 0; i < items.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Math.round(4 * d);
            ((TextView) items.get(i)).setTextSize(11);
            row.addView(items.get(i), lp);
        }
        TextView chev = new TextView(c);
        chev.setText("›");
        chev.setTextSize(16);
        chev.setAlpha(0.5f);
        chev.setPadding(Math.round(8 * d), 0, 0, 0);
        row.addView(chev);
        row.setOnClickListener(x -> VedicBrief.planetSheet(ui.a, v, g));
        return row;
    }

    static TextView pill(Context c, String text, int state) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextSize(12);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setTextColor(c.getColor(fg(state)));
        v.setBackgroundResource(bg(state));
        int px = Math.round(7 * c.getResources().getDisplayMetrics().density);
        int py = Math.round(2 * c.getResources().getDisplayMetrics().density);
        v.setPadding(px, py, px, py);
        return v;
    }

    /** One graha card: glyph with its t tag, "Saturn in Pisces", since/until, and its pills. */
    static View card(Ui ui, Settings v, Vedic.Graha g) {
        Context c = ui.a;
        float d = c.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Math.round(8 * d), 0, Math.round(8 * d));
        ImageView glyph = new ImageView(c);
        try {
            glyph.setImageBitmap(glyphArt(c, g, 24));
        } catch (RuntimeException e) {
            glyph.setImageDrawable(null);
        }
        glyph.setContentDescription(Vedic.name(g.body));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Math.round(48 * d), ViewGroup.LayoutParams.WRAP_CONTENT);
        glyph.setAdjustViewBounds(true);
        glyph.setScaleType(ImageView.ScaleType.FIT_START);
        row.addView(glyph, glp);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(c);
        title.setText(Vedic.name(g.body) + " in " + sign(g.sign));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(title);
        String sp = span(c, g);
        if (!sp.isEmpty()) {
            TextView when = new TextView(c);
            when.setText(sp);
            when.setTextSize(13);
            when.setAlpha(0.7f);
            col.addView(when);
        }
        LinearLayout pills = new LinearLayout(c);
        pills.setOrientation(LinearLayout.HORIZONTAL);
        pills.setGravity(Gravity.CENTER_VERTICAL);
        pills.setPadding(0, Math.round(4 * d), 0, 0);
        List<View> items = new ArrayList<>();
        if (showMoon(v)) items.add(pill(c, moonPill(v, g), moonState(v, g)));
        if (showLagna(v, g)) items.add(pill(c, "L" + g.lagnaHouse, g.lagnaGood ? GOOD : WEAK));
        if (g.bindus >= 0) items.add(pill(c, g.bindus + "/8", binduGood(g.bindus) ? GOOD : WEAK));
        if (g.dashaLord) items.add(pill(c, "dasha lord", GOLD));
        String label = bothLabel(v, g);
        if (label != null) {
            TextView l = new TextView(c);
            l.setText(label);
            l.setTextSize(12);
            l.setTextColor(c.getColor("mixed".equals(label) ? R.color.widget_text_dim : R.color.pill_good_text));
            items.add(l);
        }
        for (int i = 0; i < items.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = Math.round(5 * d);
            pills.addView(items.get(i), lp);
        }
        col.addView(pills);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.setOnClickListener(x -> VedicBrief.planetSheet(ui.a, v, g));
        return row;
    }

    /** The graha's glyph with "t" below and ℞ above; gold when it rules the dasha. */
    static Bitmap glyphArt(Context c, Vedic.Graha g, float sizeSp) {
        int color = c.getColor(g.dashaLord ? R.color.widget_gold : R.color.widget_text);
        List<GlyphArt.Item> row = GlyphArt.items();
        GlyphArt.Item it = new GlyphArt.Item(Vedic.glyph(g.body), color).below("t", c.getColor(R.color.widget_text_dim));
        boolean showRetro = g.retro && g.body != Ephemeris.NODE && g.body != Ephemeris.KETU;
        if (showRetro) it.above(TransitEngine.RETRO, c.getColor(R.color.widget_hard));
        row.add(it);
        return GlyphArt.draw(c, row, sizeSp, 0.2f);
    }

    // ---------- the full Panchang ----------

    private static void line(SpannableStringBuilder b, String label, CharSequence value) {
        if (b.length() > 0) b.append("\n");
        int at = b.length();
        b.append(label);
        b.setSpan(new StyleSpan(Typeface.BOLD), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append("  ").append(value);
    }

    static CharSequence fullPanchang(Context c, Today t) {
        Vedic.Panchang p = t.p;
        SpannableStringBuilder b = new SpannableStringBuilder();
        line(b, "Vara", new SimpleDateFormat("EEEE", Locale.getDefault()).format(new Date(t.now))
                + " (" + Vedic.VARAS[p.weekday] + ")" + (p.hour == null ? "" : ", from sunrise"));
        line(b, "Tithi", Vedic.paksha(p.tithi) + " " + Vedic.tithiName(p.tithi) + " (" + p.tithi + " of 30)"
                + (p.tithiEnd > 0 ? " till " + dayTime(c, p.tithiEnd) : "")
                + (Vedic.tithiAvoided(p.tithi) ? " · Rikta, not for new starts" : ""));
        int lord = Vedic.nakshatraLord(p.nak);
        line(b, "Nakshatra", (p.nak + 1) + " " + Ephemeris.NAKSHATRAS[p.nak] + ", pada " + p.pada + ", ruled by "
                + Vedic.glyph(lord) + " " + Vedic.name(lord) + (p.nakEnd > 0 ? " till " + dayTime(c, p.nakEnd) : ""));
        if (p.tara > 0) {
            int birth = Vedic.nakshatra(t.natalMoon);
            line(b, "Tara", Vedic.TARAS[p.tara - 1] + " (" + p.tara + " of 9) from your birth nakshatra "
                    + Ephemeris.NAKSHATRAS[birth] + (Vedic.taraBad(p.tara) ? " · weak" : " · good"));
            line(b, "Chandra bala", "Moon in " + sign(p.moonSign) + ", the " + Ephemeris.ordinal(p.chandraHouse)
                    + " from your natal Moon" + (Vedic.chandraBalaGood(p.chandraHouse) ? " · good"
                    : p.chandraHouse == 8 ? " · Chandrashtama, take it easy" : " · weak"));
        } else {
            line(b, "Tara", "Add your birth date for the tara and Chandra bala.");
        }
        line(b, "Yoga", Vedic.YOGAS[p.yoga - 1] + " (" + p.yoga + " of 27)"
                + (p.yogaEnd > 0 ? " till " + dayTime(c, p.yogaEnd) : "")
                + (Vedic.yogaAvoided(p.yoga) ? " · avoided for new starts" : ""));
        line(b, "Karana", Vedic.karanaName(p.karana) + " (" + p.karana + " of 60)"
                + (p.karanaEnd > 0 ? " till " + dayTime(c, p.karanaEnd) : "")
                + (Vedic.karanaAvoided(p.karana) ? " · Vishti (Bhadra), avoided" : ""));
        if (p.hour != null) {
            line(b, "Hora", Ephemeris.GLYPHS[p.hour.ruler] + " " + Ephemeris.NAMES[p.hour.ruler] + " till "
                    + clock(c, p.hour.end));
            line(b, "Sun", p.fixedDay ? "no sunrise or sunset today; Hora, Rahu Kaal and the rest use 6 AM to 6 PM "
                    + "local solar time (" + clock(c, p.sunrise) + "–" + clock(c, p.sunset) + ")"
                    : "rises " + clock(c, p.sunrise) + " · sets " + clock(c, p.sunset));
            if (p.rahu != null) {
                line(b, "Rahu Kaal", (p.rahuTomorrow ? dayTime(c, p.rahu[0]) : clock(c, p.rahu[0])) + "–"
                        + clock(c, p.rahu[1]) + (inRahu(t) ? " (now)" : ""));
            }
            if (p.abhijit != null) {
                line(b, "Abhijit", (p.abhijitTomorrow ? dayTime(c, p.abhijit[0]) : clock(c, p.abhijit[0])) + "–"
                        + clock(c, p.abhijit[1]));
            }
            if (p.chog >= 0) {
                line(b, "Choghadiya", Vedic.CHOGHADIYA[p.chog] + " till " + clock(c, p.chogEnd)
                        + (Vedic.choghadiyaBad(p.chog) ? " · avoided" : " · good"));
            }
        } else {
            line(b, "Hora", "Add your birthplace or where you are now (Settings → Sky timing) for the Hora, "
                    + "sunrise, Rahu Kaal, Abhijit and Choghadiya.");
        }
        if (t.dasha != null) {
            line(b, "Dasha", Vedic.glyph(t.dasha.md) + " " + Vedic.name(t.dasha.md) + "–" + Vedic.glyph(t.dasha.ad)
                    + " " + Vedic.name(t.dasha.ad) + " until " + date(t.dasha.adEnd) + "; " + Vedic.name(t.dasha.md)
                    + " maha dasha until " + date(t.dasha.mdEnd));
        }
        b.append("\n\n");
        int at = b.length();
        b.append("Ayanamsa: ").append(p.ayanamsa).append(" · sidereal zodiac");
        b.setSpan(new RelativeSizeSpan(0.85f), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return b;
    }

    /** Works out the Panchang off the main thread, then shows it. */
    static void showPanchang(MainActivity a, Settings s) {
        final Settings snap = s.copy();
        new Thread(() -> {
            Today t;
            try {
                t = compute(snap, System.currentTimeMillis(), false);
            } catch (RuntimeException e) {
                android.util.Log.e("VedicViews", "panchang failed", e);
                return;
            }
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                VedicBrief.show(a, t, snap);
            });
        }).start();
    }
}
