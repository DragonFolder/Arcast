package dev.arcast;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * What Gene Keys mode shows in the app (AidaKaze only): today's Sun, Earth and Moon keys on the
 * Transits tab, your four profile keys on the Chart tab, and the Sun's coming keys on the Upcoming tab.
 */
final class GkViews {
    private GkViews() {}

    static final int GOLD = BaziViews.GOLD;

    /** Everything Gene Keys for one moment. */
    static final class Today {
        long now;
        Settings s;
        HumanDesign.Chart chart;        // null without birth data
        GeneKeys.Profile profile;       // null without birth data
        HumanDesign.Now sky;

        int sunKey() { return sky.gate[HumanDesign.SUN]; }
        int moonKey() { return sky.gate[HumanDesign.MOON]; }
    }

    static Today compute(Settings s, long now) {
        Today t = new Today();
        t.now = now;
        t.s = s;
        t.chart = s.hasBirth() ? HumanDesign.chart(s.birthUtcMillis) : null;
        t.profile = GeneKeys.profile(t.chart);
        t.sky = HumanDesign.now(t.chart, now, true);
        return t;
    }

    private static View head(Context c, String label, String right) {
        LinearLayout r = Brief.row(c);
        r.setPadding(0, Brief.dp(c, 4), 0, 0);
        r.addView(Brief.label(c, label), Brief.weight1());
        if (right != null && !right.isEmpty()) r.addView(Brief.text(c, right, 11, Brief.DIM, false));
        return r;
    }

    /** "shadow Self-Obsession · gift Naturalness · siddhi Being" as three short rows. */
    private static void spectrum(Context c, LinearLayout card, int k) {
        card.addView(Brief.text(c, "shadow  " + GeneKeys.shadow(k), 14, Brief.DIM, false));
        card.addView(Brief.text(c, "gift  " + GeneKeys.gift(k), 14, Brief.TEXT, true));
        card.addView(Brief.text(c, "siddhi  " + GeneKeys.siddhi(k), 14, Brief.LILAC, false));
    }

    private static TextView tag(Context c, String s, int color) {
        TextView v = Brief.text(c, s, 12, color, true);
        v.setPadding(0, Brief.dp(c, 6), 0, 0);
        return v;
    }

    // ---------- Transits tab ----------

    static void today(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        HumanDesign.Now n = t.sky;
        int sun = t.sunKey(), earth = n.gate[HumanDesign.EARTH], moon = t.moonKey();

        LinearLayout week = Brief.card(c);
        week.addView(head(c, "Week theme · Sun", HdViews.sunLeft(c, t.now, n.sunEnd)));
        week.addView(Brief.text(c, GeneKeys.keyLine(sun, n.line[HumanDesign.SUN]) + "  " + GeneKeys.gift(sun),
                20, GOLD, true));
        spectrum(c, week, sun);
        int sphere = t.profile == null ? -1 : t.profile.sphereOf(sun);
        if (sphere >= 0) week.addView(tag(c, "On your " + GeneKeysText.SPHERES[sphere] + " key", GOLD));
        TextView ground = Brief.text(c, "Grounded by ⊕ " + GeneKeys.keyLine(earth, n.line[HumanDesign.EARTH]) + "  "
                + GeneKeys.gift(earth) + " (shadow " + GeneKeys.shadow(earth) + ")", 13, Brief.DIM, false);
        ground.setPadding(0, Brief.dp(c, 8), 0, 0);
        week.addView(ground);
        int es = t.profile == null ? -1 : t.profile.sphereOf(earth);
        if (es >= 0) week.addView(tag(c, "The Earth is on your " + GeneKeysText.SPHERES[es] + " key", GOLD));
        box.addView(week);

        LinearLayout mood = Brief.card(c);
        mood.addView(head(c, "Mood · Moon", HdViews.till(c, t.now, n.moonEnd)));
        mood.addView(Brief.text(c, GeneKeys.keyLine(moon, n.line[HumanDesign.MOON]) + "  " + GeneKeys.gift(moon),
                17, Brief.LILAC, true));
        mood.addView(Brief.text(c, "shadow " + GeneKeys.shadow(moon) + " · siddhi " + GeneKeys.siddhi(moon),
                13, Brief.DIM, false));
        box.addView(mood);

        LinearLayout tip = Brief.card(c);
        tip.addView(head(c, "Advice", null));
        tip.addView(Brief.text(c, GeneKeys.advice(sun, moon, t.profile), 15, Brief.TEXT, false));
        if (t.chart == null) {
            tip.addView(tag(c, "Add your birth date in Settings to see your own keys.", Brief.DIM));
        }
        TextView about = Brief.text(c, GeneKeysText.SPECTRUM, 12, Brief.FAINT, false);
        about.setPadding(0, Brief.dp(c, 8), 0, 0);
        tip.addView(about);
        box.addView(tip);
    }

    // ---------- Chart tab ----------

    static void chart(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (t.profile == null) {
            TextView v = ui.text("Set your birth date and time in Settings to see your profile keys.", 15);
            v.setAlpha(0.8f);
            v.setPadding(0, ui.dp(12), 0, 0);
            box.addView(v);
            return;
        }
        TextView intro = Brief.text(c, "Your profile: the four keys of your Activation Sequence. "
                + GeneKeysText.SPECTRUM, 13, Brief.DIM, false);
        intro.setPadding(0, 0, 0, Brief.dp(c, 6));
        box.addView(intro);
        int sun = t.sunKey();
        for (int i = 0; i < 4; i++) {
            int k = t.profile.key[i];
            LinearLayout card = Brief.card(c);
            card.addView(head(c, GeneKeysText.SPHERES[i], GeneKeysText.SPHERE_FROM[i]));
            card.addView(Brief.text(c, GeneKeys.keyLine(k, t.profile.line[i]) + "  " + GeneKeys.gift(k), 19, GOLD, true));
            spectrum(c, card, k);
            TextView line = Brief.text(c, GeneKeysText.SPHERE_LINE[i] + " Line " + t.profile.line[i] + ": "
                    + HumanDesign.PROFILE_LINES[t.profile.line[i]] + ".", 13, Brief.DIM, false);
            line.setPadding(0, Brief.dp(c, 6), 0, 0);
            card.addView(line);
            if (k == sun) card.addView(tag(c, "Today's Sun is on this key", GOLD));
            box.addView(card);
        }
        TextView warn = Brief.text(c, "Your Design keys (Radiance, Purpose) and the lines can change with a few "
                + "minutes of birth time.", 12, Brief.FAINT, false);
        warn.setPadding(0, Brief.dp(c, 8), 0, 0);
        box.addView(warn);
    }

    // ---------- Upcoming tab ----------

    /** One Sun key ahead: when it starts, which key, and the sphere of yours it falls on (-1 for none). */
    static final class Next {
        long start;
        int key, sphere;
    }

    /** The Sun's next keys, from now, for about days days. */
    static List<Next> ahead(Today t, int days) {
        List<Next> out = new ArrayList<>();
        long end = t.now + days * HdViews.DAY;
        long at = t.sky.sunEnd;
        int guard = 0;
        while (at > 0 && at < end && guard++ < 80) {
            HumanDesign.Now n = HumanDesign.now(null, at + 60_000L, true);
            Next x = new Next();
            x.start = at;
            x.key = n.gate[HumanDesign.SUN];
            x.sphere = t.profile == null ? -1 : t.profile.sphereOf(x.key);
            out.add(x);
            if (n.sunEnd <= at) break;
            at = n.sunEnd;
        }
        return out;
    }

    /** The Upcoming tab: a list of the Sun's next keys for six months, your own in gold. */
    static void upcoming(Ui ui, LinearLayout box, Settings s) {
        Context c = ui.a;
        box.removeAllViews();
        TextView wait = Brief.text(c, "Working out the Sun's next keys…", 14, Brief.DIM, false);
        box.addView(wait);
        new Thread(() -> {
            List<Next> list;
            Today t;
            try {
                t = compute(s, System.currentTimeMillis());
                list = ahead(t, 183);
            } catch (RuntimeException e) {
                android.util.Log.e("GkViews", "upcoming failed", e);
                return;
            }
            final Today ft = t;
            final List<Next> fl = list;
            ui.a.runOnUiThread(() -> {
                if (ui.a.isFinishing() || ui.a.isDestroyed()) return;
                fill(ui, box, ft, fl);
            });
        }).start();
    }

    private static void fill(Ui ui, LinearLayout box, Today t, List<Next> list) {
        Context c = ui.a;
        box.removeAllViews();
        LinearLayout now = Brief.card(c);
        now.addView(head(c, "Now", HdViews.sunLeft(c, t.now, t.sky.sunEnd)));
        now.addView(Brief.text(c, "☉ " + GeneKeys.keyLine(t.sunKey(), 0) + "  " + GeneKeys.gift(t.sunKey()), 16, GOLD, true));
        box.addView(now);
        TextView h = Brief.label(c, "The Sun's next keys");
        h.setPadding(0, Brief.dp(c, 12), 0, Brief.dp(c, 4));
        box.addView(h);
        SimpleDateFormat f = new SimpleDateFormat("EEE d MMM", Locale.getDefault());
        for (Next x : list) {
            LinearLayout r = Brief.row(c);
            r.setPadding(0, Brief.dp(c, 6), 0, Brief.dp(c, 6));
            r.addView(Brief.text(c, f.format(new Date(x.start)), 13, Brief.DIM, false),
                    new LinearLayout.LayoutParams(Brief.dp(c, 96), LinearLayout.LayoutParams.WRAP_CONTENT));
            boolean mine = x.sphere >= 0;
            String what = "Key " + x.key + "  " + GeneKeys.gift(x.key) + (mine ? "  · your "
                    + GeneKeysText.SPHERES[x.sphere] : "");
            r.addView(Brief.text(c, what, 14, mine ? GOLD : Brief.TEXT, mine), Brief.weight1());
            final int key = x.key;
            r.setOnClickListener(v -> WidgetTerms.show(ui.a, "gkkey:" + key));
            box.addView(r);
        }
        if (t.profile == null) box.addView(tag(c, "Add your birth date in Settings to see which are your keys.", Brief.DIM));
    }
}
