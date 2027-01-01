package dev.arcast;

import java.time.LocalDate;

/**
 * Destiny Matrix mode (AidaKaze only), by the common Ladini-style calculation from the birth date. Every
 * number is reduced to 1–22 by adding its digits while it's over 22.
 *   A (left, Personality) = the day; B (top, Soul) = the month; C (right, Material) = the year's digits;
 *   D (bottom, Karmic tail) = A+B+C; E (center, Comfort zone) = A+B+C+D.
 *   Corners: F = A+B (top-left), G = B+C, H = C+D, I = D+A.
 *   Sky = B+D, Earth = A+C, Personal purpose = Sky+Earth; Male line = F+H, Female line = G+I,
 *   Social purpose = Male+Female; Spiritual purpose = Personal+Social.
 * The age line runs round the outer points every 10 years from A at birth (A 0, F 10, B 20, G 30, C 40,
 * H 50, D 60, I 70), each stretch split into eight slices of 1¼ years by adding neighbours.
 * Today's arcana = day + month + the year's digits, reduced. Plain Java, so the tests can check it.
 */
final class DestinyMatrix {
    private DestinyMatrix() {}

    static int digits(int n) {
        n = Math.abs(n);
        int s = 0;
        while (n > 0) { s += n % 10; n /= 10; }
        return s;
    }

    static int r(int n) {
        while (n > 22) n = digits(n);
        return n == 0 ? 22 : n;
    }

    static final class Matrix {
        int a, b, c, d, e, f, g, h, i, sky, earth, personal, male, female, social, spiritual;

        /** The outer ring in age order: A, F, B, G, C, H, D, I. */
        int[] ring() { return new int[]{a, f, b, g, c, h, d, i}; }
    }

    static Matrix of(int year, int month, int day) {
        Matrix m = new Matrix();
        m.a = r(day);
        m.b = r(month);
        m.c = r(digits(year));
        m.d = r(m.a + m.b + m.c);
        m.e = r(m.a + m.b + m.c + m.d);
        m.f = r(m.a + m.b);
        m.g = r(m.b + m.c);
        m.h = r(m.c + m.d);
        m.i = r(m.d + m.a);
        m.sky = r(m.b + m.d);
        m.earth = r(m.a + m.c);
        m.personal = r(m.sky + m.earth);
        m.male = r(m.f + m.h);
        m.female = r(m.g + m.i);
        m.social = r(m.male + m.female);
        m.spiritual = r(m.personal + m.social);
        return m;
    }

    /** The arcana on the age line for an age in years (fractions count). */
    static int yearArcana(Matrix m, double age) {
        if (age < 0) age = 0;
        int[] p = m.ring();
        int seg = (int) Math.floor(age / 10);
        int k = Math.floorMod(seg, 8);
        int from = p[k], to = p[(k + 1) % 8];
        int slot = (int) Math.min(7, Math.floor((age - seg * 10) / 1.25));
        int[] s = new int[9];
        s[0] = from;
        s[8] = to;
        s[4] = r(s[0] + s[8]);
        s[2] = r(s[0] + s[4]);
        s[6] = r(s[4] + s[8]);
        s[1] = r(s[0] + s[2]);
        s[3] = r(s[2] + s[4]);
        s[5] = r(s[4] + s[6]);
        s[7] = r(s[6] + s[8]);
        return s[slot];
    }

    /** Your age in years on a date, with the fraction since your last birthday. */
    static double age(LocalDate birth, LocalDate on) {
        int years = on.getYear() - birth.getYear();
        LocalDate last = Numerology.birthday(on.getYear(), birth.getMonthValue(), birth.getDayOfMonth());
        if (on.isBefore(last)) {
            years--;
            last = Numerology.birthday(on.getYear() - 1, birth.getMonthValue(), birth.getDayOfMonth());
        }
        LocalDate next = Numerology.birthday(last.getYear() + 1, birth.getMonthValue(), birth.getDayOfMonth());
        double span = java.time.temporal.ChronoUnit.DAYS.between(last, next);
        return years + java.time.temporal.ChronoUnit.DAYS.between(last, on) / span;
    }

    static int today(LocalDate d) { return r(d.getDayOfMonth() + d.getMonthValue() + digits(d.getYear())); }

    /** The watched points in DestinyText.POINT order: Personality, Soul, Material, Karmic tail, Comfort zone, Year. */
    static int[] points(Matrix m, int yearArcana) { return new int[]{m.a, m.b, m.c, m.d, m.e, yearArcana}; }

    /** The first watched point that today's arcana lands on, or -1. */
    static int hit(int today, int[] points) {
        for (int i = 0; i < points.length; i++) if (points[i] == today) return i;
        return -1;
    }

    static String card(int n) { return DestinyText.ROMAN[n] + " " + DestinyText.NAME[n]; }

    /** The explainer cards (called by Plain.explain), or null. */
    static Plain.Card explain(String kind, int n) {
        switch (kind) {
            case "arc":
                if (n < 1 || n > 22) return null;
                return new Plain.Card(card(n) + " · " + n, DestinyText.LONG[n],
                        "Each point of the Destiny Matrix is one of the 22 major arcana.");
            case "dmpoint":
                if (n < 0 || n >= DestinyText.POINT.length) return null;
                return new Plain.Card(DestinyText.POINT[n], DestinyText.POINT_LINE[n],
                        "It comes from " + DestinyText.POINT_FROM[n] + ".");
            case "dmtoday":
                return new Plain.Card("Today's arcana", "Today's date added up (day + month + the year's digits) "
                        + "and reduced to 1–22.", "When it matches one of your points, that part of you is in focus today.");
            default:
                return null;
        }
    }
}
