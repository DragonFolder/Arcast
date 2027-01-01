package dev.arcast;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

import java.util.List;

/** Periodic background check (every ~30 min) that refreshes the transit notifications and the widget. */
public class TransitJobService extends JobService {
    private static final int JOB_ID = 4201;
    private static final long PERIOD_MS = 30 * 60 * 1000L;

    public static synchronized List<TransitEngine.Transit> runCheck(Context c) {
        Settings s = Settings.load(c);
        List<TransitEngine.Transit> list = TransitEngine.find(s, System.currentTimeMillis());
        if (s.enabled && s.canRun()) Notifier.update(c, list);
        else Notifier.clearAll(c);
        ArcastWidget.requestUpdate(c);
        VedicWidgets.requestUpdate(c);
        HdWidgets.requestUpdate(c);
        BaziWidgets.requestUpdate(c);
        NumWidgets.requestUpdate(c);
        GkWidgets.requestUpdate(c);
        DmWidgets.requestUpdate(c);
        return list;
    }

    public static void schedule(Context c) {
        JobScheduler js = c.getSystemService(JobScheduler.class);
        JobInfo existing = js.getPendingJob(JOB_ID);
        if (existing != null) return;
        js.schedule(new JobInfo.Builder(JOB_ID, new ComponentName(c, TransitJobService.class))
                .setPeriodic(PERIOD_MS)
                .setPersisted(true) // survives reboot (needs RECEIVE_BOOT_COMPLETED)
                .build());
    }

    public static void cancel(Context c) {
        c.getSystemService(JobScheduler.class).cancel(JOB_ID);
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        // The math takes well under a millisecond, so do it inline.
        runCheck(getApplicationContext());
        return false;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
