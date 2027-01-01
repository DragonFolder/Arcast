package dev.arcast;

import java.time.LocalDate;

/**
 * Numerology mode (0.52), Pythagorean. Personal year = birth month + birth day + the current year's digit
 * sum, reduced; personal month = personal year + month; personal day = personal month + day. Personal
 * numbers reduce to 1–9; the universal day and year keep the master numbers 11 and 22. The personal year
 * starts on Jan 1, or on your birthday with that setting. Plain Java, so the tests can check it.
 */
final class Numerology {
    private Numerology() {}

    static int digits(int n) {
        n = Math.abs(n);
        int s = 0;
        while (n > 0) { s += n % 10; n /= 10; }
        return s;
    }

    /** Reduced to one digit. */
    static int reduce(int n) {
        while (n > 9) n = digits(n);
        return n;
    }

    /** Reduced, keeping 11 and 22. */
    static int reduceMaster(int n) {
        while (n > 9 && n != 11 && n != 22) n = digits(n);
        return n;
    }

    /** Everything the widget, tabs and alerts show for one day. */
    static final class Day {
        LocalDate date;
        int personalYear, personalMonth, personalDay, universalDay, universalYear;
        /** The personal year's number started today, or the personal month's (cycle changes). */
        boolean newYear, newMonth;
        /** The year the personal year counts from (the previous one before your birthday, with that setting). */
        int yearFrom;
    }

    /** The personal year for a date: from Jan 1, or from the birthday when fromBirthday. */
    static int yearFrom(LocalDate d, int birthMonth, int birthDay, boolean fromBirthday) {
        if (!fromBirthday) return d.getYear();
        LocalDate bd = birthday(d.getYear(), birthMonth, birthDay);
        return d.isBefore(bd) ? d.getYear() - 1 : d.getYear();
    }

    /** This year's birthday (Feb 29 falls on Feb 28 in other years). */
    static LocalDate birthday(int year, int month, int day) {
        if (month == 2 && day == 29 && !java.time.Year.isLeap(year)) return LocalDate.of(year, 2, 28);
        return LocalDate.of(year, month, day);
    }

    static Day at(LocalDate d, int birthMonth, int birthDay, boolean fromBirthday) {
        Day x = new Day();
        x.date = d;
        x.yearFrom = yearFrom(d, birthMonth, birthDay, fromBirthday);
        x.personalYear = reduce(birthMonth + birthDay + digits(x.yearFrom));
        x.personalMonth = reduce(x.personalYear + d.getMonthValue());
        x.personalDay = reduce(x.personalMonth + d.getDayOfMonth());
        x.universalYear = reduceMaster(digits(d.getYear()));
        x.universalDay = reduceMaster(d.getMonthValue() + d.getDayOfMonth() + digits(d.getYear()));
        LocalDate y = d.minusDays(1);
        int pyBefore = reduce(birthMonth + birthDay + digits(yearFrom(y, birthMonth, birthDay, fromBirthday)));
        x.newYear = yearFrom(y, birthMonth, birthDay, fromBirthday) != x.yearFrom;
        x.newMonth = d.getDayOfMonth() == 1 || pyBefore != x.personalYear;
        return x;
    }

    /** Life path: the whole birth date reduced (month, day and year each first), keeping 11 and 22. */
    static int lifePath(int year, int month, int day) {
        return reduceMaster(reduceMaster(month) + reduceMaster(day) + reduceMaster(digits(year)));
    }

    /** The birthday number: the day of birth reduced, keeping 11 and 22. */
    static int birthdayNumber(int day) { return reduceMaster(day); }

    static String keyword(int n) { return NumerologyText.KEYWORD[n]; }
    static String meaning(int n) { return NumerologyText.MEANING[n]; }

    /** The widget's advice: the personal year's theme, then what to do with today. */
    static String advice(Day x) {
        return NumerologyText.YEAR_TIP[x.personalYear] + " " + NumerologyText.DAY_TIP[x.personalDay];
    }

    /** The gold strip: a cycle that changes today, or null. */
    static String cycleStrip(Day x) {
        if (x.newYear) return "New personal year " + x.personalYear + " starts today";
        if (x.newMonth) return "New personal month " + x.personalMonth + " starts today";
        return null;
    }

    /** The explainer cards (called by Plain.explain), or null. */
    static Plain.Card explain(String kind, int n) {
        switch (kind) {
            case "num":
                if (n < 1 || n > 22 || NumerologyText.KEYWORD[n] == null) return null;
                return new Plain.Card(n + " · " + keyword(n), NumerologyText.LONG[n],
                        "In numerology each number from 1 to 9 has a theme; 11 and 22 are master numbers.");
            case "numpd":
                return new Plain.Card("Personal day", "Your personal month plus today's date, reduced to one digit.",
                        "It's today's theme for you, and changes every day.");
            case "numpm":
                return new Plain.Card("Personal month", "Your personal year plus the month's number, reduced.",
                        "It's this month's theme for you, and changes on the 1st.");
            case "numpy":
                return new Plain.Card("Personal year", "Your birth month and day plus this year's digits, reduced.",
                        "It's your theme for the year: the nine years run as a cycle from 1 to 9.");
            case "numud":
                return new Plain.Card("Universal day", "Today's full date added up: the same for everyone.",
                        "It's the day's general mood, beneath your own personal day.");
            case "numuy":
                return new Plain.Card("Universal year", "This year's digits added up: the same for everyone.",
                        "2027 adds to 11, a master number, kept as 11.");
            case "numlp":
                return new Plain.Card("Life path", "Your whole birth date added up: your main number in numerology.",
                        "It describes the road you walk over your whole life.");
            default:
                return null;
        }
    }
}
