package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.RemoteViews;

/**
 * Water Ripple & 3D Perlin Height-Matrix Landscape widget ("WAVE // PERLIN").
 * Renders procedural 2D Perlin gradient noise & wave interference using the classic
 * shading ramp " .:-=+*#%@" across 12 seamless scrolling frames. Zero bitmaps, pauses on SCREEN_OFF.
 */
public class RippleTerrainWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_RIPPLE_MODE";

    private static final int COLS = 28;
    private static final int ROWS = 11;
    private static final String RAMP = " .:-=+*#%@";

    private static final int[] FRAME_IDS = {
        R.id.anim_f0, R.id.anim_f1, R.id.anim_f2, R.id.anim_f3,
        R.id.anim_f4, R.id.anim_f5, R.id.anim_f6, R.id.anim_f7,
        R.id.anim_f8, R.id.anim_f9, R.id.anim_f10, R.id.anim_f11
    };

    private static final String[] MODE_TITLES = {
        "PERLIN // 3D TERRAIN  ↻",
        "WATER // RIPPLES  ↻",
        "OCEAN // HEIGHT SWELL  ↻"
    };

    @Override protected int getDefaultWidthDp() { return 310; }
    @Override protected int getDefaultHeightDp() { return 140; }
    @Override protected int getLayoutId() { return R.layout.widget_anim12_fast; }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        ThemePalette pal = ThemePalette.resolve(ctx);
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getRippleMode(ctx);

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_anim12_fast);
        rv.setInt(R.id.widget_root, "setBackgroundResource", pal.bgDrawableRes);
        rv.setViewVisibility(R.id.anim_tag, clean ? View.GONE : View.VISIBLE);
        if (!clean) {
            rv.setTextViewText(R.id.anim_tag, MODE_TITLES[mode]);
            rv.setTextColor(R.id.anim_tag, pal.hasAccent ? pal.accent : pal.inkMuted);
        }

        CharSequence idleText = renderFrameSpannable(0, mode, pal, chars, cols);
        rv.setTextViewText(R.id.anim_idle, idleText);
        rv.setViewVisibility(R.id.anim_idle, awake ? View.GONE : View.VISIBLE);
        rv.setViewVisibility(R.id.anim_flipper, awake ? View.VISIBLE : View.GONE);

        for (int f = 0; f < FRAME_IDS.length; f++) {
            CharSequence cs = (f == 0) ? idleText : renderFrameSpannable(f, mode, pal, chars, cols);
            rv.setTextViewText(FRAME_IDS[f], cs);
        }

        Intent ni = new Intent(ctx, RippleTerrainWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        rv.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getBroadcast(
                ctx, 1957, ni, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        for (int id : ids) {
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setRippleMode(context, (Prefs.getRippleMode(context) + 1) % MODE_TITLES.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, RippleTerrainWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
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
        boolean clean = Prefs.isCleanArt(ctx);
        int mode = Prefs.getRippleMode(ctx);

        if (!clean) {
            Paint tagP = AsciiDraw.pooledMonoPaint(1, 7.6f * s, pal.hasAccent ? pal.accent : pal.inkMuted, true, Paint.Align.CENTER);
            c.drawText(MODE_TITLES[mode].replace("  ↻", ""), sf.w * 0.5f, 16f * s, tagP);
        }

        char[] chars = new char[COLS * ROWS];
        int[] cols = new int[COLS * ROWS];
        computeFrame(2, mode, pal, chars, cols);

        float top = clean ? 8f * s : 23f * s;
        float bh = Math.max(40f * s, sf.h - top - 8f * s);
        float fs = Math.max(5.2f * s, Math.min((sf.w - 18f * s) / (COLS * 0.62f), bh / (ROWS * 1.08f)));
        float cw = fs * 0.62f;
        float lh = fs * 1.08f;
        float sx = (sf.w - COLS * cw) * 0.5f;
        float sy = top + (bh - ROWS * lh) * 0.5f + lh * 0.72f;

        Paint cellP = AsciiDraw.pooledMonoPaint(0, fs, pal.inkPrimary, false, Paint.Align.CENTER);
        for (int r = 0; r < ROWS; r++) {
            float y = sy + r * lh;
            int off = r * COLS;
            for (int col = 0; col < COLS; col++) {
                char ch = chars[off + col];
                if (ch == ' ') continue;
                cellP.setColor(cols[off + col]);
                c.drawText(chars, off + col, 1, sx + (col + 0.5f) * cw, y, cellP);
            }
        }
        return sf.bitmap;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double grad(int ix, int iy, double dx, double dy, int period) {
        int px = ((ix % period) + period) % period;
        int py = ((iy % period) + period) % period;
        int h = (px * 73856093 ^ py * 19349663) & 7;
        double ang = h * (Math.PI / 4.0);
        return Math.cos(ang) * dx + Math.sin(ang) * dy;
    }

    /** Periodic 2D Perlin gradient noise [-1..1] that wraps smoothly at `period`. */
    private static double perlinPeriodic(double x, double y, int period) {
        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        double fx = x - x0;
        double fy = y - y0;
        double u = fade(fx);
        double v = fade(fy);

        double n00 = grad(x0,     y0,     fx,       fy,       period);
        double n10 = grad(x0 + 1, y0,     fx - 1.0, fy,       period);
        double n01 = grad(x0,     y0 + 1, fx,       fy - 1.0, period);
        double n11 = grad(x0 + 1, y0 + 1, fx - 1.0, fy - 1.0, period);

        return lerp(lerp(n00, n10, u), lerp(n01, n11, u), v);
    }

    private static void computeFrame(int frameIdx, int mode, ThemePalette pal,
                                     char[] outChars, int[] outColors) {
        int period = 6;
        double t = (frameIdx % 12) / 12.0; // [0..1) seamless cycle
        double phase = t * 2.0 * Math.PI;
        double drift = t * period;

        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int accSoft = pal.hasAccent ? pal.accentSoft : pal.inkSecondary;
        int hi = pal.inkPrimary;
        int mid = pal.inkSecondary;
        int dim = pal.inkMuted;
        int rampLen = RAMP.length();

        // Depth buffer per row for 3D terrain ridge projection in mode 0
        double[] heightRow = new double[COLS * ROWS];
        for (int r = 0; r < ROWS; r++) {
            double ny = r / (double) (ROWS - 1);
            for (int c = 0; c < COLS; c++) {
                double nx = c / (double) (COLS - 1);
                double val;
                if (mode == 0) {
                    // 3D perspective flying camera over scrolling Perlin heightfield
                    double persp = 1.0 + (1.0 - ny) * 2.2;
                    double wx = (nx - 0.5) * 3.8 * persp + drift * 0.5;
                    double wz = (1.0 - ny) * 3.4 + drift;
                    double h1 = perlinPeriodic(wx, wz, period);
                    double h2 = 0.45 * perlinPeriodic(wx * 2.0 + 1.5, wz * 2.0, period * 2);
                    double ridge = 0.5 + 0.5 * (h1 + h2) / 1.15;
                    // Horizon atmospheric fade at top row
                    val = Math.max(0.0, Math.min(1.0, ridge * (0.35 + 0.65 * ny)));
                } else if (mode == 1) {
                    // Dual-source water ripple interference + Perlin drift
                    double dx1 = (nx - 0.32) * 2.2;
                    double dy1 = (ny - 0.48) * 1.4;
                    double dx2 = (nx - 0.72) * 2.2;
                    double dy2 = (ny - 0.52) * 1.4;
                    double d1 = Math.sqrt(dx1 * dx1 + dy1 * dy1) * 10.5;
                    double d2 = Math.sqrt(dx2 * dx2 + dy2 * dy2) * 10.5;
                    double rWave = 0.5 * (Math.sin(d1 - phase) + Math.sin(d2 - phase));
                    double pNoise = perlinPeriodic(nx * 3.0 + drift, ny * 2.5, period);
                    val = Math.max(0.0, Math.min(1.0, 0.5 + 0.42 * rWave + 0.24 * pNoise));
                } else {
                    // Ocean Perlin swell drifting across the screen
                    double wx = nx * 3.6 - drift;
                    double wy = ny * 2.4 + Math.sin(phase) * 0.25;
                    double n = perlinPeriodic(wx, wy, period)
                             + 0.45 * perlinPeriodic(wx * 2.0, wy * 2.0 - drift, period * 2);
                    double wave = Math.sin(nx * 5.0 - phase + n * 1.6);
                    val = Math.max(0.0, Math.min(1.0, 0.48 + 0.34 * n + 0.22 * wave));
                }
                heightRow[r * COLS + c] = val;
            }
        }

        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int idx = r * COLS + c;
                double v = heightRow[idx];
                int ri = Math.max(0, Math.min(rampLen - 1, (int) Math.round(v * (rampLen - 1))));
                outChars[idx] = RAMP.charAt(ri);

                if (ri >= 8) {
                    outColors[idx] = hi;
                } else if (ri >= 6) {
                    outColors[idx] = acc;
                } else if (ri >= 4) {
                    outColors[idx] = accSoft;
                } else if (ri >= 2) {
                    outColors[idx] = mid;
                } else {
                    outColors[idx] = dim;
                }
            }
        }
    }

    private static CharSequence renderFrameSpannable(int frameIdx, int mode, ThemePalette pal,
                                                     char[] chars, int[] cols) {
        computeFrame(frameIdx, mode, pal, chars, cols);
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) sb.append('\n');
            int rowStart = sb.length();
            int off = r * COLS;
            sb.append(new String(chars, off, COLS));
            int runStart = 0;
            int runCol = cols[off];
            for (int c = 1; c < COLS; c++) {
                if (cols[off + c] != runCol) {
                    sb.setSpan(new ForegroundColorSpan(runCol),
                            rowStart + runStart, rowStart + c, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    runStart = c;
                    runCol = cols[off + c];
                }
            }
            sb.setSpan(new ForegroundColorSpan(runCol),
                    rowStart + runStart, rowStart + COLS, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }
}
