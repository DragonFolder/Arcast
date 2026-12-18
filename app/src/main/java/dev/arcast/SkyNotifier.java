package dev.arcast;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.Icon;

import java.text.DateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sky-event notifications (stations, eclipses, lunations, sign changes) and the two ongoing
 * ones (void-of-course Moon, planetary hour). Also wakes the app at the next boundary, so
 * these change close to on time instead of waiting for the 30-minute check.
 */
public final class SkyNotifier {
    private SkyNotifier() {}

    static final String CH_EVENTS = "sky_events";
    static final String CH_NOW = "sky_now";
    private static final String STATE = "sky_state";
    static final int ID_VOID = 0x5C01, ID_HOUR = 0x5C02;
    private static final long HOUR = 3_600_000L, DAY = 86_400_000L;

    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH_EVENTS) == null) {
            NotificationChannel ch = new NotificationChannel(CH_EVENTS, "Sky events",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Stations, eclipses, New and Full Moons and sign changes, when they happen.");
            nm.createNotificationChannel(ch);
        }
        if (nm.getNotificationChannel(CH_NOW) == null) {
            NotificationChannel ch = new NotificationChannel(CH_NOW, "Moon void and planetary hour",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Quiet ongoing notifications while the Moon is void of course, and for the current planetary hour.");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private static String time(Context c, long t) {
        return DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date(t));
    }

    private static boolean wanted(Settings s, Sky.Event e) {
        switch (e.type) {
            case Sky.STATION_R: case Sky.STATION_D: return s.notifStations;
            case Sky.SOLAR_ECLIPSE: case Sky.LUNAR_ECLIPSE: return s.notifEclipses;
            case Sky.NEW_MOON: case Sky.FULL_MOON: return s.notifLunations;
            case Sky.FIRST_QUARTER: case Sky.LAST_QUARTER: return s.notifQuarters;
            case Sky.INGRESS:
                // Sign changes are astrology's; Human Design follows gates instead (the Sun's gate alert)
                if (s.system() == Settings.SYSTEM_HD || s.system() == Settings.SYSTEM_BAZI) return false;
                // In Vedic mode, Jupiter and Saturn changing sign come as Vedic alerts (with houses)
                if (s.system() == Settings.SYSTEM_VEDIC && s.vSlowSign && (e.body == Ephemeris.JUPITER || e.body == Ephemeris.SATURN)) return false;
                return Sky.slow(e.body) ? s.notifSlowIngress : s.notifFastIngress;
            case Sky.MOON_INGRESS: return s.notifMoonIngress && s.system() != Settings.SYSTEM_HD
                    && s.system() != Settings.SYSTEM_BAZI;
            default: return false;
        }
    }

    /** Small status-bar icon with some text (a glyph or two) drawn in white. */
    static Bitmap textIcon(String t) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        float ts = 80;
        Rect b = new Rect();
        do {
            p.setTextSize(ts);
            p.getTextBounds(t, 0, t.length(), b);
            ts -= 4;
        } while ((b.width() > 90 || b.height() > 84) && ts > 20);
        cv.drawText(t, size / 2f, size / 2f - b.exactCenterY(), p);
        return bm;
    }

    private static String iconText(Sky.Event e) {
        switch (e.type) {
            case Sky.NEW_MOON: case Sky.SOLAR_ECLIPSE: return "●";
            case Sky.FULL_MOON: case Sky.LUNAR_ECLIPSE: return "○";
            case Sky.FIRST_QUARTER: return "◐";
            case Sky.LAST_QUARTER: return "◑";
            default: return Ephemeris.GLYPHS[e.body];
        }
    }

    /**
     * Posts event alerts that happened since the last check, and the ongoing void / hour
     * notifications. Returns the next time worth waking up for (or 0).
     */
    static long update(Context c, Settings s, PendingIntent open) {
        ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        // The very first check (after setup) starts from now, so it doesn't announce events that already happened.
        long last = st.getLong("lastCheck", now);
        if (now - last > 2 * DAY) last = now - 2 * DAY;     // after a long gap, don't flood
        Set<String> done = new HashSet<>(st.getStringSet("done", new HashSet<>()));
        long wake = Long.MAX_VALUE;

        // 1) One-off events since the last check
        boolean any = s.notifStations || s.notifEclipses || s.notifLunations || s.notifQuarters
                || s.notifSlowIngress || s.notifFastIngress || s.notifMoonIngress;
        if (any) {
            List<Sky.Event> evs = new java.util.ArrayList<>();
            long from = last - 10 * 60_000L, to = now + 2 * HOUR;
            if (s.notifStations) evs.addAll(Sky.stations(s, from, to));
            if (s.notifEclipses || s.notifLunations || s.notifQuarters) evs.addAll(Sky.lunations(s, from, to, s.notifQuarters));
            if (s.notifSlowIngress || s.notifFastIngress || s.notifMoonIngress)
                evs.addAll(Sky.ingresses(s, from, to, s.notifMoonIngress));
            for (Sky.Event e : evs) {
                if (!wanted(s, e)) continue;
                if (e.time > now) { wake = Math.min(wake, e.time); continue; }
                if (seen(done, e)) continue;
                done.add(e.key());
                String when = time(c, e.time);
                Notification n = new Notification.Builder(c, CH_EVENTS)
                        .setSmallIcon(Icon.createWithBitmap(textIcon(iconText(e))))
                        .setContentTitle(e.title(s.showNames))
                        .setContentText(e.text())
                        .setStyle(new Notification.BigTextStyle().bigText(e.text() + "\nAt " + when))
                        .setWhen(e.time)
                        .setShowWhen(true)
                        .setAutoCancel(true)
                        .setGroup("sky" + e.key())
                        .setTimeoutAfter(Math.max(HOUR, e.time + DAY - now))
                        .setContentIntent(open)
                        .build();
                nm.notify(("sky" + e.key()).hashCode(), n);
            }
        }

        // 2) Void-of-course Moon (ongoing while void): a Western idea, so only in Western mode
        if (s.notifVoid && s.system() == Settings.SYSTEM_WESTERN) {
            long[] v = Sky.voidOfCourse(s, now, s.vocModern);
            if (v != null && now >= v[0] && now < v[1]) {
                String sign = Sky.SIGN_NAMES[(int) v[2]];
                Notification n = new Notification.Builder(c, CH_NOW)
                        .setSmallIcon(Icon.createWithBitmap(textIcon("☽∅")))
                        .setContentTitle("☽ void of course")
                        .setContentText("Until " + time(c, v[1]) + ", then the Moon enters " + sign)
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        .setShowWhen(false)          // the text says "Until 6:12 PM"; a countdown read like a clock time
                        .setGroup("skyvoid")
                        .setTimeoutAfter(v[1] - now + 60_000L)
                        .setContentIntent(open)
                        .build();
                nm.notify(ID_VOID, n);
                wake = Math.min(wake, v[1]);
            } else {
                nm.cancel(ID_VOID);
                if (v != null && v[0] > now) wake = Math.min(wake, v[0]);
            }
        } else nm.cancel(ID_VOID);

        // 3) Planetary hour (ongoing, quiet). In Vedic mode VedicNotifier shows the Hora / RK icon instead,
        //    in Human Design mode HdNotifier shows the Sun's gate, and in BaZi BaziNotifier the hour's animal.
        if (s.vedicAspects || s.hdActive || s.baziActive) {
            // nothing here
        } else if (s.notifHour && s.hasTimingLocation()) {
            Sky.Hour h = Sky.planetaryHour(now, s.timingLat(), s.timingLon());
            if (h != null) {
                String n1 = Ephemeris.NAMES[h.ruler];
                Notification n = new Notification.Builder(c, CH_NOW)
                        .setSmallIcon(Icon.createWithBitmap(textIcon(Ephemeris.GLYPHS[h.ruler])))
                        .setContentTitle(Ephemeris.GLYPHS[h.ruler] + " " + n1 + " hour")
                        // Short enough for one collapsed line; the hour's number is in the expanded view.
                        .setContentText("Until " + time(c, h.end) + " · " + Ephemeris.GLYPHS[h.dayRuler] + " "
                                + Ephemeris.NAMES[h.dayRuler] + " day")
                        .setStyle(new Notification.BigTextStyle().bigText("Until " + time(c, h.end) + " · "
                                + Ephemeris.GLYPHS[h.dayRuler] + " " + Ephemeris.NAMES[h.dayRuler] + " day · hour "
                                + h.number + " of 24"))
                        .setOngoing(true)
                        .setOnlyAlertOnce(true)
                        // No countdown timer: "21:54" left reads like a clock time. The text says "Until 2:41 PM".
                        .setShowWhen(false)
                        .setGroup("skyhour")
                        .setTimeoutAfter(h.end - now + 5 * 60_000L)
                        .setContentIntent(open)
                        .build();
                nm.notify(ID_HOUR, n);
                wake = Math.min(wake, h.end);
            } else nm.cancel(ID_HOUR);
        } else nm.cancel(ID_HOUR);

        // keep bookkeeping small: forget events older than 3 days (keys hold a 6-hour bucket)
        Set<String> keep = new HashSet<>();
        long minBucket = (now - 3 * DAY) / (6 * HOUR);
        for (String k : done) {
            try {
                long b = Long.parseLong(k.substring(k.lastIndexOf(':') + 1));
                if (b >= minBucket) keep.add(k);
            } catch (Exception ignored) { }
        }
        st.edit().putLong("lastCheck", now).putStringSet("done", keep).apply();
        return wake == Long.MAX_VALUE ? 0 : wake;
    }

    /** Already notified? Times found on different runs can differ by seconds, so check the neighboring buckets too. */
    private static boolean seen(Set<String> done, Sky.Event e) {
        String k = e.key();
        String base = k.substring(0, k.lastIndexOf(':') + 1);
        long b = Long.parseLong(k.substring(k.lastIndexOf(':') + 1));
        return done.contains(base + b) || done.contains(base + (b - 1)) || done.contains(base + (b + 1));
    }

    static void clear(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.cancel(ID_VOID);
        nm.cancel(ID_HOUR);
    }

    // ---------- waking up at the next boundary ----------

    /** Runs a check when the alarm goes off. */
    public static class Wake extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            TransitJobService.runCheck(c.getApplicationContext());
        }
    }

    /** Inexact but Doze-friendly alarm: usually within a minute or two of the time. */
    static void scheduleWake(Context c, long at) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, Wake.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (at <= 0) { am.cancel(pi); return; }
        long now = System.currentTimeMillis();
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, Math.max(now + 30_000L, at + 5_000L), pi);
    }
}
