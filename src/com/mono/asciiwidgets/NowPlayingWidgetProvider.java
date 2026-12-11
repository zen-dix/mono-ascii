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

/**
 * Pure ASCII CAVA Visualizer:
 * - Always animates as a zero-CPU ambient ASCII wave while screen is awake & unlocked.
 * - Upgrades automatically to ~22 FPS live FFT + falling peak caps via CavaService when music plays.
 * - Completely pauses when screen turns off or is locked.
 * - Tap cycles 3 ASCII equalizer styles without launching MainActivity.
 */
public class NowPlayingWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_STYLE = "com.mono.asciiwidgets.ACTION_CAVA_STYLE";

    private static final int[] FRAME_IDS = {
        R.id.cava_f0, R.id.cava_f1, R.id.cava_f2, R.id.cava_f3, R.id.cava_f4,
        R.id.cava_f5, R.id.cava_f6, R.id.cava_f7, R.id.cava_f8, R.id.cava_f9
    };

    private static final char[] BLOCK_RAMPS = { '░', '▒', '▓', '█' };
    private static final char[] CHAR_RAMPS = { '·', ':', '+', '#' };
    private static final char[] DOT_RAMPS = { '·', '∘', '○', '●' };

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
        return Math.max(8, Math.min(28, Math.round((dpW - 22f) / 11f)));
    }

    public static void pokeCavaIfPinned(Context ctx) {
        try {
            if (!ScreenStateMonitor.isAwakeAndUnlocked(ctx)) return;
            AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
            int[] cavaIds = mgr.getAppWidgetIds(new ComponentName(ctx, NowPlayingWidgetProvider.class));
            int[] lnIds = mgr.getAppWidgetIds(new ComponentName(ctx, LightningWidgetProvider.class));
            boolean hasCava = cavaIds != null && cavaIds.length > 0;
            boolean hasLn = lnIds != null && lnIds.length > 0;
            if ((hasCava || hasLn) && isAudioPlaying(ctx)) {
                Intent svc = new Intent(ctx, CavaService.class);
                svc.setAction(CavaService.ACTION_START);
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(svc);
                else ctx.startService(svc);
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        pushState(ctx, mgr, ids, true);
    }

    /**
     * Pushes either:
     * - Awake & unlocked: always-running 10-frame ASCII ViewFlipper (until live FFT takes over),
     * - Screen off / locked: paused static baseline (cava_idle).
     */
    public static void pushState(Context ctx, AppWidgetManager mgr, int[] ids, boolean allowFlipper) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = allowFlipper && ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int cavaStyle = Prefs.getCavaStyle(ctx);
        boolean hasMusic = isAudioPlaying(ctx);

        for (int id : ids) {
            int[] dp = resolveDp(ctx, mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_cava);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
            rv.setViewVisibility(R.id.cava_live, View.GONE);

            if (awake) {
                rv.setViewVisibility(R.id.cava_idle, View.GONE);
                rv.setViewVisibility(R.id.cava_flipper, View.VISIBLE);
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    rv.setImageViewBitmap(FRAME_IDS[f],
                            renderAmbientAsciiFrame(ctx, dp[0], dp[1], f, hasMusic, cavaStyle, pal));
                }
            } else {
                rv.setViewVisibility(R.id.cava_flipper, View.GONE);
                rv.setViewVisibility(R.id.cava_idle, View.VISIBLE);
                rv.setImageViewBitmap(R.id.cava_idle,
                        renderIdleFrame(ctx, dp[0], dp[1], cavaStyle, pal));
            }

            Intent si = new Intent(ctx, NowPlayingWidgetProvider.class);
            si.setAction(ACTION_NEXT_STYLE);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, id * 10 + 9, si, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_STYLE.equals(intent.getAction())) {
            Prefs.setCavaStyle(context, (Prefs.getCavaStyle(context) + 1) % 4);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, NowPlayingWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
            pokeCavaIfPinned(context);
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
        float[] peaks = new float[cols];
        for (int i = 0; i < cols; i++) peaks[i] = Math.min(0.98f, vals[i] + 0.08f);
        drawAsciiCava(sf.canvas, sf.w, sf.h, sf.s, sf.pal, vals, peaks, cols,
                Prefs.getCavaStyle(ctx), Prefs.isCleanArt(ctx), true);
        return sf.bitmap;
    }

    /**
     * Zero-allocation per-frame live FFT Cava renderer using ReusableBuffer + PorterDuff.Mode.CLEAR.
     */
    public static Bitmap renderBarsIntoReusable(Context ctx, int dpW, int dpH, float[] levels, float[] peaks,
                                                AsciiDraw.ReusableBuffer buf, float[] scratchLvl, float[] scratchPk) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.35f, Math.min(density, 2.2f));
        int w = Math.max(130, Math.round(dpW * s));
        int h = Math.max(60, Math.round(dpH * s));
        long pixels = (long) w * h;
        if (pixels > 190_000L) {
            float factor = (float) Math.sqrt(190_000.0 / pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }

        Canvas c = buf.obtain(w, h);
        ThemePalette pal = ThemePalette.resolve(ctx);
        int cols = barCountForDpWidth(dpW);
        resample(levels, cols, scratchLvl);
        resample(peaks, cols, scratchPk);
        drawAsciiCava(c, w, h, s, pal, scratchLvl, scratchPk, cols,
                Prefs.getCavaStyle(ctx), Prefs.isCleanArt(ctx), true);
        return buf.bitmap;
    }

    private static Bitmap renderAmbientAsciiFrame(Context ctx, int dpW, int dpH, int frameIdx,
                                                  boolean energized, int cavaStyle, ThemePalette pal) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 1.7f));
        int w = Math.max(130, Math.round(dpW * s));
        int h = Math.max(58, Math.round(dpH * s));
        long maxPx = 32_000L;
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
        float[] vals = computeSyntheticLevels(cols, frameIdx, energized);
        float[] peaks = new float[cols];
        for (int i = 0; i < cols; i++) {
            peaks[i] = Math.min(0.98f, vals[i] + 0.08f);
        }
        drawAsciiCava(c, w, h, s, pal, vals, peaks, cols, cavaStyle, Prefs.isCleanArt(ctx), true);
        return bmp;
    }

    private static Bitmap renderIdleFrame(Context ctx, int dpW, int dpH, int cavaStyle, ThemePalette pal) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 1.6f));
        int w = Math.max(120, Math.round(dpW * s));
        int h = Math.max(54, Math.round(dpH * s));
        long pixels = (long) w * h;
        if (pixels > 42_000L) {
            float factor = (float) Math.sqrt(42_000.0 / pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        int cols = barCountForDpWidth(dpW);
        float[] flat = new float[cols];
        drawAsciiCava(c, w, h, s, pal, flat, flat, cols, cavaStyle, Prefs.isCleanArt(ctx), false);
        return bmp;
    }

    private static void resample(float[] src, int targetCols, float[] out) {
        int n = Math.min(targetCols, out.length);
        for (int i = 0; i < n; i++) {
            float pos = i * (src.length - 1f) / Math.max(1f, n - 1f);
            int idx = Math.min(src.length - 1, Math.round(pos));
            out[i] = src[idx];
        }
    }

    private static float[] computeSyntheticLevels(int cols, int frameIdx, boolean energized) {
        float[] out = new float[cols];
        double phase = (frameIdx / (double) FRAME_IDS.length) * Math.PI * 2.0;
        double scale = energized ? 0.94 : 0.68;
        for (int i = 0; i < cols; i++) {
            float x = i / (float) Math.max(1, cols - 1);
            double bass = Math.exp(-x * 1.9) * (0.42 + 0.48 * Math.sin(phase + i * 0.44));
            double mid = Math.exp(-Math.pow((x - 0.48) * 2.8, 2.0)) * (0.36 + 0.52 * Math.cos(phase * 2.0 - i * 0.58));
            double treble = x * (0.28 + 0.48 * Math.sin(phase * 3.0 + i * 0.85));
            double raw = (0.12 + 0.52 * Math.abs(bass) + 0.52 * Math.abs(mid) + 0.42 * Math.abs(treble)) * scale;
            out[i] = (float) Math.max(0.08, Math.min(0.95, raw));
        }
        return out;
    }

    private static void drawAsciiCava(Canvas c, float w, float h, float s, ThemePalette pal,
                                      float[] levels, float[] peaks, int cols, int cavaStyle,
                                      boolean clean, boolean active) {
        float padX = 12f * s;
        float padTop = 10f * s;
        float padBot = clean ? 10f * s : 15f * s;
        float availW = Math.max(40f, w - padX * 2f);
        float availH = Math.max(24f, h - padTop - padBot);

        final char[] ramp = {
            pal.asciiLevels[0].charAt(0),
            pal.asciiLevels[1].charAt(0),
            pal.asciiLevels[2].charAt(0),
            pal.asciiLevels[4].charAt(0)
        };

        Paint baseP = AsciiDraw.pooledMonoPaint(2, 7.2f * s, pal.inkMuted, false, Paint.Align.LEFT);

        if (cavaStyle == 3) {
            // Mode 3: Classic crisp rounded vertical bars (old-school smooth Linux bars)
            float bottomY = Math.round(h - padBot);
            float gap = Math.max(2f * s, availW * 0.015f);
            float colW = (availW - gap * (cols - 1)) / cols;
            float radius = Math.min(colW * 0.30f, 2.5f * s);
            Paint barP = AsciiDraw.fillPaint(pal.inkPrimary);
            for (int i = 0; i < cols; i++) {
                float norm = active ? Math.max(0.05f, Math.min(0.98f, levels[i])) : 0.045f;
                float barH = Math.max(2.5f * s, norm * availH);
                float bx = Math.round(padX + i * (colW + gap));
                float bxEnd = Math.round(bx + colW);
                float by = Math.round(bottomY - barH);
                if (!active) {
                    barP.setColor(pal.levelColors[1]);
                } else {
                    int shade = norm > 0.65f ? 4 : (norm > 0.35f ? 3 : 2);
                    barP.setColor(pal.levelColors[shade]);
                }
                c.drawRoundRect(bx, by, bxEnd, bottomY, radius, radius, barP);
            }
            if (!clean) c.drawText(active ? "cava // bars  ↻" : "cava // sleep", padX, h - 4f * s, baseP);
            return;
        }

        float colStep = availW / cols;
        float cellSize = Math.max(6.5f * s, Math.min(colStep * 1.15f, availH / 5.5f));
        int rows = Math.max(4, Math.min(10, (int) Math.floor(availH / (cellSize * 0.92f))));
        float rowPitch = availH / rows;

        Paint glyphP = AsciiDraw.pooledMonoPaint(0, cellSize, pal.inkPrimary, true, Paint.Align.CENTER);
        Paint capP = AsciiDraw.pooledMonoPaint(1, cellSize * 0.92f, pal.inkSecondary, true, Paint.Align.CENTER);

        char[] one = new char[1];
        if (!active) {
            for (int i = 0; i < cols; i++) {
                float cx = padX + (i + 0.5f) * colStep;
                one[0] = ramp[0];
                c.drawText(one, 0, 1, cx, padTop + availH - 2f * s, capP);
            }
            if (!clean) c.drawText("cava // sleep", padX, h - 4f * s, baseP);
            return;
        }

        if (cavaStyle == 1) {
            float centerY = padTop + availH * 0.5f;
            int halfRows = Math.max(2, rows / 2);
            float halfPitch = (availH * 0.48f) / halfRows;
            for (int i = 0; i < cols; i++) {
                float cx = padX + (i + 0.5f) * colStep;
                float norm = Math.max(0.06f, Math.min(0.98f, levels[i]));
                int fill = Math.max(1, Math.round(norm * halfRows));
                for (int r = 0; r < fill; r++) {
                    int lvl = (r == fill - 1) ? 3 : (r >= halfRows / 2 ? 2 : 1);
                    one[0] = ramp[lvl];
                    glyphP.setColor(pal.levelColors[Math.min(4, lvl + 1)]);
                    c.drawText(one, 0, 1, cx, centerY - r * halfPitch, glyphP);
                    if (r > 0) {
                        c.drawText(one, 0, 1, cx, centerY + r * halfPitch, glyphP);
                    }
                }
            }
            if (!clean) c.drawText("cava // mirror  ↻", padX, h - 4f * s, baseP);
        } else if (cavaStyle == 2) {
            for (int i = 0; i < cols; i++) {
                float cx = padX + (i + 0.5f) * colStep;
                float norm = Math.max(0.06f, Math.min(0.98f, levels[i]));
                int fill = Math.max(1, Math.round(norm * rows));
                for (int r = 0; r < fill; r++) {
                    float y = padTop + availH - r * rowPitch;
                    one[0] = (r == fill - 1) ? '=' : '|';
                    glyphP.setColor(pal.levelColors[r > rows * 0.65f ? 4 : (r > rows * 0.35f ? 3 : 2)]);
                    c.drawText(one, 0, 1, cx, y, glyphP);
                }
                int pkRow = Math.min(rows - 1, Math.max(fill, Math.round(peaks[i] * rows)));
                float pkY = padTop + availH - pkRow * rowPitch;
                one[0] = '^';
                c.drawText(one, 0, 1, cx, pkY, capP);
            }
            if (!clean) c.drawText("cava // term  ↻", padX, h - 4f * s, baseP);
        } else {
            for (int i = 0; i < cols; i++) {
                float cx = padX + (i + 0.5f) * colStep;
                float norm = Math.max(0.06f, Math.min(0.98f, levels[i]));
                int fill = Math.max(1, Math.round(norm * rows));
                for (int r = 0; r < fill; r++) {
                    float y = padTop + availH - r * rowPitch;
                    float frac = r / (float) Math.max(1, fill - 1);
                    int rIdx = Math.max(0, Math.min(3, Math.round(frac * 3f)));
                    one[0] = ramp[rIdx];
                    glyphP.setColor(pal.levelColors[Math.min(4, rIdx + 1)]);
                    c.drawText(one, 0, 1, cx, y, glyphP);
                }
                int pkRow = Math.min(rows - 1, Math.max(fill, Math.round(peaks[i] * rows)));
                if (pkRow > fill) {
                    float pkY = padTop + availH - pkRow * rowPitch;
                    one[0] = '─';
                    c.drawText(one, 0, 1, cx, pkY, capP);
                }
            }
            if (!clean) c.drawText("cava // ascii  ↻", padX, h - 4f * s, baseP);
        }
    }
}
