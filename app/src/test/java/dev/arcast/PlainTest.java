package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 0.51: plain labels, the term explainers and the advice lines. */
public class PlainTest {

    private static int channel(int a, int b) {
        for (int i = 0; i < HumanDesign.CHANNELS.length; i++) {
            int[] c = HumanDesign.CHANNELS[i];
            if ((c[0] == a && c[1] == b) || (c[0] == b && c[1] == a)) return i;
        }
        return -1;
    }

    /** The sketch's examples for Dec 25 come out word for word (or near it). */
    @Test public void adviceMatchesTheSketch() {
        // Direct Wealth on a Receive day
        assertEquals("Chase money owed to you. Say no to loans, even to friends.", Plain.baziDay(5, 9, false, false));
        // Eating God month with the month's branch clashing yours
        assertEquals("Make and share your work. Expect restlessness until Minor Cold on Jan 5.",
                Plain.baziSeason(2, true, false, "Minor Cold on Jan 5"));
        // Manifestor with a borrowed Sacral, Moon gate till 14:40
        assertEquals("Start something small before 14:40, and tell people first. Stop before you're tired.",
                Plain.hdDay(HumanDesign.MANIFESTOR, HumanDesign.SACRAL, "14:40"));
        // Charisma 34–20 for months, Manifestor
        assertEquals("Months of extra drive. Use it, but don't promise more than you can keep up.",
                Plain.hdSky(HumanDesign.MANIFESTOR, channel(20, 34), 150L * 86_400_000L));
        // Uranus (2nd house) trine natal Mercury (6th house)
        assertEquals("A sudden idea about money or tools can make your daily work easier. Write it down.",
                Plain.western(Ephemeris.URANUS, 3, Ephemeris.MERCURY, 2, 6));
        // 7th from the Moon and 11th from the Lagna, both good
        assertEquals("Gains come through people you know and partners. Reach out.",
                Plain.vedicSky(7, true, 11, true, Ephemeris.MERCURY));
        // Janma tara with a low Chandra bala
        assertEquals("A quiet, personal day. Keep launches small and rest early.", Plain.panchang(1, false, false, false));
    }

    /** A clash or a bad day changes the second sentence; no chart leaves only what needs none. */
    @Test public void adviceFollowsTheDay() {
        assertEquals("Chase money owed to you. Expect friction, and leave room in your plans.", Plain.baziDay(5, 9, true, false));
        assertEquals("Chase money owed to you. Expect push-back, and stay calm.", Plain.baziDay(5, 9, false, true));
        assertTrue(Plain.baziDay(-1, 9, false, false).startsWith("Good for collecting."));
        assertNull(Plain.baziSeason(-1, false, false, ""));
        assertNull(Plain.hdDay(-1, -1, null));
        assertNull(Plain.hdSky(-1, -1, 0));
        assertEquals("Make and share your work.", Plain.baziSeason(2, false, false, "Minor Cold on Jan 5"));
        assertEquals("A steady, easy day. Hold off on new starts.", Plain.panchang(4, true, true, false));
        assertEquals("A steady, easy day. Good for new starts, outside Rahu Kaal.", Plain.panchang(4, true, false, true));
        assertEquals("Hold off on new starts.", Plain.panchang(-1, false, true, false));
        assertTrue(Plain.western(Ephemeris.SATURN, 2, Ephemeris.SUN, 10, 0).contains("may stir friction in your sense of self"));
        assertTrue(Plain.western(Ephemeris.MARS, 4, Ephemeris.VENUS, 0, 7).contains("may pull against your partnerships"));
        assertTrue(Plain.vedicSky(8, false, -1, false, Ephemeris.SATURN).startsWith("Go easy with research."));
        assertEquals("Months", Plain.howLong(90L * 86_400_000L));
        assertEquals("A few hours", Plain.howLong(3 * 3_600_000L));
    }

    /** Every advice line stays short enough for a 2×2 widget's three lines. */
    @Test public void adviceStaysShort() {
        int max = 0;
        for (int g = -1; g < 10; g++) {
            for (int o = 0; o < 12; o++) {
                for (int k = 0; k < 3; k++) max = Math.max(max, Plain.baziDay(g, o, k == 1, k == 2).length());
            }
            if (g >= 0) max = Math.max(max, Plain.baziSeason(g, false, true, "Awakening of Insects on Mar 5").length());
        }
        for (int type = 0; type < 5; type++) {
            for (int cen = -1; cen < 9; cen++) max = Math.max(max, Plain.hdDay(type, cen, "10:40 PM").length());
            for (int ch = 0; ch < HumanDesign.CHANNELS.length; ch++) max = Math.max(max, Plain.hdSky(type, ch, 0).length());
        }
        for (int body : new int[]{Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MERCURY, Ephemeris.VENUS, Ephemeris.MARS,
                Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.URANUS, Ephemeris.NEPTUNE, Ephemeris.PLUTO,
                Ephemeris.CHIRON, Ephemeris.NODE}) {
            for (int asp = 0; asp < TransitEngine.ASPECT_NAMES.length; asp++) {
                for (int h = 0; h <= 12; h++) max = Math.max(max, Plain.western(body, asp, Ephemeris.MERCURY, h, h).length());
            }
        }
        for (int a = 1; a <= 12; a++) for (int b = 1; b <= 12; b++) {
            max = Math.max(max, Plain.vedicSky(a, true, b, true, Ephemeris.JUPITER).length());
            max = Math.max(max, Plain.vedicSky(a, false, b, false, Ephemeris.JUPITER).length());
        }
        for (int t = -1; t <= 9; t++) max = Math.max(max, Plain.panchang(t, false, false, true).length());
        assertTrue("longest advice is " + max, max <= 120);
    }

    /** Every term a widget can point to has a card with a title and two lines. */
    @Test public void everyTermHasAnExplainer() {
        java.util.List<String> keys = new java.util.ArrayList<>(java.util.Arrays.asList("dm", "term", "luck", "clash",
                "combine", "stemcombine", "stemclash", "phour", "busiest", "profection", "borrowed", "dasha", "dashalord",
                "moonhouse", "lagna", "bindu", "rahu", "chog", "hora"));
        for (int i = 0; i < 10; i++) keys.add("god:" + i);
        for (int i = 0; i < 12; i++) keys.add("officer:" + i);
        for (int i = 0; i < TransitEngine.ASPECT_NAMES.length; i++) keys.add("aspect:" + i);
        for (int i = 0; i < 5; i++) keys.add("type:" + i);
        for (int i = 0; i < HumanDesign.CHANNELS.length; i++) keys.add("channel:" + i);
        for (int i = 1; i <= 64; i++) { keys.add("sungate:" + i); keys.add("moongate:" + i); keys.add("earthgate:" + i); }
        for (int i = 0; i < 9; i++) keys.add("center:" + i);
        for (int i = 1; i <= 30; i++) keys.add("tithi:" + i);
        for (int i = 0; i < 27; i++) keys.add("nak:" + i);
        for (int i = 1; i <= 9; i++) keys.add("tara:" + i);
        for (int i = 1; i <= 12; i++) keys.add("cb:" + i);
        for (String k : keys) {
            Plain.Card c = Plain.explain(k);
            assertNotNull(k, c);
            assertFalse(k, c.title.isEmpty() || c.line1.isEmpty() || c.line2.isEmpty());
            assertTrue(k + ": " + c.line1, c.line1.length() <= 110);
            assertTrue(k + ": " + c.line2, c.line2.length() <= 110);
        }
        assertNull(Plain.explain("god:10"));
        assertNull(Plain.explain("nothing"));
        assertNull(Plain.explain(null));
    }

    /** Plain words line up with the real terms. */
    @Test public void plainLabels() {
        assertEquals(Bazi.TEN_GODS.length, Plain.TEN_GOD.length);
        assertEquals("Earned money", Plain.TEN_GOD[5]);
        assertEquals("Pressure", Plain.TEN_GOD[6]);
        assertEquals("Creating", Plain.TEN_GOD[2]);
        assertEquals(Vedic.TARAS.length, Plain.TARA.length);
        assertEquals("Your birth star", Plain.TARA[0]);
        assertEquals(TransitEngine.ASPECT_NAMES.length, Plain.ASPECT.length);
        assertEquals("flowing", Plain.ASPECT[3]);
        assertEquals("2nd lunar day", Plain.tithi(2));
        assertEquals("Full Moon", Plain.tithi(15));
        assertEquals("New Moon", Plain.tithi(30));
        assertEquals(Ephemeris.SIGN_GLYPHS[2] + " 2H money", ArcastWidget.caption(65, 2, true));
        assertEquals(Ephemeris.SIGN_GLYPHS[2] + " 2H", ArcastWidget.caption(65, 2, false));
    }

    /** The advice line comes right after the captions, before the event row (as sketched). */
    @Test public void westernAdviceFits() {
        ArcastWidget.Fit f = ArcastWidget.fit(170, 170, false, false, false, true, true);
        assertTrue(f.captions && f.advice);
        // On a 2×2 with the planetary hour the event row gives way to the advice
        ArcastWidget.Fit h = ArcastWidget.fit(170, 170, true, false, false, true, true);
        assertTrue(h.captions && h.advice);
        assertFalse(h.events);
        // Nothing to advise on: as before
        ArcastWidget.Fit q = ArcastWidget.fit(170, 170, false, false, false, true, false);
        assertFalse(q.advice);
        assertTrue(q.events);
        assertFalse(ArcastWidget.fit(110, 90, false, false, false, true, true).advice);
    }

    /** 0.53: the Western and HD Day widgets get one short sentence; the whole advice is on the tap card. */
    @Test public void shortAdviceFitsAndFullAdviceIsOnTheCard() {
        int longest = 0;
        for (int t = 0; t <= 14; t++) {
            for (int a = 0; a < TransitEngine.ASPECT_KIND.length; a++) {
                for (int h = -1; h <= 12; h++) {
                    String s = Plain.westernShort(t, a, 2, h);
                    longest = Math.max(longest, s.length());
                    assertTrue(s.endsWith("."));
                }
            }
        }
        assertTrue("longest Western advice: " + longest, longest <= 56);
        assertEquals("A dreamy mood may pull on your thinking.", Plain.westernShort(Ephemeris.NEPTUNE, 4, Ephemeris.MERCURY, -1));
        Plain.Card w = Plain.explain(Plain.westernKey(Ephemeris.NEPTUNE, 4, Ephemeris.MERCURY, 12, -1));
        assertNotNull(w);
        assertEquals(Plain.western(Ephemeris.NEPTUNE, 4, Ephemeris.MERCURY, 12, -1), w.line1);
        assertNull(Plain.explain("wadvice:1,2"));

        for (int type = 0; type < HumanDesign.TYPES.length; type++) {
            for (int cen = -1; cen < HumanDesign.CENTERS.length; cen++) {
                String s = Plain.hdDayShort(type, cen, "22:04");
                assertNotNull(s);
                assertTrue(s, s.length() <= 60);
                assertFalse(s, s.contains(". "));   // one sentence
                Plain.Card k = Plain.explain(Plain.hdDayKey(type, cen));
                assertNotNull(k);
                assertTrue(k.line1.contains(Plain.hdDayShort(type, cen, null)));
            }
        }
        assertEquals("Stop before you're tired.", Plain.hdDayShort(HumanDesign.MANIFESTOR, HumanDesign.SACRAL, "22:04"));
        assertEquals("Start something small before 22:04, and tell people first.",
                Plain.hdDayShort(HumanDesign.MANIFESTOR, -1, "22:04"));
        Plain.Card b = Plain.explain("hdborrow:" + (HumanDesign.SACRAL * 100 + 10));
        assertNotNull(b);
        assertTrue(b.line2.contains(HumanDesign.BODY_NAMES[10]));
        assertTrue(b.line2.contains("Sacral"));
    }

    /** 0.53: a widget hides its least useful rows, one at a time, before any line gets cut off. */
    @Test public void rowsGoBeforeWordsAreCut() {
        WidgetWrap.Line[] lines = {WidgetWrap.line(1, 1, 3), WidgetWrap.line(2, 1, 2)};
        // Room only once two rows are hidden: lines stay at their most
        int[] n = WidgetWrap.chooseWithDrops(lines, 3, (hide, x) -> hide >= 2);
        assertEquals(3, n[0]);
        assertEquals(2, n[1]);
        assertEquals(2, n[2]);
        // Fits as it is: nothing hidden
        n = WidgetWrap.chooseWithDrops(lines, 3, (hide, x) -> true);
        assertEquals(0, n[2]);
        // Too tight even with every row hidden: all hidden, then lines give lines back
        n = WidgetWrap.chooseWithDrops(lines, 2, (hide, x) -> hide == 2 && x[0] + x[1] <= 3);
        assertEquals(2, n[2]);
        assertTrue(n[0] + n[1] <= 3);
    }


    /** 0.54.1: the widget's size comes from the launcher's narrowest size, with a little kept back. */
    @Test public void widgetSizeIsReadSafely() {
        int[] p = WidgetWrap.portrait(new float[][]{{320.5f, 150f}, {165.9f, 190.2f}});
        assertEquals(165, p[0]);
        assertEquals(190, p[1]);
        assertNull(WidgetWrap.portrait(null));
        assertNull(WidgetWrap.portrait(new float[][]{{0, 0}}));
        int[] s = WidgetWrap.spare(170, 180);
        assertEquals(170 - WidgetWrap.SPARE_DP, s[0]);
        assertEquals(180 - WidgetWrap.SPARE_DP, s[1]);
        assertEquals(0, WidgetWrap.spare(0, 0)[0]);
    }

    /** 0.54.1: a widget's failure is noted in a line that says which widget, what went wrong and where. */
    @Test public void widgetErrorLine() {
        RuntimeException e = new IllegalStateException("boom");
        e.setStackTrace(new StackTraceElement[]{new StackTraceElement("android.widget.X", "a", "X.java", 1),
                new StackTraceElement("dev.arcast.HdWidgets", "day", "HdWidgets.java", 270)});
        String line = WidgetErrors.line("HD Day", 0, e);
        assertTrue(line, line.startsWith("HD Day · "));
        assertTrue(line, line.contains("IllegalStateException: boom"));
        assertTrue(line, line.endsWith("(HdWidgets.java:270)"));
    }
}
