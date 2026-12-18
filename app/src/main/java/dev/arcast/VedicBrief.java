package dev.arcast;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * The brief-first Vedic screens: the full Panchang as a verdict and one row per limb (tap a row for
 * why), a day-times bar, and the planet sheet (one line of meaning, with Details folded away).
 */
final class VedicBrief {
    private VedicBrief() {}

    // ---------- the full Panchang ----------

    private static final int[] VARA_LORD = {Ephemeris.SUN, Ephemeris.MOON, Ephemeris.MARS, Ephemeris.MERCURY,
            Ephemeris.JUPITER, Ephemeris.VENUS, Ephemeris.SATURN};
    private static final String[] VARA_GOOD_FOR = {
            "authority, health and dealing with officials",
            "travel, home and caring for people",
            "hard effort, sport and cutting; not for gentle starts",
            "study, writing, trade and messages",
            "learning, advice, ceremonies and money matters",
            "art, love, beauty and comfort",
            "steady work and clearing old things; slow for new starts"};
    private static final String[] TARA_MEANS = {
            "your own birth star: go gently with big moves",
            "wealth and gains",
            "obstacles and losses",
            "well-being and safety",
            "things get in the way",
            "achievement: efforts pay off",
            "the hardest of the nine: avoid big starts",
            "friendly and helpful",
            "the most friendly of the nine"};

    /** The one line on top of the full Panchang. */
    static String verdict(Vedic.Panchang p) {
        boolean avoid = VedicViews.avoidDay(p);
        boolean weakMoon = (p.tara > 0 && Vedic.taraBad(p.tara)) || p.chandraHouse == 8;
        if (avoid) return "Good for finishing, not for starting new things";
        if (weakMoon) return "Fine for routine, go easy on big moves";
        return "Good for starting new things";
    }

    static void show(MainActivity a, VedicViews.Today t, Settings s) {
        String place = s.hasHere() ? s.herePlace : s.place;
        String sub = new SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(new Date(t.now))
                + (place == null || place.isEmpty() ? "" : " · " + place);
        Brief.page(a, "Full Panchang", sub, panchangBody(a, t, s));
    }

    /** The Panchang, brief first: the verdict, one row per limb, the day's times. Also the Panchang tab. */
    static LinearLayout panchangBody(Activity a, VedicViews.Today t, Settings s) {
        Vedic.Panchang p = t.p;
        boolean detailed = s.detailedExplanations;
        Brief.Accordion acc = new Brief.Accordion(detailed);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);

        LinearLayout today = Brief.card(a);
        today.addView(Brief.label(a, "Today"));
        TextView v = Brief.text(a, verdict(p), 16, Brief.TEXT, true);
        v.setPadding(0, Brief.dp(a, 2), 0, 0);
        today.addView(v);
        list.addView(today);

        int wd = p.weekday;
        String dayName = new SimpleDateFormat("EEEE", Locale.getDefault()).format(new Date(t.now));
        int lord = VARA_LORD[wd];
        boolean benefic = lord == Ephemeris.MOON || lord == Ephemeris.MERCURY || lord == Ephemeris.JUPITER
                || lord == Ephemeris.VENUS;
        list.addView(limb(a, acc, "Vara", dayName, Ephemeris.NAMES[lord] + " day",
                benefic ? VedicViews.GOOD : VedicViews.GREY, 0,
                dayName + " (" + Vedic.VARAS[wd] + ") is ruled by " + Ephemeris.NAMES[lord] + ". Good for "
                        + VARA_GOOD_FOR[wd] + ". The day counts from sunrise."));

        int k = (p.tithi - 1) % 15 + 1;
        String tChip, tWhy;
        boolean tGood = !Vedic.tithiAvoided(p.tithi);
        if (p.tithi == 30) {
            tChip = "New Moon, rest";
            tWhy = "Amavasya, the New Moon, is the darkest tithi. Good for rest and remembering; weak for launches.";
        } else if (!tGood) {
            tChip = "Rikta, clears things";
            tWhy = Vedic.tithiName(p.tithi) + " is a Rikta (“empty”) tithi. Good for ending, cleaning, cutting ties; "
                    + "weak for launches.";
        } else {
            String[] kinds = {"Nanda, joyful", "Bhadra, steady", "Jaya, wins", "", "Purna, full"};
            String[] means = {"Nanda (“joy”) tithis suit celebrations and pleasant starts.",
                    "Bhadra (“good”) tithis suit steady, lasting things like buying or building.",
                    "Jaya (“victory”) tithis suit competing and getting past obstacles.", "",
                    "Purna (“full”) tithis are complete: good for most things."};
            int kind = (k - 1) % 5;
            tChip = kinds[kind];
            tWhy = Vedic.tithiName(p.tithi) + " is the " + Ephemeris.ordinal(p.tithi) + " of 30 lunar days. "
                    + means[kind];
        }
        list.addView(limb(a, acc, "Tithi", Vedic.paksha(p.tithi) + " " + Vedic.tithiName(p.tithi), tChip,
                tGood ? VedicViews.GOOD : VedicViews.WEAK, p.tithiEnd,
                tWhy + " " + (p.tithi <= 15 ? "Shukla paksha: the Moon is waxing." : "Krishna paksha: the Moon is waning.")));

        int nLord = Vedic.nakshatraLord(p.nak);
        String nakWhy = "The Moon is in " + Ephemeris.NAKSHATRAS[p.nak] + " (pada " + p.pada + "), ruled by "
                + Vedic.name(nLord) + ".";
        String nChip = null;
        int nState = VedicViews.GOOD;
        if (p.tara > 0) {
            nChip = Vedic.TARAS[p.tara - 1] + " for you";
            nState = Vedic.taraBad(p.tara) ? VedicViews.WEAK : VedicViews.GOOD;
            nakWhy += " Counted from your birth star it's " + Vedic.TARAS[p.tara - 1] + " tara, " + TARA_MEANS[p.tara - 1]
                    + ". Chandra bala: the Moon is " + Ephemeris.ordinal(p.chandraHouse) + " from your natal Moon, "
                    + (Vedic.chandraBalaGood(p.chandraHouse) ? "good." : p.chandraHouse == 8
                    ? "Chandrashtama, take it easy." : "weak.");
        } else {
            nakWhy += " Add your birth date for your tara and Chandra bala.";
        }
        list.addView(limb(a, acc, "Nakshatra", Ephemeris.NAKSHATRAS[p.nak] + " " + Vedic.glyph(nLord), nChip, nState,
                p.nakEnd, nakWhy));

        boolean yBad = Vedic.yogaAvoided(p.yoga);
        list.addView(limb(a, acc, "Yoga", Vedic.YOGAS[p.yoga - 1], yBad ? "avoid new starts" : "supportive",
                yBad ? VedicViews.WEAK : VedicViews.GOOD, p.yogaEnd,
                "Yoga comes from the Sun and Moon added together. " + Vedic.YOGAS[p.yoga - 1]
                        + (yBad ? " is one of the yogas avoided for new starts." : " is a supportive one.")));

        boolean kBad = Vedic.karanaAvoided(p.karana);
        list.addView(limb(a, acc, "Karana", Vedic.karanaName(p.karana), kBad ? "avoid new starts" : "fine",
                kBad ? VedicViews.WEAK : VedicViews.GOOD, p.karanaEnd,
                "Karana is half a tithi. " + (kBad ? "Vishti (Bhadra) is avoided for new starts; fine for finishing."
                        : Vedic.karanaName(p.karana) + " is fine for ordinary work.")));

        list.addView(dayTimes(a, acc, t));

        if (detailed) {
            LinearLayout more = Brief.card(a);
            more.addView(Brief.label(a, "Full details"));
            TextView full = Brief.text(a, VedicViews.fullPanchang(a, t), 14, Brief.DIM, false);
            full.setLineSpacing(Brief.dp(a, 4), 1f);
            more.addView(full);
            list.addView(more);
        }

        TextView foot = Brief.text(a, p.ayanamsa + " ayanamsa · tap a row for why", 11, Brief.FAINT, false);
        foot.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        foot.setPadding(0, Brief.dp(a, 10), 0, Brief.dp(a, 16));
        list.addView(foot, new LinearLayout.LayoutParams(-1, -2));
        return list;
    }

    /** One limb: label and "till" time, the name and its chip, and the why under it (folded). */
    private static View limb(Context c, Brief.Accordion acc, String label, String name, String chip, int state,
                             long end, String why) {
        LinearLayout card = Brief.card(c);
        LinearLayout top = Brief.row(c);
        top.addView(Brief.label(c, label), Brief.weight1());
        if (end > 0) top.addView(Brief.text(c, "till " + VedicViews.clock(c, end), 11, Brief.DIM, false));
        card.addView(top);
        LinearLayout mid = Brief.row(c);
        mid.setPadding(0, Brief.dp(c, 2), 0, 0);
        mid.addView(Brief.text(c, name, 16, Brief.TEXT, true), Brief.weight1());
        if (chip != null) mid.addView(VedicViews.pill(c, chip, state));
        card.addView(mid);
        TextView whyView = Brief.text(c, "▾ Why: " + why, 13, Brief.DIM, false);
        whyView.setLineSpacing(Brief.dp(c, 3), 1f);
        whyView.setPadding(0, Brief.dp(c, 6), 0, 0);
        card.addView(whyView);
        acc.add(card, null, whyView, null, null);
        return card;
    }

    /** "Day times": sunrise to sunset with Abhijit, Rahu Kaal and now marked; tap for the times. */
    private static View dayTimes(Context c, Brief.Accordion acc, VedicViews.Today t) {
        Vedic.Panchang p = t.p;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, Brief.dp(c, 6), 0, 0);
        box.addView(Brief.label(c, "Day times"));
        if (p.hour == null || p.sunrise <= 0 || p.sunset <= p.sunrise) {
            TextView none = Brief.text(c, "Add your birthplace or where you are now (Settings → Sky timing) for "
                    + "sunrise, Rahu Kaal, Abhijit and Choghadiya.", 13, Brief.DIM, false);
            none.setPadding(0, Brief.dp(c, 4), 0, 0);
            box.addView(none);
            return box;
        }
        DayBar bar = new DayBar(c, t);
        box.addView(bar, new LinearLayout.LayoutParams(-1, Brief.dp(c, DayBar.HEIGHT_DP)));
        StringBuilder why = new StringBuilder("▾ ");
        if (p.fixedDay) {
            why.append("The Sun doesn't rise or set here today, so the day times use 6 AM to 6 PM local solar time (")
                    .append(VedicViews.clock(c, p.sunrise)).append("–").append(VedicViews.clock(c, p.sunset)).append(").");
        } else {
            why.append("Sun rises ").append(VedicViews.clock(c, p.sunrise)).append(", sets ")
                    .append(VedicViews.clock(c, p.sunset)).append(".");
        }
        if (p.rahu != null) {
            why.append("\nRahu Kaal ").append(range(c, p.rahu, p.rahuTomorrow))
                    .append(": avoid starting things then.");
        }
        if (p.abhijit != null) {
            why.append("\nAbhijit ").append(range(c, p.abhijit, p.abhijitTomorrow))
                    .append(": the midday window that's good for almost anything.");
        }
        if (p.chog >= 0) {
            why.append("\nChoghadiya now: ").append(Vedic.CHOGHADIYA[p.chog]).append(" till ")
                    .append(VedicViews.clock(c, p.chogEnd))
                    .append(Vedic.choghadiyaBad(p.chog) ? ", one to avoid." : ", a good one.");
        }
        why.append("\n").append(Ephemeris.GLYPHS[p.hour.ruler]).append(" ").append(Ephemeris.NAMES[p.hour.ruler])
                .append(" Hora till ").append(VedicViews.clock(c, p.hour.end)).append(".");
        TextView w = Brief.text(c, why, 13, Brief.DIM, false);
        w.setLineSpacing(Brief.dp(c, 3), 1f);
        box.addView(w);
        acc.add(box, null, w, null, null);
        return box;
    }

    private static String range(Context c, long[] r, boolean tomorrow) {
        return (tomorrow ? "tomorrow " : "") + VedicViews.clock(c, r[0]) + "–" + VedicViews.clock(c, r[1]);
    }

    /** The day-times bar: sunrise to sunset in 8 parts, green Abhijit, pink Rahu Kaal, a line for now. */
    static final class DayBar extends View {
        private final VedicViews.Today t;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DayBar(Context c, VedicViews.Today t) {
            super(c);
            this.t = t;
            boolean tm = tomorrow(t);
            StringBuilder d = new StringBuilder((tm ? "Tomorrow's day from " : "Day from ")
                    + VedicViews.clock(c, start(t)) + " to " + VedicViews.clock(c, end(t)));
            if (t.p.rahu != null && t.p.rahuTomorrow == tm) d.append(", Rahu Kaal ").append(range(c, t.p.rahu, false));
            if (t.p.abhijit != null && t.p.abhijitTomorrow == tm) d.append(", Abhijit ").append(range(c, t.p.abhijit, false));
            setContentDescription(d);
        }

        static final int HEIGHT_DP = 116;
        private static final int GREEN = Color.rgb(0x8F, 0xE0, 0xB0), PINK = Color.rgb(0xF2, 0x96, 0xAA);

        /**
         * The day from sunrise to sunset in its 8 equal parts, with hour ticks below. Abhijit is a
         * green block with its name and times above the bar; Rahu Kaal fills its part in pink with
         * its name and times below, so the two never overlap. A white line marks now in daylight.
         */
        @Override protected void onDraw(Canvas k) {
            Vedic.Panchang p = t.p;
            float w = getWidth(), dp = getResources().getDisplayMetrics().density;
            float sp = getResources().getDisplayMetrics().scaledDensity;
            Context c = getContext();
            // After sunset the day is over, so the bar shows tomorrow's day with tomorrow's windows
            boolean tm = tomorrow(t);
            long a = start(t), b = end(t);
            if (b <= a) return;
            float top = 34 * dp, h = 14 * dp, bottom = top + h, r = 4 * dp;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.rgb(0x3A, 0x33, 0x6E));
            k.drawRoundRect(new RectF(0, top, w, bottom), r, r, paint);
            boolean rahu = p.rahu != null && p.rahuTomorrow == tm;
            boolean abh = p.abhijit != null && p.abhijitTomorrow == tm;
            if (rahu) {
                paint.setColor(PINK);
                k.drawRect(x(p.rahu[0], a, b, w), top, x(p.rahu[1], a, b, w), bottom, paint);
            }
            // the 8 parts
            paint.setColor(Color.rgb(0x1E, 0x1A, 0x3A));
            for (int i = 1; i < 8; i++) {
                float xi = w * i / 8f;
                k.drawRect(xi - 0.75f * dp, top, xi + 0.75f * dp, bottom, paint);
            }
            if (abh) {
                paint.setColor(GREEN);
                k.drawRect(x(p.abhijit[0], a, b, w), top - 3 * dp, x(p.abhijit[1], a, b, w), bottom + 3 * dp, paint);
            }
            // hour ticks, with a number every 3 hours
            paint.setTextSize(10 * sp);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextAlign(Paint.Align.CENTER);
            boolean h24 = android.text.format.DateFormat.is24HourFormat(c);
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.setTimeInMillis(a);
            cal.set(java.util.Calendar.MINUTE, 0);
            cal.set(java.util.Calendar.SECOND, 0);
            cal.set(java.util.Calendar.MILLISECOND, 0);
            cal.add(java.util.Calendar.HOUR_OF_DAY, 1);
            for (int guard = 0; guard < 24 && cal.getTimeInMillis() < b; guard++, cal.add(java.util.Calendar.HOUR_OF_DAY, 1)) {
                float xh = x(cal.getTimeInMillis(), a, b, w);
                int hr = cal.get(java.util.Calendar.HOUR_OF_DAY);
                boolean labelled = hr % 3 == 0;
                paint.setColor(Brief.DIM);
                k.drawRect(xh - 0.6f * dp, bottom + 1 * dp, xh + 0.6f * dp, bottom + (labelled ? 6 : 4) * dp, paint);
                if (!labelled) continue;
                String lab = String.valueOf(h24 ? hr : (hr % 12 == 0 ? 12 : hr % 12));
                float lw = paint.measureText(lab) / 2;
                k.drawText(lab, Math.max(lw, Math.min(w - lw, xh)), bottom + 17 * dp, paint);
            }
            if (t.now > a && t.now < b) {
                float xn = x(t.now, a, b, w);
                paint.setColor(Color.WHITE);
                k.drawRect(xn - 1 * dp, top - 6 * dp, xn + 1 * dp, bottom + 6 * dp, paint);
            }
            if (abh) label(k, "Abhijit", range(c, p.abhijit, false), GREEN, p.abhijit, a, b, w, 11 * dp, 25 * dp);
            if (rahu) label(k, "Rahu Kaal", range(c, p.rahu, false), PINK, p.rahu, a, b, w, bottom + 34 * dp, bottom + 47 * dp);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextSize(11 * sp);
            paint.setColor(Brief.DIM);
            float ty = bottom + 66 * dp;
            paint.setTextAlign(Paint.Align.LEFT);
            k.drawText("☀ " + (tm ? "Tomorrow " : "") + VedicViews.clock(c, a), 0, ty, paint);
            paint.setTextAlign(Paint.Align.RIGHT);
            k.drawText(VedicViews.clock(c, b) + " ☾", w, ty, paint);
        }

        private static float x(long time, long a, long b, float w) {
            return (float) (w * Math.max(0, Math.min(b - a, time - a)) / (double) (b - a));
        }

        /** A window's name (bold, in its color) and its times under it, centered on the window. */
        private void label(Canvas k, String name, String times, int color, long[] s, long a, long b, float w,
                           float nameY, float timesY) {
            float sp = getResources().getDisplayMetrics().scaledDensity;
            float cx = (x(s[0], a, b, w) + x(s[1], a, b, w)) / 2;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            paint.setTextSize(12 * sp);
            paint.setColor(color);
            float hw = paint.measureText(name) / 2;
            k.drawText(name, Math.max(hw, Math.min(w - hw, cx)), nameY, paint);
            paint.setTypeface(android.graphics.Typeface.DEFAULT);
            paint.setTextSize(10 * sp);
            paint.setColor(Brief.DIM);
            hw = paint.measureText(times) / 2;
            k.drawText(times, Math.max(hw, Math.min(w - hw, cx)), timesY, paint);
        }

        static boolean tomorrow(VedicViews.Today t) {
            return t.now >= t.p.sunset && t.p.nextSunset > t.p.nextSunrise && t.p.nextSunrise > t.p.sunset;
        }

        static long start(VedicViews.Today t) { return tomorrow(t) ? t.p.nextSunrise : t.p.sunrise; }

        static long end(VedicViews.Today t) { return tomorrow(t) ? t.p.nextSunset : t.p.sunset; }
    }

    // ---------- the planet sheet ----------

    private static final String[] HOUSE_TOPIC = {"", "You and your health", "Money and family", "Effort and siblings",
            "Home and peace of mind", "Children, ideas and romance", "Work, health and rivals", "Deals and partners",
            "Sudden changes", "Luck, teachers and travel", "Career", "Gains and friends", "Spending, sleep and letting go"};

    /** The bold line and the plain line for a planet, by how its house reads. */
    static String[] meaning(Settings v, Vedic.Graha g) {
        boolean lagnaOnly = v.houseBasis == Settings.BASIS_LAGNA && g.lagnaHouse > 0;
        int house = lagnaOnly ? g.lagnaHouse : g.moonHouse;
        int state = lagnaOnly ? (g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK) : VedicViews.moonState(v, g);
        String topic = house >= 1 && house <= 12 ? HOUSE_TOPIC[house] : "Life";
        if (state == VedicViews.GREY) {
            return new String[]{topic + ": good, but held back.",
                    "Vedha from " + Vedic.glyph(g.block.by) + " in the " + Ephemeris.ordinal(g.block.house)
                            + " blocks its good results for now."};
        }
        boolean good = state == VedicViews.GOOD;
        String bold, plain;
        switch (g.body) {
            case Ephemeris.SATURN: bold = good ? "steady work pays off" : "slow going, needs patience";
                plain = good ? "Keep at it, results build." : "Be patient, keep promises small."; break;
            case Ephemeris.JUPITER: bold = good ? "growth, and help comes" : "hold back on big promises";
                plain = good ? "Say yes to offers and learning." : "Don't overextend."; break;
            case Ephemeris.NODE: bold = good ? "bold moves work" : "watch for hype and confusion";
                plain = good ? "Try the new thing." : "Check facts before you jump."; break;
            case Ephemeris.KETU: bold = good ? "letting go helps" : "can feel empty or far away";
                plain = good ? "Clear out what you don't need." : "Rest and don't force it."; break;
            case Ephemeris.MARS: bold = good ? "energy to push ahead" : "tempers run hot";
                plain = good ? "Use the push for hard tasks." : "Avoid arguments and rushing."; break;
            case Ephemeris.SUN: bold = good ? "a chance to be noticed" : "ego clashes";
                plain = good ? "Step forward and be seen." : "Let others lead for now."; break;
            case Ephemeris.VENUS: bold = good ? "easy and pleasant" : "overspending or mixed feelings";
                plain = good ? "Enjoy it and connect." : "Watch what you spend."; break;
            case Ephemeris.MERCURY: bold = good ? "talks and trade go well" : "double-check the details";
                plain = good ? "Send it, sign it, learn it." : "Read things twice."; break;
            default: bold = good ? "a calm, good mood" : "moods run high";
                plain = good ? "A good time for people." : "Don't decide in a mood."; break;
        }
        return new String[]{topic + ": " + bold + ".", plain};
    }

    static void planetSheet(Activity a, Settings v, Vedic.Graha g) {
        Brief.Accordion acc = new Brief.Accordion(v.detailedExplanations);
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = Brief.row(a);
        ImageView glyph = new ImageView(a);
        try {
            glyph.setImageBitmap(VedicViews.glyphArt(a, g, 22));
        } catch (RuntimeException e) {
            glyph.setImageDrawable(null);
        }
        glyph.setAdjustViewBounds(true);
        head.addView(glyph, new LinearLayout.LayoutParams(Brief.dp(a, 40), -2));
        LinearLayout names = new LinearLayout(a);
        names.setOrientation(LinearLayout.VERTICAL);
        names.addView(Brief.text(a, Vedic.name(g.body) + " in " + VedicViews.sign(g.sign), 17, Brief.TEXT, true));
        String sp = VedicViews.span(a, g);
        if (!sp.isEmpty()) names.addView(Brief.text(a, sp, 12, Brief.DIM, false));
        head.addView(names, Brief.weight1());
        col.addView(head);

        LinearLayout pills = Brief.row(a);
        pills.setPadding(0, Brief.dp(a, 12), 0, Brief.dp(a, 4));
        java.util.List<View> items = new java.util.ArrayList<>();
        if (VedicViews.showMoon(v)) {
            items.add(VedicViews.pill(a, VedicViews.moonPill(v, g) + " · " + word(VedicViews.moonState(v, g)),
                    VedicViews.moonState(v, g)));
        }
        if (VedicViews.showLagna(v, g)) {
            int st = g.lagnaGood ? VedicViews.GOOD : VedicViews.WEAK;
            items.add(VedicViews.pill(a, "L " + Ephemeris.ordinal(g.lagnaHouse) + " · " + word(st), st));
        }
        if (g.bindus >= 0 && g.body != Ephemeris.NODE && g.body != Ephemeris.KETU) {
            items.add(VedicViews.pill(a, g.bindus + "/8", VedicViews.binduGood(g.bindus) ? VedicViews.GOOD : VedicViews.WEAK));
        }
        if (g.dashaLord) items.add(VedicViews.pill(a, "dasha lord", VedicViews.GOLD));
        for (int i = 0; i < items.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (i > 0) lp.leftMargin = Brief.dp(a, 6);
            pills.addView(items.get(i), lp);
        }
        col.addView(pills);

        String[] m = meaning(v, g);
        TextView bold = Brief.text(a, m[0], 16, Brief.TEXT, true);
        bold.setPadding(0, Brief.dp(a, 10), 0, Brief.dp(a, 2));
        col.addView(bold);
        col.addView(Brief.text(a, m[1], 14, Brief.DIM, false));
        col.addView(Brief.divider(a));
        col.addView(Brief.fold(a, acc, "Details", "vedha, bindus, aspects", VedicViews.explain(a, v, g)));
        col.addView(Brief.fold(a, acc, "How to read this", null,
                "☽ is the house counted from your natal Moon, L from your Lagna. Green is a good house for this "
                        + "planet, pink a weak one, grey means vedha holds the good back. x/8 is its bindus in this "
                        + "sign: 4 or more gives support. Slow planets (Saturn, Jupiter, Rahu and Ketu) matter most."));
        Brief.sheet(a, col);
    }

    private static String word(int state) {
        return state == VedicViews.GOOD ? "good" : state == VedicViews.GREY ? "held back" : "weak";
    }
}
