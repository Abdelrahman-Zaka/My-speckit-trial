package com.example.fbradioprobe.spike;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;
import android.util.Log;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T025: location-type foreground service, started only from the visible SpikeHubActivity. It is
 * the S3 subject and also hosts the S1, S2, S6 and S7 probes, so every spike runs in the same
 * process state the production CollectionService will have. One spike at a time; each run stops
 * by itself after {@link #MAX_RUN_MS}.
 */
public final class S3ProbeService extends Service {

    static final String ACTION_START = "com.example.fbradioprobe.spike.START";
    static final String ACTION_STOP = "com.example.fbradioprobe.spike.STOP";
    static final String EXTRA_SPIKE = "spike";
    static final long MAX_RUN_MS = 20 * 60_000L;

    private static final String TAG = "FbRadioProbe-Spike";
    private static final String CHANNEL = "spike";
    private static final int NOTIFICATION_ID = 7001;

    /** Read by the hub for its status line. */
    static volatile String runningSpike;
    static volatile String runningFile;
    static volatile long startedElapsed;
    static volatile SpikeLog runningLog;

    private ScheduledExecutorService exec;
    private Probe probe;
    private SpikeLog log;
    private ScheduledFuture<?> maxTimer;

    static void start(Context ctx, String spike) {
        ctx.startForegroundService(new Intent(ctx, S3ProbeService.class)
                .setAction(ACTION_START).putExtra(EXTRA_SPIKE, spike));
    }

    static void stop(Context ctx) {
        ctx.startService(new Intent(ctx, S3ProbeService.class).setAction(ACTION_STOP));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_START.equals(action)) {
            startForeground(NOTIFICATION_ID, notification(intent.getStringExtra(EXTRA_SPIKE)),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            if (probe == null) {
                begin(intent.getStringExtra(EXTRA_SPIKE));
            }
        } else {
            end("user_stop");
        }
        return START_NOT_STICKY;
    }

    private void begin(String spike) {
        try {
            log = SpikeLog.open(this, spike);
        } catch (IOException e) {
            Log.e(TAG, "cannot open log", e);
            stopSelf();
            return;
        }
        exec = Executors.newSingleThreadScheduledExecutor();
        switch (spike) {
            case "S1":
                probe = new S1RadioDump(this, exec, log);
                break;
            case "S2":
                probe = new S2BandwidthLogger(this, exec, log);
                break;
            case "S3":
                probe = new S3LocationCellProbe(this, exec, log);
                break;
            case "S6":
                probe = new S6ForegroundProbe(this, exec, log);
                break;
            case "S7":
                probe = new S7CellInfoRate(this, exec, log);
                break;
            default:
                throw new IllegalArgumentException("unknown spike " + spike);
        }
        log.line("HEADER", "spike=" + spike
                + " manufacturer=" + Build.MANUFACTURER
                + " model=" + Build.MODEL
                + " android=" + Build.VERSION.RELEASE
                + " sdk=" + Build.VERSION.SDK_INT
                + " build=" + Build.DISPLAY
                + " " + permissionSummary(this));
        runningSpike = spike;
        runningFile = log.fileName();
        runningLog = log;
        startedElapsed = SystemClock.elapsedRealtime();
        exec.execute(probe::start);
        // the timer ends only the run that scheduled it, never a later one
        final SpikeLog runLog = log;
        maxTimer = exec.schedule(() -> endRun(runLog, "max_duration"), MAX_RUN_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void endRun(SpikeLog l, String reason) {
        if (probe != null && log == l) {
            end(reason);
        }
    }

    private synchronized void end(String reason) {
        if (probe != null) {
            Probe p = probe;
            SpikeLog l = log;
            ScheduledExecutorService e = exec;
            probe = null;
            if (maxTimer != null) {
                maxTimer.cancel(false);
                maxTimer = null;
            }
            e.execute(() -> {
                p.stop();
                l.line("END", "reason=" + reason + " lines=" + l.lineCount());
                l.close();
            });
            e.shutdown();
            // clear the hub's status only if it still shows this run
            if (runningLog == l) {
                runningSpike = null;
                runningLog = null;
            }
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        end("service_destroyed");
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    static String permissionSummary(Context c) {
        return "fine=" + granted(c, android.Manifest.permission.ACCESS_FINE_LOCATION)
                + " coarse=" + granted(c, android.Manifest.permission.ACCESS_COARSE_LOCATION)
                + " phone=" + granted(c, android.Manifest.permission.READ_PHONE_STATE)
                + " notif=" + granted(c, android.Manifest.permission.POST_NOTIFICATIONS)
                + " bg_location=" + granted(c, android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                + " usage=" + (FbForegroundTracker.hasUsageAccess(c) ? 1 : 0);
    }

    static int granted(Context c, String p) {
        return c.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED ? 1 : 0;
    }

    private Notification notification(String spike) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Research spikes",
                NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, SpikeHubActivity.class), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle("FbRadioProbe spike " + spike + " running")
                .setContentText("Debug research logging. Open to stop.")
                .setContentIntent(open)
                .setOngoing(true)
                .build();
    }
}
