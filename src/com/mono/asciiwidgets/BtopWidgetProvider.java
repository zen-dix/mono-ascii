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
    protected boolean needsNetworkRefresh(Context ctx, boolean explicitRefresh) {
        long[] prev = Prefs.getLastNetSample(ctx);
        return explicitRefresh || prev[2] == 0L;
    }

    @Override
    protected void performNetworkFetch(Context ctx) {
        try {
            long rx1 = Math.max(0L, TrafficStats.getTotalRxBytes());
            long tx1 = Math.max(0L, TrafficStats.getTotalTxBytes());
            long t1 = System.currentTimeMillis();
            Prefs.setLastNetSample(ctx, rx1, tx1, t1);
            Thread.sleep(250);
        } catch (Throwable ignored) {}
    }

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

        int cores = Math.min(8, Math.max(1, Runtime.getRuntime().availableProcessors()));
        float[] coreLoads = new float[cores];
        float sumLoad = 0f;
        for (int i = 0; i < cores; i++) {
            long cur = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/scaling_cur_freq");
            long max = readLong("/sys/devices/system/cpu/cpu" + i + "/cpufreq/cpuinfo_max_freq");
            float ratio = (cur > 0 && max > 0) ? Math.max(0.08f, Math.min(1f, cur / (float) max)) : 0.25f;
            coreLoads[i] = ratio;
            sumLoad += ratio;
        }
        float avgCpuPct = (sumLoad / cores) * 100f;

        float memFrac = 0.5f;
        String memStr = "RAM";
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
                memFrac = (float) (used / Math.max(0.1, tot));
                memStr = String.format(Locale.US, "%.1f/%.0fG %d%%", used, tot, Math.round(memFrac * 100f));
            }
        } catch (Throwable ignored) {}

        float tempC = 33.0f;
        int batPct = 80;
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 330) / 10f;
                int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (r >= 0 && sc > 0) batPct = Math.round(r * 100f / sc);
            }
        } catch (Throwable ignored) {}

        long nowMs = System.currentTimeMillis();
        long rx = 0L;
        long tx = 0L;
        try {
            rx = Math.max(0L, TrafficStats.getTotalRxBytes());
            tx = Math.max(0L, TrafficStats.getTotalTxBytes());
        } catch (Throwable ignored) {}
        float rxKbps = 0f;
        float txKbps = 0f;
        long[] prev = Prefs.getLastNetSample(ctx);
        if (prev[0] >= 0 && prev[2] > 0) {
            float dt = Math.max(0.2f, (nowMs - prev[2]) / 1000f);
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
        if (wide) {
            float leftW = (sf.w - padX * 2f) * 0.47f;
            Paint lblP = AsciiDraw.monoPaint(8.2f * s, pal.inkSecondary, true);
            Paint valP = AsciiDraw.monoPaint(8.2f * s, pal.inkPrimary, true);
            valP.setTextAlign(Paint.Align.RIGHT);

            c.drawText("CPU", padX, 42f * s, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", padX + leftW, 42f * s, valP);
            float sparkH = Math.max(18f * s, (sf.h - 46f * s) * 0.42f);
            AsciiDraw.drawSparkline(c, cpuHist, padX, 47f * s, leftW, sparkH, pal, false);

            // Graphical per-core bars C0..C7 cleanly sized inside leftW
            float coreTop = 47f * s + sparkH + 7f * s;
            float coreBot = sf.h - 10f * s;
            drawCoreBars(c, coreLoads, padX, coreTop, leftW, Math.max(14f * s, coreBot - coreTop), s, pal);

            // Right box: MEM + NET RX/TX + RX sparkline
            float rxX = padX + leftW + 14f * s;
            float rxW = sf.w - padX - rxX;

            c.drawText("MEM", rxX, 42f * s, lblP);
            c.drawText(memStr, sf.w - padX, 42f * s, valP);
            AsciiDraw.drawSegmentedBar(c, rxX, 47f * s, rxW, 6.5f * s, memFrac, 14, pal);

            c.drawText("NET", rxX, 69f * s, lblP);
            c.drawText("↓" + formatRate(rxKbps) + " ↑" + formatRate(txKbps), sf.w - padX, 69f * s, valP);
            AsciiDraw.drawSparkline(c, rxHist, rxX, 74f * s, rxW, Math.max(16f * s, sf.h - 86f * s), pal, false);
        } else {
            // Compact 2x2 btop proportional to sf.h
            Paint lblP = AsciiDraw.monoPaint(7.6f * s, pal.inkSecondary, true);
            Paint valP = AsciiDraw.monoPaint(7.6f * s, pal.inkPrimary, true);
            valP.setTextAlign(Paint.Align.RIGHT);

            float yTop = 39f * s;
            float avail = Math.max(55f * s, sf.h - yTop - 9f * s);
            c.drawText("CPU", padX, yTop, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", sf.w - padX, yTop, valP);
            AsciiDraw.drawSparkline(c, cpuHist, padX, yTop + 3f * s, sf.w - padX * 2f, avail * 0.25f, pal, false);

            float coreY = yTop + avail * 0.34f;
            drawCoreBars(c, coreLoads, padX, coreY, sf.w - padX * 2f, avail * 0.26f, s, pal);

            float memY = yTop + avail * 0.72f;
            c.drawText("MEM", padX, memY, lblP);
            c.drawText(memStr, sf.w - padX, memY, valP);
            AsciiDraw.drawSegmentedBar(c, padX, memY + 3f * s, sf.w - padX * 2f, 4.5f * s, memFrac, 12, pal);

            c.drawText("NET", padX, sf.h - 9f * s, lblP);
            c.drawText("↓" + formatRate(rxKbps) + " ↑" + formatRate(txKbps), sf.w - padX, sf.h - 9f * s, valP);
        }

        return sf.bitmap;
    }

    private static void drawCoreBars(Canvas c, float[] loads, float x, float y, float w, float h,
                                     float s, ThemePalette pal) {
        int n = loads.length;
        float gap = Math.max(2f * s, w * 0.025f);
        float colW = (w - gap * (n - 1)) / n;
        float lblH = 8f * s;
        float barAreaH = Math.max(6f * s, h - lblH);
        Paint bp = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint lp = AsciiDraw.monoPaint(6.5f * s, pal.inkMuted, false);
        lp.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < n; i++) {
            float bx = x + i * (colW + gap);
            bp.setColor(pal.levelColors[0]);
            c.drawRoundRect(bx, y, bx + colW, y + barAreaH, 1.5f * s, 1.5f * s, bp);

            float bh = Math.max(2f * s, loads[i] * barAreaH);
            int lvl = loads[i] > 0.75f ? 4 : (loads[i] > 0.45f ? 3 : 2);
            bp.setColor(pal.levelColors[lvl]);
            c.drawRoundRect(bx, y + barAreaH - bh, bx + colW, y + barAreaH, 1.5f * s, 1.5f * s, bp);

            c.drawText(String.valueOf(i), bx + colW * 0.5f, y + barAreaH + lblH * 0.85f, lp);
        }
    }

    private static String formatRate(float kbps) {
        if (kbps >= 1024f) {
            return String.format(Locale.US, "%.1fM", kbps / 1024f);
        }
        return String.format(Locale.US, "%.0fK", kbps);
    }
}
