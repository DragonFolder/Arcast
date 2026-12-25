package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Gene Keys mode (AidaKaze): the wording table, the profile from the HD chart, the advice and the cards. */
public class GeneKeysTest {

    @Test public void everyKeyHasItsThreeWords() {
        assertEquals(65, GeneKeysText.SHADOW.length);
        assertEquals(65, GeneKeysText.GIFT.length);
        assertEquals(65, GeneKeysText.SIDDHI.length);
        for (int k = 1; k <= 64; k++) {
            assertTrue("shadow " + k, !GeneKeysText.SHADOW[k].isEmpty());
            assertTrue("gift " + k, !GeneKeysText.GIFT[k].isEmpty());
            assertTrue("siddhi " + k, !GeneKeysText.SIDDHI[k].isEmpty());
        }
        assertEquals("Self-Obsession", GeneKeys.shadow(10));
        assertEquals("Naturalness", GeneKeys.gift(10));
        assertEquals("Being", GeneKeys.siddhi(10));
        assertEquals("Imagination", GeneKeys.gift(64));
        assertEquals("Key 10.6", GeneKeys.keyLine(10, 6));
    }

    /** Life's Work and Evolution from the Personality Sun and Earth, Radiance and Purpose from the Design's. */
    @Test public void profileComesFromTheChart() {
        long birth = java.time.ZonedDateTime.of(1990, 6, 15, 8, 30, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli();
        HumanDesign.Chart c = HumanDesign.chart(birth);
        GeneKeys.Profile p = GeneKeys.profile(c);
        assertEquals(c.pGate[HumanDesign.SUN], p.key[GeneKeys.LIFES_WORK]);
        assertEquals(c.pGate[HumanDesign.EARTH], p.key[GeneKeys.EVOLUTION]);
        assertEquals(c.dGate[HumanDesign.SUN], p.key[GeneKeys.RADIANCE]);
        assertEquals(c.dGate[HumanDesign.EARTH], p.key[GeneKeys.PURPOSE]);
        for (int i = 0; i < 4; i++) {
            assertTrue(p.key[i] >= 1 && p.key[i] <= 64);
            assertTrue(p.line[i] >= 1 && p.line[i] <= 6);
            int at = p.sphereOf(p.key[i]);
            assertTrue(at >= 0 && at <= i);
        }
        assertEquals(-1, p.sphereOf(0));
        assertNull(GeneKeys.profile(null));
    }

    @Test public void adviceAndCards() {
        GeneKeys.Profile p = new GeneKeys.Profile();
        p.key[GeneKeys.LIFES_WORK] = 10;
        assertEquals("Catch yourself in self-obsession and lean into naturalness. The Sun is on your Life's Work key this week.",
                GeneKeys.advice(10, 53, p));
        assertEquals("Catch yourself in entropy and lean into freshness. Today's mood leans toward expansion.",
                GeneKeys.advice(1, 53, p));
        assertNotNull(Plain.explain("gkkey:10"));
        assertEquals("Key 10 · Naturalness", Plain.explain("gkkey:10").title);
        assertEquals("Life's Work", Plain.explain("gksphere:0").title);
        assertNotNull(Plain.explain("gkline:6"));
        assertNotNull(Plain.explain("gkmoon"));
        assertNull(Plain.explain("gkkey:65"));
        for (int k = 1; k <= 64; k++) {
            for (int m = 1; m <= 64; m++) assertTrue(GeneKeys.advice(k, m, null).length() <= 130);
        }
    }

    @Test public void geneKeysIsItsOwnSystem() {
        assertEquals("Gene Keys", Settings.SYSTEM_NAMES[Settings.SYSTEM_GK]);
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.COLORS.length);
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.LINES.length);
        Settings s = new Settings();
        s.gkActive = true;
        assertEquals(Settings.SYSTEM_GK, s.system());
        assertTrue(s.notAstrology());
    }
}
