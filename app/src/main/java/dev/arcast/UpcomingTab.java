package dev.arcast;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Upcoming tab: the next 60 days of sky events and your transits. */
final class UpcomingTab extends Ui {
    private LinearLayout upcomingList;
    private TextView[] upcomingSeg;
    private int upcomingFilter = 0;      // 0 all, 1 sky, 2 your transits
    private List<Sky.Event> upcoming;
    private long upcomingAt;

    /** Forget the cached timeline (settings changed). */
    void invalidate() { upcoming = null; }

    UpcomingTab(MainActivity a, Settings s) { super(a, s); }

    View build() {
        ScrollView scroll = new ScrollView(a);
        LinearLayout root = column();
        root.setPadding(dp(20), dp(4), dp(20), dp(20));
        scroll.addView(root);
        upcomingSeg = segmented3(root, new String[]{"All", "Sky", "My transits"}, which -> {
            upcomingFilter = which;
            styleSegments(upcomingSeg, which);
            showUpcoming();
        });
        TextView hint = text("Next 60 days. Slow planets show when a transit comes into orb, goes exact and "
                + "leaves orb; the Sun to Mars show only the exact day.", 12);
        hint.setAlpha(0.6f);
        hint.setPadding(0, dp(6), 0, dp(4));
        root.addView(hint);
        upcomingList = column();
        root.addView(upcomingList);
        return scroll;
    }

    /** Works out the next 60 days in the background (it takes a moment), then shows them. */
    void load(boolean force) {
        if (upcomingList == null) return;
        styleSegments(upcomingSeg, upcomingFilter);
        long now = System.currentTimeMillis();
        if (!force && upcoming != null && now - upcomingAt < 15 * 60_000L) { showUpcoming(); return; }
        upcomingList.removeAllViews();
        TextView wait = text("Working out the next 60 days…", 14);
        wait.setAlpha(0.7f);
        upcomingList.addView(wait);
        final Settings snap = Settings.load(a);
        new Thread(() -> {
            List<Sky.Event> list = Sky.upcoming(snap, now - 6 * 3_600_000L, now + 60L * 86_400_000L);
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed()) return;
                upcoming = list;
                upcomingAt = now;
                showUpcoming();
            });
        }).start();
    }

    private void showUpcoming() {
        if (upcoming == null) return;
        upcomingList.removeAllViews();
        java.text.DateFormat day = new java.text.SimpleDateFormat("EEE d MMM", Locale.getDefault());
        java.text.DateFormat tm = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT);
        String lastDay = "";
        long now = System.currentTimeMillis();
        int shown = 0;
        for (Sky.Event e : upcoming) {
            if (upcomingFilter == 1 && !e.isSky()) continue;
            if (upcomingFilter == 2 && e.isSky()) continue;
            String d = day.format(new java.util.Date(e.time));
            if (!d.equals(lastDay)) {
                TextView h = section(upcomingList, d);
                if (lastDay.isEmpty()) h.setPadding(0, dp(8), 0, dp(6));
                lastDay = d;
            }
            LinearLayout r = row();
            r.setPadding(0, dp(4), 0, dp(6));
            r.setGravity(Gravity.TOP);
            TextView t = text(tm.format(new java.util.Date(e.time)), 13);
            t.setAlpha(e.time < now ? 0.4f : 0.7f);
            t.setTypeface(Typeface.MONOSPACE);
            r.addView(t, new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = column();
            TextView sym = text(e.symbols(), 16);
            col.addView(sym);
            TextView words = text(e.text(), 13);
            words.setAlpha(0.7f);
            col.addView(words);
            r.addView(col, weight1());
            if (e.type == Sky.STATION_R || e.type == Sky.STATION_D || e.type == Sky.SOLAR_ECLIPSE
                    || e.type == Sky.LUNAR_ECLIPSE || e.touches >= 0) sym.setTextColor(ACCENT);
            upcomingList.addView(r);
            shown++;
        }
        if (shown == 0) {
            TextView t = text(upcomingFilter == 2 && !s.hasBirth()
                    ? "Set your birth date in Settings to see your transits."
                    : "Nothing in the next 60 days.", 14);
            t.setAlpha(0.7f);
            upcomingList.addView(t);
        }
    }
}
