package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.widget.RemoteViews;

public class DistroLogoWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_COLOR = "com.mono.asciiwidgets.ACTION_DISTRO_COLOR";

    @Override protected int getDefaultWidthDp() { return 155; }
    @Override protected int getDefaultHeightDp() { return 155; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ti = new Intent(ctx, DistroLogoWidgetProvider.class);
        ti.setAction(ACTION_TOGGLE_COLOR);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1101, ti, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_TOGGLE_COLOR.equals(intent.getAction())) {
            Prefs.setDistroColor(context, !Prefs.isDistroColor(context));
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, DistroLogoWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false);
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

        int distro = Math.abs(Prefs.getDistroLogo(ctx)) % FastfetchWidgetProvider.DISTRO_NAMES.length;
        boolean colored = Prefs.isDistroColor(ctx);
        String[] logo = getLargeLogoFor(distro);

        int cols = logo[0].length();
        int rows = logo.length;
        float maxW = sf.w - 28f * s;
        float maxH = sf.h - 28f * s;
        float fontFromW = maxW / (cols * 0.62f);
        float fontFromH = maxH / (rows * 1.18f);
        float fontSize = Math.max(6f * s, Math.min(18f * s, Math.min(fontFromW, fontFromH)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.18f;

        float blockW = cols * cellW;
        float blockH = rows * lineH;
        float startX = (sf.w - blockW) * 0.5f;
        float startY = (sf.h - blockH) * 0.5f + lineH * 0.72f;

        if (!colored) {
            AsciiDraw.drawAsciiBlock(c, logo, startX, startY, fontSize, lineH, cellW, pal.inkPrimary, true);
        } else {
            int primary = primaryColorFor(distro);
            int secondary = secondaryColorFor(distro);
            // Draw two-tone fastfetch colors (top/accent lines vs lower lines)
            for (int r = 0; r < rows; r++) {
                int lineCol = (r >= rows / 2) ? secondary : primary;
                AsciiDraw.drawAsciiBlock(c, new String[] { logo[r] }, startX, startY + r * lineH,
                        fontSize, lineH, cellW, lineCol, true);
            }
        }
        return sf.bitmap;
    }

    private static int primaryColorFor(int distro) {
        switch (distro) {
            case 1: return 0xFF1793D1; // Arch Cyan
            case 2: return 0xFF7EBAE4; // NixOS Light Blue
            case 3: return 0xFF478061; // Void Green
            case 4: return 0xFF9B7EDE; // Gentoo Purple
            default: return 0xFF3DDC84; // Android Green
        }
    }

    private static int secondaryColorFor(int distro) {
        switch (distro) {
            case 1: return 0xFF0E6BA8; // Arch Deep Blue
            case 2: return 0xFF5277C3; // NixOS Deep Blue
            case 3: return 0xFFABC2AB; // Void Sage
            case 4: return 0xFFD4C5F9; // Gentoo Lavender
            default: return 0xFF2BB673; // Android Mint
        }
    }

    private static String[] getLargeLogoFor(int distro) {
        switch (distro) {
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
            case 3: // VOID
                return new String[] {
                    "   _______   ",
                    " /  _____ \\  ",
                    "/ /  ___ \\ \\ ",
                    "| | /   \\| | ",
                    "| |\\ \\___/ | ",
                    " \\ \\_____ /  ",
                    "  \\_______/  "
                };
            case 4: // GENTOO
                return new String[] {
                    "   .vir.    ",
                    "  d$$$$$b   ",
                    " d$$$`*$$b  ",
                    " $$$   `$$  ",
                    " $$$   $$$  ",
                    " `$$b ,$$P  ",
                    "  `Y$$$$P'  "
                };
            default: // ANDROID
                return new String[] {
                    "   \\    /   ",
                    "  .------.  ",
                    " /  o  o  \\ ",
                    "|==========|",
                    "|  MONO//  |",
                    "|  ANDROID |",
                    " \\________/ ",
                    "   ||  ||   "
                };
        }
    }
}
