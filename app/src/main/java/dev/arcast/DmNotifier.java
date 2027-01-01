package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;

/**
 * Destiny Matrix mode's notifications (AidaKaze only): the quiet status-bar icon (today's arcana number) and,
 * on by default, an alert on a day when today's arcana lands on one of your points. Once per day.
 */
final class DmNotifier {
    private DmNotifier() {}

    private static final String STATE = "dm_state";
    private static final long DAY = 24 * 3_600_000L;

    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_DM) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        DmViews.Today t = DmViews.compute(s, now);
        status(c, nm, s, t, open);
        String today = t.date.toString();
        if (!today.equals(st.getString("posted", "")) && t.hit >= 0 && s.dmHitAlert) {
            String text = DestinyText.LONG[t.arcana] + " " + DestinyText.TIP[t.arcana];
            Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                    .setSmallIcon(Icon.createWithBitmap(VedicNotifier.boldIcon(String.valueOf(t.arcana))))
                    .setContentTitle(DestinyMatrix.card(t.arcana) + " lands on your " + DestinyText.POINT[t.hit])
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text))
                    .setShowWhen(true)
                    .setAutoCancel(true)
                    .setTimeoutAfter(DAY)
                    .setContentIntent(open)
                    .build();
            nm.notify(("dm" + today).hashCode(), n);
        }
        st.edit().putString("posted", today).apply();
        return DmViews.nextMidnight(now) + 60_000L;
    }

    private static void status(Context c, NotificationManager nm, Settings s, DmViews.Today t, PendingIntent open) {
        if (!s.dmStatus) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return;
        }
        Notification nt = new Notification.Builder(c, SkyNotifier.CH_NOW)
                .setSmallIcon(Icon.createWithBitmap(VedicNotifier.boldIcon(String.valueOf(t.arcana))))
                .setContentTitle("Today's arcana " + DestinyMatrix.card(t.arcana))
                .setContentText(DestinyText.SHORT[t.arcana] + (t.hit >= 0 ? " · on your " + DestinyText.POINT[t.hit] : ""))
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup("skyhour")
                .setContentIntent(open)
                .build();
        nm.notify(SkyNotifier.ID_HOUR, nt);
    }
}
