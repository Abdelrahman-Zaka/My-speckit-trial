package com.example.fbradioprobe.data.enums;

/** Reason codes for NULL values (constitution v1.1.0, principle II). Exactly one per NULL. */
public enum NullReason {
    NOT_COLLECTABLE_NON_ROOT,
    PERMISSION_DENIED,
    PERMISSION_LIMITED,
    DEVICE_DID_NOT_REPORT,
    NOT_APPLICABLE_RAT,
    NO_SERVICE,
    /** The value does not exist because a precondition is not met (e.g. Facebook in background). */
    NOT_APPLICABLE_STATE
}
