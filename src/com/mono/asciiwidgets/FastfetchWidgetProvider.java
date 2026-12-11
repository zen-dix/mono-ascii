package com.mono.asciiwidgets;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.BatteryManager;
import android.os.Build;
import android.os.SystemClock;
import java.util.Locale;

public class FastfetchWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_CYCLE_DISTRO = "com.mono.asciiwidgets.ACTION_FF_CYCLE_DISTRO";

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 126; }

    @Override
    protected void bindCustomViews(Context ctx, android.widget.RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        android.content.Intent i = new android.content.Intent(ctx, FastfetchWidgetProvider.class);
        i.setAction(ACTION_CYCLE_DISTRO);
        rv.setOnClickPendingIntent(R.id.widget_root, android.app.PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 4, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT | android.app.PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_CYCLE_DISTRO.equals(intent.getAction())) {
            int next = (Prefs.getDistroLogo(context) + 1) % DISTRO_NAMES.length;
            Prefs.setDistroLogo(context, next);
            android.appwidget.AppWidgetManager mgr = android.appwidget.AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new android.content.ComponentName(context, FastfetchWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
            int[] logoIds = mgr.getAppWidgetIds(new android.content.ComponentName(context, DistroLogoWidgetProvider.class));
            if (logoIds != null && logoIds.length > 0) {
                Intent li = new Intent(context, DistroLogoWidgetProvider.class);
                li.setAction(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                li.putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, logoIds);
                context.sendBroadcast(li);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    private static String getOemTag() {
        String mfg = Build.MANUFACTURER != null ? Build.MANUFACTURER.trim() : "";
        if (mfg.equalsIgnoreCase("samsung")) return "OneUI";
        if (mfg.equalsIgnoreCase("xiaomi") || mfg.equalsIgnoreCase("redmi") || mfg.equalsIgnoreCase("poco")) return "HyperOS";
        if (mfg.equalsIgnoreCase("oneplus") || mfg.equalsIgnoreCase("oppo") || mfg.equalsIgnoreCase("realme")) return "ColorOS";
        if (mfg.equalsIgnoreCase("google")) return "Pixel";
        return mfg.isEmpty() ? null : mfg;
    }

    public static final String[] DISTRO_NAMES = {
        "ANDROID", "ARCH", "NIX", "VOID", "GENTOO"
    };

    public static String[] getMiniLogoFor(int idx) {
        switch (Math.abs(idx) % DISTRO_NAMES.length) {
            case 1: // ARCH (exact 10 cols x 5 rows, clean symmetric A)
                return new String[] {
                    "    /\\    ",
                    "   /  \\   ",
                    "  / /\\ \\  ",
                    " / /  \\ \\ ",
                    "/_/    \\_\\"
                };
            case 2: // NIX (exact 9 cols x 5 rows)
                return new String[] {
                    " \\\\   // ",
                    "==\\\\ //==",
                    "  // \\\\  ",
                    "==// \\\\==",
                    " //   \\\\ "
                };
            case 3: // VOID (exact 9 cols x 5 rows)
                return new String[] {
                    "  _____  ",
                    " / ___ \\ ",
                    "| | O | |",
                    " \\ \\___/ ",
                    "  \\____/ "
                };
            case 4: // GENTOO (exact 9 cols x 5 rows)
                return new String[] {
                    "  .vir.  ",
                    " d$$$$$b ",
                    "d$$` `*$$",
                    "`$$b,d$$P",
                    " `Y$$$P' "
                };
            default: // ANDROID (exact 8 cols x 5 rows)
                return new String[] {
                    " \\    / ",
                    ".------.",
                    "| o  o |",
                    "|======|",
                    " \\____/ "
                };
        }
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String model = Build.MODEL != null ? Build.MODEL.replace(" ", "") : "android";
        String userHost = "zen@" + AsciiDraw.ellipsize(model.toLowerCase(Locale.US), 10);

        String oem = getOemTag();
        String osStr = "Android " + Build.VERSION.RELEASE + (oem != null ? " · " + oem : "");
        String kerStr = AsciiDraw.ellipsize(System.getProperty("os.version", "6.x"), 14);

        String soc = Build.HARDWARE;
        if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != null && !Build.SOC_MODEL.isEmpty()
                && !"unknown".equalsIgnoreCase(Build.SOC_MODEL)) {
            soc = Build.SOC_MODEL;
        }
        String cpuStr = Runtime.getRuntime().availableProcessors() + "c · " + AsciiDraw.ellipsize(soc, 11);

        String memStr = "--";
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
                memStr = String.format(Locale.US, "%.1f / %.0fG", used, tot);
            }
        } catch (Throwable ignored) {}

        int pct = 80;
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (r >= 0 && sc > 0) pct = Math.round(r * 100f / sc);
            }
        } catch (Throwable ignored) {}

        long upM = SystemClock.elapsedRealtime() / 60000L;
        String batUpStr = pct + "% · " + (upM / 60L) + "h " + (upM % 60L) + "m";

        String[][] rows = {
            { "os ", osStr },
            { "ker", kerStr },
            { "cpu", cpuStr },
            { "mem", memStr },
            { "bat", batUpStr }
        };

        boolean wide = dpW >= 200;
        if (wide) {
            String[] logo = getMiniLogoFor(Prefs.getDistroLogo(ctx));
            int logoCols = logo[0].length();
            float logoFont = (dpW < 250 ? 6.4f : 7.2f) * s;
            float logoCell = logoFont * 0.62f;
            float logoLine = logoFont * 1.25f;
            float logoH = logo.length * logoLine;
            float logoTop = (sf.h - logoH) * 0.5f + logoLine * 0.65f;
            AsciiDraw.drawAsciiBlock(c, logo, padX, logoTop, logoFont, logoLine, logoCell, pal.inkPrimary, true);

            float specX = padX + logoCols * logoCell + 16f * s;
            float topY = 21f * s;
            Paint hostP = AsciiDraw.monoPaint(9.0f * s, pal.inkPrimary, true);
            c.drawText(userHost, specX, topY, hostP);

            float rowTop = 36f * s;
            float rowAvail = Math.max(46f * s, sf.h - rowTop - 20f * s);
            float step = rowAvail / rows.length;
            float fSize = (dpW < 250 ? 7.4f : 7.9f) * s;
            Paint kP = AsciiDraw.monoPaint(fSize, pal.inkMuted, true);
            Paint vP = AsciiDraw.monoPaint(fSize, pal.inkSecondary, false);
            float valX = specX + 25f * s;
            int maxChars = Math.max(10, (int) ((sf.w - padX - valX) / (fSize * 0.6f)));

            for (int i = 0; i < rows.length; i++) {
                float y = rowTop + i * step;
                c.drawText(rows[i][0], specX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], maxChars), valX, y, vP);
            }

            float dotY = sf.h - 11f * s;
            Paint swP = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 5; i++) {
                swP.setColor(pal.levelColors[i]);
                c.drawCircle(specX + 3f * s + i * 11f * s, dotY, 2.6f * s, swP);
            }
        } else {
            Paint hostP = AsciiDraw.monoPaint(8.6f * s, pal.inkPrimary, true);
            c.drawText(userHost, padX, 20f * s, hostP);

            float rowTop = 34f * s;
            float rowAvail = Math.max(42f * s, sf.h - rowTop - 16f * s);
            float step = rowAvail / rows.length;
            float fSize = 7.4f * s;
            Paint kP = AsciiDraw.monoPaint(fSize, pal.inkMuted, true);
            Paint vP = AsciiDraw.monoPaint(fSize, pal.inkSecondary, false);
            for (int i = 0; i < rows.length; i++) {
                float y = rowTop + i * step;
                c.drawText(rows[i][0], padX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], 14), padX + 24f * s, y, vP);
            }

            float dotY = sf.h - 9f * s;
            Paint swP = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 5; i++) {
                swP.setColor(pal.levelColors[i]);
                c.drawCircle(padX + 2.5f * s + i * 10f * s, dotY, 2.3f * s, swP);
            }
        }
        return sf.bitmap;
    }
}
