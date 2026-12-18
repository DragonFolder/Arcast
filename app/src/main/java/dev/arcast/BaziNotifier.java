package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.drawable.Icon;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * BaZi mode's notifications: the quiet status-bar icon (the animal of the current two-hour pillar)
 * and the BaZi alerts, each with its own switch. On by default: tomorrow's day branch clashes your
 * day or year branch (sent the evening before), a new solar term brings a new month pillar, the year
 * turns at Li Chun, and a new luck pillar (a month before, then on the day). Off by default: the day's
 * branch combines with yours, each new two-hour pillar, and the Tong Shu morning note. Every line says
 * what the day may bring, never what to do. The first run only notes where things stand.
 */
final class BaziNotifier {
    private BaziNotifier() {}

    private static final String STATE = "bazi_state";
    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;
    /** The evening alert about tomorrow's clash, and the morning notes. */
    static final int EVENING_HOUR = 19, MORNING_HOUR = 7;

    /** Posts what's due and returns the next time worth waking for (0 = none). */
    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_BAZI) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        BaziViews.Today t;
        try {
            t = BaziViews.compute(s, now);
        } catch (RuntimeException e) {
            android.util.Log.e("BaziNotifier", "compute failed", e);
            return 0;
        }
        TimeZone tz = TimeZone.getDefault();
        int style = s.bzStyle;
        long wake = Long.MAX_VALUE;
        if (s.bzStatus || s.bzHour) wake = Math.min(wake, t.m.hourEnd);
        if (s.bzTerm || s.bzYear) wake = Math.min(wake, t.m.termNext);

        status(c, nm, s, t, open);

        boolean seeded = st.getBoolean("seeded", false);
        SharedPreferences.Editor ed = st.edit();
        Calendar cal = Calendar.getInstance(tz);
        cal.setTimeInMillis(now);
        long today = Bazi.epochDay(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH));
        long evening = at(tz, now, EVENING_HOUR), morning = at(tz, now, MORNING_HOUR);

        // A new month (solar term), and a new year at Li Chun
        int oldMonth = st.getInt("month", t.m.month);
        if (seeded && oldMonth != t.m.month) {
            if (t.m.jie == 0 && s.bzYear) {
                post(c, nm, open, "year" + t.m.year, "年",
                        "New BaZi year: " + Bazi.name(t.m.year, style) + god(t, t.m.year),
                        "Li Chun starts the year of the " + Bazi.ANIMALS[Bazi.branch(t.m.year)] + ". "
                                + meaning(t, t.m.year, "year") + Bazi.full(t.m.year) + ".");
            }
            if (s.bzTerm) {
                post(c, nm, open, "month" + t.m.month + ":" + t.m.termPrev / DAY, "月",
                        Bazi.jie(t.m.jie, style) + (style == Bazi.STYLE_ENGLISH ? "" : " " + Bazi.JIE_EN[t.m.jie])
                                + ": month of " + Bazi.name(t.m.month, style) + god(t, t.m.month),
                        meaning(t, t.m.month, "month") + "It runs till " + BaziViews.shortDate(t.m.termNext) + ".");
            }
        }
        ed.putInt("month", t.m.month);

        if (t.chart != null) {
            // Tomorrow's clash with your day or year branch, the evening before
            int tomorrow = Bazi.dayPillar(today + 1);
            String clash = BaziViews.clashLine(t, tomorrow);
            if (s.bzClash && clash != null) {
                String key = "clash" + (today + 1);
                if (now >= evening && !st.getBoolean(key, false)) {
                    if (seeded) {
                        post(c, nm, open, key, "冲", "Tomorrow " + lower(clash),
                                "Tomorrow is a " + Bazi.name(tomorrow, style) + " day (" + god(t, tomorrow).trim()
                                        + "). " + BaziViews.CLASH_MEANING);
                    }
                    ed.putBoolean(key, true);
                } else if (now < evening) {
                    wake = Math.min(wake, evening);
                }
            }
            // Today's combination (off by default), in the morning
            String combine = BaziViews.combineLine(t, t.m.day);
            if (s.bzCombine && combine != null) {
                String key = "combine" + today;
                if (now >= morning && !st.getBoolean(key, false)) {
                    if (seeded) {
                        post(c, nm, open, key, "合", "Today " + lower(combine),
                                "A " + Bazi.name(t.m.day, style) + " day (" + god(t, t.m.day).trim() + "). "
                                        + BaziViews.COMBINE_MEANING);
                    }
                    ed.putBoolean(key, true);
                } else if (now < morning) {
                    wake = Math.min(wake, morning);
                }
            }
            // Today's stem against your Day Master (both off by default), in the morning
            String stemLine = BaziViews.stemLine(t, t.m.day);
            boolean stemCombines = BaziViews.stemCombines(t, t.m.day);
            if (stemLine != null && (stemCombines ? s.bzStemCombine : s.bzStemClash)) {
                String key = "stem" + today;
                if (now >= morning && !st.getBoolean(key, false)) {
                    if (seeded) {
                        post(c, nm, open, key, stemCombines ? "合" : "冲", "Today " + lower(stemLine),
                                "A " + Bazi.name(t.m.day, style) + " day (" + god(t, t.m.day).trim() + "). "
                                        + (stemCombines ? BaziViews.STEM_COMBINE_MEANING : BaziViews.STEM_CLASH_MEANING));
                    }
                    ed.putBoolean(key, true);
                } else if (now < morning) {
                    wake = Math.min(wake, morning);
                }
            }
            // A new luck pillar: a month before, then on the day
            if (s.bzLuck && t.nextLuck != null) {
                Bazi.Luck l = t.nextLuck;
                String soon = "luckSoon" + l.pillar;
                if (now >= l.start - 30 * DAY && !st.getBoolean(soon, false)) {
                    if (seeded) {
                        post(c, nm, open, soon, "运", "New luck pillar on " + VedicViews.date(l.start),
                                Bazi.name(l.pillar, style) + god(t, l.pillar) + " for ten years, " + l.ages() + ". "
                                        + cap(BaziViews.godMeaning(t, l.pillar)) + ".");
                    }
                    ed.putBoolean(soon, true);
                } else {
                    wake = Math.min(wake, l.start - 30 * DAY);
                }
            }
            if (s.bzLuck && t.luck != null) {
                String on = "luckOn" + t.luck.pillar;
                if (!st.getBoolean(on, false)) {
                    // Only on its first day (not every check for ten years)
                    if (seeded && now - t.luck.start < 2 * DAY) {
                        post(c, nm, open, on, "运", "Your new luck pillar starts: " + Bazi.name(t.luck.pillar, style)
                                        + god(t, t.luck.pillar),
                                "For ten years, " + t.luck.ages() + ". " + cap(BaziViews.godMeaning(t, t.luck.pillar)) + ".");
                    }
                    ed.putBoolean(on, true);
                }
            }
            if (s.bzLuck && t.nextLuck != null) wake = Math.min(wake, t.nextLuck.start);

            // Each new two-hour pillar (off by default)
            int oldHour = st.getInt("hour", t.m.hour);
            if (seeded && s.bzHour && oldHour != t.m.hour) {
                post(c, nm, open, "hour", Bazi.ANIMAL_EMOJI[Bazi.branch(t.m.hour)],
                        Bazi.ANIMALS[Bazi.branch(t.m.hour)] + " hour: " + Bazi.name(t.m.hour, style) + god(t, t.m.hour),
                        cap(BaziViews.godMeaning(t, t.m.hour)) + ". " + HdViews.till(c, now, t.m.hourEnd) + ".");
            }
        }
        ed.putInt("hour", t.m.hour);

        // The Tong Shu morning note (off by default)
        if (s.bzTongShu) {
            String key = "tongshu" + today;
            if (now >= morning && !st.getBoolean(key, false)) {
                if (seeded) {
                    int o = t.m.officer;
                    post(c, nm, open, key, "书", Bazi.officerName(o, style) + " · " + Bazi.name(t.m.day, style)
                                    + god(t, t.m.day),
                            BaziViews.officerMeaning(o));
                }
                ed.putBoolean(key, true);
            } else if (now < morning) {
                wake = Math.min(wake, morning);
            }
        }
        // Old day keys go once they're past
        for (String k : st.getAll().keySet()) {
            if ((k.startsWith("clash") || k.startsWith("combine") || k.startsWith("tongshu") || k.startsWith("stem"))) {
                try {
                    long d = Long.parseLong(k.replaceAll("\\D", ""));
                    if (d < today - 1) ed.remove(k);
                } catch (NumberFormatException e) { ed.remove(k); }
            }
        }
        ed.putBoolean("seeded", seeded || nm.areNotificationsEnabled()).apply();
        // Mornings and evenings come round every day
        if (s.bzTongShu || s.bzCombine || s.bzStemCombine || s.bzStemClash) wake = Math.min(wake, morning > now ? morning : morning + DAY);
        if (s.bzClash) wake = Math.min(wake, evening > now ? evening : evening + DAY);
        return wake == Long.MAX_VALUE ? 0 : wake;
    }

    private static long at(TimeZone tz, long now, int hour) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    /** " · Indirect Wealth", or "" without a chart. */
    private static String god(BaziViews.Today t, int p) {
        String g = BaziViews.god(t, p);
        return g.isEmpty() ? "" : " · " + g;
    }

    private static String meaning(BaziViews.Today t, int p, String what) {
        if (t.chart == null) return "";
        return "For you this " + what + " is " + BaziViews.god(t, p) + ": " + BaziViews.godMeaning(t, p) + ". ";
    }

    private static String cap(String s) { return Bazi.cap(s); }

    /** "clashes your Monkey" from "Clashes your Monkey". */
    private static String lower(String s) { return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1); }

    private static void post(Context c, NotificationManager nm, PendingIntent open, String key, String icon,
                             String title, String text) {
        Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                .setSmallIcon(Icon.createWithBitmap(SkyNotifier.textIcon(icon)))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setShowWhen(true)
                .setAutoCancel(true)
                .setGroup("bazi" + key)
                .setTimeoutAfter(2 * DAY)
                .setContentIntent(open)
                .build();
        nm.notify(("bazi" + key).hashCode(), n);
    }

    /** The status-bar picture: the hour's animal, or its branch character where the phone has no such emoji. */
    static Bitmap animalIcon(int branch) {
        Paint p = new Paint();
        String emoji = Bazi.ANIMAL_EMOJI[branch];
        return SkyNotifier.textIcon(p.hasGlyph(emoji) ? emoji : Bazi.BRANCH_ZH[branch]);
    }

    /** The quiet ongoing icon: the animal of the current two-hour pillar. */
    private static void status(Context c, NotificationManager nm, Settings s, BaziViews.Today t, PendingIntent open) {
        if (!s.bzStatus) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return;
        }
        int b = Bazi.branch(t.m.hour);
        String title = Bazi.ANIMALS[b] + " hour · " + Bazi.name(t.m.hour, s.bzStyle) + god(t, t.m.hour);
        String line = HdViews.till(c, t.now, t.m.hourEnd) + " · today " + Bazi.name(t.m.day, s.bzStyle)
                + god(t, t.m.day) + " · " + Bazi.OFFICER_EN[t.m.officer] + " day";
        Notification nt = new Notification.Builder(c, SkyNotifier.CH_NOW)
                .setSmallIcon(Icon.createWithBitmap(animalIcon(b)))
                .setContentTitle(title)
                .setContentText(line)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup("skyhour")
                .setContentIntent(open)
                .build();
        nm.notify(SkyNotifier.ID_HOUR, nt);
    }
}
