package dev.arcast;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a row of glyphs with small marks stacked on each one: a letter below at the right ("t"
 * transiting, "n" natal) and ℞ above at the right when retrograde. Widgets can't stack text like
 * that, so the row is drawn as a picture.
 */
final class GlyphArt {
    private GlyphArt() {}

    static final class Item {
        final String text;
        final int color;
        String below, above;
        int belowColor, aboveColor;
        float scale = 1f;

        Item(String text, int color) { this.text = text; this.color = color; }

        Item below(String t, int c) { below = t; belowColor = c; return this; }

        Item above(String t, int c) { above = t; aboveColor = c; return this; }

        Item scale(float f) { scale = f; return this; }
    }

    static List<Item> items() { return new ArrayList<>(); }

    /**
     * The row at a text size in sp; gap is the space between items, as a share of the text size.
     * The picture is as tall as the glyphs plus their marks, and as wide as the row.
     */
    static Bitmap draw(Context c, List<Item> items, float sizeSp, float gap) {
        float density = c.getResources().getDisplayMetrics().scaledDensity;
        float size = sizeSp * density;
        Paint main = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint tag = new Paint(Paint.ANTI_ALIAS_FLAG);
        tag.setTypeface(Typeface.DEFAULT_BOLD);
        float tagSize = size * 0.36f;
        tag.setTextSize(tagSize);
        Paint.FontMetrics fm;
        main.setTextSize(size);
        fm = main.getFontMetrics();
        float top = tagSize * 0.55f;                     // room for ℞ above
        float baseline = top - fm.ascent * 0.92f;
        float height = baseline + Math.max(fm.descent, tagSize * 0.75f) + 2;
        float[] widths = new float[items.size()];
        float total = 0;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            main.setTextSize(size * it.scale);
            float w = main.measureText(it.text);
            float marks = 0;
            if (it.below != null) marks = Math.max(marks, tag.measureText(it.below));
            if (it.above != null) marks = Math.max(marks, tag.measureText(it.above));
            widths[i] = w + (marks > 0 ? marks + size * 0.04f : 0);
            total += widths[i] + (i > 0 ? size * gap : 0);
        }
        Bitmap b = Bitmap.createBitmap(Math.max(1, (int) Math.ceil(total) + 2), Math.max(1, (int) Math.ceil(height)),
                Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        float x = 1;
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            main.setTextSize(size * it.scale);
            main.setColor(it.color);
            float w = main.measureText(it.text);
            float y = baseline - (1 - it.scale) * size * 0.3f;
            k.drawText(it.text, x, y, main);
            float mx = x + w + size * 0.04f;
            if (it.above != null) {
                tag.setColor(it.aboveColor);
                k.drawText(it.above, mx, top + tagSize * 0.35f, tag);
            }
            if (it.below != null) {
                tag.setColor(it.belowColor);
                k.drawText(it.below, mx, baseline + tagSize * 0.25f, tag);
            }
            x += widths[i] + size * gap;
        }
        return b;
    }
}
