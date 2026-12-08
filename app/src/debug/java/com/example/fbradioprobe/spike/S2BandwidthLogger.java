package com.example.fbradioprobe.spike;

import android.annotation.SuppressLint;
import android.content.Context;
import android.telephony.ServiceState;
import android.telephony.TelephonyCallback;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T024 / S2: once per second logs ServiceState.getCellBandwidths(), display override, data network
 * type and transport (kind BW); each pushed ServiceState change is logged as SSCB and each display
 * change as DISPCB, so lag/stickiness can be compared with the PC-side
 * {@code dumpsys telephony.registry} capture (same phone clock, wall_ms column).
 */
@SuppressLint("MissingPermission") // permissions are checked by SpikeHubActivity before start
final class S2BandwidthLogger extends Probe {

    private final DisplayTracker display;
    private final ServiceStateCallback pushed = new ServiceStateCallback();
    private ScheduledFuture<?> tick;
    private long seq;

    S2BandwidthLogger(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        super(ctx, exec, log);
        this.display = new DisplayTracker(log);
    }

    @Override
    void start() {
        tm.registerTelephonyCallback(exec, display);
        tm.registerTelephonyCallback(exec, pushed);
        tick = exec.scheduleWithFixedDelay(guarded(this::tick), 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    void stop() {
        if (tick != null) {
            tick.cancel(false);
        }
        tm.unregisterTelephonyCallback(display);
        tm.unregisterTelephonyCallback(pushed);
    }

    private void tick() {
        ServiceState st = tm.getServiceState();
        log.line("BW", "seq=" + (++seq)
                + " bw=" + (st == null ? "null" : RadioFormat.ints(st.getCellBandwidths()))
                + " dnt=" + tm.getDataNetworkType()
                + " " + RadioFormat.display(display.latest)
                + " transport=" + RadioFormat.transport(cm));
    }

    final class ServiceStateCallback extends TelephonyCallback implements TelephonyCallback.ServiceStateListener {
        @Override
        public void onServiceStateChanged(ServiceState st) {
            log.line("SSCB", RadioFormat.service(st));
        }
    }
}
