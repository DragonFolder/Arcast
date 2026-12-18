package dev.arcast;

import java.util.ArrayList;
import java.util.List;

/**
 * Human Design math, with no Android in it: the Rave Mandala's 64 gates and 6 lines, the 13 bodies
 * of a chart, Personality (birth) and Design (the Sun 88° earlier) activations, the 36 channels and
 * 9 centers, Type, Authority and Profile, and today's transits against a chart.
 * Gate order is the standard Rave Mandala, with gate 25 starting at 28°15′ Pisces (tropical).
 */
final class HumanDesign {
    private HumanDesign() {}

    // ---------- the wheel ----------

    /** Gates in order around the zodiac, starting at 358.25° tropical. */
    static final int[] WHEEL = {
            25, 17, 21, 51, 42, 3, 27, 24, 2, 23, 8, 20, 16, 35, 45, 12,
            15, 52, 39, 53, 62, 56, 31, 33, 7, 4, 29, 59, 40, 64, 47, 6,
            46, 18, 48, 57, 32, 50, 28, 44, 1, 43, 14, 34, 9, 5, 26, 11,
            10, 58, 38, 54, 61, 60, 41, 19, 13, 49, 30, 55, 37, 63, 22, 36};
    static final double START = 358.25, GATE = 5.625, LINE = 0.9375;

    static final String[] GATE_NAMES = {"",
            "Self-Expression", "Direction of the Self", "Ordering", "Formulization", "Fixed Rhythms",
            "Friction", "The Role of the Self", "Contribution", "Focus", "Behavior of the Self",
            "Ideas", "Caution", "The Listener", "Power Skills", "Extremes",
            "Skills", "Opinions", "Correction", "Wanting", "The Now",
            "The Hunter/Huntress", "Openness", "Assimilation", "Rationalization", "The Spirit of the Self",
            "The Egoist", "Caring", "The Game Player", "Perseverance", "Recognition of Feelings",
            "Influence", "Continuity", "Privacy", "Power", "Change",
            "Crisis", "Friendship", "The Fighter", "Provocation", "Aloneness",
            "Contraction", "Growth", "Insight", "Alertness", "The Gatherer",
            "Determination of the Self", "Realization", "Depth", "Principles", "Values",
            "Shock", "Stillness", "Beginnings", "Ambition", "Spirit",
            "Stimulation", "Intuitive Clarity", "Vitality", "Sexuality", "Acceptance",
            "Mystery", "Detail", "Doubt", "Confusion"};

    static double rev(double x) { x %= 360.0; return x < 0 ? x + 360.0 : x; }

    /** The gate (1–64) at a tropical longitude. */
    static int gate(double lon) {
        int i = (int) Math.floor(rev(lon - START) / GATE);
        return WHEEL[Math.max(0, Math.min(63, i))];
    }

    /** The line (1–6) at a tropical longitude. */
    static int line(double lon) {
        double off = rev(lon - START);
        off -= Math.floor(off / GATE) * GATE;
        return Math.max(1, Math.min(6, (int) Math.floor(off / LINE) + 1));
    }

    /** The Color (1–6) at a tropical longitude: each line splits into six. */
    static int color(double lon) {
        double off = rev(lon - START);
        off -= Math.floor(off / LINE) * LINE;
        return Math.max(1, Math.min(6, (int) Math.floor(off / (LINE / 6)) + 1));
    }

    /** The four Colors: Design Sun, Personality Sun, Design Node, Personality Node. */
    static final String[] DETERMINATION = {"Appetite", "Taste", "Thirst", "Touch", "Sound", "Light"};
    static final String[] MOTIVATION = {"Fear", "Hope", "Desire", "Need", "Guilt", "Innocence"};
    static final String[] ENVIRONMENT = {"Caves", "Markets", "Kitchens", "Mountains", "Valleys", "Shores"};
    static final String[] PERSPECTIVE = {"Survival", "Possibility", "Power", "Wanting", "Probability", "Personal"};

    /**
     * Each gate's I Ching hexagram as six lines from the bottom (line 1) up, 1 = solid (yang), 0 = broken.
     * Built from the King Wen order of lower and upper trigrams.
     */
    static int[] hexagram(int gate) {
        for (int u = 0; u < 8; u++) {
            for (int l = 0; l < 8; l++) {
                if (KING_WEN[u][l] == gate) {
                    int[] out = new int[6];
                    System.arraycopy(TRIGRAMS[l], 0, out, 0, 3);
                    System.arraycopy(TRIGRAMS[u], 0, out, 3, 3);
                    return out;
                }
            }
        }
        return new int[6];
    }

    /** Qian, Zhen, Kan, Gen, Kun, Xun, Li, Dui; lines from the bottom up. */
    private static final int[][] TRIGRAMS = {
            {1, 1, 1}, {1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0, 0, 0}, {0, 1, 1}, {1, 0, 1}, {1, 1, 0}};
    /** King Wen numbers: rows are the upper trigram, columns the lower, both in TRIGRAMS order. */
    private static final int[][] KING_WEN = {
            {1, 25, 6, 33, 12, 44, 13, 10},
            {34, 51, 40, 62, 16, 32, 55, 54},
            {5, 3, 29, 39, 8, 48, 63, 60},
            {26, 27, 4, 52, 23, 18, 22, 41},
            {11, 24, 7, 15, 2, 46, 36, 19},
            {9, 42, 59, 53, 20, 57, 37, 61},
            {14, 21, 64, 56, 35, 50, 30, 38},
            {43, 17, 47, 31, 45, 28, 49, 58}};

    /** Where a gate starts, tropical degrees. */
    static double gateStart(int gate) {
        for (int i = 0; i < 64; i++) if (WHEEL[i] == gate) return rev(START + i * GATE);
        return 0;
    }

    /** "the Egoist" style: the name with a lower-case "the" when it starts with one. */
    static String gateName(int g) {
        String n = GATE_NAMES[g];
        return n.startsWith("The ") ? "the " + n.substring(4) : n;
    }

    // ---------- centers and channels ----------

    static final int HEAD = 0, AJNA = 1, THROAT = 2, G = 3, HEART = 4, SACRAL = 5, SPLEEN = 6, SOLAR = 7, ROOT = 8;
    static final String[] CENTERS = {"Head", "Ajna", "Throat", "G Center", "Heart", "Sacral", "Spleen",
            "Solar Plexus", "Root"};
    static final int[][] CENTER_GATES = {
            {64, 61, 63},
            {47, 24, 4, 17, 43, 11},
            {62, 23, 56, 35, 12, 45, 33, 8, 31, 20, 16},
            {7, 1, 13, 10, 25, 15, 46, 2},
            {21, 40, 26, 51},
            {5, 14, 29, 59, 9, 3, 42, 27, 34},
            {48, 57, 44, 50, 32, 28, 18},
            {36, 22, 37, 6, 49, 55, 30},
            {53, 60, 52, 19, 39, 41, 58, 38, 54}};
    static final int[] CENTER_OF = new int[65];

    static final int[][] CHANNELS = {
            {1, 8}, {2, 14}, {3, 60}, {4, 63}, {5, 15}, {6, 59}, {7, 31}, {9, 52}, {10, 20}, {10, 34},
            {10, 57}, {11, 56}, {12, 22}, {13, 33}, {16, 48}, {17, 62}, {18, 58}, {19, 49}, {20, 34}, {20, 57},
            {21, 45}, {23, 43}, {24, 61}, {25, 51}, {26, 44}, {27, 50}, {28, 38}, {29, 46}, {30, 41}, {32, 54},
            {34, 57}, {35, 36}, {37, 40}, {39, 55}, {42, 53}, {47, 64}};
    static final String[] CHANNEL_NAMES = {
            "Inspiration", "The Beat", "Mutation", "Logic", "Rhythm", "Mating", "The Alpha", "Concentration",
            "Awakening", "Exploration", "Perfected Form", "Curiosity", "Openness", "The Prodigal", "The Wavelength",
            "Acceptance", "Judgment", "Synthesis", "Charisma", "The Brainwave", "Money", "Structuring", "Awareness",
            "Initiation", "Surrender", "Preservation", "Struggle", "Discovery", "Recognition", "Transformation",
            "Power", "Transitoriness", "Community", "Emoting", "Maturation", "Abstraction"};

    static {
        for (int c = 0; c < CENTER_GATES.length; c++) for (int g : CENTER_GATES[c]) CENTER_OF[g] = c;
    }

    static boolean isMotor(int center) {
        return center == SACRAL || center == HEART || center == SOLAR || center == ROOT;
    }

    /** "Mating 59–6": the channel's name with the transit's partner gate first when given. */
    static String channelLabel(int ch, int firstGate) {
        int a = CHANNELS[ch][0], b = CHANNELS[ch][1];
        if (firstGate == b) { b = a; a = firstGate; }
        return CHANNEL_NAMES[ch] + " " + a + "–" + b;
    }

    static int partner(int ch, int gate) {
        return CHANNELS[ch][0] == gate ? CHANNELS[ch][1] : CHANNELS[ch][0];
    }

    /** Channels whose both gates are on. */
    static boolean[] channels(boolean[] gates) {
        boolean[] on = new boolean[CHANNELS.length];
        for (int i = 0; i < CHANNELS.length; i++) on[i] = gates[CHANNELS[i][0]] && gates[CHANNELS[i][1]];
        return on;
    }

    /** Centers defined by the given channels. */
    static boolean[] centers(boolean[] channels) {
        boolean[] c = new boolean[9];
        for (int i = 0; i < CHANNELS.length; i++) {
            if (!channels[i]) continue;
            c[CENTER_OF[CHANNELS[i][0]]] = true;
            c[CENTER_OF[CHANNELS[i][1]]] = true;
        }
        return c;
    }

    /** True when a motor reaches the Throat through defined channels. */
    static boolean motorToThroat(boolean[] channels) {
        boolean[] seen = new boolean[9];
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        q.add(THROAT);
        seen[THROAT] = true;
        while (!q.isEmpty()) {
            int c = q.poll();
            if (isMotor(c)) return true;
            for (int i = 0; i < CHANNELS.length; i++) {
                if (!channels[i]) continue;
                int x = CENTER_OF[CHANNELS[i][0]], y = CENTER_OF[CHANNELS[i][1]];
                int o = x == c ? y : y == c ? x : -1;
                if (o >= 0 && !seen[o]) { seen[o] = true; q.add(o); }
            }
        }
        return false;
    }

    // ---------- Type, Authority, Profile ----------

    static final int GENERATOR = 0, MANIFESTING_GENERATOR = 1, MANIFESTOR = 2, PROJECTOR = 3, REFLECTOR = 4;
    static final String[] TYPES = {"Generator", "Manifesting Generator", "Manifestor", "Projector", "Reflector"};
    static final String[] STRATEGIES = {"wait to respond", "wait to respond, then inform", "inform before you act",
            "wait for the invitation", "wait a lunar cycle"};

    static int type(boolean[] channels, boolean[] centers) {
        boolean any = false;
        for (boolean b : centers) any |= b;
        if (!any) return REFLECTOR;
        boolean m = motorToThroat(channels);
        if (centers[SACRAL]) return m ? MANIFESTING_GENERATOR : GENERATOR;
        return m ? MANIFESTOR : PROJECTOR;
    }

    static final int EMOTIONAL = 0, SACRAL_AUTH = 1, SPLENIC = 2, EGO = 3, SELF_PROJECTED = 4, MENTAL = 5, LUNAR = 6;
    static final String[] AUTHORITIES = {"Emotional", "Sacral", "Splenic", "Ego", "Self-Projected",
            "Mental (none inside)", "Lunar"};

    static int authority(boolean[] centers) {
        if (centers[SOLAR]) return EMOTIONAL;
        if (centers[SACRAL]) return SACRAL_AUTH;
        if (centers[SPLEEN]) return SPLENIC;
        if (centers[HEART]) return EGO;
        if (centers[G]) return SELF_PROJECTED;
        for (boolean b : centers) if (b) return MENTAL;
        return LUNAR;
    }

    // ---------- bodies ----------

    static final int SUN = 0, EARTH = 1, MOON = 2, NNODE = 3, SNODE = 4, MERCURY = 5, VENUS = 6, MARS = 7,
            JUPITER = 8, SATURN = 9, URANUS = 10, NEPTUNE = 11, PLUTO = 12, BODIES = 13;
    static final String[] BODY_NAMES = {"Sun", "Earth", "Moon", "North Node", "South Node", "Mercury", "Venus",
            "Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto"};
    static final String[] BODY_GLYPHS = {"☉", "⊕", "☽", "☊", "☋", "☿", "♀", "♂", "♃", "♄", "♅", "♆", "♇"};
    private static final int[] FROM_EPHEMERIS = {Ephemeris.SUN, -1, Ephemeris.MOON, -2, -3, Ephemeris.MERCURY,
            Ephemeris.VENUS, Ephemeris.MARS, Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.URANUS,
            Ephemeris.NEPTUNE, Ephemeris.PLUTO};

    /** The 13 longitudes (tropical) at a moment; nodes are the true node. */
    static double[] longitudes(long utc) {
        double[] p = Ephemeris.positions(utc);
        double node = Ephemeris.trueNode(utc);
        double[] out = new double[BODIES];
        for (int b = 0; b < BODIES; b++) {
            int e = FROM_EPHEMERIS[b];
            out[b] = e >= 0 ? p[e] : e == -1 ? rev(p[Ephemeris.SUN] + 180) : e == -2 ? node : rev(node + 180);
        }
        return out;
    }

    static double longitude(int body, long utc) {
        if (body == NNODE) return Ephemeris.trueNode(utc);
        if (body == SNODE) return rev(Ephemeris.trueNode(utc) + 180);
        double[] p = Ephemeris.positions(utc);
        if (body == EARTH) return rev(p[Ephemeris.SUN] + 180);
        return p[FROM_EPHEMERIS[body]];
    }

    private static double diff(double a, double b) {
        double d = rev(a - b);
        return d > 180 ? d - 360 : d;
    }

    /** The Design moment: when the Sun stood 88° of arc before its birth place. */
    static long designTime(long birthUtc) {
        double target = rev(Ephemeris.positions(birthUtc)[Ephemeris.SUN] - 88);
        long t = birthUtc - Math.round(88 / 0.9856 * 86400000.0);
        for (int i = 0; i < 8; i++) {
            double d = diff(Ephemeris.positions(t)[Ephemeris.SUN], target);
            if (Math.abs(d) < 1e-7) break;
            t -= Math.round(d / 0.9856 * 86400000.0);
        }
        return t;
    }

    // ---------- a chart ----------

    static final class Chart {
        final int[] pGate = new int[BODIES], pLine = new int[BODIES], dGate = new int[BODIES], dLine = new int[BODIES];
        /** Colors (1–6) from the birth chart; 0 for a sample chart built from gates. */
        final int[] pColor = new int[BODIES], dColor = new int[BODIES];
        final boolean[] gates = new boolean[65];
        boolean[] channels, centers;
        int type, authority;
        long designUtc;
        /** The birth (Personality) Moon's longitude: where a Reflector's Moon cycle starts again. */
        double pMoonLon;

        String profile() { return pLine[SUN] + "/" + dLine[SUN]; }

        /** Gates that are on but whose channel isn't: the ones a transit can complete. */
        boolean hanging(int gate) {
            if (!gates[gate]) return false;
            for (int i = 0; i < CHANNELS.length; i++) {
                if ((CHANNELS[i][0] == gate || CHANNELS[i][1] == gate) && !channels[i]) return true;
            }
            return false;
        }
    }

    static Chart chart(long birthUtc) {
        Chart c = new Chart();
        double[] p = longitudes(birthUtc);
        c.designUtc = designTime(birthUtc);
        c.pMoonLon = p[MOON];
        double[] d = longitudes(c.designUtc);
        for (int b = 0; b < BODIES; b++) {
            c.pGate[b] = gate(p[b]);
            c.pLine[b] = line(p[b]);
            c.dGate[b] = gate(d[b]);
            c.dLine[b] = line(d[b]);
            c.pColor[b] = color(p[b]);
            c.dColor[b] = color(d[b]);
            c.gates[c.pGate[b]] = true;
            c.gates[c.dGate[b]] = true;
        }
        define(c);
        return c;
    }

    /** A chart from a set of gates alone (for tests and what-ifs). */
    static Chart fromGates(int... gates) {
        Chart c = new Chart();
        for (int g : gates) c.gates[g] = true;
        define(c);
        return c;
    }

    private static void define(Chart c) {
        c.channels = channels(c.gates);
        c.centers = centers(c.channels);
        c.type = type(c.channels, c.centers);
        c.authority = authority(c.centers);
    }

    // ---------- transits ----------

    /** A transit body in a gate that completes one of the chart's open channels. */
    static final class Hit {
        int body, gate, natalGate, channel;
        long end;   // when the body leaves the gate (0 = not worked out)

        String label() { return channelLabel(channel, natalGate); }
        String gates() { return natalGate + " " + GATE_NAMES[natalGate] + " + " + gate + " " + GATE_NAMES[gate]; }
    }

    /**
     * A channel the sky turns on today. Personal: it completes one of your hanging gates. Otherwise the
     * sky completes it on its own and it touches none of your gates.
     */
    static final class Active {
        int channel, gateA, gateB;      // gateA is your gate for a personal channel
        boolean personal, definesOpen;  // definesOpen: one of its centers is open in your chart
        long end;                       // when it stops being complete (0 = not worked out or far off)
        int slowest = -1;               // the slowest body holding it on, for ties

        String label() { return CHANNEL_NAMES[channel] + " " + gateA + "–" + gateB; }
        String gates() { return gateA + " " + GATE_NAMES[gateA] + " + " + gateB + " " + GATE_NAMES[gateB]; }
    }

    /**
     * Which channel leads the HD Sky widget: yours (completing a hanging gate) before the sky's own;
     * then one that defines an open center of yours; then the one that lasts longer (an unknown end
     * counts as longest), then the slower planet.
     */
    static final java.util.Comparator<Active> HEADLINE_ORDER = (x, y) -> {
        if (x.personal != y.personal) return x.personal ? -1 : 1;
        if (x.definesOpen != y.definesOpen) return x.definesOpen ? -1 : 1;
        long ex = x.end <= 0 ? Long.MAX_VALUE : x.end, ey = y.end <= 0 ? Long.MAX_VALUE : y.end;
        if (ex != ey) return ex > ey ? -1 : 1;
        return Integer.compare(speedRank(y.slowest), speedRank(x.slowest));
    };

    static final class Now {
        long utc;
        double[] lon = new double[BODIES];
        int[] gate = new int[BODIES], line = new int[BODIES];
        final List<Hit> hits = new ArrayList<>();
        /** Every channel today's sky turns on that isn't yours already, headline first (see HEADLINE_ORDER). */
        final List<Active> active = new ArrayList<>();
        /** Centers open in the chart but defined with today's transits; "slow" leaves the Moon out. */
        boolean[] borrowed = new boolean[9], borrowedSlow = new boolean[9];
        /** The body behind each borrowed center (-1 = none); the slow set leaves the Moon out. */
        int[] borrowedBy = new int[9], borrowedSlowBy = new int[9];
        long sunEnd, moonEnd;

        boolean anyBorrowed() { for (boolean b : borrowed) if (b) return true; return false; }

        /** The channel that leads, by HEADLINE_ORDER, or null. */
        Active headline() { return active.isEmpty() ? null : active.get(0); }
    }

    /**
     * Today's transits against a chart. withEnds works out when each hit (and the Sun and Moon)
     * leaves its gate, which takes a few hundred ephemeris steps.
     */
    static Now now(Chart natal, long utc, boolean withEnds) {
        Now n = new Now();
        n.utc = utc;
        n.lon = longitudes(utc);
        for (int b = 0; b < BODIES; b++) {
            n.gate[b] = gate(n.lon[b]);
            n.line[b] = line(n.lon[b]);
        }
        if (withEnds) {
            n.sunEnd = gateEnd(SUN, utc, n.gate[SUN]);
            n.moonEnd = gateEnd(MOON, utc, n.gate[MOON]);
        }
        if (natal == null) return n;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int b = 0; b < BODIES; b++) {
            int g = n.gate[b];
            for (int ch = 0; ch < CHANNELS.length; ch++) {
                if (natal.channels[ch]) continue;
                if (CHANNELS[ch][0] != g && CHANNELS[ch][1] != g) continue;
                int p = partner(ch, g);
                if (!natal.gates[p] || natal.gates[g]) continue;
                if (!seen.add(b + ":" + ch)) continue;
                Hit h = new Hit();
                h.body = b;
                h.gate = g;
                h.natalGate = p;
                h.channel = ch;
                if (withEnds) h.end = gateEnd(b, utc, g);
                n.hits.add(h);
            }
        }
        activeChannels(natal, n, withEnds);
        borrowed(natal, n, false, n.borrowed);
        borrowed(natal, n, true, n.borrowedSlow);
        java.util.Arrays.fill(n.borrowedBy, -1);
        java.util.Arrays.fill(n.borrowedSlowBy, -1);
        for (int c = 0; c < 9; c++) {
            if (n.borrowed[c]) n.borrowedBy[c] = bodyBehind(natal, n, c, false);
            if (n.borrowedSlow[c]) n.borrowedSlowBy[c] = bodyBehind(natal, n, c, true);
        }
        return n;
    }

    /** Fills n.active: every channel on today that isn't yours, in HEADLINE_ORDER. */
    private static void activeChannels(Chart natal, Now n, boolean withEnds) {
        java.util.Map<String, Long> gateEnds = new java.util.HashMap<>();
        for (int ch = 0; ch < CHANNELS.length; ch++) {
            if (natal.channels[ch]) continue;
            int a = CHANNELS[ch][0], b = CHANNELS[ch][1];
            boolean skyA = false, skyB = false;
            for (int body = 0; body < BODIES; body++) {
                if (n.gate[body] == a) skyA = true;
                if (n.gate[body] == b) skyB = true;
            }
            boolean onA = natal.gates[a] || skyA, onB = natal.gates[b] || skyB;
            if (!onA || !onB) continue;
            Active x = new Active();
            x.channel = ch;
            x.personal = natal.gates[a] || natal.gates[b];
            if (x.personal && !natal.gates[a]) { x.gateA = b; x.gateB = a; } else { x.gateA = a; x.gateB = b; }
            x.definesOpen = !natal.centers[CENTER_OF[a]] || !natal.centers[CENTER_OF[b]];
            // It stays complete while every gate it needs from the sky stays lit: the earliest of the
            // latest ends among the bodies lighting each of those gates.
            long end = Long.MAX_VALUE;
            boolean known = withEnds;
            for (int g : new int[]{a, b}) {
                if (natal.gates[g]) continue;
                long latest = 0;
                boolean far = false;
                for (int body = 0; body < BODIES; body++) {
                    if (n.gate[body] != g) continue;
                    if (x.slowest < 0 || speedRank(body) > speedRank(x.slowest)) x.slowest = body;
                    if (!withEnds) continue;
                    String key = body + ":" + g;
                    Long e = gateEnds.get(key);
                    if (e == null) { e = gateEnd(body, n.utc, g); gateEnds.put(key, e); }
                    if (e == 0) far = true; else latest = Math.max(latest, e);
                }
                if (far) continue;          // this gate stays lit past the search span
                end = Math.min(end, latest);
            }
            x.end = !known || end == Long.MAX_VALUE ? 0 : end;
            n.active.add(x);
        }
        n.active.sort(HEADLINE_ORDER);
    }

    private static void borrowed(Chart natal, Now n, boolean skipMoon, boolean[] out) {
        boolean[] all = natal.gates.clone();
        for (int b = 0; b < BODIES; b++) if (!(skipMoon && b == MOON)) all[n.gate[b]] = true;
        boolean[] c = centers(channels(all));
        for (int i = 0; i < 9; i++) out[i] = c[i] && !natal.centers[i];
    }

    /** Which transit body turns a channel on into this center (the slowest one, so it's the lasting cause). */
    private static int bodyBehind(Chart natal, Now n, int center, boolean skipMoon) {
        int best = -1;
        for (int ch = 0; ch < CHANNELS.length; ch++) {
            int a = CHANNELS[ch][0], b = CHANNELS[ch][1];
            if (CENTER_OF[a] != center && CENTER_OF[b] != center) continue;
            for (int body = 0; body < BODIES; body++) {
                if (skipMoon && body == MOON) continue;
                int g = n.gate[body];
                if (g != a && g != b) continue;
                int p = g == a ? b : a;
                boolean partnerOn = natal.gates[p];
                for (int o = 0; o < BODIES && !partnerOn; o++) partnerOn = n.gate[o] == p && !(skipMoon && o == MOON);
                if (!partnerOn) continue;
                if (best < 0 || speedRank(body) > speedRank(best)) best = body;
            }
        }
        return best;
    }

    /**
     * The sky's bodies that define a borrowed center: every body (Moon included) sitting in a gate of
     * a channel that touches the center and is complete with your gates and the sky's, in body order.
     */
    static List<Integer> bodiesDefining(Chart natal, Now n, int center) {
        boolean[] all = natal.gates.clone();
        for (int b = 0; b < BODIES; b++) all[n.gate[b]] = true;
        List<Integer> out = new ArrayList<>();
        for (int ch = 0; ch < CHANNELS.length; ch++) {
            if (natal.channels[ch]) continue;
            int a = CHANNELS[ch][0], b = CHANNELS[ch][1];
            if (CENTER_OF[a] != center && CENTER_OF[b] != center) continue;
            if (!all[a] || !all[b]) continue;
            for (int body = 0; body < BODIES; body++) {
                if ((n.gate[body] == a || n.gate[body] == b) && !out.contains(body)) out.add(body);
            }
        }
        java.util.Collections.sort(out);
        return out;
    }

    /** The open centers (in your chart) a channel joins, in its gate order; empty when both are defined. */
    static List<Integer> openCenters(Chart natal, Active x) {
        List<Integer> out = new ArrayList<>();
        for (int g : new int[]{x.gateA, x.gateB}) {
            int c = CENTER_OF[g];
            if (!natal.centers[c] && !out.contains(c)) out.add(c);
        }
        return out;
    }

    /** Bigger = slower. */
    private static int speedRank(int body) {
        switch (body) {
            case MOON: return 0;
            case MERCURY: return 1;
            case VENUS: return 2;
            case SUN: case EARTH: return 3;
            case MARS: return 4;
            case JUPITER: return 5;
            case NNODE: case SNODE: return 6;
            case SATURN: return 7;
            default: return 8;
        }
    }

    /** When a body next leaves the given gate (0 = not within the search span). */
    static long gateEnd(int body, long from, int gate) {
        long step, span;
        switch (body) {
            case MOON: step = 30 * 60_000L; span = 4 * 86400_000L; break;
            case SUN: case EARTH: step = 6 * 3600_000L; span = 12 * 86400_000L; break;
            case MERCURY: case VENUS: step = 12 * 3600_000L; span = 200 * 86400_000L; break;
            case MARS: step = 86400_000L; span = 400 * 86400_000L; break;
            case JUPITER: case NNODE: case SNODE: step = 2 * 86400_000L; span = 3 * 365 * 86400_000L; break;
            default: step = 4 * 86400_000L; span = 8 * 365 * 86400_000L; break;
        }
        long lo = from, hi = 0;
        for (long t = from + step; t <= from + span; t += step) {
            if (gate(longitude(body, t)) != gate) { hi = t; break; }
            lo = t;
        }
        if (hi == 0) return 0;
        while (hi - lo > 30_000L) {
            long mid = lo + (hi - lo) / 2;
            if (gate(longitude(body, mid)) == gate) lo = mid; else hi = mid;
        }
        return hi;
    }

    // ---------- words ----------

    /** The Sky widget's line beside your Type: your own strategy, restated (never advice tied to the sky). */
    static String typeLine(int type) {
        return "your strategy: " + STRATEGIES[type];
    }

    /** The pill for a borrowed center. */
    static String borrowedPill(int center) {
        switch (center) {
            case SOLAR: return "Borrowed emotions";
            case SACRAL: return "Borrowed energy";
            case SPLEEN: return "Borrowed instincts";
            case HEART: return "Borrowed willpower";
            case ROOT: return "Borrowed pressure";
            case G: return "Borrowed direction";
            case THROAT: return "Borrowed voice";
            case AJNA: return "Borrowed certainty";
            default: return "Borrowed inspiration";
        }
    }

    /** Most felt first. */
    static final int[] BORROW_ORDER = {SOLAR, SACRAL, SPLEEN, HEART, ROOT, G, THROAT, AJNA, HEAD};

    static int mainBorrowed(boolean[] borrowed) {
        for (int c : BORROW_ORDER) if (borrowed[c]) return c;
        return -1;
    }

    /** What you may feel while an open center is borrowed: a description, never a to-do. */
    static String borrowedFeel(int center) {
        switch (center) {
            case SOLAR: return "you may feel moods that aren't yours";
            case SACRAL: return "you may feel more energy than usual, and tire after";
            case SPLEEN: return "you may feel sudden hunches or fears";
            case HEART: return "you may feel a push to prove yourself";
            case ROOT: return "you may feel pressure to get things done";
            case G: return "you may feel pulled toward a new direction";
            case THROAT: return "you may feel an urge to speak up";
            case AJNA: return "you may feel more certain than usual";
            default: return "you may feel questions that won't let go";
        }
    }

    /** "Moon defines your open Solar Plexus: you may feel moods that aren't yours". */
    static String borrowedWhy(Now n, int center, int authority) {
        return borrowedWhy(n.borrowedBy[center], center, authority);
    }

    static String borrowedWhy(int b, int center, int authority) {
        String who = b >= 0 ? BODY_NAMES[b] : "Today's sky";
        return who + " defines your open " + CENTERS[center] + ": " + borrowedFeel(center);
    }

    /** The widget's shorter line, feeling first so a cut loses only the cause: "You may feel moods that aren't yours · ☽ on your Solar Plexus". */
    static String borrowedWidget(Now n, int center) {
        String f = borrowedFeel(center);
        int b = n.borrowedBy[center];
        return Character.toUpperCase(f.charAt(0)) + f.substring(1)
                + (b >= 0 ? " · " + BODY_GLYPHS[b] + " on your " + CENTERS[center] : "");
    }

    /** The Earth's gate opposite the Sun: "⊕ 45.3". */
    static String earthShort(Now n) { return BODY_GLYPHS[EARTH] + " " + n.gate[EARTH] + "." + n.line[EARTH]; }

    /** The plain explanation for the tap view, matched to the Type. */
    static String typeExplain(Chart c) {
        String how;
        switch (c.type) {
            case GENERATOR:
                how = "You have steady life-force energy in a defined Sacral. Your strategy is to wait for something "
                        + "to respond to, then follow the gut sound (uh-huh or un-un). Frustration is the sign you pushed.";
                break;
            case MANIFESTING_GENERATOR:
                how = "You have Sacral energy that reaches your Throat, so you move fast and skip steps. Wait for something "
                        + "to respond to, then tell the people affected before you act. Frustration and anger are the signs to slow down.";
                break;
            case MANIFESTOR:
                how = "You can start things on your own. Inform the people affected before you act, so they don't push back. "
                        + "Anger is the sign you went ahead without telling anyone.";
                break;
            case PROJECTOR:
                how = "You see others clearly but don't have steady work energy of your own. Wait to be recognized and invited "
                        + "for the big things, and rest before you're tired. Bitterness is the sign you pushed uninvited.";
                break;
            default:
                how = "All your centers are open, so you sample everyone around you. Give big choices about a month (a full "
                        + "Moon cycle) and notice how places and people feel. Disappointment is the sign you're in the wrong place.";
                break;
        }
        return how;
    }

    /**
     * Sample birth moments, one for each Type (index = Type), so any Type's screens can be tried.
     * Each keeps its Type for two hours either side.
     */
    static final long[] SAMPLE_UTC = {631162800000L, 631717925907L, 632114444412L, 631400711103L, 631374276536L};

    static final String[] PROFILE_LINES = {"", "Investigator", "Hermit", "Martyr", "Opportunist", "Heretic",
            "Role Model"};

    static String profileName(Chart c) {
        return c.profile() + " " + PROFILE_LINES[c.pLine[SUN]] + " / " + PROFILE_LINES[c.dLine[SUN]];
    }

    static String authorityExplain(int authority) {
        switch (authority) {
            case EMOTIONAL: return "Emotional authority: don't decide at the high or the low. Sleep on it and decide once you're calm.";
            case SACRAL_AUTH: return "Sacral authority: your gut answers yes or no in the moment. Trust that sound over your thoughts.";
            case SPLENIC: return "Splenic authority: a quiet first instinct, said once. Trust it right away; it won't repeat.";
            case EGO: return "Ego authority: what you truly want and can promise. Ask “do I really want this?”";
            case SELF_PROJECTED: return "Self-Projected authority: talk it out and listen to what you say. Your own voice shows the way.";
            case MENTAL: return "No inner authority: talk it through with people you trust and notice how the place feels. Your mind can't decide alone.";
            default: return "Lunar authority: carry a big decision through a full Moon cycle (about 28 days, the Moon's trip through all 64 gates) and talk it over along the way.";
        }
    }

    /** What a channel being completed by a transit means, in one line. */
    static String hitMeaning(Hit h) {
        int a = CENTER_OF[CHANNELS[h.channel][0]], b = CENTER_OF[CHANNELS[h.channel][1]];
        return BODY_NAMES[h.body] + " in gate " + h.gate + " joins your gate " + h.natalGate + ", so " + CENTERS[a]
                + " and " + CENTERS[b] + " connect for now. It's a passing theme, not who you are.";
    }
}
