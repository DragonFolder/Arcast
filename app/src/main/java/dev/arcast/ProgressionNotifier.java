package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The secondary progressions alert (Western, off by default, for advanced users): one note when a
 * progressed state starts. The first check only notes where things stand, so nothing already in
 * effect is announced.
 */
final class ProgressionNotifier {
    private ProgressionNotifier() {}

    private static final String STATE = "progressions";

    static void update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (!s.progressionAlerts || s.system() != Settings.SYSTEM_WESTERN || !s.hasBirth()) {
            st.edit().clear().apply();
            return;
        }
        Map<String, String[]> now;
        try {
            long t = Progressions.progressedTime(s.birthUtcMillis, System.currentTimeMillis());
            now = Progressions.states(TransitEngine.skyPoints(s, t), TransitEngine.retrograde(s, t),
                    TransitEngine.natalPoints(s));
        } catch (RuntimeException e) {
            android.util.Log.e("ProgressionNotifier", "progressions failed", e);
            return;
        }
        Set<String> old = st.getStringSet("keys", null);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (old != null && nm != null) {
            SkyNotifier.ensureChannels(c);
            for (Map.Entry<String, String[]> e : now.entrySet()) {
                if (old.contains(e.getKey())) continue;
                String[] tt = e.getValue();
                Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                        .setSmallIcon(Icon.createWithBitmap(SkyNotifier.textIcon("P")))
                        .setContentTitle(tt[0])
                        .setContentText(tt[1])
                        .setStyle(new Notification.BigTextStyle().bigText(tt[1]))
                        .setShowWhen(true)
                        .setAutoCancel(true)
                        .setGroup("prog" + e.getKey())
                        .setContentIntent(open)
                        .build();
                nm.notify(("prog" + e.getKey()).hashCode(), n);
            }
        }
        st.edit().putStringSet("keys", new HashSet<>(now.keySet())).apply();
    }
}
