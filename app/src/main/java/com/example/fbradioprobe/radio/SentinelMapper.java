package com.example.fbradioprobe.radio;

import com.example.fbradioprobe.collect.NullableValue;
import com.example.fbradioprobe.data.enums.NullReason;

/**
 * Turns raw Android radio values into a value or NULL + DEVICE_DID_NOT_REPORT
 * (data-model.md V3). Pure Java: the sentinel constants mirror the public SDK values
 * {@code CellInfo.UNAVAILABLE} (= Integer.MAX_VALUE) and {@code CellInfo.UNAVAILABLE_LONG}
 * (= Long.MAX_VALUE) so the logic is unit-testable without the Android framework.
 */
public final class SentinelMapper {

    /** Same value as {@code android.telephony.CellInfo.UNAVAILABLE}. */
    public static final int UNAVAILABLE = Integer.MAX_VALUE;
    /** Same value as {@code android.telephony.CellInfo.UNAVAILABLE_LONG}. */
    public static final long UNAVAILABLE_LONG = Long.MAX_VALUE;

    private SentinelMapper() {
    }

    /** Value within [min, max] inclusive, else NULL + DEVICE_DID_NOT_REPORT. */
    public static NullableValue<Integer> intInRange(int raw, int min, int max) {
        if (raw == UNAVAILABLE || raw < min || raw > max) {
            return NullableValue.absent(NullReason.DEVICE_DID_NOT_REPORT);
        }
        return NullableValue.of(raw);
    }

    /** Value within [min, max] inclusive, else NULL + DEVICE_DID_NOT_REPORT. */
    public static NullableValue<Long> longInRange(long raw, long min, long max) {
        if (raw == UNAVAILABLE_LONG || raw == UNAVAILABLE || raw < min || raw > max) {
            return NullableValue.absent(NullReason.DEVICE_DID_NOT_REPORT);
        }
        return NullableValue.of(raw);
    }

    /** Channel numbers: negative, UNAVAILABLE or above max become NULL. */
    public static NullableValue<Integer> channel(int raw, int max) {
        return intInRange(raw, 0, max);
    }

    /** Band arrays: null or empty become NULL; otherwise comma-separated band numbers. */
    public static NullableValue<String> bands(int[] raw) {
        if (raw == null || raw.length == 0) {
            return NullableValue.absent(NullReason.DEVICE_DID_NOT_REPORT);
        }
        StringBuilder sb = new StringBuilder();
        for (int b : raw) {
            if (b <= 0 || b == UNAVAILABLE) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(b);
        }
        return sb.length() == 0
                ? NullableValue.absent(NullReason.DEVICE_DID_NOT_REPORT)
                : NullableValue.of(sb.toString());
    }

    // Ranges from the developer.android.com reference pages (research.md §1).

    public static NullableValue<Integer> lteRsrp(int raw) {
        return intInRange(raw, -140, -43);
    }

    public static NullableValue<Integer> lteRsrq(int raw) {
        return intInRange(raw, -34, 3);
    }

    public static NullableValue<Integer> lteRssnr(int raw) {
        return intInRange(raw, -20, 30);
    }

    public static NullableValue<Integer> lteCqi(int raw) {
        return intInRange(raw, 0, 15);
    }

    public static NullableValue<Integer> lteRssi(int raw) {
        return intInRange(raw, -113, -51);
    }

    public static NullableValue<Integer> lteTimingAdvance(int raw) {
        return intInRange(raw, 0, 1282);
    }

    public static NullableValue<Integer> ltePci(int raw) {
        return intInRange(raw, 0, 503);
    }

    /** LTE ECI is 28 bits. */
    public static NullableValue<Long> lteCi(int raw) {
        return longInRange(raw, 0, 268_435_455L);
    }

    public static NullableValue<Integer> nrSsRsrp(int raw) {
        return intInRange(raw, -156, -31);
    }

    public static NullableValue<Integer> nrSsRsrq(int raw) {
        return intInRange(raw, -43, 20);
    }

    public static NullableValue<Integer> nrSsSinr(int raw) {
        return intInRange(raw, -23, 40);
    }

    public static NullableValue<Integer> nrPci(int raw) {
        return intInRange(raw, 0, 1007);
    }

    /** NR NCI is 36 bits. */
    public static NullableValue<Long> nrNci(long raw) {
        return longInRange(raw, 0, 68_719_476_735L);
    }

    public static NullableValue<Integer> signalLevel(int raw) {
        return intInRange(raw, 0, 4);
    }
}
