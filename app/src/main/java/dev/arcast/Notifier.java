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
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.Icon;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Posts one ongoing notification per active aspect. The status-bar icon is the moving planet's
 * glyph, large, with a small aspect symbol tucked into the bottom-right corner (with a gap cut
 * around it so the two don't run together). Aspect symbols are drawn as shapes, not font glyphs,
 * so they stay crisp at status-bar size and don't depend on the phone's fonts.
 */
public final class Notifier {
    static final String CHANNEL = "transits";
    static final String CHANNEL_EXACT = "exact";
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
        if (nm.getNotificationChannel(CHANNEL_EXACT) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_EXACT, "Exact aspects",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("A separate alert when an aspect goes exact.");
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

        boolean houses = Settings.load(c).showHousesInNotif();
        int rank = 0;
        for (TransitEngine.Transit t : transits) {
            String key = t.key();
            nowActive.add(key);
            boolean isExact = t.isExact();
            boolean alertExact = isExact && !exactDone.contains(key);
            if (alertExact) exactDone.add(key);

            String text = (isExact ? "Exact now · " : "") + t.sentence();
            // Houses and signs are in the title now; the expanded text adds exact positions.
            String more = text + "\n" + t.positions();
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(Icon.createWithBitmap(smallIcon(t)))
                    .setLargeIcon(largeIcon(t))
                    .setSubText(t.sky ? "In the sky" : null)
                    .setContentTitle(t.symbolTitle(houses))
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(more))
                    .setColor(aspectColor(t.aspect))
                    .setOngoing(true)
                    // Alert the first time it appears; later updates stay quiet.
                    .setOnlyAlertOnce(true)
                    .setShowWhen(false)
                    .setSortKey(String.format(java.util.Locale.US, "%03d", rank++))
                    .setContentIntent(open)
                    .build();
            nm.notify(key.hashCode(), n);

            // Separate one-time alert when the aspect goes exact (dismissable, clears after a day).
            if (alertExact) {
                Notification x = new Notification.Builder(c, CHANNEL_EXACT)
                        .setSmallIcon(Icon.createWithBitmap(smallIcon(t)))
                        .setLargeIcon(largeIcon(t))
                        .setContentTitle("Exact · " + t.symbolTitle(houses))
                        .setContentText(t.sentence())
                        .setStyle(new Notification.BigTextStyle().bigText(more.replaceFirst("^Exact now · ", "")))
                        .setColor(aspectColor(t.aspect))
                        .setAutoCancel(true)
                        .setTimeoutAfter(24 * 3600_000L)
                        .setContentIntent(open)
                        .build();
                nm.notify(("x" + key).hashCode(), x);
            }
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
            case 3: return Color.rgb(0xEE, 0x8A, 0x3C);   // minor hard (semi-square, sesquiquadrate): orange
            case 4: return Color.rgb(0x2F, 0xB5, 0xA0);   // minor soft (semi-sextile): teal
            case 5: return Color.rgb(0xC9, 0xA2, 0x27);   // quincunx: amber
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

    /**
     * Draws an aspect symbol as strokes centered on (cx, cy), fitting in a circle of radius r.
     * Aspect index: 0 conjunction, 1 sextile, 2 square, 3 trine, 4 opposition,
     * 5 semi-sextile, 6 semi-square, 7 sesquiquadrate, 8 quincunx.
     */
    static void drawAspect(Canvas cv, int aspect, float cx, float cy, float r, float stroke, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
        switch (aspect) {
            case 0: { // ☌ conjunction: ring lower-left with a stroke out to the upper-right
                float rr = r * 0.55f, ox = cx - r * 0.3f, oy = cy + r * 0.3f;
                cv.drawCircle(ox, oy, rr, p);
                float k = 0.7071f;
                cv.drawLine(ox + rr * k, oy - rr * k, cx + r * 0.85f, cy - r * 0.85f, p);
                break;
            }
            case 1: // ⚹ sextile: six-pointed asterisk
                for (int a = -30; a <= 90; a += 60) {
                    double rad = Math.toRadians(a);
                    float dx = (float) (r * Math.cos(rad)), dy = (float) (r * Math.sin(rad));
                    cv.drawLine(cx - dx, cy - dy, cx + dx, cy + dy, p);
                }
                break;
            case 2: { // □ square
                float h = r * 0.75f;
                cv.drawRect(cx - h, cy - h, cx + h, cy + h, p);
                break;
            }
            case 3: { // △ trine
                Path path = new Path();
                float dy = r * 0.15f;
                for (int i = 0; i < 3; i++) {
                    double rad = Math.toRadians(-90 + 120 * i);
                    float x = cx + (float) (r * Math.cos(rad)), y = cy + dy + (float) (r * Math.sin(rad));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                cv.drawPath(path, p);
                break;
            }
            case 5: { // ⚺ semi-sextile: a V standing on a bar
                float bar = cy + r * 0.6f;
                cv.drawLine(cx - r * 0.75f, bar, cx + r * 0.75f, bar, p);
                cv.drawLine(cx - r * 0.6f, cy - r * 0.75f, cx, bar, p);
                cv.drawLine(cx + r * 0.6f, cy - r * 0.75f, cx, bar, p);
                break;
            }
            case 6: { // ∠ semi-square: an angle
                float bx = cx - r * 0.75f, by = cy + r * 0.6f;
                cv.drawLine(bx, by, cx + r * 0.75f, by, p);
                cv.drawLine(bx, by, cx + r * 0.6f, cy - r * 0.75f, p);
                break;
            }
            case 7: { // ⚼ sesquiquadrate: small square with a stroke out of its corner
                float h = r * 0.42f, sx = cx - r * 0.3f, sy = cy + r * 0.3f;
                cv.drawRect(sx - h, sy - h, sx + h, sy + h, p);
                cv.drawLine(sx + h, sy - h, cx + r * 0.85f, cy - r * 0.85f, p);
                break;
            }
            case 8: { // ⚻ quincunx: a bar with a Λ hanging from it
                float bar = cy - r * 0.6f;
                cv.drawLine(cx - r * 0.75f, bar, cx + r * 0.75f, bar, p);
                cv.drawLine(cx, bar, cx - r * 0.6f, cy + r * 0.75f, p);
                cv.drawLine(cx, bar, cx + r * 0.6f, cy + r * 0.75f, p);
                break;
            }
            default: { // ☍ opposition: two rings joined by a line
                float rr = r * 0.4f, d = r * 0.58f;
                cv.drawCircle(cx - d, cy + d, rr, p);
                cv.drawCircle(cx + d, cy - d, rr, p);
                float k = rr * 0.7071f;
                cv.drawLine(cx - d + k, cy + d - k, cx + d - k, cy - d + k, p);
                break;
            }
        }
    }

    /** Status-bar icon: big planet glyph, small aspect symbol in the bottom-right corner. */
    static Bitmap smallIcon(TransitEngine.Transit t) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String g = Ephemeris.GLYPHS[t.transiting];
        fit(p, g, 68, 68);
        drawCentered(cv, p, g, 36, 36);
        // Cut a gap around the corner so the aspect reads as its own little badge.
        Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        cv.drawCircle(75, 75, 25, clear);
        drawAspect(cv, t.aspect, 75, 75, 18, 6.5f, Color.WHITE);
        return bm;
    }

    /**
     * Shade icon (expanded notification): aspect-colored circle with the aspect written as a row,
     * all in white: moving planet, small aspect symbol, other planet (e.g. ♄ □ ♂).
     */
    static Icon largeIcon(TransitEngine.Transit t) {
        int size = 192;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(aspectColor(t.aspect));
        cv.drawCircle(size / 2f, size / 2f, size / 2f, bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String a = Ephemeris.GLYPHS[t.transiting];
        fit(p, a, 52, 60);
        drawCentered(cv, p, a, 46, 96);
        String b = Ephemeris.GLYPHS[t.natal];
        fit(p, b, 52, 60);
        drawCentered(cv, p, b, 146, 96);
        drawAspect(cv, t.aspect, 96, 96, 17, 6.5f, Color.WHITE);
        return Icon.createWithBitmap(bm);
    }
}
