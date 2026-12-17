package dev.arcast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Human Design Upcoming calendar's bars: over a stretch of time, which channels the sky
 * completes (with your gates or on its own) and which of your open centers it defines, each as a
 * bar from when it starts to when it ends. The Moon is left out: it changes gate about every
 * 10 hours, so its channels would fill every day. Pure Java, so it can be tested off the phone.
 */
final class HdCalendar {
    private HdCalendar() {}

    static final int CHANNEL = 0, CENTER = 1;
    private static final long MIN = 60_000L;

    /** One bar: a channel (index into CHANNELS) or a center (index into CENTERS), from start to end. */
    static final class Bar {
        int kind, index;
        boolean personal;         // a channel that uses one of your gates
        long start, end;
        boolean openStart, openEnd;   // still on at the edges of the stretch looked at
    }

    /** A day the Sun moves into a new gate (the theme changes). */
    static final class SunGate {
        long time;
        int gate;
    }

    static final class Result {
        final List<Bar> bars = new ArrayList<>();
        final List<SunGate> sun = new ArrayList<>();
    }

    /** Every body but the Moon. */
    static final int[] BODIES = {HumanDesign.SUN, HumanDesign.EARTH, HumanDesign.NNODE, HumanDesign.SNODE,
            HumanDesign.MERCURY, HumanDesign.VENUS, HumanDesign.MARS, HumanDesign.JUPITER, HumanDesign.SATURN,
            HumanDesign.URANUS, HumanDesign.NEPTUNE, HumanDesign.PLUTO};

    /** The bars from `from` to `to`. natal may be null: then only the sky's own channels show. */
    static Result compute(HumanDesign.Chart natal, long from, long to) {
        Result out = new Result();
        // every moment a body (not the Moon) changes gate, between from and to
        List<Long> cuts = new ArrayList<>();
        cuts.add(from);
        for (int body : BODIES) {
            long t = from;
            int g = HumanDesign.gate(HumanDesign.longitude(body, t));
            for (int guard = 0; guard < 200; guard++) {
                long end = HumanDesign.gateEnd(body, t, g);
                if (end <= 0 || end >= to) break;
                cuts.add(end);
                t = end + MIN;
                g = HumanDesign.gate(HumanDesign.longitude(body, t));
                if (body == HumanDesign.SUN) {
                    SunGate s = new SunGate();
                    s.time = end;
                    s.gate = g;
                    out.sun.add(s);
                }
            }
        }
        Collections.sort(cuts);

        int nCh = HumanDesign.CHANNELS.length;
        Bar[] openCh = new Bar[nCh];
        Bar[] openCe = new Bar[9];
        boolean[] natalCenters = natal == null ? new boolean[9] : natal.centers;
        long last = Long.MIN_VALUE;
        for (int i = 0; i < cuts.size(); i++) {
            long a = cuts.get(i);
            if (a == last) continue;      // two bodies changing at the same moment (Sun and Earth)
            last = a;
            long b = i + 1 < cuts.size() ? cuts.get(i + 1) : to;
            if (b <= a) continue;
            long probe = Math.min(a + MIN, a + (b - a) / 2);
            boolean[] sky = new boolean[65];
            for (int body : BODIES) sky[HumanDesign.gate(HumanDesign.longitude(body, probe))] = true;
            boolean[] all = sky.clone();
            if (natal != null) for (int g = 1; g <= 64; g++) all[g] |= natal.gates[g];

            boolean[] chOn = new boolean[nCh];
            boolean[] personal = new boolean[nCh];
            for (int ch = 0; ch < nCh; ch++) {
                if (natal != null && natal.channels[ch]) continue;    // yours already
                int ga = HumanDesign.CHANNELS[ch][0], gb = HumanDesign.CHANNELS[ch][1];
                if (!all[ga] || !all[gb]) continue;
                chOn[ch] = true;
                personal[ch] = natal != null && (natal.gates[ga] || natal.gates[gb]);
            }
            boolean[] ceOn = HumanDesign.centers(HumanDesign.channels(all));
            for (int c = 0; c < 9; c++) ceOn[c] &= !natalCenters[c];

            for (int ch = 0; ch < nCh; ch++) {
                openCh[ch] = step(out, openCh[ch], chOn[ch], CHANNEL, ch, personal[ch], a, from);
            }
            for (int c = 0; c < 9; c++) openCe[c] = step(out, openCe[c], ceOn[c], CENTER, c, false, a, from);
        }
        for (Bar x : openCh) if (x != null) { x.end = to; x.openEnd = true; }
        for (Bar x : openCe) if (x != null) { x.end = to; x.openEnd = true; }
        Collections.sort(out.bars, (x, y) -> Long.compare(x.start, y.start));
        return out;
    }

    /** Starts, keeps or ends one bar at time t. Returns the bar still running, or null. */
    private static Bar step(Result out, Bar running, boolean on, int kind, int index, boolean personal, long t, long from) {
        if (on && running != null && running.personal == personal) return running;
        if (running != null) running.end = t;
        if (!on) return null;
        Bar x = new Bar();
        x.kind = kind;
        x.index = index;
        x.personal = personal;
        x.start = t;
        x.openStart = t == from;
        out.bars.add(x);
        return x;
    }

    /** "59–6" for a channel, the center's name for a center. */
    static String shortLabel(Bar x) {
        if (x.kind == CENTER) return HumanDesign.CENTERS[x.index];
        return HumanDesign.CHANNELS[x.index][0] + "–" + HumanDesign.CHANNELS[x.index][1];
    }

    /** "Mating 59–6" for a channel, the center's name for a center. */
    static String longLabel(Bar x) {
        if (x.kind == CENTER) return HumanDesign.CENTERS[x.index];
        return HumanDesign.CHANNEL_NAMES[x.index] + " " + shortLabel(x);
    }
}
