package dev.arcast;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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

    private static Settings sampleChart() {
        Settings s = new Settings();
        s.year = 1990; s.month = 6; s.day = 15; s.hour = 12; s.minute = 0;
        s.zoneId = "Asia/Manila";
        s.recomputeUtc();
        s.latitude = 14.5995;
        s.longitude = 120.9842;
        return s;
    }

    /**
     * The widget's big slot: the strongest live slow transit, with slower planets and personal
     * points outranking a slightly tighter orb; its "exact …" time agrees with the Upcoming timeline.
     */
    @Test public void widgetShowsTheStrongestLiveAspect() {
        Settings s = sampleChart();
        long now = java.time.Instant.parse("2026-12-16T05:30:00Z").toEpochMilli();
        Forecast f = Forecast.make(s, now);
        assertNotNull(f.top);
        TransitEngine.Transit t = f.top.t;
        // Saturn square natal Uranus, 0.21° and applying, beats Pluto square natal Mercury (1.14°)
        // and Venus sextile the Ascendant (0.79°)
        assertEquals(Ephemeris.SATURN, t.transiting);
        assertEquals(Ephemeris.URANUS, t.natal);
        assertTrue(Forecast.live(t));
        assertTrue(Forecast.slow(t));
        for (TransitEngine.Transit o : TransitEngine.find(s, now)) {
            if (Forecast.live(o) && Forecast.slow(o)) assertTrue(o.title(), Forecast.score(t) <= Forecast.score(o));
        }
        assertTrue(f.top.exactAt > now);
        List<Sky.Event> timeline = Sky.transits(s, now, now + 600 * Forecast.DAY);
        assertTrue(hasEvent(timeline, f.top, Sky.TRANSIT_EXACT, f.top.exactAt));
        // Natal Uranus is in two aspects (Saturn's square and Venus's sextile), more than any other point
        assertEquals(Ephemeris.URANUS, f.busiest);
        assertEquals(2, f.busiestCount);
        assertTrue(f.busiestNatal);
    }

    /**
     * Split slot: an exact fast aspect no longer wins the big slot on its near-zero orb. The slow
     * transit keeps it, and the fast one goes on the "Today" line when it's exact before midnight.
     */
    @Test public void widgetSplitsSlowTransitAndTodaysExact() {
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Manila"));
        try {
            Settings s = sampleChart();
            // 9 AM, 17 Dec: Venus sextile the Ascendant is 0.10° and applying (score ~0.07), yet Saturn
            // square natal Uranus (0.21°, score ~0.10) keeps the big slot. Venus goes exact at 11:49 AM.
            long dec17 = java.time.Instant.parse("2026-12-17T01:00:00Z").toEpochMilli();
            Forecast f = Forecast.make(s, dec17);
            assertEquals(Ephemeris.SATURN, f.top.t.transiting);
            assertEquals(Ephemeris.URANUS, f.top.t.natal);
            assertNotNull(f.today);
            assertEquals(Ephemeris.VENUS, f.today.t.transiting);
            assertEquals(Ephemeris.ASC, f.today.t.natal);
            assertFalse(f.today.exactNow);   // 0.10° but applying: not exact until it is
            long venusExact = java.time.Instant.parse("2026-12-17T03:49:00Z").toEpochMilli();
            assertNear(venusExact, f.today.exactAt, 60_000L);
            assertTrue(Forecast.score(f.today.t) < Forecast.score(f.top.t));   // the old ranking would have put Venus on top
            // At noon it's exact now, and still on the Today line
            f = Forecast.make(s, java.time.Instant.parse("2026-12-17T04:00:00Z").toEpochMilli());
            assertEquals(Ephemeris.VENUS, f.today.t.transiting);
            assertTrue(f.today.exactNow);

            // 9 AM, 23 Dec: Venus conjunct natal Pluto goes exact tonight (10:52 PM), so it's today's
            long dec23 = java.time.Instant.parse("2026-12-23T01:00:00Z").toEpochMilli();
            f = Forecast.make(s, dec23);
            assertTrue(Forecast.slow(f.top.t));
            assertEquals(Ephemeris.VENUS, f.today.t.transiting);
            assertEquals(Ephemeris.PLUTO, f.today.t.natal);
            assertFalse(f.today.exactNow);
            assertTrue(f.today.exactAt > dec23 && f.today.exactAt < Forecast.startOfDay(dec23) + Forecast.DAY);
            List<Sky.Event> timeline = Sky.transits(s, dec23, dec23 + 2 * Forecast.DAY);
            assertTrue(hasEvent(timeline, f.today, Sky.TRANSIT_EXACT, f.today.exactAt));

            // 9 AM, 12 Feb 2027: no slow transit is live, so Venus trine the Ascendant (exact now)
            // takes the big slot and there's no separate "Today" line
            long feb12 = java.time.Instant.parse("2027-02-12T01:00:00Z").toEpochMilli();
            f = Forecast.make(s, feb12);
            assertNotNull(f.top);
            assertEquals(Ephemeris.VENUS, f.top.t.transiting);
            assertEquals(Ephemeris.ASC, f.top.t.natal);
            assertTrue(f.top.exactNow);
            assertNull(f.today);
            for (TransitEngine.Transit o : TransitEngine.find(s, feb12)) {
                assertFalse(o.title(), Forecast.live(o) && Forecast.slow(o));
            }

            // Every 9 AM and 9 PM for two months: the rules hold
            for (long now = dec17; now < dec17 + 60 * Forecast.DAY; now += 12 * Forecast.HOUR) {
                f = Forecast.make(s, now);
                boolean slowLive = false;
                for (TransitEngine.Transit o : TransitEngine.find(s, now)) slowLive |= Forecast.live(o) && Forecast.slow(o);
                if (slowLive) assertTrue(Forecast.slow(f.top.t));
                if (f.today != null) {
                    assertTrue(Forecast.slow(f.top.t));
                    assertFalse(Forecast.slow(f.today.t));
                    assertTrue(Forecast.live(f.today.t));
                    long at = Forecast.exactTime(f.today, now);
                    assertTrue(at >= now && at < Forecast.startOfDay(now) + Forecast.DAY);
                }
            }
        } finally {
            java.util.TimeZone.setDefault(was);
        }
    }

    /** Sun, Mercury and Venus outrank the Moon for the Today line; a personal point outranks the rest; then the sooner. */
    @Test public void widgetTodayRanking() {
        long now = 1_000_000_000_000L;
        Forecast.Row venusAsc = row(Ephemeris.VENUS, Ephemeris.ASC, now + 10 * Forecast.HOUR);
        Forecast.Row sunUranus = row(Ephemeris.SUN, Ephemeris.URANUS, now + Forecast.HOUR);
        Forecast.Row moonSun = row(Ephemeris.MOON, Ephemeris.SUN, -1);
        moonSun.exactNow = true;
        Forecast.Row sunUranusLater = row(Ephemeris.SUN, Ephemeris.URANUS, now + 5 * Forecast.HOUR);
        assertTrue(Forecast.todayRank(venusAsc, now) < Forecast.todayRank(sunUranus, now));
        assertTrue(Forecast.todayRank(sunUranus, now) < Forecast.todayRank(moonSun, now));
        assertTrue(Forecast.todayRank(sunUranus, now) < Forecast.todayRank(sunUranusLater, now));
        assertTrue(Forecast.fast(Ephemeris.MERCURY) && !Forecast.fast(Ephemeris.MARS) && !Forecast.fast(Ephemeris.CHIRON));
    }

    private static Forecast.Row row(int transiting, int natal, long exactAt) {
        Forecast.Row r = new Forecast.Row();
        r.t = new TransitEngine.Transit();
        r.t.transiting = transiting;
        r.t.natal = natal;
        r.exactAt = exactAt;
        return r;
    }

    /** Angel numbers on the widget clock, as the phone's 12- or 24-hour clock shows the time. */
    @Test public void angelNumbersFollowTheClock() {
        assertTrue(Angel.isAngel(13, 11, false));    // 1:11 PM
        assertTrue(Angel.isAngel(1, 11, true));      // 1:11
        assertTrue(Angel.isAngel(13, 11, true));     // 13:11 counts as 1:11 PM, even on a 24-hour clock
        assertTrue(Angel.isAngel(17, 55, true));     // 17:55 = 5:55 PM
        assertTrue(Angel.isAngel(23, 11, true));     // 23:11 = 11:11 PM
        assertTrue(Angel.isAngel(0, 34, true));      // 0:34 = 12:34 AM
        assertFalse(Angel.isAngel(18, 11, true));    // 6:11 PM
        assertFalse(Angel.isAngel(13, 13, true));    // 1:13 PM
        assertTrue(Angel.isAngel(23, 11, false));    // 11:11 PM
        assertTrue(Angel.isAngel(0, 12, false));     // 12:12 AM
        assertTrue(Angel.isAngel(12, 34, true));     // 12:34
        assertTrue(Angel.isAngel(22, 22, true));     // 22:22
        assertFalse(Angel.isAngel(22, 22, false));   // 10:22 PM
        assertFalse(Angel.isAngel(0, 0, true));      // 0:00
        assertFalse(Angel.isAngel(12, 0, false));    // 12:00
        assertFalse(Angel.isAngel(1, 1, false));     // 1:01
        int twelve = 0, twentyFour = 0;
        for (int h = 0; h < 24; h++) {
            for (int m = 0; m < 60; m++) {
                if (Angel.isAngel(h, m, false)) twelve++;
                if (Angel.isAngel(h, m, true)) twentyFour++;
            }
        }
        assertEquals(16, twelve);       // 1:11 … 5:55, 11:11, 12:12, 12:34, AM and PM
        assertEquals(17, twentyFour);   // the same 16, plus 22:22

        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Manila"));
        try {
            long t1110 = java.time.Instant.parse("2026-12-17T03:10:30Z").toEpochMilli();   // 11:10:30 AM Manila
            long t1111 = java.time.Instant.parse("2026-12-17T03:11:00Z").toEpochMilli();
            assertFalse(Angel.at(t1110, false));
            assertEquals(t1111, Angel.nextChange(t1110, false));                        // glow starts on the minute
            assertTrue(Angel.at(t1111 + 20_000L, false));
            assertEquals(t1111 + Angel.MINUTE, Angel.nextChange(t1111 + 20_000L, false));   // and stops a minute later
            long t556pm = java.time.Instant.parse("2026-12-17T09:56:00Z").toEpochMilli();   // 5:56 PM
            assertEquals(java.time.Instant.parse("2026-12-17T15:11:00Z").toEpochMilli(), Angel.nextChange(t556pm, false)); // 11:11 PM
            assertEquals(java.time.Instant.parse("2026-12-17T14:22:00Z").toEpochMilli(), Angel.nextChange(t556pm, true));  // 22:22
            long t1300 = java.time.Instant.parse("2026-12-17T05:00:00Z").toEpochMilli();    // 1 PM (13:00)
            assertEquals(java.time.Instant.parse("2026-12-17T05:11:00Z").toEpochMilli(), Angel.nextChange(t1300, true));   // 13:11
        } finally {
            java.util.TimeZone.setDefault(was);
        }
    }

    /** Slow planets weigh more than fast ones, and personal points more than the rest. */
    @Test public void widgetRankingWeights() {
        assertTrue(Forecast.weight(Ephemeris.PLUTO) > Forecast.weight(Ephemeris.SATURN));
        assertTrue(Forecast.weight(Ephemeris.SATURN) > Forecast.weight(Ephemeris.MARS));
        assertTrue(Forecast.weight(Ephemeris.MARS) > Forecast.weight(Ephemeris.VENUS));
        assertTrue(Forecast.weight(Ephemeris.VENUS) > Forecast.weight(Ephemeris.MOON));
        assertTrue(Forecast.personal(Ephemeris.SUN) && Forecast.personal(Ephemeris.ASC) && Forecast.personal(Ephemeris.MC));
        assertFalse(Forecast.personal(Ephemeris.URANUS) || Forecast.personal(Ephemeris.NODE));
    }

    /** The event row: full and new Moons, eclipses, stations and sign changes, never the Moon's. */
    @Test public void widgetEventsAreTheRarerOnes() {
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Manila"));
        try {
            Settings s = sampleChart();
            long now = java.time.Instant.parse("2026-12-16T05:30:00Z").toEpochMilli();
            Forecast f = Forecast.make(s, now);
            assertEquals(Forecast.MAX_EVENTS, f.events.size());
            // The Sun enters Capricorn on the 22nd (Manila), then the Full Moon on the 24th
            assertEquals(Sky.INGRESS, f.events.get(0).type);
            assertEquals(Ephemeris.SUN, f.events.get(0).body);
            assertEquals(Sky.FULL_MOON, f.events.get(1).type);
            for (long t = now; t < now + 120 * Forecast.DAY; t += 3 * Forecast.DAY) {
                for (Sky.Event e : Forecast.events(s, t)) {
                    assertTrue(e.time >= Forecast.startOfDay(t) && e.time <= t + Forecast.EVENT_WINDOW);
                    assertTrue(e.type != Sky.MOON_INGRESS && e.type != Sky.FIRST_QUARTER && e.type != Sky.LAST_QUARTER);
                }
            }
            // On the day of the 6 Feb 2027 solar eclipse, it's first in the row, even late in the day
            long eclipse = -1;
            for (Sky.Event e : Sky.lunations(s, now, now + 80 * Forecast.DAY, false)) {
                if (e.type == Sky.SOLAR_ECLIPSE) { eclipse = e.time; break; }
            }
            assertTrue(eclipse > 0);
            long sameDay = Forecast.startOfDay(eclipse) + 23 * Forecast.HOUR + 59 * Forecast.MIN;
            Sky.Event first = Forecast.events(s, Math.max(sameDay, eclipse + Forecast.MIN)).get(0);
            assertEquals(Sky.SOLAR_ECLIPSE, first.type);
        } finally {
            java.util.TimeZone.setDefault(was);
        }
    }

    private static boolean hasEvent(List<Sky.Event> timeline, Forecast.Row r, int type, long at) {
        for (Sky.Event e : timeline) {
            if (e.type == type && e.body == r.t.transiting && e.aspect == r.t.aspect && e.natal == r.t.natal
                    && Math.abs(e.time - at) < 5 * 60_000L) return true;
        }
        return false;
    }

    /**
     * What fits: the sign-and-house captions under the headline, then the event row, then the Today
     * line, then the busiest-point line; one event when narrow.
     */
    @Test public void widgetFitsItsSize() {
        ArcastWidget.Fit big = ArcastWidget.fit(170, 170);
        assertTrue(big.captions && big.events && big.busiest);
        assertEquals(Forecast.MAX_EVENTS, big.maxEvents);
        // A short widget keeps the captions and lets the event row go
        ArcastWidget.Fit mid = ArcastWidget.fit(120, 130);
        assertTrue(mid.captions && mid.busiest);
        assertFalse(mid.events);
        assertEquals(1, mid.maxEvents);
        ArcastWidget.Fit midTaller = ArcastWidget.fit(120, 140);
        assertTrue(midTaller.captions && midTaller.events);
        assertFalse(midTaller.busiest);
        ArcastWidget.Fit small = ArcastWidget.fit(110, 90);
        assertFalse(small.captions || small.events || small.busiest);
        // Nothing to caption on a quiet sky: the room goes to the event row
        ArcastWidget.Fit quiet = ArcastWidget.fit(120, 130, false, false, false, false);
        assertFalse(quiet.captions);
        assertTrue(quiet.events);
        // With the planetary hour, the line under the clock takes 14 dp: a 2×2 still fits everything
        ArcastWidget.Fit hour = ArcastWidget.fit(170, 170, true);
        assertTrue(hour.captions && hour.events && hour.busiest);
        ArcastWidget.Fit shortHour = ArcastWidget.fit(150, 155, true);
        assertTrue(shortHour.captions && shortHour.events);
        assertFalse(shortHour.busiest);
        // A "Today" line comes before the busiest point: on a 2×2 with the hour, the busiest line gives way
        ArcastWidget.Fit todayHour = ArcastWidget.fit(170, 170, true, true);
        assertTrue(todayHour.captions && todayHour.events && todayHour.today);
        assertFalse(todayHour.busiest);
        ArcastWidget.Fit todayNoHour = ArcastWidget.fit(170, 170, false, true);
        assertTrue(todayNoHour.events && todayNoHour.today);
        assertFalse(todayNoHour.busiest);
        ArcastWidget.Fit todayTall = ArcastWidget.fit(170, 215, true, true);
        assertTrue(todayTall.events && todayTall.today && todayTall.busiest);
        assertFalse(ArcastWidget.fit(120, 140, false, true).today);   // the event row still comes first
    }

    /** The caption under each headline glyph: sign and natal house, or just the sign with no house. */
    @Test public void widgetHeadlineCaptions() {
        // 280° is 10° Capricorn, 5° is 5° Aries
        assertEquals(Ephemeris.SIGN_GLYPHS[9] + " 10H", ArcastWidget.caption(280, 10));
        assertEquals(Ephemeris.SIGN_GLYPHS[0] + " 1H", ArcastWidget.caption(5, 1));
        assertEquals(Ephemeris.SIGN_GLYPHS[0], ArcastWidget.caption(5, 0));   // the Ascendant, or no birth time
        assertEquals("in Capricorn, 10th house", ArcastWidget.placeWords(280, 10));
        assertEquals("in Aries", ArcastWidget.placeWords(365, 0));
    }

    /** The widget's planetary hour: Manila, Wed 16 Dec 2026 at 2:33 PM is the Moon's hour (1:44 to 2:41 PM). */
    @Test public void widgetPlanetaryHour() {
        Settings s = sampleChart();
        long t = 1797402780000L;          // 2026-12-16T06:33:00Z
        Sky.Hour h = Forecast.hourFor(s, t);
        assertEquals(Ephemeris.MOON, h.ruler);
        assertEquals(9, h.number);
        assertEquals(1797399840000L, ArcastWidget.roundMinute(h.start));   // 1:44 PM
        assertEquals(1797403260000L, ArcastWidget.roundMinute(h.end));     // 2:41 PM
        float done = Forecast.hourDone(h, t);
        assertTrue("done " + done, done > 0.85f && done < 0.89f);
        // The ring moves on in eight steps (the 7th lands at 2:33:30 PM), the last one at the hour's end,
        // then Saturn's hour starts
        long next = Forecast.nextTick(h, t);
        assertTrue(next > t && next - t < (h.end - h.start) / 8);
        assertEquals(h.end, Forecast.nextTick(h, next));
        Sky.Hour after = Forecast.hourFor(s, h.end + 1000);
        assertEquals(Ephemeris.SATURN, after.ruler);
        long at = after.start, steps = 0;
        while (at < after.end) { at = Forecast.nextTick(after, at); steps++; }
        assertEquals(Forecast.HOUR_STEPS, steps);
        // Switched off, or no location: no hour
        s.widgetHour = false;
        assertNull(Forecast.hourFor(s, t));
        Settings none = new Settings();
        assertNull(Forecast.hourFor(none, t));
    }

    // ---------- notification text ----------

    private static TransitEngine.Transit tr(int mover, int aspect, int natal, boolean sky, boolean retro, boolean otherRetro) {
        TransitEngine.Transit t = new TransitEngine.Transit();
        t.transiting = mover; t.aspect = aspect; t.natal = natal; t.sky = sky;
        t.retro = retro; t.otherRetro = otherRetro;
        t.transitLon = 355.5; t.otherLon = 311.2;   // late Pisces, Aquarius
        t.houseA = 12; t.houseB = 11;
        t.orb = 0.9; t.maxOrb = 1.5; t.applying = false;
        return t;
    }

    /** One collapsed line on a 411dp phone (Pixel 6 class), counted in characters. */
    private static final int TITLE_CHARS = 28, TEXT_CHARS = 34;

    @Test public void namesTitlesFitOneLineWithoutFallingBackToSymbols() {
        java.util.function.Predicate<String> fits = NotifText.chars(TITLE_CHARS);
        int[] movers = {Ephemeris.SUN, Ephemeris.MERCURY, Ephemeris.JUPITER, Ephemeris.NEPTUNE, Ephemeris.CHIRON};
        int[] points = {Ephemeris.MERCURY, Ephemeris.NODE, Ephemeris.ASC, Ephemeris.MC, Ephemeris.CHIRON};
        for (int m : movers) for (int p : points) for (int asp = 0; asp < 9; asp++) for (boolean natalFirst : new boolean[]{false, true}) {
            TransitEngine.Transit t = tr(m, asp, p, false, true, true);   // both retrograde: the longest case
            String title = NotifText.title(t, true, true, natalFirst, fits);
            assertTrue(title, fits.test(title));
            assertTrue("names kept: " + title, title.contains(NotifText.shortName(p)) && title.contains("natal")
                    || title.contains("Natal"));
            assertTrue(title, title.contains(NotifText.shortName(m)));
        }
        assertEquals("Saturn ℞ □ natal Mars", NotifText.title(tr(Ephemeris.SATURN, 2, Ephemeris.MARS, false, true, false),
                true, true, false, fits));
        assertEquals("Natal Mars □ Saturn ℞", NotifText.title(tr(Ephemeris.SATURN, 2, Ephemeris.MARS, false, true, false),
                true, true, true, fits));
        assertEquals("Saturn □ Mars", NotifText.title(tr(Ephemeris.SATURN, 2, Ephemeris.MARS, true, false, false),
                true, true, false, fits));
    }

    @Test public void symbolTitlesStaySymbolsOnly() {
        TransitEngine.Transit t = tr(Ephemeris.SATURN, 2, Ephemeris.MARS, false, false, false);
        String title = NotifText.title(t, false, true, false, NotifText.chars(TITLE_CHARS));
        assertEquals(t.symbolTitle(true, false), title);
        assertFalse(title, title.contains("Saturn"));
        String text = NotifText.text(t, false, true, false, NotifText.chars(TEXT_CHARS));
        assertEquals("Square · separating", text);
    }

    @Test public void notificationTextFitsOneLine() {
        java.util.function.Predicate<String> fits = NotifText.chars(TEXT_CHARS);
        for (int asp = 0; asp < 9; asp++) for (boolean names : new boolean[]{false, true}) {
            TransitEngine.Transit t = tr(Ephemeris.NEPTUNE, asp, Ephemeris.NODE, false, true, true);
            String text = NotifText.text(t, names, true, true, fits);
            assertTrue(text, fits.test(text));
        }
        // Short aspects keep the symbols, so the glyphs are there to learn from.
        assertEquals("Square · separating · ♄12" + Ephemeris.SIGN_GLYPHS[11] + " ♂︎11" + Ephemeris.SIGN_GLYPHS[10],
                NotifText.text(tr(Ephemeris.SATURN, 2, Ephemeris.MARS, false, false, false), true, true, false, fits));
        TransitEngine.Transit exact = tr(Ephemeris.SATURN, 2, Ephemeris.MARS, false, false, false);
        exact.orb = 0.0;
        assertTrue(NotifText.text(exact, true, true, false, fits).startsWith("Exact now · square"));
    }

    @Test public void groupTextListsWhatFitsThenCounts() {
        java.util.function.Predicate<String> fits = NotifText.chars(TEXT_CHARS);
        List<TransitEngine.Transit> list = new ArrayList<>();
        int[] movers = {Ephemeris.SATURN, Ephemeris.JUPITER, Ephemeris.NEPTUNE, Ephemeris.MERCURY, Ephemeris.VENUS};
        for (int i = 0; i < movers.length; i++) list.add(tr(movers[i], i % 5, Ephemeris.MARS, false, i == 2, false));
        for (boolean names : new boolean[]{false, true}) {
            String text = NotifText.groupText(list, names, true, true, fits);
            assertTrue(text, fits.test(text));
            assertTrue(text, text.matches(".*\\+\\d more$"));
            String title = NotifText.groupTitle(list.get(0), list.size(), names, true, true, NotifText.chars(TITLE_CHARS));
            assertTrue(title, NotifText.chars(TITLE_CHARS).test(title));
        }
        assertTrue(NotifText.groupText(list, true, true, true, fits).startsWith("☌ Saturn, ⚹ Jupiter"));
        assertEquals("Natal Mars · 5 aspects", NotifText.groupTitle(list.get(0), 5, true, true, true, NotifText.chars(TITLE_CHARS)));
        // Two short ones fit whole.
        assertEquals("☌ Saturn, ⚹ Jupiter", NotifText.groupText(list.subList(0, 2), true, true, true, fits));
    }

    @Test public void presetsRoundTrip() {
        Settings s = new Settings();
        s.applyStyle(Settings.STYLE_VEDIC);
        assertEquals(Settings.STYLE_VEDIC, s.style());
        s.applyStyle(Settings.STYLE_WESTERN);
        assertEquals(Settings.STYLE_WESTERN, s.style());
        s.houseSystem = Ephemeris.KOCH;
        assertEquals(Settings.STYLE_CUSTOM, s.style());
        for (int level : new int[]{Settings.NOTIFY_QUIET, Settings.NOTIFY_BALANCED, Settings.NOTIFY_NONE}) {
            s.applyNotifyLevel(level);
            assertEquals(level, s.notifyLevel());
        }
        s.applyNotifyLevel(Settings.NOTIFY_BALANCED);
        s.notifVoid = true;
        assertEquals(Settings.NOTIFY_CUSTOM, s.notifyLevel());
        assertEquals(Settings.NOTIFY_BALANCED, new Settings().notifyLevel());   // a new install starts Balanced
        assertTrue(new Settings().showNames);
        assertFalse(new Settings().advanced);
    }

    // ---------- Upcoming calendar ----------

    @Test public void calendarGridStartsOnTheRightWeekday() {
        // 1 Dec 2026 is a Tuesday: two blanks with Sunday first, one with Monday first; 31 days fit in 5 weeks
        int[] sun = UpcomingTab.monthCells(2026, java.util.Calendar.DECEMBER, java.util.Calendar.SUNDAY);
        assertEquals(35, sun.length);
        assertEquals(0, sun[1]);
        assertEquals(1, sun[2]);
        assertEquals(31, sun[32]);
        int[] mon = UpcomingTab.monthCells(2026, java.util.Calendar.DECEMBER, java.util.Calendar.MONDAY);
        assertEquals(1, mon[1]);
        // February 2026 starts on a Sunday and has 28 days: exactly four rows
        assertEquals(28, UpcomingTab.monthCells(2026, java.util.Calendar.FEBRUARY, java.util.Calendar.SUNDAY).length);
    }

    private static Sky.Event ev(int type, long time) {
        Sky.Event e = new Sky.Event();
        e.type = type;
        e.time = time;
        e.body = Ephemeris.MARS;
        e.sign = 11;
        e.aspect = 2;
        e.natal = Ephemeris.SUN;
        return e;
    }

    @Test public void calendarGroupsEventsByLocalDay() {
        java.util.TimeZone manila = java.util.TimeZone.getTimeZone("Asia/Manila");
        // 21 Dec 2026 20:30 UTC is 22 Dec 04:30 in Manila; 31 Dec 17:00 UTC is already 1 Jan in Manila
        long t1 = java.time.Instant.parse("2026-12-21T20:30:00Z").toEpochMilli();
        long t2 = java.time.Instant.parse("2026-12-31T17:00:00Z").toEpochMilli();
        List<Sky.Event> list = new ArrayList<>();
        list.add(ev(Sky.INGRESS, t1));
        list.add(ev(Sky.TRANSIT_EXACT, t2));
        java.util.Map<Integer, List<Sky.Event>> by = UpcomingTab.byDay(list, 2026, java.util.Calendar.DECEMBER, manila);
        assertEquals(1, by.size());
        assertEquals(1, by.get(22).size());
    }

    @Test public void calendarMarksTheBiggestSkyEvent() {
        List<Sky.Event> day = new ArrayList<>();
        day.add(ev(Sky.TRANSIT_EXACT, 1));
        day.add(ev(Sky.INGRESS, 2));
        day.add(ev(Sky.STATION_R, 3));
        Sky.Event top = UpcomingTab.topSky(day);
        assertEquals(Sky.STATION_R, top.type);
        assertEquals(Ephemeris.GLYPHS[Ephemeris.MARS] + "℞", UpcomingTab.mark(top));
        day.add(ev(Sky.LUNAR_ECLIPSE, 4));
        assertEquals("○", UpcomingTab.mark(UpcomingTab.topSky(day)));
        List<Sky.Event> onlyMine = new ArrayList<>();
        onlyMine.add(ev(Sky.TRANSIT_BEGIN, 1));
        assertEquals(null, UpcomingTab.topSky(onlyMine));
        assertEquals("•••", UpcomingTab.dots(5));
        assertEquals("", UpcomingTab.dots(0));
    }

    @Test public void dayListFollowsTheNamesSetting() {
        Sky.Event t = ev(Sky.TRANSIT_EXACT, 1);
        assertFalse(UpcomingTab.title(t, false).contains("Mars"));
        assertTrue(UpcomingTab.title(t, true).contains("Mars"));
        assertTrue(UpcomingTab.title(t, true).contains("natal"));
        assertEquals("exact", UpcomingTab.sub(t, false));
        assertEquals("Square · exact", UpcomingTab.sub(t, true));
        t.natal = Ephemeris.MC;
        assertTrue(UpcomingTab.title(t, true).endsWith("natal MC"));      // not "MC MC"
        Sky.Event sky = ev(Sky.INGRESS, 1);
        assertEquals("", UpcomingTab.sub(sky, true));
    }

    // ---------- alerts (0.30) ----------

    private static TransitEngine.Transit moving(int planet) {
        TransitEngine.Transit t = tr(planet, Ephemeris.MARS, 0.01);
        t.aspect = 2;
        return t;
    }

    @Test public void firstCheckIsSilent() {
        Settings s = sampleChart();
        s.applyNotifyLevel(Settings.NOTIFY_BALANCED);
        assertFalse(Alerts.newAspectSounds(s, true));
        assertFalse(Alerts.exactSounds(s, moving(Ephemeris.SATURN), true));
        assertTrue(Alerts.newAspectSounds(s, false));
        assertTrue(Alerts.exactSounds(s, moving(Ephemeris.SUN), false));
    }

    @Test public void quietSoundsOnlyForSlowExacts() {
        Settings s = sampleChart();
        s.applyNotifyLevel(Settings.NOTIFY_QUIET);
        assertTrue(s.quietAlerts);
        assertEquals(Settings.NOTIFY_QUIET, s.notifyLevel());
        assertFalse(Alerts.newAspectSounds(s, false));
        for (int p : new int[]{Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MERCURY, Ephemeris.VENUS}) {
            assertFalse(Alerts.exactSounds(s, moving(p), false));
        }
        for (int p : new int[]{Ephemeris.MARS, Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.PLUTO, Ephemeris.CHIRON}) {
            assertTrue(Alerts.exactSounds(s, moving(p), false));
        }
        // A sky aspect between Venus and Saturn goes exact at Venus's speed
        TransitEngine.Transit sky = tr(Ephemeris.SATURN, Ephemeris.VENUS, 0.01);
        sky.sky = true;
        assertFalse(Alerts.exactSounds(s, sky, false));

        s.applyNotifyLevel(Settings.NOTIFY_BALANCED);
        assertFalse(s.quietAlerts);
        assertEquals(Settings.NOTIFY_BALANCED, s.notifyLevel());
        s.quietAlerts = true;   // changed in Advanced
        assertEquals(Settings.NOTIFY_CUSTOM, s.notifyLevel());
    }

    // ---------- timing near exact ----------

    /** Two moments within tol ms of each other. (assertEquals with three longs compares them as floats.) */
    private static void assertNear(String msg, long expected, long actual, long tol) {
        assertTrue(msg + ": expected " + expected + " but was " + actual, Math.abs(expected - actual) <= tol);
    }

    private static void assertNear(long expected, long actual, long tol) {
        assertNear("", expected, actual, tol);
    }

    /** The first natal aspect of {@code body} found applying with a known exact moment, checking every half hour from t0. */
    private static TransitEngine.Transit nextExact(Settings s, int body, long t0) {
        for (long t = t0; t < t0 + 30L * 86_400_000L; t += 1_800_000L) {
            for (TransitEngine.Transit x : TransitEngine.find(s, t)) {
                if (!x.sky && x.transiting == body && x.applying && x.exactAt > t) return x;
            }
        }
        throw new AssertionError("no exact found");
    }

    private static TransitEngine.Transit same(Settings s, TransitEngine.Transit x, long t) {
        for (TransitEngine.Transit y : TransitEngine.find(s, t)) if (y.key().equals(x.key())) return y;
        return null;
    }

    /**
     * Applying until the exact moment, separating after: for the Sun (0.04° an hour) and the Moon
     * (about 0.5° an hour). Comparing with the orb 3 hours later called them separating up to 1½
     * hours early, and made the Sun "exact" 3½ hours early.
     */
    @Test public void applyingAndExactFollowTheRealExactMoment() {
        Settings s = sampleChart();
        s.includeMoon = true;
        long t0 = java.time.Instant.parse("2026-12-16T00:00:00Z").toEpochMilli();
        for (int body : new int[]{Ephemeris.SUN, Ephemeris.MOON}) {
            TransitEngine.Transit x = nextExact(s, body, body == Ephemeris.SUN ? t0 + 13L * 86_400_000L : t0);
            long ex = x.exactAt;
            // The exact moment is the orb's minimum, to the minute
            double best = 9;
            long bestAt = 0;
            for (long t = ex - 20 * 60_000L; t <= ex + 20 * 60_000L; t += 20_000L) {
                TransitEngine.Transit y = same(s, x, t);
                if (y != null && y.orb < best) { best = y.orb; bestAt = t; }
            }
            assertNear(Ephemeris.NAMES[body], bestAt, ex, 60_000L);
            assertTrue(best < 0.01);
            // Before exact: applying, and not yet exact (only in the last 2 minutes, for an early alarm)
            long[] before = body == Ephemeris.SUN
                    ? new long[]{3 * 3_600_000L, 90 * 60_000L, 30 * 60_000L, 5 * 60_000L}
                    : new long[]{90 * 60_000L, 30 * 60_000L, 10 * 60_000L, 3 * 60_000L};
            for (long dt : before) {
                TransitEngine.Transit y = same(s, x, ex - dt);
                assertNotNull(y);
                assertTrue(Ephemeris.NAMES[body] + " " + dt / 60_000 + " min before", y.applying);
                assertFalse(Ephemeris.NAMES[body] + " " + dt / 60_000 + " min before", y.isExact());
                assertNear(ex, y.exactAt, 60_000L);   // each check finds the same exact moment
            }
            assertTrue(same(s, x, ex - 60_000L).isExact());
            // After exact: separating and exact while within the exact orb, with the moment just passed
            for (long dt : new long[]{60_000L, 10 * 60_000L, 20 * 60_000L}) {
                TransitEngine.Transit y = same(s, x, ex + dt);
                assertFalse(Ephemeris.NAMES[body] + " " + dt / 60_000 + " min after", y.applying);
                assertTrue(Ephemeris.NAMES[body] + " " + dt / 60_000 + " min after", y.isExact());
                assertNear(ex, y.exactAt, 60_000L);
            }
            TransitEngine.Transit later = same(s, x, ex + 3 * 3_600_000L);
            if (later != null) assertFalse(later.applying);
        }
    }

    /**
     * Half-hourly checks plus a wake-up at each exact moment (as Notifier schedules it) alert every
     * Moon aspect at its exact moment, never before; half-hourly checks alone come up to half an hour late.
     */
    @Test public void moonExactsAlertOnTime() {
        Settings s = sampleChart();
        s.includeMoon = true;
        long t0 = java.time.Instant.parse("2026-12-16T00:00:00Z").toEpochMilli(), end = t0 + 3 * 86_400_000L;
        java.util.Map<String, Long> lastAlert = new java.util.HashMap<>();   // aspect -> when its Exact alert came
        List<Object[]> alerts = new ArrayList<>(), exacts = new ArrayList<>();   // {key, time}
        long t = t0, nextPeriodic = t0;
        while (t < end) {
            long wake = Long.MAX_VALUE;
            for (TransitEngine.Transit x : TransitEngine.find(s, t)) {
                if (x.transiting != Ephemeris.MOON || x.sky) continue;
                if (x.exactAt >= 0) exacts.add(new Object[]{x.key(), x.exactAt});
                Long last = lastAlert.get(x.key());
                if (x.isExact() && (last == null || t - last > 6 * 3_600_000L)) {
                    lastAlert.put(x.key(), t);
                    alerts.add(new Object[]{x.key(), t});
                }
                if (x.exactAt > t) wake = Math.min(wake, x.exactAt + 5_000L);   // SkyNotifier.scheduleWake adds 5 s
            }
            if (t >= nextPeriodic) nextPeriodic = t + 1_800_000L;
            t = Math.min(nextPeriodic, wake);
        }
        int checked = 0;
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Object[] e : exacts) {
            String key = (String) e[0];
            long ex = (Long) e[1];
            if (ex < t0 + 3_600_000L || ex > end - 3_600_000L || !seen.add(key + "@" + ex / 600_000L)) continue;
            Long at = null;
            for (Object[] al : alerts) {
                if (al[0].equals(key) && Math.abs((Long) al[1] - ex) < 3_600_000L) at = (Long) al[1];
            }
            assertNotNull("no alert for " + key, at);
            assertTrue(key + " alerted " + (ex - at) / 1000 + " s early", at >= ex - TransitEngine.EXACT_EARLY);
            assertTrue(key + " alerted " + (at - ex) / 1000 + " s late", at <= ex + 60_000L);
            checked++;
        }
        assertTrue("checked " + checked, checked >= 10);   // the Moon makes several a day to a chart
    }

    /** The notification gives the exact moment while an aspect applies: "Square · applying · exact 3:40 PM". */
    @Test public void notificationsShowTheExactTime() {
        TransitEngine.Transit t = tr(Ephemeris.SUN, 2, Ephemeris.URANUS, false, false, false);
        t.applying = true;
        t.orb = 0.3;
        t.at = 1_000_000_000_000L;
        t.exactAt = t.at + 7 * 3_600_000L;
        java.util.function.LongFunction<String> clock = x -> "3:40 PM";
        assertEquals("exact 3:40 PM", NotifText.exactWhen(t, clock));
        assertTrue(NotifText.text(t, true, true, false, NotifText.chars(80), clock).startsWith("Square · applying · exact 3:40 PM"));
        // Too narrow for the time and the symbols: the time stays, the symbols go
        assertEquals("Square · applying · exact 3:40 PM", NotifText.text(t, true, true, false, NotifText.chars(34), clock));
        assertTrue(NotifText.groupLine(t, true, true, false, clock).contains("applying · exact 3:40 PM"));
        assertTrue(NotifText.big(t, false, false, clock).startsWith("Square · applying · exact 3:40 PM"));
        // No time once it's exact, or without a clock
        assertEquals("", NotifText.exactWhen(t, null));
        t.applying = false;
        assertEquals("", NotifText.exactWhen(t, clock));
        // Weekday when it isn't today
        java.text.DateFormat hm = new java.text.SimpleDateFormat("H:mm", java.util.Locale.US);
        long now = java.time.Instant.parse("2026-12-16T04:00:00Z").toEpochMilli();
        java.util.TimeZone was = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Manila"));
        try {
            hm.setTimeZone(java.util.TimeZone.getDefault());
            assertEquals("15:40", NotifText.clockTime(now + (3 * 60 + 40) * 60_000L, now, hm));
            assertTrue(NotifText.clockTime(now + 26 * 3_600_000L, now, hm).endsWith(" 14:00"));
            assertFalse(NotifText.clockTime(now + 26 * 3_600_000L, now, hm).startsWith("14"));
        } finally {
            java.util.TimeZone.setDefault(was);
        }
    }

    /** Sounds over 60 days of half-hourly checks, the way Notifier counts them (Moon off, as by default). */
    private static int soundsIn60Days(int level) {
        Settings s = sampleChart();
        s.applyNotifyLevel(level);
        double fraction = s.notifyFraction();
        java.util.Set<String> grouped = new java.util.HashSet<>(), exactDone = new java.util.HashSet<>();
        int sounds = 0;
        boolean first = true;
        long t0 = java.time.Instant.parse("2026-12-16T00:00:00Z").toEpochMilli();
        for (long t = t0; t < t0 + 60L * 86_400_000L; t += 1_800_000L) {
            java.util.Set<String> all = new java.util.HashSet<>(), now = new java.util.HashSet<>();
            for (TransitEngine.Transit x : TransitEngine.find(s, t)) {
                all.add(x.key());
                if (x.isExact() && exactDone.add(x.key()) && Alerts.exactSounds(s, x, first)) sounds++;
                if (x.transiting == Ephemeris.MOON) continue;
                if (x.orb > x.maxOrb * fraction && !x.isExact()) continue;
                now.add(x.key());
                if (!grouped.contains(x.key()) && Alerts.newAspectSounds(s, first)) sounds++;
            }
            exactDone.retainAll(all);
            grouped = now;
            first = false;
        }
        return sounds;
    }

    @Test public void quietIsMuchQuieterThanBalanced() {
        int balanced = soundsIn60Days(Settings.NOTIFY_BALANCED);
        int quiet = soundsIn60Days(Settings.NOTIFY_QUIET);
        assertTrue("balanced " + balanced, balanced > 60);          // about 15 a week
        assertTrue("quiet " + quiet + " vs balanced " + balanced, quiet * 5 < balanced);
        assertTrue("quiet " + quiet, quiet > 0);                    // Quiet isn't silent
    }
    /** Saturn square natal Uranus runs from late October 2026 to late January 2027, exact twice. */
    @Test public void spansRunFromIntoOrbToOutOfOrb() {
        Settings s = sampleChart();
        long from = java.time.Instant.parse("2026-11-30T16:00:00Z").toEpochMilli();
        long to = java.time.Instant.parse("2026-12-31T16:00:00Z").toEpochMilli();
        List<AspectSpans.Span> spans = AspectSpans.find(s, from, to);
        assertTrue("spans " + spans.size(), spans.size() > 10);
        AspectSpans.Span sat = null;
        int inside = 0;
        for (AspectSpans.Span sp : spans) {
            assertTrue(sp.start < sp.end);
            assertTrue(sp.covers(from, to));
            assertTrue(sp.body != Ephemeris.MOON);
            for (long e : sp.exacts) assertTrue(e >= sp.start && e <= sp.end);
            if (sp.start >= from && sp.end <= to) inside++;
            if (sp.body == Ephemeris.SATURN && sp.aspect == 2 && sp.natal == Ephemeris.URANUS) sat = sp;
        }
        assertTrue(inside > 5);                       // the fast ones come and go within the month
        assertTrue(sat != null);
        assertFalse(sat.openStart || sat.openEnd);
        assertTrue(sat.start < from - 20 * 86_400_000L);   // in orb since October
        assertTrue(sat.end > to + 10 * 86_400_000L);       // until late January
        assertEquals(2, sat.exacts.size());
        assertTrue(sat.exacts.get(0) < from && sat.exacts.get(1) > from);   // exact in November and in December
        assertEquals(sat.exacts.get(1).longValue(), sat.nextExact(from));
        // a calendar week (Sun 20 to Sat 26 Dec): the longest on top, at most four lanes, the rest counted per day
        long wk = from + 19 * 86_400_000L;
        AspectSpans.Lanes lanes = AspectSpans.lanes(spans, wk, wk + 7 * 86_400_000L, wk, 4);
        assertTrue(lanes.spans.get(0).end - lanes.spans.get(0).start > 30 * 86_400_000L);
        assertEquals(0, lanes.lane[0]);
        assertTrue(lanes.used <= 4);
        int hidden = 0, shown = 0;
        for (int l : lanes.lane) if (l < 0) hidden++; else shown++;
        int perDay = 0;
        for (int h : lanes.hidden) perDay += h;
        assertTrue(hidden == 0 ? perDay == 0 : perDay >= hidden);
        assertEquals(lanes.spans.size(), hidden + shown);
        // slow transits go to the season band, in the order they came into orb; the rest stay in the weeks
        List<AspectSpans.Span> slow = AspectSpans.pick(spans, from, to, true);
        List<AspectSpans.Span> fast = AspectSpans.pick(spans, from, to, false);
        assertTrue(slow.contains(sat));
        assertFalse(fast.contains(sat));
        for (AspectSpans.Span sp : slow) assertTrue(Sky.slow(sp.body));
        for (AspectSpans.Span sp : fast) assertFalse(Sky.slow(sp.body));
        for (int i = 1; i < slow.size(); i++) assertTrue(slow.get(i - 1).start <= slow.get(i).start);
        int covering = 0;
        for (AspectSpans.Span sp : spans) if (sp.covers(from, to)) covering++;
        assertEquals(covering, slow.size() + fast.size());
        AspectSpans.Lanes week = AspectSpans.lanes(fast, wk, wk + 7 * 86_400_000L, wk, 5);
        assertTrue(week.used <= 5);
    }

    @Test public void lanesKeepRoomBesideABarForItsLabel() {
        long D = 86_400_000L;
        AspectSpans.Span one = span(Ephemeris.MERCURY, 1, Ephemeris.SUN, 0, D / 4, D / 8);
        AspectSpans.Span two = span(Ephemeris.VENUS, 1, Ephemeris.MARS, D / 2, D, 3 * D / 4);
        List<AspectSpans.Span> all = new ArrayList<>();
        all.add(one); all.add(two);
        AspectSpans.Lanes tight = AspectSpans.lanes(all, 0, 7 * D, 0, Integer.MAX_VALUE);
        assertEquals(1, tight.used);                       // they don't touch: one lane
        AspectSpans.Lanes roomy = AspectSpans.lanes(all, 0, 7 * D, 0, Integer.MAX_VALUE,
                (sp, a, b) -> new long[]{0, D});           // a day for each label, after the bar
        assertEquals(2, roomy.used);                       // the first label would run into the second bar
        for (int l : roomy.lane) assertTrue(l >= 0);       // every bar shown
    }

    @Test public void slowScreenPagesByCalendarQuarter() {
        assertEquals(0, UpcomingTab.qStart(0));    // Jan → Jan
        assertEquals(0, UpcomingTab.qStart(2));    // Mar → Jan
        assertEquals(3, UpcomingTab.qStart(5));    // Jun → Apr
        assertEquals(9, UpcomingTab.qStart(11));   // Dec → Oct
        assertEquals(3, SpanViews.SlowQuarter.MONTHS);
    }

    @Test public void slowScreenRowsAndLinesFollowNames() {
        AspectSpans.Span fast = span(Ephemeris.SUN, 4, Ephemeris.MC, 100, 300, 200);
        AspectSpans.Span slow = span(Ephemeris.PLUTO, 3, Ephemeris.MERCURY, 0, 5000, 4000);
        AspectSpans.Span back = span(Ephemeris.PLUTO, 3, Ephemeris.MERCURY, 9000, 12000, 10000);   // comes back into orb
        AspectSpans.Span other = span(Ephemeris.SATURN, 1, Ephemeris.SUN, 50, 6000, 900);
        List<AspectSpans.Span> all = new ArrayList<>();
        all.add(back); all.add(other); all.add(slow);
        List<List<AspectSpans.Span>> rows = AspectSpans.rows(all);
        assertEquals(2, rows.size());
        assertTrue(rows.get(0).get(0) == slow && rows.get(0).get(1) == back);   // same transit, one row
        assertTrue(rows.get(1).get(0) == other);
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        assertEquals("In orb 1 Jan 1970 – 1 Jan 1970", UpcomingTab.inOrbLine(slow, f));
        slow.openEnd = true;
        assertEquals("In orb 1 Jan 1970 – …", UpcomingTab.inOrbLine(slow, f));
        assertEquals("◆ 1 Jan 1970", UpcomingTab.exactLine(slow, f));
        assertEquals("", UpcomingTab.exactLine(span(Ephemeris.PLUTO, 3, Ephemeris.SUN, 0, 10, 50), f));
        assertEquals(Ephemeris.GLYPHS[Ephemeris.PLUTO] + " △ natal " + Ephemeris.GLYPHS[Ephemeris.MERCURY],
                UpcomingTab.spanTitle(slow, false));
        assertEquals(Ephemeris.GLYPHS[Ephemeris.SUN] + " Sun ☍ natal MC", UpcomingTab.spanTitle(fast, true));
        assertEquals(Ephemeris.GLYPHS[Ephemeris.SUN] + "☍MC", UpcomingTab.barLabel(fast, false));
        assertEquals(Ephemeris.GLYPHS[Ephemeris.SUN] + " Sun ☍ MC", UpcomingTab.barLabel(fast, true));

        Sky.Event sat = new Sky.Event();
        sat.type = Sky.TRANSIT_EXACT; sat.body = Ephemeris.SATURN;
        Sky.Event mars = new Sky.Event();
        mars.type = Sky.TRANSIT_BEGIN; mars.body = Ephemeris.MARS;
        Sky.Event station = new Sky.Event();
        station.type = Sky.STATION_R; station.body = Ephemeris.SATURN;
        List<Sky.Event> day = new ArrayList<>();
        day.add(sat); day.add(mars); day.add(station);
        List<Sky.Event> kept = UpcomingTab.fastOnly(day);
        assertEquals(2, kept.size());                       // Saturn's transit goes to the slow screen; its station stays
        assertTrue(kept.get(0) == mars && kept.get(1) == station);
    }

    private static AspectSpans.Span span(int body, int aspect, int natal, long start, long end, long exact) {
        AspectSpans.Span sp = new AspectSpans.Span();
        sp.body = body; sp.aspect = aspect; sp.natal = natal;
        sp.start = start; sp.end = end;
        sp.exacts.add(exact);
        return sp;
    }

    /**
     * Vedic mode uses graha drishti: every planet casts the 7th aspect, Mars also the 4th and 8th,
     * Jupiter (and Rahu and Ketu) the 5th and 9th, Saturn the 3rd and 10th, counted forward from the
     * planet. No Chiron, Uranus, Neptune, Pluto, MC or minor aspects; Ketu sits opposite Rahu.
     */
    @Test public void vedicModeUsesGrahaDrishti() {
        Settings s = sampleChart();
        s.applyStyle(Settings.STYLE_VEDIC);
        s.aspectMode = Settings.MODE_BOTH;
        assertTrue(s.vedicAspects);
        assertFalse(s.includeChiron || s.outerPlanets || s.minorAspects);
        double[] natal = TransitEngine.natalPoints(s);
        assertTrue(Double.isNaN(natal[Ephemeris.MC]));
        assertTrue(Double.isNaN(natal[Ephemeris.URANUS]) && Double.isNaN(natal[Ephemeris.PLUTO]));
        assertFalse(Double.isNaN(natal[Ephemeris.KETU]));
        long t0 = java.time.Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
        boolean sawMars4th = false, sawSaturn3rd = false, sawJupiter9th = false;
        for (long t = t0; t < t0 + 730L * 86_400_000L; t += 3L * 86_400_000L) {
            double[] sky = TransitEngine.skyPoints(s, t);
            assertEquals(180, Math.abs(Sky.wrap(sky[Ephemeris.KETU] - sky[Ephemeris.NODE])), 1e-9);
            for (TransitEngine.Transit x : TransitEngine.find(s, t)) {
                for (int b : new int[]{x.transiting, x.natal}) {
                    assertTrue(x.title(), b != Ephemeris.CHIRON && b != Ephemeris.URANUS && b != Ephemeris.NEPTUNE
                            && b != Ephemeris.PLUTO && b != Ephemeris.MC);
                }
                boolean allowed = false;
                for (int a : TransitEngine.aspectsOf(s, x.transiting)) allowed |= a == x.aspect;
                assertTrue(x.title(), allowed);
                // Whole sign: the other point is in the sign the planet sees (one way: that many signs ahead)
                assertTrue(x.title(), x.wholeSign && TransitEngine.seesSign(x.transitLon, x.otherLon, x.aspect));
                sawMars4th |= x.transiting == Ephemeris.MARS && x.aspect == TransitEngine.V_4TH;
                sawSaturn3rd |= x.transiting == Ephemeris.SATURN && x.aspect == TransitEngine.V_3RD;
                sawJupiter9th |= x.transiting == Ephemeris.JUPITER && x.aspect == TransitEngine.V_9TH;
            }
        }
        assertTrue(sawMars4th && sawSaturn3rd && sawJupiter9th);
    }

    /** Western mode keeps the angle aspects, both ways round, and never a Vedic one. */
    @Test public void westernModeKeepsAngleAspects() {
        Settings s = sampleChart();
        s.applyStyle(Settings.STYLE_VEDIC);
        s.applyStyle(Settings.STYLE_WESTERN);       // back again: Chiron and Uranus to Pluto return
        assertFalse(s.vedicAspects);
        assertTrue(s.includeChiron && s.outerPlanets);
        s.aspectMode = Settings.MODE_BOTH;
        long t0 = java.time.Instant.parse("2026-01-01T00:00:00Z").toEpochMilli();
        for (long t = t0; t < t0 + 365L * 86_400_000L; t += 7L * 86_400_000L) {
            for (TransitEngine.Transit x : TransitEngine.find(s, t)) {
                assertTrue(x.title(), x.aspect < TransitEngine.FIRST_VEDIC);
                assertTrue(x.transiting != Ephemeris.KETU && x.natal != Ephemeris.KETU);
            }
        }
    }

    /** Tapping an aspect explains it in a sentence or two, not just keywords. */
    @Test public void explainSaysWhatAnAspectMeans() {
        Settings s = sampleChart();
        long now = java.time.Instant.parse("2026-12-16T05:30:00Z").toEpochMilli();
        for (int style : new int[]{Settings.STYLE_WESTERN, Settings.STYLE_VEDIC}) {
            s.applyStyle(style);
            s.aspectMode = Settings.MODE_BOTH;
            List<TransitEngine.Transit> all = TransitEngine.find(s, now);
            assertFalse(all.isEmpty());
            for (TransitEngine.Transit x : all) {
                String e = Meanings.explain(x);
                assertNotNull(e);
                assertTrue(x.title() + ": " + e, e.length() > 60 && e.endsWith("."));
                assertFalse(e.contains("null"));
            }
        }
    }

    /** Widget text wraps while there's room: the line taking the most lines gives one back first, the lowest on a tie. */
    @Test public void widgetTextWrapsWhileItFits() {
        WidgetWrap.Line[] lines = {WidgetWrap.line(1, 1, 3), WidgetWrap.line(2, 2, 6)};
        assertArrayEquals(new int[]{3, 6}, WidgetWrap.choose(lines, n -> true));
        assertArrayEquals(new int[]{3, 2}, WidgetWrap.choose(lines, n -> n[0] + n[1] <= 5));
        assertArrayEquals(new int[]{2, 2}, WidgetWrap.choose(lines, n -> n[0] + n[1] <= 4));
        assertArrayEquals(new int[]{1, 2}, WidgetWrap.choose(lines, n -> false));   // out of room: fewest lines, cut off
        assertEquals(-1, WidgetWrap.pickToShorten(lines, new int[]{1, 2}));
    }
}
