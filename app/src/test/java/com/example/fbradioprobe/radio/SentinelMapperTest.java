package com.example.fbradioprobe.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.example.fbradioprobe.collect.NullableValue;
import com.example.fbradioprobe.data.enums.NullReason;

import org.junit.Test;

/** T018: data-model.md V3. */
public class SentinelMapperTest {

    private static void assertDdnr(NullableValue<?> v) {
        assertFalse("expected NULL but got " + v, v.isPresent());
        assertEquals(NullReason.DEVICE_DID_NOT_REPORT, v.reason());
    }

    @Test
    public void unavailableBecomesNull() {
        assertDdnr(SentinelMapper.lteRsrp(Integer.MAX_VALUE));
        assertDdnr(SentinelMapper.lteCqi(SentinelMapper.UNAVAILABLE));
        assertDdnr(SentinelMapper.nrNci(Long.MAX_VALUE));
        assertDdnr(SentinelMapper.lteCi(Integer.MAX_VALUE));
    }

    @Test
    public void outOfRangeBecomesNullNeverZero() {
        assertDdnr(SentinelMapper.lteRsrp(0));
        assertDdnr(SentinelMapper.lteRsrp(-141));
        assertDdnr(SentinelMapper.channel(-1, 70545));
        assertDdnr(SentinelMapper.lteTimingAdvance(1283));
        assertDdnr(SentinelMapper.nrPci(1008));
    }

    @Test
    public void validValuesPassThrough() {
        assertEquals(Integer.valueOf(-95), SentinelMapper.lteRsrp(-95).value());
        assertEquals(Integer.valueOf(0), SentinelMapper.lteCqi(0).value());
        assertEquals(Integer.valueOf(-11), SentinelMapper.lteRsrq(-11).value());
        assertEquals(Long.valueOf(123456789L), SentinelMapper.nrNci(123456789L).value());
        assertEquals(Integer.valueOf(1300), SentinelMapper.channel(1300, 70545).value());
    }

    @Test
    public void bands() {
        assertDdnr(SentinelMapper.bands(null));
        assertDdnr(SentinelMapper.bands(new int[0]));
        assertDdnr(SentinelMapper.bands(new int[]{0}));
        assertEquals("3", SentinelMapper.bands(new int[]{3}).value());
        assertEquals("3,7", SentinelMapper.bands(new int[]{3, 7}).value());
    }
}
