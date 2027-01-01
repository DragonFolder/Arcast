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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Posts one ongoing notification per moving planet, listing all of that planet's aspects.
 * Status-bar icon: the planet's glyph, large, with a small mark in the bottom-right corner:
 * the aspect's own symbol when the planet makes one aspect, or a balance badge when it makes
 * several (● all hard, ○ all soft, ◐ mixed, ⊙ only conjunctions/quincunxes).
 * Aspect symbols are drawn as shapes, so they stay crisp and don't depend on the phone's fonts.
 * The Moon never gets an ongoing notification; like everything else it gets an exact alert.
 */
public final class Notifier {
    static final String CHANNEL = "transits";
    static final String CHANNEL_EXACT = "exact";
    private static final String STATE = "notif_state";

    private Notifier() {}

    static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = nm.getNotificationChannel(CHANNEL);
        if (ch == null) {
            ch = new NotificationChannel(CHANNEL, "Active transits", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setShowBadge(false);
        }
        ch.setDescription("One icon per moving planet that's in aspect. "
                + "Alerts when a planet makes a new aspect.");
        nm.createNotificationChannel(ch);
        if (nm.getNotificationChannel(CHANNEL_EXACT) == null) {
            NotificationChannel x = new NotificationChannel(CHANNEL_EXACT, "Exact aspects",
                    NotificationManager.IMPORTANCE_HIGH);
            x.setDescription("A separate alert when an aspect goes exact.");
            nm.createNotificationChannel(x);
        }
    }

    private static boolean involvesMoon(TransitEngine.Transit t) {
        return t.transiting == Ephemeris.MOON || (t.sky && t.natal == Ephemeris.MOON);
    }

    /** Sync notifications with the given list of active aspects (sorted tightest first). */
    public static void update(Context c, List<TransitEngine.Transit> transits) {
        ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        Set<String> oldActive = new HashSet<>(st.getStringSet("active", new HashSet<>()));
        Set<String> oldGrouped = new HashSet<>(st.getStringSet("grouped", new HashSet<>()));
        Set<String> exactDone = new HashSet<>(st.getStringSet("exact", new HashSet<>()));
        Set<String> nowActive = new HashSet<>();
        Set<String> nowGrouped = new HashSet<>();
        Set<String> allKeys = new HashSet<>();
        // The first check after setup, or after notifications were turned back on, finds every aspect
        // already in effect "new". Post them all without sound or pop-ups.
        // (Phones updated from before 0.30 already have notification state, so they aren't a first check.)
        boolean firstCheck = !st.getBoolean("seeded", st.contains("grouped"));

        Settings s = Settings.load(c);
        // Human Design mode has its own alerts (HdNotifier). The aspects of the chart style underneath
        // (Western aspects or Vedic "sees") are an astrology system's, so none are posted in HD mode.
        // BaZi (BaziNotifier) works the same way.
        if (s.notAstrology()) transits = java.util.Collections.emptyList();
        boolean houses = s.showHousesInNotif();
        boolean names = s.showNames;
        double fraction = s.notifyFraction();
        java.util.function.Predicate<String> fitsTitle = fits(c, true), fitsText = fits(c, false);
        // Clock times in the phone's own 12/24-hour style
        java.text.DateFormat timeFormat = android.text.format.DateFormat.getTimeFormat(c);
        long clockNow = System.currentTimeMillis();
        java.util.function.LongFunction<String> clock = t -> NotifText.clockTime(t, clockNow, timeFormat);

        PendingIntent open = PendingIntent.getActivity(c, 0,
                new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        boolean byNatal = s.groupBy == Settings.GROUP_NATAL;   // show the aspected point first

        // 0) Sky events and the ongoing void / planetary-hour notifications. Posted before the
        //    groups, so the busiest group stays the newest post (and the status-bar icon).
        long wake = SkyNotifier.update(c, s, open);
        long vWake = VedicNotifier.update(c, s, open);
        if (vWake > 0) wake = wake <= 0 ? vWake : Math.min(wake, vWake);
        long hWake = HdNotifier.update(c, s, open);
        long bWake = BaziNotifier.update(c, s, open);
        long nWake = NumNotifier.update(c, s, open);
        if (nWake > 0) wake = wake <= 0 ? nWake : Math.min(wake, nWake);
        long dWake = DmNotifier.update(c, s, open);
        if (dWake > 0) wake = wake <= 0 ? dWake : Math.min(wake, dWake);
        long gWake = GkNotifier.update(c, s, open);
        if (gWake > 0) wake = wake <= 0 ? gWake : Math.min(wake, gWake);
        if (bWake > 0) wake = wake <= 0 ? bWake : Math.min(wake, bWake);
        ProgressionNotifier.update(c, s, open);
        if (hWake > 0) wake = wake <= 0 ? hWake : Math.min(wake, hWake);

        // 1) One-time "exact" alerts, per aspect (Moon included).
        //    While the aspect is exact, the alert sits on the high-priority "Exact" channel. Once it
        //    passes, it is moved quietly to the normal channel so it no longer outranks the groups
        //    (and the status bar shows the busiest group first). Alerts still showing are redrawn
        //    to follow the current grouping, and alerts for aspects no longer tracked are removed.
        java.util.Map<Integer, Long> shownWhen = new java.util.HashMap<>();
        java.util.Map<Integer, String> shownGroup = new java.util.HashMap<>();
        java.util.Map<Integer, String> shownChannel = new java.util.HashMap<>();
        for (android.service.notification.StatusBarNotification sbn : nm.getActiveNotifications()) {
            shownWhen.put(sbn.getId(), sbn.getNotification().when);
            shownGroup.put(sbn.getId(), sbn.getNotification().getGroup());
            shownChannel.put(sbn.getId(), sbn.getNotification().getChannelId());
        }
        Set<Integer> keepExact = new HashSet<>();
        long nowMs = System.currentTimeMillis();
        for (TransitEngine.Transit t : transits) {
            String key = t.key();
            allKeys.add(key);
            int idHot = ("x" + key).hashCode(), idDone = ("y" + key).hashCode();
            Long seen = shownWhen.containsKey(idHot) ? shownWhen.get(idHot) : shownWhen.get(idDone);
            boolean fresh = t.isExact() && !exactDone.contains(key);
            boolean stillShown = !fresh && exactDone.contains(key) && seen != null;
            if (!fresh && !stillShown) continue;
            exactDone.add(key);
            boolean hot = t.isExact();
            // Loud: on the high-priority Exact channel, with sound and a pop-up. A quiet Exact note
            // (first check, or a fast planet under Quiet alerts) stays quiet for as long as it's exact.
            boolean loud = hot && (fresh ? Alerts.exactSounds(s, t, firstCheck)
                    : CHANNEL_EXACT.equals(shownChannel.get(idHot)));
            long firstShown = fresh ? nowMs : seen;
            long left = Math.max(60_000L, firstShown + 24 * 3600_000L - nowMs);
            Notification.Builder b = new Notification.Builder(c, loud ? CHANNEL_EXACT : CHANNEL)
                    .setSmallIcon(Icon.createWithBitmap(smallIcon(byNatal ? t.natal : t.transiting,
                            java.util.Collections.singletonList(t))))
                    .setLargeIcon(largeIcon(t, byNatal))
                    // "Exact" and its real moment go in the header (next to the app name), so the title keeps its room.
                    .setSubText((hot ? "Exact" : "Was exact") + (t.exactAt >= 0 ? " · " + clock.apply(t.exactAt) : ""))
                    .setContentTitle(NotifText.title(t, names, houses, byNatal, fitsTitle))
                    .setContentText(NotifText.text(t, names, houses, byNatal, fitsText))
                    .setStyle(new Notification.BigTextStyle().bigText(NotifText.big(t, names, byNatal)))
                    .setColor(aspectColor(t.aspect))
                    .setAutoCancel(true)
                    .setGroup("x" + key)   // own group: keeps Android from bundling it (see below)
                    .setWhen(firstShown)
                    .setOnlyAlertOnce(true)
                    .setTimeoutAfter(left)
                    .setContentIntent(open);
            if (!loud) {
                // Quiet: in its own group with no summary, GROUP_ALERT_SUMMARY keeps it from making a sound.
                // (Also when it moves channels after exact, which Android treats as a new notification.)
                b.setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
            }
            int id = hot ? idHot : idDone;
            nm.cancel(hot ? idDone : idHot);
            nm.notify(id, b.build());
            keepExact.add(id);
        }
        // Wake up at the next exact moment, so its alert comes on time instead of at the next periodic
        // check (which can come up to half an hour late, and miss a Moon aspect's exact window entirely).
        for (TransitEngine.Transit t : transits) {
            if (t.exactAt > nowMs && !exactDone.contains(t.key())) wake = wake <= 0 ? t.exactAt : Math.min(wake, t.exactAt);
        }
        for (Map.Entry<Integer, String> e : shownGroup.entrySet()) {
            String grp = e.getValue();
            if (grp != null && grp.startsWith("x") && !keepExact.contains(e.getKey())) nm.cancel(e.getKey());
        }

        // 2) Ongoing notifications, one per group (moving planet or aspected point): no Moon, only within
        //    the notification orb. Most aspects first, ties broken by the tightest orb.
        List<TransitEngine.Transit> shown = new ArrayList<>();
        for (TransitEngine.Transit t : transits) {
            if (involvesMoon(t)) continue;
            if (t.orb > t.maxOrb * fraction && !t.isExact()) continue;
            shown.add(t);
        }

        int rank = 0;
        List<Object[]> posts = new ArrayList<>();   // {id, notification}, busiest group first
        long now = System.currentTimeMillis();
        for (List<TransitEngine.Transit> list : TransitEngine.group(shown, byNatal)) {
            TransitEngine.Transit top = list.get(0);
            int planet = byNatal ? top.natal : top.transiting;
            String gkey = byNatal ? (top.sky ? "q" : "p") + top.natal : "g" + top.transiting;
            nowActive.add(gkey);
            boolean newcomer = false;
            boolean allSky = true;
            for (TransitEngine.Transit t : list) {
                nowGrouped.add(t.key());
                if (!oldGrouped.contains(t.key())) newcomer = true;
                if (!t.sky) allSky = false;
            }

            String title, text;
            StringBuilder more = new StringBuilder();
            if (list.size() == 1) {
                title = NotifText.title(top, names, houses, byNatal, fitsTitle);
                text = NotifText.text(top, names, houses, byNatal, fitsText, clock);
                more.append(NotifText.big(top, names, byNatal, clock));
            } else {
                title = NotifText.groupTitle(top, list.size(), names, houses, byNatal, fitsTitle);
                text = NotifText.groupText(list, names, houses, byNatal, fitsText);
                for (TransitEngine.Transit t : list) {
                    if (more.length() > 0) more.append("\n");
                    more.append(NotifText.groupLine(t, names, houses, byNatal, clock));
                }
            }

            boolean sound = newcomer && Alerts.newAspectSounds(s, firstCheck);
            Notification.Builder nb = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(Icon.createWithBitmap(smallIcon(planet, list)))
                    .setLargeIcon(largeIcon(top, byNatal))
                    .setSubText(allSky ? "In the sky" : null)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(more.toString()))
                    .setColor(aspectColor(top.aspect))
                    .setOngoing(true)
                    // Alert when this planet first appears or picks up a new aspect; otherwise stay quiet.
                    .setOnlyAlertOnce(!sound)
                    .setShowWhen(false)
                    // Each notification is its own group. Without one, Android bundles 4+ notifications
                    // from an app under a summary whose status-bar icon is frozen at the first child's
                    // icon, so the status bar would stop showing each group's own planet.
                    .setGroup(gkey)
                    // Android ranks same-importance notifications by this time, newest on top,
                    // so give the first group the latest time to keep our order in the shade.
                    .setWhen(now - rank * 1000L)
                    .setSortKey(String.format(java.util.Locale.US, "%03d", rank++))
                    .setContentIntent(open);
            // No sound unless it should alert. setOnlyAlertOnce alone isn't enough: a notification Android
            // isn't showing yet (say, notifications were just allowed) would still sound as a new post.
            if (!sound) nb.setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY);
            posts.add(new Object[]{gkey.hashCode(), nb.build()});
        }
        // Post the quietest group first and the busiest last. Some phones (Samsung One UI) show only
        // the most recently posted notification's icon per app in the status bar, so the busiest
        // group has to be the newest post.
        for (int i = posts.size() - 1; i >= 0; i--) nm.notify((Integer) posts.get(i)[0], (Notification) posts.get(i)[1]);

        // Clear planets that have no aspects left (and any older per-aspect notifications).
        for (String key : oldActive) {
            if (!nowActive.contains(key)) nm.cancel(key.hashCode());
        }
        SkyNotifier.scheduleWake(c, wake);
        exactDone.retainAll(allKeys);
        // While Android blocks Arcast's notifications nothing was shown, so the quiet first check
        // (Exact notes included) waits until they're allowed.
        boolean seeded = !firstCheck || nm.areNotificationsEnabled();
        st.edit().putStringSet("active", nowActive).putStringSet("grouped", nowGrouped)
                .putStringSet("exact", seeded ? exactDone : new HashSet<>()).putBoolean("seeded", seeded).apply();
    }

    /**
     * Whether a line fits on one line of a collapsed notification on this phone. Android 12+ lays a
     * collapsed notification out as: app icon (left), title over text, large icon and expand
     * button (right). On a Pixel 6 the line is about 210dp of its 411dp, so the budget is the
     * screen width minus 204dp, at the notification's
     * 14sp text size (scaled with the phone's font size). Measured, not counted, so glyphs and
     * wide letters are taken into account.
     */
    static java.util.function.Predicate<String> fits(Context c, boolean title) {
        android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
        float widthDp = Math.min(dm.widthPixels, dm.heightPixels) / dm.density;
        float budgetPx = Math.max(120f, widthDp - 204f) * dm.density;
        android.text.TextPaint p = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 14, dm));
        if (title) p.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        return s -> p.measureText(s) <= budgetPx;
    }

    /**
     * The next check posts quietly, as on the first check after setup. For when the chart or what's
     * tracked changes, which would otherwise make every aspect found under the new chart "new".
     */
    static void startQuietly(Context c) {
        c.getSharedPreferences(STATE, Context.MODE_PRIVATE).edit().putBoolean("seeded", false).apply();
    }

    public static void clearAll(Context c) {
        c.getSystemService(NotificationManager.class).cancelAll();
        SkyNotifier.scheduleWake(c, 0);
        c.getSharedPreferences("vedic_state", Context.MODE_PRIVATE).edit().clear().apply();
        c.getSharedPreferences("hd_state", Context.MODE_PRIVATE).edit().clear().apply();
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

    /** Text version of the balance badge: ● all hard, ○ all soft, ◐ mixed, ⊙ conjunctions/neutral. */
    static String balanceSymbol(List<TransitEngine.Transit> list) {
        int hard = 0, soft = 0;
        for (TransitEngine.Transit t : list) {
            int k = TransitEngine.ASPECT_KIND[t.aspect];
            if (k == 2 || k == 3) hard++;
            else if (k == 1 || k == 4) soft++;
        }
        return hard > 0 && soft == 0 ? "●" : hard > 0 ? "◐" : soft > 0 ? "○" : "⊙";
    }

    /**
     * Corner badge for a planet making several aspects: ● all hard, ○ all soft, ◐ mixed,
     * ⊙ only conjunctions and quincunxes (which lean neither way).
     */
    static void drawBalance(Canvas cv, List<TransitEngine.Transit> list, float cx, float cy, float r, float stroke, int color) {
        int hard = 0, soft = 0;
        for (TransitEngine.Transit t : list) {
            int k = TransitEngine.ASPECT_KIND[t.aspect];
            if (k == 2 || k == 3) hard++;
            else if (k == 1 || k == 4) soft++;
        }
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(stroke);
        ring.setColor(color);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setColor(color);
        float rr = r - stroke / 2;
        if (hard > 0 && soft == 0) {
            cv.drawCircle(cx, cy, r, fill);                                   // ● all hard
        } else if (hard > 0) {
            cv.drawCircle(cx, cy, rr, ring);                                  // ◐ mixed
            cv.drawArc(cx - rr, cy - rr, cx + rr, cy + rr, 90, 180, true, fill);
        } else if (soft > 0) {
            cv.drawCircle(cx, cy, rr, ring);                                  // ○ all soft
        } else {
            cv.drawCircle(cx, cy, rr, ring);                                  // ⊙ neutral
            cv.drawCircle(cx, cy, r * 0.32f, fill);
        }
    }

    /**
     * Status-bar icon: big planet glyph, with a small mark in the bottom-right corner — the
     * aspect's symbol for a single aspect, or the balance badge for several.
     */
    static Bitmap smallIcon(int planet, List<TransitEngine.Transit> list) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String g = Ephemeris.GLYPHS[planet];
        fit(p, g, 68, 68);
        drawCentered(cv, p, g, 36, 36);
        // Cut a gap around the corner so the mark reads as its own little badge.
        Paint clear = new Paint(Paint.ANTI_ALIAS_FLAG);
        clear.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        cv.drawCircle(75, 75, 25, clear);
        if (list.size() == 1) drawAspect(cv, list.get(0).aspect, 75, 75, 18, 6.5f, Color.WHITE);
        else drawBalance(cv, list, 75, 75, 17, 6f, Color.WHITE);
        return bm;
    }

    /** Status-bar icon for a single aspect (kept for callers that have one transit). */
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
    /** Planet, aspect, planet on a colored circle; the aspected point goes first when natalFirst. */
    static Icon largeIcon(TransitEngine.Transit t, boolean natalFirst) {
        int size = 192;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(aspectColor(t.aspect));
        cv.drawCircle(size / 2f, size / 2f, size / 2f, bg);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        String a = Ephemeris.GLYPHS[natalFirst ? t.natal : t.transiting];
        fit(p, a, 52, 60);
        drawCentered(cv, p, a, 46, 96);
        String b = Ephemeris.GLYPHS[natalFirst ? t.transiting : t.natal];
        fit(p, b, 52, 60);
        drawCentered(cv, p, b, 146, 96);
        drawAspect(cv, t.aspect, 96, 96, 17, 6.5f, Color.WHITE);
        return Icon.createWithBitmap(bm);
    }
}
