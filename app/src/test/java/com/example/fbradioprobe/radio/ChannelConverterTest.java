package com.example.fbradioprobe.radio;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/** T020: reference points from 3GPP TS 36.101 / TS 38.104 formulas. */
public class ChannelConverterTest {

    @Test
    public void lteReferencePoints() {
        assertEquals(Integer.valueOf(3), ChannelConverter.lteBand(1300));
        assertEquals(1815.0, ChannelConverter.lteDownlinkMhz(1300), 1e-9);
        assertEquals(Integer.valueOf(20), ChannelConverter.lteBand(6300));
        assertEquals(806.0, ChannelConverter.lteDownlinkMhz(6300), 1e-9);
        assertEquals(Integer.valueOf(1), ChannelConverter.lteBand(0));
        assertEquals(2110.0, ChannelConverter.lteDownlinkMhz(0), 1e-9);
        assertEquals(Integer.valueOf(7), ChannelConverter.lteBand(3100));
        assertEquals(2655.0, ChannelConverter.lteDownlinkMhz(3100), 1e-9);
        assertEquals(Integer.valueOf(66), ChannelConverter.lteBand(66786));
        assertEquals(2145.0, ChannelConverter.lteDownlinkMhz(66786), 1e-9);
    }

    @Test
    public void lteBandEdges() {
        assertEquals(Integer.valueOf(3), ChannelConverter.lteBand(1949));
        assertEquals(Integer.valueOf(4), ChannelConverter.lteBand(1950));
    }

    @Test
    public void lteUnknownChannelsAreNull() {
        assertNull(ChannelConverter.lteBand(-1));
        assertNull(ChannelConverter.lteDownlinkMhz(-1));
        assertNull(ChannelConverter.lteDownlinkMhz(5000)); // gap between bands 11 and 12
        assertNull(ChannelConverter.lteDownlinkMhz(Integer.MAX_VALUE));
    }

    @Test
    public void nrReferencePoints() {
        assertEquals(3300.0, ChannelConverter.nrFrequencyMhz(620000), 1e-9);
        assertEquals(0.0, ChannelConverter.nrFrequencyMhz(0), 1e-9);
        assertEquals(2999.995, ChannelConverter.nrFrequencyMhz(599999), 1e-9);
        assertEquals(3000.0, ChannelConverter.nrFrequencyMhz(600000), 1e-9);
        assertEquals(24250.08, ChannelConverter.nrFrequencyMhz(2016667), 1e-9);
        assertEquals(1842.5, ChannelConverter.nrFrequencyMhz(368500), 1e-9);
    }

    @Test
    public void nrOutOfRangeIsNull() {
        assertNull(ChannelConverter.nrFrequencyMhz(-1));
        assertNull(ChannelConverter.nrFrequencyMhz(ChannelConverter.MAX_NRARFCN + 1));
        assertTrue(ChannelConverter.nrCandidateBands(-1).isEmpty());
    }

    @Test
    public void nrCandidateBands() {
        List<Integer> bands = ChannelConverter.nrCandidateBands(636666); // 3549.99 MHz
        assertTrue(bands.contains(77));
        assertTrue(bands.contains(78));
        assertEquals(List.of(3), ChannelConverter.nrCandidateBands(368500));
    }
}
