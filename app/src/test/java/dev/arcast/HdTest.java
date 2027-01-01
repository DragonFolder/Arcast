package dev.arcast;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Human Design: gates and lines on the Rave Mandala, channels and centers, Type, Authority, Profile, transits. */
public class HdTest {

    private static final long HOUR = 3_600_000L, DAY = 24 * HOUR;

    @Test public void hexagramsFollowKingWen() {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int g = 1; g <= 64; g++) {
            int[] l = HumanDesign.hexagram(g);
            assertEquals(6, l.length);
            assertTrue("gate " + g + " repeats", seen.add(java.util.Arrays.toString(l)));
        }
        assertEquals(64, seen.size());
        // lines from the bottom up
        assertArrayEquals(new int[]{1, 1, 1, 1, 1, 1}, HumanDesign.hexagram(1));
        assertArrayEquals(new int[]{0, 0, 0, 0, 0, 0}, HumanDesign.hexagram(2));
        assertArrayEquals(new int[]{0, 1, 0, 1, 1, 1}, HumanDesign.hexagram(6));
        assertArrayEquals(new int[]{1, 1, 1, 0, 0, 1}, HumanDesign.hexagram(26));
        assertArrayEquals(new int[]{0, 1, 0, 0, 1, 1}, HumanDesign.hexagram(59));
        assertArrayEquals(new int[]{0, 0, 0, 1, 1, 0}, HumanDesign.hexagram(45));
        assertArrayEquals(new int[]{1, 0, 1, 0, 1, 0}, HumanDesign.hexagram(63));
    }

    @Test public void colorsSplitEachLineInSix() {
        double start = HumanDesign.gateStart(41);   // where gate 41 starts: line 1, color 1
        double sixth = 0.9375 / 6;
        assertEquals(1, HumanDesign.color(start + 0.01));
        assertEquals(2, HumanDesign.color(start + sixth + 0.01));
        assertEquals(6, HumanDesign.color(start + 0.9375 - 0.01));
        assertEquals(1, HumanDesign.color(start + 0.9375 + 0.01));   // next line starts again at 1
        for (double lon = 0; lon < 360; lon += 0.37) {
            int col = HumanDesign.color(lon);
            assertTrue(col >= 1 && col <= 6);
        }
    }

    @Test public void gatesAndLines() {
        // Gate 25 starts at 28°15' Pisces; 0° Aries is in its 2nd line
        assertEquals(25, HumanDesign.gate(358.25));
        assertEquals(1, HumanDesign.line(358.25));
        assertEquals(25, HumanDesign.gate(0));
        assertEquals(2, HumanDesign.line(0));
        // just before: the end of gate 36
        assertEquals(36, HumanDesign.gate(358.2));
        assertEquals(6, HumanDesign.line(358.2));
        // the cross of the solstices and equinoxes: 25 / 15 / 46 / 10
        assertEquals(15, HumanDesign.gate(90));
        assertEquals(46, HumanDesign.gate(180));
        assertEquals(10, HumanDesign.gate(270));
        // 2° Aquarius starts gate 41 (the start of the Rave year)
        assertEquals(41, HumanDesign.gate(302.0001));
        assertEquals(1, HumanDesign.line(302.0001));
        assertEquals(6, HumanDesign.line(302 + 5.6));
        // wrap-around and negatives
        assertEquals(HumanDesign.gate(10), HumanDesign.gate(370));
        assertEquals(HumanDesign.gate(350), HumanDesign.gate(-10));
        // every gate once around the wheel, each 5.625° wide
        boolean[] seen = new boolean[65];
        for (int g : HumanDesign.WHEEL) { assertFalse(seen[g]); seen[g] = true; }
        for (int g = 1; g <= 64; g++) {
            assertTrue(seen[g]);
            double start = HumanDesign.gateStart(g);
            assertEquals(g, HumanDesign.gate(start + 0.001));
            assertEquals(1, HumanDesign.line(start + 0.001));
            assertEquals(6, HumanDesign.line(start + 5.62));
        }
        assertEquals("the Egoist", HumanDesign.gateName(26));
        assertEquals("Friction", HumanDesign.gateName(6));
    }

    @Test public void centersAndChannels() {
        int count = 0;
        boolean[] inChannel = new boolean[65];
        for (int[] gs : HumanDesign.CENTER_GATES) count += gs.length;
        assertEquals(64, count);
        assertEquals(36, HumanDesign.CHANNELS.length);
        assertEquals(36, HumanDesign.CHANNEL_NAMES.length);
        for (int[] ch : HumanDesign.CHANNELS) {
            inChannel[ch[0]] = true;
            inChannel[ch[1]] = true;
            // a channel always joins two different centers
            assertTrue(HumanDesign.CENTER_OF[ch[0]] != HumanDesign.CENTER_OF[ch[1]]);
        }
        for (int g = 1; g <= 64; g++) assertTrue("gate " + g, inChannel[g]);
        assertEquals(HumanDesign.SOLAR, HumanDesign.CENTER_OF[6]);
        assertEquals(HumanDesign.SACRAL, HumanDesign.CENTER_OF[59]);
        assertEquals("Mating 59–6", HumanDesign.channelLabel(5, 59));
        assertEquals("Mating 6–59", HumanDesign.channelLabel(5, 6));

        // one gate alone defines nothing
        HumanDesign.Chart one = HumanDesign.fromGates(34);
        assertFalse(one.centers[HumanDesign.SACRAL]);
        assertTrue(one.hanging(34));
        // 34 + 20 defines Sacral and Throat (Charisma)
        HumanDesign.Chart c = HumanDesign.fromGates(34, 20);
        assertTrue(c.centers[HumanDesign.SACRAL]);
        assertTrue(c.centers[HumanDesign.THROAT]);
        assertFalse(c.centers[HumanDesign.G]);
    }

    @Test public void typeAndAuthority() {
        HumanDesign.Chart none = HumanDesign.fromGates();
        assertEquals(HumanDesign.REFLECTOR, none.type);
        assertEquals(HumanDesign.LUNAR, none.authority);

        HumanDesign.Chart mg = HumanDesign.fromGates(34, 20);
        assertEquals(HumanDesign.MANIFESTING_GENERATOR, mg.type);
        assertEquals(HumanDesign.SACRAL_AUTH, mg.authority);

        HumanDesign.Chart gen = HumanDesign.fromGates(59, 6);          // Sacral–Solar Plexus, no Throat
        assertEquals(HumanDesign.GENERATOR, gen.type);
        assertEquals(HumanDesign.EMOTIONAL, gen.authority);

        HumanDesign.Chart mgChain = HumanDesign.fromGates(59, 6, 12, 22);   // Sacral → SP → Throat
        assertEquals(HumanDesign.MANIFESTING_GENERATOR, mgChain.type);
        assertEquals(HumanDesign.EMOTIONAL, mgChain.authority);

        HumanDesign.Chart man = HumanDesign.fromGates(12, 22);         // Throat–Solar Plexus
        assertEquals(HumanDesign.MANIFESTOR, man.type);
        assertEquals(HumanDesign.EMOTIONAL, man.authority);

        HumanDesign.Chart ego = HumanDesign.fromGates(21, 45);         // Heart–Throat
        assertEquals(HumanDesign.MANIFESTOR, ego.type);
        assertEquals(HumanDesign.EGO, ego.authority);

        HumanDesign.Chart egoP = HumanDesign.fromGates(25, 51);        // G–Heart, no Throat
        assertEquals(HumanDesign.PROJECTOR, egoP.type);
        assertEquals(HumanDesign.EGO, egoP.authority);

        HumanDesign.Chart self = HumanDesign.fromGates(10, 20);        // G–Throat
        assertEquals(HumanDesign.PROJECTOR, self.type);
        assertEquals(HumanDesign.SELF_PROJECTED, self.authority);

        HumanDesign.Chart mental = HumanDesign.fromGates(64, 47, 17, 62);   // Head–Ajna–Throat
        assertEquals(HumanDesign.PROJECTOR, mental.type);
        assertEquals(HumanDesign.MENTAL, mental.authority);

        HumanDesign.Chart spleen = HumanDesign.fromGates(18, 58);      // Spleen–Root: motor, but not to the Throat
        assertEquals(HumanDesign.PROJECTOR, spleen.type);
        assertEquals(HumanDesign.SPLENIC, spleen.authority);

        HumanDesign.Chart rootThroat = HumanDesign.fromGates(18, 58, 16, 48);   // Root → Spleen → Throat
        assertEquals(HumanDesign.MANIFESTOR, rootThroat.type);
    }

    @Test public void realChart() {
        long birth = java.time.ZonedDateTime.of(1990, 6, 15, 14, 30, 0, 0, java.time.ZoneOffset.UTC)
                .toInstant().toEpochMilli();
        HumanDesign.Chart c = HumanDesign.chart(birth);
        // the Design Sun is 88° behind, about three months before
        double sunP = Ephemeris.positions(birth)[Ephemeris.SUN];
        double sunD = Ephemeris.positions(c.designUtc)[Ephemeris.SUN];
        assertEquals(88, HumanDesign.rev(sunP - sunD), 0.001);
        long days = (birth - c.designUtc) / DAY;
        assertTrue(days >= 85 && days <= 93);
        assertEquals(HumanDesign.gate(sunP), c.pGate[HumanDesign.SUN]);
        assertEquals(HumanDesign.gate(sunP + 180), c.pGate[HumanDesign.EARTH]);
        assertEquals(HumanDesign.line(sunP) + "/" + HumanDesign.line(sunD), c.profile());
        // mid-June 1990: Sun around 24° Gemini, gate 12 (Caution)
        assertEquals(12, c.pGate[HumanDesign.SUN]);
        int on = 0;
        for (boolean g : c.gates) if (g) on++;
        assertTrue(on >= 10 && on <= 26);
    }

    @Test public void transitsCompleteChannels() {
        long t = java.time.ZonedDateTime.of(2026, 12, 18, 0, 0, 0, 0, java.time.ZoneOffset.UTC)
                .toInstant().toEpochMilli();
        HumanDesign.Now sky = HumanDesign.now(null, t, true);
        int sunGate = sky.gate[HumanDesign.SUN];
        assertTrue(sky.sunEnd > t && sky.sunEnd < t + 7 * DAY);
        assertTrue(sky.moonEnd > t && sky.moonEnd < t + 2 * DAY);
        assertEquals(sunGate, HumanDesign.gate(HumanDesign.longitude(HumanDesign.SUN, sky.sunEnd - 60_000L)));
        assertTrue(sunGate != HumanDesign.gate(HumanDesign.longitude(HumanDesign.SUN, sky.sunEnd + 60_000L)));

        int ch = -1;
        for (int i = 0; i < HumanDesign.CHANNELS.length && ch < 0; i++) {
            if (HumanDesign.CHANNELS[i][0] == sunGate || HumanDesign.CHANNELS[i][1] == sunGate) ch = i;
        }
        int partner = HumanDesign.partner(ch, sunGate);
        HumanDesign.Chart natal = HumanDesign.fromGates(partner);
        HumanDesign.Now n = HumanDesign.now(natal, t, true);
        HumanDesign.Hit sunHit = null;
        for (HumanDesign.Hit h : n.hits) if (h.body == HumanDesign.SUN && h.channel == ch) sunHit = h;
        assertNotNull(sunHit);
        assertEquals(partner, sunHit.natalGate);
        assertEquals(sky.sunEnd, sunHit.end);
        assertNotNull(n.headline());
        // both centers of that channel are open in this chart, so both are borrowed today
        assertTrue(n.borrowed[HumanDesign.CENTER_OF[sunGate]]);
        assertTrue(n.borrowed[HumanDesign.CENTER_OF[partner]]);
        assertTrue(n.borrowedBy[HumanDesign.CENTER_OF[partner]] >= 0);
        // a chart that already has the channel gets no hit for it
        HumanDesign.Chart full = HumanDesign.fromGates(partner, sunGate);
        for (HumanDesign.Hit h : HumanDesign.now(full, t, false).hits) assertTrue(h.channel != ch);
    }

    private static HumanDesign.Active act(int ch, boolean personal, boolean open, long end, int slowest) {
        HumanDesign.Active x = new HumanDesign.Active();
        x.channel = ch;
        x.personal = personal;
        x.definesOpen = open;
        x.end = end;
        x.slowest = slowest;
        return x;
    }

    @Test public void headlineOrder() {
        long now = 1_000_000_000L, hour = 3_600_000L;
        HumanDesign.Active skyLong = act(0, false, true, now + 500 * hour, HumanDesign.SATURN);
        HumanDesign.Active mineMoon = act(1, true, false, now + 5 * hour, HumanDesign.MOON);
        HumanDesign.Active mineOpenMoon = act(2, true, true, now + 3 * hour, HumanDesign.MOON);
        HumanDesign.Active mineOpenSun = act(3, true, true, now + 90 * hour, HumanDesign.SUN);
        HumanDesign.Active mineOpenFar = act(4, true, true, 0, HumanDesign.SATURN);   // end unknown: longest
        java.util.List<HumanDesign.Active> l = new java.util.ArrayList<>(java.util.Arrays.asList(
                skyLong, mineMoon, mineOpenMoon, mineOpenSun, mineOpenFar));
        l.sort(HumanDesign.HEADLINE_ORDER);
        // yours before the sky's own; defining an open center first; then the one that lasts longer
        assertEquals(java.util.Arrays.asList(mineOpenFar, mineOpenSun, mineOpenMoon, mineMoon, skyLong), l);

        // same end: the slower planet wins
        HumanDesign.Active a = act(5, true, true, now + 10 * hour, HumanDesign.MOON);
        HumanDesign.Active b = act(6, true, true, now + 10 * hour, HumanDesign.MARS);
        assertTrue(HumanDesign.HEADLINE_ORDER.compare(b, a) < 0);
    }

    @Test public void activeChannelsMatchTheSky() {
        long birth = java.time.ZonedDateTime.of(1990, 6, 15, 14, 30, 0, 0, java.time.ZoneOffset.UTC)
                .toInstant().toEpochMilli();
        HumanDesign.Chart c = HumanDesign.chart(birth);
        long t = java.time.ZonedDateTime.of(2026, 12, 18, 0, 0, 0, 0, java.time.ZoneOffset.UTC)
                .toInstant().toEpochMilli();
        HumanDesign.Now n = HumanDesign.now(c, t, true);
        java.util.Set<Integer> fromHits = new java.util.HashSet<>();
        for (HumanDesign.Hit h : n.hits) fromHits.add(h.channel);
        java.util.Set<Integer> personal = new java.util.HashSet<>();
        for (int i = 0; i < n.active.size(); i++) {
            HumanDesign.Active x = n.active.get(i);
            assertFalse(c.channels[x.channel]);
            if (x.personal) personal.add(x.channel);
            if (i > 0) assertTrue(HumanDesign.HEADLINE_ORDER.compare(n.active.get(i - 1), x) <= 0);
            if (x.end > 0) assertTrue(x.end > t);
        }
        assertEquals(fromHits, personal);   // every personal channel is a hit on a hanging gate, and back
    }

    @Test public void words() {
        // what you may feel, never what to do
        for (int c = 0; c < 9; c++) {
            String f = HumanDesign.borrowedFeel(c);
            assertTrue(f, f.startsWith("you may feel "));
            for (String no : new String[]{"don't", "wait", "decide", "start", "act "}) assertFalse(f, f.contains(no));
        }
        assertEquals("Moon defines your open Solar Plexus: you may feel moods that aren't yours",
                HumanDesign.borrowedWhy(HumanDesign.MOON, HumanDesign.SOLAR, HumanDesign.MENTAL));
        assertEquals("Borrowed emotions", HumanDesign.borrowedPill(HumanDesign.SOLAR));
        boolean[] b = new boolean[9];
        b[HumanDesign.HEAD] = true;
        b[HumanDesign.SOLAR] = true;
        assertEquals(HumanDesign.SOLAR, HumanDesign.mainBorrowed(b));
        assertEquals("your strategy: wait for the invitation", HumanDesign.typeLine(HumanDesign.PROJECTOR));
        // the Earth is always opposite the Sun
        HumanDesign.Now n = HumanDesign.now(null, 1798761600000L, false);
        assertEquals(HumanDesign.gate(n.lon[HumanDesign.SUN] + 180), n.gate[HumanDesign.EARTH]);
        assertEquals("⊕ " + n.gate[HumanDesign.EARTH] + "." + n.line[HumanDesign.EARTH], HumanDesign.earthShort(n));
    }

    @Test public void upcomingCalendarBars() {
        long birth = 631152000000L;                  // 1 Jan 1990, 00:00 UTC
        HumanDesign.Chart natal = HumanDesign.chart(birth);
        long from = 1798761600000L, to = from + 31 * DAY;   // Jan 2027
        HdCalendar.Result r = HdCalendar.compute(natal, from, to);
        // the Sun moves into a new gate about every 5 to 6 days
        assertTrue(r.sun.size() >= 4 && r.sun.size() <= 7);
        for (HdCalendar.Bar x : r.bars) {
            assertTrue(x.start >= from && x.end <= to && x.start < x.end);
            long mid = x.start + (x.end - x.start) / 2;
            boolean[] all = natal.gates.clone();
            for (int body : HdCalendar.BODIES) all[HumanDesign.gate(HumanDesign.longitude(body, mid))] = true;
            if (x.kind == HdCalendar.CHANNEL) {
                assertFalse(natal.channels[x.index]);       // never one you already have
                int a = HumanDesign.CHANNELS[x.index][0], b = HumanDesign.CHANNELS[x.index][1];
                assertTrue(all[a] && all[b]);
                assertEquals(natal.gates[a] || natal.gates[b], x.personal);
            } else {
                assertFalse(natal.centers[x.index]);        // never a center defined at birth
                assertTrue(HumanDesign.centers(HumanDesign.channels(all))[x.index]);
            }
        }
        // the same channel or center never has two bars at once
        for (HdCalendar.Bar x : r.bars) for (HdCalendar.Bar y : r.bars) {
            if (x == y || x.kind != y.kind || x.index != y.index) continue;
            assertTrue(x.end <= y.start || y.end <= x.start);
        }
        // with no birth chart, only the sky's own channels
        for (HdCalendar.Bar x : HdCalendar.compute(null, from, to).bars) assertFalse(x.personal);
    }

    /** The app's detailed bodygraph: every gate has its own spot, inside its center, with room for its number. */
    @Test public void detailedBodygraphPlacesEveryGate() {
        for (int g = 1; g <= 64; g++) {
            float[] a = HdBodygraph.GATE_POS[g];
            assertNotNull("gate " + g, a);
            assertTrue(a[0] > 0 && a[0] < HdBodygraph.W && a[1] > 0 && a[1] < HdBodygraph.H);
            for (int h = g + 1; h <= 64; h++) {
                float[] b = HdBodygraph.GATE_POS[h];
                assertTrue("gates " + g + " and " + h + " overlap", Math.hypot(a[0] - b[0], a[1] - b[1]) >= 13.2);
            }
        }
        // Each center's gates sit together: no gate is nearer another center's gates on average than its own
        // (a light check that no number was put in the wrong center)
        for (int c = 0; c < 9; c++) {
            float cx = 0, cy = 0;
            for (int g : HumanDesign.CENTER_GATES[c]) { cx += HdBodygraph.GATE_POS[g][0]; cy += HdBodygraph.GATE_POS[g][1]; }
            cx /= HumanDesign.CENTER_GATES[c].length;
            cy /= HumanDesign.CENTER_GATES[c].length;
            for (int g : HumanDesign.CENTER_GATES[c]) {
                float[] a = HdBodygraph.GATE_POS[g];
                assertTrue("gate " + g + " strays from " + HumanDesign.CENTERS[c], Math.hypot(a[0] - cx, a[1] - cy) < 50);
            }
        }
    }

    /** 0.53: the channels between two stacked centers run straight down, and the 10-20-34-57 tracks stay apart. */
    @Test public void detailedBodygraphIsStraightAndSpaced() {
        int[][] straight = {{64, 47}, {61, 24}, {63, 4}, {17, 62}, {43, 23}, {11, 56}, {31, 7}, {8, 1}, {33, 13},
                {15, 5}, {2, 14}, {46, 29}, {42, 53}, {3, 60}, {9, 52}};
        for (int[] ch : straight) {
            assertEquals("channel " + ch[0] + "-" + ch[1], HdBodygraph.GATE_POS[ch[0]][0], HdBodygraph.GATE_POS[ch[1]][0], 0.01);
        }
        // Throat to G, G to Sacral: the three tracks evenly spaced
        float[] x = {HdBodygraph.GATE_POS[31][0], HdBodygraph.GATE_POS[8][0], HdBodygraph.GATE_POS[33][0]};
        assertEquals(x[1] - x[0], x[2] - x[1], 0.01);
        // Charisma (20-34) swings out left of the G Center's corner (x 104); Awakening and Exploration keep clear of it
        float[][] charisma = HdBodygraph.route(20, 34), awakening = HdBodygraph.route(10, 20),
                exploration = HdBodygraph.route(10, 34);
        assertTrue(charisma.length > 2);
        for (float y = 238; y <= 286; y++) assertTrue("at " + y, xAt(awakening, y) - xAt(charisma, y) >= 8);
        for (float y = 300; y <= 368; y++) assertTrue("at " + y, xAt(exploration, y) - xAt(charisma, y) >= 8);
        // Left of the G Center's outline (its corner at x 104, y 292), with room to spare
        for (float y = 250; y <= 334; y++) assertTrue("at " + y, xAt(charisma, y) < 104 + Math.abs(y - 292) - 4);
        // A route read backwards is the same track
        float[][] back = HdBodygraph.route(34, 20);
        assertEquals(charisma[1][0], back[back.length - 2][0], 0.01);
        assertEquals(2, HdBodygraph.route(1, 8).length);
    }

    /** Where a track crosses height y (the track's bends joined by straight lines). */
    private static float xAt(float[][] pts, float y) {
        for (int i = 0; i + 1 < pts.length; i++) {
            float[] a = pts[i], b = pts[i + 1];
            if (a[1] != b[1] && y >= Math.min(a[1], b[1]) && y <= Math.max(a[1], b[1])) {
                return a[0] + (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]);
            }
        }
        return Float.NaN;
    }

    /** Each gate is off, natal, transit or both; a channel you complete with a transit defines its centers only with the sky. */
    @Test public void detailedBodygraphStates() {
        boolean[] natal = new boolean[65];
        natal[1] = true;                 // Inspiration 1-8 hangs at the G Center
        natal[20] = true;
        int[] sky = {8, 20, 0};
        int[] st = HdBodygraph.states(natal, sky);
        assertEquals(HdBodygraph.NATAL, st[1]);
        assertEquals(HdBodygraph.TRANSIT, st[8]);
        assertEquals(HdBodygraph.BOTH, st[20]);
        assertEquals(HdBodygraph.OFF, st[2]);
        boolean[][] ce = HdBodygraph.centers(natal, sky);
        assertFalse(ce[0][HumanDesign.G] || ce[0][HumanDesign.THROAT]);
        assertTrue(ce[1][HumanDesign.G] && ce[1][HumanDesign.THROAT]);
        assertEquals(HdBodygraph.NATAL, HdBodygraph.states(natal, null)[1]);
        assertEquals(HdBodygraph.TRANSIT, HdBodygraph.states(null, sky)[8]);
    }
}
