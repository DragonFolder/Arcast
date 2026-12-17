package dev.arcast;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Icon;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Vedic mode's notifications: the quiet status-bar icon (the Hora glyph, or bold "RK" during Rahu
 * Kaal, or the tara number when chosen) and the Vedic alerts, each with its own switch. Eclipses
 * come from the sky events (notifEclipses). The first run only notes where things stand, so it
 * doesn't announce what already happened.
 */
final class VedicNotifier {
    private VedicNotifier() {}

    private static final String STATE = "vedic_state";
    private static final long MIN = 60_000L, HOUR = 60 * MIN, DAY = 24 * HOUR;

    /** Posts what's due and returns the next time worth waking for (0 = none). */
    static long update(Context c, Settings s, PendingIntent open) {
        SharedPreferences st = c.getSharedPreferences(STATE, Context.MODE_PRIVATE);
        if (s.system() != Settings.SYSTEM_VEDIC) {
            st.edit().clear().apply();
            return 0;
        }
        SkyNotifier.ensureChannels(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        long now = System.currentTimeMillis();
        VedicViews.Today t;
        try {
            t = VedicViews.compute(s, now, false);
        } catch (RuntimeException e) {
            android.util.Log.e("VedicNotifier", "compute failed", e);
            return 0;
        }
        long wake = Long.MAX_VALUE;
        long w = status(c, nm, s, t, open);
        if (w > 0) wake = Math.min(wake, w);

        boolean seeded = st.getBoolean("seeded", false);
        SharedPreferences.Editor ed = st.edit();
        Vedic.Panchang p = t.p;

        if (t.grahas != null) {
            // Dasha and antardasha change
            if (t.dasha != null) {
                String key = t.dasha.md + ":" + t.dasha.ad;
                if (seeded && s.vDasha && !key.equals(st.getString("dasha", key))) {
                    post(c, nm, open, "dasha" + key, Vedic.glyph(t.dasha.ad),
                            Vedic.name(t.dasha.md) + "–" + Vedic.name(t.dasha.ad) + " dasha begins",
                            VedicViews.dashaLine(t.dasha) + " until " + VedicViews.date(t.dasha.adEnd)
                                    + (t.dasha.ad == t.dasha.md ? ". A new maha dasha starts: " + Vedic.name(t.dasha.md)
                                    + " until " + VedicViews.date(t.dasha.mdEnd) + "." : "."));
                }
                ed.putString("dasha", key);
                wake = Math.min(wake, t.dasha.adEnd);
            }
            // Sade Sati start and phase
            Vedic.Graha sat = VedicViews.graha(t, Ephemeris.SATURN);
            int phase = Vedic.sadeSati(sat.moonHouse);
            int was = st.getInt("sadeSati", phase);
            if (seeded && s.vSadeSati && phase != was) {
                String title = phase == 0 ? "Sade Sati ends" : was == 0 ? "Sade Sati begins"
                        : "Sade Sati: " + Vedic.SADE_SATI[phase] + " phase";
                String text = phase == 0 ? "Saturn has left the 12th, 1st and 2nd from your natal Moon."
                        : "♄ Saturn enters the " + Ephemeris.ordinal(sat.moonHouse) + " from your natal Moon ("
                        + Vedic.SADE_SATI[phase] + " phase, " + phase + " of 3).";
                post(c, nm, open, "sade" + phase + ":" + sat.sign, "♄", title, text);
            }
            ed.putInt("sadeSati", phase);
            // Jupiter, Saturn and Rahu–Ketu changing sign
            for (int body : new int[]{Ephemeris.JUPITER, Ephemeris.SATURN, Ephemeris.NODE}) {
                Vedic.Graha g = VedicViews.graha(t, body);
                int old = st.getInt("sign" + body, g.sign);
                if (seeded && s.vSlowSign && old != g.sign) {
                    StringBuilder text = new StringBuilder();
                    text.append("☽").append(g.moonHouse).append(g.moonGood ? " good" : " weak").append(" from your Moon");
                    if (g.lagnaHouse > 0) text.append(" · L").append(g.lagnaHouse).append(g.lagnaGood ? " good" : " weak")
                            .append(" from your Lagna");
                    if (g.bindus >= 0 && body != Ephemeris.NODE) text.append(" · ").append(g.bindus).append("/8 bindus");
                    String title;
                    if (body == Ephemeris.NODE) {
                        Vedic.Graha k = VedicViews.graha(t, Ephemeris.KETU);
                        title = "☊ Rahu enters " + VedicViews.sign(g.sign) + ", ☋ Ketu enters " + VedicViews.sign(k.sign);
                        text.append(" · Ketu ☽").append(k.moonHouse);
                    } else {
                        title = Vedic.glyph(body) + " " + Vedic.name(body) + " enters " + VedicViews.sign(g.sign);
                    }
                    post(c, nm, open, "sign" + body + ":" + g.sign, Vedic.glyph(body), title, text.toString());
                }
                ed.putInt("sign" + body, g.sign);
            }
        }

        // Chandrashtama: the Moon in the 8th from the natal Moon
        if (p.chandraHouse > 0) {
            boolean in8 = p.chandraHouse == 8;
            boolean wasIn8 = st.getBoolean("in8", in8);
            long moonLeaves = 0;
            try {
                moonLeaves = Vedic.signSpan(t.v, Ephemeris.MOON, now)[1];
            } catch (RuntimeException ignored) { }
            if (moonLeaves > now) wake = Math.min(wake, moonLeaves);
            if (seeded && s.vChandrashtama && in8 && !wasIn8) {
                post(c, nm, open, "c8:" + (now / DAY), "☽8", "Chandrashtama",
                        "The Moon is in " + VedicViews.sign(p.moonSign) + ", the 8th from your natal Moon"
                                + (moonLeaves > 0 ? ", until " + VedicViews.dayTime(c, moonLeaves) : "")
                                + ". Not a day for new starts or big decisions.");
            }
            ed.putBoolean("in8", in8);
        }

        // Rahu Kaal starting (off by default)
        if (p.rahu != null) {
            String key = "rk" + p.rahu[0] / MIN;
            boolean inRk = VedicViews.inRahu(t);
            if (seeded && s.vRahuKaal && inRk && !st.getBoolean(key, false) && now - p.rahu[0] < 30 * MIN) {
                post(c, nm, open, key, "RK", "Rahu Kaal now", "Until " + VedicViews.clock(c, p.rahu[1])
                        + ". Avoid new starts until then.");
            }
            if (inRk) ed.putBoolean(key, true);
            if (s.vRahuKaal && p.rahu[0] > now) wake = Math.min(wake, p.rahu[0]);
        }

        // Moon nakshatra change, with its tara (off by default)
        int oldNak = st.getInt("nak", p.nak);
        if (seeded && s.vNakshatra && oldNak != p.nak) {
            int lord = Vedic.nakshatraLord(p.nak);
            String tara = p.tara > 0 ? " · " + Vedic.TARAS[p.tara - 1] + " tara" + (Vedic.taraBad(p.tara) ? " (weak)" : "") : "";
            post(c, nm, open, "nak" + p.nak + ":" + now / DAY, Vedic.glyph(lord),
                    "☽ Moon enters " + Ephemeris.NAKSHATRAS[p.nak] + " " + Vedic.glyph(lord),
                    "Until " + (p.nakEnd > 0 ? VedicViews.dayTime(c, p.nakEnd) : "tomorrow") + tara);
        }
        ed.putInt("nak", p.nak);
        if (s.vNakshatra && p.nakEnd > now) wake = Math.min(wake, p.nakEnd);

        // Morning note on an avoided tithi, yoga or karana (off by default), once a day after sunrise
        long morning = p.sunrise > 0 ? p.sunrise : dayStart(now) + 6 * HOUR;
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(now));
        if (s.vMorning && now >= morning && now < morning + 6 * HOUR && !today.equals(st.getString("morning", ""))) {
            StringBuilder why = new StringBuilder();
            if (Vedic.tithiAvoided(p.tithi)) why.append(Vedic.tithiName(p.tithi)).append(" (Rikta tithi)");
            if (Vedic.yogaAvoided(p.yoga)) why.append(why.length() > 0 ? ", " : "").append(Vedic.YOGAS[p.yoga - 1]).append(" yoga");
            if (Vedic.karanaAvoided(p.karana)) why.append(why.length() > 0 ? ", " : "").append("Vishti karana");
            if (why.length() > 0 && seeded) {
                post(c, nm, open, "morning" + today, "⚠", "Today: not ideal for new starts",
                        why + ". Fine for finishing and routine work.");
            }
            ed.putString("morning", today);
        }
        if (s.vMorning && now < morning) wake = Math.min(wake, morning);

        // Forget old Rahu Kaal keys
        for (String k : st.getAll().keySet()) {
            if (k.startsWith("rk")) {
                try {
                    if (Long.parseLong(k.substring(2)) * MIN < now - 2 * DAY) ed.remove(k);
                } catch (NumberFormatException e) { ed.remove(k); }
            }
        }
        ed.putBoolean("seeded", seeded || nm.areNotificationsEnabled()).apply();
        return wake == Long.MAX_VALUE ? 0 : wake;
    }

    private static long dayStart(long now) {
        java.util.Calendar k = java.util.Calendar.getInstance();
        k.setTimeInMillis(now);
        k.set(java.util.Calendar.HOUR_OF_DAY, 0);
        k.set(java.util.Calendar.MINUTE, 0);
        k.set(java.util.Calendar.SECOND, 0);
        k.set(java.util.Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }

    private static void post(Context c, NotificationManager nm, PendingIntent open, String key, String icon,
                             String title, String text) {
        Notification n = new Notification.Builder(c, SkyNotifier.CH_EVENTS)
                .setSmallIcon(Icon.createWithBitmap(SkyNotifier.textIcon(icon)))
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setShowWhen(true)
                .setAutoCancel(true)
                .setGroup("vedic" + key)
                .setTimeoutAfter(2 * DAY)
                .setContentIntent(open)
                .build();
        nm.notify(("vedic" + key).hashCode(), n);
    }

    /** Bold, tightly spaced letters for the status bar ("RK"). */
    static Bitmap boldIcon(String t) {
        int size = 96;
        Bitmap bm = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        p.setLetterSpacing(-0.08f);
        float ts = 84;
        Rect b = new Rect();
        do {
            p.setTextSize(ts);
            p.getTextBounds(t, 0, t.length(), b);
            ts -= 4;
        } while ((b.width() > 92 || b.height() > 80) && ts > 20);
        cv.drawText(t, size / 2f, size / 2f - b.exactCenterY(), p);
        return bm;
    }

    /** The quiet ongoing icon. Returns when it next changes (0 = never). */
    private static long status(Context c, NotificationManager nm, Settings s, VedicViews.Today t, PendingIntent open) {
        Vedic.Panchang p = t.p;
        if (!s.vedicStatus || (p.hour == null && !(s.statusTara && p.tara > 0))) {
            nm.cancel(SkyNotifier.ID_HOUR);
            return 0;
        }
        long now = t.now;
        boolean rk = VedicViews.inRahu(t);
        Bitmap icon;
        String title;
        long until;
        if (rk) {
            icon = boldIcon("RK");
            title = "Rahu Kaal";
            until = p.rahu[1];
        } else if (s.statusTara && p.tara > 0) {
            icon = boldIcon(String.valueOf(p.tara));
            title = Vedic.TARAS[p.tara - 1] + " tara (" + p.tara + " of 9)" + (Vedic.taraBad(p.tara) ? ", weak" : "");
            until = p.nakEnd;
        } else {
            icon = SkyNotifier.textIcon(Ephemeris.GLYPHS[p.hour.ruler]);
            title = Ephemeris.GLYPHS[p.hour.ruler] + " " + Ephemeris.NAMES[p.hour.ruler] + " Hora";
            until = p.hour.end;
        }
        String line = (until > 0 ? "Until " + VedicViews.clock(c, until) + " · " : "") + Vedic.tithiName(p.tithi)
                + " · " + Ephemeris.NAKSHATRAS[p.nak] + " " + Vedic.glyph(Vedic.nakshatraLord(p.nak));
        Notification n = new Notification.Builder(c, SkyNotifier.CH_NOW)
                .setSmallIcon(Icon.createWithBitmap(icon))
                .setContentTitle(title)
                .setContentText(line)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setGroup("skyhour")
                .setTimeoutAfter(until > now ? until - now + 5 * MIN : HOUR)
                .setContentIntent(open)
                .build();
        nm.notify(SkyNotifier.ID_HOUR, n);
        long next = until > now ? until : 0;
        if (p.rahu != null && p.rahu[0] > now) next = next == 0 ? p.rahu[0] : Math.min(next, p.rahu[0]);
        return next;
    }
}
