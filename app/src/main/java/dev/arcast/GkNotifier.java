package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;

/**
 * Gene Keys mode's notifications (AidaKaze only): the quiet status-bar icon (the Sun's key number),
 * an alert when the Sun moves onto one of your four profile keys (on by default), and one for every
 * new Sun key (off by default). The first run only notes where things stand.
 */
final class GkNotifier {
    private GkNotifier() {}

    private static final String STATE = "gk_state";
    private static final long DAY = 24 * 3_600_000L;

    /** Posts what's due and returns the next time worth waking for (0 = none). */
    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_GK) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        GkViews.Today t;
        try {
            t = GkViews.compute(s, now);
        } catch (RuntimeException e) {
            android.util.Log.e("GkNotifier", "compute failed", e);
            return 0;
        }
        HumanDesign.Now n = t.sky;
        int sun = t.sunKey();
        status(c, nm, s, t, open);

        boolean seeded = st.getBoolean("seeded", false);
        int oldSun = st.getInt("sun", sun);
        if (seeded && oldSun != sun) {
            int sphere = t.profile == null ? -1 : t.profile.sphereOf(sun);
            if (sphere >= 0 && s.gkProfileSun) {
                post(c, nm, open, "mine" + sun, String.valueOf(sun),
                        "☉ The Sun is on your " + GeneKeysText.SPHERES[sphere] + " key: " + sun + " " + GeneKeys.gift(sun),
                        "Shadow " + GeneKeys.shadow(sun) + ", gift " + GeneKeys.gift(sun) + ", siddhi "
                                + GeneKeys.siddhi(sun) + ". " + Plain.cap(HdViews.sunLeft(c, now, n.sunEnd)) + ".");
            } else if (s.gkSunKey) {
                post(c, nm, open, "sun" + sun, String.valueOf(sun),
                        "☉ Sun enters key " + sun + ", " + GeneKeys.gift(sun),
                        "Notice " + GeneKeys.shadow(sun).toLowerCase(java.util.Locale.ROOT) + ", lean into "
                                + GeneKeys.gift(sun).toLowerCase(java.util.Locale.ROOT) + ".");
            }
        }
        st.edit().putBoolean("seeded", true).putInt("sun", sun).apply();
        return n.sunEnd > now ? n.sunEnd + 60_000L : 0;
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
                .setGroup("gk" + key)
                .setTimeoutAfter(6 * DAY)
                .setContentIntent(open)
                .build();
        nm.notify(("gk" + key).hashCode(), n);
    }

    /** The quiet ongoing icon: the Sun's key number, with its gift and the Moon's key. */
    private static void status(Context c, NotificationManager nm, Settings s, GkViews.Today t, PendingIntent open) {
        if (!s.gkStatus) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return;
        }
        HumanDesign.Now n = t.sky;
        int sun = t.sunKey(), moon = t.moonKey();
        String title = "☉ " + GeneKeys.keyLine(sun, n.line[HumanDesign.SUN]) + " · " + GeneKeys.gift(sun)
                + " (shadow " + GeneKeys.shadow(sun) + ")";
        String line = Plain.cap(HdViews.sunLeft(c, t.now, n.sunEnd)) + " · ☽ " + moon + " " + GeneKeys.gift(moon)
                + (n.moonEnd > t.now ? " " + HdViews.till(c, t.now, n.moonEnd) : "");
        Notification nt = new Notification.Builder(c, SkyNotifier.CH_NOW)
                .setSmallIcon(Icon.createWithBitmap(VedicNotifier.boldIcon(String.valueOf(sun))))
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
