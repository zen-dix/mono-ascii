package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

public class NowPlayingWidgetProvider extends BaseAsciiWidgetProvider {

    private static final int[] FRAME_IDS = {
        R.id.cava_f0, R.id.cava_f1, R.id.cava_f2, R.id.cava_f3,
        R.id.cava_f4, R.id.cava_f5, R.id.cava_f6, R.id.cava_f7,
        R.id.cava_f8, R.id.cava_f9, R.id.cava_f10, R.id.cava_f11,
        R.id.cava_f12, R.id.cava_f13, R.id.cava_f14, R.id.cava_f15
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 116; }
    @Override protected int getLayoutId() { return R.layout.widget_cava; }

    public static int[] resolveDp(Context ctx, AppWidgetManager mgr, int id) {
        int w = 0, h = 0;
        try {
            Bundle opts = mgr.getAppWidgetOptions(id);
            if (opts != null) {
                w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
                h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
            }
        } catch (Throwable ignored) {}
        if (w <= 0) w = 310;
        if (h <= 0) h = 116;
        return new int[] { Math.max(96, Math.min(520, w)), Math.max(48, Math.min(400, h)) };
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean playing = isAudioPlaying(ctx);
        pushState(ctx, mgr, ids, playing);
    }

    public static void pushState(Context ctx, AppWidgetManager mgr, int[] ids, boolean playing) {
        for (int id : ids) {
            int[] dp = resolveDp(ctx, mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_cava);

            Bitmap bg = AsciiDraw.create(ctx, dp[0], dp[1]).bitmap;
            AsciiDraw.applyScanlines(ctx, bg);
            rv.setImageViewBitmap(R.id.cava_bg, bg);
            rv.setViewVisibility(R.id.cava_live, View.GONE);

            if (playing) {
                rv.setViewVisibility(R.id.cava_idle, View.GONE);
                rv.setViewVisibility(R.id.cava_flipper, View.VISIBLE);
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    rv.setImageViewBitmap(FRAME_IDS[f], renderSyntheticFrame(ctx, dp[0], dp[1], f, true));
                }
            } else {
                rv.setViewVisibility(R.id.cava_flipper, View.GONE);
                rv.setViewVisibility(R.id.cava_idle, View.VISIBLE);
                rv.setImageViewBitmap(R.id.cava_idle, renderSyntheticFrame(ctx, dp[0], dp[1], 0, false));
            }

            // Tap widget to start/sync live CavaService (exempt from Android 12+ background FGS restriction)
            Intent svcIntent = new Intent(ctx, CavaService.class);
            svcIntent.setAction(CavaService.ACTION_START);
            PendingIntent pi = (Build.VERSION.SDK_INT >= 26)
                    ? PendingIntent.getForegroundService(ctx, id * 10 + 9, svcIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)
                    : PendingIntent.getService(ctx, id * 10 + 9, svcIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.widget_root, pi);

            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    private static boolean isAudioPlaying(Context ctx) {
        try {
            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                if (am.isMusicActive()) return true;
                if (!am.getActivePlaybackConfigurations().isEmpty()) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        float[] vals = computeSyntheticLevels(28, 3, true);
        drawBars(sf.canvas, sf.w, sf.h, sf.s, sf.pal, vals, true);
        return sf.bitmap;
    }

    public static Bitmap renderBarsBitmap(Context ctx, int dpW, int dpH, float[] levels) {
        int w = Math.max(120, Math.min(280, Math.round(dpW * 1.05f)));
        int h = Math.max(48, Math.min(140, Math.round(dpH * 1.05f)));
        float scale = w / (float) Math.max(1, dpW);

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);
        drawBars(c, w, h, scale, pal, levels, true);
        return bmp;
    }

    private static Bitmap renderSyntheticFrame(Context ctx, int dpW, int dpH, int frameIdx, boolean playing) {
        int w = Math.max(120, Math.min(260, Math.round(dpW * 0.95f)));
        int h = Math.max(48, Math.min(130, Math.round(dpH * 0.95f)));
        float scale = w / (float) Math.max(1, dpW);

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);
        int cols = dpW < 190 ? 18 : 28;
        float[] vals = computeSyntheticLevels(cols, frameIdx, playing);
        drawBars(c, w, h, scale, pal, vals, playing);
        return bmp;
    }

    private static float[] computeSyntheticLevels(int cols, int frameIdx, boolean playing) {
        float[] out = new float[cols];
        if (!playing) {
            for (int i = 0; i < cols; i++) out[i] = 0.045f;
            return out;
        }
        double phase = (frameIdx / 16.0) * Math.PI * 2.0;
        for (int i = 0; i < cols; i++) {
            float x = i / (float) Math.max(1, cols - 1);
            double bass = Math.exp(-x * 2.1) * (0.45 + 0.45 * Math.sin(phase + i * 0.42));
            double mid = Math.exp(-Math.pow((x - 0.48) * 3.0, 2.0)) * (0.40 + 0.50 * Math.cos(phase * 2.0 - i * 0.55));
            double treble = x * (0.30 + 0.48 * Math.sin(phase * 3.0 + i * 0.85));
            double raw = 0.14 + 0.55 * Math.abs(bass) + 0.55 * Math.abs(mid) + 0.45 * Math.abs(treble);
            out[i] = (float) Math.max(0.08, Math.min(0.96, raw));
        }
        return out;
    }

    private static void drawBars(Canvas c, float w, float h, float s, ThemePalette pal,
                                 float[] levels, boolean active) {
        float padX = 14f * s;
        float padY = 12f * s;
        float availW = Math.max(40f, w - padX * 2f);
        float availH = Math.max(20f, h - padY * 2f);
        float bottomY = h - padY;

        int cols = w / s < 190 ? Math.min(18, levels.length) : levels.length;
        float gap = Math.max(2f * s, availW * 0.014f);
        float colW = (availW - gap * (cols - 1)) / cols;
        float radius = Math.min(colW * 0.32f, 2.2f * s);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        for (int i = 0; i < cols; i++) {
            int srcIdx = (cols == levels.length) ? i : (i * levels.length / cols);
            float norm = active ? Math.max(0.05f, Math.min(0.98f, levels[srcIdx])) : 0.045f;
            float barH = Math.max(2.5f * s, norm * availH);
            float bx = padX + i * (colW + gap);
            float by = bottomY - barH;

            if (!active) {
                p.setColor(pal.levelColors[1]);
            } else {
                int shade = norm > 0.65f ? 4 : (norm > 0.35f ? 3 : 2);
                p.setColor(pal.levelColors[shade]);
            }
            c.drawRoundRect(bx, by, bx + colW, bottomY, radius, radius, p);
        }
    }
}
