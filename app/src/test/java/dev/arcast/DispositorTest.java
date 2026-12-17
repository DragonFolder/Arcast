package dev.arcast;
import org.junit.Test;
import static org.junit.Assert.*;
public class DispositorTest {
    private static double[] at(int... signs) {
        double[] l = new double[11];
        for (int i = 0; i < 11; i++) l[i] = i < signs.length ? signs[i] * 30 + 15 : 0;
        return l;
    }
    @Test public void singleFinal() {
        // Sun Pisces, Moon Sag, Mercury Pisces, Venus Aries, Mars Sag, Jupiter Pisces (own), Saturn Sag
        assertEquals(Ephemeris.JUPITER, Dispositor.finalOf(at(11, 8, 11, 0, 8, 11, 8)));
    }
    @Test public void twoInOwnSignsIsNone() {
        // Jupiter in Pisces and Saturn in Capricorn, both in their own signs
        assertEquals(-1, Dispositor.finalOf(at(11, 11, 11, 11, 11, 11, 9)));
    }
    @Test public void mutualReceptionIsNone() {
        // Venus in Aries, Mars in Taurus: a loop; everyone else in Aries/Taurus
        assertEquals(-1, Dispositor.finalOf(at(0, 1, 0, 0, 1, 0, 1)));
    }
    @Test public void rulers() {
        assertEquals(Ephemeris.SATURN, Dispositor.ruler(315));
        assertEquals(Ephemeris.MARS, Dispositor.ruler(225));
        assertEquals(Ephemeris.MARS, Dispositor.ruler(-5 + 360 * 0 + 5));
    }
}
