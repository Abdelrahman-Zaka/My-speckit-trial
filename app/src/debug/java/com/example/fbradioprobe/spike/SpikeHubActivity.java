package com.example.fbradioprobe.spike;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Debug-only launcher "FbRP Spikes": grants access, starts one spike at a time in the
 * location-type foreground service (only from this visible activity) and shows status.
 */
public final class SpikeHubActivity extends Activity {

    private static final String[] SPIKES = {"S1", "S2", "S3", "S6", "S7"};
    private static final String[] LABELS = {
            "S1 radio dump (10 min)",
            "S2 bandwidth / CA (with PC capture)",
            "S3 location + cell info while Facebook is in front",
            "S6 Facebook foreground latency (with PC capture)",
            "S7 cell-info refresh rate (10 min)"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<Button> startButtons = new ArrayList<>();
    private TextView status;
    private Button stopButton;

    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            render();
            ui.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(pad, pad * 2, pad, pad);

        TextView title = new TextView(this);
        title.setText("FbRadioProbe research spikes (debug build only)");
        title.setTextSize(18);
        col.addView(title);

        addButton(col, "1. Grant location (Precise), phone, notifications", v -> requestPermissions(new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.READ_PHONE_STATE, Manifest.permission.POST_NOTIFICATIONS}, 1));
        addButton(col, "2. Usage access: turn on for FbRadioProbe", v ->
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)));
        addButton(col, "3. App info: Battery -> Unrestricted", v ->
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null))));

        for (int i = 0; i < SPIKES.length; i++) {
            final String spike = SPIKES[i];
            startButtons.add(addButton(col, "Start " + LABELS[i], v -> S3ProbeService.start(this, spike)));
        }
        stopButton = addButton(col, "STOP current spike", v -> S3ProbeService.stop(this));

        status = new TextView(this);
        status.setPadding(0, pad, 0, 0);
        status.setTextIsSelectable(true);
        col.addView(status);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(col);
        setContentView(scroll);
    }

    private Button addButton(LinearLayout col, String text, android.view.View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        col.addView(b, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return b;
    }

    @Override
    protected void onResume() {
        super.onResume();
        ui.post(refresh);
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        boolean fine = S3ProbeService.granted(this, Manifest.permission.ACCESS_FINE_LOCATION) == 1;
        boolean phone = S3ProbeService.granted(this, Manifest.permission.READ_PHONE_STATE) == 1;
        boolean usage = FbForegroundTracker.hasUsageAccess(this);
        String running = S3ProbeService.runningSpike;
        SpikeLog log = S3ProbeService.runningLog;

        for (int i = 0; i < SPIKES.length; i++) {
            boolean needsUsage = SPIKES[i].equals("S6");
            startButtons.get(i).setEnabled(running == null && fine && phone && (!needsUsage || usage));
        }
        // always enabled: STOP is harmless when idle and must never be unreachable
        stopButton.setEnabled(true);

        StringBuilder b = new StringBuilder();
        b.append("Access: ").append(S3ProbeService.permissionSummary(this)).append('\n');
        if (!fine || !phone) {
            b.append("-> Step 1 needed: choose Precise location and Allow phone.\n");
        }
        if (!usage) {
            b.append("-> Step 2 needed for S6 (and Facebook state in S3).\n");
        }
        if (running != null) {
            long s = (SystemClock.elapsedRealtime() - S3ProbeService.startedElapsed) / 1000;
            b.append("\nRUNNING ").append(running).append("  ").append(s / 60).append(" min ")
                    .append(s % 60).append(" s\nfile: ").append(S3ProbeService.runningFile)
                    .append("\nlines: ").append(log == null ? 0 : log.lineCount()).append('\n');
        } else {
            b.append("\nIdle.\n");
        }
        File[] files = new File(getFilesDir(), SpikeLog.DIR).listFiles();
        b.append("\nSaved logs:\n");
        if (files == null || files.length == 0) {
            b.append("(none)\n");
        } else {
            Arrays.sort(files);
            for (File f : files) {
                b.append(f.getName()).append("  ").append(f.length() / 1024).append(" KB\n");
            }
        }
        status.setText(b.toString());
    }
}
