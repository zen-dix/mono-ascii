package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.net.TrafficStats;
import android.os.BatteryManager;
import android.os.Debug;
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class BtopWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_CYCLE_MODE = "com.mono.asciiwidgets.ACTION_BTOP_CYCLE";

    private static final int MODE_CORES = 0;
    private static final int MODE_PROCS = 1;
    private static final int MODE_POWER = 2;

    // /proc/stat delta snapshot (accessed only on worker threads)
    private static long prevProcTotal = -1L;
    private static long prevProcIdle = -1L;
    private static float lastProcCpuPct = -1f;

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 148; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent ci = new Intent(ctx, BtopWidgetProvider.class);
        ci.setAction(ACTION_CYCLE_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 7, ci, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_CYCLE_MODE.equals(intent.getAction())) {
            int next = (Prefs.getBtopMode(context) + 1) % 3;
            Prefs.setBtopMode(context, next);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, BtopWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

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
            Thread.sleep(220);
        } catch (Throwable ignored) {}
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, true, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx == 0, frameIdx);
    }

    private static long readLong(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(new File(path)))) {
            String line = br.readLine();
            if (line != null) return Long.parseLong(line.trim());
        } catch (Throwable ignored) {}
        return -1L;
    }

    private static String readFirstLine(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(new File(path)))) {
            return br.readLine();
        } catch (Throwable ignored) {}
        return null;
    }

    private static float sampleProcStatPct() {
        String line = readFirstLine("/proc/stat");
        if (line == null || !line.startsWith("cpu ")) return -1f;
        try {
            String[] p = line.trim().split("\\s+");
            if (p.length >= 5) {
                long user = Long.parseLong(p[1]);
                long nice = Long.parseLong(p[2]);
                long sys = Long.parseLong(p[3]);
                long idle = Long.parseLong(p[4]);
                long iowait = p.length > 5 ? Long.parseLong(p[5]) : 0L;
                long irq = p.length > 6 ? Long.parseLong(p[6]) : 0L;
                long sirq = p.length > 7 ? Long.parseLong(p[7]) : 0L;
                long tot = user + nice + sys + idle + iowait + irq + sirq;
                long idleAll = idle + iowait;
                if (prevProcTotal > 0 && tot > prevProcTotal) {
                    long dt = tot - prevProcTotal;
                    long di = idleAll - prevProcIdle;
                    lastProcCpuPct = Math.max(1f, Math.min(100f, ((dt - di) * 100f) / dt));
                }
                prevProcTotal = tot;
                prevProcIdle = idleAll;
            }
        } catch (Throwable ignored) {}
        return lastProcCpuPct;
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean recordSample) {
        return render(ctx, dpW, dpH, recordSample, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, boolean recordSample, int frameIdx) {
        int mode = Prefs.getBtopMode(ctx);
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        if (mode == MODE_PROCS) {
            renderProcsMode(ctx, sf, dpW, frameIdx);
        } else if (mode == MODE_POWER) {
            renderPowerMode(ctx, sf, dpW, recordSample, frameIdx);
        } else {
            renderCoresMode(ctx, sf, dpW, recordSample, frameIdx);
        }
        return sf.bitmap;
    }

    private static void renderCoresMode(Context ctx, AsciiDraw.Surface sf, int dpW, boolean recordSample, int frameIdx) {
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
        float statPct = sampleProcStatPct();
        float avgCpuPct = statPct > 0f ? statPct : (sumLoad / cores) * 100f;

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
        long rx = 0L, tx = 0L;
        try {
            rx = Math.max(0L, TrafficStats.getTotalRxBytes());
            tx = Math.max(0L, TrafficStats.getTotalTxBytes());
        } catch (Throwable ignored) {}
        float rxKbps = 0f, txKbps = 0f;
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

        String pulse = (frameIdx >= 0 && (frameIdx & 1) == 0) ? " *" : "";
        AsciiDraw.drawTuiFrame(sf, "BTOP // CORES", String.format(Locale.US, "%.1f°C · %d%%%s", tempC, batPct, pulse));

        boolean wide = dpW >= 210;
        if (wide) {
            float leftW = (sf.w - padX * 2f) * 0.47f;
            Paint lblP = AsciiDraw.pooledMonoPaint(0, 8.2f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            Paint valP = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.inkPrimary, true, Paint.Align.RIGHT);

            c.drawText("CPU", padX, 40f * s, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", padX + leftW, 40f * s, valP);
            float sparkH = Math.max(18f * s, (sf.h - 46f * s) * 0.42f);
            AsciiDraw.drawSparkline(c, cpuHist, padX, 45f * s, leftW, sparkH, pal, false);
            if (frameIdx >= 0) {
                float sx = padX + (leftW * ((frameIdx % 6) + 0.5f) / 6f);
                c.drawLine(sx, 45f * s, sx, 45f * s + sparkH, AsciiDraw.strokePaint(pal.accentSoft, Math.max(1f, 1.2f * s)));
            }

            float coreTop = 45f * s + sparkH + 7f * s;
            float coreBot = sf.h - 10f * s;
            drawCoreBars(c, coreLoads, padX, coreTop, leftW, Math.max(14f * s, coreBot - coreTop), s, pal, frameIdx);

            float rxX = padX + leftW + 14f * s;
            float rxW = sf.w - padX - rxX;

            c.drawText("MEM", rxX, 40f * s, lblP);
            c.drawText(memStr, sf.w - padX, 40f * s, valP);
            AsciiDraw.drawSegmentedBar(c, rxX, 45f * s, rxW, 6.5f * s,
                    frameIdx == 1 ? Math.min(1f, memFrac + 0.05f) : memFrac, 14, pal);

            c.drawText("NET", rxX, 67f * s, lblP);
            c.drawText("↓" + formatRate(rxKbps) + " ↑" + formatRate(txKbps), sf.w - padX, 67f * s, valP);
            float netSpH = Math.max(16f * s, sf.h - 86f * s);
            AsciiDraw.drawSparkline(c, rxHist, rxX, 72f * s, rxW, netSpH, pal, false);
            if (frameIdx >= 0) {
                float sx = rxX + (rxW * ((frameIdx % 6) + 0.5f) / 6f);
                c.drawLine(sx, 72f * s, sx, 72f * s + netSpH, AsciiDraw.strokePaint(pal.accentSoft, Math.max(1f, 1.2f * s)));
            }
        } else {
            Paint lblP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkSecondary, true, Paint.Align.LEFT);
            Paint valP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.inkPrimary, true, Paint.Align.RIGHT);

            float yTop = 37f * s;
            float avail = Math.max(55f * s, sf.h - yTop - 9f * s);
            c.drawText("CPU", padX, yTop, lblP);
            c.drawText(Math.round(avgCpuPct) + "%", sf.w - padX, yTop, valP);
            AsciiDraw.drawSparkline(c, cpuHist, padX, yTop + 3f * s, sf.w - padX * 2f, avail * 0.25f, pal, false);

            float coreY = yTop + avail * 0.34f;
            drawCoreBars(c, coreLoads, padX, coreY, sf.w - padX * 2f, avail * 0.26f, s, pal, frameIdx);

            float memY = yTop + avail * 0.72f;
            c.drawText("MEM", padX, memY, lblP);
            c.drawText(memStr, sf.w - padX, memY, valP);
            AsciiDraw.drawSegmentedBar(c, padX, memY + 3f * s, sf.w - padX * 2f, 4.5f * s,
                    frameIdx == 1 ? Math.min(1f, memFrac + 0.05f) : memFrac, 12, pal);

            c.drawText("NET", padX, sf.h - 9f * s, lblP);
            c.drawText("↓" + formatRate(rxKbps) + " ↑" + formatRate(txKbps), sf.w - padX, sf.h - 9f * s, valP);
        }
    }

    private static final class ProcRow {
        final int pid;
        final String name;
        final float rssMb;
        final String state;
        ProcRow(int pid, String name, float rssMb, String state) {
            this.pid = pid;
            this.name = name;
            this.rssMb = rssMb;
            this.state = state;
        }
    }

    private static void renderProcsMode(Context ctx, AsciiDraw.Surface sf, int dpW, int frameIdx) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        String loadAvg = readFirstLine("/proc/loadavg");
        String loadStr = "--";
        if (loadAvg != null) {
            String[] lp = loadAvg.trim().split("\\s+");
            if (lp.length >= 2) loadStr = "LD " + lp[0] + " " + lp[1];
        }

        List<ProcRow> rows = collectProcesses(ctx);
        AsciiDraw.drawTuiFrame(sf, "HTOP // PROCS", loadStr + (frameIdx >= 0 && (frameIdx & 1) == 0 ? " *" : ""));

        Paint hdrP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkMuted, true, Paint.Align.LEFT);
        Paint nameP = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.inkPrimary, false, Paint.Align.LEFT);
        Paint memP = AsciiDraw.pooledMonoPaint(2, 8.2f * s, pal.inkSecondary, true, Paint.Align.RIGHT);

        float startY = 39f * s;
        boolean wide = dpW >= 210;
        c.drawText(wide ? "PID    PROCESS                 RSS / ST" : "PID   TASK          RSS", padX, startY, hdrP);

        float rowTop = startY + 13f * s;
        float avail = Math.max(36f * s, sf.h - rowTop - 10f * s);
        int maxRows = wide ? 5 : 4;
        float step = avail / maxRows;
        int limit = Math.min(maxRows, rows.size());
        int activeIdx = (frameIdx >= 0 && limit > 0) ? (frameIdx % limit) : -1;

        for (int i = 0; i < limit; i++) {
            ProcRow pr = rows.get(i);
            float y = rowTop + i * step;
            boolean hi = (i == activeIdx);
            nameP.setColor(hi ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkPrimary);
            memP.setColor(hi ? pal.inkPrimary : pal.inkSecondary);
            String pidTxt = (hi ? ">" : " ") + String.format(Locale.US, "%-5d ", pr.pid);
            int maxCmd = wide ? 19 : 10;
            c.drawText(pidTxt + AsciiDraw.ellipsize(pr.name, maxCmd), padX, y, nameP);
            String rightVal = pr.rssMb > 0f
                    ? String.format(Locale.US, "%.0fM %s", pr.rssMb, pr.state)
                    : pr.state;
            c.drawText(rightVal, sf.w - padX, y, memP);
        }

        if (limit == 0) {
            c.drawText("NO READABLE PROCS", padX, rowTop + 10f * s, nameP);
        }
    }

    private static List<ProcRow> collectProcesses(Context ctx) {
        List<ProcRow> out = new ArrayList<>();
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
                if (procs != null && !procs.isEmpty()) {
                    int n = Math.min(12, procs.size());
                    int[] pids = new int[n];
                    for (int i = 0; i < n; i++) pids[i] = procs.get(i).pid;
                    Debug.MemoryInfo[] mis = am.getProcessMemoryInfo(pids);
                    for (int i = 0; i < n; i++) {
                        ActivityManager.RunningAppProcessInfo pi = procs.get(i);
                        String nm = pi.processName != null ? pi.processName : "app";
                        int dot = nm.lastIndexOf('.');
                        if (dot > 0 && dot + 1 < nm.length()) nm = nm.substring(dot + 1);
                        float mb = (mis != null && i < mis.length && mis[i] != null)
                                ? (mis[i].getTotalPss() / 1024f) : 0f;
                        String st = pi.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE
                                ? "RUN" : "BG";
                        out.add(new ProcRow(pi.pid, nm, mb, st));
                    }
                }
            }
        } catch (Throwable ignored) {}

        // Also include own process native/PSS & runtime threads summary if sparse
        if (out.isEmpty()) {
            int myPid = android.os.Process.myPid();
            String comm = readFirstLine("/proc/" + myPid + "/comm");
            float pssMb = (float) (Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0));
            out.add(new ProcRow(myPid, comm != null ? comm.trim() : "mono-ascii", Math.max(4f, pssMb), "ACT"));
        }

        // Append kernel/meminfo summary row as virtual row if space
        String memAvail = readMemInfoSummary();
        if (memAvail != null && out.size() < 5) {
            out.add(new ProcRow(0, memAvail, 0f, "MEM"));
        }

        Collections.sort(out, new Comparator<ProcRow>() {
            @Override
            public int compare(ProcRow a, ProcRow b) {
                if (a.pid == 0 && b.pid != 0) return 1;
                if (b.pid == 0 && a.pid != 0) return -1;
                return Float.compare(b.rssMb, a.rssMb);
            }
        });
        return out;
    }

    private static String readMemInfoSummary() {
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/meminfo"))) {
            long totKb = 0, availKb = 0;
            String line;
            int seen = 0;
            while ((line = br.readLine()) != null && seen < 2) {
                if (line.startsWith("MemTotal:")) {
                    totKb = parseMemKb(line);
                    seen++;
                } else if (line.startsWith("MemAvailable:")) {
                    availKb = parseMemKb(line);
                    seen++;
                }
            }
            if (totKb > 0) {
                return String.format(Locale.US, "kern.avail %.1f/%.0fG", availKb / 1048576.0, totKb / 1048576.0);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static long parseMemKb(String line) {
        String digits = line.replaceAll("[^0-9]", "");
        return digits.isEmpty() ? 0L : Long.parseLong(digits);
    }

    private static void renderPowerMode(Context ctx, AsciiDraw.Surface sf, int dpW, boolean recordSample, int frameIdx) {
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        BatteryManager bm = (BatteryManager) ctx.getSystemService(Context.BATTERY_SERVICE);
        int rawNow = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) : 0;
        int rawAvg = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) : 0;
        int capUah = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) : 0;

        float voltV = 3.85f;
        float tempC = 32.0f;
        int pct = 80;
        boolean charging = false;
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int mv = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 3850);
                voltV = mv > 100 ? (mv / 1000f) : 3.85f;
                tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) / 10f;
                int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (r >= 0 && sc > 0) pct = Math.round(r * 100f / sc);
                int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                charging = (st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL);
            }
        } catch (Throwable ignored) {}

        // Normalize microamperes vs milliamperes across Android HALs
        int maNow = Math.abs(rawNow) > 15_000 ? Math.round(rawNow / 1000f) : rawNow;
        int maAvg = Math.abs(rawAvg) > 15_000 ? Math.round(rawAvg / 1000f) : rawAvg;
        int absMa = Math.abs(maNow);
        if (absMa == 0) absMa = Math.abs(maAvg);
        int signedMa = charging ? absMa : -absMa;
        float watts = (absMa * voltV) / 1000f;

        if (recordSample && absMa > 0) {
            Prefs.appendBtopMaSample(ctx, absMa);
        }
        float[] maHist = Prefs.getBtopMaHist(ctx);

        String pTag = frameIdx >= 0 && (frameIdx & 1) == 0 ? " *" : "";
        AsciiDraw.drawTuiFrame(sf, "BTOP // POWER", String.format(Locale.US, "%s · %d%%%s", charging ? "CHG" : "BAT", pct, pTag));

        boolean wide = dpW >= 210;
        String maBig = (signedMa > 0 ? "+" : "") + signedMa + " mA";

        Paint bigP = AsciiDraw.pooledMonoPaint(0, (wide ? 21f : 17f) * s,
                (frameIdx == 0 && pal.hasAccent) ? pal.accent : pal.inkPrimary, true, Paint.Align.LEFT);
        c.drawText(maBig, padX, (wide ? 56f : 52f) * s, bigP);

        Paint subP = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.inkSecondary, false, Paint.Align.LEFT);
        String pwrLine = String.format(Locale.US, "%.2fW · %.2fV · %.1f°C", watts, voltV, tempC);
        c.drawText(pwrLine, padX, (wide ? 71f : 66f) * s, subP);

        String capLine = capUah > 0
                ? String.format(Locale.US, "CAP %d mAh · AVG %d mA", capUah / 1000, Math.abs(maAvg))
                : String.format(Locale.US, "AVG %d mA · %s", Math.abs(maAvg), charging ? "AC/USB" : "DRAIN");
        c.drawText(capLine, padX, (wide ? 84f : 78f) * s, subP);

        float spX = wide ? Math.max(padX + 135f * s, sf.w * 0.54f) : padX;
        float spY = wide ? 38f * s : 86f * s;
        float spW = sf.w - padX - spX;
        float spH = Math.max(16f * s, sf.h - spY - 12f * s);
        AsciiDraw.drawSparkline(c, maHist, spX, spY, spW, spH, pal, false);
        if (frameIdx >= 0) {
            float sx = spX + (spW * (frameIdx + 0.5f) / 4f);
            c.drawLine(sx, spY, sx, spY + spH, AsciiDraw.strokePaint(pal.accentSoft, Math.max(1f, 1.2f * s)));
        }
    }

    private static void drawCoreBars(Canvas c, float[] loads, float x, float y, float w, float h,
                                     float s, ThemePalette pal, int frameIdx) {
        int n = loads.length;
        float gap = Math.max(2f * s, w * 0.025f);
        float colW = (w - gap * (n - 1)) / n;
        float lblH = 8f * s;
        float barAreaH = Math.max(6f * s, h - lblH);
        Paint bp = AsciiDraw.fillPaint(pal.levelColors[0]);
        Paint lp = AsciiDraw.pooledMonoPaint(2, 6.5f * s, pal.inkMuted, false, Paint.Align.CENTER);

        for (int i = 0; i < n; i++) {
            float bx = x + i * (colW + gap);
            bp.setColor(pal.levelColors[0]);
            c.drawRoundRect(bx, y, bx + colW, y + barAreaH, 1.5f * s, 1.5f * s, bp);

            boolean wave = frameIdx >= 0 && ((i & 3) == frameIdx);
            float load = wave ? Math.min(1f, loads[i] + 0.14f) : loads[i];
            float bh = Math.max(2f * s, load * barAreaH);
            int lvl = load > 0.75f ? 4 : (load > 0.45f ? 3 : 2);
            bp.setColor(wave && pal.hasAccent ? pal.accent : pal.levelColors[lvl]);
            c.drawRoundRect(bx, y + barAreaH - bh, bx + colW, y + barAreaH, 1.5f * s, 1.5f * s, bp);

            lp.setColor(wave ? pal.inkPrimary : pal.inkMuted);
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
