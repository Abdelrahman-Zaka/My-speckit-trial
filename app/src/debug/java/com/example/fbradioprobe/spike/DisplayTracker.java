package com.example.fbradioprobe.spike;

import android.telephony.TelephonyCallback;
import android.telephony.TelephonyDisplayInfo;

/** Keeps the latest TelephonyDisplayInfo and logs each change as DISPCB. */
final class DisplayTracker extends TelephonyCallback implements TelephonyCallback.DisplayInfoListener {

    private final SpikeLog log;
    volatile TelephonyDisplayInfo latest;

    DisplayTracker(SpikeLog log) {
        this.log = log;
    }

    @Override
    public void onDisplayInfoChanged(TelephonyDisplayInfo info) {
        latest = info;
        log.line("DISPCB", RadioFormat.display(info));
    }
}
