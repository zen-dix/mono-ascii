package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.PowerManager;
import android.os.StatFs;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Locale;

public class SystemWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_SYS_STYLE = "com.mono.asciiwidgets.ACTION_SYS_STYLE";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 160; }

    @Override
    protected void bindCustomViews(Context ctx, android.widget.RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        android.content.Intent i = new android.content.Intent(ctx, SystemWidgetProvider.class);
        i.setAction(ACTION_SYS_STYLE);
        rv.setOnClickPendingIntent(R.id.widget_root, android.app.PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 4, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_SYS_STYLE.equals(intent.getAction())) {
            Prefs.setSysAsciiBars(context, !Prefs.isSysAsciiBars(context));
            android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, SystemWidgetProvider.class));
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

    private static long readSysLong(String path) {
        try (BufferedReader br = new BufferedReader(new FileReader(new File(path)))) {
            String line = br.readLine();
            if (line != null) return Long.parseLong(line.trim());
        } catch (Throwable ignored) {}
        return -1L;
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        // 1. Battery
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 80;
        boolean charging = false;
        float tempC = 32.0f;
        if (bat != null) {
            int rawLvl = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (rawLvl >= 0 && scale > 0) level = Math.round(rawLvl * 100f / scale);
            int status = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            charging = (status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL);
            tempC = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320) / 10f;
        }

        // 2. RAM
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        float ramFrac = 0.5f;
        String ramStr = "RAM";
        if (am != null) {
            am.getMemoryInfo(mi);
            double totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            double usedGb = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            ramFrac = (float) (usedGb / Math.max(0.1, totalGb));
            ramStr = String.format(Locale.US, "%.1f/%.0fG", usedGb, totalGb);
        }

        // 3. Storage
        StatFs sfFs = new StatFs(Environment.getDataDirectory().getPath());
        double totalSt = sfFs.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
        double freeSt = sfFs.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
        double usedSt = totalSt - freeSt;
        float stFrac = (float) (usedSt / Math.max(1.0, totalSt));
        String stStr = String.format(Locale.US, "%.0f/%.0fG", usedSt, totalSt);

        // 4. CPU / Thermal
        int cores = Runtime.getRuntime().availableProcessors();
        float cpuFrac = 0.35f;
        String cpuStr = cores + "C · OK";
        long maxKHz = 0L;
        long curKHz = 0L;
        for (int idx = cores - 1; idx >= 0; idx--) {
            long m = readSysLong("/sys/devices/system/cpu/cpu" + idx + "/cpufreq/cpuinfo_max_freq");
            long cur = readSysLong("/sys/devices/system/cpu/cpu" + idx + "/cpufreq/scaling_cur_freq");
            if (m > 0 && cur > 0) {
                maxKHz = m;
                curKHz = cur;
                break;
            }
        }
        if (maxKHz > 0 && curKHz > 0) {
            cpuFrac = Math.max(0.08f, Math.min(1f, curKHz / (float) maxKHz));
            cpuStr = String.format(Locale.US, "%dC · %.1fG", cores, curKHz / 1_000_000.0);
        } else if (Build.VERSION.SDK_INT >= 29) {
            try {
                PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    int th = pm.getCurrentThermalStatus();
                    cpuFrac = Math.min(1f, (th + 1) / 6f);
                    String[] thNames = { "COOL", "LIGHT", "MOD", "SVR", "CRIT", "EMRG" };
                    cpuStr = cores + "C · " + thNames[Math.min(th, thNames.length - 1)];
                }
            } catch (Throwable ignored) {}
        }

        // 5. Media Volume
        float volFrac = 0.5f;
        String volStr = "50%";
        try {
            AudioManager aud = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (aud != null) {
                int maxV = Math.max(1, aud.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                int curV = aud.getStreamVolume(AudioManager.STREAM_MUSIC);
                volFrac = curV / (float) maxV;
                int pct = Math.round(volFrac * 100f);
                volStr = (pct == 0) ? "MUTE" : (pct + "%");
            }
        } catch (Throwable ignored) {}

        // Network & Uptime in Header
        String netLabel = "OFF";
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network nw = cm.getActiveNetwork();
                NetworkCapabilities nc = cm.getNetworkCapabilities(nw);
                if (nc != null) {
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) netLabel = "WI-FI";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) netLabel = "CELL";
                    else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) netLabel = "ETH";
                    else netLabel = "NET";
                }
            }
        } catch (Throwable ignored) {}

        long upMin = SystemClock.elapsedRealtime() / 60000L;
        String upStr = String.format(Locale.US, "%dh%02dm", upMin / 60L, upMin % 60L);
        String hdrRight = (frameIdx >= 0 && (frameIdx & 1) == 0 ? "* " : "") + netLabel + " · " + upStr;
        AsciiDraw.drawTuiFrame(sf, "SYS // TELEMETRY", hdrRight);

        String[] labels = { charging ? "CHG" : "BAT", "RAM", "DSK", "CPU", "VOL" };
        String[] values = {
            String.format(Locale.US, "%d%% %.0f°", level, tempC),
            ramStr,
            stStr,
            cpuStr,
            volStr
        };
        float[] fracs = { level / 100f, ramFrac, stFrac, cpuFrac, volFrac };

        boolean compact = dpW < 205;
        boolean tightH = dpH < 130;

        float fontSize = tightH ? 7.6f * s : 8.4f * s;
        Paint lblP = AsciiDraw.monoPaint(fontSize, pal.inkSecondary, true);
        Paint valP = AsciiDraw.monoPaint(fontSize, pal.inkPrimary, false);
        valP.setTextAlign(Paint.Align.RIGHT);

        float startY = tightH ? 25f * s : 28f * s;
        float bottomPad = tightH ? 10f * s : 12f * s;
        float availH = Math.max(55f * s, sf.h - startY - bottomPad);
        float step = availH / 5f;

        boolean asciiBars = Prefs.isSysAsciiBars(ctx);
        if (!compact) {
            float barX = padX + 36f * s;
            float valSpace = 66f * s;
            float barW = Math.max(30f * s, sf.w - padX - barX - valSpace);
            float barH = Math.min(7.5f * s, step * 0.42f);
            int asciiCols = Math.max(8, Math.min(18, Math.round(barW / (fontSize * 0.62f)) - 2));
            for (int i = 0; i < 5; i++) {
                float y = startY + i * step + step * 0.45f;
                boolean waveRow = frameIdx >= 0 && (i % 4 == frameIdx);
                lblP.setColor(waveRow ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkSecondary);
                float drawFrac = waveRow ? Math.min(1f, fracs[i] + 0.06f) : fracs[i];
                c.drawText(labels[i], padX, y, lblP);
                c.drawText(values[i], sf.w - padX, y, valP);
                if (asciiBars) {
                    c.drawText(AsciiDraw.makeAsciiBar(drawFrac, asciiCols, pal), barX, y, lblP);
                } else {
                    AsciiDraw.drawSegmentedBar(c, barX, y - barH * 0.85f, barW, barH, drawFrac, 16, pal);
                }
            }
        } else {
            float barH = Math.min(4.2f * s, step * 0.24f);
            for (int i = 0; i < 5; i++) {
                float rowTop = startY + i * step;
                float textY = rowTop + step * 0.42f;
                boolean waveRow = frameIdx >= 0 && (i % 4 == frameIdx);
                lblP.setColor(waveRow ? (pal.hasAccent ? pal.accent : pal.inkPrimary) : pal.inkSecondary);
                float drawFrac = waveRow ? Math.min(1f, fracs[i] + 0.06f) : fracs[i];
                c.drawText(labels[i], padX, textY, lblP);
                c.drawText(values[i], sf.w - padX, textY, valP);
                if (asciiBars) {
                    c.drawText(AsciiDraw.makeAsciiBar(drawFrac, 10, pal), padX, textY + 8f * s, lblP);
                } else {
                    AsciiDraw.drawSegmentedBar(c, padX, textY + 3f * s, sf.w - padX * 2f, barH, drawFrac, 12, pal);
                }
            }
        }

        return sf.bitmap;
    }
}
