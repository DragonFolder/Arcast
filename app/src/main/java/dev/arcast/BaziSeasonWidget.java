package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** The BaZi Season widget (fixed 2×2). The work runs off the main thread. */
public class BaziSeasonWidget extends AppWidgetProvider {
    @Override
    public void onReceive(Context c, Intent i) {
        if (BaziWidgets.ACTION_TICK.equals(i.getAction())) {
            if (!BaziWidgets.any(c)) { BaziWidgets.schedule(c, 0); return; }
            BaziWidgets.requestUpdate(c);
            return;
        }
        super.onReceive(c, i);
    }

    /** 0.54.1: redraw at the new size as soon as the widget is resized or the launcher reports its size. */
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
                BaziWidgets.draw(app, BaziSeasonWidget.class, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("BaziSeasonWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) WidgetOptions.clear(c, id);
    }

    @Override
    public void onDisabled(Context c) {
        if (!BaziWidgets.any(c)) BaziWidgets.schedule(c, 0);
    }
}
