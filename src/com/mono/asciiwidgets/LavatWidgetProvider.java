package com.mono.asciiwidgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.RemoteViews;

/**
 * 1:1 Android widget port of AngelJumbo/lavat (https://github.com/AngelJumbo/lavat):
 * Exact inverse-square metaball field (sumConst = 0.0225, sumConst2 = sumConst * (1 + 0.25 * rim)),
 * dual-threshold rim rendering (core color2 / rim color), 2:1 half-block cells (top/bottom sub-rows),
 * truecolor gradient palette (-g), and custom character ramp (-F).
 * Starts at 2x1 and scales dynamically up to 4x3. Tap cycles lavat CLI modes.
 */
public class LavatWidgetProvider extends BaseAsciiWidgetProvider {

    public static final String ACTION_NEXT_MODE = "com.mono.asciiwidgets.ACTION_LAVAT_MODE";

    private static final int[] FRAME_IDS = {
        R.id.tui_f0, R.id.tui_f1, R.id.tui_f2, R.id.tui_f3,
        R.id.tui_f4, R.id.tui_f5, R.id.tui_f6, R.id.tui_f7,
        R.id.tui_f8, R.id.tui_f9, R.id.tui_f10, R.id.tui_f11
    };

    private static final String[] MODE_LABELS = {
        "CLASSIC", "GRADIENT -g", "RED/YEL", "ASCII -F"
    };

    // Deterministic seamless orbit specs for up to 12 metaballs (integer frequencies -> exact 12-frame loop)
    private static final float[] CX = { 0.16f, 0.34f, 0.52f, 0.70f, 0.85f, 0.25f, 0.45f, 0.63f, 0.78f, 0.12f, 0.55f, 0.90f };
    private static final float[] CY = { 0.50f, 0.46f, 0.54f, 0.48f, 0.52f, 0.50f, 0.45f, 0.55f, 0.49f, 0.51f, 0.50f, 0.47f };
    private static final float[] AX = { 0.12f, 0.15f, 0.18f, 0.14f, 0.12f, 0.20f, 0.16f, 0.19f, 0.15f, 0.14f, 0.22f, 0.11f };
    private static final float[] AY = { 0.36f, 0.40f, 0.38f, 0.35f, 0.39f, 0.34f, 0.42f, 0.37f, 0.40f, 0.35f, 0.33f, 0.38f };
    private static final int[] FX   = { 1, -1, 1, -2, 1, 2, -1, 1, -1, 2, -1, 1 };
    private static final int[] FY   = { 1, 2, -1, 1, 2, -1, 1, 2, -1, 1, 2, -2 };
    private static final float[] PH = { 0.0f, 1.1f, 2.3f, 3.4f, 4.5f, 0.7f, 1.9f, 2.9f, 4.0f, 5.1f, 1.4f, 3.8f };

    // Exact AngelJumbo/lavat constants
    private static final float SUM_CONST = 0.0225f;
    private static final float RADIUS_IN = 110f;

    @Override protected int getDefaultWidthDp() { return 175; }
    @Override protected int getDefaultHeightDp() { return 72; }
    @Override protected int getLayoutId() { return R.layout.widget_video12; }

    @Override
    protected void bindCustomViews(Context ctx, RemoteViews rv, int appWidgetId, int dpW, int dpH) {
        Intent ni = new Intent(ctx, LavatWidgetProvider.class);
        ni.setAction(ACTION_NEXT_MODE);
        ni.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, appWidgetId * 10 + 3, ni,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.widget_root, pi);
        rv.setOnClickPendingIntent(R.id.btn_refresh_zone, pi);
    }

    @Override
    protected void pushRender(Context ctx, AppWidgetManager mgr, int[] ids) {
        boolean awake = ScreenStateMonitor.isAwakeAndUnlocked(ctx);
        int mode = Prefs.getLavatMode(ctx);

        for (int id : ids) {
            int[] dp = resolveDpSize(mgr, id);
            RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_video12);

            Bitmap idleBmp = renderFrame(ctx, dp[0], dp[1], 0, mode, 105_000L);
            AsciiDraw.applyScanlines(ctx, idleBmp);
            rv.setImageViewBitmap(R.id.widget_canvas, idleBmp);

            if (awake) {
                for (int f = 0; f < FRAME_IDS.length; f++) {
                    Bitmap fBmp = renderFrame(ctx, dp[0], dp[1], f, mode, 105_000L);
                    AsciiDraw.applyScanlines(ctx, fBmp);
                    rv.setImageViewBitmap(FRAME_IDS[f], fBmp);
                }
            }
            rv.setViewVisibility(R.id.widget_canvas, awake ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(R.id.tui_flipper, awake ? View.VISIBLE : View.GONE);

            bindCustomViews(ctx, rv, id, dp[0], dp[1]);
            mgr.updateAppWidget(id, rv);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (ACTION_NEXT_MODE.equals(intent.getAction())) {
            Prefs.setLavatMode(context, (Prefs.getLavatMode(context) + 1) % MODE_LABELS.length);
            AppWidgetManager mgr = AppWidgetManager.getInstance(context);
            int[] ids = mgr.getAppWidgetIds(new ComponentName(context, LavatWidgetProvider.class));
            if (ids != null && ids.length > 0) {
                updateAsync(context, mgr, ids, false, false);
            }
        }
    }

    @Override
    protected Bitmap renderWidget(Context ctx, int dpW, int dpH) {
        return render(ctx, dpW, dpH);
    }

    @Override
    protected Bitmap renderAnimFrame(Context ctx, int dpW, int dpH, int frameIdx) {
        return renderFrame(ctx, dpW, dpH, frameIdx, Prefs.getLavatMode(ctx), 140_000L);
    }

    public static Bitmap render(Context ctx, int dpW, int dpH) {
        return renderFrame(ctx, dpW, dpH, 3, Prefs.getLavatMode(ctx), 220_000L);
    }

    private static Bitmap renderFrame(Context ctx, int dpW, int dpH, int frame, int mode, long pixelCap) {
        AsciiDraw.Surface sf = AsciiDraw.createCapped(ctx, dpW, dpH, pixelCap);
        Canvas c = sf.canvas;
        ThemePalette pal = sf.pal;
        float s = sf.s;
        boolean clean = Prefs.isCleanArt(ctx);

        int acc = pal.hasAccent ? pal.accent : pal.inkPrimary;
        int coreCol;
        int rimCol;
        int[] palette11 = null;

        if (mode == 2) {
            // Classic red/yellow lava lamp (-c red -k yellow)
            coreCol = 0xFFEF4444;
            rimCol = 0xFFFBBF24;
        } else if (mode == 1) {
            // Truecolor gradient mode (-g): matches lavat.c palette[11]
            int baseA = pal.hasAccent ? pal.accent : 0xFFFF5500;
            int baseB = pal.hasAccent ? pal.inkPrimary : 0xFFFFFFFF;
            palette11 = buildGradientPalette(baseB, baseA);
            coreCol = palette11[0];
            rimCol = palette11[10];
        } else {
            // Default / ASCII -F: active accent core + bold/bright rim (or high-contrast mono)
            coreCol = pal.hasAccent ? pal.accent : pal.inkPrimary;
            rimCol = pal.hasAccent
                    ? blendColor(pal.accent, pal.inkPrimary, 0.45f)
                    : pal.inkMuted;
        }

        float padX = 11f * s;
        float topY;
        if (!clean) {
            if (dpH >= 110) {
                AsciiDraw.drawTuiFrame(sf, "LAVAT // " + MODE_LABELS[mode], "TAP");
                topY = 26f * s;
            } else {
                float hy = 12.5f * s;
                RectF barR = new RectF(padX, hy - 5.5f * s, padX + 2f * s, hy + 0.4f * s);
                c.drawRoundRect(barR, 1f * s, 1f * s, AsciiDraw.fillPaint(coreCol));
                Paint lp = AsciiDraw.pooledMonoPaint(0, 6.7f * s, coreCol, true, Paint.Align.LEFT);
                lp.setLetterSpacing(0.05f);
                String t = "LAVAT // " + MODE_LABELS[mode];
                c.drawText(t, padX + 4.8f * s, hy, lp);
                Paint rp = AsciiDraw.pooledMonoPaint(1, 6.2f * s, pal.inkMuted, true, Paint.Align.RIGHT);
                c.drawText("1:1", sf.w - padX, hy, rp);
                topY = 17f * s;
            }
        } else {
            topY = 6f * s;
        }

        float botY = sf.h - (clean ? 6f * s : 7.5f * s);
        float availW = sf.w - padX * 2f;
        float availH = Math.max(24f * s, botY - topY);

        // High-density authentic 2:1 terminal cells -> smaller, sharper, more detailed lavat blobs
        float targetCellW = (mode == 3) ? Math.max(4.4f * s, availW / 46f) : Math.max(2.6f * s, availW / 60f);
        int maxX = Math.max(28, Math.min(68, Math.round(availW / targetCellW)));
        float cellW = availW / maxX;
        float cellH = cellW * 2.0f; // exact square sub-pixels when halved (subH == cellW)
        int termRows = Math.max(5, Math.min(28, (int) Math.floor(availH / cellH)));
        cellH = availH / termRows;
        int maxY = termRows * 2; // two half-block sub-pixels per row just like lavat.c!

        // Zoomed-out lavat.c metaball proportions so distinct round blobs & necks breathe cleanly
        float sumConst = SUM_CONST;
        float minDim = Math.min(maxX, maxY);
        float targetBlobSubR = Math.max(1.55f, Math.min(4.6f, minDim * 0.14f));
        float radius = targetBlobSubR * (float) Math.sqrt(sumConst);
        float r2 = radius * radius;
        float sumConst2 = sumConst * 1.48f;

        int nballs = Math.max(8, Math.min(12, 8 + (maxX * termRows) / 220));
        double t = (Math.PI * 2.0 * frame) / 12.0;

        float[] bx = new float[nballs];
        float[] by = new float[nballs];
        for (int k = 0; k < nballs; k++) {
            float sx = CX[k] + AX[k] * (float) Math.sin(t * FX[k] + PH[k]);
            float sy = CY[k] + AY[k] * (float) Math.cos(t * FY[k] + PH[k] * 0.8f);
            bx[k] = clamp(sx, 0.05f, 0.95f) * (maxX - 1f);
            by[k] = clamp(sy, 0.07f, 0.93f) * (maxY - 1f);
        }

        // Subtle terminal lamp chamber backdrop
        int chamberCol = Color.argb(10, Color.red(coreCol), Color.green(coreCol), Color.blue(coreCol));
        c.drawRoundRect(new RectF(padX, topY, padX + availW, topY + availH), 5f * s, 5f * s,
                AsciiDraw.fillPaint(chamberCol));

        if (mode == 3) {
            // Mode 3: lavat -F "@#" character rim mode
            float fs = Math.min(cellW * 1.48f, cellH * 0.95f);
            Paint txtP = AsciiDraw.pooledMonoPaint(2, fs, coreCol, true, Paint.Align.CENTER);
            float baseOffset = fs * 0.34f;
            for (int j = 0; j < termRows; j++) {
                float cy = topY + (j + 0.5f) * cellH + baseOffset;
                float ySub = j * 2f + 0.5f;
                for (int i = 0; i < maxX; i++) {
                    float sum = calcField(i, ySub, bx, by, nballs, r2);
                    if (sum > sumConst2) {
                        txtP.setColor(coreCol);
                        c.drawText("@", padX + (i + 0.5f) * cellW, cy, txtP);
                    } else if (sum > sumConst) {
                        txtP.setColor(rimCol);
                        c.drawText("#", padX + (i + 0.5f) * cellW, cy, txtP);
                    } else if (sum > sumConst * 0.68f) {
                        txtP.setColor(pal.inkMuted);
                        c.drawText(":", padX + (i + 0.5f) * cellW, cy, txtP);
                    }
                }
            }
        } else {
            // Modes 0, 1, 2: exact lavat.c half-block rendering (top & bottom sub-pixels per row)
            float subH = cellH * 0.5f;
            Paint blkP = AsciiDraw.fillPaint(coreCol);
            // Tiny half-pixel overlap avoids hairline seams on scaled launcher bitmaps
            float eps = 0.35f;

            for (int j = 0; j < termRows; j++) {
                float y0 = topY + j * cellH;
                float yMid = y0 + subH;
                float y1 = y0 + cellH;
                int subRow0 = j * 2;
                int subRow1 = subRow0 + 1;

                for (int i = 0; i < maxX; i++) {
                    float sum0 = calcField(i, subRow0, bx, by, nballs, r2);
                    float sum1 = calcField(i, subRow1, bx, by, nballs, r2);

                    float x0 = padX + i * cellW;
                    float x1 = x0 + cellW + eps;

                    if (mode == 1 && palette11 != null) {
                        if (sum0 > sumConst) {
                            blkP.setColor(getGradientColor(sum0, sumConst, palette11));
                            c.drawRect(x0, y0, x1, yMid + eps, blkP);
                        }
                        if (sum1 > sumConst) {
                            blkP.setColor(getGradientColor(sum1, sumConst, palette11));
                            c.drawRect(x0, yMid, x1, y1 + eps, blkP);
                        }
                    } else {
                        // Outer silhouette (color2 = rim) then inner core (color = coreCol), matching lavat.c lines 264-284
                        if (sum0 > sumConst) {
                            blkP.setColor(sum0 > sumConst2 ? coreCol : rimCol);
                            c.drawRect(x0, y0, x1, yMid + eps, blkP);
                        }
                        if (sum1 > sumConst) {
                            blkP.setColor(sum1 > sumConst2 ? coreCol : rimCol);
                            c.drawRect(x0, yMid, x1, y1 + eps, blkP);
                        }
                    }
                }
            }
        }
        return sf.bitmap;
    }

    private static float calcField(float x, float y, float[] bx, float[] by, int nballs, float r2) {
        float sum = 0f;
        for (int k = 0; k < nballs; k++) {
            float dx = x - bx[k];
            float dy = y - by[k];
            float d2 = dx * dx + dy * dy;
            if (d2 < 0.0001f) {
                sum += 1000f;
            } else {
                sum += r2 / d2;
            }
        }
        return sum;
    }

    // Mirrors AngelJumbo/lavat's set_pallete() 11-step RGB interpolation
    private static int[] buildGradientPalette(int colorCore, int colorRim) {
        int[] p = new int[11];
        for (int i = 0; i < 11; i++) {
            float t = i / 10f;
            p[i] = blendColor(colorCore, colorRim, t);
        }
        return p;
    }

    // Mirrors lavat.c's get_color(float val) threshold ladder
    private static int getGradientColor(float val, float sumConst, int[] palette11) {
        int idx = 10;
        for (int i = 0; i < 10; i++) {
            float mult = 1.0f + i * 0.28f;
            if (val > sumConst * (3.52f - i * 0.28f)) {
                idx = i;
                break;
            }
            if (val <= sumConst * mult && i == 0) continue;
        }
        return palette11[idx];
    }

    private static int blendColor(int c1, int c2, float t) {
        float f = clamp(t, 0f, 1f);
        int r = Math.round(Color.red(c1) * (1f - f) + Color.red(c2) * f);
        int g = Math.round(Color.green(c1) * (1f - f) + Color.green(c2) * f);
        int b = Math.round(Color.blue(c1) * (1f - f) + Color.blue(c2) * f);
        return Color.rgb(r, g, b);
    }

    private static float clamp(float v, float lo, float hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }
}
