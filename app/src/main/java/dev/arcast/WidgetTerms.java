package dev.arcast;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.UnderlineSpan;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

/**
 * The widgets' side of Plain (0.51): the advice line, terms written plainly or as they are, and a
 * tap on a term's row opening its two-line explainer in the app. A widget can't tell which word
 * was tapped, so each row (or pill) that holds a term opens that term's card; the rest of the
 * widget opens the app as before. Terms with a card are underlined (widgets can't draw dotted lines).
 */
final class WidgetTerms {
    private WidgetTerms() {}

    /** Extra on the app's intent: the key of the term to explain (see Plain.explain). */
    static final String EXTRA_EXPLAIN = "dev.arcast.EXPLAIN";

    /** Small gray, for the real term beside a plain one. */
    static final int REAL_GRAY = 0x99FFFFFF;

    /** Opens the app on this term's card. Each key has its own address, so every row keeps its own tap. */
    static PendingIntent explain(Context c, String key) {
        Intent i = new Intent(c, MainActivity.class)
                .setData(new Uri.Builder().scheme("arcast").authority("explain").appendPath(key).build())
                .putExtra(EXTRA_EXPLAIN, key)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** A view's tap opens key's card (nothing changes when key has no card). */
    static void tap(Context c, RemoteViews v, int id, String key) {
        if (Plain.explain(key) != null) v.setOnClickPendingIntent(id, explain(c, key));
    }

    /**
     * A term: with Plain labels on, the plain words first and the real term small and gray beside
     * them ("Earned money Direct Wealth"); off, the real term alone. The leading words are underlined
     * to show they can be tapped.
     */
    static CharSequence term(String plain, String real, boolean plainOn) {
        SpannableStringBuilder b = new SpannableStringBuilder();
        String main = plainOn && plain != null && !plain.isEmpty() ? plain : real;
        b.append(main);
        b.setSpan(new UnderlineSpan(), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (plainOn && plain != null && !plain.isEmpty() && real != null && !real.isEmpty() && !real.equals(plain)) {
            b.append(" ");
            real(b, real);
        }
        return b;
    }

    /** Appends a real term small and gray. */
    static void real(SpannableStringBuilder b, String real) {
        int at = b.length();
        b.append(real);
        b.setSpan(new ForegroundColorSpan(REAL_GRAY), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new RelativeSizeSpan(0.75f), at, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    /** The advice line and its divider; hidden with no advice. */
    static void advice(RemoteViews v, int textId, int dividerId, String text) {
        boolean on = text != null && !text.isEmpty();
        v.setViewVisibility(textId, on ? View.VISIBLE : View.GONE);
        v.setViewVisibility(dividerId, on ? View.VISIBLE : View.GONE);
        if (!on) return;
        SpannableStringBuilder b = new SpannableStringBuilder("💡 ");
        b.setSpan(new RelativeSizeSpan(0.85f), 0, b.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.append(text);
        v.setTextViewText(textId, b);
        v.setContentDescription(textId, "Advice: " + text);
    }

    /** The advice line wraps up to three lines while the widget has room; it's the first to give one back. */
    static WidgetWrap.Line wrap(int textId) { return WidgetWrap.line(textId, 1, 3); }

    /** Joins a widget's own wrap lines with its advice line (put first, so on a tie it gives a line back first). */
    static WidgetWrap.Line[] withAdvice(int textId, WidgetWrap.Line... lines) {
        WidgetWrap.Line[] out = new WidgetWrap.Line[lines.length + 1];
        out[0] = wrap(textId);
        System.arraycopy(lines, 0, out, 1, lines.length);
        return out;
    }

    /** Shows a term's card over the app: its title and two lines. */
    static void show(Activity a, String key) {
        Plain.Card k = Plain.explain(key);
        if (k == null) return;
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView title = Brief.text(a, k.title, 18, Brief.TEXT, true);
        title.setPadding(0, 0, 0, Brief.dp(a, 8));
        box.addView(title);
        TextView one = Brief.text(a, k.line1, 15, Brief.TEXT, false);
        one.setLineSpacing(Brief.dp(a, 2), 1f);
        box.addView(one);
        TextView two = Brief.text(a, k.line2, 14, Brief.DIM, false);
        two.setLineSpacing(Brief.dp(a, 2), 1f);
        two.setPadding(0, Brief.dp(a, 8), 0, Brief.dp(a, 4));
        box.addView(two);
        Brief.sheet(a, box);
    }

    static boolean has(String s) { return !TextUtils.isEmpty(s); }
}
