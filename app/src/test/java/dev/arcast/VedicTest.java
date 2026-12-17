package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Vedic rules: Panchang limbs, nakshatra and tara, Chandra bala, vedha, dasha, Rahu Kaal, bindus. */
public class VedicTest {

    private static final long HOUR = 3_600_000L;
    private static final double YEAR = 365.25 * 24 * HOUR;

    @Test public void tithiYogaKarana() {
        // Moon 100° ahead of the Sun: Shukla Navami, a Rikta tithi
        assertEquals(9, Vedic.tithi(10, 110));
        assertEquals("Shukla", Vedic.paksha(9));
        assertEquals("Navami", Vedic.tithiName(9));
        assertTrue(Vedic.tithiAvoided(9));
        assertFalse(Vedic.tithiAvoided(10));
        // Krishna paksha and Amavasya
        assertEquals(16, Vedic.tithi(0, 181));
        assertEquals("Krishna", Vedic.paksha(16));
        assertEquals(30, Vedic.tithi(0, 359));
        assertTrue(Vedic.tithiAvoided(30));
        // Sun 250 + Moon 140 = 390 → 30°: Ayushman, the 3rd yoga
        assertEquals(3, Vedic.yoga(250, 140));
        assertEquals("Ayushman", Vedic.YOGAS[2]);
        assertFalse(Vedic.yogaAvoided(3));
        assertTrue(Vedic.yogaAvoided(17));      // Vyatipata
        assertTrue(Vedic.yogaAvoided(27));      // Vaidhriti
        // Gap 86°: the 15th karana, Vishti
        assertEquals(15, Vedic.karana(0, 86));
        assertEquals("Vishti", Vedic.karanaName(15));
        assertTrue(Vedic.karanaAvoided(15));
        assertEquals("Kimstughna", Vedic.karanaName(1));
        assertEquals("Bava", Vedic.karanaName(2));
        assertEquals("Naga", Vedic.karanaName(60));
        assertFalse(Vedic.karanaAvoided(58));   // Shakuni is a fixed karana, not Vishti
    }

    @Test public void nakshatraAndTara() {
        // Moon at 15° sidereal Aries: Bharani, ruled by Venus
        assertEquals(1, Vedic.nakshatra(15));
        assertEquals("Bharani", Ephemeris.NAKSHATRAS[Vedic.nakshatra(15)]);
        assertEquals(Ephemeris.VENUS, Vedic.nakshatraLord(1));
        // 20° Taurus: Rohini, ruled by the Moon
        assertEquals(3, Vedic.nakshatra(50));
        assertEquals(Ephemeris.MOON, Vedic.nakshatraLord(3));
        assertEquals(26, Vedic.nakshatra(359.9));
        assertEquals(1, Vedic.pada(0.1));
        assertEquals(4, Vedic.pada(13));
        // Tara: birth Bharani, today Bharani = Janma; Krittika = Sampat; Rohini = Vipat
        assertEquals(1, Vedic.tara(1, 1));
        assertEquals(2, Vedic.tara(1, 2));
        assertEquals(3, Vedic.tara(1, 3));
        assertTrue(Vedic.taraBad(3));
        assertEquals("Sampat", Vedic.TARAS[1]);
        // Counting wraps past Revati: birth Revati (26), today Ashwini (0) = 2nd
        assertEquals(2, Vedic.tara(26, 0));
        // 10th from birth starts the second round of nine
        assertEquals(1, Vedic.tara(0, 9));
    }

    @Test public void chandraBala() {
        assertTrue(Vedic.chandraBalaGood(1));
        assertTrue(Vedic.chandraBalaGood(11));
        assertFalse(Vedic.chandraBalaGood(8));     // Chandrashtama
        assertFalse(Vedic.chandraBalaGood(12));
        assertEquals(8, Vedic.house(5, 0));         // Moon in Virgo, today's Moon in Aries
    }

    @Test public void vedhaBlocksAndExemptions() {
        int[] h = new int[Ephemeris.BODIES];
        // Saturn 3rd from the Moon with the Sun in the 12th: not blocked (Sun-Saturn are exempt)
        h[Ephemeris.SATURN] = 3;
        h[Ephemeris.SUN] = 12;
        assertNull(Vedic.vedha(Ephemeris.SATURN, h));
        // ...but Mars in the 12th blocks it
        h[Ephemeris.MARS] = 12;
        Vedic.Block b = Vedic.vedha(Ephemeris.SATURN, h);
        assertNotNull(b);
        assertEquals(Ephemeris.MARS, b.by);
        assertEquals(12, b.house);
        assertFalse(b.vipareeta);
        // Moon and Mercury don't block each other: Moon 1st, Mercury 5th
        int[] m = new int[Ephemeris.BODIES];
        m[Ephemeris.MOON] = 1;
        m[Ephemeris.MERCURY] = 5;
        assertNull(Vedic.vedha(Ephemeris.MOON, m));
        // Jupiter in the 11th, blocked by anything in the 8th
        int[] j = new int[Ephemeris.BODIES];
        j[Ephemeris.JUPITER] = 11;
        j[Ephemeris.VENUS] = 8;
        assertEquals(Ephemeris.VENUS, Vedic.vedha(Ephemeris.JUPITER, j).by);
        // Vipareeta: Saturn in the 12th (weak) with Jupiter in the 3rd
        int[] v = new int[Ephemeris.BODIES];
        v[Ephemeris.SATURN] = 12;
        v[Ephemeris.JUPITER] = 3;
        Vedic.Block vb = Vedic.vedha(Ephemeris.SATURN, v);
        assertNotNull(vb);
        assertTrue(vb.vipareeta);
        assertEquals(Ephemeris.JUPITER, vb.by);
        assertEquals(3, vb.house);
        // A weak house with nothing in the matching good house: nothing to report
        v[Ephemeris.JUPITER] = 4;
        assertNull(Vedic.vedha(Ephemeris.SATURN, v));
    }

    @Test public void dashaFromTheNatalMoon() {
        long birth = 0L;
        // Moon at 20° Taurus (50° sidereal): Rohini, Moon dasha with a quarter (2.5 years) left
        Vedic.Dasha d = Vedic.dasha(50, birth, birth);
        assertEquals(Ephemeris.MOON, d.md);
        assertEquals(2.5, (d.mdEnd - birth) / YEAR, 1e-6);
        // At birth: Moon–Ketu with 4 months left, then Venus (20 months), then Sun (6 months)
        assertEquals(Ephemeris.KETU, d.ad);
        assertEquals(4.0, (d.adEnd - birth) / YEAR * 12, 1e-4);
        Vedic.Dasha v = Vedic.dasha(50, birth, d.adEnd + HOUR);
        assertEquals(Ephemeris.VENUS, v.ad);
        assertEquals(20.0, (v.adEnd - v.adStart) / YEAR * 12, 1e-4);
        Vedic.Dasha s = Vedic.dasha(50, birth, v.adEnd + HOUR);
        assertEquals(Ephemeris.SUN, s.ad);
        assertEquals(6.0, (s.adEnd - s.adStart) / YEAR * 12, 1e-4);
        // After the Moon dasha comes Mars for 7 years, starting with Mars–Mars
        Vedic.Dasha m = Vedic.dasha(50, birth, d.mdEnd + HOUR);
        assertEquals(Ephemeris.MARS, m.md);
        assertEquals(Ephemeris.MARS, m.ad);
        assertEquals(7.0, (m.mdEnd - m.mdStart) / YEAR, 1e-6);
        // Moon at 15° Aries (Bharani): Venus dasha
        assertEquals(Ephemeris.VENUS, Vedic.dasha(15, birth, birth).md);
    }

    @Test public void rahuKaalByWeekday() {
        long rise = 6 * HOUR, set = 18 * HOUR;     // 12 hours of daylight: eighths of 1.5 hours
        long[] mon = Vedic.rahuKaal(rise, set, 1);
        assertEquals(7 * HOUR + HOUR / 2, mon[0]);   // 7:30
        assertEquals(9 * HOUR, mon[1]);              // 9:00
        long[] sat = Vedic.rahuKaal(rise, set, 6);
        assertEquals(9 * HOUR, sat[0]);              // 9:00–10:30
        long[] sun = Vedic.rahuKaal(rise, set, 0);
        assertEquals(16 * HOUR + HOUR / 2, sun[0]);  // 16:30–18:00
        assertEquals(set, sun[1]);
        long[] thu = Vedic.rahuKaal(rise, set, 4);
        assertEquals(13 * HOUR + HOUR / 2, thu[0]);  // 13:30–15:00
        // Abhijit: the 8th of 15 daytime muhurtas, 48 minutes around noon here
        long[] ab = Vedic.abhijit(rise, set);
        assertEquals(11 * HOUR + 36 * 60_000L, ab[0]);
        assertEquals(12 * HOUR + 24 * 60_000L, ab[1]);
    }

    @Test public void choghadiyaOrder() {
        // Sunday day starts with Udveg, Monday with Amrit; Sunday night with Shubh
        assertEquals("Udveg", Vedic.CHOGHADIYA[Vedic.choghadiya(0, false, 0)]);
        assertEquals("Amrit", Vedic.CHOGHADIYA[Vedic.choghadiya(1, false, 0)]);
        assertEquals("Udveg", Vedic.CHOGHADIYA[Vedic.choghadiya(0, false, 7)]);
        assertEquals("Shubh", Vedic.CHOGHADIYA[Vedic.choghadiya(0, true, 0)]);
        assertEquals("Char", Vedic.CHOGHADIYA[Vedic.choghadiya(1, true, 0)]);
        assertTrue(Vedic.choghadiyaBad(Vedic.choghadiya(0, false, 0)));
    }

    @Test public void ashtakavargaBindus() {
        // Sun Aries, Moon Virgo, Mars Capricorn, Mercury Pisces, Jupiter Cancer, Venus Taurus,
        // Saturn Aquarius, Lagna Leo
        int[] natal = {0, 5, 9, 11, 3, 1, 10, 4};
        assertEquals(3, Vedic.bindus(Ephemeris.SUN, 4, natal));     // Sun in Leo
        assertEquals(4, Vedic.bindus(Ephemeris.SUN, 9, natal));     // Sun in Capricorn
        assertEquals(-1, Vedic.bindus(Ephemeris.NODE, 0, natal));
        // Each planet's bindus over the 12 signs total 48, 49, 39, 54, 56, 52, 39 (337 in all)
        int[] bodies = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY, Ephemeris.JUPITER,
                Ephemeris.VENUS, Ephemeris.SATURN};
        int[] totals = {48, 49, 39, 54, 56, 52, 39};
        int all = 0;
        for (int i = 0; i < bodies.length; i++) {
            int n = 0;
            for (int sign = 0; sign < 12; sign++) n += Vedic.bindus(bodies[i], sign, natal);
            assertEquals(totals[i], n);
            all += n;
        }
        assertEquals(337, all);
    }

    @Test public void goodHousesAndSadeSati() {
        assertTrue(Vedic.good(Ephemeris.JUPITER, 11));
        assertFalse(Vedic.good(Ephemeris.SATURN, 8));
        assertTrue(Vedic.good(Ephemeris.NODE, 3));
        assertEquals(1, Vedic.sadeSati(12));
        assertEquals(2, Vedic.sadeSati(1));
        assertEquals(3, Vedic.sadeSati(2));
        assertEquals(0, Vedic.sadeSati(3));
        assertEquals(1, Vedic.house(4, 4));
        assertEquals(12, Vedic.house(4, 3));
    }

    @Test public void panchangEndTimesAreBoundaries() {
        long now = 1_765_000_000_000L;
        Vedic.Panchang p = Vedic.panchang(now, 0, 50, 14.6, 121.0);
        assertTrue(p.tithiEnd > now && p.tithiEnd < now + 2 * 24 * HOUR);
        assertTrue(p.nakEnd > now);
        double[] before = Vedic.sunMoon(p.tithiEnd - 60_000L, 0), after = Vedic.sunMoon(p.tithiEnd + 60_000L, 0);
        assertEquals(p.tithi, Vedic.tithi(before[0], before[1]));
        assertEquals(p.tithi % 30 + 1, Vedic.tithi(after[0], after[1]));
        assertNotNull(p.rahu);
        assertTrue(p.rahu[1] > now);
        assertTrue(p.tara >= 1 && p.tara <= 9);
        assertTrue(p.chog >= 0);
    }
}
