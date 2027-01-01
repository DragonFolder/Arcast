package dev.arcast;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * What Numerology mode shows in the app (0.52): today's numbers on the Transits tab, your core numbers on
 * the Chart tab, and the next two weeks plus the next cycle changes on the Upcoming tab. Tapping a number
 * opens its card.
 */
final class NumViews {
    private NumViews() {}

    static final int GOLD = BaziViews.GOLD;

    static final class Today {
        long now;
        Settings s;
        boolean ready;             // birth date saved
        Numerology.Day day;        // null without a birth date
        int lifePath, birthdayNumber;
    }

    static LocalDate date(long now) { return java.time.Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate(); }

    static Numerology.Day dayOf(Settings s, LocalDate d) { return Numerology.at(d, s.month, s.day, s.numFromBirthday); }

    static Today compute(Settings s, long now) {
        Today t = new Today();
        t.now = now;
        t.s = s;
        t.ready = s.hasBirth();
        if (t.ready) {
            t.day = dayOf(s, date(now));
            t.lifePath = Numerology.lifePath(s.year, s.month, s.day);
            t.birthdayNumber = Numerology.birthdayNumber(s.day);
        }
        return t;
    }

    /** The next midnight, when every number can change. */
    static long nextMidnight(long now) {
        return date(now).plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static TextView none(Ui ui) {
        TextView v = ui.text("Set your birth date in Settings to see your numbers.", 15);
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

    /** "2 · Patience", tappable for the number's card. */
    private static TextView number(Ui ui, String label, int n, int color, float sp) {
        TextView v = Brief.text(ui.a, label + n + " · " + Numerology.keyword(n), sp, color, true);
        v.setPadding(0, Brief.dp(ui.a, 4), 0, Brief.dp(ui.a, 2));
        v.setOnClickListener(x -> WidgetTerms.show(ui.a, "num:" + n));
        return v;
    }

    // ---------- Transits tab ----------

    static void today(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (!t.ready) { box.addView(none(ui)); return; }
        Numerology.Day d = t.day;
        LinearLayout day = Brief.card(c);
        day.addView(head(c, "Personal day", d.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))));
        day.addView(number(ui, "", d.personalDay, Brief.LILAC, 24));
        day.addView(Brief.text(c, Numerology.meaning(d.personalDay), 14, Brief.DIM, false));
        String strip = Numerology.cycleStrip(d);
        if (strip != null) {
            TextView st = Brief.text(c, "✦ " + strip, 13, GOLD, true);
            st.setPadding(0, Brief.dp(c, 8), 0, 0);
            day.addView(st);
        }
        box.addView(day);

        LinearLayout cycles = Brief.card(c);
        cycles.addView(head(c, "Personal month", null));
        cycles.addView(number(ui, "", d.personalMonth, Brief.TEXT, 17));
        cycles.addView(head(c, "Personal year", d.yearFrom != d.date.getYear() ? "since your birthday" : null));
        cycles.addView(number(ui, "", d.personalYear, GOLD, 17));
        cycles.addView(Brief.text(c, NumerologyText.LONG[d.personalYear], 13, Brief.DIM, false));
        cycles.addView(head(c, "Universal day and year", "the same for everyone"));
        cycles.addView(Brief.text(c, "Day " + d.universalDay + " · " + Numerology.keyword(d.universalDay) + "   Year "
                + d.universalYear + " · " + Numerology.keyword(d.universalYear), 14, Brief.TEXT, false));
        box.addView(cycles);

        LinearLayout tip = Brief.card(c);
        tip.addView(head(c, "Advice", null));
        tip.addView(Brief.text(c, Numerology.advice(d), 15, Brief.TEXT, false));
        box.addView(tip);
    }

    // ---------- Chart tab ----------

    static void chart(Ui ui, LinearLayout box, Today t) {
        Context c = ui.a;
        box.removeAllViews();
        if (!t.ready) { box.addView(none(ui)); return; }
        LinearLayout core = Brief.card(c);
        core.addView(head(c, "Life path", "your whole birth date"));
        core.addView(number(ui, "", t.lifePath, GOLD, 22));
        core.addView(Brief.text(c, NumerologyText.LONG[t.lifePath], 13, Brief.DIM, false));
        core.addView(head(c, "Birthday number", "the day you were born"));
        core.addView(number(ui, "", t.birthdayNumber, Brief.LILAC, 18));
        core.addView(Brief.text(c, NumerologyText.LONG[t.birthdayNumber], 13, Brief.DIM, false));
        box.addView(core);
        TextView how = Brief.text(c, "Pythagorean numerology. Personal year = birth month + birth day + this year's "
                + "digits, reduced to one digit; personal month adds the month, personal day adds the date. "
                + (t.s.numFromBirthday ? "Your personal year starts on your birthday (Settings)."
                : "Your personal year starts on Jan 1 (Settings can start it on your birthday)."), 12, Brief.FAINT, false);
        how.setPadding(0, Brief.dp(c, 8), 0, 0);
        box.addView(how);
    }

    // ---------- Upcoming tab ----------

    static void upcoming(Ui ui, LinearLayout box, Settings s) {
        Context c = ui.a;
        box.removeAllViews();
        if (!s.hasBirth()) { box.addView(none(ui)); return; }
        LocalDate today = date(System.currentTimeMillis());
        DateTimeFormatter f = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault());
        LinearLayout next = Brief.card(c);
        next.addView(head(c, "Next changes", null));
        LocalDate month = today.withDayOfMonth(1).plusMonths(1);
        Numerology.Day m = dayOf(s, month);
        next.addView(Brief.text(c, f.format(month) + " · personal month " + m.personalMonth + " · "
                + Numerology.keyword(m.personalMonth), 14, Brief.TEXT, false));
        LocalDate year = today.plusDays(1);
        for (int i = 0; i < 370 && !dayOf(s, year).newYear; i++) year = year.plusDays(1);
        Numerology.Day y = dayOf(s, year);
        next.addView(Brief.text(c, f.format(year) + " · personal year " + y.personalYear + " · "
                + Numerology.keyword(y.personalYear), 14, GOLD, true));
        box.addView(next);
        TextView h = Brief.label(c, "Your next two weeks");
        h.setPadding(0, Brief.dp(c, 12), 0, Brief.dp(c, 4));
        box.addView(h);
        for (int i = 0; i < 14; i++) {
            LocalDate d = today.plusDays(i);
            Numerology.Day x = dayOf(s, d);
            LinearLayout r = Brief.row(c);
            r.setPadding(0, Brief.dp(c, 6), 0, Brief.dp(c, 6));
            r.addView(Brief.text(c, i == 0 ? "Today" : f.format(d), 13, Brief.DIM, false),
                    new LinearLayout.LayoutParams(Brief.dp(c, 96), LinearLayout.LayoutParams.WRAP_CONTENT));
            String strip = Numerology.cycleStrip(x);
            r.addView(Brief.text(c, x.personalDay + " · " + Numerology.keyword(x.personalDay)
                    + (strip != null ? "  ✦ " + (x.newYear ? "new year " + x.personalYear : "new month " + x.personalMonth) : ""),
                    14, strip != null ? GOLD : Brief.TEXT, strip != null), Brief.weight1());
            final int n = x.personalDay;
            r.setOnClickListener(v -> WidgetTerms.show(ui.a, "num:" + n));
            box.addView(r);
        }
    }
}
