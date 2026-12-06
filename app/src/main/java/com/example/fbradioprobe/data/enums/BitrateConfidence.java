package com.example.fbradioprobe.data.enums;

/** Confidence of estimated_bitrate_kbps (spec FR-015b). */
public enum BitrateConfidence {
    HIGH("high"),
    LOW("low");

    private final String csvValue;

    BitrateConfidence(String csvValue) {
        this.csvValue = csvValue;
    }

    public String csvValue() {
        return csvValue;
    }
}
