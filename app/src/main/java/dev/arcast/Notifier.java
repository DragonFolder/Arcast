package dev.arcast;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Posts one ongoing notification per active aspect. The status-bar icon is just the moving
 * planet's glyph, drawn as large as the icon allows (a second symbol at that size is unreadable).
 * The aspect is shown in the shade: a colored badge with the aspect glyph, and the full text.
 */
public final class Notifier {
    static final String CHANNEL = "transits";
    private static final String STATE = "notif_state";

    private Notifier() {}

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Active transits",
                    NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("One icon per active aspect. "
                    + "Alerts when an aspect comes into orb and again when it goes exact.");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    /** Sync notifications with the given list of active transits. */
    public static void update(Context c, List<TransitEngine.Transit> transits) {
        ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        Set<String> oldActive = new HashSet<>(st.getStringSet("active", new HashSet<>()));
        Set<String> exactDone = new HashSet<>(st.getStringSet("exact", new HashSet<>()));
        Set<String> nowActive = new HashSet<>();

        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        int rank = 0;
        for (TransitEngine.Transit t : transits) {
            String key = t.key();
            nowActive.add(key);
            boolean isExact = t.isExact();
            boolean alertExact = isExact && !exactDone.contains(key);
            if (alertExact) exactDone.add(key);

            String text = (isExact ? "Exact now · " : "") + t.detail();
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(Icon.createWithBitmap(smallIcon(t)))
                    .setLargeIcon(largeIcon(t))
                    .setSubText(t.sky ? "In the sky" : "Transit to your chart")
                    .setContentTitle(t.title())
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(text + "\n" + t.positions()))
                    .setColor(aspectColor(t.aspect))
                    .setOngoing(true)
                    // Alert the first time it appears; re-alert once when it goes exact.
                    .setOnlyAlertOnce(!alertExact)
                    .setShowWhen(false)
                    .setSortKey(String.format(java.util.Locale.US, "%03d", rank++))
                    .setContentIntent(open)
                    .build();
            nm.notify(key.hashCode(), n);
        }

        for (String key : oldActive) {
            if (!nowActive.contains(key)) nm.cancel(key.hashCode());
        }
        exactDone.retainAll(nowActive);
        st.edit().putStringSet("active", nowActive).putStringSet("exact", exactDone).apply();
    }

    public static void clearAll(Context c) {
        c.getSystemService(NotificationManager.class).cancelAll();
        c.getSharedPreferences(STATE, Context.MODE_PRIVATE).edit().clear().apply();
    }

    static int aspectColor(int aspect) {
        switch (TransitEngine.ASPECT_KIND[aspect]) {
            case 2: return Color.rgb(0xE0, 0x4F, 0x5F);   // hard: red
            case 1: return Color.rgb(0x3F, 0x8E, 0xE8);   // soft: blue
            default: return Color.rgb(0x9C, 0x6A, 0xDE);  // conjunction: violet
        }
    }

    private static void drawCentered(Canvas cv, Paint p, String s, float cx, float cy) {
        Rect b = new Rect();
        p.getTextBounds(s, 0, s.length(), b);
        cv.drawText(s, cx - b.exactCenterX(), cy - b.exactCenterY(), p);
    }

    /** Sets the text size so the glyph's actual ink fills (but stays inside) a w × h box. */
    private static void fit(Paint p, String s, float w, float h) {
        p.setTextSize(100f);
        Rect b = new Rect();
        p.getTextBounds(s, 0, s.length(), b);
        if (b.width() <= 0 || b.height() <= 0) return;
        p.setTextSize(100f * Math.min(w / b.width(), h / b.height()));
    }

    /** Status-bar icon: the moving planet's glyph alone, centered and as large as fits. */
    static Bitmap smallIcon(TransitEngine.Transit t) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String g = Ephemeris.GLYPHS[t.transiting];
        fit(p, g, 84, 84);
        drawCentered(cv, p, g, size / 2f, size / 2f);
        return bm;
    }

    /** Shade badge: aspect-colored circle with the aspect glyph in the middle. */
    static Icon largeIcon(TransitEngine.Transit t) {
        int size = 192;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(aspectColor(t.aspect));
        cv.drawCircle(size / 2f, size / 2f, size / 2f, bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String g = TransitEngine.ASPECT_GLYPHS[t.aspect];
        fit(p, g, 96, 96);
        drawCentered(cv, p, g, size / 2f, size / 2f);
        return Icon.createWithBitmap(bm);
    }
}
