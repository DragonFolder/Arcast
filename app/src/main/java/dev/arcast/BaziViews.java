package dev.arcast;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/**
 * BaZi mode's screens: the setup (your pillars from the birth data, the one extra question the luck
 * pillars need, and how to write pillars), the Transits tab (today's pillars against your Day Master),
 * the Chart tab (your four pillars and luck pillars) and the Upcoming tab (the days, months and luck
 * changes ahead). Every line says what a day may bring, never what to do.
 */
final class BaziViews {
    private BaziViews() {}

    static final int GOLD = 0xFFF0C66A, TEAL = Color.rgb(120, 210, 200);
    static final int CLASH_TEXT = Color.rgb(240, 140, 130), CLASH_BG = Color.rgb(95, 45, 60);
    static final int COMBINE_TEXT = Color.rgb(140, 220, 160), COMBINE_BG = Color.rgb(40, 80, 60);
    static final int STEM_BG = Color.rgb(90, 75, 42);
    static final long DAY = Bazi.DAY;

    /** Everything the tabs, widgets and alerts show for one moment. */
    static final class Today {
        long now;
        Settings s;
        Bazi.Moment m;
        Bazi.Chart chart;          // null without birth data
        Bazi.Luck luck, nextLuck;  // null before the first luck pillar, or with no direction set

        int dm() { return chart == null ? -1 : chart.dm(); }
        int style() { return s.bzStyle; }
    }

    static Bazi.Chart chartOf(Settings s) {
        if (!s.hasBirth()) return null;
        return Bazi.chart(s.year, s.month, s.day, s.hour, s.minute, s.birthUtcMillis, !s.timeUnknown, s.bzSex, s.bzDay23);
    }

    static Today compute(Settings s, long now) {
        Today t = new Today();
        t.now = now;
        t.s = s;
        t.m = Bazi.at(now, TimeZone.getDefault(), s.bzDay23);
        t.chart = chartOf(s);
        if (t.chart != null) {
            t.luck = Bazi.luckAt(t.chart, now);
            t.nextLuck = Bazi.nextLuck(t.chart, now);
        }
        return t;
    }

    // ---------- shared words ----------

    /** "Indirect Wealth" for a pillar's stem against your Day Master ("" without a chart). */
    static String god(Today t, int pillar) {
        return t.chart == null ? "" : Bazi.TEN_GODS[Bazi.tenGod(t.dm(), Bazi.stem(pillar))];
    }

    static String godMeaning(Today t, int pillar) {
        return t.chart == null ? "" : Bazi.TEN_GOD_MEANING[Bazi.tenGod(t.dm(), Bazi.stem(pillar))];
    }

    /** "18 days left" in the month (or "till 3:40 PM" on its last day). */
    static String monthLeft(Context c, Today t) {
        long left = t.m.termNext - t.now;
        if (left < DAY) return "till " + VedicViews.clock(c, t.m.termNext);
        long days = left / DAY;
        return days == 1 ? "1 day left" : days + " days left";
    }

    static String shortDate(long t) { return new SimpleDateFormat("MMM d", Locale.getDefault()).format(new Date(t)); }

    static String dayName(long t) { return new SimpleDateFormat("EEE MMM d", Locale.getDefault()).format(new Date(t)); }

    /** "Next: 小寒 Jan 5" or "Next: Minor Cold, Jan 5". */
    static String nextTerm(Today t) {
        int k = (t.m.jie + 1) % 12;
        String name = Bazi.jie(k, t.style());
        return "Next: " + name + (t.style() == Bazi.STYLE_CHINESE ? " " : ", ") + shortDate(t.m.termNext);
    }

    /** Which of your branches today's day branch clashes ("Clashes your Monkey"), or null. */
    static String clashLine(Today t, int dayPillar) { return clashLine(t, dayPillar, t.style()); }

    /** In the Emoji style the animal is its emoji ("Clashes your 🐒"). */
    static String clashLine(Today t, int dayPillar, int style) {
        if (t.chart == null) return null;
        int b = Bazi.branch(dayPillar);
        int dayB = Bazi.branch(t.chart.day), yearB = Bazi.branch(t.chart.year);
        if (Bazi.clash(b, dayB)) return "Clashes your " + animal(dayB, style);
        if (Bazi.clash(b, yearB)) return "Clashes your " + animal(yearB, style);
        return null;
    }

    static String combineLine(Today t, int dayPillar) { return combineLine(t, dayPillar, t.style()); }

    static String combineLine(Today t, int dayPillar, int style) {
        if (t.chart == null) return null;
        int b = Bazi.branch(dayPillar);
        int dayB = Bazi.branch(t.chart.day), yearB = Bazi.branch(t.chart.year);
        if (Bazi.combine(b, dayB)) return "Combines with your " + animal(dayB, style);
        if (Bazi.combine(b, yearB)) return "Combines with your " + animal(yearB, style);
        return null;
    }

    /** "Combines your Day Master" or "Clashes your Day Master" when today's stem does, or null. */
    static String stemLine(Today t, int dayPillar) { return stemLine(t, dayPillar, t.style()); }

    /** In the Emoji style the Day Master is its emoji ("Clashes your ⚪🔥"). */
    static String stemLine(Today t, int dayPillar, int style) {
        if (t.chart == null) return null;
        int s = Bazi.stem(dayPillar), dm = t.dm();
        String who = style == Bazi.STYLE_EMOJI ? Bazi.stemEmoji(dm) : "Day Master";
        if (Bazi.stemCombine(s, dm)) return "Combines your " + who;
        if (Bazi.stemClash(s, dm)) return "Clashes your " + who;
        return null;
    }

    private static String animal(int branch, int style) {
        return style == Bazi.STYLE_EMOJI ? Bazi.ANIMAL_EMOJI[branch] : Bazi.ANIMALS[branch];
    }

    static boolean stemCombines(Today t, int dayPillar) {
        return t.chart != null && Bazi.stemCombine(Bazi.stem(dayPillar), t.dm());
    }

    static final String STEM_COMBINE_MEANING = "When the day's stem combines with your Day Master, the day may "
            + "pull you toward people and offers, and some find it easy to get swept along.";
    static final String STEM_CLASH_MEANING = "When the day's stem clashes with your Day Master, the day may "
            + "bring pressure or push-back aimed at you directly. It passes when the day does.";

    static final String CLASH_MEANING = "A clash with one of your own branches may bring changes, friction or a "
            + "busy, unsettled day. It passes when the day does.";
    static final String COMBINE_MEANING = "A combination with one of your branches may make the day feel smoother, "
            + "with people and plans coming together more easily.";

    /** "Tong Shu counts it good for gatherings and poor for lawsuits." */
    static String officerMeaning(int o) {
        return "The Tong Shu almanac counts a " + Bazi.OFFICER_EN[o] + " day as good for " + Bazi.OFFICER_GOOD[o]
                + " and poor for " + Bazi.OFFICER_AVOID[o] + ".";
    }

    /** The luck row's right side: "age 28–38", or when the first one starts. */
    static String luckAges(Today t) {
        if (t.luck != null) return t.luck.ages();
        if (t.nextLuck != null) return "starts at " + Math.round(t.nextLuck.fromAge);
        return "";
    }

    static String sexName(int sex) { return sex == Bazi.MALE ? "Male" : sex == Bazi.FEMALE ? "Female" : "Not set"; }

    static final String WHY_SEX = "BaZi needs this for one thing: your ten-year luck pillars run forward or "
            + "backward through the calendar depending on it and on whether your birth year is yin or yang (male "
            + "with a yang year, or female with a yin year, runs forward). Arcast doesn't use it for anything else.";

    // ---------- setup ----------

    /** Shows your pillars from the saved birth data and asks how luck pillars run; confirming switches to BaZi. */
    static void setup(MainActivity a, Runnable onConfirm) {
        Settings s = a.s;
        if (!s.hasBirth()) {
            new AlertDialog.Builder(a)
                    .setTitle("BaZi needs your birth data")
                    .setMessage("Add your birth date, time and place in Settings first. BaZi uses the same birth "
                            + "data as your chart.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        final int[] sex = {s.bzSex};
        final int[] style = {s.bzStyle};
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Brief.text(a, "Your four pillars", 19, Brief.TEXT, true));
        col.addView(Brief.text(a, "From the birth data in Settings", 12, Brief.DIM, false));
        LinearLayout pillars = new LinearLayout(a);
        pillars.setOrientation(LinearLayout.VERTICAL);
        col.addView(pillars);
        Runnable show = () -> {
            pillars.removeAllViews();
            Settings tmp = s.copy();
            tmp.bzStyle = style[0];
            tmp.bzSex = sex[0];
            Today t = compute(tmp, System.currentTimeMillis());
            pillars.addView(pillarGrid(a, t));
            TextView dm = Brief.text(a, Bazi.dayMaster(t.dm(), Bazi.STYLE_PINYIN), 15, GOLD, true);
            dm.setPadding(0, Brief.dp(a, 8), 0, 0);
            pillars.addView(dm);
        };
        show.run();
        if (s.timeUnknown) {
            TextView w = Brief.text(a, "Your birth time is unknown, so the hour pillar is left out.", 13,
                    a.getColor(R.color.pill_weak_text), true);
            w.setPadding(0, Brief.dp(a, 8), 0, 0);
            col.addView(w);
        }

        TextView sexLabel = Brief.label(a, "For your luck pillars");
        sexLabel.setPadding(0, Brief.dp(a, 14), 0, 0);
        col.addView(sexLabel);
        TextView why = Brief.text(a, WHY_SEX, 13, Brief.DIM, false);
        why.setPadding(0, Brief.dp(a, 4), 0, Brief.dp(a, 4));
        col.addView(why);
        android.widget.RadioGroup rg = new android.widget.RadioGroup(a);
        rg.setOrientation(android.widget.RadioGroup.HORIZONTAL);
        String[] opts = {"Male", "Female", "Skip for now"};
        int[] vals = {Bazi.MALE, Bazi.FEMALE, -1};
        for (int i = 0; i < opts.length; i++) {
            android.widget.RadioButton rb = new android.widget.RadioButton(a);
            rb.setText(opts[i]);
            rb.setTextColor(Brief.TEXT);
            rb.setId(View.generateViewId());
            rg.addView(rb);
            if (vals[i] == sex[0]) rb.setChecked(true);
            final int v = vals[i];
            rb.setOnCheckedChangeListener((b, on) -> { if (on) { sex[0] = v; show.run(); } });
        }
        col.addView(rg);

        TextView styleLabel = Brief.label(a, "Write pillars in");
        styleLabel.setPadding(0, Brief.dp(a, 12), 0, 0);
        col.addView(styleLabel);
        android.widget.Spinner pick = new android.widget.Spinner(a);
        android.widget.ArrayAdapter<String> ad = new android.widget.ArrayAdapter<>(a,
                android.R.layout.simple_spinner_item, Bazi.STYLE_NAMES);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        pick.setAdapter(ad);
        pick.setSelection(style[0]);
        pick.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int pos, long id) {
                if (style[0] == pos) return;
                style[0] = pos;
                show.run();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        col.addView(pick);
        TextView hint = Brief.text(a, "You can change both later in Settings → BaZi options.", 12, Brief.DIM, false);
        hint.setPadding(0, Brief.dp(a, 8), 0, 0);
        col.addView(hint);

        LinearLayout buttons = Brief.row(a);
        buttons.setGravity(Gravity.END);
        buttons.setPadding(0, Brief.dp(a, 12), 0, 0);
        TextView no = Brief.text(a, "Not now", 15, Brief.DIM, true);
        TextView yes = Brief.text(a, "Switch to BaZi", 15, Brief.LILAC, true);
        no.setPadding(Brief.dp(a, 12), Brief.dp(a, 10), Brief.dp(a, 16), Brief.dp(a, 6));
        yes.setPadding(Brief.dp(a, 12), Brief.dp(a, 10), 0, Brief.dp(a, 6));
        buttons.addView(no);
        buttons.addView(yes);
        col.addView(buttons);
        android.app.Dialog d = Brief.sheet(a, col);
        no.setOnClickListener(v -> d.dismiss());
        yes.setOnClickListener(v -> {
            d.dismiss();
            s.baziSetUp = true;
            s.bzSex = sex[0];
            s.bzStyle = style[0];
            s.save(a);
            onConfirm.run();
        });
    }

    /**
     * The standard chart grid: four columns (Hour, Day, Month, Year) and three rows (the stem, the branch and
     * the stems hidden in the branch), each with its Ten God against your Day Master. A branch's Ten God is
     * its main hidden stem's.
     */
    static View pillarGrid(Context c, Today t) {
        LinearLayout grid = new LinearLayout(c);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setPadding(0, Brief.dp(c, 10), 0, 0);
        String[] heads = {"Hour", "Day", "Month", "Year"};
        int[] ps = {t.chart.hour, t.chart.day, t.chart.month, t.chart.year};
        int st = t.style(), dm = t.dm();
        boolean english = st == Bazi.STYLE_ENGLISH;
        int labelW = Brief.dp(c, 52);

        LinearLayout top = Brief.row(c);
        top.addView(new View(c), new LinearLayout.LayoutParams(labelW, 1));
        for (String h : heads) {
            TextView l = Brief.label(c, h);
            l.setGravity(Gravity.CENTER_HORIZONTAL);
            top.addView(l, Brief.weight1());
        }
        grid.addView(top);

        for (int row = 0; row < 3; row++) {
            LinearLayout r = Brief.row(c);
            r.setGravity(Gravity.TOP);
            r.setPadding(0, Brief.dp(c, row == 0 ? 6 : 10), 0, 0);
            TextView rl = Brief.text(c, row == 0 ? "Stem" : row == 1 ? "Branch" : "Hidden", 11, Brief.DIM, true);
            r.addView(rl, new LinearLayout.LayoutParams(labelW, LinearLayout.LayoutParams.WRAP_CONTENT));
            for (int i = 0; i < 4; i++) {
                LinearLayout cell = new LinearLayout(c);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                int p = ps[i];
                if (p < 0) {
                    if (row == 0) cell.addView(center(Brief.text(c, "—", 22, Brief.FAINT, true)));
                    if (row == 0) cell.addView(center(Brief.text(c, "time unknown", 10, Brief.DIM, false)));
                } else if (row == 0) {
                    int s = Bazi.stem(p);
                    cell.addView(center(Brief.text(c, Bazi.STEM_ZH[s], 24, i == 1 ? GOLD : Brief.TEXT, true)));
                    cell.addView(center(Brief.text(c, (st == Bazi.STYLE_PINYIN ? Bazi.STEM_PY[s] + " · " : "")
                            + Bazi.polarityElement(s), 10, Brief.DIM, false)));
                    cell.addView(center(Brief.text(c, i == 1 ? "Day Master" : Bazi.TEN_GODS[Bazi.tenGod(dm, s)], 10,
                            i == 1 ? GOLD : Brief.LILAC, true)));
                } else if (row == 1) {
                    int b = Bazi.branch(p);
                    cell.addView(center(Brief.text(c, Bazi.BRANCH_ZH[b], 24, i == 1 ? GOLD : Brief.TEXT, true)));
                    cell.addView(center(Brief.text(c, (st == Bazi.STYLE_PINYIN ? Bazi.BRANCH_PY[b] + " · " : "")
                            + Bazi.ELEMENTS[Bazi.BRANCH_ELEMENT[b]] + " " + Bazi.ANIMALS[b], 10, Brief.DIM, false)));
                    cell.addView(center(Brief.text(c, Bazi.TEN_GODS[Bazi.tenGod(dm, Bazi.HIDDEN[b][0])], 10,
                            Brief.LILAC, true)));
                } else {
                    for (int h : Bazi.HIDDEN[Bazi.branch(p)]) {
                        String name = english ? Bazi.cap(Bazi.polarityElement(h))
                                : st == Bazi.STYLE_EMOJI ? Bazi.stemEmoji(h)
                                : st == Bazi.STYLE_PINYIN ? Bazi.STEM_ZH[h] + " " + Bazi.STEM_PY[h] : Bazi.STEM_ZH[h];
                        TextView hz = center(Brief.text(c, name, english ? 11 : 14, Brief.TEXT, true));
                        hz.setPadding(0, Brief.dp(c, 2), 0, 0);
                        cell.addView(hz);
                        cell.addView(center(Brief.text(c, Bazi.TEN_GODS[Bazi.tenGod(dm, h)], 10, Brief.LILAC, false)));
                    }
                }
                r.addView(cell, Brief.weight1());
            }
            grid.addView(r);
        }
        TextView note = Brief.text(c, "Each branch's Ten God is its main hidden stem's, the first one listed.", 11,
                Brief.DIM, false);
        note.setPadding(0, Brief.dp(c, 8), 0, 0);
        grid.addView(note);
        return grid;
    }

    private static TextView center(TextView v) {
        v.setGravity(Gravity.CENTER_HORIZONTAL);
        return v;
    }

    // ---------- Transits tab: today ----------

    static void today(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (t.chart == null) {
            box.addView(none(ui, "Set your birth date and time in Settings to see today's pillars against yours."));
            return;
        }
        Brief.Accordion acc = new Brief.Accordion(t.s.detailedExplanations);
        int st = t.style();

        LinearLayout day = Brief.card(c);
        day.addView(head(c, "Today", dayName(t.now)));
        day.addView(pillarLine(c, t.m.day, st, GOLD, god(t, t.m.day)));
        String clash = clashLine(t, t.m.day), combine = combineLine(t, t.m.day), stem = stemLine(t, t.m.day);
        if (stem != null) day.addView(pill(c, stem, GOLD, STEM_BG));
        if (clash != null) day.addView(pill(c, clash, CLASH_TEXT, CLASH_BG));
        if (combine != null) day.addView(pill(c, combine, COMBINE_TEXT, COMBINE_BG));
        String body = "A " + god(t, t.m.day) + " day: " + godMeaning(t, t.m.day) + "."
                + (stem != null ? "\n\n" + (stemCombines(t, t.m.day) ? STEM_COMBINE_MEANING : STEM_CLASH_MEANING) : "")
                + (clash != null ? "\n\n" + CLASH_MEANING : "") + (combine != null ? "\n\n" + COMBINE_MEANING : "")
                + "\n\n" + Bazi.full(t.m.day) + ".";
        day.addView(Brief.fold(c, acc, "What the day may bring", null, body));
        box.addView(day);

        LinearLayout hour = Brief.card(c);
        hour.addView(head(c, "Hour", HdViews.till(c, t.now, t.m.hourEnd)));
        hour.addView(pillarLine(c, t.m.hour, st, Brief.LILAC, god(t, t.m.hour)));
        hour.addView(Brief.fold(c, acc, "This two-hour pillar", null,
                "The " + Bazi.ANIMALS[Bazi.branch(t.m.hour)] + " hour. " + god(t, t.m.hour) + ": "
                        + godMeaning(t, t.m.hour) + ".\n\n" + Bazi.full(t.m.hour) + "."));
        box.addView(hour);

        LinearLayout off = Brief.card(c);
        off.addView(head(c, "Tong Shu", null));
        off.addView(Brief.text(c, Bazi.officerName(t.m.officer, st), 17, Brief.TEXT, true));
        off.addView(Brief.text(c, "good: " + Bazi.OFFICER_GOOD[t.m.officer], 13, Brief.DIM, false));
        off.addView(Brief.text(c, "avoid: " + Bazi.OFFICER_AVOID[t.m.officer], 13, Brief.DIM, false));
        off.addView(Brief.fold(c, acc, "About day officers", null, officerMeaning(t.m.officer)
                + " The twelve officers repeat through each month, counted from the month's branch."));
        box.addView(off);

        LinearLayout season = Brief.card(c);
        season.addView(head(c, "Month", monthLeft(c, t)));
        season.addView(pillarLine(c, t.m.month, st, GOLD, god(t, t.m.month)));
        season.addView(head(c, "Year", "till " + shortDate(t.m.yearEnd)));
        season.addView(pillarLine(c, t.m.year, st, Brief.LILAC, god(t, t.m.year)));
        season.addView(head(c, "Luck", luckAges(t)));
        if (t.luck != null) {
            season.addView(pillarLine(c, t.luck.pillar, st, TEAL, god(t, t.luck.pillar)));
        } else {
            season.addView(Brief.text(c, t.chart.hasLuck() ? "Your first luck pillar hasn't started yet"
                    : "Set your luck direction in Settings → BaZi options", 13, Brief.DIM, false));
        }
        TextView next = Brief.text(c, nextTerm(t) + "\n" + Bazi.dayMaster(t.dm(), st), 13, Brief.DIM, false);
        next.setPadding(0, Brief.dp(c, 8), 0, 0);
        season.addView(next);
        StringBuilder why = new StringBuilder();
        why.append("Month (").append(god(t, t.m.month)).append("): ").append(godMeaning(t, t.m.month)).append(".\n\n")
                .append("Year (").append(god(t, t.m.year)).append("): ").append(godMeaning(t, t.m.year)).append(".");
        if (t.luck != null) {
            why.append("\n\nLuck, for ten years (").append(god(t, t.luck.pillar)).append("): ")
                    .append(godMeaning(t, t.luck.pillar)).append(".");
        }
        why.append("\n\nMonths follow the solar terms, so a new month starts when the Sun reaches the next one, and "
                + "the year turns at Li Chun, about Feb 4.");
        season.addView(Brief.fold(c, acc, "The longer cycles", null, why));
        box.addView(season);
    }

    // ---------- Chart tab ----------

    static void chart(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (t.chart == null) {
            box.addView(none(ui, "Set your birth date and time in Settings to see your four pillars."));
            return;
        }
        box.addView(pillarGrid(c, t));
        TextView dm = Brief.text(c, Bazi.dayMaster(t.dm(), Bazi.STYLE_PINYIN), 15, GOLD, true);
        dm.setPadding(0, Brief.dp(c, 10), 0, 0);
        box.addView(dm);
        // How many of each element the eight characters hold (stems and branches)
        int[] n = new int[5];
        for (int p : new int[]{t.chart.hour, t.chart.day, t.chart.month, t.chart.year}) {
            if (p < 0) continue;
            n[Bazi.element(Bazi.stem(p))]++;
            n[Bazi.BRANCH_ELEMENT[Bazi.branch(p)]]++;
        }
        StringBuilder el = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            if (i > 0) el.append(" · ");
            el.append(Bazi.ELEMENTS[i]).append(" ").append(n[i]);
        }
        TextView els = Brief.text(c, el, 13, Brief.DIM, false);
        els.setPadding(0, Brief.dp(c, 4), 0, 0);
        box.addView(els);

        TextView lh = ui.text("LUCK PILLARS", 12);
        lh.setAlpha(0.7f);
        lh.setPadding(0, ui.dp(18), 0, ui.dp(4));
        box.addView(lh);
        if (!t.chart.hasLuck()) {
            box.addView(Brief.text(c, "Set your luck direction in Settings → BaZi options. " + WHY_SEX, 13, Brief.DIM, false));
            return;
        }
        box.addView(Brief.text(c, (t.chart.forward ? "Running forward" : "Running backward") + ", the first from age "
                + String.format(Locale.US, "%.1f", t.chart.startAge), 13, Brief.DIM, false));
        List<Bazi.Luck> list = Bazi.luck(t.chart, 8);
        for (Bazi.Luck l : list) {
            boolean now = t.luck != null && t.luck.start == l.start;
            LinearLayout r = Brief.row(c);
            r.setPadding(0, Brief.dp(c, 6), 0, 0);
            TextView age = Brief.text(c, l.ages().replace("age ", ""), 13, now ? TEAL : Brief.DIM, now);
            age.setMinWidth(Brief.dp(c, 64));
            r.addView(age);
            LinearLayout words = new LinearLayout(c);
            words.setOrientation(LinearLayout.VERTICAL);
            words.addView(Brief.text(c, Bazi.name(l.pillar, t.style()), 15, now ? TEAL : Brief.TEXT, true));
            words.addView(Brief.text(c, (t.style() == Bazi.STYLE_ENGLISH ? "" : Bazi.elements(l.pillar) + " · ")
                    + god(t, l.pillar), 12, Brief.DIM, false));
            r.addView(words, Brief.weight1());
            if (now) r.addView(Brief.text(c, "now", 12, TEAL, true));
            box.addView(r);
        }
    }

    // ---------- Upcoming tab ----------

    /** The Upcoming tab's data, worked out off the main thread. */
    static final class Ahead {
        Today t;
        final long[] noon = new long[14];
        final int[] day = new int[14], officer = new int[14];
        final long[] term = new long[3];
        final Bazi.Moment[] after = new Bazi.Moment[3];
    }

    static Ahead ahead(Today t) {
        Ahead a = new Ahead();
        a.t = t;
        TimeZone tz = TimeZone.getDefault();
        // Noon each day, so the 11 PM day change doesn't shift the list
        java.util.Calendar cal = java.util.Calendar.getInstance(tz);
        cal.setTimeInMillis(t.now);
        cal.set(java.util.Calendar.HOUR_OF_DAY, 12);
        cal.set(java.util.Calendar.MINUTE, 0);
        for (int i = 0; i < 14; i++) {
            a.noon[i] = cal.getTimeInMillis();
            a.day[i] = Bazi.dayPillar(Bazi.epochDay(cal.get(java.util.Calendar.YEAR),
                    cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH)));
            int k = Bazi.jieIndex(Bazi.sunLon(a.noon[i]));
            int monthBranch = (k + 2) % 12;
            a.officer[i] = Bazi.officer(Bazi.branch(a.day[i]), monthBranch);
            cal.add(java.util.Calendar.DAY_OF_MONTH, 1);
        }
        long at = t.now;
        for (int i = 0; i < 3; i++) {
            a.term[i] = Bazi.termAfter(at);
            a.after[i] = Bazi.at(a.term[i] + 60_000L, tz, t.s.bzDay23);
            at = a.term[i] + 60_000L;
        }
        return a;
    }

    static void upcoming(Ui ui, LinearLayout box, Ahead a) {
        Context c = ui.a;
        Today t = a.t;
        box.removeAllViews();
        if (t.chart == null) {
            box.addView(none(ui, "Set your birth date and time in Settings to see the days ahead."));
            return;
        }
        int st = t.style();
        TextView h = ui.text("NEXT 14 DAYS", 12);
        h.setAlpha(0.7f);
        h.setPadding(0, ui.dp(12), 0, ui.dp(4));
        box.addView(h);
        for (int i = 0; i < 14; i++) {
            int p = a.day[i];
            LinearLayout r = Brief.card(c);
            LinearLayout top = Brief.row(c);
            TextView d = Brief.text(c, i == 0 ? "Today" : i == 1 ? "Tomorrow" : dayName(a.noon[i]), 12, Brief.DIM, true);
            top.addView(d, Brief.weight1());
            top.addView(Brief.text(c, Bazi.officerName(a.officer[i], st), 12, Brief.DIM, false));
            r.addView(top);
            r.addView(pillarLine(c, p, st, GOLD, god(t, p)));
            String clash = clashLine(t, p), combine = combineLine(t, p), stem = stemLine(t, p);
            if (stem != null) r.addView(pill(c, stem, GOLD, STEM_BG));
            if (clash != null) r.addView(pill(c, clash, CLASH_TEXT, CLASH_BG));
            if (combine != null) r.addView(pill(c, combine, COMBINE_TEXT, COMBINE_BG));
            box.addView(r);
        }

        TextView h2 = ui.text("MONTHS AND YEARS", 12);
        h2.setAlpha(0.7f);
        h2.setPadding(0, ui.dp(16), 0, ui.dp(4));
        box.addView(h2);
        for (int i = 0; i < 3; i++) {
            Bazi.Moment m = a.after[i];
            LinearLayout r = Brief.card(c);
            LinearLayout top = Brief.row(c);
            top.addView(Brief.text(c, Bazi.jie(m.jie, st) + (st == Bazi.STYLE_ENGLISH ? "" : " · " + Bazi.JIE_EN[m.jie]),
                    12, Brief.DIM, true), Brief.weight1());
            top.addView(Brief.text(c, dayName(a.term[i]) + ", " + VedicViews.clock(c, a.term[i]), 12, Brief.DIM, false));
            r.addView(top);
            r.addView(pillarLine(c, m.month, st, GOLD, "month · " + god(t, m.month)));
            if (m.jie == 0) r.addView(pillarLine(c, m.year, st, Brief.LILAC, "year · " + god(t, m.year)));
            box.addView(r);
        }
        if (t.nextLuck != null) {
            LinearLayout r = Brief.card(c);
            LinearLayout top = Brief.row(c);
            top.addView(Brief.text(c, "Next luck pillar", 12, Brief.DIM, true), Brief.weight1());
            top.addView(Brief.text(c, VedicViews.date(t.nextLuck.start), 12, Brief.DIM, false));
            r.addView(top);
            r.addView(pillarLine(c, t.nextLuck.pillar, st, TEAL, t.nextLuck.ages() + " · " + god(t, t.nextLuck.pillar)));
            box.addView(r);
        }
    }

    // ---------- pieces ----------

    private static TextView none(Ui ui, String msg) {
        TextView v = ui.text(msg, 15);
        v.setAlpha(0.8f);
        v.setPadding(0, ui.dp(12), 0, 0);
        return v;
    }

    private static View head(Context c, String label, String right) {
        LinearLayout r = Brief.row(c);
        r.setPadding(0, Brief.dp(c, 4), 0, 0);
        r.addView(Brief.label(c, label), Brief.weight1());
        if (right != null && !right.isEmpty()) r.addView(Brief.text(c, right, 11, Brief.DIM, false));
        return r;
    }

    /** "丙寅  Friend" with the pillar in color and bold. */
    static TextView pillarLine(Context c, int p, int style, int color, String god) {
        SpannableStringBuilder b = new SpannableStringBuilder(Bazi.name(p, style));
        b.setSpan(new ForegroundColorSpan(color), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new StyleSpan(android.graphics.Typeface.BOLD), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        boolean english = style == Bazi.STYLE_ENGLISH;
        if (god != null && !god.isEmpty()) {
            // English names already carry both elements, so the Ten God takes its own line
            int at = b.length();
            b.append(english ? "\n" : "  ").append(god);
            b.setSpan(new android.text.style.RelativeSizeSpan(english ? 0.78f : 0.8f), at, b.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (!english) {
            // Chinese and pinyin: the stem's and branch's elements apart, small, underneath
            int at = b.length();
            b.append("\n").append(Bazi.elements(p));
            b.setSpan(new ForegroundColorSpan(Brief.DIM), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setSpan(new android.text.style.RelativeSizeSpan(style == Bazi.STYLE_CHINESE ? 0.55f : 0.7f), at,
                    b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return Brief.text(c, b, style == Bazi.STYLE_CHINESE ? 22 : 18, Brief.TEXT, false);
    }

    static TextView pill(Context c, String text, int fg, int bg) {
        TextView v = Brief.text(c, text, 13, fg, true);
        GradientDrawable g = Brief.rounded(bg, Brief.dp(c, 12));
        v.setBackground(g);
        v.setPadding(Brief.dp(c, 10), Brief.dp(c, 3), Brief.dp(c, 10), Brief.dp(c, 3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Brief.dp(c, 6);
        v.setLayoutParams(lp);
        return v;
    }
}
