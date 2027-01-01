package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

/** Numerology mode (0.52): the Pythagorean math, the cycle changes, the wording and the cards. */
public class NumerologyTest {

    /** The sketch's sample: born Sep 8, on Jan 1 2027. */
    @Test public void matchesTheSketch() {
        Numerology.Day d = Numerology.at(LocalDate.of(2027, 1, 1), 9, 8, false);
        assertEquals(1, d.personalYear);    // 9 + 8 + (2+0+2+7 = 11) = 28 → 10 → 1
        assertEquals(2, d.personalMonth);   // 1 + 1
        assertEquals(3, d.personalDay);     // 2 + 1
        assertEquals(4, d.universalDay);    // 1 + 1 + 11 = 13 → 4
        assertEquals(11, d.universalYear);  // a master number, kept
        assertTrue(d.newYear);
        assertEquals("New personal year 1 starts today", Numerology.cycleStrip(d));
        assertEquals("Start the project you keep putting off. Tell one person about it today.", Numerology.advice(d));
        assertEquals("Expression", Numerology.keyword(3));
    }

    @Test public void cyclesChange() {
        Numerology.Day feb1 = Numerology.at(LocalDate.of(2027, 2, 1), 9, 8, false);
        assertFalse(feb1.newYear);
        assertTrue(feb1.newMonth);
        assertEquals("New personal month 3 starts today", Numerology.cycleStrip(feb1));
        Numerology.Day mid = Numerology.at(LocalDate.of(2027, 2, 14), 9, 8, false);
        assertNull(Numerology.cycleStrip(mid));
        // From the birthday: before Sep 8 the personal year still counts from 2026 (9 + 8 + 10 = 27 → 9)
        Numerology.Day early = Numerology.at(LocalDate.of(2027, 1, 1), 9, 8, true);
        assertEquals(9, early.personalYear);
        assertFalse(early.newYear);
        Numerology.Day bday = Numerology.at(LocalDate.of(2027, 9, 8), 9, 8, true);
        assertEquals(1, bday.personalYear);
        assertTrue(bday.newYear);
        // Feb 29 birthdays move to Feb 28 in other years
        assertEquals(LocalDate.of(2027, 2, 28), Numerology.birthday(2027, 2, 29));
    }

    @Test public void reduces() {
        assertEquals(1, Numerology.reduce(28));
        assertEquals(2, Numerology.reduce(11));
        assertEquals(11, Numerology.reduceMaster(29));
        assertEquals(22, Numerology.reduceMaster(22));
        assertEquals(4, Numerology.reduceMaster(13));
        assertEquals(4, Numerology.lifePath(1990, 6, 15));   // 6 + 6 + 1 = 13 → 4
        assertEquals(11, Numerology.birthdayNumber(29));
    }

    @Test public void everyNumberHasItsWords() {
        for (int n : new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 22}) {
            assertNotNull(NumerologyText.KEYWORD[n]);
            assertNotNull(NumerologyText.MEANING[n]);
            assertNotNull(NumerologyText.DAY_TIP[n]);
            assertNotNull(NumerologyText.YEAR_TIP[n]);
            assertNotNull(Plain.explain("num:" + n));
        }
        assertNull(Plain.explain("num:10"));
        for (String k : new String[]{"numpd", "numpm", "numpy", "numud", "numuy", "numlp"}) assertNotNull(k, Plain.explain(k));
        // Every day of a few years gives numbers with words, and advice short enough for the widget
        LocalDate d = LocalDate.of(2026, 1, 1);
        for (int i = 0; i < 3 * 366; i++, d = d.plusDays(1)) {
            Numerology.Day x = Numerology.at(d, 2, 29, true);
            assertNotNull(Numerology.keyword(x.personalDay));
            assertNotNull(Numerology.keyword(x.universalDay));
            assertNotNull(Numerology.keyword(x.universalYear));
            assertTrue(Numerology.advice(x).length() <= 110);
        }
    }

    @Test public void numerologyIsItsOwnSystem() {
        assertEquals("Numerology", Settings.SYSTEM_NAMES[Settings.SYSTEM_NUM]);
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.COLORS.length);
        assertEquals(Settings.SYSTEM_NAMES.length, SystemSwitch.LINES.length);
        Settings s = new Settings();
        s.numActive = true;
        assertEquals(Settings.SYSTEM_NUM, s.system());
        assertTrue(s.notAstrology());
    }
}
