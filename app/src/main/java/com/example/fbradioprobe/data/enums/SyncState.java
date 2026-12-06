package com.example.fbradioprobe.data.enums;

/** Row export status (spec FR-023). UPLOADED and FAILED are reserved and never set in v1. */
public enum SyncState {
    PENDING,
    EXPORTED,
    UPLOADED,
    FAILED
}
