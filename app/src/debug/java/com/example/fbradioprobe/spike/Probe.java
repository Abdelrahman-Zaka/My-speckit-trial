package com.example.fbradioprobe.spike;

import android.content.Context;
import android.net.ConnectivityManager;
import android.telephony.TelephonyManager;

import java.util.concurrent.ScheduledExecutorService;

/** One spike probe. All methods and callbacks run on the service's single executor thread. */
abstract class Probe {

    final Context ctx;
    final ScheduledExecutorService exec;
    final SpikeLog log;
    final TelephonyManager tm;
    final ConnectivityManager cm;

    Probe(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        this.ctx = ctx;
        this.exec = exec;
        this.log = log;
        this.tm = ctx.getSystemService(TelephonyManager.class);
        this.cm = ctx.getSystemService(ConnectivityManager.class);
    }

    abstract void start();

    /**
     * Wraps a periodic task so one exception (e.g. a telephony call failing while the radio is off
     * in airplane mode) is logged as an ERR line instead of silently cancelling the schedule.
     */
    Runnable guarded(Runnable r) {
        return () -> {
            try {
                r.run();
            } catch (RuntimeException e) {
                log.line("ERR", "ex=" + e.getClass().getSimpleName()
                        + " msg=" + String.valueOf(e.getMessage()).replace(' ', '_'));
            }
        };
    }

    abstract void stop();
}
