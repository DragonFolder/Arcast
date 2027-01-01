package dev.arcast;

import android.app.ActionBar;
import android.app.Dialog;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The system switch: a badge and "Western ▾" in the top bar (in place of the app name) that opens
 * a sheet to pick the system the app shows. Widgets keep their own system.
 */
final class SystemSwitch {
    private SystemSwitch() {}

    /** Placeholder badge colors: Western gold, Vedic orange, Human Design green, BaZi blue. */
    static final int[] COLORS = {0xFFF0C66A, 0xFFF29A4A, 0xFF7FD69A, 0xFF7FB2F0, 0xFFF2D27A, 0xFFE8A0D8, 0xFF9AD8E8};
    static final String[] LINES = {
            "Tropical zodiac, planets aspecting your chart",
            "Sidereal (Lahiri), houses from your Moon and Lagna, Panchang",
            "Gates and channels, your Type, today's transits",
            "Four pillars, Ten Gods, Tong Shu day officers",
            "Personal day, month and year from your birth date",
            "Shadow, gift and siddhi of today's keys, your profile",
            "Today's arcana against your matrix of 22 arcana"};

    /** True for the systems the app can show now (Human Design once its setup was confirmed). */
    static boolean ready(Settings s, int system) {
        return system == Settings.SYSTEM_WESTERN || system == Settings.SYSTEM_VEDIC
                || (system == Settings.SYSTEM_HD && s.hdSetUp)
                || (system == Settings.SYSTEM_BAZI && s.baziSetUp)
                || (system == Settings.SYSTEM_NUM && s.hasBirth())
                || (system == Settings.SYSTEM_GK && s.hasBirth())
                || (system == Settings.SYSTEM_DM && s.hasBirth());
    }

    /** True for the systems that have a setup to run. */
    static boolean canSetUp(int system) { return system == Settings.SYSTEM_HD || system == Settings.SYSTEM_BAZI; }

    /**
     * A placeholder badge: a rounded square with a tinted fill and a colored outline, holding a
     * shape (Western circle with a dot, Vedic triangle, Human Design hexagon, BaZi square).
     */
    static final class Badge extends Drawable {
        private final int system;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);

        Badge(int system) {
            this.system = system;
            int c = COLORS[system];
            fill.setColor(Color.argb(0x33, Color.red(c), Color.green(c), Color.blue(c)));
            line.setColor(c);
            line.setStyle(Paint.Style.STROKE);
        }

        @Override public void draw(Canvas k) {
            android.graphics.Rect b = getBounds();
            float w = b.width(), h = b.height(), s = Math.min(w, h);
            float x0 = b.left + (w - s) / 2f, y0 = b.top + (h - s) / 2f;
            float stroke = Math.max(1.5f, s * 0.06f);
            line.setStrokeWidth(stroke);
            RectF box = new RectF(x0 + stroke / 2, y0 + stroke / 2, x0 + s - stroke / 2, y0 + s - stroke / 2);
            float r = s * 0.24f;
            k.drawRoundRect(box, r, r, fill);
            k.drawRoundRect(box, r, r, line);
            float cx = x0 + s / 2f, cy = y0 + s / 2f, m = s * 0.26f;
            line.setStrokeWidth(Math.max(1.5f, s * 0.07f));
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(line.getColor());
            switch (system) {
                case Settings.SYSTEM_WESTERN:
                    k.drawCircle(cx, cy, m, line);
                    k.drawCircle(cx, cy, s * 0.07f, dot);
                    break;
                case Settings.SYSTEM_VEDIC: {
                    Path p = new Path();
                    p.moveTo(cx, cy - m);
                    p.lineTo(cx + m * 1.05f, cy + m * 0.8f);
                    p.lineTo(cx - m * 1.05f, cy + m * 0.8f);
                    p.close();
                    k.drawPath(p, line);
                    break;
                }
                case Settings.SYSTEM_HD: {
                    Path p = new Path();
                    for (int i = 0; i < 6; i++) {
                        double a = Math.toRadians(60 * i - 90);
                        float px = cx + (float) (m * Math.cos(a)), py = cy + (float) (m * Math.sin(a));
                        if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
                    }
                    p.close();
                    k.drawPath(p, line);
                    break;
                }
                case Settings.SYSTEM_NUM: {   // a "#" for numbers
                    float q = m * 0.4f;
                    k.drawLine(cx - q, cy - m, cx - q, cy + m, line);
                    k.drawLine(cx + q, cy - m, cx + q, cy + m, line);
                    k.drawLine(cx - m, cy - q, cx + m, cy - q, line);
                    k.drawLine(cx - m, cy + q, cx + m, cy + q, line);
                    break;
                }
                case Settings.SYSTEM_DM: {   // the matrix: a diamond inside a square
                    k.drawRect(cx - m * 0.7f, cy - m * 0.7f, cx + m * 0.7f, cy + m * 0.7f, line);
                    Path p = new Path();
                    p.moveTo(cx, cy - m);
                    p.lineTo(cx + m, cy);
                    p.lineTo(cx, cy + m);
                    p.lineTo(cx - m, cy);
                    p.close();
                    k.drawPath(p, line);
                    break;
                }
                case Settings.SYSTEM_GK: {   // a diamond
                    Path p = new Path();
                    p.moveTo(cx, cy - m);
                    p.lineTo(cx + m, cy);
                    p.lineTo(cx, cy + m);
                    p.lineTo(cx - m, cy);
                    p.close();
                    k.drawPath(p, line);
                    break;
                }
                default:
                    k.drawRect(cx - m * 0.8f, cy - m * 0.8f, cx + m * 0.8f, cy + m * 0.8f, line);
            }
        }

        @Override public void setAlpha(int alpha) { fill.setAlpha(alpha); line.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { line.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static int dp(MainActivity a, float v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    private static ImageView badge(MainActivity a, int system, int sizeDp) {
        ImageView v = new ImageView(a);
        v.setImageDrawable(new Badge(system));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(a, sizeDp), dp(a, sizeDp)));
        return v;
    }

    /** The chip in the top bar: badge plus "Western ▾". Returns the chip so it can be redrawn. */
    static View installChip(MainActivity a, int system, Runnable onTap) {
        ActionBar bar = a.getActionBar();
        LinearLayout chip = chip(a, system);
        chip.setOnClickListener(v -> onTap.run());
        if (bar != null) {
            bar.setDisplayShowTitleEnabled(false);
            bar.setDisplayShowCustomEnabled(true);
            bar.setCustomView(chip, new ActionBar.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.CENTER_VERTICAL));
        }
        return chip;
    }

    static LinearLayout chip(MainActivity a, int system) {
        LinearLayout chip = new LinearLayout(a);
        chip.setOrientation(LinearLayout.HORIZONTAL);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(a, 4), dp(a, 6), dp(a, 10), dp(a, 6));
        TypedValue tv = new TypedValue();
        if (a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) {
            chip.setBackgroundResource(tv.resourceId);
        }
        fillChip(a, chip, system);
        return chip;
    }

    static void fillChip(MainActivity a, LinearLayout chip, int system) {
        chip.removeAllViews();
        chip.addView(badge(a, system, 26));
        TextView name = new TextView(a);
        name.setText(Settings.SYSTEM_NAMES[system] + " ▾");
        name.setTextSize(19);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setPadding(dp(a, 10), 0, 0, 0);
        chip.addView(name);
        chip.setContentDescription("System: " + Settings.SYSTEM_NAMES[system] + ". Tap to choose a system.");
    }

    /** The sheet: "Choose a system", one row each, with ✓, Switch or Set up. */
    static void showSheet(MainActivity a, int active, java.util.function.IntConsumer onSwitch) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(a, 20), dp(a, 10), dp(a, 20), dp(a, 20));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF221C40);
        float r = dp(a, 22);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);

        View handle = new View(a);
        GradientDrawable hb = new GradientDrawable();
        hb.setColor(0x55FFFFFF);
        hb.setCornerRadius(dp(a, 3));
        handle.setBackground(hb);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(a, 40), dp(a, 5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        hlp.bottomMargin = dp(a, 14);
        root.addView(handle, hlp);

        TextView title = new TextView(a);
        title.setText("Choose a system");
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.WHITE);
        root.addView(title);
        TextView sub = new TextView(a);
        sub.setText("Widgets keep their own system");
        sub.setTextSize(14);
        sub.setTextColor(0xB8FFFFFF);
        sub.setPadding(0, dp(a, 2), 0, dp(a, 12));
        root.addView(sub);

        for (int sys = 0; sys < Settings.SYSTEM_NAMES.length; sys++) {
            final int which = sys;
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
            if (sys == active) {
                GradientDrawable hi = new GradientDrawable();
                hi.setColor(0x339C6ADE);
                hi.setCornerRadius(dp(a, 14));
                row.setBackground(hi);
            }
            row.addView(badge(a, sys, 34));
            LinearLayout words = new LinearLayout(a);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(a, 14), 0, dp(a, 8), 0);
            TextView n = new TextView(a);
            n.setText(Settings.SYSTEM_NAMES[sys]);
            n.setTextSize(17);
            n.setTypeface(Typeface.DEFAULT_BOLD);
            n.setTextColor(Color.WHITE);
            words.addView(n);
            TextView l = new TextView(a);
            l.setText(LINES[sys]);
            l.setTextSize(13);
            l.setTextColor(0xB8FFFFFF);
            words.addView(l);
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView end = new TextView(a);
            end.setTextSize(15);
            end.setTypeface(Typeface.DEFAULT_BOLD);
            end.setGravity(Gravity.CENTER);
            if (sys == active) {
                end.setText("✓");
                end.setTextSize(20);
                end.setTextColor(0xFFC3A2F2);
                end.setContentDescription("Active");
                row.setOnClickListener(v -> d.dismiss());
            } else if (ready(a.s, sys)) {
                end.setText("Switch");
                end.setTextColor(0xFFC3A2F2);
                end.setPadding(dp(a, 8), dp(a, 6), dp(a, 4), dp(a, 6));
                View.OnClickListener go = v -> { d.dismiss(); onSwitch.accept(which); };
                row.setOnClickListener(go);
                end.setOnClickListener(go);
            } else {
                end.setText("Set up");
                end.setTextColor(0xFFC3A2F2);
                GradientDrawable ob = new GradientDrawable();
                ob.setStroke(dp(a, 1.5f), 0xFFC3A2F2);
                ob.setCornerRadius(dp(a, 16));
                end.setBackground(ob);
                end.setPadding(dp(a, 14), dp(a, 6), dp(a, 14), dp(a, 6));
                View.OnClickListener soon = canSetUp(which)
                        ? v -> {
                            d.dismiss();
                            if (which == Settings.SYSTEM_BAZI) BaziViews.setup(a, () -> onSwitch.accept(which));
                            else HdViews.setup(a, () -> onSwitch.accept(which));
                        }
                        : which == Settings.SYSTEM_GK || which == Settings.SYSTEM_NUM || which == Settings.SYSTEM_DM
                        ? v -> Toast.makeText(a, "Add your birth date in Settings first.", Toast.LENGTH_SHORT).show()
                        : v -> Toast.makeText(a, Settings.SYSTEM_NAMES[which]
                        + " is coming in a later update.", Toast.LENGTH_SHORT).show();
                row.setOnClickListener(soon);
                end.setOnClickListener(soon);
            }
            row.addView(end);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(a, 4);
            root.addView(row, rlp);
        }

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        d.setCanceledOnTouchOutside(true);
        d.show();
    }
}
