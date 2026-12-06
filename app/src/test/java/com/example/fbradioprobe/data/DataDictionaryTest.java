package com.example.fbradioprobe.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.fbradioprobe.data.enums.AvailabilityClass;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

/** T008: the dictionary matches contracts/data-dictionary.md. */
public class DataDictionaryTest {

    @Test
    public void has44FieldsWithClassTotals() {
        assertEquals(44, DataDictionary.FIELDS.size());
        Map<AvailabilityClass, Integer> counts = new EnumMap<>(AvailabilityClass.class);
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            counts.merge(f.availabilityClass, 1, Integer::sum);
        }
        assertEquals(Integer.valueOf(11), counts.get(AvailabilityClass.DIRECT));
        assertEquals(Integer.valueOf(5), counts.get(AvailabilityClass.GENERATED));
        assertEquals(Integer.valueOf(16), counts.get(AvailabilityClass.DEVICE_DEPENDENT));
        assertEquals(Integer.valueOf(5), counts.get(AvailabilityClass.DERIVED_OR_ESTIMATED));
        assertEquals(Integer.valueOf(7), counts.get(AvailabilityClass.NOT_COLLECTABLE));
    }

    @Test
    public void positionsAreContiguousAndCsvHas50Columns() {
        for (int i = 0; i < DataDictionary.FIELDS.size(); i++) {
            assertEquals(i + 1, DataDictionary.FIELDS.get(i).position);
        }
        List<String> csv = DataDictionary.csvColumns();
        assertEquals(50, csv.size());
        assertEquals("timestamp", csv.get(0));
        assertEquals("sync_state", csv.get(43));
        assertEquals("transport", csv.get(44));
        assertEquals("nrarfcn", csv.get(49));
        assertEquals("columns must be unique", 50, new TreeSet<>(csv).size());
    }

    @Test
    public void notCollectableFieldsAreExactlyTheSeven() {
        Set<String> nc = new TreeSet<>();
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            if (f.isNotCollectable()) {
                nc.add(f.column);
                assertTrue(f.label.contains(DataDictionary.NOT_COLLECTABLE_LABEL));
            }
        }
        assertEquals(new TreeSet<>(List.of("reel_number", "reel_duration", "current_quality_label",
                "buffer_health_s", "max_resolution", "reel_url", "playing_bitrate_kbps")), nc);
    }

    @Test
    public void carrierAggregationLabelSaysReportedNeverActive() {
        DataDictionary.Field ca = DataDictionary.byColumn("ca_flag");
        String label = ca.label.toLowerCase(Locale.ROOT);
        assertTrue(label.contains("reported"));
        for (DataDictionary.Field f : DataDictionary.FIELDS) {
            assertFalse(f.column + " label uses 'active'",
                    f.label.toLowerCase(Locale.ROOT).matches(".*\\bactive\\b.*"));
        }
    }
}
