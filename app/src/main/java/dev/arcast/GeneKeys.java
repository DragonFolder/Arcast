package dev.arcast;

/**
 * Gene Keys mode (AidaKaze only). The keys are the 64 Human Design gates, so it reuses the HD engine:
 * today's Sun and Moon keys come from the sky's gates, and your profile (the four spheres of the
 * Activation Sequence) from your chart's Personality and Design Sun and Earth. The wording lives in
 * GeneKeysText. Plain Java, so the tests can check it.
 */
final class GeneKeys {
    private GeneKeys() {}

    static final int LIFES_WORK = 0, EVOLUTION = 1, RADIANCE = 2, PURPOSE = 3;

    /** Your four profile keys and their lines, in sphere order. */
    static final class Profile {
        final int[] key = new int[4], line = new int[4];

        /** The first sphere that holds this key, or -1. */
        int sphereOf(int k) {
            for (int i = 0; i < 4; i++) if (key[i] == k) return i;
            return -1;
        }
    }

    static Profile profile(HumanDesign.Chart c) {
        if (c == null) return null;
        Profile p = new Profile();
        p.key[LIFES_WORK] = c.pGate[HumanDesign.SUN];
        p.line[LIFES_WORK] = c.pLine[HumanDesign.SUN];
        p.key[EVOLUTION] = c.pGate[HumanDesign.EARTH];
        p.line[EVOLUTION] = c.pLine[HumanDesign.EARTH];
        p.key[RADIANCE] = c.dGate[HumanDesign.SUN];
        p.line[RADIANCE] = c.dLine[HumanDesign.SUN];
        p.key[PURPOSE] = c.dGate[HumanDesign.EARTH];
        p.line[PURPOSE] = c.dLine[HumanDesign.EARTH];
        return p;
    }

    static String shadow(int k) { return GeneKeysText.SHADOW[k]; }
    static String gift(int k) { return GeneKeysText.GIFT[k]; }
    static String siddhi(int k) { return GeneKeysText.SIDDHI[k]; }

    /** "Key 10.6" */
    static String keyLine(int k, int line) { return "Key " + k + (line > 0 ? "." + line : ""); }

    private static String low(String s) { return s.toLowerCase(java.util.Locale.ROOT); }

    /**
     * The widget's advice: notice today's shadow, lean into its gift; then the Sun on one of your
     * spheres, or else the Moon's gift as the day's mood.
     */
    static String advice(int sunKey, int moonKey, Profile p) {
        String first = "Catch yourself in " + low(shadow(sunKey)) + " and lean into " + low(gift(sunKey)) + ".";
        int sphere = p == null ? -1 : p.sphereOf(sunKey);
        if (sphere >= 0) return first + " The Sun is on your " + GeneKeysText.SPHERES[sphere] + " key this week.";
        if (moonKey >= 1 && moonKey <= 64) return first + " Today's mood leans toward " + low(gift(moonKey)) + ".";
        return first;
    }

    /** The explainer cards for Gene Keys terms (called by Plain.explain), or null. */
    static Plain.Card explain(String kind, int n) {
        switch (kind) {
            case "gkkey":
                if (n < 1 || n > 64) return null;
                return new Plain.Card("Key " + n + " · " + gift(n),
                        "Shadow " + shadow(n) + ", gift " + gift(n) + ", siddhi " + siddhi(n) + ".",
                        GeneKeysText.SPECTRUM);
            case "gksphere":
                if (n < 0 || n > 3) return null;
                return new Plain.Card(GeneKeysText.SPHERES[n], GeneKeysText.SPHERE_LINE[n],
                        "It's the key of " + GeneKeysText.SPHERE_FROM[n] + ", from your birth chart.");
            case "gkline":
                if (n < 1 || n > 6) return null;
                return new Plain.Card("Line " + n + " · " + HumanDesign.PROFILE_LINES[n],
                        "Each key has six lines; the line colors how the key plays out.",
                        "The Sun stays about a day on each line of its key.");
            case "gkmoon":
                return new Plain.Card("The Moon's key", "The Moon changes key about every 10 hours.",
                        "It's the day's mood: lighter than the Sun's key, which sets the week.");
            default:
                return null;
        }
    }
}
