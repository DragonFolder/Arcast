package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

/** Destiny Matrix mode (AidaKaze only): the reduce rule, the matrix points, the age line and the cards. */
public class DestinyMatrixTest {

    @Test public void todayMatchesTheSketch() {
        assertEquals(13, DestinyMatrix.today(LocalDate.of(2027, 1, 1)));   // 1 + 1 + (2+0+2+7) = 13
        assertEquals("XIII Death", DestinyMatrix.card(13));
    }

    @Test public void reducesTo1Through22() {
        assertEquals(22, DestinyMatrix.r(22));
        assertEquals(5, DestinyMatrix.r(23));
        assertEquals(4, DestinyMatrix.r(31));
        assertEquals(22, DestinyMatrix.r(0));
        for (int n = 1; n < 400; n++) {
            int k = DestinyMatrix.r(n);
            assertTrue(k >= 1 && k <= 22);
        }
    }

    @Test public void matrixPoints() {
        DestinyMatrix.Matrix m = DestinyMatrix.of(1990, 9, 8);
        assertEquals(8, m.a);    // day
        assertEquals(9, m.b);    // month
        assertEquals(19, m.c);   // 1+9+9+0
        assertEquals(9, m.d);    // 8+9+19 = 36 → 9
        assertEquals(9, m.e);    // 8+9+19+9 = 45 → 9
        assertEquals(17, m.f);
        assertEquals(10, m.g);
        assertEquals(10, m.h);
        assertEquals(17, m.i);
        int[] p = DestinyMatrix.points(m, 3);
        assertEquals(6, p.length);
        assertEquals(DestinyText.POINT.length, p.length);
        assertEquals(1, DestinyMatrix.hit(9, p));   // Soul comes first
        assertEquals(-1, DestinyMatrix.hit(21, p));
    }

    @Test public void ageLine() {
        DestinyMatrix.Matrix m = DestinyMatrix.of(1990, 9, 8);
        assertEquals(m.a, DestinyMatrix.yearArcana(m, 0));
        assertEquals(m.f, DestinyMatrix.yearArcana(m, 10));
        assertEquals(m.b, DestinyMatrix.yearArcana(m, 20));
        for (double age = 0; age < 100; age += 0.5) {
            int k = DestinyMatrix.yearArcana(m, age);
            assertTrue(k >= 1 && k <= 22);
        }
        double age = DestinyMatrix.age(LocalDate.of(1990, 9, 8), LocalDate.of(2027, 1, 1));
        assertTrue(age > 36.3 && age < 36.4);
        assertEquals(0.0, DestinyMatrix.age(LocalDate.of(1990, 9, 8), LocalDate.of(1990, 9, 8)), 1e-9);
    }

    @Test public void wordingIsComplete() {
        assertEquals(23, DestinyText.NAME.length);
        assertEquals("Justice", DestinyText.NAME[8]);
        assertEquals("Strength", DestinyText.NAME[11]);
        assertEquals("The Fool", DestinyText.NAME[22]);
        for (int n = 1; n <= 22; n++) {
            assertTrue(DestinyText.SHORT[n].length() > 0);
            assertTrue(DestinyText.LONG[n].length() > 0);
            assertTrue(DestinyText.TIP[n].length() > 0);
            assertNotNull(Plain.explain("arc:" + n));
        }
        assertEquals(DestinyText.POINT.length, DestinyText.POINT_FROM.length);
        assertEquals(DestinyText.POINT.length, DestinyText.POINT_LINE.length);
        for (int i = 0; i < DestinyText.POINT.length; i++) assertNotNull(Plain.explain("dmpoint:" + i));
        assertNotNull(Plain.explain("dmtoday"));
        assertNull(DestinyMatrix.explain("arc", 23));
    }

    @Test public void systemSwitch() {
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.COLORS.length);
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.LINES.length);
        assertEquals("Destiny Matrix", Settings.SYSTEM_NAMES[Settings.SYSTEM_DM]);
        Settings s = new Settings();
        s.dmActive = true;
        assertEquals(Settings.SYSTEM_DM, s.system());
        assertTrue(s.notAstrology());
    }
}
