package dev.arcast;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

import org.junit.Test;

/** The BaZi Upcoming calendar: a month of day pillars and a BaZi year of months. */
public class BaziCalendarTest {
    private static final TimeZone MANILA = TimeZone.getTimeZone("Asia/Manila");

    private static String day(long t) {
        SimpleDateFormat f = new SimpleDateFormat("MMM d yyyy", Locale.US);
        f.setTimeZone(MANILA);
        return f.format(new Date(t));
    }

    private static long at(int y, int mo, int d, int h) {
        Calendar c = Calendar.getInstance(MANILA);
        c.clear();
        c.set(y, mo - 1, d, h, 0, 0);
        return c.getTimeInMillis();
    }

    @Test
    public void december2026Days() {
        BaziCalendar.Month m = BaziCalendar.month(2026, Calendar.DECEMBER, MANILA, null);
        assertEquals(31, m.days);
        assertEquals("己酉", Bazi.name(m.pillar[1], Bazi.STYLE_CHINESE));
        assertEquals("丙寅", Bazi.name(m.pillar[18], Bazi.STYLE_CHINESE));
        assertEquals("己卯", Bazi.name(m.pillar[31], Bazi.STYLE_CHINESE));
        // Da Xue (Major Snow) starts the Rat month on Dec 7; no other term falls in December
        for (int d = 1; d <= 31; d++) assertEquals("term on " + d, d == 7, m.termAt[d] != 0);
        assertEquals("Dec 7 2026", day(m.termAt[7]));
        assertEquals(9, m.jie[6]);      // Start of Winter month (Pig)
        assertEquals(10, m.jie[7]);     // the term's own day counts in the new month
        assertEquals(10, m.jie[18]);    // Major Snow month (Rat)
        assertEquals("Full", Bazi.OFFICER_EN[m.officer[18]]);
        // The day officer repeats on the day the month changes
        assertEquals(m.officer[6], m.officer[7]);
        for (int d = 1; d <= 31; d++) assertEquals(0, m.marks[d]);   // no chart, no marks
    }

    @Test
    public void baziYear2026() {
        BaziCalendar.Year y = BaziCalendar.year(2026, null);
        assertEquals("丙午", Bazi.name(y.pillar, Bazi.STYLE_CHINESE));
        String[] starts = {"Feb 4 2026", "Mar 5 2026", "Apr 5 2026", "May 5 2026", "Jun 5 2026", "Jul 7 2026",
                "Aug 7 2026", "Sep 7 2026", "Oct 8 2026", "Nov 7 2026", "Dec 7 2026", "Jan 5 2027", "Feb 4 2027"};
        for (int k = 0; k <= 12; k++) assertEquals("month " + k, starts[k], day(y.start[k]));
        String[] months = {"庚寅", "辛卯", "壬辰", "癸巳", "甲午", "乙未", "丙申", "丁酉", "戊戌", "己亥", "庚子", "辛丑"};
        for (int k = 0; k < 12; k++) assertEquals(months[k], Bazi.name(y.month[k], Bazi.STYLE_CHINESE));
        assertEquals(10, BaziCalendar.monthAt(y, at(2026, 12, 21, 12)));
        assertEquals(-1, BaziCalendar.monthAt(y, at(2027, 3, 1, 12)));
        // Each start matches the month Bazi.at gives just after it
        for (int k = 0; k < 12; k++) {
            assertEquals(y.month[k], Bazi.at(y.start[k] + 60_000L, MANILA, true).month);
            if (k > 0) assertEquals(y.month[k - 1], Bazi.at(y.start[k] - 60_000L, MANILA, true).month);
        }
    }

    @Test
    public void solarYearTurnsAtLiChun() {
        assertEquals(2026, BaziCalendar.solarYearAt(at(2027, 1, 20, 12), MANILA));
        assertEquals(2027, BaziCalendar.solarYearAt(at(2027, 2, 10, 12), MANILA));
        assertEquals(2026, BaziCalendar.solarYearAt(at(2026, 12, 21, 12), MANILA));
    }

    @Test
    public void marksAgainstAChart() {
        Bazi.Chart ch = new Bazi.Chart();
        ch.day = Bazi.pillar(2, 8);    // 丙申: Day Master Bing (yang Fire), Monkey day branch
        ch.year = Bazi.pillar(1, 1);   // 乙丑: Ox year branch
        assertEquals(BaziCalendar.CLASH, BaziCalendar.marks(ch, Bazi.pillar(2, 2)));    // 丙寅: Tiger clashes Monkey
        assertEquals(BaziCalendar.COMBINE, BaziCalendar.marks(ch, Bazi.pillar(3, 5)));  // 丁巳: Snake combines Monkey
        assertEquals(BaziCalendar.CLASH, BaziCalendar.marks(ch, Bazi.pillar(8, 10)));   // 壬戌: Ren clashes Bing
        assertEquals(BaziCalendar.COMBINE, BaziCalendar.marks(ch, Bazi.pillar(7, 3)));  // 辛卯: Xin combines Bing
        assertEquals(BaziCalendar.CLASH | BaziCalendar.COMBINE,
                BaziCalendar.marks(ch, Bazi.pillar(8, 0)));                              // 壬子: Ren clashes Bing, Rat combines Ox
        assertEquals(0, BaziCalendar.marks(ch, Bazi.pillar(4, 4)));                     // 戊辰
        assertEquals(0, BaziCalendar.marks(null, Bazi.pillar(2, 2)));
    }

    @Test
    public void cellTextFollowsTheStyle() {
        int p = Bazi.pillar(2, 2);   // 丙寅
        assertEquals("丙寅", BaziUpcoming.cellText(p, Bazi.STYLE_CHINESE));
        assertEquals("Bing\nYin", BaziUpcoming.cellText(p, Bazi.STYLE_PINYIN));
        assertEquals("Fire\nTiger", BaziUpcoming.cellText(p, Bazi.STYLE_ENGLISH));
        assertEquals(Bazi.YANG_EMOJI + "🔥\n🐅", BaziUpcoming.cellText(p, Bazi.STYLE_EMOJI));
    }
}
