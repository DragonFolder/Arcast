package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;

/**
 * Numerology mode's notifications (0.52): the quiet status-bar icon (today's personal day number) and, on
 * by default, an alert when a new personal month or a new personal year starts. Each goes once per day.
 */
final class NumNotifier {
    private NumNotifier() {}

    private static final String STATE = "num_state";
    private static final long DAY = 24 * 3_600_000L;

    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_NUM || !s.hasBirth()) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        NumViews.Today t = NumViews.compute(s, now);
        Numerology.Day d = t.day;
        status(c, nm, s, d, open);
        String today = d.date.toString();
        boolean seeded = st.getBoolean("seeded", false);
        if (seeded && !today.equals(st.getString("posted", ""))) {
            if (d.newYear && s.numYearAlert) {
                post(c, nm, open, "py", String.valueOf(d.personalYear), "New personal year " + d.personalYear + ": "
                        + Numerology.keyword(d.personalYear), NumerologyText.LONG[d.personalYear] + " "
                        + NumerologyText.YEAR_TIP[d.personalYear]);
            } else if (d.newMonth && s.numMonthAlert) {
                post(c, nm, open, "pm", String.valueOf(d.personalMonth), "New personal month " + d.personalMonth + ": "
                        + Numerology.keyword(d.personalMonth), NumerologyText.LONG[d.personalMonth]);
            }
        }
        st.edit().putBoolean("seeded", true).putString("posted", today).apply();
        return NumViews.nextMidnight(now) + 60_000L;
    }

    private static void post(Context c, NotificationManager nm, PendingIntent open, String key, String icon,
                             String title, String text) {
        Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                .setSmallIcon(Icon.createWithBitmap(VedicNotifier.boldIcon(icon)))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setShowWhen(true)
                .setAutoCancel(true)
                .setTimeoutAfter(3 * DAY)
                .setContentIntent(open)
                .build();
        nm.notify(("num" + key).hashCode(), n);
    }

    private static void status(Context c, NotificationManager nm, Settings s, Numerology.Day d, PendingIntent open) {
        if (!s.numStatus) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return;
        }
        Notification nt = new Notification.Builder(c, SkyNotifier.CH_NOW)
                .setSmallIcon(Icon.createWithBitmap(VedicNotifier.boldIcon(String.valueOf(d.personalDay))))
                .setContentTitle("Personal day " + d.personalDay + " · " + Numerology.keyword(d.personalDay))
                .setContentText("Month " + d.personalMonth + " · Year " + d.personalYear + " · "
                        + Numerology.meaning(d.personalDay))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup("skyhour")
                .setContentIntent(open)
                .build();
        nm.notify(SkyNotifier.ID_HOUR, nt);
    }
}
