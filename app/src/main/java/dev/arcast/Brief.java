package dev.arcast;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Brief-first detail screens: a bottom sheet or a full page, cards, chips, and folds that open the
 * "why" only when tapped (one at a time). With "Detailed explanations" on, every fold starts open.
 */
final class Brief {
    private Brief() {}

    static final int PAGE = Color.rgb(0x10, 0x0D, 0x26);
    static final int SURFACE = Color.rgb(0x22, 0x1D, 0x48);
    static final int TEXT = Color.WHITE;
    static final int DIM = Color.argb(0xB8, 0xFF, 0xFF, 0xFF);
    static final int FAINT = Color.argb(0x80, 0xFF, 0xFF, 0xFF);
    static final int LILAC = Color.rgb(0xC3, 0xA2, 0xF2);

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView text(Context c, CharSequence t, float sp, int color, boolean bold) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    /** Small caps label above a row ("TITHI"). */
    static TextView label(Context c, String t) {
        TextView v = text(c, t.toUpperCase(java.util.Locale.ROOT), 10, DIM, true);
        v.setLetterSpacing(0.08f);
        return v;
    }

    static GradientDrawable rounded(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    /** A rounded card for one row. */
    static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rounded(SURFACE, dp(c, 14)));
        l.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(c, 8);
        l.setLayoutParams(lp);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout.LayoutParams weight1() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** Opens one fold at a time, unless every fold is meant to stay open. */
    static final class Accordion {
        final boolean allOpen;
        private final List<Runnable> closers = new ArrayList<>();

        Accordion(boolean allOpen) { this.allOpen = allOpen; }

        /** Tapping header opens body (closing the others) or closes it; arrow shows which. */
        void add(View header, TextView arrow, View body, String closedArrow, String openArrow) {
            Runnable close = () -> {
                body.setVisibility(View.GONE);
                if (arrow != null) arrow.setText(closedArrow);
            };
            closers.add(close);
            body.setVisibility(allOpen ? View.VISIBLE : View.GONE);
            if (arrow != null) arrow.setText(allOpen ? openArrow : closedArrow);
            header.setOnClickListener(x -> {
                boolean open = body.getVisibility() != View.VISIBLE;
                if (open && !allOpen) for (Runnable r : closers) if (r != close) r.run();
                body.setVisibility(open ? View.VISIBLE : View.GONE);
                if (arrow != null) arrow.setText(open ? openArrow : closedArrow);
            });
        }
    }

    /** "▸ Details" with a hint on the right; opens body under it. */
    static LinearLayout fold(Context c, Accordion acc, String title, String hint, CharSequence body) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row(c);
        head.setPadding(0, dp(c, 10), 0, dp(c, 6));
        TextView t = text(c, "▸ " + title, 14, LILAC, true);
        head.addView(t, weight1());
        if (hint != null) head.addView(text(c, hint, 11, DIM, false));
        box.addView(head);
        TextView b = text(c, body, 14, DIM, false);
        b.setLineSpacing(dp(c, 3), 1f);
        b.setPadding(0, 0, 0, dp(c, 6));
        box.addView(b);
        acc.add(head, t, b, "▸ " + title, "▾ " + title);
        return box;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Color.argb(0x40, 0xFF, 0xFF, 0xFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        lp.topMargin = dp(c, 10);
        lp.bottomMargin = dp(c, 2);
        v.setLayoutParams(lp);
        return v;
    }

    /** A bottom sheet with a grab handle; content scrolls when tall. */
    static Dialog sheet(Activity a, View content) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(SURFACE);
        float r = dp(a, 22);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        outer.setBackground(bg);
        outer.setPadding(dp(a, 22), dp(a, 8), dp(a, 22), dp(a, 18));
        View handle = new View(a);
        handle.setBackground(rounded(Color.argb(0x60, 0xFF, 0xFF, 0xFF), dp(a, 2)));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(a, 36), dp(a, 4));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = dp(a, 14);
        outer.addView(handle, hp);
        ScrollView sv = new ScrollView(a);
        sv.addView(content);
        outer.addView(sv);
        d.setContentView(outer);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        d.setCanceledOnTouchOutside(true);
        d.show();
        return d;
    }

    /** A full page with "← title" and a small line under it. */
    static Dialog page(Activity a, String title, String sub, View content) {
        Dialog d = new Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar);
        LinearLayout outer = new LinearLayout(a);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(PAGE);
        outer.setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 8));
        TextView back = text(a, "←  " + title, 18, TEXT, true);
        back.setPadding(0, dp(a, 6), 0, dp(a, 2));
        back.setOnClickListener(x -> d.dismiss());
        back.setContentDescription("Back");
        outer.addView(back);
        if (sub != null) {
            TextView s = text(a, sub, 12, DIM, false);
            s.setPadding(0, 0, 0, dp(a, 10));
            outer.addView(s);
        }
        ScrollView sv = new ScrollView(a);
        sv.addView(content);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        d.setContentView(outer);
        d.show();
        return d;
    }
}
