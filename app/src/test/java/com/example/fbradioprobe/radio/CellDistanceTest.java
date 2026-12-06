package com.example.fbradioprobe.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.example.fbradioprobe.collect.NullableValue;
import com.example.fbradioprobe.data.enums.NullReason;

import org.junit.Test;

/** T022: data-model.md V9. */
public class CellDistanceTest {

    @Test
    public void multipliesTimingAdvance() {
        assertEquals(0.0, CellDistance.fromTimingAdvance(NullableValue.of(0)).value(), 0.0);
        assertEquals(781.2, CellDistance.fromTimingAdvance(NullableValue.of(10)).value(), 1e-9);
    }

    @Test
    public void nullTimingAdvanceGivesNullWithSameReason() {
        NullableValue<Double> d =
                CellDistance.fromTimingAdvance(NullableValue.absent(NullReason.NOT_APPLICABLE_RAT));
        assertFalse(d.isPresent());
        assertEquals(NullReason.NOT_APPLICABLE_RAT, d.reason());
    }
}
