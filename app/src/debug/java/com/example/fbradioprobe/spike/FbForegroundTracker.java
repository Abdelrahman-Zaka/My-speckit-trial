package com.example.fbradioprobe.spike;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.Process;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Polls UsageStatsManager.queryEvents() and tracks whether a Facebook app is in front.
 * Privacy: only Facebook package names are returned; any other package is reported as OTHER.
 */
final class FbForegroundTracker {

    static final Set<String> FB = Set.of("com.facebook.katana", "com.facebook.lite");

    /** Re-query this far back so late-written events are still seen; duplicates are dropped. */
    private static final long OVERLAP_MS = 10_000;
    private static final int SEEN_CAP = 500;

    /** One activity event. */
    static final class Ev {
        final long eventMs;
        final String type;
        final String pkg;

        Ev(long eventMs, String type, String pkg) {
            this.eventMs = eventMs;
            this.type = type;
            this.pkg = pkg;
        }
    }

    private final UsageStatsManager usm;
    private final LinkedHashSet<String> seen = new LinkedHashSet<>();
    private long cursor;
    private final State state = new State();

    FbForegroundTracker(Context ctx) {
        usm = ctx.getSystemService(UsageStatsManager.class);
        cursor = System.currentTimeMillis() - 60_000;
    }

    static boolean hasUsageAccess(Context ctx) {
        AppOpsManager ops = ctx.getSystemService(AppOpsManager.class);
        return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(),
                ctx.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    /** New RESUMED/PAUSED/STOPPED events since the last poll, oldest first. */
    List<Ev> poll() {
        long now = System.currentTimeMillis();
        UsageEvents events = usm.queryEvents(cursor - OVERLAP_MS, now);
        cursor = now;
        List<Ev> out = new ArrayList<>();
        UsageEvents.Event e = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(e);
            String type = typeName(e.getEventType());
            if (type == null) {
                continue;
            }
            boolean fb = FB.contains(e.getPackageName());
            String key = e.getTimeStamp() + "/" + type + "/" + e.getPackageName() + "/" + e.getClassName();
            if (!seen.add(key)) {
                continue;
            }
            if (seen.size() > SEEN_CAP) {
                seen.remove(seen.iterator().next());
            }
            state.apply(fb, e.getClassName(), type);
            if (fb || type.equals("RESUMED")) {
                out.add(new Ev(e.getTimeStamp(), type, fb ? e.getPackageName() : "OTHER"));
            }
        }
        return out;
    }

    /** "1", "0" or "unknown". */
    String state() {
        return state.value();
    }

    /**
     * Foreground state machine, separate from UsageStatsManager so it can be unit tested.
     *
     * <p>Facebook is in front while the Facebook activity that resumed last has not paused or
     * stopped. A PAUSED/STOPPED event of a different (older) Facebook activity is ignored: when
     * Facebook moves between its own screens, the old screen's STOPPED arrives after the new
     * screen's RESUMED (seen in S6 on 2026-12-08, ImmersivePortraitActivity to ImmersiveActivity).
     * Any other app's RESUMED means Facebook is no longer in front.
     */
    static final class State {
        /** null until the first relevant event; "" when Facebook is known not to be in front. */
        private String fgClass;

        void apply(boolean fb, String cls, String type) {
            String c = cls == null ? "" : cls;
            if (fb) {
                if (type.equals("RESUMED")) {
                    fgClass = c;
                } else if (fgClass == null || fgClass.equals(c)) {
                    fgClass = "";
                }
            } else if (type.equals("RESUMED")) {
                fgClass = "";
            }
        }

        String value() {
            return fgClass == null ? "unknown" : (fgClass.isEmpty() ? "0" : "1");
        }
    }

    private static String typeName(int t) {
        switch (t) {
            case UsageEvents.Event.ACTIVITY_RESUMED:
                return "RESUMED";
            case UsageEvents.Event.ACTIVITY_PAUSED:
                return "PAUSED";
            case UsageEvents.Event.ACTIVITY_STOPPED:
                return "STOPPED";
            default:
                return null;
        }
    }
}
