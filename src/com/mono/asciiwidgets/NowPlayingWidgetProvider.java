package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.view.View;
import android.widget.RemoteViews;

public class NowPlayingWidgetProvider extends BaseAsciiWidgetProvider {

    private static final int[] FRAME_IDS = {
        R.id.cava_f0, R.id.cava_f1, R.id.cava_f2, R.id.cava_f3,
        R.id.cava_f4, R.id.cava_f5, R.id.cava_f6, R.id.cava_f7
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 120; }
    @Override protected int getLayoutId() { return R.layout.widget_cava; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean playing = isAudioPlaying(ctx);
        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_cava);

            Bitmap bg = AsciiDraw.create(ctx, dp[0], dp[1]).bitmap;
            AsciiDraw.applyScanlines(ctx, bg);
            rv.setImageViewBitmap(R.id.cava_bg, bg);

            if (playing) {
                rv.setViewVisibility(R.id.cava_idle, View.GONE);
                rv.setViewVisibility(R.id.cava_flipper, View.VISIBLE);
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    Bitmap frameBmp = renderBarsOnly(ctx, dp[0], dp[1], f, true);
                    rv.setImageViewBitmap(FRAME_IDS[f], frameBmp);
                }
            } else {
                rv.setViewVisibility(R.id.cava_flipper, View.GONE);
                rv.setViewVisibility(R.id.cava_idle, View.VISIBLE);
                rv.setImageViewBitmap(R.id.cava_idle, renderBarsOnly(ctx, dp[0], dp[1], 0, false));
            }

            // Tap anywhere on Cava widget to sync with live audio immediately
            Intent refIntent = new Intent(ctx, NowPlayingWidgetProvider.class);
            refIntent.setAction(ACTION_REFRESH);
            refIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, id * 10 + 9, refIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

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

    /**
     * Renders pure Linux CAVA vertical bars only (used for main-app preview with card background).
     */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        drawBars(sf.canvas, sf.w, sf.h, sf.s, sf.pal, 2, true);
        return sf.bitmap;
    }

    /**
     * Compact transparent-background bar frame for ViewFlipper (keeps Binder IPC lightweight across all ROMs).
     */
    private static Bitmap renderBarsOnly(Context ctx, int dpW, int dpH, int frameIdx, boolean playing) {
        float s = 1.15f;
        int w = Math.max(120, Math.min(340, Math.round(dpW * s)));
        int h = Math.max(56, Math.min(180, Math.round(dpH * s)));
        float scale = w / (float) Math.max(1, dpW);

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        ThemePalette pal = ThemePalette.resolve(ctx);
        drawBars(c, w, h, scale, pal, frameIdx, playing);
        return bmp;
    }

    private static void drawBars(Canvas c, float w, float h, float s, ThemePalette pal,
                                 int frameIdx, boolean playing) {
        float padX = 14f * s;
        float padY = 12f * s;
        float availW = Math.max(40f, w - padX * 2f);
        float availH = Math.max(20f, h - padY * 2f);
        float bottomY = h - padY;

        int cols = w / s < 190 ? 18 : 28;
        float gap = Math.max(2f * s, availW * 0.014f);
        float colW = (availW - gap * (cols - 1)) / cols;
        float radius = Math.min(colW * 0.32f, 2.5f * s);

        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        double phase = (frameIdx / 8.0) * Math.PI * 2.0;

        for (int i = 0; i < cols; i++) {
            float norm;
            if (!playing) {
                // Clean silent Linux cava resting baseline
                norm = 0.045f;
            } else {
                // Smooth looping multi-band CAVA waves (bass left -> vocal mid -> treble right)
                float x = i / (float) (cols - 1);
                double bass = Math.exp(-x * 2.2) * (0.45 + 0.45 * Math.sin(phase + i * 0.42));
                double mid = Math.exp(-Math.pow((x - 0.48) * 3.0, 2.0)) * (0.40 + 0.50 * Math.cos(phase * 2.0 - i * 0.55));
                double treble = x * (0.30 + 0.48 * Math.sin(phase * 3.0 + i * 0.85));
                double raw = 0.16 + 0.55 * Math.abs(bass) + 0.55 * Math.abs(mid) + 0.45 * Math.abs(treble);
                norm = (float) Math.max(0.08, Math.min(0.96, raw));
            }

            float barH = Math.max(2.5f * s, norm * availH);
            float bx = padX + i * (colW + gap);
            float by = bottomY - barH;

            if (!playing) {
                p.setColor(pal.levelColors[1]);
            } else {
                int shade = norm > 0.65f ? 4 : (norm > 0.35f ? 3 : 2);
                p.setColor(pal.levelColors[shade]);
            }
            c.drawRoundRect(bx, by, bx + colW, bottomY, radius, radius, p);
        }
    }
}
