package dev.arcast;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

/**
 * BaZi mode's Upcoming tab: a calendar with a Daily / Seasonal switch. Daily is a month grid of day
 * pillars, a red dot where the day clashes with your chart and a gold one where it combines, ❄ on the
 * day a new BaZi month starts; tapping a day shows its pillar and notes. Seasonal is the BaZi year's
 * twelve months (Li Chun to Li Chun) as tiles, the current one highlighted; tapping a tile shows that
 * month. The year pillar and the next luck pillar follow under it.
 */
final class BaziUpcoming {
    static final int DAILY = 0, SEASONAL = 1;
    static final int RED = BaziViews.CLASH_TEXT, GOLD = BaziViews.GOLD, TEAL = BaziViews.TEAL;

    private final Ui ui;
    private final LinearLayout box;
    private final SharedPreferences prefs;
    private final Map<Integer, BaziCalendar.Month> months = new HashMap<>();
    private final Map<Integer, BaziCalendar.Year> years = new HashMap<>();
    private final Set<Integer> loading = new HashSet<>();
    private int view, year, month, selDay, solarYear, selMonth = -1, gen;
    private boolean started;
    private long cachedAt;
    private BaziViews.Today today;

    BaziUpcoming(Ui ui, LinearLayout box) {
        this.ui = ui;
        this.box = box;
        prefs = ui.a.getPreferences(Context.MODE_PRIVATE);
        view = prefs.getInt("bzUpcomingView", DAILY) == SEASONAL ? SEASONAL : DAILY;
    }

    /** Called when the tab is shown; force works everything out again. */
    void show(boolean force) {
        if (force || System.currentTimeMillis() - cachedAt > 3600_000L) {
            months.clear();
            years.clear();
            loading.clear();
            gen++;
            cachedAt = System.currentTimeMillis();
            today = null;
        }
        if (!started) { goToday(); return; }
        draw();
    }

    private void goToday() {
        Calendar c = Calendar.getInstance();
        year = c.get(Calendar.YEAR);
        month = c.get(Calendar.MONTH);
        selDay = c.get(Calendar.DAY_OF_MONTH);
        solarYear = -1;          // worked out with the first year (it needs the Sun)
        selMonth = -1;
        started = true;
        draw();
    }

    private void shift(int step) {
        if (view == SEASONAL) {
            if (solarYear < 0) return;
            solarYear += step;
            selMonth = -1;
        } else {
            int m = year * 12 + month + step;
            year = m / 12;
            month = m % 12;
            Calendar now = Calendar.getInstance();
            selDay = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month ? now.get(Calendar.DAY_OF_MONTH) : 1;
        }
        draw();
    }

    /** Works out the shown month or year off the main thread, then draws again. */
    private void load(final int key, final boolean seasonal) {
        int tag = seasonal ? -1 - key : key;
        if (loading.contains(tag)) return;
        loading.add(tag);
        final Settings snap = Settings.load(ui.a);
        final int myGen = gen, y = year, mo = month;
        final boolean needToday = today == null;
        new Thread(() -> {
            BaziCalendar.Month m = null;
            BaziCalendar.Year yr = null;
            BaziViews.Today t = null;
            int sy = key;
            try {
                long now = System.currentTimeMillis();
                if (needToday) t = BaziViews.compute(snap, now);
                Bazi.Chart ch = BaziViews.chartOf(snap);
                if (seasonal) {
                    if (sy < 0) sy = BaziCalendar.solarYearAt(now, TimeZone.getDefault());
                    yr = BaziCalendar.year(sy, ch);
                } else {
                    m = BaziCalendar.month(y, mo, TimeZone.getDefault(), ch);
                }
            } catch (RuntimeException e) {
                android.util.Log.e("BaziUpcoming", "calendar failed", e);
            }
            final BaziCalendar.Month fm = m;
            final BaziCalendar.Year fy = yr;
            final BaziViews.Today ft = t;
            final int fsy = sy;
            ui.a.runOnUiThread(() -> {
                if (ui.a.isFinishing() || ui.a.isDestroyed() || myGen != gen) return;
                loading.remove(tag);
                if (ft != null) today = ft;
                if (fm != null) months.put(key, fm);
                if (fy != null) {
                    years.put(fsy, fy);
                    if (key < 0 && solarYear < 0) solarYear = fsy;
                }
                if (fm == null && fy == null) return;   // failed: leave "Working it out…" rather than loop
                if (Settings.load(ui.a).system() == Settings.SYSTEM_BAZI) draw();
            });
        }).start();
    }

    private void draw() {
        box.removeAllViews();
        TextView[] seg = ui.segmented(box, "Daily", "Seasonal", which -> {
            view = which;
            prefs.edit().putInt("bzUpcomingView", which).apply();
            draw();
        });
        ui.styleSegments(seg, view);
        if (view == SEASONAL) drawYear();
        else drawMonth();
    }

    // ---------- Daily ----------

    private void drawMonth() {
        Context c = ui.a;
        int key = year * 12 + month;
        BaziCalendar.Month m = months.get(key);
        if (m == null || today == null) load(key, false);
        box.addView(navBar(new SimpleDateFormat("LLLL yyyy", Locale.getDefault())
                .format(new GregorianCalendar(year, month, 1).getTime()), null));

        int firstDow = Calendar.getInstance().getFirstDayOfWeek();
        LinearLayout head = ui.row();
        SimpleDateFormat narrow = new SimpleDateFormat("EEEEE", Locale.getDefault());
        Calendar wd = Calendar.getInstance();
        for (int i = 0; i < 7; i++) {
            wd.set(Calendar.DAY_OF_WEEK, (firstDow - 1 + i) % 7 + 1);
            TextView t = ui.text(narrow.format(wd.getTime()), 12);
            t.setGravity(Gravity.CENTER);
            t.setAlpha(0.5f);
            t.setPadding(0, ui.dp(4), 0, ui.dp(4));
            head.addView(t, ui.weight1());
        }
        box.addView(head);

        if (m == null || today == null) {
            box.addView(working());
            return;
        }
        Calendar now = Calendar.getInstance();
        int todayD = now.get(Calendar.YEAR) == year && now.get(Calendar.MONTH) == month ? now.get(Calendar.DAY_OF_MONTH) : -1;
        boolean pastMonth = year * 12 + month < now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH);
        int st = today.style();
        int[] cells = UpcomingTab.monthCells(year, month, firstDow);
        for (int i = 0; i < cells.length; i += 7) {
            LinearLayout r = ui.row();
            r.setGravity(Gravity.TOP);
            for (int j = i; j < i + 7; j++) {
                int d = cells[j];
                View cell = d == 0 ? new View(c)
                        : dayCell(m, d, st, d == todayD, pastMonth || (todayD > 0 && d < todayD));
                r.addView(cell, new LinearLayout.LayoutParams(0, ui.dp(st == Bazi.STYLE_CHINESE ? 60 : 64), 1f));
            }
            box.addView(r);
        }
        box.addView(legend(true));
        if (selDay < 1 || selDay > m.days) selDay = 1;
        box.addView(dayCard(m, selDay, selDay == todayD));
    }

    private View dayCell(BaziCalendar.Month m, int d, int st, boolean isToday, boolean past) {
        Context c = ui.a;
        boolean selected = d == selDay;
        LinearLayout cell = ui.column();
        cell.setPadding(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(2));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(ui.dp(10));
        if (selected) bg.setColor(Ui.ACCENT);
        else bg.setColor(Color.argb(0x22, 0xFF, 0xFF, 0xFF));
        if (isToday && !selected) bg.setStroke(ui.dp(1), Ui.ACCENT);
        cell.setBackground(bg);

        LinearLayout top = ui.row();
        TextView num = ui.text(String.valueOf(d), 10);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        num.setAlpha(selected ? 1f : 0.65f);
        top.addView(num, ui.weight1());
        if (m.termAt[d] != 0) {
            TextView snow = ui.text("❄", 9);
            snow.setTextColor(selected ? Color.WHITE : TEAL);
            top.addView(snow);
        }
        cell.addView(top);

        TextView p = ui.text(cellText(m.pillar[d], st), st == Bazi.STYLE_CHINESE ? 14 : 9.5f);
        p.setGravity(Gravity.CENTER);
        p.setMaxLines(2);
        p.setLineSpacing(0, 0.9f);
        if (st == Bazi.STYLE_CHINESE) p.setTypeface(Typeface.DEFAULT_BOLD);
        if (selected) p.setTextColor(Color.WHITE);
        cell.addView(p, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        cell.addView(dots(m.marks[d], selected));
        if (past && !selected) cell.setAlpha(0.5f);

        cell.setContentDescription(d + ", " + Bazi.full(m.pillar[d]) + describe(m.marks[d])
                + (m.termAt[d] != 0 ? ", a new month starts" : ""));
        cell.setOnClickListener(v -> { selDay = d; draw(); });
        LinearLayout wrap = new LinearLayout(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(ui.dp(2), ui.dp(2), ui.dp(2), ui.dp(2));
        wrap.addView(cell, lp);
        return wrap;
    }

    /** The tapped day: its pillar, Ten God, day officer, a new month if one starts, and how it meets your chart. */
    private View dayCard(BaziCalendar.Month m, int d, boolean isToday) {
        Context c = ui.a;
        BaziViews.Today t = today;
        int st = t.style(), p = m.pillar[d];
        LinearLayout card = Brief.card(c);
        Calendar k = new GregorianCalendar(year, month, d);
        String date = new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(k.getTime());
        card.addView(Brief.label(c, (date + (isToday ? " · today" : "")).toUpperCase(Locale.getDefault())));
        card.addView(BaziViews.pillarLine(c, p, st, GOLD, BaziViews.god(t, p)));
        int o = m.officer[d];
        TextView off = Brief.text(c, Bazi.officerName(o, st) + " · good for " + Bazi.OFFICER_GOOD[o] + ", poor for "
                + Bazi.OFFICER_AVOID[o], 13, Brief.DIM, false);
        off.setPadding(0, ui.dp(4), 0, 0);
        card.addView(off);
        if (m.termAt[d] != 0) {
            int next = m.jie[d];   // the term's day counts in the new month
            TextView nm = Brief.text(c, "❄ A new month starts at " + VedicViews.clock(c, m.termAt[d]) + ": "
                    + Bazi.jie(next, st) + (st == Bazi.STYLE_ENGLISH ? "" : " · " + Bazi.JIE_EN[next]), 13, TEAL, true);
            nm.setPadding(0, ui.dp(6), 0, 0);
            card.addView(nm);
        }
        String stem = BaziViews.stemLine(t, p), clash = BaziViews.clashLine(t, p), combine = BaziViews.combineLine(t, p);
        if (stem != null) card.addView(BaziViews.pill(c, stem, GOLD, BaziViews.STEM_BG));
        if (clash != null) card.addView(BaziViews.pill(c, clash, BaziViews.CLASH_TEXT, BaziViews.CLASH_BG));
        if (combine != null) card.addView(BaziViews.pill(c, combine, BaziViews.COMBINE_TEXT, BaziViews.COMBINE_BG));
        if (t.chart != null) {
            String body = "A " + BaziViews.god(t, p) + " day: " + BaziViews.godMeaning(t, p) + "."
                    + (stem != null ? "\n\n" + (BaziViews.stemCombines(t, p) ? BaziViews.STEM_COMBINE_MEANING
                    : BaziViews.STEM_CLASH_MEANING) : "")
                    + (clash != null ? "\n\n" + BaziViews.CLASH_MEANING : "")
                    + (combine != null ? "\n\n" + BaziViews.COMBINE_MEANING : "")
                    + "\n\n" + BaziViews.officerMeaning(o) + "\n\n" + Bazi.full(p) + ".";
            card.addView(Brief.fold(c, new Brief.Accordion(t.s.detailedExplanations), "What the day may bring", null, body));
        } else {
            card.addView(Brief.text(c, "Set your birth date and time in Settings to see how each day meets your chart.",
                    13, Brief.DIM, false));
        }
        TextView hint = Brief.text(c, "Tap a day to see its pillar and notes", 12, Brief.FAINT, false);
        hint.setPadding(0, ui.dp(8), 0, 0);
        card.addView(hint);
        return spaced(card);
    }

    // ---------- Seasonal ----------

    private void drawYear() {
        Context c = ui.a;
        BaziCalendar.Year y = solarYear < 0 ? null : years.get(solarYear);
        if (y == null || today == null) {
            load(solarYear, true);
            box.addView(navBar(solarYear < 0 ? "" : solarYear + "", null));
            box.addView(working());
            return;
        }
        int st = today.style();
        String yName = Bazi.ELEMENTS[Bazi.element(Bazi.stem(y.pillar))] + " " + Bazi.ANIMALS[Bazi.branch(y.pillar)];
        if (st == Bazi.STYLE_CHINESE) yName = Bazi.STEM_ZH[Bazi.stem(y.pillar)] + Bazi.BRANCH_ZH[Bazi.branch(y.pillar)] + " " + yName;
        SimpleDateFormat full = new SimpleDateFormat("MMM d, yyyy", Locale.getDefault());
        box.addView(navBar(yName + " year · " + y.solarYear,
                full.format(new Date(y.start[0])) + " to " + full.format(new Date(y.start[12]))));

        long now = System.currentTimeMillis();
        int current = BaziCalendar.monthAt(y, now);
        if (selMonth < 0) selMonth = current >= 0 ? current : 0;
        SimpleDateFormat md = new SimpleDateFormat("MMM d", Locale.getDefault());
        for (int row = 0; row < 4; row++) {
            LinearLayout r = ui.row();
            r.setGravity(Gravity.TOP);
            for (int col = 0; col < 3; col++) {
                int k = row * 3 + col;
                r.addView(monthTile(y, k, st, k == current, y.start[k + 1] <= now, md),
                        new LinearLayout.LayoutParams(0, ui.dp(st == Bazi.STYLE_CHINESE ? 104 : 110), 1f));
            }
            box.addView(r);
        }
        box.addView(legend(false));
        box.addView(monthCard(y, selMonth, current, md));

        // The year and the next luck pillar, which the tiles don't show
        BaziViews.Today t = today;
        LinearLayout more = Brief.card(c);
        more.addView(Brief.label(c, "YEAR PILLAR · TILL " + md.format(new Date(y.start[12])).toUpperCase(Locale.getDefault())));
        more.addView(BaziViews.pillarLine(c, y.pillar, st, Brief.LILAC, BaziViews.god(t, y.pillar)));
        if (t.nextLuck != null) {
            TextView lh = Brief.label(c, "NEXT LUCK PILLAR · " + VedicViews.date(t.nextLuck.start).toUpperCase(Locale.getDefault()));
            lh.setPadding(0, ui.dp(10), 0, 0);
            more.addView(lh);
            more.addView(BaziViews.pillarLine(c, t.nextLuck.pillar, st, TEAL,
                    t.nextLuck.ages() + " · " + BaziViews.god(t, t.nextLuck.pillar)));
        }
        box.addView(spaced(more));
    }

    private View monthTile(BaziCalendar.Year y, int k, int st, boolean current, boolean past, SimpleDateFormat md) {
        Context c = ui.a;
        boolean selected = k == selMonth;
        int p = y.month[k], b = Bazi.branch(p), s = Bazi.stem(p);
        LinearLayout tile = ui.column();
        tile.setPadding(ui.dp(8), ui.dp(6), ui.dp(6), ui.dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(ui.dp(12));
        bg.setColor(selected ? Color.argb(0x66, Color.red(Ui.ACCENT), Color.green(Ui.ACCENT), Color.blue(Ui.ACCENT))
                : Color.argb(0x22, 0xFF, 0xFF, 0xFF));
        if (current || selected) bg.setStroke(ui.dp(current ? 2 : 1), current ? Brief.LILAC : Ui.ACCENT);
        tile.setBackground(bg);

        LinearLayout top = ui.row();
        TextView date = ui.text(md.format(new Date(y.start[k])), 11);
        date.setTypeface(Typeface.DEFAULT_BOLD);
        date.setAlpha(0.75f);
        top.addView(date, ui.weight1());
        top.addView(dots(y.marks[k], false));
        tile.addView(top);

        String big;
        float size;
        switch (st) {
            case Bazi.STYLE_CHINESE: big = Bazi.STEM_ZH[s] + Bazi.BRANCH_ZH[b]; size = 22; break;
            case Bazi.STYLE_PINYIN: big = Bazi.STEM_PY[s] + " " + Bazi.BRANCH_PY[b]; size = 15; break;
            case Bazi.STYLE_EMOJI: big = Bazi.stemEmoji(s) + " " + Bazi.ANIMAL_EMOJI[b]; size = 17; break;
            default: big = Bazi.cap(Bazi.polarityElement(s)); size = 13; break;
        }
        TextView bt = ui.text(big, size);
        bt.setTypeface(Typeface.DEFAULT_BOLD);
        bt.setGravity(Gravity.CENTER);
        bt.setSingleLine(true);
        bt.setPadding(0, ui.dp(4), 0, 0);
        tile.addView(bt, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView an = ui.text(st == Bazi.STYLE_ENGLISH ? Bazi.ELEMENTS[Bazi.BRANCH_ELEMENT[b]] + " " + Bazi.ANIMALS[b]
                : Bazi.ANIMALS[b], 12);
        an.setGravity(Gravity.CENTER);
        an.setAlpha(0.85f);
        tile.addView(an, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView term = ui.text(st == Bazi.STYLE_CHINESE || st == Bazi.STYLE_PINYIN ? Bazi.jie(k, st) : Bazi.JIE_EN[k], 10);
        term.setGravity(Gravity.CENTER);
        term.setAlpha(0.55f);
        term.setSingleLine(true);
        tile.addView(term, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (past && !selected) tile.setAlpha(0.55f);
        tile.setContentDescription(md.format(new Date(y.start[k])) + ", " + Bazi.full(p) + describe(y.marks[k])
                + (current ? ", now" : ""));
        tile.setOnClickListener(v -> { selMonth = k; draw(); });
        LinearLayout wrap = new LinearLayout(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.setMargins(ui.dp(3), ui.dp(3), ui.dp(3), ui.dp(3));
        wrap.addView(tile, lp);
        return wrap;
    }

    /** The tapped month: when it runs, its pillar and Ten God, and how it meets your chart. */
    private View monthCard(BaziCalendar.Year y, int k, int current, SimpleDateFormat md) {
        Context c = ui.a;
        BaziViews.Today t = today;
        int st = t.style(), p = y.month[k];
        long now = System.currentTimeMillis();
        LinearLayout card = Brief.card(c);
        String name = Bazi.JIE_EN[k] + " month";
        String when = k == current ? "now · " + name
                : md.format(new Date(y.start[k])) + " to " + md.format(new Date(y.start[k + 1])) + " · " + name;
        card.addView(Brief.label(c, when.toUpperCase(Locale.getDefault())));
        card.addView(BaziViews.pillarLine(c, p, st, GOLD, BaziViews.god(t, p)));
        String sub;
        if (k == current) {
            long left = y.start[k + 1] - now;
            long days = left / Bazi.DAY;
            sub = (left < Bazi.DAY ? "till " + VedicViews.clock(c, y.start[k + 1])
                    : days == 1 ? "1 day left" : days + " days left") + " · next " + md.format(new Date(y.start[k + 1]));
        } else if (y.start[k + 1] <= now) {
            sub = "Ran " + md.format(new Date(y.start[k])) + " to " + md.format(new Date(y.start[k + 1]));
        } else {
            sub = "Starts " + md.format(new Date(y.start[k])) + ", " + VedicViews.clock(c, y.start[k]);
        }
        TextView sv = Brief.text(c, sub, 13, Brief.DIM, false);
        sv.setPadding(0, ui.dp(4), 0, 0);
        card.addView(sv);
        String stem = BaziViews.stemLine(t, p), clash = BaziViews.clashLine(t, p), combine = BaziViews.combineLine(t, p);
        if (stem != null) card.addView(BaziViews.pill(c, stem, GOLD, BaziViews.STEM_BG));
        if (clash != null) card.addView(BaziViews.pill(c, clash, BaziViews.CLASH_TEXT, BaziViews.CLASH_BG));
        if (combine != null) card.addView(BaziViews.pill(c, combine, BaziViews.COMBINE_TEXT, BaziViews.COMBINE_BG));
        if (t.chart != null) {
            String body = "For you this month is " + BaziViews.god(t, p) + ": " + BaziViews.godMeaning(t, p) + "."
                    + (clash != null ? "\n\nA clash with one of your own branches may bring changes or a busier, "
                    + "unsettled stretch while the month runs." : "")
                    + (combine != null ? "\n\nA combination with one of your branches may make the month feel "
                    + "smoother, with people and plans coming together more easily." : "")
                    + "\n\nMonths follow the solar terms: a new one starts when the Sun reaches the next term, and "
                    + "the year turns at Li Chun, about Feb 4.\n\n" + Bazi.full(p) + ".";
            card.addView(Brief.fold(c, new Brief.Accordion(t.s.detailedExplanations), "What the month may bring", null, body));
        }
        return spaced(card);
    }

    // ---------- pieces ----------

    /** A pillar in a day cell, written in the chosen style; the tapped card spells it out in full. */
    static String cellText(int p, int st) {
        int s = Bazi.stem(p), b = Bazi.branch(p);
        switch (st) {
            case Bazi.STYLE_CHINESE: return Bazi.STEM_ZH[s] + Bazi.BRANCH_ZH[b];
            case Bazi.STYLE_PINYIN: return Bazi.STEM_PY[s] + "\n" + Bazi.BRANCH_PY[b];
            case Bazi.STYLE_EMOJI: return Bazi.stemEmoji(s) + "\n" + Bazi.ANIMAL_EMOJI[b];
            default: return Bazi.ELEMENTS[Bazi.element(s)] + "\n" + Bazi.ANIMALS[b];
        }
    }

    private View dots(int marks, boolean selected) {
        TextView v = ui.text((marks & BaziCalendar.CLASH) != 0 && (marks & BaziCalendar.COMBINE) != 0 ? "● ●"
                : marks != 0 ? "●" : " ", 8);
        v.setGravity(Gravity.CENTER);
        if (marks != 0) {
            android.text.SpannableString sp = new android.text.SpannableString(v.getText());
            int at = 0;
            if ((marks & BaziCalendar.CLASH) != 0) {
                sp.setSpan(new android.text.style.ForegroundColorSpan(RED), at, at + 1, 0);
                at += 2;
            }
            if ((marks & BaziCalendar.COMBINE) != 0) sp.setSpan(new android.text.style.ForegroundColorSpan(GOLD), at, at + 1, 0);
            v.setText(sp);
        }
        if (selected) v.setShadowLayer(2, 0, 0, Color.BLACK);
        return v;
    }

    private static String describe(int marks) {
        return ((marks & BaziCalendar.CLASH) != 0 ? ", clashes with your chart" : "")
                + ((marks & BaziCalendar.COMBINE) != 0 ? ", combines with your chart" : "");
    }

    private View legend(boolean newMonth) {
        Context c = ui.a;
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder();
        b.append("● ");
        b.setSpan(new android.text.style.ForegroundColorSpan(RED), 0, 1, 0);
        b.append("clash    ");
        int at = b.length();
        b.append("● ");
        b.setSpan(new android.text.style.ForegroundColorSpan(GOLD), at, at + 1, 0);
        b.append("combine");
        if (newMonth) {
            b.append("    ");
            at = b.length();
            b.append("❄ new month");
            b.setSpan(new android.text.style.ForegroundColorSpan(TEAL), at, b.length(), 0);
        }
        TextView v = Brief.text(c, b, 12, Brief.DIM, false);
        v.setPadding(ui.dp(4), ui.dp(8), 0, ui.dp(4));
        return v;
    }

    private View navBar(String title, String sub) {
        LinearLayout col = ui.column();
        LinearLayout bar = ui.row();
        bar.setPadding(0, ui.dp(6), 0, ui.dp(2));
        TextView prev = nav("‹", -1), next = nav("›", 1);
        TextView t = ui.text(title, 17);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, ui.dp(8), 0, ui.dp(sub == null ? 8 : 0));
        t.setOnClickListener(v -> goToday());   // tap the title to come back to now
        bar.addView(prev);
        bar.addView(t, ui.weight1());
        bar.addView(next);
        col.addView(bar);
        if (sub != null) {
            TextView s = ui.text(sub, 12);
            s.setAlpha(0.55f);
            s.setGravity(Gravity.CENTER);
            s.setPadding(0, 0, 0, ui.dp(8));
            col.addView(s);
        }
        return col;
    }

    private TextView nav(String label, int step) {
        TextView t = ui.text(label, 26);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(Ui.ACCENT);
        t.setPadding(ui.dp(16), 0, ui.dp(16), ui.dp(4));
        t.setContentDescription(step < 0 ? (view == SEASONAL ? "Previous year" : "Previous month")
                : (view == SEASONAL ? "Next year" : "Next month"));
        t.setOnClickListener(v -> shift(step));
        return t;
    }

    private TextView working() {
        TextView w = ui.text("Working it out…", 14);
        w.setAlpha(0.6f);
        w.setPadding(0, ui.dp(10), 0, 0);
        return w;
    }

    private View spaced(View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = ui.dp(10);
        v.setLayoutParams(lp);
        return v;
    }
}
