package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.Test;

/** 0.45: birth time zones, polar day times, whole-sign drishti, profections, progressions, Reflectors. */
public class Release045Test {
    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    private static long utc(int y, int mo, int d, int h, int mi) {
        return LocalDateTime.of(y, mo, d, h, mi).toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static double sep(double a, double b) {
        double d = Math.abs(((a - b) % 360 + 360) % 360);
        return d > 180 ? 360 - d : d;
    }

    // ---------- birth time zones ----------

    @Test public void historicalOffsetAndDaylightSaving() {
        // New York in July 1990: daylight saving, UTC−4
        BirthZone.Result r = BirthZone.resolve(1990, 7, 4, 12, 0, "America/New_York", -74.0);
        assertEquals(BirthZone.OK, r.kind);
        assertEquals(-4 * 3600, r.offsetSec);
        assertTrue(r.dst);
        assertEquals(utc(1990, 7, 4, 16, 0), r.utc);
        // Manila during the Second World War kept Tokyo time, UTC+9
        r = BirthZone.resolve(1943, 6, 1, 12, 0, "Asia/Manila", 121.0);
        assertEquals(9 * 3600, r.offsetSec);
        // And UTC+8 in a winter with no daylight saving
        r = BirthZone.resolve(1990, 1, 15, 12, 0, "Asia/Manila", 121.0);
        assertEquals(8 * 3600, r.offsetSec);
        assertFalse(r.dst);
        // Manila before 1899 kept mean time: at 121°E that's UTC+8:04
        r = BirthZone.resolve(1880, 1, 15, 12, 0, "Asia/Manila", 121.0);
        assertEquals(BirthZone.LMT, r.kind);
        assertEquals(121 * 240, r.offsetSec);
        // British Standard Time: the UK stayed on UTC+1 through the winter of 1969
        r = BirthZone.resolve(1969, 12, 25, 12, 0, "Europe/London", -0.1);
        assertEquals(3600, r.offsetSec);
    }

    @Test public void skippedAndRepeatedHours() {
        // 2:30 AM on 14 Mar 2021 didn't exist in New York: read as 3:30 AM EDT
        BirthZone.Result r = BirthZone.resolve(2021, 3, 14, 2, 30, "America/New_York", -74.0);
        assertEquals(BirthZone.GAP, r.kind);
        assertEquals(3, r.shiftedTo.getHour());
        assertEquals(utc(2021, 3, 14, 7, 30), r.utc);
        // 1:30 AM on 7 Nov 2021 happened twice: the first one, EDT (UTC−4)
        r = BirthZone.resolve(2021, 11, 7, 1, 30, "America/New_York", -74.0);
        assertEquals(BirthZone.OVERLAP, r.kind);
        assertEquals(-4 * 3600, r.offsetSec);
        assertEquals(utc(2021, 11, 7, 5, 30), r.utc);
        assertNotNull(BirthZone.describe(r));
    }

    /**
     * A known chart: Albert Einstein, 14 Mar 1879, 11:30 local mean time, Ulm (48°24′N, 10°00′E),
     * rated AA. Germany had no standard time yet, so it's local mean time at Ulm (UTC+0:40), not
     * Berlin's (UTC+0:53). Published: Moon 14°31′ Sagittarius, Ascendant 11°38′ Cancer.
     */
    @Test public void knownChartBeforeStandardTime() {
        BirthZone.Result r = BirthZone.resolve(1879, 3, 14, 11, 30, "Europe/Berlin", 10.0);
        assertEquals(BirthZone.LMT, r.kind);
        assertEquals(40 * 60, r.offsetSec);
        assertEquals(utc(1879, 3, 14, 10, 50), r.utc);
        double[] p = Ephemeris.positions(r.utc);
        assertTrue("Moon " + p[Ephemeris.MOON], sep(p[Ephemeris.MOON], 240 + 14 + 31 / 60.0) < 0.2);
        assertTrue("Sun " + p[Ephemeris.SUN], sep(p[Ephemeris.SUN], 330 + 23 + 30 / 60.0) < 0.1);
        double asc = Ephemeris.angles(r.utc, 48.4, 10.0)[0];
        assertTrue("Asc " + asc, sep(asc, 90 + 11 + 38 / 60.0) < 0.5);
        // Without the birthplace it falls back to the zone city's local mean time
        BirthZone.Result city = BirthZone.resolve(1879, 3, 14, 11, 30, "Europe/Berlin", Double.NaN);
        assertEquals(BirthZone.LMT, city.kind);
        assertTrue(Math.abs(city.offsetSec - 3208) < 60);
    }

    @Test public void offsetText() {
        assertEquals("UTC+08:00", BirthZone.offset(8 * 3600));
        assertEquals("UTC−04:00", BirthZone.offset(-4 * 3600));
        assertEquals("UTC+00:40", BirthZone.offset(2400));
    }

    // ---------- near the poles ----------

    @Test public void polarNightFallsBackToSixToSix() {
        // Tromsø in December: polar night, no sunrise
        double lat = 69.65, lon = 18.96;
        long now = utc(2026, 12, 18, 10, 0);
        Sky.Hour h = Sky.planetaryHour(now, lat, lon);
        assertNotNull(h);
        assertTrue(h.fixed);
        assertEquals(12 * HOUR, h.sunset - h.sunrise);
        // 6 AM local mean time at 18.96°E is 04:44 UTC
        long shift = Math.round(lon * 240_000.0);
        assertEquals(0, ((h.sunrise + shift) % DAY + DAY) % DAY - 6 * HOUR);
        assertTrue(h.sunrise <= now && now < h.sunrise + DAY);
        assertTrue(h.number >= 1 && h.number <= 24);
        Vedic.Panchang p = Vedic.panchang(now, 0, Double.NaN, lat, lon);
        assertNotNull(p.hour);
        assertTrue(p.fixedDay);
        assertNotNull(p.rahu);
        assertTrue(p.rahu[1] - p.rahu[0] > 0);
        // Midnight Sun in June too
        assertTrue(Sky.planetaryHour(utc(2026, 6, 21, 10, 0), lat, lon).fixed);
        // And a normal day elsewhere uses real sunrise
        assertFalse(Sky.planetaryHour(now, 14.6, 121.0).fixed);
    }

    // ---------- whole-sign drishti ----------

    @Test public void wholeSignSees() {
        // Mars at 10° Aries: its 4th aspect falls on Cancer, the whole sign
        assertTrue(TransitEngine.seesSign(10, 91, TransitEngine.V_4TH));
        assertTrue(TransitEngine.seesSign(10, 119, TransitEngine.V_4TH));
        assertFalse(TransitEngine.seesSign(10, 121, TransitEngine.V_4TH));
        // 7th: the opposite sign; conjunction: the same sign, whatever the degree
        assertTrue(TransitEngine.seesSign(29, 181, TransitEngine.V_7TH));
        assertTrue(TransitEngine.seesSign(1, 29, 0));
        assertFalse(TransitEngine.seesSign(29, 31, 0));
        // Saturn's 10th from Pisces is Sagittarius
        assertTrue(TransitEngine.seesSign(345, 250, TransitEngine.V_10TH));
    }

    // ---------- profections and progressions ----------

    @Test public void profection() {
        // Aquarius rising, age 30: the 7th house, Leo, ruled by the Sun
        Dispositor.Profection p = Dispositor.profection(LocalDate.of(1996, 1, 1), LocalDate.of(2026, 12, 18), 305);
        assertEquals(30, p.age);
        assertEquals(7, p.house);
        assertEquals(4, p.sign);
        assertEquals(Ephemeris.SUN, p.lord);
        // The day before the 31st birthday is still age 30; the birthday moves on to the 8th
        assertEquals(8, Dispositor.profection(LocalDate.of(1996, 1, 1), LocalDate.of(2027, 1, 1), 305).house);
        // Age 0 is the 1st house, the Ascendant's own sign
        Dispositor.Profection b = Dispositor.profection(LocalDate.of(1996, 1, 1), LocalDate.of(1996, 6, 1), 305);
        assertEquals(1, b.house);
        assertEquals(Ephemeris.SATURN, b.lord);
    }

    @Test public void progressedDayForAYear() {
        // Born 1 Jan 1996, 30 years on: the sky of about 31 Jan 1996
        long birth = utc(1996, 1, 1, 0, 0);
        long t = Progressions.progressedTime(birth, utc(2026, 1, 1, 0, 0));
        assertTrue(Math.abs(t - utc(1996, 1, 31, 0, 0)) < DAY / 4);
    }

    // ---------- Human Design samples and the Reflector cycle ----------

    @Test public void sampleChartsHaveTheirTypes() {
        for (int i = 0; i < HumanDesign.SAMPLE_UTC.length; i++) {
            assertEquals("sample " + i, i, HumanDesign.chart(HumanDesign.SAMPLE_UTC[i]).type);
        }
    }

    @Test public void reflectorCycle() {
        HumanDesign.Chart c = HumanDesign.chart(HumanDesign.SAMPLE_UTC[HumanDesign.REFLECTOR]);
        // The Moon on a gate they already have completes nothing for a Reflector
        boolean any = false;
        for (int g = 1; g <= 64; g++) {
            int k = Reflector.count(Reflector.moonCenters(c, g));
            if (c.gates[g]) assertEquals("gate " + g, 0, k);
            if (k > 0) { any = true; assertTrue(k >= 2); }
        }
        assertTrue(any);
        long now = utc(2026, 12, 18, 0, 0);
        Reflector.Cycle y = Reflector.current(c, 0, now);
        assertTrue(y.today >= 0 && y.today < Reflector.DAYS);
        double days = (y.end - y.start) / (double) DAY;
        assertTrue("cycle " + days, days > 27 && days < 28);
        assertTrue(y.max > 0);
        // The cycle starts when the Moon comes back to the birth Moon
        assertTrue(sep(HumanDesign.longitude(HumanDesign.MOON, y.start), c.pMoonLon) < 0.05);
        // A decision cycle runs 28 ticks from its own start
        Reflector.Cycle d = Reflector.current(c, now - 3 * DAY, now);
        assertEquals(now - 3 * DAY, d.start);
        assertTrue(d.today >= 2 && d.today <= 3);
        assertNotNull(Reflector.steadiness(d, d.today));
    }
}
