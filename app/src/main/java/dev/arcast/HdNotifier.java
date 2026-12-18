package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.Icon;

import java.util.HashSet;
import java.util.Set;

/**
 * Human Design mode's notifications: the quiet status-bar icon (the Sun's gate number) and the HD
 * alerts, each with its own switch. On by default: a transit (all but the Moon) completes one of
 * your channels, the Sun enters a new gate, a slow transit defines one of your open centers. Off by
 * default: the Moon completing a channel, the Moon changing gate. The first run only notes where
 * things stand, so it doesn't announce what already happened.
 */
final class HdNotifier {
    private HdNotifier() {}

    private static final String STATE = "hd_state";
    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    /** Posts what's due and returns the next time worth waking for (0 = none). */
    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_HD) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        HdViews.Today t;
        try {
            t = HdViews.compute(s, now, true);
        } catch (RuntimeException e) {
            android.util.Log.e("HdNotifier", "compute failed", e);
            return 0;
        }
        HumanDesign.Now n = t.sky;
        long wake = Long.MAX_VALUE;
        if (n.sunEnd > now) wake = Math.min(wake, n.sunEnd);
        if (n.moonEnd > now && (s.hdMoonGate || s.hdMoonChannel || s.hdCenters)) wake = Math.min(wake, n.moonEnd);

        status(c, nm, s, t, open);

        boolean seeded = st.getBoolean("seeded", false);
        SharedPreferences.Editor ed = st.edit();
        int sun = HumanDesign.SUN, moon = HumanDesign.MOON;

        // The Sun entering a new gate: the theme for the next 5 or 6 days
        int oldSun = st.getInt("sun", n.gate[sun]);
        if (seeded && s.hdSunGate && oldSun != n.gate[sun]) {
            post(c, nm, open, "sun" + n.gate[sun], String.valueOf(n.gate[sun]),
                    "☉ Sun enters gate " + n.gate[sun] + ", " + HumanDesign.gateName(n.gate[sun])
                            + " · ⊕ " + n.gate[HumanDesign.EARTH],
                    "The theme " + HdViews.sunLeft(c, now, n.sunEnd) + "."
                            + (t.chart != null && t.chart.gates[n.gate[sun]] ? " It's one of your own gates." : ""));
        }
        ed.putInt("sun", n.gate[sun]);

        // The Moon changing gate (off by default)
        int oldMoon = st.getInt("moon", n.gate[moon]);
        if (seeded && s.hdMoonGate && oldMoon != n.gate[moon]) {
            post(c, nm, open, "moon" + n.gate[moon] + ":" + now / DAY, "☽",
                    "☽ Moon enters gate " + n.gate[moon] + ", " + HumanDesign.gateName(n.gate[moon]),
                    n.moonEnd > now ? "Until " + VedicViews.clock(c, n.moonEnd) + "." : "");
        }
        ed.putInt("moon", n.gate[moon]);

        if (t.chart != null) {
            // Channels a transit completes for you
            Set<String> hits = new HashSet<>();
            for (HumanDesign.Hit h : n.hits) {
                String key = "hit" + h.body + ":" + h.channel;
                hits.add(key);
                boolean on = h.body == moon ? s.hdMoonChannel : s.hdChannel;
                if (seeded && on && !st.getBoolean(key, false)) {
                    post(c, nm, open, key + ":" + now / HOUR, HumanDesign.BODY_GLYPHS[h.body],
                            h.label() + " complete" + (h.end > 0 ? " " + HdViews.till(c, now, h.end) : ""),
                            HumanDesign.BODY_GLYPHS[h.body] + " " + HumanDesign.BODY_NAMES[h.body] + " in "
                                    + h.gates() + ". " + HumanDesign.hitMeaning(h));
                }
                if (h.end > now && (h.body == moon ? s.hdMoonChannel : s.hdChannel)) wake = Math.min(wake, h.end);
            }
            for (String k : st.getAll().keySet()) if (k.startsWith("hit") && !hits.contains(k)) ed.remove(k);
            for (String k : hits) ed.putBoolean(k, true);

            // Open centers a slow transit defines (left out: the Moon, which is gone within a day)
            for (int cen = 0; cen < 9; cen++) {
                String key = "center" + cen;
                boolean in = n.borrowedSlow[cen];
                if (seeded && s.hdCenters && in && !st.getBoolean(key, false)) {
                    post(c, nm, open, key + ":" + now / HOUR, "◌",
                            HumanDesign.borrowedPill(cen) + ": your open " + HumanDesign.CENTERS[cen] + " is defined",
                            HumanDesign.borrowedWhy(n.borrowedSlowBy[cen], cen, t.chart.authority) + ".");
                }
                ed.putBoolean(key, in);
            }
        }
        // Reflectors: the decision's Moon cycle completing, and (off by default) the cycle's steadiest days
        if (t.reflector()) {
            if (s.hdDecisionStart > 0) {
                long end = 0;
                try { end = Reflector.cycleEnd(s.hdDecisionStart); } catch (RuntimeException e) { /* try next time */ }
                String key = "decision" + s.hdDecisionStart;
                if (end > now) {
                    wake = Math.min(wake, end);
                } else if (end > 0 && s.hdDecisionDone && !st.getBoolean(key, false)) {
                    post(c, nm, open, key, "☽", "Your decision's Moon cycle is complete",
                            "You started it " + VedicViews.date(s.hdDecisionStart) + ". Since then the Moon has "
                                    + "been through all 64 gates and every one of your centers.");
                    ed.putBoolean(key, true);
                }
            }
            Reflector.Cycle y = t.cycle;
            if (y != null && y.today >= 0) {
                for (String k : st.getAll().keySet()) {
                    if (k.startsWith("steady") && !k.startsWith("steady" + y.start + ":")) ed.remove(k);
                }
                if (s.hdSteadyDays) wake = Math.min(wake, y.dayEnd(y.today));
                String key = "steady" + y.start + ":" + y.today;
                if (seeded && s.hdSteadyDays && y.steadiest(y.today) && !st.getBoolean(key, false)) {
                    post(c, nm, open, key, "☽", "One of your steadiest days in this Moon cycle",
                            "Day " + (y.today + 1) + " of 28: the Moon defines " + Reflector.names(y.centers[y.today])
                                    .replace(" · ", ", ") + " for you. " + Reflector.feel(y.centers[y.today]));
                    ed.putBoolean(key, true);
                }
            }
        }
        ed.putBoolean("seeded", seeded || nm.areNotificationsEnabled()).apply();
        return wake == Long.MAX_VALUE ? 0 : wake;
    }

    private static void post(Context c, NotificationManager nm, PendingIntent open, String key, String icon,
                             String title, String text) {
        Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                .setSmallIcon(Icon.createWithBitmap(icon.matches("\\d+") ? VedicNotifier.boldIcon(icon)
                        : SkyNotifier.textIcon(icon)))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setShowWhen(true)
                .setAutoCancel(true)
                .setGroup("hd" + key)
                .setTimeoutAfter(2 * DAY)
                .setContentIntent(open)
                .build();
        nm.notify(("hd" + key).hashCode(), n);
    }

    /** The quiet ongoing icon: the Sun's gate number. */
    private static void status(Context c, NotificationManager nm, Settings s, HdViews.Today t, PendingIntent open) {
        if (!s.hdStatus) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return;
        }
        HumanDesign.Now n = t.sky;
        int sun = n.gate[HumanDesign.SUN];
        String title = "☉ Gate " + HdViews.gl(n, HumanDesign.SUN) + " · " + HumanDesign.gateName(sun)
                + " · " + HumanDesign.earthShort(n);
        String line = "Theme " + HdViews.sunLeft(c, t.now, n.sunEnd) + " · ☽ " + HdViews.gl(n, HumanDesign.MOON)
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
