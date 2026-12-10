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
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import java.util.Locale;

public class FastfetchWidgetProvider extends BaseAsciiWidgetProvider {

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 148; }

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

    private static String[] getLogoFor(int idx) {
        switch (Math.abs(idx) % DISTRO_NAMES.length) {
            case 1: // ARCH LINUX
                return new String[] {
                    "    /\\    ",
                    "   /  \\   ",
                    "  /\\   \\  ",
                    " /      \\ ",
                    "/   ,,   \\",
                    "/  |  |  \\",
                    "/_-'' ''-\\",
                    "          "
                };
            case 2: // NIXOS
                return new String[] {
                    " \\\\  \\\\ //",
                    "==\\\\__\\/  ",
                    "  //   \\\\ ",
                    "==/     \\=",
                    "  \\\\   // ",
                    "  /\\\\__\\\\=",
                    " // \\\\  \\\\",
                    "          "
                };
            case 3: // VOID LINUX
                return new String[] {
                    "  ______  ",
                    " / ____ \\ ",
                    "/ / __ \\ \\",
                    "| |/  \\| |",
                    "| |\\__/  |",
                    " \\ \\____/ ",
                    "  \\____/  ",
                    "          "
                };
            case 4: // GENTOO
                return new String[] {
                    "  .vir.   ",
                    " d$$$$$b  ",
                    "d$$$`*$$b ",
                    "$$$   `$$ ",
                    "$$$   $$$ ",
                    "`$$b ,$$P ",
                    " `Y$$$$P' ",
                    "   `\"\"'   "
                };
            default: // ANDROID
                return new String[] {
                    "  \\    /  ",
                    " .------. ",
                    "/  o  o  \\",
                    "|========|",
                    "|  MONO  |",
                    "|  DROID |",
                    " \\______/ ",
                    "  ||  ||  "
                };
        }
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        float padX = 14f * s;

        String model = Build.MODEL != null ? Build.MODEL.replace(" ", "") : "ANDROID";
        String userHost = "root@" + AsciiDraw.ellipsize(model.toLowerCase(Locale.US), 12);

        String oem = getOemTag();
        String osStr = "Android " + Build.VERSION.RELEASE + (oem != null ? " · " + oem : " · API " + Build.VERSION.SDK_INT);
        String kerStr = "Linux " + AsciiDraw.ellipsize(System.getProperty("os.version", "6.x"), 14);

        String soc = Build.HARDWARE;
        if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != null && !Build.SOC_MODEL.isEmpty()
                && !"unknown".equalsIgnoreCase(Build.SOC_MODEL)) {
            soc = Build.SOC_MODEL;
        }
        String cpuStr = Runtime.getRuntime().availableProcessors() + "c · " + AsciiDraw.ellipsize(soc, 12);

        // RAM
        String memStr = "--";
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            double tot = mi.totalMem / (1024.0 * 1024.0 * 1024.0);
            double used = (mi.totalMem - mi.availMem) / (1024.0 * 1024.0 * 1024.0);
            memStr = String.format(Locale.US, "%.1f / %.0f GiB", used, tot);
        }

        // Disk
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        double dTot = fs.getTotalBytes() / (1024.0 * 1024.0 * 1024.0);
        double dUsed = dTot - (fs.getAvailableBytes() / (1024.0 * 1024.0 * 1024.0));
        String dskStr = String.format(Locale.US, "%.0f / %.0f GiB", dUsed, dTot);

        // Battery
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int pct = 80;
        if (bat != null) {
            int r = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int sc = bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (r >= 0 && sc > 0) pct = Math.round(r * 100f / sc);
        }

        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        String resStr = dm.widthPixels + "x" + dm.heightPixels + " · " + dm.densityDpi + "dpi";

        long upM = SystemClock.elapsedRealtime() / 60000L;
        String upStr = (upM / 60L) + "h " + (upM % 60L) + "m";

        boolean wide = dpW >= 200;

        if (wide) {
            String[] logo = getLogoFor(Prefs.getDistroLogo(ctx));
            float logoTop = 26f * s;
            float logoFont = dpH < 130 ? 7.6f * s : 8.5f * s;
            float logoLine = dpH < 130 ? 10.5f * s : 12.2f * s;
            float logoCell = dpH < 130 ? 5.2f * s : 5.8f * s;
            AsciiDraw.drawAsciiBlock(c, logo, padX, logoTop, logoFont, logoLine, logoCell, pal.inkPrimary, true);

            // Right fastfetch specs
            float specX = padX + logoCell * 10.5f + 10f * s;
            Paint hostP = AsciiDraw.monoPaint(9.2f * s, pal.inkPrimary, true);
            c.drawText(userHost, specX, 21f * s, hostP);

            Paint sepP = AsciiDraw.monoPaint(8f * s, pal.inkMuted, false);
            c.drawText("────────────────────", specX, 29f * s, sepP);

            String[][] rows = {
                { "OS ", osStr },
                { "KER", kerStr },
                { "CPU", cpuStr },
                { "MEM", memStr },
                { "DSK", dskStr },
                { "RES", resStr },
                { "BAT", pct + "% · UP " + upStr }
            };

            float rowTop = 41f * s;
            float rowAvail = Math.max(50f * s, sf.h - rowTop - 20f * s);
            int maxRows = dpH < 125 ? 5 : rows.length;
            float step = rowAvail / maxRows;
            float fSize = dpH < 125 ? 7.5f * s : 8.1f * s;

            Paint kP = AsciiDraw.monoPaint(fSize, pal.inkSecondary, true);
            Paint vP = AsciiDraw.monoPaint(fSize, pal.inkPrimary, false);
            float valX = specX + 24f * s;
            int maxChars = Math.max(12, (int) ((sf.w - padX - valX) / (fSize * 0.6f)));

            for (int i = 0; i < maxRows; i++) {
                float y = rowTop + i * step;
                c.drawText(rows[i][0], specX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], maxChars), valX, y, vP);
            }

            // Classic fastfetch monochrome palette blocks at bottom
            float swY = sf.h - 15f * s;
            float swW = 14f * s;
            float swH = 6.5f * s;
            Paint swP = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 5; i++) {
                swP.setColor(pal.levelColors[i]);
                float bx = specX + i * (swW + 3f * s);
                c.drawRoundRect(bx, swY, bx + swW, swY + swH, 1.8f * s, 1.8f * s, swP);
            }

            Paint refP = AsciiDraw.monoPaint(8.5f * s, pal.inkMuted, false);
            refP.setTextAlign(Paint.Align.RIGHT);
            c.drawText("↻", sf.w - padX, 20f * s, refP);
        } else {
            // Compact 2x2 fastfetch
            AsciiDraw.drawHeader(sf, "FASTFETCH", "↻");
            String[][] rows = {
                { "HST", AsciiDraw.ellipsize(model, 11) },
                { "OS ", "Android " + Build.VERSION.RELEASE },
                { "CPU", cpuStr },
                { "MEM", memStr },
                { "DSK", dskStr },
                { "BAT", pct + "% · " + upStr }
            };
            float y0 = 42f * s;
            float step = Math.max(12f * s, (sf.h - y0 - 18f * s) / rows.length);
            Paint kP = AsciiDraw.monoPaint(7.6f * s, pal.inkSecondary, true);
            Paint vP = AsciiDraw.monoPaint(7.6f * s, pal.inkPrimary, false);
            for (int i = 0; i < rows.length; i++) {
                float y = y0 + i * step;
                c.drawText(rows[i][0], padX, y, kP);
                c.drawText(AsciiDraw.ellipsize(rows[i][1], 14), padX + 24f * s, y, vP);
            }
            float swY = sf.h - 12f * s;
            Paint swP = new Paint(Paint.ANTI_ALIAS_FLAG);
            for (int i = 0; i < 5; i++) {
                swP.setColor(pal.levelColors[i]);
                float bx = padX + i * 16f * s;
                c.drawRoundRect(bx, swY, bx + 12f * s, swY + 5f * s, 1.5f * s, 1.5f * s, swP);
            }
        }
        return sf.bitmap;
    }
}
