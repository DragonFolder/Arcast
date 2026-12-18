package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** The Vedic Day widget (fixed 2×2). The work runs off the main thread. */
public class VedicDayWidget extends AppWidgetProvider {
    @Override
    public void onReceive(Context c, Intent i) {
        if (VedicWidgets.ACTION_DAY_TICK.equals(i.getAction())) {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, VedicDayWidget.class));
            if (ids == null || ids.length == 0) { VedicWidgets.scheduleDay(c, 0); return; }
            redraw(c, ids);
            return;
        }
        super.onReceive(c, i);
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { redraw(c, ids); }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        redraw(c, new int[]{id});
    }

    private void redraw(Context c, int[] ids) {
        final PendingResult pending = goAsync();
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                VedicWidgets.drawDay(app, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("VedicDayWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) WidgetOptions.clear(c, id);   // its own options go with it
    }

    @Override
    public void onDisabled(Context c) { VedicWidgets.scheduleDay(c, 0); }
}
