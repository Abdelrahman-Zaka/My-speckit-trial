package com.example.fbradioprobe.data.enums;

/** Source tier of estimated_bitrate_kbps (spec FR-015a). TIER1 is reserved and never emitted. */
public enum BitrateSource {
    TIER1("tier1"),
    TIER2("tier2"),
    TIER3("tier3"),
    NONE("none");

    private final String csvValue;

    BitrateSource(String csvValue) {
        this.csvValue = csvValue;
    }

    public String csvValue() {
        return csvValue;
    }
}
