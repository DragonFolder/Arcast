package dev.arcast;

/**
 * Dispositors by traditional rulership (the seven visible planets): the planet that rules the sign
 * another planet stands in "disposes" it. When following those rulers from every planet ends at one
 * planet in its own sign, that planet is the chart's final dispositor. Pure Java, so it can be tested.
 */
final class Dispositor {
    private Dispositor() {}

    /** Traditional ruler of each sign, Aries first. */
    static final int[] RULER = {Ephemeris.MARS, Ephemeris.VENUS, Ephemeris.MERCURY, Ephemeris.MOON, Ephemeris.SUN,
            Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS, Ephemeris.JUPITER, Ephemeris.SATURN,
            Ephemeris.SATURN, Ephemeris.JUPITER};

    /** Plain words for each house, for "in your 10th (career)". */
    static final String[] HOUSE_WORDS = {"", "self", "money", "communication", "home", "creativity", "work and health",
            "partners", "shared resources", "beliefs and travel", "career", "friends", "rest and the hidden"};

    static int ruler(double lon) {
        return RULER[(int) Math.floor((((lon % 360) + 360) % 360) / 30)];
    }

    /**
     * The single final dispositor of a chart (Sun to Saturn), or -1 when there isn't one: when two
     * planets are in their own signs, or a chain ends in a loop of mutual reception instead.
     * lons are indexed by Ephemeris body; NaN entries make the answer -1.
     */
    static int finalOf(double[] lons) {
        if (lons == null || lons.length <= Ephemeris.SATURN) return -1;
        int found = -1;
        for (int p = Ephemeris.SUN; p <= Ephemeris.SATURN; p++) {
            if (Double.isNaN(lons[p])) return -1;
            int q = p;
            for (int step = 0; step < 8; step++) {
                int r = ruler(lons[q]);
                if (r == q) break;
                q = r;
            }
            if (ruler(lons[q]) != q) return -1;          // a loop, not a planet in its own sign
            if (found < 0) found = q;
            else if (found != q) return -1;              // more than one end point
        }
        return found;
    }

    private static long cachedBirth = Long.MIN_VALUE;
    private static int cached = -1;

    /** The natal final dispositor (tropical), cached per birth time; -1 for none. */
    static synchronized int finalAt(long birthUtc) {
        if (birthUtc != cachedBirth) {
            cachedBirth = birthUtc;
            try {
                cached = finalOf(Ephemeris.positions(birthUtc));   // tropical, Sun first
            } catch (RuntimeException e) {
                cached = -1;
            }
        }
        return cached;
    }

    // ---------- annual profections ----------

    /** One year of an annual profection: the house and sign the Ascendant moves to (one a year), and its ruler. */
    static final class Profection {
        int age, house, sign, lord;

        /** "Year of ♄ · 7th house". */
        String line() { return "Year of " + Ephemeris.GLYPHS[lord] + " · " + Ephemeris.ordinal(house) + " house"; }
    }

    /**
     * The profected year on a local date: each birthday the Ascendant's sign moves on one sign (whole
     * signs), so age 0 is the 1st house, 6 the 7th, 12 the 1st again. The year's lord is that sign's
     * traditional ruler. ascLon is the natal Ascendant's longitude.
     */
    static Profection profection(java.time.LocalDate birth, java.time.LocalDate today, double ascLon) {
        Profection p = new Profection();
        p.age = Math.max(0, java.time.Period.between(birth, today).getYears());
        p.house = p.age % 12 + 1;
        int asc = (int) Math.floor((((ascLon % 360) + 360) % 360) / 30);
        p.sign = (asc + p.age) % 12;
        p.lord = RULER[p.sign];
        return p;
    }
}
