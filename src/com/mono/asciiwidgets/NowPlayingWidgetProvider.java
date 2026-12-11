package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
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
        R.id.cava_f0, R.id.cava_f1, R.id.cava_f2, R.id.cava_f3, R.id.cava_f4,
        R.id.cava_f5, R.id.cava_f6, R.id.cava_f7, R.id.cava_f8, R.id.cava_f9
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

    public static int barCountForDpWidth(int dpW) {
        return Math.max(7, Math.min(32, Math.round((dpW - 24f) / 10.5f)));
    }

    public static void pokeCavaIfPinned(Context ctx) {
        try {
            if (!ScreenStateMonitor.isAwakeAndUnlocked(ctx)) return;
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, NowPlayingWidgetProvider.class));
            if (ids != null && ids.length > 0 && isAudioPlaying(ctx)) {
                Intent svc = new Intent(ctx, CavaService.class);
                svc.setAction(CavaService.ACTION_START);
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc);
                else ctx.startService(svc);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean playing = ScreenStateMonitor.isAwakeAndUnlocked(ctx) && isAudioPlaying(ctx);
        pushState(ctx, mgr, ids, playing);
    }

    public static void pushState(Context ctx, AppWidgetManager mgr, int[] ids, boolean playing) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean activePlaying = playing && awake;

        for (int id : ids) {
            int[] dp = resolveDp(ctx, mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_cava);
            // Zero-bitmap rounded background via shape drawable
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
            rv.setViewVisibility(R.id.cava_live, View.GONE);

            if (activePlaying) {
                rv.setViewVisibility(R.id.cava_idle, View.GONE);
                rv.setViewVisibility(R.id.cava_flipper, View.VISIBLE);
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    rv.setImageViewBitmap(FRAME_IDS[f], renderSyntheticFrame(ctx, dp[0], dp[1], f, true, pal));
                }
            } else {
                rv.setViewVisibility(R.id.cava_flipper, View.GONE);
                rv.setViewVisibility(R.id.cava_idle, View.VISIBLE);
                rv.setImageViewBitmap(R.id.cava_idle, renderSyntheticFrame(ctx, dp[0], dp[1], 0, false, pal));
            }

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
        int cols = barCountForDpWidth(dpW);
        float[] vals = computeSyntheticLevels(cols, 2, true);
        Paint p = AsciiDraw.fillPaint(sf.pal.inkPrimary);
        drawBars(sf.canvas, sf.w, sf.h, sf.s, sf.pal, vals, cols, true, p);
        return sf.bitmap;
    }

    /**
     * Zero-allocation per-frame Cava renderer reusing ReusableBuffer + Paint + resample scratch.
     */
    public static Bitmap renderBarsIntoReusable(Context ctx, int dpW, int dpH, float[] levels,
                                                AsciiDraw.ReusableBuffer buf, float[] scratch) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.2f, Math.min(density, 1.9f));
        int w = Math.max(110, Math.round(dpW * s));
        int h = Math.max(52, Math.round(dpH * s));
        long pixels = (long) w * h;
        if (pixels > 120_000L) {
            float factor = (float) Math.sqrt(120_000.0 / pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }

        Canvas c = buf.obtain(w, h); // Clears with PorterDuff.Mode.CLEAR
        ThemePalette pal = ThemePalette.resolve(ctx);
        int cols = barCountForDpWidth(dpW);
        resampleLevels(levels, cols, scratch);
        drawBars(c, w, h, s, pal, scratch, cols, true, buf.paint);
        return buf.bitmap;
    }

    private static Bitmap renderSyntheticFrame(Context ctx, int dpW, int dpH, int frameIdx,
                                               boolean playing, ThemePalette pal) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.1f, Math.min(density, 1.45f));
        int w = Math.max(100, Math.round(dpW * s));
        int h = Math.max(48, Math.round(dpH * s));
        long maxPx = playing ? 48_000L : 90_000L;
        long pixels = (long) w * h;
        if (pixels > maxPx) {
            float factor = (float) Math.sqrt(maxPx / (double) pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int cols = barCountForDpWidth(dpW);
        float[] vals = computeSyntheticLevels(cols, frameIdx, playing);
        drawBars(c, w, h, s, pal, vals, cols, playing, AsciiDraw.fillPaint(pal.inkPrimary));
        return bmp;
    }

    private static void resampleLevels(float[] src, int targetCols, float[] out) {
        int n = Math.min(targetCols, out.length);
        for (int i = 0; i < n; i++) {
            float pos = i * (src.length - 1f) / Math.max(1f, n - 1f);
            int idx = Math.min(src.length - 1, Math.round(pos));
            out[i] = src[idx];
        }
    }

    private static float[] computeSyntheticLevels(int cols, int frameIdx, boolean playing) {
        float[] out = new float[cols];
        if (!playing) {
            for (int i = 0; i < cols; i++) out[i] = 0.045f;
            return out;
        }
        double phase = (frameIdx / (double) FRAME_IDS.length) * Math.PI * 2.0;
        for (int i = 0; i < cols; i++) {
            float x = i / (float) Math.max(1, cols - 1);
            double bass = Math.exp(-x * 2.1) * (0.45 + 0.45 * Math.sin(phase + i * 0.48));
            double mid = Math.exp(-Math.pow((x - 0.48) * 3.0, 2.0)) * (0.40 + 0.50 * Math.cos(phase * 2.0 - i * 0.62));
            double treble = x * (0.30 + 0.48 * Math.sin(phase * 3.0 + i * 0.92));
            double raw = 0.14 + 0.55 * Math.abs(bass) + 0.55 * Math.abs(mid) + 0.45 * Math.abs(treble);
            out[i] = (float) Math.max(0.08, Math.min(0.96, raw));
        }
        return out;
    }

    private static void drawBars(Canvas c, float w, float h, float s, ThemePalette pal,
                                 float[] levels, int cols, boolean active, Paint p) {
        p.setStyle(Paint.Style.FILL);
        float padX = 12f * s;
        float padY = 12f * s;
        float availW = Math.max(40f, w - padX * 2f);
        float availH = Math.max(20f, h - padY * 2f);
        float bottomY = Math.round(h - padY);

        float gap = Math.max(2f * s, availW * 0.015f);
        float colW = (availW - gap * (cols - 1)) / cols;
        float radius = Math.min(colW * 0.25f, 2f * s);

        for (int i = 0; i < cols; i++) {
            float norm = active ? Math.max(0.05f, Math.min(0.98f, levels[i])) : 0.045f;
            float barH = Math.max(2.5f * s, norm * availH);
            float bx = Math.round(padX + i * (colW + gap));
            float bxEnd = Math.round(bx + colW);
            float by = Math.round(bottomY - barH);

            if (!active) {
                p.setColor(pal.levelColors[1]);
            } else {
                int shade = norm > 0.65f ? 4 : (norm > 0.35f ? 3 : 2);
                p.setColor(pal.levelColors[shade]);
            }
            c.drawRoundRect(bx, by, bxEnd, bottomY, radius, radius, p);
        }
    }
}
