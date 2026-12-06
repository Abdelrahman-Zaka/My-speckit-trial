package com.example.fbradioprobe.collect;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.fail;

import com.example.fbradioprobe.data.DataDictionary;
import com.example.fbradioprobe.data.MeasurementRow;
import com.example.fbradioprobe.data.enums.BitrateSource;
import com.example.fbradioprobe.data.enums.CaSource;
import com.example.fbradioprobe.data.enums.NullReason;
import com.example.fbradioprobe.data.enums.SyncState;
import com.example.fbradioprobe.data.enums.Transport;
import com.example.fbradioprobe.export.JsonMini;

import java.util.Map;
import java.util.Set;

import org.junit.Test;

/** T016: data-model.md V1 and V2. */
public class RowBuilderTest {

    private static final Set<String> NC = Set.of("reel_number", "reel_duration",
            "current_quality_label", "buffer_health_s", "max_resolution", "reel_url",
            "playing_bitrate_kbps");

    /** A builder where every collectable column is NULL (with a reason) except never-null ones. */
    private static RowBuilder minimal() {
        RowBuilder b = new RowBuilder();
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            if (!f.isNotCollectable() && !RowBuilder.NEVER_NULL.contains(f.column)) {
                b.setNull(f.column, NullReason.DEVICE_DID_NOT_REPORT);
            }
        }
        return b.set("timestamp", 1_700_000_000_000L)
                .set("bitrate_source", BitrateSource.NONE)
                .set("ca_source", CaSource.NONE)
                .set("session_id", "s-1")
                .set("device_model", "Acme Phone")
                .set("os_version", "14 (API 34)")
                .set("sync_state", SyncState.PENDING);
    }

    @Test
    public void everyNullHasExactlyOneReason() {
        MeasurementRow row = minimal().transport(Transport.CELLULAR).build();
        Map<String, String> reasons = JsonMini.read(row.nullReasons);
        assertEquals(44 - RowBuilder.NEVER_NULL.size(), reasons.size());
        for (String nc : NC) {
            assertEquals(NullReason.NOT_COLLECTABLE_NON_ROOT.name(), reasons.get(nc));
        }
        assertEquals("CELLULAR", row.transport);
        assertEquals("NONE", row.bitrateSource);
        assertNull(row.reelNumber);
        assertNull(row.playingBitrateKbps);
    }

    @Test
    public void valuesAreAssignedAndReasonsRemoved() {
        MeasurementRow row = minimal().set("rsrp", -95).set("ca_flag", true)
                .set("cell_bandwidths", "20000;10000").set("cell_id", 12345L).build();
        assertEquals(Integer.valueOf(-95), row.rsrp);
        assertEquals(Boolean.TRUE, row.caFlag);
        assertEquals(Long.valueOf(12345L), row.cellId);
        Map<String, String> reasons = JsonMini.read(row.nullReasons);
        assertNull(reasons.get("rsrp"));
        assertNull(reasons.get("ca_flag"));
    }

    @Test
    public void notCollectableCannotBeSet() {
        for (String nc : NC) {
            try {
                new RowBuilder().set(nc, 1);
                fail(nc + " was settable");
            } catch (IllegalStateException expected) {
                // ok
            }
            try {
                new RowBuilder().setNull(nc, NullReason.DEVICE_DID_NOT_REPORT);
                fail(nc + " accepted a reason other than NOT_COLLECTABLE_NON_ROOT");
            } catch (IllegalStateException expected) {
                // ok
            }
        }
    }

    @Test(expected = IllegalStateException.class)
    public void missingColumnFailsBuild() {
        new RowBuilder().set("timestamp", 1L).build();
    }

    @Test(expected = IllegalArgumentException.class)
    public void nullValueNeedsReason() {
        new RowBuilder().set("rsrp", null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void neverNullColumnsRejectNull() {
        new RowBuilder().setNull("session_id", NullReason.NO_SERVICE);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unknownColumnRejected() {
        new RowBuilder().set("bogus", 1);
    }

    @Test
    public void putUsesNullableValue() {
        MeasurementRow row = minimal().put("cqi", NullableValue.of(7))
                .put("sinr", NullableValue.absent(NullReason.NOT_APPLICABLE_RAT)).build();
        assertEquals(Integer.valueOf(7), row.cqi);
        assertEquals("NOT_APPLICABLE_RAT", JsonMini.read(row.nullReasons).get("sinr"));
    }
}
