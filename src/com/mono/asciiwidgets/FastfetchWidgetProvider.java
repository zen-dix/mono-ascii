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
import android.graphics.RectF;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.widget.RemoteViews;
import java.io.File;
import java.util.Locale;

/**
 * Full-featured, richly proportioned Fastfetch system identity card.
 * Scales dynamically to fill 4x2, 4x3, and 2x2 sizes cleanly with 7 distro logos,
 * real /data storage, RAM, battery temp, uptime, and Fastfetch swatch blocks.
 */
public class FastfetchWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_CYCLE_DISTRO = "com.mono.asciiwidgets.ACTION_FF_CYCLE_DISTRO";

    public static final String[] DISTRO_NAMES = {
        "ANDROID", "ARCH", "NIX", "VOID", "GENTOO", "UBUNTU", "DEBIAN"
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 156; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        super.bindCustomViews(ctx, rv, appWidgetId, dpW, dpH);
        Intent i = new Intent(ctx, FastfetchWidgetProvider.class);
        i.setAction(ACTION_CYCLE_DISTRO);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 4, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_CYCLE_DISTRO.equals(intent.getAction())) {
            int next = (Prefs.getDistroLogo(context) + 1) % DISTRO_NAMES.length;
            Prefs.setDistroLogo(context, next);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, FastfetchWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
            int[] logoIds = mgr.getAppWidgetIds(new ComponentName(context, DistroLogoWidgetProvider.class));
            if (logoIds != null && logoIds.length > 0) {
                Intent li = new Intent(context, DistroLogoWidgetProvider.class);
                li.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
                li.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, logoIds);
                context.sendBroadcast(li);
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

    private static String getOemTag() {
        String mfg = Build.MANUFACTURER != null ? Build.MANUFACTURER.trim() : "";
        if (mfg.equalsIgnoreCase("samsung")) return "OneUI";
        if (mfg.equalsIgnoreCase("xiaomi") || mfg.equalsIgnoreCase("redmi") || mfg.equalsIgnoreCase("poco")) return "HyperOS";
        if (mfg.equalsIgnoreCase("oneplus") || mfg.equalsIgnoreCase("oppo") || mfg.equalsIgnoreCase("realme")) return "ColorOS";
        if (mfg.equalsIgnoreCase("google")) return "Pixel";
        return mfg.isEmpty() ? null : mfg;
    }

    public static String[] getLogoFor(int idx) {
        switch (Math.abs(idx) % DISTRO_NAMES.length) {
            case 1: // ARCH
                return new String[] {
                    "      /\\      ",
                    "     /  \\     ",
                    "    /\\   \\    ",
                    "   /      \\   ",
                    "  /   ,,   \\  ",
                    " /   |  |  -\\ ",
                    "/_-''    ''-_\\"
                };
            case 2: // NIX
                return new String[] {
                    "  \\\\  \\\\ //  ",
                    " ==\\\\__\\/    ",
                    "   //    \\\\  ",
                    " ==/      \\==",
                    "   \\\\    //  ",
                    "    /\\\\__\\\\==",
                    "   // \\\\  \\\\ "
                };
            case 3: // VOID (authentic void_small swirl)
                return new String[] {
                    "    _______    ",
                    " _ \\______ -   ",
                    "| \\  ___  \\ |  ",
                    "| | /   \\ | |  ",
                    "| | \\___/ | |  ",
                    "| \\______ \\_|  ",
                    " -_______\\     "
                };
            case 4: // GENTOO (authentic gentoo_small teardrop)
                return new String[] {
                    "  _-----_     ",
                    " (       \\    ",
                    " \\    0   \\   ",
                    "  \\        )  ",
                    "  /      _/   ",
                    " (     _-     ",
                    " \\____-       "
                };
            case 5: // UBUNTU (authentic ubuntu_small Circle of Friends)
                return new String[] {
                    "         _    ",
                    "     ---(_)   ",
                    " _/  ---  \\   ",
                    "(_) |   |     ",
                    "  \\  --- _/   ",
                    "     ---(_)   "
                };
            case 6: // DEBIAN (authentic debian_small open spiral)
                return new String[] {
                    "   _____      ",
                    "  /  __ \\     ",
                    " |  /  \\ |    ",
                    " |  \\___-     ",
                    " -_           ",
                    "   --_        "
                };
            default: // ANDROID
                return new String[] {
                    "  \\      /  ",
                    " .--------. ",
                    "/  o    o  \\",
                    "|==========|",
                    "|  MONO//  |",
                    "|  ANDROID |",
                    " \\________/ "
                };
        }
    }

    public static int primaryColorFor(int distro) {
        switch (Math.abs(distro) % DISTRO_NAMES.length) {
            case 1: return 0xFF1793D1; // Arch Cyan
            case 2: return 0xFF7EBAE4; // NixOS Light Blue
            case 3: return 0xFF478061; // Void Green
            case 4: return 0xFF9B7EDE; // Gentoo Purple
            case 5: return 0xFFE95420; // Ubuntu Orange
            case 6: return 0xFFD70A53; // Debian Red
            default: return 0xFF3DDC84; // Android Green
        }
    }

    public static int secondaryColorFor(int distro) {
        switch (Math.abs(distro) % DISTRO_NAMES.length) {
            case 1: return 0xFF0E6BA8;
            case 2: return 0xFF5277C3;
            case 3: return 0xFFABC2AB;
            case 4: return 0xFFD4C5F9;
            case 5: return 0xFFF4814A;
            case 6: return 0xFFF472B6;
            default: return 0xFF2BB673;
        }
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH, -1);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH, int frameIdx) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, AsciiDraw.getFrameCap(520_000L));
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 16f * s;

        String handle = Prefs.getFastfetchHost(ctx);
        String model = Build.MODEL != null ? Build.MODEL.replace(" ", "") : "android";
        String userHost = handle + "@" + AsciiDraw.ellipsize(model.toLowerCase(Locale.US), 11);
        if (frameIdx >= 0 && (frameIdx & 1) == 0) {
            userHost += "_";
        }

        String oem = getOemTag();
        String osStr = "Android " + Build.VERSION.RELEASE + (oem != null ? " (" + oem + ")" : "");
        String kerStr = AsciiDraw.ellipsize(System.getProperty("os.version", "6.x"), 17);

        String soc = Build.HARDWARE;
        if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != null && !Build.SOC_MODEL.isEmpty()
                && !"unknown".equalsIgnoreCase(Build.SOC_MODEL)) {
            soc = Build.SOC_MODEL;
        }
        String cpuStr = Runtime.getRuntime().availableProcessors() + "x " + AsciiDraw.ellipsize(soc, 13);

        String memStr = "--";
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
                double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
                int mp = (int) Math.round(used * 100.0 / Math.max(0.1, tot));
                memStr = String.format(Locale.US, "%.1f/%.0fG (%d%%)", used, tot, mp);
            }
        } catch (Throwable ignored) {}

        String diskStr = "--";
        try {
            File path = Environment.getDataDirectory();
            StatFs stat = new StatFs(path.getPath());
            double totG = stat.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
            double availG = stat.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0);
            double usedG = Math.max(0.0, totG - availG);
            int dpct = (int) Math.round(usedG * 100.0 / Math.max(1.0, totG));
            diskStr = String.format(Locale.US, "%.0f/%.0fG (%d%%)", usedG, totG, dpct);
        } catch (Throwable ignored) {}

        int pct = 80;
        float tempC = 32f;
        try {
            Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (r >= 0 && sc > 0) pct = Math.round(r * 100f / sc);
                int t = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 320);
                if (t > 0) tempC = t / 10f;
            }
        } catch (Throwable ignored) {}

        long upM = SystemClock.elapsedRealtime() / 60000L;
        String batUpStr = String.format(Locale.US, "%d%% · %.0f°C · %dh%02dm", pct, tempC, upM / 60L, upM % 60L);

        int distro = Math.abs(Prefs.getDistroLogo(ctx)) % DISTRO_NAMES.length;
        String[] logo = getLogoFor(distro);

        int keyTint = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int logoTopCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int logoBotCol = pal.hasAccent ? pal.accentSoft : pal.inkSecondary;

        String[][] rows = {
            { "os ", osStr },
            { "ker", kerStr },
            { "cpu", cpuStr },
            { "mem", memStr },
            { "dsk", diskStr },
            { "bat", batUpStr }
        };

        boolean wide = dpW >= 200;
        if (wide) {
            int logoCols = logo[0].length();
            float maxLogoW = sf.w * 0.34f - padX;
            float maxLogoH = sf.h - 32f * s;
            float logoFont = Math.max(7.2f * s, Math.min(11.6f * s,
                    Math.min(maxLogoW / (logoCols * 0.62f), maxLogoH / (logo.length * 1.24f))));
            float logoCell = logoFont * 0.62f;
            float logoLine = logoFont * 1.24f;
            float logoBlockH = logo.length * logoLine;
            float logoBlockW = logoCols * logoCell;
            float logoX = padX + (maxLogoW - logoBlockW) * 0.35f;
            float logoTop = (sf.h - logoBlockH) * 0.5f + logoLine * 0.72f;

            for (int r = 0; r < logo.length; r++) {
                boolean wave = frameIdx >= 0 && ((r + frameIdx) % 6 == 0);
                int col = wave ? pal.inkPrimary : ((r >= logo.length / 2) ? logoBotCol : logoTopCol);
                AsciiDraw.drawAsciiBlock(c, new String[] { logo[r] }, logoX, logoTop + r * logoLine,
                        logoFont, logoLine, logoCell, col, true);
            }

            // Distro label subtle badge centered under logo
            Paint dLbl = AsciiDraw.pooledMonoPaint(2, 7.2f * s, (frameIdx >= 0 && (frameIdx & 1) == 0) ? keyTint : pal.inkMuted,
                    true, Paint.Align.CENTER);
            c.drawText(DISTRO_NAMES[distro], logoX + logoBlockW * 0.5f, Math.min(sf.h - 10f * s, logoTop + logoBlockH + 2f * s), dLbl);

            // Subtle vertical separator
            float divX = padX + maxLogoW + 8f * s;
            c.drawLine(divX, 16f * s, divX, sf.h - 16f * s, AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.8f * s)));

            float specX = divX + 14f * s;
            float topY = 25f * s;
            float hostFont = Math.max(9.8f * s, Math.min(12.2f * s, sf.h * 0.085f));
            Paint hostP = AsciiDraw.pooledMonoPaint(0, hostFont, keyTint, true, Paint.Align.LEFT);
            c.drawText(userHost, specX, topY, hostP);

            // Dashed underline under user@host
            float sepY = topY + 6f * s;
            c.drawLine(specX, sepY, sf.w - padX - 20f * s, sepY, AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.8f * s)));

            float rowTop = sepY + 14f * s;
            float footZone = 22f * s;
            float rowAvail = Math.max(54f * s, sf.h - rowTop - footZone);
            float step = rowAvail / rows.length;
            float fSize = Math.max(8.2f * s, Math.min(10.2f * s, step * 0.72f));
            Paint kP = AsciiDraw.pooledMonoPaint(1, fSize, keyTint, true, Paint.Align.LEFT);
            Paint vP = AsciiDraw.pooledMonoPaint(2, fSize, pal.inkPrimary, false, Paint.Align.LEFT);
            float valX = specX + fSize * 2.7f;
            int maxChars = Math.max(12, (int) ((sf.w - padX - valX) / (fSize * 0.60f)));

            for (int i = 0; i < rows.length; i++) {
                float y = rowTop + i * step;
                boolean hi = frameIdx >= 0 && (i == (frameIdx % 6));
                kP.setColor(hi ? pal.inkPrimary : keyTint);
                c.drawText(rows[i][0], specX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], maxChars), valX, y, vP);
            }

            // Crisp classic Fastfetch color swatch strip with moving pulse
            float swY = sf.h - 14f * s;
            float swW = 13f * s;
            float swH = 5.5f * s;
            float swGap = 3f * s;
            Paint swP = AsciiDraw.fillPaint(pal.inkPrimary);
            RectF swR = new RectF();
            for (int i = 0; i < pal.levelColors.length; i++) {
                boolean swHi = frameIdx >= 0 && (i % 6 == (frameIdx % 6));
                swP.setColor(swHi && pal.hasAccent ? pal.accent : pal.levelColors[i]);
                float bx = specX + i * (swW + swGap);
                float lift = swHi ? -1.4f * s : 0f;
                swR.set(bx, swY + lift, bx + swW, swY + swH + lift);
                c.drawRoundRect(swR, 2f * s, 2f * s, swP);
            }
        } else {
            // 2x2 generous layout
            Paint hostP = AsciiDraw.pooledMonoPaint(0, 9.6f * s, keyTint, true, Paint.Align.LEFT);
            c.drawText(AsciiDraw.ellipsize(userHost, 17), padX, 21f * s, hostP);
            c.drawLine(padX, 26.5f * s, sf.w - padX, 26.5f * s, AsciiDraw.strokePaint(pal.border, Math.max(1f, 0.8f * s)));

            float rowTop = 41f * s;
            float rowAvail = Math.max(54f * s, sf.h - rowTop - 22f * s);
            float step = rowAvail / rows.length;
            float fSize = Math.max(7.6f * s, Math.min(9.2f * s, step * 0.72f));
            Paint kP = AsciiDraw.pooledMonoPaint(1, fSize, keyTint, true, Paint.Align.LEFT);
            Paint vP = AsciiDraw.pooledMonoPaint(2, fSize, pal.inkPrimary, false, Paint.Align.LEFT);
            float valX = padX + fSize * 2.65f;
            int maxChars = Math.max(10, (int) ((sf.w - padX - valX) / (fSize * 0.60f)));

            for (int i = 0; i < rows.length; i++) {
                float y = rowTop + i * step;
                boolean hi = frameIdx >= 0 && (i == (frameIdx % 6));
                kP.setColor(hi ? pal.inkPrimary : keyTint);
                c.drawText(rows[i][0], padX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], maxChars), valX, y, vP);
            }

            float swY = sf.h - 13f * s;
            float swW = 12f * s;
            float swH = 5f * s;
            Paint swP = AsciiDraw.fillPaint(pal.inkPrimary);
            RectF swR = new RectF();
            for (int i = 0; i < 5; i++) {
                boolean swHi = frameIdx >= 0 && (i == (frameIdx % 5));
                swP.setColor(swHi && pal.hasAccent ? pal.accent : pal.levelColors[i]);
                float bx = padX + i * (swW + 3f * s);
                float lift = swHi ? -1.2f * s : 0f;
                swR.set(bx, swY + lift, bx + swW, swY + swH + lift);
                c.drawRoundRect(swR, 2f * s, 2f * s, swP);
            }
        }
        return sf.bitmap;
    }
}
