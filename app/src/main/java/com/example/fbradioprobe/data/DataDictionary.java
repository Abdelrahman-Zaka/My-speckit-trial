package com.example.fbradioprobe.data;

import com.example.fbradioprobe.data.enums.AvailabilityClass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.example.fbradioprobe.data.enums.AvailabilityClass.DERIVED_OR_ESTIMATED;
import static com.example.fbradioprobe.data.enums.AvailabilityClass.DEVICE_DEPENDENT;
import static com.example.fbradioprobe.data.enums.AvailabilityClass.DIRECT;
import static com.example.fbradioprobe.data.enums.AvailabilityClass.GENERATED;
import static com.example.fbradioprobe.data.enums.AvailabilityClass.NOT_COLLECTABLE;

/**
 * The normative data dictionary (specs/001-fb-radio-telemetry/contracts/data-dictionary.md).
 * Order of {@link #FIELDS} is "dictionary order" and equals the CSV column order (positions 1-44);
 * {@link #SUPPORTING} follow at positions 45-50.
 */
public final class DataDictionary {

    public static final int SCHEMA_VERSION = 1;
    public static final String NOT_COLLECTABLE_LABEL = "Not collectable on a non-rooted phone";

    /** One dictionary entry. */
    public static final class Field {
        public final int position;
        public final String column;
        public final String originalName;
        public final AvailabilityClass availabilityClass;
        public final String label;

        Field(int position, String column, String originalName, AvailabilityClass cls, String label) {
            this.position = position;
            this.column = column;
            this.originalName = originalName;
            this.availabilityClass = cls;
            this.label = label;
        }

        public boolean isNotCollectable() {
            return availabilityClass == NOT_COLLECTABLE;
        }
    }

    public static final List<Field> FIELDS;
    public static final List<String> SUPPORTING = Collections.unmodifiableList(List.of(
            "transport", "null_reasons", "watch_duration_basis", "schema_version", "earfcn", "nrarfcn"));

    static {
        List<Field> f = new ArrayList<>();
        add(f, "timestamp", "timestamp / Current Timestamp", DIRECT, "Sample time (UTC ms)");
        add(f, "segment_start_timestamp", "Timestamp", DIRECT, "Watch segment start (UTC ms)");
        add(f, "lat", "lat", DIRECT, "Latitude");
        add(f, "lon", "lon", DIRECT, "Longitude");
        add(f, "reel_number", "Reel #", NOT_COLLECTABLE, "Reel #");
        add(f, "reel_duration", "Reel Duration", NOT_COLLECTABLE, "Reel duration");
        add(f, "watch_duration_s", "Watch Duration (s)", DERIVED_OR_ESTIMATED, "Approximate watch time (s)");
        add(f, "current_quality_label", "Current Quality Label", NOT_COLLECTABLE, "Current quality label");
        add(f, "buffer_health_s", "Buffer Health (s)", NOT_COLLECTABLE, "Buffer health (s)");
        add(f, "max_resolution", "Max Resolution", NOT_COLLECTABLE, "Max resolution");
        add(f, "reel_url", "Reel URL", NOT_COLLECTABLE, "Reel URL");
        add(f, "cdn_host", "CDN URL", DERIVED_OR_ESTIMATED, "CDN host name (full URL not collectable)");
        add(f, "playing_bitrate_kbps", "Playing Bitrate (kbps)", NOT_COLLECTABLE, "Playing bitrate (kbps)");
        add(f, "estimated_bitrate_kbps", "estimated_bitrate_kbps", DERIVED_OR_ESTIMATED,
                "Estimated network data rate (not the player bitrate)");
        add(f, "bitrate_source", "bitrate_source", GENERATED, "Data-rate source tier");
        add(f, "bitrate_confidence", "bitrate_confidence", GENERATED, "Data-rate confidence");
        add(f, "operator", "operator", DIRECT, "Operator");
        add(f, "network_type", "Connection Type", DIRECT, "Network type");
        add(f, "rsrp", "RSRP", DEVICE_DEPENDENT, "RSRP (dBm)");
        add(f, "rsrq", "RSRQ", DEVICE_DEPENDENT, "RSRQ (dB)");
        add(f, "sinr", "SINR", DEVICE_DEPENDENT, "SINR (dB)");
        add(f, "cqi", "CQI", DEVICE_DEPENDENT, "CQI");
        add(f, "signal_level", "Signal Level", DIRECT, "Signal level (0-4)");
        add(f, "timing_advance", "Timing Advance", DEVICE_DEPENDENT, "Timing advance");
        add(f, "est_cell_distance", "Est. Cell Distance", DERIVED_OR_ESTIMATED,
                "Estimated cell distance (from timing advance)");
        add(f, "rssi", "RSSI", DEVICE_DEPENDENT, "RSSI (dBm)");
        add(f, "cell_id", "cell_id", DEVICE_DEPENDENT, "Cell ID");
        add(f, "pci", "PCI", DEVICE_DEPENDENT, "PCI");
        add(f, "band", "band", DEVICE_DEPENDENT, "Band");
        add(f, "frequency", "Frequency", DEVICE_DEPENDENT, "Frequency (MHz)");
        add(f, "ca_flag", "Carrier Aggregation", DERIVED_OR_ESTIMATED,
                "Carrier aggregation (reported multiple serving cells)");
        add(f, "ca_source", "ca_source", GENERATED, "Carrier aggregation source");
        add(f, "cell_bandwidths", "ca_detail / Cell Bandwidths", DEVICE_DEPENDENT,
                "Reported serving-cell bandwidths (kHz)");
        add(f, "nr_rsrp", "NR-RSRP", DEVICE_DEPENDENT, "NR RSRP (dBm)");
        add(f, "nr_rsrq", "NR-RSRQ", DEVICE_DEPENDENT, "NR RSRQ (dB)");
        add(f, "nr_sinr", "NR-SINR", DEVICE_DEPENDENT, "NR SINR (dB)");
        add(f, "nr_pci", "NR-PCI", DEVICE_DEPENDENT, "NR PCI");
        add(f, "nr_frequency", "NR-Frequency", DEVICE_DEPENDENT, "NR frequency (MHz)");
        add(f, "app_foreground", "app_foreground", DIRECT, "Facebook in foreground");
        add(f, "session_id", "session_id", GENERATED, "Session ID");
        add(f, "device_model", "device_model", DIRECT, "Device model");
        add(f, "os_version", "os_version", DIRECT, "Android version");
        add(f, "battery_pct", "battery_pct", DIRECT, "Battery (%)");
        add(f, "sync_state", "sync_state", GENERATED, "Export state");
        FIELDS = Collections.unmodifiableList(f);
    }

    private DataDictionary() {
    }

    private static void add(List<Field> list, String column, String original, AvailabilityClass cls,
                            String label) {
        String shown = cls == NOT_COLLECTABLE ? label + " – " + NOT_COLLECTABLE_LABEL : label;
        list.add(new Field(list.size() + 1, column, original, cls, shown));
    }

    /** Returns the field for a column name, or null if it is not a dictionary column. */
    public static Field byColumn(String column) {
        for (Field field : FIELDS) {
            if (field.column.equals(column)) {
                return field;
            }
        }
        return null;
    }

    /** All 50 CSV columns: 44 dictionary columns followed by the 6 supporting columns. */
    public static List<String> csvColumns() {
        List<String> cols = new ArrayList<>(FIELDS.size() + SUPPORTING.size());
        for (Field field : FIELDS) {
            cols.add(field.column);
        }
        cols.addAll(SUPPORTING);
        return Collections.unmodifiableList(cols);
    }
}
