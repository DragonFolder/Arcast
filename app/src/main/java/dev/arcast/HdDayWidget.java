package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** The HD Day widget (fixed 2×2). The work runs off the main thread. */
public class HdDayWidget extends AppWidgetProvider {
    @Override
    public void onReceive(Context c, Intent i) {
        if (HdWidgets.ACTION_TICK.equals(i.getAction())) {
            if (!HdWidgets.any(c)) { HdWidgets.schedule(c, 0); return; }
            HdWidgets.requestUpdate(c);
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
                HdWidgets.draw(app, HdDayWidget.class, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("HdDayWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDisabled(Context c) {
        if (!HdWidgets.any(c)) HdWidgets.schedule(c, 0);
    }
}
