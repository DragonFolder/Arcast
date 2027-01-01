package dev.arcast;

/**
 * All of the numerology wording (0.52), in one place so it can be swapped. Pythagorean numerology:
 * index 1–9, plus 11 and 22 (the master numbers kept for the universal day and year); other indexes unused.
 */
final class NumerologyText {
    private NumerologyText() {}

    static final String[] KEYWORD = new String[23], MEANING = new String[23], DAY_TIP = new String[23],
            YEAR_TIP = new String[23], LONG = new String[23];

    private static void put(int n, String keyword, String meaning, String dayTip, String yearTip, String longer) {
        KEYWORD[n] = keyword;
        MEANING[n] = meaning;
        DAY_TIP[n] = dayTip;
        YEAR_TIP[n] = yearTip;
        LONG[n] = longer;
    }

    static {
        put(1, "Beginnings", "Start, lead, go first", "Take the first step today.",
                "Start the project you keep putting off.",
                "A fresh start: new plans, independence and doing things your own way.");
        put(2, "Patience", "Listen, pair up, wait a little", "Listen more than you talk today.",
                "Build on what you started, with patience and good partners.",
                "Slow growth: partnership, tact and letting things ripen.");
        put(3, "Expression", "Talk, share, make something", "Tell one person about it today.",
                "Share your work and say yes to people.",
                "Self-expression: creativity, friends, fun and being seen.");
        put(4, "Foundation", "Plan, work, put things in order", "Get one task fully done today.",
                "Put in the steady work and set up good habits.",
                "Hard work: structure, routines, health and building something that lasts.");
        put(5, "Change", "Move, try, say yes to new things", "Try something new today.",
                "Leave room for change, travel and surprises.",
                "Freedom: change, travel, variety and the unexpected.");
        put(6, "Care", "Home, family, helping", "Do something kind for someone close today.",
                "Look after home and the people close to you.",
                "Responsibility: home, family, love and service.");
        put(7, "Reflection", "Think, study, rest", "Take quiet time to think today.",
                "Slow down and study what really matters to you.",
                "Inner work: study, rest, faith and time alone.");
        put(8, "Results", "Money, power, decisions", "Handle money or a big decision today.",
                "Go after results and ask for what you're worth.",
                "Achievement: money, career, authority and reward for past work.");
        put(9, "Completion", "Finish, let go, give back", "Clear out one thing today.",
                "Finish what's open and let go of what's done.",
                "Endings: finishing, forgiving, giving back and making room.");
        put(11, "Intuition", "Insight, inspiration, nerves", "Trust your first hunch today.",
                "Follow your intuition, and rest your nerves.",
                "A master number: sharp intuition and inspiration, with nerves to match.");
        put(22, "Master builder", "Big plans made real", "Work on something bigger than today.",
                "Turn a big vision into something practical.",
                "A master number: large practical plans, if the pressure doesn't win.");
    }
}
