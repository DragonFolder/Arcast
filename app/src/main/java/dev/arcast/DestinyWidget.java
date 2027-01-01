package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;

/** The Destiny Matrix widget (fixed 2×2, AidaKaze only). The work runs off the main thread. */
public class DestinyWidget extends AppWidgetProvider {
    @Override
    public void onReceive(Context c, Intent i) {
        if (DmWidgets.ACTION_TICK.equals(i.getAction())) {
            if (!DmWidgets.any(c)) { DmWidgets.schedule(c, 0); return; }
            DmWidgets.requestUpdate(c);
            return;
        }
        super.onReceive(c, i);
    }

    /** Redraw at the new size as soon as the widget is resized or the launcher reports its size. */
    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, android.os.Bundle options) {
        onUpdate(c, m, new int[]{id});
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        final PendingResult pending = goAsync();
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                DmWidgets.draw(app, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("DestinyWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDisabled(Context c) {
        DmWidgets.schedule(c, 0);
    }
}
