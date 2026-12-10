package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.TrafficStats;
import android.os.BatteryManager;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;

public class BtopWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 148; }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, true);
    }

    private static long readLong(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(new File(path)))) {
            String line = br.readLine();
            if (line != null) return Long.parseLong(line.trim());
        } catch (Throwable ignored) {}
        return -1L;
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean recordSample) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        // Per-core CPU frequency ratio
        int cores = Math.min(8, Math.max(1, Runtime.getRuntime().availableProcessors()));
        float[] coreLoads = new float[cores];
        float sumLoad = 0f;
        for (int i = 0; i < cores; i++) {
            long cur = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            long max = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
            float ratio = (cur > 0 && max > 0) ? Math.max(0.05f, Math.min(1f, cur / (float) max)) : 0.25f;
            coreLoads[i] = ratio;
            sumLoad += ratio;
        }
        float avgCpuPct = (sumLoad / cores) * 100f;

        // RAM
        float memFrac = 0.5f;
        String memStr = "RAM";
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            memFrac = (float) (used / Math.max(0.1, tot));
            memStr = String.format(Locale.US, "%.1f/%.0fG %d%%", used, tot, Math.round(memFrac * 100f));
        }

        // Battery temp
        float tempC = 33.0f;
        int batPct = 80;
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bat != null) {
            tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 330) / 10f;
            int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (r >= 0 && sc > 0) batPct = Math.round(r * 100f / sc);
        }

        // Network RX / TX KB/s
        long nowMs = System.currentTimeMillis();
        long rx = Math.max(0L, TrafficStats.getTotalRxBytes());
        long tx = Math.max(0L, TrafficStats.getTotalTxBytes());
        float rxKbps = 0f;
        float txKbps = 0f;
        long[] prev = Prefs.getLastNetSample(ctx);
        if (prev[0] >= 0 && prev[2] > 0) {
            float dt = Math.max(0.5f, (nowMs - prev[2]) / 1000f);
            if (rx >= prev[0]) rxKbps = (rx - prev[0]) / 1024f / dt;
            if (tx >= prev[1]) txKbps = (tx - prev[1]) / 1024f / dt;
        }
        if (recordSample) {
            Prefs.setLastNetSample(ctx, rx, tx, nowMs);
            Prefs.appendBtopSample(ctx, avgCpuPct, rxKbps);
        }

        float[] cpuHist = Prefs.getBtopCpuHist(ctx);
        float[] rxHist = Prefs.getBtopRxHist(ctx);

        AsciiDraw.drawHeader(sf, "BTOP // LIVE", String.format(Locale.US, "%.1f°C · %d%%  ↻", tempC, batPct));

        boolean wide = dpW >= 210;
        String[] blocks = { "▁", "▂", "▃", "▄", "▅", "▆", "▇", "█" };

        if (wide) {
            // Left box: CPU history sparkline + C0..C7 core bars
            float leftW = (sf.w - padX * 2f) * 0.48f;
            Paint lblP = AsciiDraw.monoPaint(8.2f * s, pal.inkSecondary, true);
            Paint valP = AsciiDraw.monoPaint(8.2f * s, pal.inkPrimary, true);
            valP.setTextAlign(Paint.Align.RIGHT);

            c.drawText("CPU", padX, 43f * s, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", padX + leftW, 43f * s, valP);
            AsciiDraw.drawSparkline(c, cpuHist, padX, 48f * s, leftW, Math.max(18f * s, sf.h - 94f * s), pal, false);

            // Per-core bars C0..C7 at bottom-left
            StringBuilder coreSb = new StringBuilder();
            for (int i = 0; i < cores; i++) {
                int idx = Math.min(7, Math.max(0, Math.round(coreLoads[i] * 7f)));
                coreSb.append('C').append(i).append(':').append(blocks[idx]);
                if (i < cores - 1) coreSb.append(' ');
            }
            Paint coreP = AsciiDraw.monoPaint(7.2f * s, pal.inkSecondary, false);
            c.drawText(coreSb.toString(), padX, sf.h - 11f * s, coreP);

            // Right box: MEM + NET RX/TX + RX sparkline
            float rxX = padX + leftW + 14f * s;
            float rxW = sf.w - padX - rxX;

            c.drawText("MEM", rxX, 43f * s, lblP);
            c.drawText(memStr, sf.w - padX, 43f * s, valP);
            AsciiDraw.drawSegmentedBar(c, rxX, 48f * s, rxW, 7f * s, memFrac, 14, pal);

            String rxTxt = formatRate(rxKbps);
            String txTxt = formatRate(txKbps);
            c.drawText("NET", rxX, 71f * s, lblP);
            c.drawText("↓" + rxTxt + " ↑" + txTxt, sf.w - padX, 71f * s, valP);
            AsciiDraw.drawSparkline(c, rxHist, rxX, 76f * s, rxW, Math.max(16f * s, sf.h - 90f * s), pal, false);
        } else {
            // Compact 2x2 btop
            Paint lblP = AsciiDraw.monoPaint(7.8f * s, pal.inkSecondary, true);
            Paint valP = AsciiDraw.monoPaint(7.8f * s, pal.inkPrimary, true);
            valP.setTextAlign(Paint.Align.RIGHT);

            c.drawText("CPU", padX, 41f * s, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", sf.w - padX, 41f * s, valP);
            AsciiDraw.drawSparkline(c, cpuHist, padX, 45f * s, sf.w - padX * 2f, 22f * s, pal, false);

            StringBuilder coreSb = new StringBuilder();
            for (int i = 0; i < cores; i++) {
                int idx = Math.min(7, Math.max(0, Math.round(coreLoads[i] * 7f)));
                coreSb.append(blocks[idx]);
                if (i < cores - 1) coreSb.append(' ');
            }
            c.drawText("CORES", padX, 82f * s, lblP);
            c.drawText(coreSb.toString(), sf.w - padX, 82f * s, valP);

            c.drawText("MEM", padX, 97f * s, lblP);
            c.drawText(memStr, sf.w - padX, 97f * s, valP);
            AsciiDraw.drawSegmentedBar(c, padX, 102f * s, sf.w - padX * 2f, 5f * s, memFrac, 12, pal);

            c.drawText("NET", padX, sf.h - 10f * s, lblP);
            c.drawText("↓" + formatRate(rxKbps) + " ↑" + formatRate(txKbps), sf.w - padX, sf.h - 10f * s, valP);
        }

        return sf.bitmap;
    }

    private static String formatRate(float kbps) {
        if (kbps >= 1024f) {
            return String.format(Locale.US, "%.1fM", kbps / 1024f);
        }
        return String.format(Locale.US, "%.0fK", kbps);
    }
}
