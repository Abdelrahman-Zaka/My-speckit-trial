package com.example.fbradioprobe.spike;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.SystemClock;
import android.telephony.CellInfo;
import android.telephony.TelephonyCallback;
import android.telephony.TelephonyManager;

import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * T027 / S7: calls requestCellInfoUpdate() every 1 s and logs callback latency and whether the
 * registered cell's timestamp (ts_chg) and values (val_chg) changed since the previous callback.
 * Passive CellInfoListener deliveries are logged as PASSIVE for comparison.
 *
 * <p>Kinds: CB, ERR, PASSIVE. Every CB/PASSIVE line also carries {@code reg=} with the registered
 * cell values so the summary can verify the change flags.
 */
@SuppressLint("MissingPermission") // permissions are checked by SpikeHubActivity before start
final class S7CellInfoRate extends Probe {

    private final PassiveCallback passive = new PassiveCallback();
    private ScheduledFuture<?> tick;
    private long seq;
    private long lastTs = Long.MIN_VALUE;
    private String lastValues = "";

    S7CellInfoRate(Context ctx, ScheduledExecutorService exec, SpikeLog log) {
        super(ctx, exec, log);
    }

    @Override
    void start() {
        tm.registerTelephonyCallback(exec, passive);
        tick = exec.scheduleWithFixedDelay(guarded(this::tick), 0, 1000, TimeUnit.MILLISECONDS);
    }

    @Override
    void stop() {
        if (tick != null) {
            tick.cancel(false);
        }
        tm.unregisterTelephonyCallback(passive);
    }

    private void tick() {
        final long n = ++seq;
        final long requested = SystemClock.elapsedRealtime();
        tm.requestCellInfoUpdate(exec, new TelephonyManager.CellInfoCallback() {
            @Override
            public void onCellInfo(List<CellInfo> cells) {
                long now = SystemClock.elapsedRealtime();
                CellInfo reg = registered(cells);
                long ts = reg == null ? -1 : reg.getTimestampMillis();
                String values = reg == null ? "none" : withoutTs(RadioFormat.cell(reg));
                boolean tsChanged = ts != lastTs;
                boolean valChanged = !values.equals(lastValues);
                lastTs = ts;
                lastValues = values;
                log.line("CB", "seq=" + n + " lat_ms=" + (now - requested) + " n=" + cells.size()
                        + " ts_age_ms=" + (reg == null ? -1 : now - ts)
                        + " ts_chg=" + (tsChanged ? 1 : 0) + " val_chg=" + (valChanged ? 1 : 0)
                        + " reg={" + values + "}");
            }

            @Override
            public void onError(int errorCode, Throwable detail) {
                log.line("ERR", "seq=" + n + " code=" + errorCode + " lat_ms="
                        + (SystemClock.elapsedRealtime() - requested));
            }
        });
    }

    static CellInfo registered(List<CellInfo> cells) {
        if (cells != null) {
            for (CellInfo c : cells) {
                if (c.isRegistered()) {
                    return c;
                }
            }
        }
        return null;
    }

    static String withoutTs(String cell) {
        return cell.replaceFirst(" ts=-?\\d+", "");
    }

    final class PassiveCallback extends TelephonyCallback implements TelephonyCallback.CellInfoListener {
        @Override
        public void onCellInfoChanged(List<CellInfo> cells) {
            long now = SystemClock.elapsedRealtime();
            CellInfo reg = registered(cells);
            log.line("PASSIVE", "n=" + (cells == null ? 0 : cells.size())
                    + " ts_age_ms=" + (reg == null ? -1 : now - reg.getTimestampMillis())
                    + " reg={" + (reg == null ? "none" : withoutTs(RadioFormat.cell(reg))) + "}");
        }
    }
}
