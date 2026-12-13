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
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Build;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * TUI System Logs (dmesg / journalctl) scrolling live device kernel & telemetry feed.
 * Uses zero-bitmap 12-frame ViewFlipper (widget_anim12_logs) with live Battery, Net, RAM,
 * Audio & Uptime telemetry plus Linux boot/daemon lines. Pauses on SCREEN_OFF.
 */
public class SystemLogsWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_SYSLOGS_MODE";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] MODE_TITLES = {
        "DMESG -W // KERNEL STREAM  ↻",
        "JOURNALCTL -F // SYSTEMD  ↻",
        "UDEV & NET // LIVE EVENTS  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 142; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_logs; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getLogsMode(ctx);
        List<LogEntry> stream = collectEntries(ctx, mode);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_logs);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, MODE_TITLES[mode]);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = formatWindow(stream, 0, mode, pal, false);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            rv.setTextViewText(FRAME_IDS[f], formatWindow(stream, f, mode, pal, true));
        }

        Intent ni = new Intent(ctx, SystemLogsWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1951, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setLogsMode(context, (Prefs.getLogsMode(context) + 1) % MODE_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, SystemLogsWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        int mode = Prefs.getLogsMode(ctx);
        boolean clean = Prefs.isCleanArt(ctx);

        if (!clean) {
            AsciiDraw.drawTuiFrame(sf, MODE_TITLES[mode].replace("  ↻", ""), "LIVE");
        }

        List<LogEntry> entries = collectEntries(ctx, mode);
        int rows = 6;
        float topY = clean ? 18f * s : 33f * s;
        float lineH = Math.min(16.5f * s, (sf.h - topY - 10f * s) / (rows + 0.3f));
        float padX = 14f * s;

        Paint tagP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkMuted, true, Paint.Align.LEFT);
        Paint subP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkSecondary, true, Paint.Align.LEFT);
        Paint msgP = AsciiDraw.pooledMonoPaint(2, 7.6f * s, pal.inkPrimary, false, Paint.Align.LEFT);

        for (int i = 0; i < rows && i < entries.size(); i++) {
            LogEntry e = entries.get(i);
            float y = topY + i * lineH;
            c.drawText(e.prefix, padX, y, tagP);
            float px = padX + tagP.measureText(e.prefix);
            c.drawText(e.unit, px, y, subP);
            float ux = px + subP.measureText(e.unit);
            c.drawText(AsciiDraw.ellipsize(e.msg, 36), ux, y, msgP);
        }
        return sf.bitmap;
    }

    private static final class LogEntry {
        final String prefix;
        final String unit;
        final String msg;
        final boolean highlight;
        LogEntry(String prefix, String unit, String msg, boolean highlight) {
            this.prefix = prefix;
            this.unit = unit;
            this.msg = msg;
            this.highlight = highlight;
        }
    }

    private static List<LogEntry> collectEntries(Context ctx, int mode) {
        double upSec = SystemClock.elapsedRealtime() / 1000.0;
        String hhmmss = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());

        // Real battery telemetry
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = 80;
        String plug = "DISC";
        float bTemp = 31.0f;
        int volt = 4050;
        if (bat != null) {
            int raw = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (raw >= 0 && sc > 0) pct = Math.round(raw * 100f / sc);
            int plugged = bat.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            if (plugged == BatteryManager.BATTERY_PLUGGED_AC) plug = "AC-FAST";
            else if (plugged == BatteryManager.BATTERY_PLUGGED_USB) plug = "USB";
            else if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) plug = "QI";
            else plug = "DISCHRG";
            bTemp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 310) / 10f;
            volt = bat.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 4050);
        }

        // Real network state
        String netIf = "lo";
        String netState = "OFFLINE";
        int linkMbps = 0;
        boolean vpn = false;
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                Network nw = cm.getActiveNetwork();
                NetworkCapabilities nc = nw != null ? cm.getNetworkCapabilities(nw) : null;
                if (nc != null) {
                    vpn = nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                    if (nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                        netIf = "wlan0";
                        linkMbps = nc.getLinkDownstreamBandwidthKbps() / 1000;
                        netState = "UP " + (linkMbps > 0 ? linkMbps + "Mbps" : "READY");
                    } else if (nc.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                        netIf = "rmnet0";
                        netState = "CELL ACTIVE";
                    } else {
                        netIf = "eth0";
                        netState = "LINK UP";
                    }
                }
            }
        } catch (Throwable ignored) {}

        // Real RAM & audio
        double usedG = 3.2, totG = 8.0;
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            if (am != null) {
                am.getMemoryInfo(mi);
                totG = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                usedG = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            }
        } catch (Throwable ignored) {}

        int volPct = 50;
        try {
            AudioManager aud = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (aud != null) {
                int max = Math.max(1, aud.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                volPct = Math.round(aud.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max);
            }
        } catch (Throwable ignored) {}

        String arch = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "arm64";
        int cores = Runtime.getRuntime().availableProcessors();
        boolean isJournal = (mode == 1);

        List<LogEntry> list = new ArrayList<>();
        String[] units = {
            "kernel: ", "power: ", netIf + ": ", "sched: ", "mm: ",
            "thermal: ", "audio: ", "tty0: ", "systemd: ", "init: ",
            netIf + ": ", "batt: "
        };
        String[] msgs = {
            String.format(Locale.US, "Linux %s %s %dSMP", arch, Build.HARDWARE, cores),
            String.format(Locale.US, "BAT0=%d%% state=%s %dmV", pct, plug, volt),
            netState + (vpn ? " [tun0 VPN]" : " [NO-VPN]"),
            String.format(Locale.US, "cpu_online=0..%d governor=schedutil", Math.max(0, cores - 1)),
            String.format(Locale.US, "MemUsed %.1fG / %.0fG (zram active)", usedG, totG),
            String.format(Locale.US, "zone0 %.1fC PMIC nominal", bTemp),
            "ALSA PCM sink vol=" + volPct + "% [48kHz]",
            "fbcon monospace tty0 · alive=" + (Prefs.isMicroAnimEnabled(ctx) ? 1 : 0),
            "Started MONO//ASCII Widget Daemon v2.6",
            "SELinux enforcing · Android " + Build.VERSION.RELEASE,
            "icmp 1.1.1.1 rtt=" + (Prefs.getLastPingMs(ctx) > 0 ? Prefs.getLastPingMs(ctx) + "ms" : "idle"),
            "screen interactive=1 wake_lock=0"
        };

        for (int i = 0; i < units.length; i++) {
            double t = Math.max(0.1, upSec - (units.length - 1 - i) * 0.37);
            String pfx = isJournal
                    ? hhmmss + " "
                    : String.format(Locale.US, "[%6.2f] ", t);
            boolean hi = (i == 1 || i == 2 || i == 5);
            list.add(new LogEntry(pfx, units[i], msgs[i], hi));
        }
        return list;
    }

    private static CharSequence formatWindow(List<LogEntry> stream, int offset, int mode,
                                             ThemePalette pal, boolean showCursor) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        int n = stream.size();
        int visible = 5;
        int dimCol = pal.inkMuted;
        int accCol = pal.hasAccent ? pal.accent : pal.inkSecondary;
        int priCol = pal.inkPrimary;

        final int cols = 36;
        for (int r = 0; r < visible; r++) {
            LogEntry e = stream.get((offset + r) % n);
            appendSpan(sb, e.prefix, dimCol);
            appendSpan(sb, e.unit, e.highlight ? accCol : pal.inkSecondary);
            int used = e.prefix.length() + e.unit.length();
            int rem = Math.max(4, cols - used);
            String m = e.msg;
            if (m.length() > rem) {
                m = m.substring(0, rem);
            } else if (m.length() < rem) {
                StringBuilder pad = new StringBuilder(m);
                while (pad.length() < rem) pad.append(' ');
                m = pad.toString();
            }
            appendSpan(sb, m, priCol);
            sb.append('\n');
        }
        String prompt = (mode == 1) ? "journalctl> " : "dmesg> ";
        appendSpan(sb, prompt, accCol);
        String cur = (showCursor && (offset % 2 == 0)) ? "_" : " ";
        StringBuilder tail = new StringBuilder(cur);
        while (prompt.length() + tail.length() < cols) tail.append(' ');
        appendSpan(sb, tail.toString(), priCol);
        return sb;
    }

    private static void appendSpan(SpannableStringBuilder sb, String s, int col) {
        int start = sb.length();
        sb.append(s);
        sb.setSpan(new ForegroundColorSpan(col), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
