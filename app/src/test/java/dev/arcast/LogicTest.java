package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

/** Rules that don't need reference data: decans, grouping order, planetary-hour order. */
public class LogicTest {

    @Test public void chaldeanDecans() {
        // Aries: Mars, Sun, Venus; Taurus: Mercury, Moon, Saturn; Pisces ends with Mars
        int[] expect = {Ephemeris.MARS, Ephemeris.SUN, Ephemeris.VENUS, Ephemeris.MERCURY, Ephemeris.MOON, Ephemeris.SATURN};
        for (int k = 0; k < expect.length; k++) {
            assertEquals(expect[k], Ephemeris.decanRuler(k * 10 + 5, Ephemeris.DECANS_CHALDEAN));
        }
        assertEquals(Ephemeris.MARS, Ephemeris.decanRuler(355, Ephemeris.DECANS_CHALDEAN));
    }

    @Test public void triplicityAndDrekkana() {
        // Scorpio's decans: Scorpio, Pisces, Cancer. Modern rulers: Pluto, Neptune, Moon; Vedic: Mars, Jupiter, Moon
        assertEquals(Ephemeris.PLUTO, Ephemeris.decanRuler(215, Ephemeris.DECANS_TRIPLICITY));
        assertEquals(Ephemeris.NEPTUNE, Ephemeris.decanRuler(225, Ephemeris.DECANS_TRIPLICITY));
        assertEquals(Ephemeris.MARS, Ephemeris.decanRuler(215, Ephemeris.DECANS_DREKKANA));
        assertEquals(Ephemeris.JUPITER, Ephemeris.decanRuler(225, Ephemeris.DECANS_DREKKANA));
        assertEquals(Ephemeris.MOON, Ephemeris.decanRuler(235, Ephemeris.DECANS_DREKKANA));
    }

    private static TransitEngine.Transit tr(int moving, int natal, double orb) {
        TransitEngine.Transit t = new TransitEngine.Transit();
        t.transiting = moving;
        t.natal = natal;
        t.orb = orb;
        return t;
    }

    @Test public void groupsBusiestFirstThenTightest() {
        List<TransitEngine.Transit> l = new ArrayList<>();
        l.add(tr(6, 4, 0.1));
        l.add(tr(5, 0, 0.2));
        l.add(tr(6, 1, 0.3));
        l.add(tr(9, 4, 0.4));
        l.add(tr(5, 3, 0.5));
        l.add(tr(6, 3, 0.6));
        l.add(tr(8, 0, 0.05));
        Collections.sort(l);
        List<List<TransitEngine.Transit>> byMoving = TransitEngine.group(l, false);
        assertEquals(6, byMoving.get(0).get(0).transiting);   // Saturn: 3 aspects
        assertEquals(5, byMoving.get(1).get(0).transiting);   // Jupiter: 2
        assertEquals(8, byMoving.get(2).get(0).transiting);   // Neptune: 1, tightest
        List<List<TransitEngine.Transit>> byNatal = TransitEngine.group(l, true);
        assertEquals(0, byNatal.get(0).get(0).natal);         // three groups of 2: tightest (0.05) first
        assertEquals(4, byNatal.get(1).get(0).natal);
        assertEquals(3, byNatal.get(2).get(0).natal);
    }

    @Test public void planetaryHoursFollowTheChaldeanOrder() {
        // The first hour of each day is the day's ruler; 24 hours later the next day's ruler comes up
        for (int day = 0; day < 7; day++) {
            int first = 0;
            for (int i = 0; i < 7; i++) if (Sky.CHALDEAN[i] == Sky.DAY_RULERS[day]) first = i;
            assertEquals(Sky.DAY_RULERS[(day + 1) % 7], Sky.CHALDEAN[(first + 24) % 7]);
        }
    }

    /** The widget's "exact …" and "until …" times agree with the Upcoming timeline's. */
    @Test public void widgetTimingMatchesTheTimeline() {
        Settings s = new Settings();
        s.year = 1990; s.month = 6; s.day = 15; s.hour = 12; s.minute = 0;
        s.zoneId = "Asia/Manila";
        s.recomputeUtc();
        s.latitude = 14.5995;
        s.longitude = 120.9842;
        long now = java.time.Instant.parse("2026-12-16T04:00:00Z").toEpochMilli();
        Forecast f = Forecast.make(s, now, 6);
        assertFalse(f.rows.isEmpty());
        List<Sky.Event> timeline = Sky.transits(s, now, now + 600 * Forecast.DAY);
        int checked = 0;
        for (Forecast.Row r : f.rows) {
            if (r.t.sky) continue;
            if (r.exactAt > 0) {
                assertTrue(r.t.title() + " exact", hasEvent(timeline, r, Sky.TRANSIT_EXACT, r.exactAt));
                checked++;
            }
            if (r.endsAt > 0 && Sky.slow(r.t.transiting)) {
                assertTrue(r.t.title() + " ends", hasEvent(timeline, r, Sky.TRANSIT_END, r.endsAt));
                checked++;
            }
        }
        assertTrue(checked > 0);
        for (Sky.Event e : f.coming) assertTrue(e.time >= now && e.time <= now + Forecast.WEEK);
    }

    private static boolean hasEvent(List<Sky.Event> timeline, Forecast.Row r, int type, long at) {
        for (Sky.Event e : timeline) {
            if (e.type == type && e.body == r.t.transiting && e.aspect == r.t.aspect && e.natal == r.t.natal
                    && Math.abs(e.time - at) < 5 * 60_000L) return true;
        }
        return false;
    }

    /** How many aspect rows fit in the widget at a given height (dp). */
    @Test public void widgetRowsFitTheHeight() {
        ArcastWidget.Fit big = ArcastWidget.fit(196);
        assertTrue(big.extras);
        assertEquals(5, big.rows);   // 20 padding + 22 header + 18 conditions + 5 × 22 + 22 "Next" = 192
        ArcastWidget.Fit small = ArcastWidget.fit(70);
        assertFalse(small.extras);
        assertEquals(1, small.rows);
        assertEquals(ArcastWidget.MAX_ROWS, ArcastWidget.fit(800).rows);
    }
}
