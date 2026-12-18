package dev.arcast;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.List;
import java.util.Locale;

/**
 * Turns a local birth time into UTC with the time zone's rules for that date: historical offsets
 * and daylight saving (from the tz database), clock changes that skip or repeat an hour, and local
 * mean time before the zone had standard time (worked out from the birthplace's longitude, since
 * the database's own local mean time is for the zone's main city, not the birthplace).
 */
public final class BirthZone {
    public static final int OK = 0, GAP = 1, OVERLAP = 2, LMT = 3;

    public static final class Result {
        public long utc;
        public int kind;
        public int offsetSec;
        public boolean dst;
        /** For a GAP: the clock time it was read as. */
        public LocalDateTime shiftedTo;
        public double lmtLongitude = Double.NaN;
    }

    private BirthZone() {}

    public static Result resolve(int year, int month, int day, int hour, int minute, String zoneId, double lonEast) {
        LocalDateTime ldt = LocalDateTime.of(year, month, day, hour, minute);
        ZoneId zone = ZoneId.of(zoneId);
        ZoneRules rules = zone.getRules();
        Result r = new Result();
        if (!(zone instanceof ZoneOffset)) {
            List<ZoneOffsetTransition> tr = rules.getTransitions();
            // Local mean time: before the zone's first transition, or while its offset still has
            // seconds in it (a city's mean time, like Manila's +08:03:52 before 1899)
            ZoneOffset here = ldt.atZone(zone).getOffset();
            boolean lmt = !tr.isEmpty() && ldt.isBefore(tr.get(0).getDateTimeBefore())
                    || here.getTotalSeconds() % 60 != 0;
            if (lmt) {
                r.kind = LMT;
                if (!Double.isNaN(lonEast)) {
                    r.lmtLongitude = lonEast;
                    r.offsetSec = (int) Math.round(lonEast * 240.0);
                } else {
                    r.offsetSec = here.getTotalSeconds();
                }
                r.utc = ldt.toInstant(ZoneOffset.ofTotalSeconds(r.offsetSec)).toEpochMilli();
                return r;
            }
        }
        List<ZoneOffset> valid = rules.getValidOffsets(ldt);
        ZonedDateTime z = ldt.atZone(zone);   // a gap moves later by its length; an overlap takes the earlier offset
        if (valid.isEmpty()) {
            r.kind = GAP;
            r.shiftedTo = z.toLocalDateTime();
        } else if (valid.size() > 1) {
            r.kind = OVERLAP;
        }
        Instant i = z.toInstant();
        r.utc = i.toEpochMilli();
        r.offsetSec = z.getOffset().getTotalSeconds();
        r.dst = rules.isDaylightSavings(i);
        return r;
    }

    /** "UTC+08:00", "UTC−04:00", "UTC+00:40". */
    public static String offset(int sec) {
        int a = Math.abs(sec);
        int h = a / 3600, m = (a % 3600 + 30) / 60;
        if (m == 60) { h++; m = 0; }
        return String.format(Locale.US, "UTC%s%02d:%02d", sec < 0 ? "−" : "+", h, m);
    }

    /** One line for under the time-zone field. */
    public static String describe(Result r) {
        switch (r.kind) {
            case LMT:
                return Double.isNaN(r.lmtLongitude)
                        ? "Before standard time there: local mean time of the zone's main city (" + offset(r.offsetSec)
                        + "). Add the birthplace for its own local mean time."
                        : String.format(Locale.US, "Before standard time there: local mean time at %.1f°%s (%s).",
                        Math.abs(r.lmtLongitude), r.lmtLongitude < 0 ? "W" : "E", offset(r.offsetSec));
            case GAP:
                return String.format(Locale.US, "That time didn't exist there (clocks jumped forward), so it's read as %02d:%02d, %s.",
                        r.shiftedTo.getHour(), r.shiftedTo.getMinute(), offset(r.offsetSec));
            case OVERLAP:
                return "That time happened twice there (clocks went back). Using the first one, " + offset(r.offsetSec)
                        + (r.dst ? ", daylight saving." : ".");
            default:
                return "On that date: " + offset(r.offsetSec) + (r.dst ? ", daylight saving time." : ".");
        }
    }
}
