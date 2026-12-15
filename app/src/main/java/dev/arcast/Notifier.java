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
 * Posts one ongoing notification per active transit. Each notification's small icon is the
 * transiting planet's glyph (with the aspect glyph in the corner), so every active transit
 * shows up as its own icon in the status bar.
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
            ch.setDescription("One icon per transit currently aspecting your natal chart. "
                    + "Alerts when a transit enters orb and again when it goes exact.");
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
            boolean isExact = t.orb <= TransitEngine.exactThreshold(t.transiting);
            boolean alertExact = isExact && !exactDone.contains(key);
            if (alertExact) exactDone.add(key);

            String title = (isExact ? "EXACT · " : "") + t.title();
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(Icon.createWithBitmap(smallIcon(t)))
                    .setLargeIcon(largeIcon(t))
                    .setContentTitle(title)
                    .setContentText(t.detail())
                    .setStyle(new Notification.BigTextStyle().bigText(t.detail()
                            + "\nNatal " + Ephemeris.NAMES[t.natal] + " · "
                            + TransitEngine.ASPECT_NAMES[t.aspect]))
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

    /** White-on-transparent status bar icon: big transiting glyph + small aspect glyph. */
    static Bitmap smallIcon(TransitEngine.Transit t) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(78);
        drawCentered(cv, p, Ephemeris.GLYPHS[t.transiting], 40, 44);
        p.setTextSize(40);
        drawCentered(cv, p, TransitEngine.ASPECT_GLYPHS[t.aspect], 78, 78);
        return bm;
    }

    /** Colored round badge for the notification shade: "♄ □ ☉". */
    static Icon largeIcon(TransitEngine.Transit t) {
        int size = 192;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(aspectColor(t.aspect));
        cv.drawCircle(size / 2f, size / 2f, size / 2f, bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTextSize(64);
        drawCentered(cv, p, Ephemeris.GLYPHS[t.transiting], 48, 70);
        drawCentered(cv, p, Ephemeris.GLYPHS[t.natal], 144, 70);
        p.setTextSize(56);
        drawCentered(cv, p, TransitEngine.ASPECT_GLYPHS[t.aspect], 96, 136);
        return Icon.createWithBitmap(bm);
    }
}
