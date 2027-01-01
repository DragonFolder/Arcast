package dev.arcast;

/**
 * Words for people who only dabble in a system (0.51): the plain labels ("Earned money" for Direct
 * Wealth), the two-line explainer behind each term a widget shows (opened by tapping its row), and
 * the one-line advice at the bottom of every widget. Plain Java, so the tests can check every line.
 */
final class Plain {
    private Plain() {}

    // ---------- plain labels ----------

    /** The Ten Gods in plain words, in Bazi.TEN_GODS order. */
    static final String[] TEN_GOD = {"Peers", "Rivals for money", "Creating", "Speaking out", "Windfalls",
            "Earned money", "Pressure", "Duty", "Unusual study", "Support"};

    /** The aspects in plain words, in TransitEngine.ASPECT_NAMES order (the Vedic ones all "looks at"). */
    static final String[] ASPECT = {"merging", "opening", "friction", "flowing", "tug-of-war",
            "nudge", "irritation", "strain", "adjusting",
            "looks at", "looks at", "looks at", "looks at", "looks at", "looks at", "looks at"};

    /** The nine taras in plain words, in Vedic.TARAS order. */
    static final String[] TARA = {"Your birth star", "Gains", "Obstacles", "Well-being", "Push-back",
            "Getting things done", "Hard day", "Friendly", "Very friendly"};

    /** One word per house for the Western headline's captions ("♊ 2H money"), index 1–12. */
    static final String[] HOUSE_WORD = {"", "self", "money", "talk", "home", "fun", "work", "partners",
            "shared", "travel", "career", "friends", "rest"};

    /** A Vedic house in plain words for the pills ("☽7 partners"), index 1–12. */
    static final String[] VEDIC_HOUSE_WORD = {"", "self", "family", "effort", "home", "ideas", "work", "partners",
            "hidden", "luck", "status", "gains", "rest"};

    /** "2nd lunar day", or the full or new Moon. */
    static String tithi(int t) {
        if (t == 15) return "Full Moon";
        if (t == 30) return "New Moon";
        int k = (t - 1) % 15 + 1;
        return Ephemeris.ordinal(k) + " lunar day";
    }

    // ---------- the explainers ----------

    /** A term's explainer: its title and two short lines. Null for a key it doesn't know. */
    static final class Card {
        final String title, line1, line2;

        Card(String title, String line1, String line2) {
            this.title = title;
            this.line1 = line1;
            this.line2 = line2;
        }
    }

    private static final String[] GOD_LINE = {
            "Same element as you, same polarity: teamwork, peers, feeling like yourself.",
            "Same element as you, other polarity: competition and shared costs.",
            "The element you produce, same polarity: ease, food and creative play.",
            "The element you produce, other polarity: sharp ideas and blunt words.",
            "The element you control, same polarity: deals, windfalls and side income.",
            "The element you control, other polarity: steady pay and careful spending.",
            "The element that controls you, same polarity: challenges that push you to act.",
            "The element that controls you, other polarity: duties, rules and recognition.",
            "The element that feeds you, same polarity: odd ideas, study and time alone.",
            "The element that feeds you, other polarity: help, learning and care."};

    private static final String[] ASPECT_LINE = {
            "Conjunction ☌: two points in the same place. Their energies merge and get louder.",
            "Sextile ⚹ (60°): an easy opening. It helps if you act on it.",
            "Square □ (90°): friction that pushes you to change something.",
            "Trine △ (120°): things flow easily, sometimes so easily you don't notice.",
            "Opposition ☍ (180°): a tug-of-war between two sides that need balance.",
            "Semi-sextile ⚺ (30°): a small nudge between neighbors.",
            "Semi-square ∠ (45°): mild irritation that asks for a small fix.",
            "Sesquiquadrate ⚼ (135°): strain that builds until you adjust.",
            "Quincunx ⚻ (150°): two things that don't fit. Adjust rather than force."};

    private static final String[] TYPE_LINE = {
            "Steady energy for work you love. Wait for something to respond to, then follow your gut.",
            "Fast, many-sided energy. Respond first, then tell people before you act.",
            "You start things. Tell the people affected before you act, to avoid push-back.",
            "You guide others. Wait to be invited before you give advice.",
            "You mirror your surroundings. Wait a full Moon cycle before big decisions."};

    private static final String[] TARA_LINE = {
            "Janma is your birth star: a sensitive, personal day.",
            "Sampat brings gains: good for money matters.",
            "Vipat brings obstacles: keep plans simple.",
            "Kshema brings well-being: a steady, easy day.",
            "Pratyari brings push-back: expect resistance.",
            "Sadhaka helps you achieve: good for getting things done.",
            "Vadha is the hardest tara: avoid big starts.",
            "Mitra is friendly: good for people and help.",
            "Parama Mitra is very friendly: one of the best days."};

    static Card explain(String key) {
        if (key == null) return null;
        String[] k = key.split(":", 2);
        int n = -1;
        if (k.length > 1) {
            try { n = Integer.parseInt(k[1]); } catch (NumberFormatException e) { n = -1; }
        }
        switch (k[0]) {
            case "god":
                if (n < 0 || n >= 10) return null;
                return new Card(Bazi.TEN_GODS[n] + " · " + TEN_GOD[n], GOD_LINE[n],
                        "A Ten God compares a pillar's stem with your Day Master, the stem of your birth day.");
            case "officer":
                if (n < 0 || n >= 12) return null;
                return new Card(Bazi.OFFICER_EN[n] + " day",
                        "Good for " + Bazi.OFFICER_GOOD[n] + ", poor for " + Bazi.OFFICER_AVOID[n] + ".",
                        "The Tong Shu almanac gives each day one of 12 officers, counted from the month.");
            case "dm":
                return new Card("Day Master", "The stem of your birth day. It stands for you in BaZi.",
                        "Every Ten God on the widgets is read against it.");
            case "term":
                return new Card("Solar term", "BaZi months start when the Sun reaches these points, not on the 1st.",
                        "The month's pillar changes at the next term.");
            case "luck":
                return new Card("Luck pillar", "A ten-year pillar that colors that stretch of your life.",
                        "Its Ten God says what the decade may bring.");
            case "clash":
                return new Card("Clash", "Today's branch is opposite one of your own branches.",
                        "It may bring changes, friction or a busy, unsettled day. It passes with the day.");
            case "combine":
                return new Card("Combination", "Today's branch pairs up with one of your own branches.",
                        "The day may feel smoother, with people and plans coming together.");
            case "stemcombine":
                return new Card("Stem combines your Day Master", "Today's stem pairs up with the stem that stands for you.",
                        "People and offers may pull you in. Some find it easy to get swept along.");
            case "stemclash":
                return new Card("Stem clashes your Day Master", "Today's stem attacks the stem that stands for you.",
                        "Expect pressure or push-back aimed at you. It passes with the day.");
            case "aspect":
                if (n < 0 || n >= TransitEngine.ASPECT_NAMES.length) return null;
                if (n >= ASPECT_LINE.length) {
                    return new Card("Graha drishti · " + TransitEngine.ASPECT_NAMES[n],
                            "A Vedic aspect: a planet looks at the sign it counts to, and what it looks at feels it.",
                            "Counted forward from the planet, one way.");
                }
                return new Card(cap(TransitEngine.ASPECT_NAMES[n]) + " · " + ASPECT[n], ASPECT_LINE[n],
                        "An aspect is the angle between a planet in the sky and a point in your chart.");
            case "phour":
                return new Card("Planetary hour", "Each hour from sunrise is ruled by one planet in turn.",
                        "It colors that hour: the Sun for being seen, Venus for people, Saturn for slow work.");
            case "busiest":
                return new Card("Busiest point", "The point in your chart with the most transits on it now.",
                        "That part of your life may feel the most active.");
            case "profection":
                return new Card("Profection", "Each year of life lights up one house in turn, starting from your 1st.",
                        "That house's ruler is the planet to watch this year.");
            case "type":
                if (n < 0 || n >= TYPE_LINE.length) return null;
                return new Card(HumanDesign.TYPES[n], TYPE_LINE[n],
                        "Your Type is your energy pattern in Human Design; your strategy is how to use it.");
            case "channel": {
                if (n < 0 || n >= HumanDesign.CHANNELS.length) return null;
                int a = HumanDesign.CHANNELS[n][0], b = HumanDesign.CHANNELS[n][1];
                return new Card(HumanDesign.CHANNEL_NAMES[n] + " " + a + "–" + b,
                        "A channel joins two gates. With both lit, it links your " + center(a) + " and "
                                + center(b) + ".",
                        "Your gate plus today's sky can complete one for a while, and you may feel it strongly.");
            }
            case "sungate":
                if (n < 1 || n > 64) return null;
                return new Card("Gate " + n + " · " + HumanDesign.GATE_NAMES[n],
                        "The Sun's gate is the theme for about six days.",
                        "A gate is one of 64 themes, from the I Ching. The planet in it colors the time.");
            case "earthgate":
                if (n < 1 || n > 64) return null;
                return new Card("Gate " + n + " · " + HumanDesign.GATE_NAMES[n],
                        "The Earth's gate sits opposite the Sun's and grounds the week's theme.",
                        "A gate is one of 64 themes, from the I Ching. The planet in it colors the time.");
            case "moongate":
                if (n < 1 || n > 64) return null;
                return new Card("Gate " + n + " · " + HumanDesign.GATE_NAMES[n],
                        "The Moon's gate is the mood, and it changes about every 10 hours.",
                        "A gate is one of 64 themes, from the I Ching. The planet in it colors the time.");
            case "wadvice": {   // the Western widget's advice, in full (0.53)
                int[] x = ints(k.length > 1 ? k[1] : "", 5);
                if (x == null) return null;
                return new Card("Today's advice", western(x[0], x[1], x[2], x[3], x[4]),
                        "It comes from the widget's main aspect and the houses it touches.");
            }
            case "hdadvice": {   // the HD Day widget's advice, in full (0.53): type × 100 + borrowed center + 1
                if (n < 0) return null;
                String full = hdDay(n / 100, n % 100 - 1, null);
                if (full == null) return null;
                return new Card("Today's advice", full, n % 100 > 0
                        ? "It comes from your type and the center today's sky fills in."
                        : "It comes from your type; nothing is borrowed today.");
            }
            case "hdborrow": {   // a borrowed center and who lends it (0.53): center × 100 + body
                int cen = n / 100, body = n % 100;
                if (n < 0 || cen >= HumanDesign.CENTERS.length || body >= HumanDesign.BODY_NAMES.length) return null;
                return new Card(HumanDesign.borrowedPill(cen), cap(HumanDesign.borrowedFeel(cen)) + ".",
                        "Today's " + HumanDesign.BODY_NAMES[body] + " (" + HumanDesign.BODY_GLYPHS[body]
                                + ") defines your open " + HumanDesign.CENTERS[cen]
                                + ", so you feel its energy from outside.");
            }
            case "center":
                if (n < 0 || n >= HumanDesign.CENTERS.length) return null;
                return new Card(HumanDesign.borrowedPill(n),
                        "Today's sky defines your open " + HumanDesign.CENTERS[n] + ", so you feel its energy from outside.",
                        cap(HumanDesign.borrowedFeel(n)) + ".");
            case "borrowed":
                return new Card("Borrowed centers", "Open centers in your chart that today's sky fills in.",
                        "What you feel there comes and goes with the planets.");
            case "dasha":
                return new Card("Dasha · chapter", "A planet's chapter in your life, timed from the Moon at your birth.",
                        "The first glyph rules the long chapter, the second the shorter sub-chapter inside it.");
            case "dashalord":
                return new Card("Leads your chapter", "This planet rules your current dasha (life chapter).",
                        "So its moves through the sky matter more to you than usual.");
            case "moonhouse":
                return new Card("☽ house", "Where this planet is, counted from your birth Moon's sign.",
                        "Green is a good house for it and pink a hard one; grey with ⊘ means another planet blocks it.");
            case "lagna":
                return new Card("Lagna house", "Where this planet is, counted from your Ascendant (Lagna).",
                        "Green is a good house for it, pink a hard one.");
            case "bindu":
                return new Card("Bindus", "Ashtakavarga points, out of 8, for this planet in this sign.",
                        "4 or more means support; fewer means a harder ride.");
            case "tithi": {
                if (n < 1 || n > 30) return null;
                String which = n == 15 ? "This is the Full Moon." : n == 30 ? "This is the New Moon."
                        : "This is the " + Ephemeris.ordinal((n - 1) % 15 + 1) + " day of the "
                        + (n < 15 ? "waxing" : "waning") + " Moon.";
                return new Card(Vedic.tithiName(n) + " · " + tithi(n),
                        "A tithi is a lunar day, one of 30 in a Moon cycle, set by the Sun–Moon angle.",
                        which + (Vedic.tithiAvoided(n) ? " It's avoided for new starts." : ""));
            }
            case "nak":
                if (n < 0 || n >= 27) return null;
                return new Card(Ephemeris.NAKSHATRAS[n] + " · Moon's star",
                        "A nakshatra is one of 27 slices of the sky; the Moon spends about a day in each.",
                        Ephemeris.NAKSHATRAS[n] + " is ruled by " + Vedic.name(Vedic.nakshatraLord(n))
                                + ", which colors the day's mood.");
            case "tara":
                if (n < 1 || n > 9) return null;
                return new Card(Vedic.TARAS[n - 1] + " · " + TARA[n - 1], TARA_LINE[n - 1],
                        "A tara is today's Moon star counted from your birth star, in nine kinds.");
            case "cb":
                if (n < 1 || n > 12) return null;
                return new Card("Chandra bala · Moon strength",
                        "Today's Moon is in the " + Ephemeris.ordinal(n) + " sign from your birth Moon: "
                                + (Vedic.chandraBalaGood(n) ? "a good place." : "a low place."),
                        "The 1st, 3rd, 6th, 7th, 10th and 11th count as good.");
            case "rahu":
                return new Card("Rahu Kaal", "A window of about 1.5 hours each day, counted poor for new starts.",
                        "Ongoing work is fine; just avoid beginnings then. Crossed out once it has passed.");
            case "chog":
                return new Card("Choghadiya", "The day and night are each split into eight parts.",
                        "Each part is good or poor for starting things.");
            case "hora":
                return new Card("Hora", "Each hour from sunrise is ruled by one planet in turn.",
                        "It colors that hour: the Sun for being seen, Venus for people, Saturn for slow work.");
            case "num": case "numpd": case "numpm": case "numpy": case "numud": case "numuy": case "numlp":
                return Numerology.explain(k[0], n);
            case "arc": case "dmpoint": case "dmtoday":
                return DestinyMatrix.explain(k[0], n);
            case "gkkey": case "gksphere": case "gkline": case "gkmoon":
                return GeneKeys.explain(k[0], n);
            default:
                return null;
        }
    }

    private static String center(int gate) {
        int c = HumanDesign.CENTER_OF[gate];
        return c >= 0 ? HumanDesign.CENTERS[c] : "centers";
    }

    /** "3,4,2,12,6" as count ints, or null. */
    static int[] ints(String s, int count) {
        String[] p = s.split(",");
        if (p.length != count) return null;
        int[] out = new int[count];
        try {
            for (int i = 0; i < count; i++) out[i] = Integer.parseInt(p[i].trim());
        } catch (NumberFormatException e) {
            return null;
        }
        return out;
    }

    static String cap(String s) { return s == null || s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    // ---------- advice: one plain sentence or two, from what the widget already shows ----------

    private static final String[] DAY_GOD_TIP = {
            "Team up with a peer.",
            "Watch shared costs.",
            "Make something you enjoy.",
            "Share your ideas, but soften your words.",
            "Follow up on a deal or side gig.",
            "Chase money owed to you.",
            "Take on one hard task head-on.",
            "Keep your promises and follow the rules.",
            "Study something unusual, on your own.",
            "Ask for help, or learn from someone."};

    /** The second sentence: what the Tong Shu says to skip (or, on an Open day, what it favors). */
    private static final String[] OFFICER_TIP = {
            "Hold off on digging or building work.",
            "Skip big celebrations.",
            "Steer clear of disputes.",
            "Save big launches for another day.",
            "Stay put if you can.",
            "Put off moving house.",
            "Don't start anything new.",
            "Skip risky moves.",
            "Steer clear of disputes.",
            "Say no to loans, even to friends.",
            "A good day to open something.",
            "Save money and don't open anything new."};

    /** BaZi Day. god: today's Ten God (-1 without a chart); officer: the Tong Shu day officer. */
    static String baziDay(int god, int officer, boolean branchClash, boolean stemClash) {
        String second = branchClash ? "Expect friction, and leave room in your plans."
                : stemClash ? "Expect push-back, and stay calm." : OFFICER_TIP[officer];
        if (god < 0) return "Good for " + Bazi.OFFICER_GOOD[officer] + ". " + OFFICER_TIP[officer];
        return DAY_GOD_TIP[god] + " " + second;
    }

    private static final String[] MONTH_GOD_TIP = {
            "A month for working alongside peers.",
            "Guard your money; others may compete for it.",
            "Make and share your work.",
            "Good for new ideas. Mind how you say them.",
            "Look out for deals and side income.",
            "Steady work brings steady pay. Budget well.",
            "Expect pressure, and pick your battles.",
            "Focus on your duties; recognition can follow.",
            "Good for study and time alone.",
            "Lean on mentors and keep learning."};

    /** BaZi Season. god: the month's Ten God (-1 without a chart: no advice); untilTerm: "Minor Cold on Jan 5". */
    static String baziSeason(int god, boolean monthClash, boolean monthCombine, String untilTerm) {
        if (god < 0) return null;   // the widget already asks for a birth date
        String tip = MONTH_GOD_TIP[god];
        if (monthClash) return tip + " Expect restlessness until " + untilTerm + ".";
        if (monthCombine) return tip + " Plans come together more easily until " + untilTerm + ".";
        return tip;
    }

    /** HD Day: what your Type does with today, then what a borrowed center asks of you. */
    static String hdDay(int type, int borrowed, String moonEnds) {
        String first;
        switch (type) {
            case HumanDesign.GENERATOR: first = "Say yes only to what excites you."; break;
            case HumanDesign.MANIFESTING_GENERATOR: first = "Jump on what lights you up, and tell people first."; break;
            case HumanDesign.MANIFESTOR:
                first = moonEnds == null || moonEnds.isEmpty() ? "Start something small, and tell people first."
                        : "Start something small before " + moonEnds + ", and tell people first.";
                break;
            case HumanDesign.PROJECTOR: first = "Wait to be asked before giving advice."; break;
            case HumanDesign.REFLECTOR: first = "Take your time, and sleep on big decisions."; break;
            default: return null;   // the widget already asks for a birth date
        }
        String second;
        switch (borrowed) {
            case HumanDesign.SOLAR: second = "Wait out moods before you decide."; break;
            case HumanDesign.SACRAL: second = "Stop before you're tired."; break;
            case HumanDesign.SPLEEN: second = "Note hunches, but don't act from fear."; break;
            case HumanDesign.HEART: second = "Don't promise things just to prove yourself."; break;
            case HumanDesign.ROOT: second = "Pressure isn't urgency, so pace yourself."; break;
            case HumanDesign.G: second = "Try a new direction lightly."; break;
            case HumanDesign.THROAT: second = "Speak up, but don't force it."; break;
            case HumanDesign.AJNA: second = "Don't lock in opinions too fast."; break;
            case HumanDesign.HEAD: second = "Let questions stay open."; break;
            default: second = "You're on your own energy today."; break;
        }
        return first + " " + second;
    }

    /** What a center lends while a channel lights it, as in "Months of extra drive". */
    private static String gift(int center) {
        switch (center) {
            case HumanDesign.SACRAL: return "extra drive";
            case HumanDesign.HEART: return "extra willpower";
            case HumanDesign.ROOT: return "push to finish things";
            case HumanDesign.SOLAR: return "stronger feelings";
            case HumanDesign.SPLEEN: return "sharper instincts";
            case HumanDesign.G: return "clearer direction";
            case HumanDesign.THROAT: return "easier words";
            case HumanDesign.AJNA: return "clearer thinking";
            default: return "fresh ideas";
        }
    }

    /** Motors first, then the rest, for which of a channel's two centers names its gift. */
    private static final int[] GIFT_ORDER = {HumanDesign.SACRAL, HumanDesign.HEART, HumanDesign.ROOT, HumanDesign.SOLAR,
            HumanDesign.SPLEEN, HumanDesign.G, HumanDesign.THROAT, HumanDesign.AJNA, HumanDesign.HEAD};

    /** "Months", "Weeks", "Days", "A day", "A few hours" for how long a channel stays lit (ms; 0 = unknown). */
    static String howLong(long ms) {
        long h = 3_600_000L;
        if (ms <= 0) return "A stretch";
        if (ms < 20 * h) return "A few hours";
        if (ms < 36 * h) return "A day";
        if (ms < 14 * 24 * h) return "Days";
        if (ms < 60 * 24 * h) return "Weeks";
        return "Months";
    }

    /** HD Sky: how long the headline channel lasts and what it lends, then a word for your Type. */
    static String hdSky(int type, int channel, long lastsMs) {
        if (type < 0) return null;   // the widget already asks for a birth date
        if (channel < 0) return "No sky channels for you today. Go at your own pace.";
        int a = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[channel][0]];
        int b = HumanDesign.CENTER_OF[HumanDesign.CHANNELS[channel][1]];
        int pick = HumanDesign.HEAD;
        for (int c : GIFT_ORDER) if (c == a || c == b) { pick = c; break; }
        String first = howLong(lastsMs) + " of " + gift(pick) + ".";
        switch (type) {
            case HumanDesign.GENERATOR: return first + " Spend it on what you respond to.";
            case HumanDesign.MANIFESTING_GENERATOR: return first + " Use it, but tell people before you jump.";
            case HumanDesign.MANIFESTOR: return first + " Use it, but don't promise more than you can keep up.";
            case HumanDesign.PROJECTOR: return first + " Use it, and rest when you can.";
            default: return first + " Notice it without taking it on as yours.";
        }
    }

    /** What a transiting planet brings, as the sentence's subject. */
    private static String flavor(int body) {
        switch (body) {
            case Ephemeris.SUN: return "Attention";
            case Ephemeris.MOON: return "A mood";
            case Ephemeris.MERCURY: return "A conversation";
            case Ephemeris.VENUS: return "Kindness";
            case Ephemeris.MARS: return "A burst of energy";
            case Ephemeris.JUPITER: return "A lucky opening";
            case Ephemeris.SATURN: return "Slow, steady effort";
            case Ephemeris.URANUS: return "A sudden idea";
            case Ephemeris.NEPTUNE: return "A dreamy mood";
            case Ephemeris.PLUTO: return "A deep change";
            case Ephemeris.CHIRON: return "An old hurt";
            case Ephemeris.NODE: case Ephemeris.KETU: return "A turn in your path";
            default: return "Something new";
        }
    }

    private static String tip(int body) {
        switch (body) {
            case Ephemeris.SUN: return "Let yourself be seen.";
            case Ephemeris.MOON: return "Rest if you need to.";
            case Ephemeris.MERCURY: return "Think before you speak.";
            case Ephemeris.VENUS: return "Reach out to someone.";
            case Ephemeris.MARS: return "Use it, but don't rush.";
            case Ephemeris.JUPITER: return "Say yes to it.";
            case Ephemeris.SATURN: return "Take it one step at a time.";
            case Ephemeris.URANUS: return "Write it down.";
            case Ephemeris.NEPTUNE: return "Check the facts first.";
            case Ephemeris.PLUTO: return "Let go of what's done.";
            case Ephemeris.CHIRON: return "Be gentle with yourself.";
            default: return "Notice where it leads.";
        }
    }

    private static final String[] HOUSE_NOUN = {"", "yourself", "money or tools", "talks and errands",
            "home and family", "fun or romance", "daily work", "partners", "shared money", "travel or study",
            "your career", "friends and groups", "rest"};

    /** How a planet's subject joins the house it's in: "A sudden idea about money", "A lucky opening in money". */
    private static String joiner(int body) {
        switch (body) {
            case Ephemeris.URANUS: case Ephemeris.MERCURY: case Ephemeris.MOON: case Ephemeris.NEPTUNE: return "about";
            case Ephemeris.SUN: case Ephemeris.SATURN: return "on";
            case Ephemeris.MARS: return "for";
            case Ephemeris.VENUS: case Ephemeris.CHIRON: return "around";
            default: return "in";
        }
    }

    private static final String[] YOUR_HOUSE = {"", "how you come across", "your money", "your talks and errands",
            "your home life", "your fun and romance", "your daily work", "your partnerships", "shared money",
            "your travel or study", "your career", "your friendships", "your rest"};

    /** A natal point's part of life, when its house isn't known. */
    private static String yourPoint(int body) {
        switch (body) {
            case Ephemeris.SUN: return "your sense of self";
            case Ephemeris.MOON: return "your feelings";
            case Ephemeris.MERCURY: return "your thinking";
            case Ephemeris.VENUS: return "your relationships";
            case Ephemeris.MARS: return "your drive";
            case Ephemeris.JUPITER: return "your growth";
            case Ephemeris.SATURN: return "your commitments";
            case Ephemeris.ASC: return "how you come across";
            case Ephemeris.MC: return "your career";
            default: return "your plans";
        }
    }

    /**
     * Western, short enough for the widget (0.53, about 50 characters): "A dreamy mood may pull on your
     * thinking." The full advice, with the house it's in and the tip, is on the tap card ("wadvice").
     */
    static String westernShort(int transiting, int aspect, int natal, int houseB) {
        String area = houseB >= 1 && houseB <= 12 ? YOUR_HOUSE[houseB] : yourPoint(natal);
        int kind = aspect >= 0 && aspect < TransitEngine.ASPECT_KIND.length ? TransitEngine.ASPECT_KIND[aspect] : 0;
        String verb;
        switch (kind) {
            case 1: verb = " can ease "; break;
            case 2: verb = aspect == 4 ? " may pull on " : " may strain "; break;
            case 0: verb = " colors "; break;
            default: verb = " nudges "; break;
        }
        return flavor(transiting) + verb + area + ".";
    }

    /** The key for the Western advice's card. */
    static String westernKey(int transiting, int aspect, int natal, int houseA, int houseB) {
        return "wadvice:" + transiting + "," + aspect + "," + natal + "," + houseA + "," + houseB;
    }

    /**
     * HD Day, one sentence for the widget (0.53): what to watch in the borrowed center when there is
     * one, else your type's advice. Both sentences are on the tap card ("hdadvice").
     */
    static String hdDayShort(int type, int borrowed, String moonEnds) {
        String full = hdDay(type, borrowed, moonEnds);
        if (full == null) return null;
        if (borrowed < 0) {
            int cut = full.indexOf(". ");
            return cut > 0 ? full.substring(0, cut + 1) : full;
        }
        return full.substring(full.lastIndexOf(". ") + 2);
    }

    static String hdDayKey(int type, int borrowed) { return "hdadvice:" + (type * 100 + borrowed + 1); }

    /** Western: "A sudden idea about money or tools can help your daily work. Write it down." */
    static String western(int transiting, int aspect, int natal, int houseA, int houseB) {
        StringBuilder b = new StringBuilder(flavor(transiting));
        if (houseA >= 1 && houseA <= 12) b.append(' ').append(joiner(transiting)).append(' ').append(HOUSE_NOUN[houseA]);
        String area = houseB >= 1 && houseB <= 12 ? YOUR_HOUSE[houseB] : yourPoint(natal);
        int kind = aspect >= 0 && aspect < TransitEngine.ASPECT_KIND.length ? TransitEngine.ASPECT_KIND[aspect] : 0;
        switch (kind) {
            case 1: b.append(" can make ").append(area).append(" easier."); break;
            case 2: b.append(aspect == 4 ? " may pull against " : " may stir friction in ").append(area).append('.'); break;
            case 0: b.append(" puts ").append(area).append(" in focus."); break;
            default: b.append(" asks for small changes in ").append(area).append('.'); break;
        }
        return b.append(' ').append(tip(transiting)).toString();
    }

    /** Where Vedic gains come from in a house, for "Gains come through …". */
    private static final String[] VEDIC_SOURCE = {"", "your own efforts", "family and savings", "your courage",
            "home and comfort", "ideas and children", "hard work", "partners", "research", "teachers and luck",
            "your work and status", "people you know", "rest and far places"};

    private static String lordTip(int body) {
        switch (body) {
            case Ephemeris.SUN: return "Step up and lead.";
            case Ephemeris.MOON: return "Look after your feelings.";
            case Ephemeris.MARS: return "Act with courage.";
            case Ephemeris.MERCURY: return "Learn and talk it through.";
            case Ephemeris.JUPITER: return "Learn and share what you know.";
            case Ephemeris.VENUS: return "Enjoy and create.";
            case Ephemeris.SATURN: return "Be patient and keep at it.";
            case Ephemeris.NODE: return "Try something new.";
            case Ephemeris.KETU: return "Let go of what's done.";
            default: return "Keep going.";
        }
    }

    private static String and(String a, String b) {
        if (a == null) return b;
        if (b == null || b.equals(a)) return a;
        return a + " and " + b;
    }

    /**
     * Vedic Sky: from the headline planet's houses (from your Moon and from your Lagna; -1 when not
     * shown), whether each is good, and the lord of your dasha (-1 without one).
     */
    static String vedicSky(int moonHouse, boolean moonGood, int lagnaHouse, boolean lagnaGood, int dashaLord) {
        String good = null, weak = null;
        boolean reach = false;
        // Lagna first, as in "people you know and partners" (11th from the Lagna, 7th from the Moon)
        int[] houses = {lagnaHouse, moonHouse};
        boolean[] oks = {lagnaGood, moonGood};
        for (int i = 0; i < 2; i++) {
            int h = houses[i];
            if (h < 1 || h > 12) continue;
            if (oks[i]) good = and(good, VEDIC_SOURCE[h]);
            else weak = and(weak, VEDIC_SOURCE[h]);
            if (oks[i] && (h == 3 || h == 7 || h == 11)) reach = true;
        }
        String first = good != null ? "Gains come through " + good + "."
                : weak != null ? "Go easy with " + weak + "." : null;
        String second = reach ? "Reach out." : lordTip(dashaLord);
        return first == null ? second : first + " " + second;
    }

    /** Panchang (Vedic Day): the kind of day from the tara, then what to do about starts. */
    static String panchang(int tara, boolean chandraGood, boolean avoidDay, boolean rahuAhead) {
        String first;
        switch (tara) {
            case 1: first = "A quiet, personal day."; break;
            case 2: first = "A day for gains."; break;
            case 3: first = "A day with obstacles."; break;
            case 4: first = "A steady, easy day."; break;
            case 5: first = "A day with push-back."; break;
            case 6: first = "A day to get things done."; break;
            case 7: first = "A hard day."; break;
            case 8: first = "A friendly day."; break;
            case 9: first = "A very friendly day."; break;
            default: first = null;
        }
        String second;
        if (avoidDay) second = "Hold off on new starts.";
        else if (tara > 0 && !chandraGood) second = "Keep launches small and rest early.";
        else if (tara > 0 && Vedic.taraBad(tara)) second = "Keep plans simple.";
        else if (rahuAhead) second = "Good for new starts, outside Rahu Kaal.";
        else second = "Good for new starts.";
        return first == null ? second : first + " " + second;
    }
}
