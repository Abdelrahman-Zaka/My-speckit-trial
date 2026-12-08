package com.example.fbradioprobe.spike;

import android.content.Context;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T026 / S6: polls UsageStats events every 500 ms. Each new event is logged as
 * {@code EV pkg=<facebook pkg|OTHER> type=RESUMED|PAUSED|STOPPED ev_ms=<event time> lag_ms=<detection - event>};
 * foreground state changes as STATE. Ground truth: the system event log
 * ({@code wm_set_resumed_activity}, {@code wm_pause_activity}) captured with
 * tools/spike/spike-capture.ps1 on the same phone clock.
 */
final class S6ForegroundProbe extends Probe {

    static final long POLL_MS = 500;

    private final FbForegroundTracker tracker;
    private ScheduledFuture<?> tick;
    private String lastState = "";
    private boolean first = true;

    S6ForegroundProbe(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        super(ctx, exec, log);
        tracker = new FbForegroundTracker(ctx);
    }

    @Override
    void start() {
        tick = exec.scheduleWithFixedDelay(guarded(this::tick), 0, POLL_MS, TimeUnit.MILLISECONDS);
    }

    @Override
    void stop() {
        if (tick != null) {
            tick.cancel(false);
        }
    }

    private void tick() {
        long start = System.currentTimeMillis();
        for (FbForegroundTracker.Ev e : tracker.poll()) {
            // events from before the probe started are history, not detection latency
            log.line(first ? "EVOLD" : "EV", "pkg=" + e.pkg + " type=" + e.type + " ev_ms=" + e.eventMs
                    + " lag_ms=" + (System.currentTimeMillis() - e.eventMs));
        }
        first = false;
        long cost = System.currentTimeMillis() - start;
        String st = tracker.state();
        if (!st.equals(lastState)) {
            lastState = st;
            log.line("STATE", "fb_fg=" + st + " poll_cost_ms=" + cost);
        }
    }
}
