package com.example.fbradioprobe.spike;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.content.Context;
import android.location.Location;
import android.os.SystemClock;
import android.telephony.CellInfo;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationListener;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T025 / S3: inside the location-type foreground service, logs whether location fixes and cell info
 * keep flowing while Facebook is in front, without ACCESS_BACKGROUND_LOCATION.
 *
 * <p>Kinds: FIX (each fix: age, accuracy; no coordinates are logged), CELLCB (passive
 * CellInfoListener), REQ (requestCellInfoUpdate result), AGE (1 s summary), EV (Facebook
 * foreground events, needs Usage access).
 */
@SuppressLint("MissingPermission") // permissions are checked by SpikeHubActivity before start
final class S3LocationCellProbe extends Probe {

    private final FusedLocationProviderClient flp;
    private final LocationListener fixListener = this::onFix;
    private final CellCallback passive = new CellCallback();
    private final FbForegroundTracker fg;
    private ScheduledFuture<?> tick;
    private long seq;
    private long lastFixElapsed = -1;
    private long lastCellCbElapsed = -1;
    private long fixes;
    private long cellCbs;

    S3LocationCellProbe(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        super(ctx, exec, log);
        flp = LocationServices.getFusedLocationProviderClient(ctx);
        fg = FbForegroundTracker.hasUsageAccess(ctx) ? new FbForegroundTracker(ctx) : null;
    }

    @Override
    void start() {
        LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000)
                .setMinUpdateIntervalMillis(1000)
                .build();
        flp.requestLocationUpdates(req, exec, fixListener)
                .addOnFailureListener(exec, e -> log.line("FIXERR", "err=" + e.getClass().getSimpleName()));
        tm.registerTelephonyCallback(exec, passive);
        tick = exec.scheduleWithFixedDelay(guarded(this::tick), 1000, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    void stop() {
        if (tick != null) {
            tick.cancel(false);
        }
        flp.removeLocationUpdates(fixListener);
        tm.unregisterTelephonyCallback(passive);
    }

    private void onFix(Location l) {
        fixes++;
        lastFixElapsed = l.getElapsedRealtimeNanos() / 1_000_000L;
        log.line("FIX", "age_ms=" + (SystemClock.elapsedRealtime() - lastFixElapsed)
                + " acc_m=" + (l.hasAccuracy() ? Math.round(l.getAccuracy()) : -1)
                + " provider=" + l.getProvider());
    }

    private void tick() {
        final long n = ++seq;
        final long requested = SystemClock.elapsedRealtime();
        tm.requestCellInfoUpdate(exec, new TelephonyManager.CellInfoCallback() {
            @Override
            public void onCellInfo(List<CellInfo> cells) {
                long now = SystemClock.elapsedRealtime();
                log.line("REQ", "seq=" + n + " lat_ms=" + (now - requested) + " n=" + cells.size()
                        + " reg_ts_age_ms=" + registeredAge(cells, now));
            }

            @Override
            public void onError(int errorCode, Throwable detail) {
                log.line("REQERR", "seq=" + n + " code=" + errorCode);
            }
        });
        if (fg != null) {
            for (FbForegroundTracker.Ev e : fg.poll()) {
                log.line("EV", "pkg=" + e.pkg + " type=" + e.type + " ev_ms=" + e.eventMs);
            }
        }
        long now = SystemClock.elapsedRealtime();
        ActivityManager.RunningAppProcessInfo me = new ActivityManager.RunningAppProcessInfo();
        ActivityManager.getMyMemoryState(me);
        log.line("AGE", "seq=" + n
                + " fix_age_ms=" + (lastFixElapsed < 0 ? -1 : now - lastFixElapsed)
                + " fixes=" + fixes
                + " cellcb_age_ms=" + (lastCellCbElapsed < 0 ? -1 : now - lastCellCbElapsed)
                + " cellcbs=" + cellCbs
                + " fb_fg=" + (fg == null ? "no_usage_access" : fg.state())
                + " importance=" + me.importance
                + " transport=" + RadioFormat.transport(cm));
    }

    /** Age of the registered cell's timestamp, or -1 if none is registered. */
    static long registeredAge(List<CellInfo> cells, long nowElapsed) {
        for (CellInfo c : cells) {
            if (c.isRegistered()) {
                return nowElapsed - c.getTimestampMillis();
            }
        }
        return -1;
    }

    final class CellCallback extends TelephonyCallback implements TelephonyCallback.CellInfoListener {
        @Override
        public void onCellInfoChanged(List<CellInfo> cells) {
            cellCbs++;
            long now = SystemClock.elapsedRealtime();
            lastCellCbElapsed = now;
            log.line("CELLCB", "n=" + (cells == null ? 0 : cells.size())
                    + " reg_ts_age_ms=" + (cells == null ? -1 : registeredAge(cells, now)));
        }
    }
}
