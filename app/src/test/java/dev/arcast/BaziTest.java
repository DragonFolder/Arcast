package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

import org.junit.Test;

/** BaZi pillars, solar terms, Ten Gods, day officers and luck pillars. */
public class BaziTest {
    private static final long MIN = 60_000L, HOUR = 60 * MIN;
    private static final TimeZone MANILA = TimeZone.getTimeZone("Asia/Manila");

    private static long at(TimeZone tz, int y, int mo, int d, int h, int mi) {
        Calendar c = Calendar.getInstance(tz);
        c.clear();
        c.set(y, mo - 1, d, h, mi, 0);
        return c.getTimeInMillis();
    }

    private static long utc(int y, int mo, int d, int h, int mi) { return at(TimeZone.getTimeZone("UTC"), y, mo, d, h, mi); }

    private static void assertNear(String what, long expected, long actual, long tolerance) {
        assertTrue(what + ": off by " + (actual - expected) / MIN + " min", Math.abs(actual - expected) <= tolerance);
    }

    @Test
    public void jan1_2000IsWuWu() {
        int p = Bazi.dayPillar(2000, 1, 1);
        assertEquals("戊午", Bazi.name(p, Bazi.STYLE_CHINESE));
        assertEquals("Wu Wu", Bazi.name(p, Bazi.STYLE_PINYIN));
        assertEquals("Yang Earth · Fire Horse", Bazi.name(p, Bazi.STYLE_ENGLISH));
        assertEquals("yang Earth · Fire Horse", Bazi.elements(p));
        assertEquals("\u26AA\u26F0\uFE0F · 🔥🐎", Bazi.name(p, Bazi.STYLE_EMOJI));
    }

    @Test
    public void stemCombinesAndClashes() {
        // Jia–Ji, Yi–Geng, Bing–Xin, Ding–Ren, Wu–Gui combine
        int[][] combine = {{0, 5}, {1, 6}, {2, 7}, {3, 8}, {4, 9}};
        for (int[] c : combine) {
            assertTrue(Bazi.stemCombine(c[0], c[1]));
            assertTrue(Bazi.stemCombine(c[1], c[0]));
        }
        // Jia–Geng, Yi–Xin, Bing–Ren, Ding–Gui clash; Wu and Ji (Earth) clash nothing
        int[][] clash = {{0, 6}, {1, 7}, {2, 8}, {3, 9}};
        for (int[] c : clash) assertTrue(Bazi.stemClash(c[0], c[1]));
        int clashes = 0, combines = 0;
        for (int a = 0; a < 10; a++) {
            for (int b = 0; b < 10; b++) {
                if (Bazi.stemClash(a, b)) clashes++;
                if (Bazi.stemCombine(a, b)) combines++;
            }
        }
        assertEquals(8, clashes);
        assertEquals(10, combines);
        assertFalse(Bazi.stemClash(4, 5));
        assertFalse(Bazi.stemClash(2, 2));
    }

    @Test
    public void hiddenStemsStartWithTheBranchElement() {
        for (int b = 0; b < 12; b++) {
            assertTrue(Bazi.HIDDEN[b].length >= 1 && Bazi.HIDDEN[b].length <= 3);
            assertEquals("branch " + b, Bazi.BRANCH_ELEMENT[b], Bazi.element(Bazi.HIDDEN[b][0]));
        }
        assertArrayEquals(new int[]{0, 2, 4}, Bazi.HIDDEN[2]);   // Yin: Jia, Bing, Wu
    }

    @Test
    public void dec18_2026() {
        Bazi.Moment m = Bazi.at(at(MANILA, 2026, 12, 18, 9, 53), MANILA, true);
        assertEquals("丙寅", Bazi.name(m.day, Bazi.STYLE_CHINESE));     // Bing Yin day
        assertEquals("庚子", Bazi.name(m.month, Bazi.STYLE_CHINESE));   // Geng Zi month
        assertEquals("丙午", Bazi.name(m.year, Bazi.STYLE_CHINESE));    // Bing Wu year
        assertEquals("癸巳", Bazi.name(m.hour, Bazi.STYLE_CHINESE));    // Gui Si hour
        assertEquals("Full", Bazi.OFFICER_EN[m.officer]);
        assertEquals(at(MANILA, 2026, 12, 18, 11, 0), m.hourEnd);
        assertEquals(at(MANILA, 2026, 12, 18, 23, 0), m.dayEnd);
        assertEquals("Minor Cold", Bazi.JIE_EN[(m.jie + 1) % 12]);
        // Xiao Han, Jan 5 2027 14:10 UTC by the Swiss Ephemeris
        assertNear("Xiao Han 2027", utc(2027, 1, 5, 14, 10), m.termNext, 30 * MIN);
        // Da Xue, Dec 7 2026 02:53 UTC
        assertNear("Da Xue 2026", utc(2026, 12, 7, 2, 53), m.termPrev, 30 * MIN);
    }

    @Test
    public void liChun2026() {
        // Published: Feb 4 2026, 04:02 Beijing time (Feb 3 20:02 UTC); the Swiss Ephemeris agrees
        long lc = Bazi.liChunAfter(utc(2026, 1, 1, 0, 0));
        assertNear("Li Chun 2026", utc(2026, 2, 3, 20, 2), lc, 30 * MIN);
        // Just before Li Chun the year is still Yi Si (2025), just after it's Bing Wu
        TimeZone bj = TimeZone.getTimeZone("Asia/Shanghai");
        assertEquals("乙巳", Bazi.name(Bazi.at(lc - 2 * HOUR, bj, true).year, Bazi.STYLE_CHINESE));
        assertEquals("丙午", Bazi.name(Bazi.at(lc + 2 * HOUR, bj, true).year, Bazi.STYLE_CHINESE));
        assertEquals("庚寅", Bazi.name(Bazi.at(lc + 2 * HOUR, bj, true).month, Bazi.STYLE_CHINESE));
    }

    @Test
    public void dayTurnsAt11Pm() {
        Bazi.Moment late = Bazi.at(at(MANILA, 2026, 12, 18, 23, 30), MANILA, true);
        assertEquals("丁卯", Bazi.name(late.day, Bazi.STYLE_CHINESE));
        assertEquals("庚子", Bazi.name(late.hour, Bazi.STYLE_CHINESE));   // Rat hour of a Ding day
        Bazi.Moment midnight = Bazi.at(at(MANILA, 2026, 12, 18, 23, 30), MANILA, false);
        assertEquals("丙寅", Bazi.name(midnight.day, Bazi.STYLE_CHINESE));
        assertEquals("庚子", Bazi.name(midnight.hour, Bazi.STYLE_CHINESE));
    }

    @Test
    public void publishedChart() {
        // Bruce Lee, Nov 27 1940, 7:12 AM in San Francisco: published as 庚辰 丁亥 甲戌 戊辰
        TimeZone sf = TimeZone.getTimeZone("America/Los_Angeles");
        long birth = at(sf, 1940, 11, 27, 7, 12);
        Bazi.Chart c = Bazi.chart(1940, 11, 27, 7, 12, birth, true, Bazi.MALE, true);
        assertEquals("庚辰", Bazi.name(c.year, Bazi.STYLE_CHINESE));
        assertEquals("丁亥", Bazi.name(c.month, Bazi.STYLE_CHINESE));
        assertEquals("甲戌", Bazi.name(c.day, Bazi.STYLE_CHINESE));
        assertEquals("戊辰", Bazi.name(c.hour, Bazi.STYLE_CHINESE));
        // A yang (Geng) year and male: luck pillars run forward from Ding Hai, starting at about age 3
        assertTrue(c.forward);
        List<Bazi.Luck> luck = Bazi.luck(c, 3);
        assertEquals("戊子", Bazi.name(luck.get(0).pillar, Bazi.STYLE_CHINESE));
        assertEquals("己丑", Bazi.name(luck.get(1).pillar, Bazi.STYLE_CHINESE));
        // Next jie (Da Xue) Dec 7 1940 05:58 UTC: about 9.7 days → 3.2 years
        assertEquals(3.2, c.startAge, 0.1);
        Bazi.Chart f = Bazi.chart(1940, 11, 27, 7, 12, birth, true, Bazi.FEMALE, true);
        assertFalse(f.forward);
        assertEquals("丙戌", Bazi.name(Bazi.luck(f, 1).get(0).pillar, Bazi.STYLE_CHINESE));
        Bazi.Chart none = Bazi.chart(1940, 11, 27, 7, 12, birth, true, -1, true);
        assertTrue(Bazi.luck(none, 3).isEmpty());
        assertNull(Bazi.luckAt(none, birth + 100 * 86_400_000L * 365));
        assertNotNull(Bazi.luckAt(c, at(sf, 1960, 1, 1, 0, 0)));
    }

    @Test
    public void tenGods() {
        int bing = 2;
        assertEquals("Friend", Bazi.TEN_GODS[Bazi.tenGod(bing, 2)]);
        assertEquals("Rob Wealth", Bazi.TEN_GODS[Bazi.tenGod(bing, 3)]);
        assertEquals("Indirect Wealth", Bazi.TEN_GODS[Bazi.tenGod(bing, 6)]);   // Geng: Fire controls Metal, same polarity
        assertEquals("Direct Officer", Bazi.TEN_GODS[Bazi.tenGod(bing, 9)]);    // Gui
        assertEquals("Seven Killings", Bazi.TEN_GODS[Bazi.tenGod(bing, 8)]);    // Ren
        assertEquals("Eating God", Bazi.TEN_GODS[Bazi.tenGod(bing, 4)]);        // Wu
        assertEquals("Direct Resource", Bazi.TEN_GODS[Bazi.tenGod(bing, 1)]);   // Yi
        assertEquals("Indirect Resource", Bazi.TEN_GODS[Bazi.tenGod(bing, 0)]); // Jia
    }

    @Test
    public void relationsAndNames() {
        assertTrue(Bazi.clash(2, 8));     // Tiger and Monkey
        assertTrue(Bazi.clash(0, 6));     // Rat and Horse
        assertFalse(Bazi.clash(2, 7));
        assertTrue(Bazi.combine(0, 1));   // Rat and Ox
        assertTrue(Bazi.combine(5, 8));   // Snake and Monkey
        assertFalse(Bazi.combine(0, 2));
        assertEquals("Bing (yang Fire)", Bazi.stemName(2, Bazi.STYLE_PINYIN));
        assertEquals("丙 (yang Fire)", Bazi.stemName(2, Bazi.STYLE_CHINESE));
        assertEquals("Day Master: Yang Fire", Bazi.dayMaster(2, Bazi.STYLE_ENGLISH));
        assertEquals("Day Master 丙 (yang Fire)", Bazi.dayMaster(2, Bazi.STYLE_CHINESE));
        assertEquals("满 Full day", Bazi.officerName(2, Bazi.STYLE_CHINESE));
        assertEquals("Yang Metal · Water Rat", Bazi.name(Bazi.pillar(6, 0), Bazi.STYLE_ENGLISH));
    }
}
