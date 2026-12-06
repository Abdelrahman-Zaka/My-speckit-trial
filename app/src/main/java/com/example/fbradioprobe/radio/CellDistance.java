package com.example.fbradioprobe.radio;

import com.example.fbradioprobe.collect.NullableValue;

/**
 * Estimated cell distance from LTE timing advance (data-model.md V9). One TA step is
 * 16·Ts ≈ 78.12 m; the result is a coarse estimate (multipath, indoor) and labelled as such.
 */
public final class CellDistance {

    public static final double METRES_PER_TA_STEP = 78.12;

    private CellDistance() {
    }

    /** NULL exactly when timing advance is NULL, with the same reason. */
    public static NullableValue<Double> fromTimingAdvance(NullableValue<Integer> ta) {
        return ta.map(steps -> Math.round(steps * METRES_PER_TA_STEP * 10.0) / 10.0);
    }
}
