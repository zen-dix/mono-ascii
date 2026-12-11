package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

/**
 * High-resolution crisp vibrating electric lightning string visualizer.
 * Runs fiercely while screen is unlocked, syncs with audio waveform/FFT when music plays,
 * pauses on SCREEN_OFF, and supports Clean (No-Header) mode.
 */
public class LightningWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_LIGHTNING_MODE";

    private static final int[] FRAME_IDS = {
        R.id.ln_f0, R.id.ln_f1, R.id.ln_f2, R.id.ln_f3,
        R.id.ln_f4, R.id.ln_f5, R.id.ln_f6, R.id.ln_f7
    };

    private static final String[] MODE_LABELS = {
        "TESLA ARC", "DUAL BOLT", "SURGE WAVE"
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 116; }
    @Override protected int getLayoutId() { return R.layout.widget_lightning; }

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
        return new int[] { Math.max(96, Math.min(520, w)), Math.max(48, Math.min(340, h)) };
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        pushState(ctx, mgr, ids);
    }

    public static void pushState(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getLightningMode(ctx);

        for (int id : ids) {
            int[] dp = resolveDp(ctx, mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_lightning);
            rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
            rv.setViewVisibility(R.id.lightning_live, View.GONE);

            if (awake) {
                rv.setViewVisibility(R.id.lightning_idle, View.GONE);
                rv.setViewVisibility(R.id.lightning_flipper, View.VISIBLE);
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    rv.setImageViewBitmap(FRAME_IDS[f],
                            renderAmbientFrame(ctx, dp[0], dp[1], f, mode, clean, pal, true));
                }
            } else {
                rv.setViewVisibility(R.id.lightning_flipper, View.GONE);
                rv.setViewVisibility(R.id.lightning_idle, View.VISIBLE);
                rv.setImageViewBitmap(R.id.lightning_idle,
                        renderAmbientFrame(ctx, dp[0], dp[1], 0, mode, clean, pal, false));
            }

            Intent mi = new Intent(ctx, LightningWidgetProvider.class);
            mi.setAction(ACTION_NEXT_MODE);
            rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                    ctx, id * 10 + 8, mi, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setLightningMode(context, (Prefs.getLightningMode(context) + 1) % 3);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, LightningWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
            if (ScreenStateMonitor.isAwakeAndUnlocked(context)) {
                try {
                    Intent svc = new Intent(context, CavaService.class);
                    svc.setAction(CavaService.ACTION_START);
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc);
                    else context.startService(svc);
                } catch (Throwable ignored) {}
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    /** Studio preview card renderer. */
    public static Bitmap render(Context ctx, int dpW, int dpH) {
        AsciiDraw.Surface sf = AsciiDraw.create(ctx, dpW, dpH);
        int mode = Prefs.getLightningMode(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        float[] synth = buildSyntheticStringWave(46, 2, 0.94f);
        drawLightning(sf.canvas, sf.w, sf.h, sf.s, sf.pal, synth, mode, clean, true, 2, 0.95f);
        return sf.bitmap;
    }

    /** Zero-alloc crisp live frame renderer used by CavaService during audio playback. */
    public static Bitmap renderLiveIntoReusable(Context ctx, int dpW, int dpH, float[] wave,
                                                float energy, int tickSeq, AsciiDraw.ReusableBuffer buf) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.35f, Math.min(density, 2.2f));
        int w = Math.max(140, Math.round(dpW * s));
        int h = Math.max(60, Math.round(dpH * s));
        long pixels = (long) w * h;
        if (pixels > 200_000L) {
            float factor = (float) Math.sqrt(200_000.0 / pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }
        Canvas c = buf.obtain(w, h);
        ThemePalette pal = ThemePalette.resolve(ctx);
        int mode = Prefs.getLightningMode(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        drawLightning(c, w, h, s, pal, wave, mode, clean, true, tickSeq, energy);
        return buf.bitmap;
    }

    private static Bitmap renderAmbientFrame(Context ctx, int dpW, int dpH, int frameIdx,
                                             int mode, boolean clean, ThemePalette pal, boolean active) {
        float density = ctx.getResources().getDisplayMetrics().density;
        float s = Math.max(1.25f, Math.min(density, 1.75f));
        int w = Math.max(140, Math.round(dpW * s));
        int h = Math.max(58, Math.round(dpH * s));
        long maxPx = active ? 58_000L : 85_000L;
        long pixels = (long) w * h;
        if (pixels > maxPx) {
            float factor = (float) Math.sqrt(maxPx / (double) pixels);
            w = Math.round(w * factor);
            h = Math.round(h * factor);
            s *= factor;
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float[] wave = active ? buildSyntheticStringWave(46, frameIdx, 0.96f) : new float[46];
        drawLightning(c, w, h, s, pal, wave, mode, clean, active, frameIdx, active ? 0.96f : 0f);
        return bmp;
    }

    private static float[] buildSyntheticStringWave(int pts, int frameIdx, float amp) {
        float[] out = new float[pts];
        double phase = (frameIdx / (double) FRAME_IDS.length) * Math.PI * 2.0;
        for (int i = 0; i < pts; i++) {
            float xNorm = i / (float) Math.max(1, pts - 1);
            double env = Math.sin(xNorm * Math.PI);
            double h1 = Math.sin(xNorm * Math.PI * 2.0 + phase) * 0.56;
            double h2 = Math.sin(xNorm * Math.PI * 5.0 - phase * 2.0) * 0.34;
            int hash = ((i * 73 + frameIdx * 139) ^ (i * 19)) & 0xFF;
            double jag = ((hash / 255.0) - 0.5) * 0.92;
            out[i] = (float) (env * amp * (h1 + h2 + jag));
        }
        return out;
    }

    private static void drawLightning(Canvas c, float w, float h, float s, ThemePalette pal,
                                      float[] wave, int mode, boolean clean, boolean active,
                                      int seed, float energy) {
        float padX = 14f * s;
        float topOffset = clean ? 8f * s : 22f * s;
        float usableH = Math.max(24f * s, h - topOffset - 8f * s);
        float midY = Math.round(topOffset + usableH * 0.5f);
        float maxAmp = usableH * 0.46f;
        float usableW = Math.max(40f, w - padX * 2f);

        if (!clean) {
            Paint hdrP = AsciiDraw.pooledMonoPaint(0, 7.6f * s, pal.inkMuted, true, Paint.Align.LEFT);
            c.drawText("STR // " + MODE_LABELS[mode % MODE_LABELS.length], padX, 15f * s, hdrP);
            Paint stateP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, active ? pal.inkPrimary : pal.inkMuted, true, Paint.Align.RIGHT);
            c.drawText(active ? "⚡ LIVE  ↻" : "SLEEP  ↻", w - padX, 15f * s, stateP);
        }

        Paint nodeP = AsciiDraw.fillPaint(pal.inkPrimary);
        c.drawCircle(Math.round(padX), midY, Math.max(2f, 2.2f * s), nodeP);
        c.drawCircle(Math.round(w - padX), midY, Math.max(2f, 2.2f * s), nodeP);

        if (!active || wave == null || wave.length < 2) {
            Paint lineP = AsciiDraw.strokePaint(pal.inkMuted, Math.max(1.2f, 1.2f * s));
            c.drawLine(padX, midY, w - padX, midY, lineP);
            return;
        }

        int n = wave.length;
        float ampBoost = Math.max(0.55f, Math.min(1.42f, 0.72f + energy * 0.65f));

        Path mainBolt = new Path();
        Path sharpArc = new Path();
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            float env = (float) Math.sin(t * Math.PI);
            float x = Math.round(padX + t * usableW);

            int hVal = ((i * 97 + seed * 193) ^ (seed * 41 + i * 17)) & 0xFF;
            float crackle = ((hVal / 255f) - 0.5f) * 0.48f * env;
            float disp = Math.max(-1.05f, Math.min(1.05f, (wave[i] + crackle) * ampBoost));
            if (mode == 2 && Math.abs(disp) > 0.25f) {
                disp = Math.signum(disp) * (float) Math.pow(Math.abs(disp), 0.72) * 1.12f;
            }
            float y = Math.round(midY + disp * maxAmp);
            if (i == 0) mainBolt.moveTo(x, y);
            else mainBolt.lineTo(x, y);

            float yArc = (mode == 1)
                    ? Math.round(midY - disp * maxAmp * 0.85f)
                    : Math.round(y + ((hVal % 5) - 2) * 2.2f * s * env);
            if (i == 0) sharpArc.moveTo(x, yArc);
            else sharpArc.lineTo(x, yArc);
        }

        // Sharp crisp secondary lightning arc (thin hairline, zero blurry wide stroke!)
        Paint arcP = AsciiDraw.strokePaint(pal.hasAccent ? pal.accentSoft : pal.inkMuted, Math.max(1f, 0.9f * s));
        arcP.setStrokeJoin(Paint.Join.MITER);
        arcP.setStrokeCap(Paint.Cap.SQUARE);
        c.drawPath(sharpArc, arcP);

        // Razor-sharp bright primary lightning bolt
        Paint coreP = AsciiDraw.strokePaint(pal.accent, Math.max(1.4f, 1.45f * s));
        coreP.setStrokeJoin(Paint.Join.MITER);
        coreP.setStrokeCap(Paint.Cap.SQUARE);
        c.drawPath(mainBolt, coreP);

        // Crisp angular lightning forks & ASCII sparks
        Paint forkP = AsciiDraw.strokePaint(pal.inkSecondary, Math.max(1f, 0.95f * s));
        Paint sparkP = AsciiDraw.pooledMonoPaint(2, 7.8f * s, pal.accent, true, Paint.Align.CENTER);
        final String sparks = "*+^x~";
        for (int b = 0; b < 4; b++) {
            int bi = Math.max(2, Math.min(n - 3, ((b * 10 + seed * 5) % (n - 4)) + 2));
            float t = bi / (float) (n - 1);
            float bx = Math.round(padX + t * usableW);
            float env = (float) Math.sin(t * Math.PI);
            float by = Math.round(midY + wave[bi] * ampBoost * maxAmp);
            float dirY = ((b + seed) % 2 == 0) ? -1f : 1f;
            float fx1 = Math.round(bx + (((seed + b) % 3) - 1) * 7f * s);
            float fy1 = Math.round(by + dirY * (7f + (b % 2) * 5f) * s * env);
            float fx2 = Math.round(fx1 + dirY * 6f * s);
            float fy2 = Math.round(fy1 + dirY * 6f * s * env);
            c.drawLine(bx, by, fx1, fy1, forkP);
            c.drawLine(fx1, fy1, fx2, fy2, forkP);

            char spCh = sparks.charAt((seed + b) % sparks.length());
            c.drawText(String.valueOf(spCh), fx2, fy2 + (dirY > 0 ? 6f * s : -2f * s), sparkP);
        }
    }
}
