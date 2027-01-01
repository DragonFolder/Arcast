package dev.arcast;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Redraws every widget right after the app is updated (0.54.1). Without it the home screen kept each
 * widget's last picture, drawn by the old version, until that widget's next scheduled redraw.
 */
public class WidgetRefresh extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if (!Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) return;
        all(c);
    }

    /** Asks every kind of widget to redraw now. */
    static void all(Context c) {
        ArcastWidget.requestUpdate(c);
        VedicWidgets.requestUpdate(c);
        HdWidgets.requestUpdate(c);
        BaziWidgets.requestUpdate(c);
        NumWidgets.requestUpdate(c);
        GkWidgets.requestUpdate(c);   // AidaKaze's own widgets
        DmWidgets.requestUpdate(c);
    }
}
