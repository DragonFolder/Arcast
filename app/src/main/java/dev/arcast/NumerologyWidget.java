package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

/** The Numerology widget (fixed 2×2, 0.52). The work runs off the main thread. */
public class NumerologyWidget extends AppWidgetProvider {
    @Override
    public void onReceive(Context c, Intent i) {
        if (NumWidgets.ACTION_TICK.equals(i.getAction())) {
            if (!NumWidgets.any(c)) { NumWidgets.schedule(c, 0); return; }
            NumWidgets.requestUpdate(c);
            return;
        }
        super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        final PendingResult pending = goAsync();
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                NumWidgets.draw(app, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("NumerologyWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDisabled(Context c) {
        NumWidgets.schedule(c, 0);
    }
}
