package com.example.fbradioprobe.spike;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.SystemClock;
import android.telephony.CellInfo;
import android.telephony.TelephonyManager;

import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T023 / S1: once per second dumps every CellInfo (fresh request), SignalStrength, ServiceState
 * bandwidths + registration info, display override, data network type and transport.
 *
 * <p>Kinds: CELLS (per request), CELL (per cell), CELLERR, SIG, SS, NET, DISPCB (on change).
 */
@SuppressLint("MissingPermission") // permissions are checked by SpikeHubActivity before start
final class S1RadioDump extends Probe {

    private final DisplayTracker display;
    private ScheduledFuture<?> tick;
    private long seq;

    S1RadioDump(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        super(ctx, exec, log);
        this.display = new DisplayTracker(log);
    }

    @Override
    void start() {
        tm.registerTelephonyCallback(exec, display);
        tick = exec.scheduleWithFixedDelay(guarded(this::tick), 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    void stop() {
        if (tick != null) {
            tick.cancel(false);
        }
        tm.unregisterTelephonyCallback(display);
    }

    private void tick() {
        final long n = ++seq;
        final long requested = SystemClock.elapsedRealtime();
        tm.requestCellInfoUpdate(exec, new TelephonyManager.CellInfoCallback() {
            @Override
            public void onCellInfo(List<CellInfo> cells) {
                log.line("CELLS", "seq=" + n + " lat_ms=" + (SystemClock.elapsedRealtime() - requested)
                        + " n=" + cells.size());
                for (int i = 0; i < cells.size(); i++) {
                    log.line("CELL", "seq=" + n + " i=" + i + " " + RadioFormat.cell(cells.get(i)));
                }
            }

            @Override
            public void onError(int errorCode, Throwable detail) {
                log.line("CELLERR", "seq=" + n + " code=" + errorCode + " detail="
                        + (detail == null ? "none" : detail.getClass().getSimpleName()));
            }
        });
        log.line("SIG", "seq=" + n + " " + RadioFormat.signal(tm.getSignalStrength()));
        log.line("SS", "seq=" + n + " " + RadioFormat.service(tm.getServiceState()));
        log.line("NET", "seq=" + n + " dnt=" + tm.getDataNetworkType() + " " + RadioFormat.display(display.latest)
                + " transport=" + RadioFormat.transport(cm));
    }
}
