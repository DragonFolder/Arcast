package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/**
 * Checks Arcast's built-in ephemeris and sky events against reference values from the
 * Swiss Ephemeris (the files in src/test/resources were made with pyswisseph 2.10).
 */
public class AccuracyTest {
    private static final long MIN = 60_000L, HOUR = 3_600_000L, DAY = 86_400_000L;

    private static List<double[]> csv(String name) throws Exception {
        List<double[]> rows = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                AccuracyTest.class.getClassLoader().getResourceAsStream(name), StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.startsWith("#") || line.trim().isEmpty()) continue;
                String[] p = line.split(",");
                double[] v = new double[p.length];
                for (int i = 0; i < p.length; i++) {
                    String x = p[i].trim();
                    v[i] = x.equals("S") ? 0 : x.equals("L") ? 1 : Double.parseDouble(x);
                }
                rows.add(v);
            }
        }
        return rows;
    }

    private static double diff(double a, double b) { return Math.abs(Sky.wrap(a - b)); }

    private static Settings tropical() {
        Settings s = new Settings();
        s.includeChiron = true;
        return s;
    }

    @Test public void planetPositions() throws Exception {
        // limits in degrees: Sun..Pluto 4′ (Moon 6′), mean node 1′, true node 3′, Chiron 1′
        double[] limit = {4, 6, 4, 4, 4, 4, 4, 4, 4, 4, 1};
        double[] worst = new double[13];
        for (double[] row : csv("positions.csv")) {
            long t = (long) row[0];
            double[] p = Ephemeris.positions(t);
            for (int i = 0; i <= 10; i++) worst[i] = Math.max(worst[i], diff(p[i], row[1 + i]) * 60);
            worst[11] = Math.max(worst[11], diff(Ephemeris.trueNode(t), row[12]) * 60);
            worst[12] = Math.max(worst[12], diff(Ephemeris.chiron(t), row[13]) * 60);
        }
        for (int i = 0; i <= 10; i++) {
            assertTrue(Ephemeris.NAMES[i] + " off by " + worst[i] + "′", worst[i] <= limit[i]);
        }
        assertTrue("true node off by " + worst[11] + "′", worst[11] <= 3);
        assertTrue("Chiron off by " + worst[12] + "′", worst[12] <= 1);
    }

    @Test public void houseCusps() throws Exception {
        for (double[] row : csv("houses.csv")) {
            double[] c = Ephemeris.houses((long) row[0], row[1], row[2], (int) row[3], 0);
            for (int k = 0; k < 12; k++) {
                double d = diff(c[k], row[4 + k]);
                assertTrue(Ephemeris.HOUSE_SYSTEMS[(int) row[3]] + " cusp " + (k + 1) + " off by " + d + "°", d < 0.02);
            }
        }
    }

    @Test public void ayanamsas() throws Exception {
        for (double[] row : csv("ayanamsa.csv")) {
            for (int k = 0; k < 4; k++) {
                assertEquals(Ephemeris.AYANAMSA_NAMES[k], row[1 + k], Ephemeris.ayanamsa(k, (long) row[0]), 0.001);
            }
        }
    }

    private static final long FROM = 1767225600000L;   // 2026-01-01
    private static final long TO = 1861920000000L;     // 2029-01-01

    @Test public void newAndFullMoons() throws Exception {
        List<Sky.Event> ours = Sky.lunations(tropical(), FROM, TO, false);
        List<double[]> ref = csv("lunations.csv");
        assertEquals("number of New and Full Moons", ref.size(), ours.size());
        for (double[] row : ref) {
            long best = Long.MAX_VALUE;
            for (Sky.Event e : ours) best = Math.min(best, Math.abs(e.time - (long) row[0]));
            assertTrue("lunation off by " + best / MIN + " min", best <= 15 * MIN);
        }
    }

    @Test public void eclipses() throws Exception {
        List<Sky.Event> ours = new ArrayList<>();
        for (Sky.Event e : Sky.lunations(tropical(), FROM, TO, false)) {
            if (e.type == Sky.SOLAR_ECLIPSE || e.type == Sky.LUNAR_ECLIPSE) ours.add(e);
        }
        List<double[]> ref = csv("eclipses.csv");
        for (double[] row : ref) {
            int type = row[1] == 0 ? Sky.SOLAR_ECLIPSE : Sky.LUNAR_ECLIPSE;
            boolean found = false;
            for (Sky.Event e : ours) if (e.type == type && Math.abs(e.time - (long) row[0]) < DAY) found = true;
            if (!found) fail("missed the " + (type == Sky.SOLAR_ECLIPSE ? "solar" : "lunar") + " eclipse at " + (long) row[0]);
        }
        // ours may also flag penumbral lunar eclipses, but not many more than that
        assertTrue("too many eclipses: " + ours.size(), ours.size() <= ref.size() + 4);
    }

    @Test public void stations() throws Exception {
        List<Sky.Event> ours = Sky.stations(tropical(), FROM, TO);
        List<double[]> ref = csv("stations.csv");
        assertEquals("number of stations", ref.size(), ours.size());
        for (double[] row : ref) {
            long best = Long.MAX_VALUE;
            for (Sky.Event e : ours) {
                if (e.body != (int) row[1]) continue;
                if ((e.type == Sky.STATION_R ? 0 : 1) != (int) row[2]) continue;
                best = Math.min(best, Math.abs(e.time - (long) row[0]));
            }
            // planets barely move around a station, so its exact time is soft; 12 h is still under an arcminute
            assertTrue(Ephemeris.NAMES[(int) row[1]] + " station off by " + best / HOUR + " h", best <= 12 * HOUR);
        }
    }

    @Test public void sunriseAndSunset() throws Exception {
        for (double[] row : csv("sun.csv")) {
            long t = (long) row[0];
            List<Long> ours = Sky.sunEvents(row[1], row[2], t - 6 * HOUR, t + 6 * HOUR, row[3] == 1);
            assertEquals(1, ours.size());
            assertTrue("sun off by " + Math.abs(ours.get(0) - t) / 1000 + " s", Math.abs(ours.get(0) - t) <= 2 * MIN);
        }
    }

    @Test public void planetaryHourInManila() {
        // Wednesday 16 Dec 2026, 09:30 in Manila: Mercury's day; the 4th hour belongs to Jupiter
        long t = 1797384600000L;    // 2026-12-16T01:30:00Z
        Sky.Hour h = Sky.planetaryHour(t, 14.5995, 120.9842);
        assertEquals(Ephemeris.MERCURY, h.dayRuler);
        assertEquals(4, h.number);
        assertEquals(Ephemeris.JUPITER, h.ruler);
        assertTrue(h.start <= t && t < h.end);
    }

    @Test public void voidOfCourseEndsAtTheMoonsIngress() {
        Settings s = tropical();
        long t = FROM;
        for (int i = 0; i < 20; i++) {
            long[] v = Sky.voidOfCourse(s, t, true);
            assertTrue(v[0] < v[1]);
            int before = Ephemeris.signOf(Ephemeris.positions(v[1] - MIN)[Ephemeris.MOON]);
            int after = Ephemeris.signOf(Ephemeris.positions(v[1] + MIN)[Ephemeris.MOON]);
            assertTrue("the void should end as the Moon changes sign", before != after);
            assertEquals(after, (int) v[2]);
            t = v[1] + MIN;
        }
    }
}
