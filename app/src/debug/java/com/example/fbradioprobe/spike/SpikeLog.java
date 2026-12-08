package com.example.fbradioprobe.spike;

import android.content.Context;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;

import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Spike evidence writer: every line goes to logcat (tag {@code FbRadioProbe-<spike>}) and to
 * {@code files/spike/<spike>-<device>-<yyyyMMdd-HHmmss>.log} in app-private storage.
 *
 * <p>Line format: {@code <wall_ms> <elapsed_ms> <KIND> key=value ...}. wall_ms is the phone's UTC
 * epoch clock (same clock as {@code adb shell date +%s%3N} and {@code logcat -v epoch}), elapsed_ms is
 * {@link SystemClock#elapsedRealtime()} (same base as CellInfo/Location timestamps). Values are
 * logged raw, sentinels included, so the summary can count them.
 */
final class SpikeLog implements Closeable {

    static final String DIR = "spike";

    private final String tag;
    private final File file;
    private final BufferedWriter out;
    private long lines;

    private SpikeLog(String tag, File file) throws IOException {
        this.tag = tag;
        this.file = file;
        this.out = new BufferedWriter(new OutputStreamWriter(
                new FileOutputStream(file, false), StandardCharsets.UTF_8));
    }

    static SpikeLog open(Context ctx, String spike) throws IOException {
        File dir = new File(ctx.getFilesDir(), DIR);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        String device = Build.MODEL.replaceAll("[^A-Za-z0-9_-]", "_");
        return new SpikeLog("FbRadioProbe-" + spike, new File(dir, spike + "-" + device + "-" + stamp + ".log"));
    }

    synchronized void line(String kind, String keyValues) {
        String s = System.currentTimeMillis() + " " + SystemClock.elapsedRealtime() + " " + kind
                + (keyValues.isEmpty() ? "" : " " + keyValues);
        Log.i(tag, s);
        try {
            out.write(s);
            out.newLine();
            out.flush();
            lines++;
        } catch (IOException e) {
            Log.e(tag, "write failed", e);
        }
    }

    synchronized long lineCount() {
        return lines;
    }

    String fileName() {
        return file.getName();
    }

    @Override
    public synchronized void close() {
        try {
            out.close();
        } catch (IOException e) {
            Log.e(tag, "close failed", e);
        }
    }
}
