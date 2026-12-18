package dev.arcast;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** The Vedic Sky widget (fixed 2×2). The work runs off the main thread. */
public class VedicSkyWidget extends AppWidgetProvider {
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
                VedicWidgets.drawSky(app, ids);
            } catch (RuntimeException e) {
                android.util.Log.e("VedicSkyWidget", "redraw failed", e);
            } finally {
                pending.finish();
            }
        }).start();
    }

    @Override
    public void onDeleted(Context c, int[] ids) {
        for (int id : ids) WidgetOptions.clear(c, id);   // its own options go with it
    }
}
