package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** 0.54: the outer planets' sign changes, marked on the calendars. */
public class OuterIngressTest {
    private static final long DAY = 86_400_000L;
    private static final long FROM = java.time.Instant.parse("2025-01-01T00:00:00Z").toEpochMilli(),
            TO = java.time.Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();

    private static long at(String iso) { return java.time.Instant.parse(iso).toEpochMilli(); }

    private static List<Sky.Event> of(List<Sky.Event> all, int body) {
        List<Sky.Event> out = new ArrayList<>();
        for (Sky.Event e : all) if (e.body == body) out.add(e);
        return out;
    }

    @Test public void findsThe2025SignChangesWithRetrogradeReentries() {
        Settings s = new Settings();
        s.outerPlanets = true;
        List<Sky.Event> all = Sky.outerIngresses(s, FROM, TO);
        for (Sky.Event e : all) {
            assertTrue(Sky.outerIngress(e));
            assertTrue(e.body >= Ephemeris.JUPITER && e.body <= Ephemeris.PLUTO);
        }
        // Saturn into Aries on May 25, then back into Pisces, retrograde, on Sep 1
        List<Sky.Event> sat = of(all, Ephemeris.SATURN);
        assertEquals(2, sat.size());
        assertEquals(0, sat.get(0).sign);
        assertFalse(sat.get(0).retro);
        assertTrue(Math.abs(sat.get(0).time - at("2025-05-25T03:35:00Z")) < 2 * DAY);
        assertEquals(11, sat.get(1).sign);
        assertTrue(sat.get(1).retro);
        assertTrue(Math.abs(sat.get(1).time - at("2025-09-01T09:06:00Z")) < 2 * DAY);
        // Jupiter into Cancer on Jun 9; Neptune into Aries on Mar 30; Uranus into Gemini on Jul 7
        List<Sky.Event> jup = of(all, Ephemeris.JUPITER);
        assertEquals(1, jup.size());
        assertEquals(3, jup.get(0).sign);
        assertTrue(Math.abs(jup.get(0).time - at("2025-06-09T21:00:00Z")) < 2 * DAY);
        assertTrue(Math.abs(of(all, Ephemeris.NEPTUNE).get(0).time - at("2025-03-30T12:00:00Z")) < 2 * DAY);
        assertTrue(Math.abs(of(all, Ephemeris.URANUS).get(0).time - at("2025-07-07T08:00:00Z")) < 2 * DAY);
        // Sorted by time
        for (int i = 1; i < all.size(); i++) assertTrue(all.get(i - 1).time <= all.get(i).time);
    }

    @Test public void calendarShowsThemFirstAndInAccent() {
        Sky.Event ing = new Sky.Event();
        ing.type = Sky.INGRESS;
        ing.body = Ephemeris.SATURN;
        ing.sign = 0;
        Sky.Event full = new Sky.Event();
        full.type = Sky.FULL_MOON;
        Sky.Event sun = new Sky.Event();
        sun.type = Sky.INGRESS;
        sun.body = Ephemeris.SUN;
        sun.sign = 3;
        List<Sky.Event> day = new ArrayList<>();
        day.add(full);
        day.add(sun);
        day.add(ing);
        assertTrue(UpcomingTab.topSky(day) == ing);
        assertTrue(UpcomingTab.strong(ing));
        assertFalse(UpcomingTab.strong(sun));
        assertEquals(Ephemeris.GLYPHS[Ephemeris.SATURN] + "→" + Ephemeris.SIGN_GLYPHS[0], UpcomingTab.mark(ing));
        assertFalse(Sky.outerIngress(sun));
    }
}
