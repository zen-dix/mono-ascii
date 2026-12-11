package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.widget.RemoteViews;

public class DistroLogoWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_TOGGLE_COLOR = "com.mono.asciiwidgets.ACTION_DISTRO_COLOR";

    @Override protected int getDefaultWidthDp() { return 165; }
    @Override protected int getDefaultHeightDp() { return 165; }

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
        boolean clean = Prefs.isCleanArt(ctx);
        String[] logo = FastfetchWidgetProvider.getLogoFor(distro);

        int cols = logo[0].length();
        int rows = logo.length;
        float bodyTop = clean ? 12f * s : 24f * s;
        float bodyBot = clean ? 12f * s : 20f * s;
        float maxW = sf.w - 26f * s;
        float maxH = Math.max(40f * s, sf.h - bodyTop - bodyBot);
        float fontFromW = maxW / (cols * 0.62f);
        float fontFromH = maxH / (rows * 1.18f);
        float fontSize = Math.max(6.5f * s, Math.min(18.5f * s, Math.min(fontFromW, fontFromH)));
        float cellW = fontSize * 0.62f;
        float lineH = fontSize * 1.18f;

        float blockW = cols * cellW;
        float blockH = rows * lineH;
        float startX = (sf.w - blockW) * 0.5f;
        float startY = bodyTop + (maxH - blockH) * 0.5f + lineH * 0.72f;

        if (!colored) {
            int monoCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
            AsciiDraw.drawAsciiBlock(c, logo, startX, startY, fontSize, lineH, cellW, monoCol, true);
        } else {
            int primary = FastfetchWidgetProvider.primaryColorFor(distro);
            int secondary = FastfetchWidgetProvider.secondaryColorFor(distro);
            for (int r = 0; r < rows; r++) {
                int lineCol = (r >= rows / 2) ? secondary : primary;
                AsciiDraw.drawAsciiBlock(c, new String[] { logo[r] }, startX, startY + r * lineH,
                        fontSize, lineH, cellW, lineCol, true);
            }
        }

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(2, 7.6f * s, pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(FastfetchWidgetProvider.DISTRO_NAMES[distro] + (colored ? " // CLR" : " // MONO"),
                    sf.w * 0.5f, sf.h - 9f * s, tagP);
        }
        return sf.bitmap;
    }
}
