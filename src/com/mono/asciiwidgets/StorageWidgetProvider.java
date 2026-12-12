package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;

/**
 * Disk & RAM Storage Gauge widget:
 * Reads internal /data StatFs, Android RAM (ActivityManager), and ZRAM/Swap (/proc/meminfo) off Main Thread.
 * Tap toggles between Storage/RAM overview and Swap/Cache breakdown.
 */
public class StorageWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_MODE = "com.mono.asciiwidgets.ACTION_STORAGE_MODE";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent i = new Intent(ctx, StorageWidgetProvider.class);
        i.setAction(ACTION_TOGGLE_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 6, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_MODE.equals(intent.getAction())) {
            Prefs.setStorageMode(context, (Prefs.getStorageMode(context) + 1) % 2);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, StorageWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return render(ctx, dpW, dpH, frameIdx);
    }

    private static long[] readSwapKb() {
        long total = 0L, free = 0L, cached = 0L;
        try (BufferedReader br = new BufferedReader(new FileReader(new File("/proc/meminfo")))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("SwapTotal:")) {
                    total = parseMemKb(line);
                } else if (line.startsWith("SwapFree:")) {
                    free = parseMemKb(line);
                } else if (line.startsWith("Cached:")) {
                    cached = parseMemKb(line);
                }
            }
        } catch (Throwable ignored) {}
        return new long[] { total, free, cached };
    }

    private static long parseMemKb(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length >= 2) {
            try { return Long.parseLong(parts[1]); } catch (NumberFormatException ignored) {}
        }
        return 0L;
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 15f * s;

        int mode = Prefs.getStorageMode(ctx);
        String[] ioTags = { "I/O*", "I/O+", "I/O.", "I/O:" };
        AsciiDraw.drawTuiFrame(sf, mode == 0 ? "DISK // RAM" : "SWAP // SYS",
                frameIdx >= 0 ? ioTags[frameIdx & 3] : (mode == 0 ? "FS" : "MEM"));

        double dskTotG = 128.0, dskAvailG = 64.0;
        try {
            StatFs st = new StatFs(Environment.getDataDirectory().getPath());
            dskTotG = Math.max(1.0, st.getTotalBytes() / (1024.0 * 1024.0 * 1024.0));
            dskAvailG = st.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
        } catch (Throwable ignored) {}
        double dskUsedG = Math.max(0.0, dskTotG - dskAvailG);
        float dskFrac = (float) Math.max(0.0, Math.min(1.0, dskUsedG / dskTotG));

        double ramTotG = 8.0, ramAvailG = 3.5;
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                ramTotG = Math.max(0.5, mi.totalMem / (1024.0 * 1024.0 * 1024.0));
                ramAvailG = mi.availMem / (1024.0 * 1024.0 * 1024.0);
            }
        } catch (Throwable ignored) {}
        double ramUsedG = Math.max(0.0, ramTotG - ramAvailG);
        float ramFrac = (float) Math.max(0.0, Math.min(1.0, ramUsedG / ramTotG));

        long[] sw = readSwapKb();
        double swTotG = sw[0] / (1024.0 * 1024.0);
        double swUsedG = Math.max(0.0, (sw[0] - sw[1]) / (1024.0 * 1024.0));
        double cachedG = sw[2] / (1024.0 * 1024.0);
        float swFrac = swTotG > 0.05 ? (float) Math.min(1.0, swUsedG / swTotG) : 0f;

        float availW = sf.w - padX * 2f;
        int segs = dpW >= 220 ? 18 : 11;
        Paint lblP = AsciiDraw.pooledMonoPaint(0, 8.2f * s, pal.inkSecondary, true, Paint.Align.LEFT);
        Paint valP = AsciiDraw.pooledMonoPaint(1, 8.2f * s, pal.inkPrimary, true, Paint.Align.RIGHT);
        Paint subP = AsciiDraw.pooledMonoPaint(2, 7.6f * s, pal.inkMuted, false, Paint.Align.LEFT);

        if (mode == 0) {
            float y1 = 42f * s;
            boolean w0 = frameIdx == 0;
            lblP.setColor(w0 && pal.hasAccent ? pal.accent : pal.inkSecondary);
            c.drawText("DSK", padX, y1, lblP);
            c.drawText(String.format(Locale.US, "%.0f/%.0fG · %d%%", dskUsedG, dskTotG, Math.round(dskFrac * 100f)),
                    sf.w - padX, y1, valP);
            AsciiDraw.drawSegmentedBar(c, padX, y1 + 4.5f * s, availW, 6.5f * s,
                    w0 ? Math.min(1f, dskFrac + 0.06f) : dskFrac, segs, pal);

            float y2 = 74f * s;
            boolean w1 = frameIdx == 1;
            lblP.setColor(w1 && pal.hasAccent ? pal.accent : pal.inkSecondary);
            c.drawText("RAM", padX, y2, lblP);
            c.drawText(String.format(Locale.US, "%.1f/%.0fG · %d%%", ramUsedG, ramTotG, Math.round(ramFrac * 100f)),
                    sf.w - padX, y2, valP);
            AsciiDraw.drawSegmentedBar(c, padX, y2 + 4.5f * s, availW, 6.5f * s,
                    w1 ? Math.min(1f, ramFrac + 0.06f) : ramFrac, segs, pal);

            float y3 = 106f * s;
            boolean w2 = frameIdx >= 2;
            lblP.setColor(w2 && pal.hasAccent ? pal.accent : pal.inkSecondary);
            c.drawText("ZRM", padX, y3, lblP);
            c.drawText(swTotG > 0.05
                    ? String.format(Locale.US, "%.1f/%.1fG", swUsedG, swTotG)
                    : "OFF", sf.w - padX, y3, valP);
            AsciiDraw.drawSegmentedBar(c, padX, y3 + 4.5f * s, availW, 6.5f * s,
                    (w2 && frameIdx == 2) ? Math.min(1f, swFrac + 0.06f) : swFrac, segs, pal);

            c.drawText(String.format(Locale.US, "FREE %.1fG DSK · %.1fG RAM", dskAvailG, ramAvailG),
                    padX, sf.h - 11f * s, subP);
        } else {
            long upM = SystemClock.elapsedRealtime() / 60000L;
            float y = 43f * s;
            float step = Math.max(18f * s, (sf.h - y - 14f * s) / 4f);
            String[] kList = { "DISK FREE", "RAM AVAIL", "PAGE CACHE", "UPTIME" };
            String[] vList = {
                String.format(Locale.US, "%.1f GB", dskAvailG),
                String.format(Locale.US, "%.2f GB", ramAvailG),
                String.format(Locale.US, "%.2f GB", cachedG),
                String.format(Locale.US, "%dh %02dm", upM / 60L, upM % 60L)
            };
            for (int i = 0; i < 4; i++) {
                boolean hi = frameIdx >= 0 && (frameIdx % 4 == i);
                lblP.setColor(hi && pal.hasAccent ? pal.accent : pal.inkSecondary);
                valP.setColor(hi ? pal.inkPrimary : pal.inkSecondary);
                c.drawText((hi ? "> " : "") + kList[i], padX, y + step * i, lblP);
                c.drawText(vList[i], sf.w - padX, y + step * i, valP);
            }
        }
        return sf.bitmap;
    }
}
