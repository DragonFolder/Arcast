package dev.arcast;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

/**
 * BaZi (Four Pillars) math, pure Java: the year, month, day and hour pillars of any moment, the Ten
 * Gods against your Day Master, clashes and combinations, the Tong Shu's twelve day officers, and the
 * ten-year luck pillars.
 *
 * Months follow the twelve "jie" solar terms (the Sun at 315°, 345°, 15° … tropical), so the year
 * turns at Li Chun (the Sun at 315°, about Feb 4). The day pillar runs in an unbroken 60-day cycle
 * (Jan 1 2000 was Wu Wu); by default a new day starts at 11 PM, with the Rat hour. Hours are the
 * twelve two-hour blocks, by the phone's clock (not local solar time).
 */
final class Bazi {
    private Bazi() {}

    static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    static final double YEAR_DAYS = 365.2422;

    // ---------- names ----------

    static final String[] STEM_ZH = {"甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸"};
    static final String[] STEM_PY = {"Jia", "Yi", "Bing", "Ding", "Wu", "Ji", "Geng", "Xin", "Ren", "Gui"};
    static final String[] BRANCH_ZH = {"子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥"};
    static final String[] BRANCH_PY = {"Zi", "Chou", "Yin", "Mao", "Chen", "Si", "Wu", "Wei", "Shen", "You", "Xu", "Hai"};
    static final String[] ANIMALS = {"Rat", "Ox", "Tiger", "Rabbit", "Dragon", "Snake", "Horse", "Goat", "Monkey",
            "Rooster", "Dog", "Pig"};
    static final String[] ANIMAL_EMOJI = {"🐀", "🐂", "🐅", "🐇", "🐉", "🐍", "🐎", "🐐", "🐒", "🐓", "🐕", "🐖"};
    static final String[] ELEMENTS = {"Wood", "Fire", "Earth", "Metal", "Water"};
    /** Each branch's element (Zi is Water, Chou Earth, Yin Wood …). */
    static final int[] BRANCH_ELEMENT = {4, 2, 0, 0, 2, 1, 1, 2, 3, 3, 2, 4};

    /** The twelve jie solar terms that start the months, from Li Chun (Tiger month) on. */
    static final String[] JIE_ZH = {"立春", "惊蛰", "清明", "立夏", "芒种", "小暑", "立秋", "白露", "寒露", "立冬", "大雪", "小寒"};
    static final String[] JIE_PY = {"Li Chun", "Jing Zhe", "Qing Ming", "Li Xia", "Mang Zhong", "Xiao Shu", "Li Qiu",
            "Bai Lu", "Han Lu", "Li Dong", "Da Xue", "Xiao Han"};
    static final String[] JIE_EN = {"Start of Spring", "Awakening of Insects", "Clear and Bright", "Start of Summer",
            "Grain in Ear", "Minor Heat", "Start of Autumn", "White Dew", "Cold Dew", "Start of Winter", "Major Snow",
            "Minor Cold"};

    /** The Tong Shu's twelve day officers, counted from the month's branch. */
    static final String[] OFFICER_ZH = {"建", "除", "满", "平", "定", "执", "破", "危", "成", "收", "开", "闭"};
    static final String[] OFFICER_EN = {"Establish", "Remove", "Full", "Balance", "Stable", "Initiate", "Destruction",
            "Danger", "Success", "Receive", "Open", "Close"};
    static final String[] OFFICER_GOOD = {"new plans", "clearing out", "gatherings", "routine work", "contracts",
            "follow-ups", "clearing out", "quiet tasks", "launches", "collecting", "openings", "saving"};
    static final String[] OFFICER_AVOID = {"groundbreaking", "weddings", "lawsuits", "big launches", "travel",
            "moving house", "new starts", "risky activities", "lawsuits", "lending", "burials", "openings"};

    static final String[] TEN_GODS = {"Friend", "Rob Wealth", "Eating God", "Hurting Officer", "Indirect Wealth",
            "Direct Wealth", "Seven Killings", "Direct Officer", "Indirect Resource", "Direct Resource"};
    static final String[] TEN_GODS_ZH = {"比肩", "劫财", "食神", "伤官", "偏财", "正财", "七杀", "正官", "偏印", "正印"};
    /** What each Ten God may bring, as a possibility, never an order. */
    static final String[] TEN_GOD_MEANING = {
            "peers and working side by side; you may feel more like yourself",
            "competition and shared costs; money may slip through more easily",
            "ease, food and creative play; things may come more easily",
            "sharp ideas and blunt words; rules may feel tight",
            "deals, windfalls and things to manage may turn up",
            "steady pay and careful spending may be in focus",
            "pressure and challenges may push you to act boldly",
            "duties, rules and recognition may be in focus",
            "unusual ideas, study and time alone may appeal",
            "support, learning and care may come your way"};

    /** Writing styles for pillars. */
    static final int STYLE_CHINESE = 0, STYLE_ENGLISH = 1, STYLE_PINYIN = 2, STYLE_EMOJI = 3;
    static final String[] STYLE_NAMES = {"Chinese characters (丙寅)", "English (Yang Fire · Wood Tiger)",
            "Pinyin (Bing Yin)", "Emoji (⚪🔥 · 🌳🐅)"};
    /** ⚪ yang and ⚫ yin (the two halves of the yin-yang), then 🌳 Wood, 🔥 Fire, ⛰️ Earth, ⚙️ Metal, 💧 Water. */
    static final String YANG_EMOJI = "\u26AA", YIN_EMOJI = "\u26AB";
    static final String[] ELEMENT_EMOJI = {"🌳", "🔥", "\u26F0\uFE0F", "\u2699\uFE0F", "💧"};

    /** A stem in emoji: "⚪🔥" for yang Fire. */
    static String stemEmoji(int stem) { return (yang(stem) ? YANG_EMOJI : YIN_EMOJI) + ELEMENT_EMOJI[element(stem)]; }

    static int stem(int p) { return p % 10; }
    static int branch(int p) { return p % 12; }
    static boolean yang(int stem) { return stem % 2 == 0; }
    static int element(int stem) { return stem / 2; }

    /** The pillar (0–59) with this stem and branch (they must share yin or yang). */
    static int pillar(int stem, int branch) {
        for (int i = 0; i < 60; i++) if (i % 10 == stem && i % 12 == branch) return i;
        throw new IllegalArgumentException("stem " + stem + " and branch " + branch + " never pair");
    }

    /** "yang Fire" for 丙. */
    static String polarityElement(int stem) { return (yang(stem) ? "yang " : "yin ") + ELEMENTS[element(stem)]; }

    /** A stem by itself, always with yin or yang and its element: "丙 (yang Fire)", "Bing (yang Fire)", "Yang Fire". */
    static String stemName(int stem, int style) {
        switch (style) {
            case STYLE_CHINESE: return STEM_ZH[stem] + " (" + polarityElement(stem) + ")";
            case STYLE_PINYIN: return STEM_PY[stem] + " (" + polarityElement(stem) + ")";
            case STYLE_EMOJI: return stemEmoji(stem) + " (" + polarityElement(stem) + ")";
            default: return cap(polarityElement(stem));
        }
    }

    /** A pillar: "丙寅", "Yang Fire Tiger" or "Bing Yin". */
    static String name(int p, int style) {
        int s = stem(p), b = branch(p);
        switch (style) {
            case STYLE_CHINESE: return STEM_ZH[s] + BRANCH_ZH[b];
            case STYLE_PINYIN: return STEM_PY[s] + " " + BRANCH_PY[b];
            case STYLE_EMOJI: return stemEmoji(s) + " · " + ELEMENT_EMOJI[BRANCH_ELEMENT[b]] + ANIMAL_EMOJI[b];
            default: return cap(polarityElement(s)) + " · " + ELEMENTS[BRANCH_ELEMENT[b]] + " " + ANIMALS[b];
        }
    }

    /** The stem's element and the branch's element and animal, apart: "yang Fire · Wood Tiger". */
    static String elements(int p) {
        int b = branch(p);
        return polarityElement(stem(p)) + " · " + ELEMENTS[BRANCH_ELEMENT[b]] + " " + ANIMALS[b];
    }

    /** The stems hidden in each branch, main one first. */
    static final int[][] HIDDEN = {
            {9}, {5, 9, 7}, {0, 2, 4}, {1}, {4, 1, 9}, {2, 6, 4},
            {3, 5}, {5, 3, 1}, {6, 8, 4}, {7}, {4, 7, 3}, {8, 0}};

    /** Jia–Ji, Yi–Geng, Bing–Xin, Ding–Ren, Wu–Gui: two stems that combine. */
    static boolean stemCombine(int a, int b) { return Math.abs(a - b) == 5; }

    /** Jia–Geng, Yi–Xin, Bing–Ren, Ding–Gui: two stems that clash (Wu and Ji clash with none). */
    static boolean stemClash(int a, int b) { return Math.abs(a - b) == 6; }

    /** A pillar with every part spelled out, for tap views: "丙寅 Bing Yin, Bing (yang Fire) over the Tiger". */
    static String full(int p) {
        int s = stem(p), b = branch(p);
        return STEM_ZH[s] + BRANCH_ZH[b] + " " + STEM_PY[s] + " " + BRANCH_PY[b] + ", " + STEM_PY[s] + " ("
                + polarityElement(s) + ") over the " + ANIMALS[b];
    }

    static String dayMaster(int stem, int style) {
        switch (style) {
            case STYLE_CHINESE: return "Day Master " + STEM_ZH[stem] + " (" + polarityElement(stem) + ")";
            case STYLE_PINYIN: return "Day Master " + STEM_PY[stem] + " (" + polarityElement(stem) + ")";
            case STYLE_EMOJI: return "Day Master: " + stemEmoji(stem);
            default: return "Day Master: " + cap(polarityElement(stem));
        }
    }

    static String jie(int k, int style) {
        switch (style) {
            case STYLE_CHINESE: return JIE_ZH[k];
            case STYLE_PINYIN: return JIE_PY[k];
            default: return JIE_EN[k];
        }
    }

    static String officerName(int o, int style) {
        return (style == STYLE_CHINESE ? OFFICER_ZH[o] + " " : "") + OFFICER_EN[o] + " day";
    }

    static String cap(String s) { return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1); }

    // ---------- relations ----------

    /** The Ten God (0–9) of stem s for Day Master dm. */
    static int tenGod(int dm, int s) {
        int r = Math.floorMod(element(s) - element(dm), 5);   // 0 same, 1 you produce, 2 you control, 3 controls you, 4 produces you
        return r * 2 + (yang(dm) == yang(s) ? 0 : 1);
    }

    static boolean clash(int a, int b) { return Math.floorMod(a - b, 12) == 6; }

    /** The six harmonies: Zi–Chou, Yin–Hai, Mao–Xu, Chen–You, Si–Shen, Wu–Wei. */
    static boolean combine(int a, int b) { return (a + b) % 12 == 1; }

    /** The Tong Shu day officer (0 = Establish) for a day branch in a month branch. */
    static int officer(int dayBranch, int monthBranch) { return Math.floorMod(dayBranch - monthBranch, 12); }

    // ---------- the calendar ----------

    /** Days from 1970-01-01 to a Gregorian date. */
    static long epochDay(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        long era = Math.floorDiv(y, 400);
        long yoe = y - era * 400;
        long doy = (153L * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    private static final long JAN1_2000 = epochDay(2000, 1, 1);

    /** The day pillar of a calendar date (Jan 1 2000 = Wu Wu, 54). */
    static int dayPillar(int y, int m, int d) { return (int) Math.floorMod(54 + epochDay(y, m, d) - JAN1_2000, 60); }

    static int dayPillar(long epochDay) { return (int) Math.floorMod(54 + epochDay - JAN1_2000, 60); }

    static int yearPillar(int solarYear) { return pillar(Math.floorMod(solarYear - 4, 10), Math.floorMod(solarYear - 4, 12)); }

    /** The month pillar for jie month k (0 = Tiger month from Li Chun) in a year whose stem is yearStem. */
    static int monthPillar(int yearStem, int k) {
        int first = ((yearStem % 5) * 2 + 2) % 10;
        return pillar((first + k) % 10, (k + 2) % 12);
    }

    /** The Rat-hour stem for a day stem; the hour pillar for a branch follows on. */
    static int hourPillar(int dayStem, int hourBranch) {
        int zi = (dayStem % 5) * 2;
        return pillar((zi + hourBranch) % 10, hourBranch);
    }

    static int hourBranch(int hour24) { return ((hour24 + 1) / 2) % 12; }

    // ---------- the Sun and the solar terms ----------

    static double sunLon(long t) { return Ephemeris.positions(t)[Ephemeris.SUN]; }

    private static double wrap(double x) {
        x = ((x % 360) + 360) % 360;
        return x > 180 ? x - 360 : x;
    }

    /** The jie month (0 = Tiger, from Li Chun at 315°) the Sun's longitude falls in. */
    static int jieIndex(double lon) { return Math.floorMod((int) Math.floor((lon - 315) / 30), 12); }

    /** The moment the Sun reaches longitude lon, near a guess (within a few days). */
    static long crossing(double lon, long guess) {
        long a = guess - 4 * DAY, b = guess + 4 * DAY;
        Sky.F f = t -> wrap(sunLon(t) - lon);
        // Widen if the guess was poor (shouldn't happen: the Sun's speed varies by under 4%)
        for (int i = 0; i < 4 && (f.at(a) < 0) == (f.at(b) < 0); i++) { a -= 4 * DAY; b += 4 * DAY; }
        return Sky.bisect(f, a, b);
    }

    /** The next jie solar term after t. */
    static long termAfter(long t) {
        double lon = sunLon(t);
        double delta = Math.floorMod(Math.round((15 - lon) * 1e6), 30_000_000L) / 1e6;
        if (delta < 1e-4) delta += 30;
        long at = crossing(lon + delta, t + (long) (delta / 0.9856 * DAY));
        return at > t ? at : crossing(lon + delta + 30, t + (long) ((delta + 30) / 0.9856 * DAY));
    }

    /** The last jie solar term at or before t. */
    static long termBefore(long t) {
        double lon = sunLon(t);
        double delta = Math.floorMod(Math.round((lon - 15) * 1e6), 30_000_000L) / 1e6;
        long at = crossing(lon - delta, t - (long) (delta / 0.9856 * DAY));
        return at <= t ? at : crossing(lon - delta - 30, t - (long) ((delta + 30) / 0.9856 * DAY));
    }

    /** The next Li Chun (the Sun at 315°, the new BaZi year) after t. */
    static long liChunAfter(long t) {
        double lon = sunLon(t);
        double delta = Math.floorMod(Math.round((315 - lon) * 1e6), 360_000_000L) / 1e6;
        if (delta < 1e-4) delta += 360;
        return crossing(315, t + (long) (delta / 0.9856 * DAY));
    }

    // ---------- a moment ----------

    /** The four pillars of a moment, plus when each changes. */
    static final class Moment {
        long t;
        int year, month, day, hour;
        int jie;                 // the month's jie index (0 = Tiger)
        int officer;             // Tong Shu day officer
        long hourEnd, dayEnd;    // when the two-hour pillar and the day pillar change
        long termNext, termPrev; // the jie that ends and that started this month
        long yearEnd;            // the next Li Chun
    }

    static Moment at(long t, TimeZone tz, boolean dayAt23) {
        Moment m = new Moment();
        m.t = t;
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(t);
        int y = c.get(Calendar.YEAR), mo = c.get(Calendar.MONTH) + 1, d = c.get(Calendar.DAY_OF_MONTH);
        int h = c.get(Calendar.HOUR_OF_DAY);
        long ed = epochDay(y, mo, d);
        boolean late = h >= 23;
        m.day = dayPillar(late && dayAt23 ? ed + 1 : ed);
        // The Rat hour at 11 PM already belongs to the next day's stems
        m.hour = hourPillar(stem(dayPillar(late ? ed + 1 : ed)), hourBranch(h));
        double lon = sunLon(t);
        m.jie = jieIndex(lon);
        int solarYear = mo <= 2 && m.jie >= 10 ? y - 1 : y;
        m.year = yearPillar(solarYear);
        m.month = monthPillar(stem(m.year), m.jie);
        m.officer = officer(branch(m.day), branch(m.month));

        Calendar e = (Calendar) c.clone();
        e.set(Calendar.MINUTE, 0);
        e.set(Calendar.SECOND, 0);
        e.set(Calendar.MILLISECOND, 0);
        int endHour = ((h + 1) / 2) * 2 + 1;      // blocks end at odd hours: 1, 3, … 11 PM's block ends 1 AM
        e.set(Calendar.HOUR_OF_DAY, 0);
        e.add(Calendar.HOUR_OF_DAY, endHour);
        m.hourEnd = e.getTimeInMillis();
        Calendar de = (Calendar) c.clone();
        de.set(Calendar.HOUR_OF_DAY, 0);
        de.set(Calendar.MINUTE, 0);
        de.set(Calendar.SECOND, 0);
        de.set(Calendar.MILLISECOND, 0);
        if (dayAt23) {
            de.add(Calendar.HOUR_OF_DAY, late ? 47 : 23);
        } else {
            de.add(Calendar.DAY_OF_MONTH, 1);
        }
        m.dayEnd = de.getTimeInMillis();
        m.termNext = termAfter(t);
        m.termPrev = termBefore(t);
        m.yearEnd = liChunAfter(t);
        return m;
    }

    // ---------- your chart ----------

    static final int MALE = 0, FEMALE = 1;

    static final class Chart {
        int year, month, day, hour = -1;   // hour -1 when the birth time isn't known
        long birth;                        // UTC
        int sex = -1;                      // for the luck pillars' direction only
        boolean forward;                   // luck pillars run forward
        double startAge;                   // age the first luck pillar starts

        int dm() { return stem(day); }

        boolean hasLuck() { return sex >= 0; }
    }

    /** Your four pillars from your local birth date and time (as on the clock there) and its UTC instant. */
    static Chart chart(int y, int mo, int d, int h, int mi, long birthUtc, boolean timeKnown, int sex, boolean dayAt23) {
        Chart c = new Chart();
        c.birth = birthUtc;
        long ed = epochDay(y, mo, d);
        boolean late = timeKnown && h >= 23;
        c.day = dayPillar(late && dayAt23 ? ed + 1 : ed);
        if (timeKnown) c.hour = hourPillar(stem(dayPillar(late ? ed + 1 : ed)), hourBranch(h));
        int jie = jieIndex(sunLon(birthUtc));
        int solarYear = mo <= 2 && jie >= 10 ? y - 1 : y;
        c.year = yearPillar(solarYear);
        c.month = monthPillar(stem(c.year), jie);
        c.sex = sex;
        if (sex >= 0) {
            c.forward = yang(stem(c.year)) == (sex == MALE);
            long span = c.forward ? termAfter(birthUtc) - birthUtc : birthUtc - termBefore(birthUtc);
            c.startAge = span / (double) DAY / 3.0;   // three days = one year
        }
        return c;
    }

    static final class Luck {
        int pillar;
        double fromAge, toAge;
        long start, end;

        String ages() { return "age " + Math.round(fromAge) + "–" + Math.round(toAge); }
    }

    static long ageToTime(long birth, double years) { return birth + (long) (years * YEAR_DAYS * DAY); }

    /** The first count luck pillars, ten years each. Empty when the direction isn't set. */
    static List<Luck> luck(Chart c, int count) {
        List<Luck> out = new ArrayList<>();
        if (!c.hasLuck()) return out;
        for (int n = 1; n <= count; n++) {
            Luck l = new Luck();
            l.pillar = Math.floorMod(c.month + (c.forward ? n : -n), 60);
            l.fromAge = c.startAge + 10 * (n - 1);
            l.toAge = l.fromAge + 10;
            l.start = ageToTime(c.birth, l.fromAge);
            l.end = ageToTime(c.birth, l.toAge);
            out.add(l);
        }
        return out;
    }

    /** The luck pillar running at t, or null before the first one starts (or with no direction set). */
    static Luck luckAt(Chart c, long t) {
        for (Luck l : luck(c, 12)) if (t >= l.start && t < l.end) return l;
        return null;
    }

    /** The next luck pillar to start after t (null with no direction set). */
    static Luck nextLuck(Chart c, long t) {
        for (Luck l : luck(c, 12)) if (l.start > t) return l;
        return null;
    }
}
